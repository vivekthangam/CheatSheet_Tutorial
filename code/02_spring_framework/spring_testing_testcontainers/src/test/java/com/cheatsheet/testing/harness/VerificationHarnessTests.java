package com.cheatsheet.testing.harness;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Repository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RestController;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.Duration;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 1. Base Integration Test with Singleton Reusable PostgreSQL Container
 */
abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES_CONTAINER;

    static {
        POSTGRES_CONTAINER = new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName("testdb")
                .withUsername("testuser")
                .withPassword("testpass")
                .withReuse(true);
        POSTGRES_CONTAINER.start();
    }

    @ServiceConnection
    static PostgreSQLContainer<?> postgres = POSTGRES_CONTAINER;
}

/**
 * 2. Full Integration Test with Testcontainers & Awaitility
 */
@SpringBootTest(classes = VerificationHarnessApplication.class)
class PaymentOrderIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private PaymentOrderService paymentOrderService;

    @Autowired
    private PaymentOrderRepository paymentOrderRepository;

    @MockBean
    private FraudVerificationClient fraudClient;

    @AfterEach
    void cleanUpDatabase() {
        paymentOrderRepository.deleteAll();
    }

    @Test
    @DisplayName("Vector 1: Complete Happy Path - Persists in PostgreSQL and Transitions to SETTLED via Awaitility")
    void testOrderCreationAndAsyncSettlement() {
        given(fraudClient.evaluateRisk(any(), any()))
                .willReturn(new FraudCheckResponse("CUST-100", true, "LOW_RISK"));

        PaymentOrderResponse response = paymentOrderService.processOrder(
                new PaymentOrderRequest("CUST-100", new BigDecimal("450.00"))
        );

        assertThat(response.orderId()).isNotNull();
        assertThat(response.status()).isEqualTo("APPROVED");

        PaymentOrderEntity persisted = paymentOrderRepository.findById(response.orderId()).orElseThrow();
        assertThat(persisted.getCustomerId()).isEqualTo("CUST-100");
        assertThat(persisted.getAmount()).isEqualByComparingTo(new BigDecimal("450.00"));

        await().atMost(Duration.ofSeconds(2))
                .pollInterval(Duration.ofMillis(50))
                .untilAsserted(() -> {
                    PaymentOrderEntity updated = paymentOrderRepository.findById(response.orderId()).orElseThrow();
                    assertThat(updated.getStatus()).isEqualTo("SETTLED");
                });
    }

    @Test
    @DisplayName("Vector 2: Fraud Check Rejection - Correctly Flags Order as REJECTED in Database")
    void testOrderRejectedByFraudCheck() {
        given(fraudClient.evaluateRisk(any(), any()))
                .willReturn(new FraudCheckResponse("CUST-BAD", false, "HIGH_RISK_SUSPECTED"));

        PaymentOrderResponse response = paymentOrderService.processOrder(
                new PaymentOrderRequest("CUST-BAD", new BigDecimal("12000.00"))
        );

        assertThat(response.status()).isEqualTo("REJECTED");
        PaymentOrderEntity persisted = paymentOrderRepository.findById(response.orderId()).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo("REJECTED");
    }
}

/**
 * 3. Sliced Web MVC Test (Controller slice only)
 */
@WebMvcTest(PaymentOrderController.class)
class PaymentOrderWebMvcSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentOrderService service;

    @Test
    @DisplayName("Vector 3: WebMvc Slice - Returns HTTP 400 Bad Request when customerId is blank")
    void testBlankCustomerIdValidation() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"\",\"amount\":100.00}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Vector 4: WebMvc Slice - Returns HTTP 400 Bad Request when amount is negative")
    void testNegativeAmountValidation() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"CUST-1\",\"amount\":-50.00}"))
                .andExpect(status().isBadRequest());
    }
}

/**
 * 4. Architecture Fitness Tests with ArchUnit
 */
class ArchitectureFitnessTest {

    private final JavaClasses importedClasses = new ClassFileImporter()
            .importPackages("com.cheatsheet.testing.harness");

    @Test
    @DisplayName("Vector 5: ArchUnit - Banish @DirtiesContext across all tests to prevent ContextCache busting")
    void banDirtiesContextRule() {
        ArchRule rule = noClasses()
                .that().haveSimpleNameEndingWith("Test")
                .should().beAnnotatedWith("org.springframework.test.annotation.DirtiesContext")
                .because("Indiscriminate @DirtiesContext destroys the Spring ContextCache and causes 45-minute CI build bloat.");

        rule.check(importedClasses);
    }

    @Test
    @DisplayName("Vector 6: ArchUnit - Controllers must never directly access Repositories")
    void controllersMustNotAccessRepositoriesRule() {
        ArchRule rule = noClasses()
                .that().areAnnotatedWith(RestController.class)
                .should().dependOnClassesThat().areAnnotatedWith(Repository.class)
                .because("Controllers must delegate to the Service layer to ensure transaction and security boundary encapsulation.");

        rule.check(importedClasses);
    }
}
