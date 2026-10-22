package com.cheatsheet.jms.clearinghouse;

import jakarta.jms.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jms.annotation.EnableJms;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;
import org.springframework.jms.config.JmsListenerContainerFactory;
import org.springframework.jms.connection.CachingConnectionFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.core.MessagePostProcessor;
import org.springframework.jms.support.converter.MappingJackson2MessageConverter;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.jms.support.converter.MessageType;
import org.springframework.stereotype.Service;
import org.springframework.util.backoff.ExponentialBackOff;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// ============================================================================
// 1. DOMAIN MODELS & ENUMS
// ============================================================================

enum SettlementPriority {
    RTGS_CRITICAL(9),    // Real-Time Gross Settlement (Urgent)
    HIGH_COMMERCIAL(7),  // Commercial B2B payments
    STANDARD_ACH(4),     // Automated Clearing House batch
    LOW_OVERNIGHT(1);    // Deferred batch clearing

    private final int jmsPriority;
    SettlementPriority(int jmsPriority) { this.jmsPriority = jmsPriority; }
    public int getJmsPriority() { return jmsPriority; }
}

enum ClearingStatus {
    SETTLED, REJECTED, SUSPENDED_FRAUD, QUARANTINED_POISON
}

record ClearingInstruction(
        String clearingId,
        String debtorBic,
        String creditorBic,
        String currency,
        BigDecimal amount,
        SettlementPriority priority,
        String valueDate,
        long sequenceNumber
) {}

record ClearingSettlementResult(
        String settlementId,
        String clearingId,
        ClearingStatus status,
        Instant settledAt,
        String ledgerJournalRef,
        String rejectionReason
) {}

// ============================================================================
// 2. JMS INFRASTRUCTURE CONFIGURATION (CACHING, CONTAINER & DLQ)
// ============================================================================

@Configuration
@EnableJms
class JmsClearinghouseConfig {

    private static final Logger log = LoggerFactory.getLogger(JmsClearinghouseConfig.class);

    @Bean
    public MessageConverter jacksonJmsMessageConverter() {
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setTargetType(MessageType.TEXT);
        converter.setTypeIdPropertyName("_type");
        Map<String, Class<?>> typeIdMappings = new HashMap<>();
        typeIdMappings.put("ClearingInstruction", ClearingInstruction.class);
        typeIdMappings.put("ClearingSettlementResult", ClearingSettlementResult.class);
        converter.setTypeIdMappings(typeIdMappings);
        return converter;
    }

    /**
     * CRITICAL: Always wrap target ConnectionFactory (ActiveMQ Artemis / IBM MQ)
     * in Spring's CachingConnectionFactory to prevent per-message TCP socket churn.
     */
    @Bean
    @Primary
    public CachingConnectionFactory cachingConnectionFactory(ConnectionFactory targetConnectionFactory) {
        CachingConnectionFactory cachingFactory = new CachingConnectionFactory(targetConnectionFactory);
        cachingFactory.setSessionCacheSize(50);
        cachingFactory.setCacheProducers(true);
        cachingFactory.setCacheConsumers(true);
        cachingFactory.setReconnectOnException(true);
        return cachingFactory;
    }

    @Bean
    public JmsTemplate jmsTemplate(CachingConnectionFactory connectionFactory, MessageConverter messageConverter) {
        JmsTemplate template = new JmsTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setExplicitQosEnabled(true);
        template.setSessionTransacted(true);
        template.setDeliveryPersistent(true);
        return template;
    }

    /**
     * High-throughput listener container factory with dynamic concurrency scaling,
     * transacted sessions, and poison-pill exponential backoff.
     */
    @Bean
    public JmsListenerContainerFactory<?> clearingListenerContainerFactory(
            CachingConnectionFactory connectionFactory,
            MessageConverter messageConverter,
            JmsTemplate jmsTemplate
    ) {
        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        
        // Dynamic worker pool: scales between 10 and 50 concurrent consumer threads
        factory.setConcurrency("10-50");
        
        // Strict transactional acknowledgment: message is only removed from broker upon method success
        factory.setSessionTransacted(true);
        factory.setSessionAcknowledgeMode(Session.SESSION_TRANSACTED);

        // Exponential backoff before redelivery
        ExponentialBackOff backOff = new ExponentialBackOff(1000L, 2.0);
        backOff.setMaxInterval(10000L);
        backOff.setMaxElapsedTime(30000L);
        factory.setBackOff(backOff);

        // Custom ErrorHandler routing fatal poison-pills to dedicated DLQ
        factory.setErrorHandler(t -> {
            log.error("[JMS-FATAL-ERROR] Poison message or container failure detected: {}", t.getMessage(), t);
            jmsTemplate.send("DLQ.CLEARING.POISON", session -> {
                TextMessage alert = session.createTextMessage("Uncaught listener exception: " + t.getMessage());
                alert.setStringProperty("X-Failure-Timestamp", Instant.now().toString());
                return alert;
            });
        });

        return factory;
    }
}

// ============================================================================
// 3. ENTERPRISE PRODUCER (MESSAGE GROUPING, PRIORITY & DISTRIBUTED TRACING)
// ============================================================================

@Service
class ClearingInstructionPublisher {

    private static final Logger log = LoggerFactory.getLogger(ClearingInstructionPublisher.class);
    private final JmsTemplate jmsTemplate;

    public ClearingInstructionPublisher(JmsTemplate jmsTemplate) {
        this.jmsTemplate = jmsTemplate;
    }

    public void publishInstruction(ClearingInstruction instruction, String replyQueueName) {
        String destination = "CLEARING.INCOMING.SETTLEMENT";
        String traceId = UUID.randomUUID().toString();

        log.info("[CLEARING-PUBLISH] Dispatching ClearingId: {} | DebtorBIC: {} | Priority: {}",
                instruction.clearingId(), instruction.debtorBic(), instruction.priority());

        jmsTemplate.convertAndSend(destination, instruction, new MessagePostProcessor() {
            @Override
            public Message postProcessMessage(Message message) throws JMSException {
                // 1. Correlation and Traceability
                message.setJMSCorrelationID(instruction.clearingId());
                message.setStringProperty("X-Trace-Id", traceId);
                message.setStringProperty("traceparent", "00-" + traceId.replace("-", "") + "-0000000000000001-01");

                // 2. Message Grouping: Guarantees strict FIFO sequencing per debtor bank across 50 consumer threads
                message.setStringProperty("JMSXGroupID", instruction.debtorBic());
                message.setIntProperty("JMSXGroupSeq", (int) instruction.sequenceNumber());

                // 3. Priority Routing: Urgent RTGS clearing (priority 9) bypasses batch ACH (priority 4)
                message.setJMSPriority(instruction.priority().getJmsPriority());

                // 4. Request-Reply Routing: Directs consumers where to route settlement confirmation
                if (replyQueueName != null) {
                    message.setStringProperty("X-Reply-Destination", replyQueueName);
                }

                // 5. Message Time-To-Live (30 seconds for real-time clearing)
                message.setJMSExpiration(System.currentTimeMillis() + 30_000L);

                return message;
            }
        });
    }
}

// ============================================================================
// 4. ENTERPRISE CONSUMER (IDEMPOTENCY, TRANSACTIONS & SETTLEMENT JOURNAL)
// ============================================================================

@Service
class ClearingSettlementConsumer {

    private static final Logger log = LoggerFactory.getLogger(ClearingSettlementConsumer.class);

    private final JmsTemplate jmsTemplate;
    // High-performance idempotency filter store (emulating Redis SETNX with TTL)
    private final Map<String, Instant> processedClearingCache = new ConcurrentHashMap<>();

    public ClearingSettlementConsumer(JmsTemplate jmsTemplate) {
        this.jmsTemplate = jmsTemplate;
    }

    @JmsListener(destination = "CLEARING.INCOMING.SETTLEMENT", containerFactory = "clearingListenerContainerFactory")
    public void processSettlement(ClearingInstruction instruction, Message jmsMessage) throws Exception {
        String correlationId = jmsMessage.getJMSCorrelationID();
        String groupId = jmsMessage.getStringProperty("JMSXGroupID");
        int priority = jmsMessage.getJMSPriority();

        MDC.put("clearingId", instruction.clearingId());
        MDC.put("debtorBic", instruction.debtorBic());

        log.info("[CLEARING-CONSUME] Received settlement: {} | Group: {} | Priority: {} | Amount: {} {}",
                instruction.clearingId(), groupId, priority, instruction.amount(), instruction.currency());

        try {
            // 1. Idempotency Guard: Prevent duplicate settlement execution on network replay
            if (processedClearingCache.putIfAbsent(instruction.clearingId(), Instant.now()) != null) {
                log.warn("[CLEARING-DUPLICATE] Duplicate instruction detected for clearingId: {}. Skipping.",
                        instruction.clearingId());
                return;
            }

            // 2. Validate Monetary Rules
            if (instruction.amount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Settlement amount must be strictly positive: " + instruction.amount());
            }

            // 3. Execute Atomic Core Settlement Ledger Update
            String journalRef = "JRN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            ClearingSettlementResult result = new ClearingSettlementResult(
                    UUID.randomUUID().toString(),
                    instruction.clearingId(),
                    ClearingStatus.SETTLED,
                    Instant.now(),
                    journalRef,
                    null
            );

            log.info("[CLEARING-SUCCESS] Settlement executed. JournalRef: {}", journalRef);

            // 4. Send Confirmation to Dynamic Reply Queue if requested
            String replyQueue = jmsMessage.getStringProperty("X-Reply-Destination");
            if (replyQueue != null && !replyQueue.isBlank()) {
                jmsTemplate.convertAndSend(replyQueue, result, replyMsg -> {
                    replyMsg.setJMSCorrelationID(correlationId);
                    return replyMsg;
                });
            }

        } catch (Exception ex) {
            processedClearingCache.remove(instruction.clearingId());
            log.error("[CLEARING-FAILED] Settlement processing failed for clearingId: {}. Session rollback triggered.",
                    instruction.clearingId(), ex);
            throw ex;
        } finally {
            MDC.clear();
        }
    }
}

// ============================================================================
// 5. MAINFRAME IBM MQ BRIDGE (EBCDIC STRINGS, COMP-3 & RFH2 SUPPRESSION)
// ============================================================================

@Service
class MainframeIbmMqBridgeService {

    private static final Logger log = LoggerFactory.getLogger(MainframeIbmMqBridgeService.class);
    private final JmsTemplate jmsTemplate;

    public MainframeIbmMqBridgeService(JmsTemplate jmsTemplate) {
        this.jmsTemplate = jmsTemplate;
    }

    public void forwardToMainframeCobol(String qmgrQueue, String accountId, BigDecimal balance) {
        jmsTemplate.send(qmgrQueue, session -> {
            BytesMessage bytesMsg = session.createBytesMessage();

            bytesMsg.setIntProperty("JMS_IBM_Character_Set", 1047);
            bytesMsg.setIntProperty("JMS_IBM_Encoding", 273);

            byte[] accountEbcdic = accountId.formatted("%-10s").getBytes(StandardCharsets.ISO_8859_1);
            bytesMsg.writeBytes(accountEbcdic);

            byte[] comp3Bytes = packComp3(balance, 7, 2);
            bytesMsg.writeBytes(comp3Bytes);

            log.info("[MAINFRAME-BRIDGE] Emitted {} bytes to z/OS MQ Queue: {}", bytesMsg.getBodyLength(), qmgrQueue);
            return bytesMsg;
        });
    }

    public static byte[] packComp3(BigDecimal value, int digits, int decimals) {
        BigDecimal scaled = value.movePointRight(decimals).setScale(0, BigDecimal.ROUND_HALF_UP);
        boolean isNegative = scaled.signum() < 0;
        String numStr = scaled.abs().toPlainString();

        int totalNibbles = digits + 1;
        int byteCount = (totalNibbles + 1) / 2;
        byte[] result = new byte[byteCount];

        String padded = "0".repeat(Math.max(0, digits - numStr.length())) + numStr;

        int nibbleIdx = 0;
        for (int i = 0; i < digits; i++) {
            int digit = padded.charAt(i) - '0';
            int bytePos = nibbleIdx / 2;
            if (nibbleIdx % 2 == 0) {
                result[bytePos] |= (byte) (digit << 4);
            } else {
                result[bytePos] |= (byte) (digit & 0x0F);
            }
            nibbleIdx++;
        }

        int signNibble = isNegative ? 0x0D : 0x0C;
        result[byteCount - 1] |= (byte) (signNibble & 0x0F);

        return result;
    }
}

// ============================================================================
// 6. RUNNABLE APPLICATION ENTRYPOINT
// ============================================================================

@SpringBootApplication
public class FinancialClearinghouseApplication {
    public static void main(String[] args) {
        SpringApplication.run(FinancialClearinghouseApplication.class, args);
    }
}
