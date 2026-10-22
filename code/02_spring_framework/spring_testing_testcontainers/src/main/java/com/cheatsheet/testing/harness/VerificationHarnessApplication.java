package com.cheatsheet.testing.harness;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// ============================================================================
// 1. DOMAIN MODELS, ENTITIES & RECORDS
// ============================================================================

@Entity
@Table(name = "payment_orders")
class PaymentOrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String customerId;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String status; // PENDING, APPROVED, REJECTED, SETTLED

    @Column(nullable = false)
    private Instant createdAt;

    public PaymentOrderEntity() {}

    public PaymentOrderEntity(String customerId, BigDecimal amount, String status) {
        this.customerId = customerId;
        this.amount = amount;
        this.status = status;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getCustomerId() { return customerId; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}

record PaymentOrderRequest(
        @NotBlank(message = "CustomerId must not be blank")
        String customerId,

        @NotNull(message = "Amount must not be null")
        @DecimalMin(value = "0.01", message = "Amount must be strictly positive")
        BigDecimal amount
) {}

record PaymentOrderResponse(
        UUID orderId,
        String customerId,
        BigDecimal amount,
        String status,
        Instant createdAt
) {}

record FraudCheckResponse(
        String customerId,
        boolean approved,
        String riskScore
) {}

// Custom Exception
class FraudEvaluationException extends RuntimeException {
    public FraudEvaluationException(String message) { super(message); }
}

// ============================================================================
// 2. PERSISTENCE REPOSITORY & REMOTE CLIENTS
// ============================================================================

@Repository
interface PaymentOrderRepository extends JpaRepository<PaymentOrderEntity, UUID> {
    List<PaymentOrderEntity> findByCustomerId(String customerId);
    List<PaymentOrderEntity> findByStatus(String status);
}

@Service
class FraudVerificationClient {
    private final RestClient restClient;

    public FraudVerificationClient(RestClient.Builder restClientBuilder) {
        // Points to configurable remote URL (WireMock in tests)
        this.restClient = restClientBuilder
                .baseUrl("http://localhost:8089")
                .build();
    }

    public FraudCheckResponse evaluateRisk(String customerId, BigDecimal amount) {
        try {
            return restClient.post()
                    .uri("/api/v1/fraud-check")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("customerId", customerId, "amount", amount))
                    .retrieve()
                    .body(FraudCheckResponse.class);
        } catch (Exception e) {
            throw new FraudEvaluationException("Fraud evaluation service unreachable: " + e.getMessage());
        }
    }
}

// ============================================================================
// 3. SERVICE TIER & ASYNCHRONOUS SETTLEMENT
// ============================================================================

@Service
class PaymentOrderService {
    private static final Logger log = LoggerFactory.getLogger(PaymentOrderService.class);

    private final PaymentOrderRepository repository;
    private final FraudVerificationClient fraudClient;
    private final ScheduledExecutorService asyncExecutor = Executors.newSingleThreadScheduledExecutor();

    public PaymentOrderService(PaymentOrderRepository repository, FraudVerificationClient fraudClient) {
        this.repository = repository;
        this.fraudClient = fraudClient;
    }

    @Transactional
    public PaymentOrderResponse processOrder(PaymentOrderRequest request) {
        log.info("[SERVICE] Processing payment order for customerId={} amount={}", request.customerId(), request.amount());

        // 1. Evaluate remote fraud check (WireMocked in test)
        FraudCheckResponse fraudCheck = fraudClient.evaluateRisk(request.customerId(), request.amount());

        String initialStatus = fraudCheck != null && fraudCheck.approved() ? "APPROVED" : "REJECTED";
        PaymentOrderEntity entity = repository.save(new PaymentOrderEntity(request.customerId(), request.amount(), initialStatus));

        // 2. Schedule asynchronous settlement (verified via Awaitility)
        if ("APPROVED".equals(initialStatus)) {
            asyncExecutor.schedule(() -> {
                entity.setStatus("SETTLED");
                repository.save(entity);
                log.info("[ASYNC-SETTLEMENT] OrderId={} transitioned to SETTLED", entity.getId());
            }, 200, TimeUnit.MILLISECONDS);
        }

        return new PaymentOrderResponse(entity.getId(), entity.getCustomerId(), entity.getAmount(), entity.getStatus(), entity.getCreatedAt());
    }

    public Optional<PaymentOrderResponse> getOrder(UUID id) {
        return repository.findById(id)
                .map(e -> new PaymentOrderResponse(e.getId(), e.getCustomerId(), e.getAmount(), e.getStatus(), e.getCreatedAt()));
    }
}

// ============================================================================
// 4. REST CONTROLLER TIER
// ============================================================================

@RestController
@RequestMapping("/api/v1/orders")
class PaymentOrderController {

    private final PaymentOrderService service;

    public PaymentOrderController(PaymentOrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<PaymentOrderResponse> createOrder(@RequestBody PaymentOrderRequest request) {
        if (request.customerId() == null || request.customerId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.badRequest().build();
        }
        PaymentOrderResponse response = service.processOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentOrderResponse> getOrder(@PathVariable UUID id) {
        return service.getOrder(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}

// ============================================================================
// 5. APPLICATION ENTRYPOINT
// ============================================================================

@SpringBootApplication
public class VerificationHarnessApplication {

    private static final Logger log = LoggerFactory.getLogger(VerificationHarnessApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(VerificationHarnessApplication.class, args);
    }

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
