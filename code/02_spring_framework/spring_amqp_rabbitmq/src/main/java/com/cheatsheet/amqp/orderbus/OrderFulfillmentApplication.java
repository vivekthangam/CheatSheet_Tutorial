package com.cheatsheet.amqp.orderbus;

import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

// ============================================================================
// 1. DOMAIN MODELS & ENUMS
// ============================================================================

enum OrderStatus {
    PENDING_FULFILLMENT, FULFILLED, FAILED_OUT_OF_STOCK, QUARANTINED_POISON
}

record OrderLineItem(String sku, int quantity, BigDecimal unitPrice) {}

record OrderEvent(
        String orderId,
        String customerId,
        String region,
        List<OrderLineItem> items,
        BigDecimal totalAmount,
        Instant createdAt
) {}

record FulfillmentResult(
        String fulfillmentId,
        String orderId,
        OrderStatus status,
        String warehouseId,
        Instant timestamp
) {}

// ============================================================================
// 2. RABBITMQ TOPOLOGY & INFRASTRUCTURE CONFIGURATION
// ============================================================================

@Configuration
@EnableRabbit
class RabbitOrderBusConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitOrderBusConfig.class);

    public static final String ORDER_EXCHANGE = "order.events.exchange";
    public static final String ORDER_DLX = "order.dlx.exchange";
    public static final String FULFILLMENT_QUEUE = "orders.fulfillment.queue";
    public static final String INVENTORY_QUEUE = "orders.inventory.queue";
    public static final String FULFILLMENT_DLQ = "orders.fulfillment.dlq";

    @Bean
    public TopicExchange orderEventsExchange() {
        return ExchangeBuilder.topicExchange(ORDER_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange orderDeadLetterExchange() {
        return ExchangeBuilder.directExchange(ORDER_DLX).durable(true).build();
    }

    @Bean
    public Queue fulfillmentQueue() {
        return QueueBuilder.durable(FULFILLMENT_QUEUE)
                .quorum()
                .deadLetterExchange(ORDER_DLX)
                .deadLetterRoutingKey("fulfillment.dead")
                .deliveryLimit(3)
                .build();
    }

    @Bean
    public Queue inventoryQueue() {
        return QueueBuilder.durable(INVENTORY_QUEUE).quorum().build();
    }

    @Bean
    public Queue fulfillmentDlq() {
        return QueueBuilder.durable(FULFILLMENT_DLQ).build();
    }

    @Bean
    public Binding fulfillmentBinding(Queue fulfillmentQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(fulfillmentQueue).to(orderEventsExchange).with("order.created.*");
    }

    @Bean
    public Binding inventoryBinding(Queue inventoryQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(inventoryQueue).to(orderEventsExchange).with("order.created.*");
    }

    @Bean
    public Binding dlqBinding(Queue fulfillmentDlq, DirectExchange orderDeadLetterExchange) {
        return BindingBuilder.bind(fulfillmentDlq).to(orderDeadLetterExchange).with("fulfillment.dead");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public CachingConnectionFactory connectionFactory() {
        CachingConnectionFactory factory = new CachingConnectionFactory("localhost", 5672);
        factory.setUsername("order_service");
        factory.setPassword("OrderSecuredSecret_4812!");
        factory.setVirtualHost("/ecommerce");
        factory.setChannelCacheSize(100);
        factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);
        factory.setPublisherReturns(true);
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        template.setMandatory(true);

        template.setReturnsCallback(returned -> {
            log.error("[AMQP-RETURN] Message was unroutable! ReplyCode: {} | ReplyText: {} | Exchange: {} | RoutingKey: {}",
                    returned.getReplyCode(), returned.getReplyText(), returned.getExchange(), returned.getRoutingKey());
        });

        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (ack) {
                log.debug("[AMQP-CONFIRM] Broker successfully acknowledged message id: {}",
                        correlationData != null ? correlationData.getId() : "null");
            } else {
                log.error("[AMQP-NACK] Broker REJECTED message id: {}! Reason: {}",
                        correlationData != null ? correlationData.getId() : "null", cause);
            }
        });

        template.setObservationEnabled(true);
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter jsonMessageConverter
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setPrefetchCount(30);
        factory.setConcurrentConsumers(5);
        factory.setMaxConcurrentConsumers(15);
        factory.setObservationEnabled(true);
        return factory;
    }
}

// ============================================================================
// 3. ENTERPRISE PRODUCER (CORRELATED CONFIRMS & MANDATORY ROUTING)
// ============================================================================

@Service
class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public CompletableFuture<Boolean> publishOrderCreated(OrderEvent order) {
        String routingKey = "order.created." + order.region().toLowerCase();
        String correlationId = UUID.randomUUID().toString();
        CorrelationData correlationData = new CorrelationData(correlationId);

        log.info("[PUBLISH-ORDER] Emitting order: {} | Region: {} | Total: ${}",
                order.orderId(), order.region(), order.totalAmount());

        rabbitTemplate.convertAndSend(
                RabbitOrderBusConfig.ORDER_EXCHANGE,
                routingKey,
                order,
                message -> {
                    message.getMessageProperties().setCorrelationId(correlationId);
                    message.getMessageProperties().setMessageId(order.orderId());
                    message.getMessageProperties().setTimestamp(java.util.Date.from(order.createdAt()));
                    message.getMessageProperties().setHeader("X-Trace-Id", correlationId);
                    message.getMessageProperties().setHeader("traceparent", "00-" + correlationId.replace("-", "") + "-0000000000000001-01");
                    return message;
                },
                correlationData
        );

        return correlationData.getFuture().thenApply(confirm -> {
            if (confirm.isAck()) {
                log.info("[PUBLISH-ACK] Order {} safely committed to RabbitMQ quorum disk.", order.orderId());
                return true;
            } else {
                log.error("[PUBLISH-NACK] Order {} failed broker commit! Reason: {}", order.orderId(), confirm.getReason());
                return false;
            }
        });
    }
}

// ============================================================================
// 4. ENTERPRISE CONSUMER (MANUAL ACK, POISON PILL & IDEMPOTENCY)
// ============================================================================

@Service
class OrderFulfillmentConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderFulfillmentConsumer.class);
    private final Map<String, Instant> processedOrders = new ConcurrentHashMap<>();

    @RabbitListener(
            queues = RabbitOrderBusConfig.FULFILLMENT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void processOrderFulfillment(
            @Payload OrderEvent order,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Header(value = "x-delivery-count", required = false) Long deliveryCount,
            @Header(value = "X-Trace-Id", required = false) String traceId
    ) throws IOException {

        MDC.put("orderId", order.orderId());
        MDC.put("traceId", traceId != null ? traceId : "unknown");

        long count = deliveryCount != null ? deliveryCount : 1L;
        log.info("[FULFILL-START] Received order: {} | Region: {} | Attempt: {}", order.orderId(), order.region(), count);

        try {
            if (count > 3) {
                log.error("[POISON-PILL] Order {} exceeded max delivery attempts ({}). Rejecting to DLQ.",
                        order.orderId(), count);
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            if (processedOrders.putIfAbsent(order.orderId(), Instant.now()) != null) {
                log.warn("[DUPLICATE-ORDER] Order {} already processed. Acknowledging and discarding.", order.orderId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            if (order.items() == null || order.items().isEmpty()) {
                throw new IllegalArgumentException("Order contains zero line items: " + order.orderId());
            }

            executeFulfillmentWorkflow(order);

            channel.basicAck(deliveryTag, false);
            log.info("[FULFILL-SUCCESS] Order {} fulfilled successfully. basicAck committed.", order.orderId());

        } catch (IllegalArgumentException fatalEx) {
            log.error("[FATAL-ERROR] Business rule violation for order {}. Routing to DLQ.", order.orderId(), fatalEx);
            channel.basicNack(deliveryTag, false, false);

        } catch (Exception transientEx) {
            log.warn("[TRANSIENT-ERROR] Downstream failure for order {}. Requeuing for attempt {}.",
                    order.orderId(), count + 1, transientEx);
            processedOrders.remove(order.orderId());
            channel.basicNack(deliveryTag, false, true);

        } finally {
            MDC.clear();
        }
    }

    private void executeFulfillmentWorkflow(OrderEvent order) {
        log.info("[FULFILL-EXECUTE] Allocating inventory and dispatching shipment for order: {}", order.orderId());
    }
}

// ============================================================================
// 5. RUNNABLE APPLICATION ENTRYPOINT
// ============================================================================

@SpringBootApplication
public class OrderFulfillmentApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderFulfillmentApplication.class, args);
    }
}
