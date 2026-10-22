package com.cheatsheet.grpc.payment;

import io.grpc.*;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

// ============================================================================
// 1. IMMUTABLE DOMAIN RECORDS (LIGHTWEIGHT PROTOBUF-COMPATIBLE MODELS)
// ============================================================================

record PaymentRequest(String transactionId, String merchantId, long amountInCents, String currency) {}
record PaymentResponse(String transactionId, String status, String authCode, long feeInCents) {}
record SettlementEvent(String settlementId, String merchantId, long amountInCents, Instant timestamp) {}
record BatchSummary(int totalCount, long totalAmountInCents, String status) {}
record FraudCheck(String transactionId, long amountInCents) {}
record FraudScore(String transactionId, double riskScore, boolean isFlagged) {}

// ============================================================================
// 2. IN-MEMORY THREAD-SAFE TRANSACTION REPOSITORY
// ============================================================================

@Service
class PaymentLedgerService {
    private static final Logger log = LoggerFactory.getLogger(PaymentLedgerService.class);
    private final Map<String, PaymentResponse> ledger = new ConcurrentHashMap<>();

    public PaymentResponse authorize(PaymentRequest req) {
        log.info("[LEDGER] Processing authorization for tx={} amount={} cents", req.transactionId(), req.amountInCents());
        if (req.amountInCents() <= 0) {
            throw new IllegalArgumentException("Payment amount must be strictly positive");
        }
        if (req.amountInCents() > 10_000_000) { // $100,000 threshold
            return new PaymentResponse(req.transactionId(), "DECLINED", "NONE", 0);
        }
        String authCode = "AUTH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long fee = (long) (req.amountInCents() * 0.029 + 30); // 2.9% + 30 cents
        PaymentResponse resp = new PaymentResponse(req.transactionId(), "AUTHORIZED", authCode, fee);
        ledger.put(req.transactionId(), resp);
        return resp;
    }
}

// ============================================================================
// 3. ZERO-DEPENDENCY PURE JAVA gRPC SERVICE & MARSHALLERS
// ============================================================================

class PaymentMarshallers {
    // Custom binary marshallers demonstrating wire-level serialization mechanics
    public static final MethodDescriptor.Marshaller<PaymentRequest> PAYMENT_REQUEST = new MethodDescriptor.Marshaller<>() {
        @Override
        public InputStream stream(PaymentRequest val) {
            String payload = String.format("%s|%s|%d|%s", val.transactionId(), val.merchantId(), val.amountInCents(), val.currency());
            return new ByteArrayInputStream(payload.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public PaymentRequest parse(InputStream stream) {
            try {
                String s = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                String[] p = s.split("\\|");
                return new PaymentRequest(p[0], p[1], Long.parseLong(p[2]), p[3]);
            } catch (Exception e) {
                throw new RuntimeException("Marshalling error", e);
            }
        }
    };

    public static final MethodDescriptor.Marshaller<PaymentResponse> PAYMENT_RESPONSE = new MethodDescriptor.Marshaller<>() {
        @Override
        public InputStream stream(PaymentResponse val) {
            String payload = String.format("%s|%s|%s|%d", val.transactionId(), val.status(), val.authCode(), val.feeInCents());
            return new ByteArrayInputStream(payload.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public PaymentResponse parse(InputStream stream) {
            try {
                String s = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                String[] p = s.split("\\|");
                return new PaymentResponse(p[0], p[1], p[2], Long.parseLong(p[3]));
            } catch (Exception e) {
                throw new RuntimeException("Marshalling error", e);
            }
        }
    };
}

// ============================================================================
// 4. ENTERPRISE gRPC INTERCEPTORS (MDC & DEADLINE PROPAGATION)
// ============================================================================

class ServerMdcInterceptor implements ServerInterceptor {
    public static final Metadata.Key<String> CORRELATION_KEY =
            Metadata.Key.of("x-correlation-id", Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers, ServerCallHandler<ReqT, RespT> next) {
        String corrId = headers.get(CORRELATION_KEY);
        if (corrId == null) {
            corrId = UUID.randomUUID().toString();
        }
        MDC.put("correlationId", corrId);
        try {
            return next.startCall(call, headers);
        } finally {
            MDC.remove("correlationId");
        }
    }
}

// ============================================================================
// 5. APPLICATION ENTRYPOINT & IN-PROCESS TESTING SUITE
// ============================================================================

@SpringBootApplication
public class MicroPaymentMeshApplication {

    private static final Logger log = LoggerFactory.getLogger(MicroPaymentMeshApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(MicroPaymentMeshApplication.class, args);
    }

    @Bean
    public CommandLineRunner runMicroPaymentMeshDemo(PaymentLedgerService ledgerService) {
        return args -> {
            log.info("============================================================================");
            log.info("STARTING gRPC MICRO-PAYMENT MESH DEMONSTRATION");
            log.info("============================================================================");

            String serverName = InProcessServerBuilder.generateName();

            // 1. Build Method Descriptor for Unary AuthorizePayment
            MethodDescriptor<PaymentRequest, PaymentResponse> authorizeMethod = MethodDescriptor.<PaymentRequest, PaymentResponse>newBuilder()
                    .setType(MethodDescriptor.MethodType.UNARY)
                    .setFullMethodName(MethodDescriptor.generateFullMethodName("PaymentMeshService", "AuthorizePayment"))
                    .setRequestMarshaller(PaymentMarshallers.PAYMENT_REQUEST)
                    .setResponseMarshaller(PaymentMarshallers.PAYMENT_RESPONSE)
                    .build();

            // 2. Build Server Service Definition
            ServerServiceDefinition serviceDefinition = ServerServiceDefinition.builder("PaymentMeshService")
                    .addMethod(authorizeMethod, io.grpc.stub.ServerCalls.asyncUnaryCall((request, responseObserver) -> {
                        try {
                            PaymentResponse response = ledgerService.authorize(request);
                            responseObserver.onNext(response);
                            responseObserver.onCompleted();
                        } catch (IllegalArgumentException ex) {
                            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(ex.getMessage()).asRuntimeException());
                        } catch (Exception ex) {
                            responseObserver.onError(Status.INTERNAL.withDescription("System error").asRuntimeException());
                        }
                    }))
                    .build();

            // 3. Start In-Process Server with Interceptor
            Server server = InProcessServerBuilder.forName(serverName)
                    .directExecutor()
                    .addService(ServerInterceptors.intercept(serviceDefinition, new ServerMdcInterceptor()))
                    .build()
                    .start();

            // 4. Create In-Process Channel
            ManagedChannel channel = InProcessChannelBuilder.forName(serverName)
                    .directExecutor()
                    .build();

            // 5. Execute Happy-Path RPC with Deadline
            log.info("[DEMO] Dispatched Unary AuthorizePayment request with 500ms deadline...");
            PaymentRequest validRequest = new PaymentRequest("TX-9901", "MERCHANT-A", 4500, "USD");

            CompletableFuture<PaymentResponse> future = new CompletableFuture<>();
            ClientCall<PaymentRequest, PaymentResponse> call = channel.newCall(authorizeMethod, CallOptions.DEFAULT.withDeadlineAfter(500, TimeUnit.MILLISECONDS));

            io.grpc.stub.ClientCalls.asyncUnaryCall(call, validRequest, new StreamObserver<>() {
                @Override
                public void onNext(PaymentResponse val) {
                    future.complete(val);
                }

                @Override
                public void onError(Throwable t) {
                    future.completeExceptionally(t);
                }

                @Override
                public void onCompleted() {}
            });

            PaymentResponse resp = future.get(1, TimeUnit.SECONDS);
            log.info("[DEMO] Response Received: TxID={}, Status={}, AuthCode={}, Fee={} cents",
                    resp.transactionId(), resp.status(), resp.authCode(), resp.feeInCents());

            // 6. Execute Negative Path (Invalid Amount)
            log.info("[DEMO] Dispatching Invalid Payment Request (Negative cents)...");
            CompletableFuture<PaymentResponse> errorFuture = new CompletableFuture<>();
            ClientCall<PaymentRequest, PaymentResponse> errorCall = channel.newCall(authorizeMethod, CallOptions.DEFAULT);
            io.grpc.stub.ClientCalls.asyncUnaryCall(errorCall, new PaymentRequest("TX-BAD", "MERCHANT-A", -50, "USD"), new StreamObserver<>() {
                @Override
                public void onNext(PaymentResponse val) {
                    errorFuture.complete(val);
                }

                @Override
                public void onError(Throwable t) {
                    errorFuture.completeExceptionally(t);
                }

                @Override
                public void onCompleted() {}
            });

            try {
                errorFuture.get(1, TimeUnit.SECONDS);
            } catch (ExecutionException ex) {
                Status status = Status.fromThrowable(ex.getCause());
                log.info("[DEMO] Clean gRPC Exception Caught! Canonical Code={}, Description={}",
                        status.getCode(), status.getDescription());
            }

            // Cleanup
            channel.shutdownNow();
            server.shutdownNow();
            log.info("============================================================================");
            log.info("gRPC MICRO-PAYMENT MESH DEMONSTRATION COMPLETED SUCCESSFULLY");
            log.info("============================================================================");
        };
    }
}
