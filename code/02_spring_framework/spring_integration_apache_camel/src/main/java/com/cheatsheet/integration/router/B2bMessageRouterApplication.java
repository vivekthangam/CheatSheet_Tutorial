package com.cheatsheet.integration.router;

import org.apache.camel.ProducerTemplate;
import org.apache.camel.builder.RouteBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.annotation.Gateway;
import org.springframework.integration.annotation.MessagingGateway;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.integration.channel.ExecutorChannel;
import org.springframework.integration.channel.PublishSubscribeChannel;
import org.springframework.integration.config.EnableIntegration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.ErrorMessage;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;

// ============================================================================
// 1. DOMAIN MODELS & IMMUTABLE RECORDS
// ============================================================================

record InboundPayload(
        String messageId,
        String senderBic,
        String messageType, // pacs.008, camt.053, EDI-810, CSV
        String rawBody,
        Instant receivedAt
) {}

record FinancialTransaction(
        String transactionId,
        String senderBic,
        String receiverBic,
        BigDecimal amount,
        String currency,
        String clearingTier, // HIGH-VALUE-RTGS, STANDARD-ACH, DLQ-FAILED
        Instant processedAt
) {}

record SettlementBatch(
        String batchId,
        List<FinancialTransaction> transactions,
        BigDecimal totalAmount,
        int itemCount,
        String status
) {}

record AuditEntry(
        String messageId,
        String stage,
        String details,
        Instant timestamp
) {}

// Custom Business Validation Exceptions
class InvalidB2bMessageException extends RuntimeException {
    public InvalidB2bMessageException(String message) {
        super(message);
    }
}

// ============================================================================
// 2. AUDIT & SETTLEMENT LEDGER SERVICE
// ============================================================================

@Service
class AuditLedgerService {
    private static final Logger log = LoggerFactory.getLogger(AuditLedgerService.class);

    private final List<AuditEntry> auditTrail = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, FinancialTransaction> settledTransactions = new ConcurrentHashMap<>();
    private final Map<String, SettlementBatch> completedBatches = new ConcurrentHashMap<>();
    private final List<String> dlqQuarantine = Collections.synchronizedList(new ArrayList<>());

    public void logAudit(String messageId, String stage, String details) {
        AuditEntry entry = new AuditEntry(messageId, stage, details, Instant.now());
        auditTrail.add(entry);
        log.info("[AUDIT-LOG] [{}] Stage='{}' | Details='{}'", messageId, stage, details);
    }

    public void recordSettlement(FinancialTransaction tx) {
        settledTransactions.put(tx.transactionId(), tx);
        log.info("[SETTLEMENT-LEDGER] Settled TxId={} | Tier={} | Amount={} {}", 
                tx.transactionId(), tx.clearingTier(), tx.amount(), tx.currency());
    }

    public void recordBatchCompletion(SettlementBatch batch) {
        completedBatches.put(batch.batchId(), batch);
        log.info("[BATCH-LEDGER] BatchId={} Completed! Items={} | TotalAmount={}", 
                batch.batchId(), batch.itemCount(), batch.totalAmount());
    }

    public void recordDlq(String payload, String reason) {
        dlqQuarantine.add(payload + " | Reason: " + reason);
        log.error("[DLQ-QUARANTINE] Quarantined Poison Pill: Reason='{}' | Payload='{}'", reason, payload);
    }

    public int getSettledCount() { return settledTransactions.size(); }
    public int getBatchCount() { return completedBatches.size(); }
    public int getDlqCount() { return dlqQuarantine.size(); }
}

// ============================================================================
// 3. SPRING INTEGRATION MESSAGING GATEWAYS
// ============================================================================

@MessagingGateway
interface B2bMessageGateway {
    @Gateway(requestChannel = "inboundChannel")
    void sendInboundMessage(InboundPayload payload);

    @Gateway(requestChannel = "batchInboundChannel")
    void sendBatch(SettlementBatch batch);
}

// ============================================================================
// 4. SPRING INTEGRATION DSL FLOW CONFIGURATION
// ============================================================================

@Configuration
@EnableIntegration
class B2bIntegrationConfig {

    private static final Logger log = LoggerFactory.getLogger(B2bIntegrationConfig.class);

    // Whitelist of approved corporate banking BICs
    private static final Set<String> AUTHORIZED_BICS = Set.of("CHASUS33", "BNPAFRPP", "DEUTDEDD", "BARCGB22");

    @Bean
    public MessageChannel inboundChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageChannel auditWireTapChannel() {
        return new PublishSubscribeChannel();
    }

    @Bean
    public MessageChannel highValueChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageChannel standardChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageChannel settlementChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageChannel batchInboundChannel() {
        return new DirectChannel();
    }

    @Bean
    public MessageChannel batchWorkerChannel() {
        // Asynchronous channel powered by Java 21 Virtual Threads
        return new ExecutorChannel(Executors.newVirtualThreadPerTaskExecutor());
    }

    @Bean
    public MessageChannel deadLetterChannel() {
        return new DirectChannel();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 1: Wire Tap Audit Flow
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow auditLoggingFlow(AuditLedgerService auditService) {
        return IntegrationFlow.from("auditWireTapChannel")
                .handle(InboundPayload.class, (payload, headers) -> {
                    auditService.logAudit(payload.messageId(), "WIRE-TAP-INGEST", 
                            "Sender=" + payload.senderBic() + " | Type=" + payload.messageType());
                    return null;
                })
                .get();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 2: Inbound Ingestion, Filter, Transform & Content-Based Route
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow b2bIngestionPipeline(AuditLedgerService auditService) {
        return IntegrationFlow.from("inboundChannel")
                // 1. Wire Tap for non-intrusive compliance audit logging
                .wireTap("auditWireTapChannel")
                
                // 2. Filter: Discard unauthorized senders or blank payloads
                .<InboundPayload>filter(payload -> {
                    if (payload.rawBody() == null || payload.rawBody().isBlank()) {
                        auditService.recordDlq(payload.messageId(), "EMPTY_PAYLOAD");
                        return false;
                    }
                    if (!AUTHORIZED_BICS.contains(payload.senderBic())) {
                        auditService.recordDlq(payload.messageId(), "UNAUTHORIZED_SENDER_BIC: " + payload.senderBic());
                        return false;
                    }
                    return true;
                }, e -> e.discardChannel("deadLetterChannel"))
                
                // 3. Transformer: Parse raw body into canonical FinancialTransaction
                .<InboundPayload, FinancialTransaction>transform(payload -> {
                    // CSV format: TXID,RECEIVER_BIC,AMOUNT,CURRENCY
                    String[] parts = payload.rawBody().split(",");
                    if (parts.length < 4) {
                        throw new InvalidB2bMessageException("Malformed CSV payload in msgId=" + payload.messageId());
                    }
                    String txId = parts[0].trim();
                    String receiverBic = parts[1].trim();
                    BigDecimal amount = new BigDecimal(parts[2].trim());
                    String currency = parts[3].trim();

                    return new FinancialTransaction(txId, payload.senderBic(), receiverBic, amount, currency, "PENDING", Instant.now());
                })
                
                // 4. Content-Based Router: High-Value (> $100k) vs Standard ACH
                .<FinancialTransaction, String>route(
                        tx -> tx.amount().compareTo(new BigDecimal("100000.00")) > 0 ? "highValueChannel" : "standardChannel"
                )
                .get();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 3: High-Value Settlement (Dual Authorization Tier)
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow highValueSettlementFlow(AuditLedgerService auditService) {
        return IntegrationFlow.from("highValueChannel")
                .<FinancialTransaction, FinancialTransaction>transform(tx -> {
                    auditService.logAudit(tx.transactionId(), "DUAL-AUTH-CHECK", "Approved RTGS High-Value Amount: " + tx.amount());
                    return new FinancialTransaction(
                            tx.transactionId(), tx.senderBic(), tx.receiverBic(),
                            tx.amount(), tx.currency(), "HIGH-VALUE-RTGS", Instant.now()
                    );
                })
                .channel("settlementChannel")
                .get();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 4: Standard ACH Settlement
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow standardSettlementFlow() {
        return IntegrationFlow.from("standardChannel")
                .<FinancialTransaction, FinancialTransaction>transform(tx -> new FinancialTransaction(
                        tx.transactionId(), tx.senderBic(), tx.receiverBic(),
                        tx.amount(), tx.currency(), "STANDARD-ACH", Instant.now()
                ))
                .channel("settlementChannel")
                .get();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 5: Final Settlement Ledger Hand-off
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow settlementSinkFlow(AuditLedgerService auditService) {
        return IntegrationFlow.from("settlementChannel")
                .handle(FinancialTransaction.class, (tx, headers) -> {
                    auditService.recordSettlement(tx);
                    return null;
                })
                .get();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 6: Splitter & Aggregator Pipeline for SettlementBatches
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow batchProcessingFlow(AuditLedgerService auditService) {
        return IntegrationFlow.from("batchInboundChannel")
                // Split multi-transaction batch into individual FinancialTransactions
                .split(SettlementBatch.class, SettlementBatch::transactions)
                .channel("batchWorkerChannel") // Dispatched across Virtual Threads
                .<FinancialTransaction, FinancialTransaction>transform(tx -> {
                    // Enrich transaction with clearing tier
                    String tier = tx.amount().compareTo(new BigDecimal("50000.00")) > 0 ? "PRIORITY-ACH" : "BATCH-ACH";
                    return new FinancialTransaction(tx.transactionId(), tx.senderBic(), tx.receiverBic(), tx.amount(), tx.currency(), tier, Instant.now());
                })
                // Re-aggregate split items back into an enriched SettlementBatch
                .aggregate(a -> a
                        .correlationStrategy(m -> m.getHeaders().get("kafka_receivedMessageKey", String.class) != null 
                                ? m.getHeaders().get("kafka_receivedMessageKey") : "DEFAULT_BATCH")
                        .releaseStrategy(g -> g.size() >= 3) // Releases when 3 items collected
                        .outputProcessor(group -> {
                            List<FinancialTransaction> items = new ArrayList<>();
                            BigDecimal total = BigDecimal.ZERO;
                            for (Message<?> msg : group.getMessages()) {
                                FinancialTransaction t = (FinancialTransaction) msg.getPayload();
                                items.add(t);
                                total = total.add(t.amount());
                            }
                            return new SettlementBatch("AGG-BATCH-" + System.currentTimeMillis(), items, total, items.size(), "RECONCILED");
                        })
                )
                .handle(SettlementBatch.class, (batch, headers) -> {
                    auditService.recordBatchCompletion(batch);
                    return null;
                })
                .get();
    }

    // ------------------------------------------------------------------------
    // Integration Flow 7: Dead Letter Queue (DLQ) Quarantine Flow
    // ------------------------------------------------------------------------
    @Bean
    public IntegrationFlow dlqFlow(AuditLedgerService auditService) {
        return IntegrationFlow.from("deadLetterChannel")
                .handle(Message.class, (msg, headers) -> {
                    auditService.recordDlq(msg.getPayload().toString(), "FILTER_DISCARDED");
                    return null;
                })
                .get();
    }

    // Global Error Handler for uncaught integration exceptions
    @ServiceActivator(inputChannel = "errorChannel")
    public void handleIntegrationError(ErrorMessage errorMessage, AuditLedgerService auditService) {
        Throwable cause = errorMessage.getPayload().getCause();
        log.error("[GLOBAL-ERROR-CHANNEL] Caught Integration Exception: {}", cause != null ? cause.getMessage() : errorMessage.getPayload());
        auditService.recordDlq(String.valueOf(errorMessage.getOriginalMessage()), cause != null ? cause.getMessage() : "INTEGRATION_ERROR");
    }
}

// ============================================================================
// 5. APACHE CAMEL ROUTE BUILDER & URI ROUTING
// ============================================================================

@Component
class CamelB2bRouteBuilder extends RouteBuilder {

    @Override
    public void configure() {
        // Exponential backoff dead-letter channel handler
        errorHandler(deadLetterChannel("direct:camelDlq")
                .maximumRedeliveries(3)
                .redeliveryDelay(50)
                .backOffMultiplier(2.0)
                .useExponentialBackOff()
                .retryAttemptedLogLevel(org.apache.camel.LoggingLevel.WARN));

        // Camel Direct Ingestion Route
        from("direct:iso20022Ingest")
                .routeId("iso20022-clearing-route")
                .log("[CAMEL-INGEST] Received ISO 20022 message with Type=${header.messageType}")
                .choice()
                    .when(header("messageType").isEqualTo("pacs.008"))
                        .to("direct:pacs008Clearing")
                    .when(header("messageType").isEqualTo("camt.053"))
                        .to("direct:camt053Statement")
                    .otherwise()
                        .throwException(new InvalidB2bMessageException("Unsupported ISO 20022 Message Type"))
                .end();

        from("direct:pacs008Clearing")
                .routeId("pacs008-clearing-engine")
                .log("[CAMEL-PACS008] Processing Credit Transfer: ${body}")
                .setHeader("ClearingStatus", constant("CLEARED"));

        from("direct:camt053Statement")
                .routeId("camt053-statement-engine")
                .log("[CAMEL-CAMT053] Processing Statement Ingestion: ${body}")
                .setHeader("ClearingStatus", constant("ARCHIVED"));

        from("direct:camelDlq")
                .routeId("camel-dlq-sink")
                .log(org.apache.camel.LoggingLevel.ERROR, "[CAMEL-DLQ] Poison pill moved to DLQ: ${body} | Error: ${exception.message}");
    }
}

// ============================================================================
// 6. APPLICATION ENTRYPOINT & RUNNER
// ============================================================================

@SpringBootApplication
public class B2bMessageRouterApplication {

    private static final Logger log = LoggerFactory.getLogger(B2bMessageRouterApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(B2bMessageRouterApplication.class, args);
    }

    @Bean
    public CommandLineRunner executeDemo(
            B2bMessageGateway gateway,
            AuditLedgerService auditService,
            ProducerTemplate camelTemplate) {

        return args -> {
            log.info("============================================================================");
            log.info("STARTING SPRING INTEGRATION & APACHE CAMEL B2B MESSAGE ROUTER");
            log.info("============================================================================");

            // Vector 1: Standard ACH Valid Message
            gateway.sendInboundMessage(new InboundPayload(
                    "MSG-001", "CHASUS33", "CSV", "TX-1001,BARCGB22,4500.00,USD", Instant.now()
            ));

            // Vector 2: High-Value RTGS Valid Message (> $100,000)
            gateway.sendInboundMessage(new InboundPayload(
                    "MSG-002", "BNPAFRPP", "CSV", "TX-1002,DEUTDEDD,250000.00,EUR", Instant.now()
            ));

            // Vector 3: Filter Discard - Unauthorized Sender BIC
            gateway.sendInboundMessage(new InboundPayload(
                    "MSG-003", "UNKNOWN_ROGUE_BIC", "CSV", "TX-1003,CHASUS33,1000.00,USD", Instant.now()
            ));

            // Vector 4: Filter Discard - Empty Payload
            gateway.sendInboundMessage(new InboundPayload(
                    "MSG-004", "CHASUS33", "CSV", "", Instant.now()
            ));

            // Vector 5: Splitter-Aggregator Batch Flow (3 transactions correlated and released)
            SettlementBatch inputBatch = new SettlementBatch(
                    "BATCH-999",
                    List.of(
                            new FinancialTransaction("TX-901", "CHASUS33", "BARCGB22", new BigDecimal("12000.00"), "USD", "RAW", Instant.now()),
                            new FinancialTransaction("TX-902", "CHASUS33", "DEUTDEDD", new BigDecimal("65000.00"), "USD", "RAW", Instant.now()),
                            new FinancialTransaction("TX-903", "CHASUS33", "BNPAFRPP", new BigDecimal("8500.00"), "USD", "RAW", Instant.now())
                    ),
                    new BigDecimal("85500.00"),
                    3,
                    "NEW"
            );
            gateway.sendBatch(inputBatch);

            // Vector 6: Apache Camel URI Ingestion & DLQ
            camelTemplate.sendBodyAndHeader("direct:iso20022Ingest", "<pacs.008>Sample XML Credit Transfer</pacs.008>", "messageType", "pacs.008");
            camelTemplate.sendBodyAndHeader("direct:iso20022Ingest", "<invalid.999>Corrupted Format</invalid.999>", "messageType", "invalid.999");

            // Give asynchronous virtual thread tasks time to complete
            Thread.sleep(500);

            log.info("============================================================================");
            log.info("B2B ROUTER EXECUTION SUMMARY:");
            log.info("Total Settled Transactions: {}", auditService.getSettledCount());
            log.info("Total Completed Aggregated Batches: {}", auditService.getBatchCount());
            log.info("Total Quarantined DLQ Entries: {}", auditService.getDlqCount());
            log.info("============================================================================");
        };
    }
}
