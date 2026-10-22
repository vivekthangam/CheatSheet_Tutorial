package com.cheatsheet.graphql.catalog;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.scalars.ExtendedScalars;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.graphql.data.method.annotation.SubscriptionMapping;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// ============================================================================
// 1. DOMAIN MODELS & RECORDS
// ============================================================================

record Product(String id, String sku, String title, BigDecimal price, String brandId) {}
record Brand(String id, String name, String country) {}
record Review(String id, String productId, int rating, String comment, Instant createdAt) {}
record StockUpdate(String sku, int newStock, Instant timestamp) {}
record CreateProductInput(@NotBlank String sku, @NotBlank String title, @Positive BigDecimal price, @NotBlank String brandId) {}

// ============================================================================
// 2. ENTERPRISE REPOSITORY LAYER (IN-MEMORY THREAD-SAFE DEMONSTRATION)
// ============================================================================

@Service
class CatalogDataService {
    private final Map<String, Product> products = new ConcurrentHashMap<>();
    private final Map<String, Brand> brands = new ConcurrentHashMap<>();
    private final Map<String, List<Review>> reviewsByProduct = new ConcurrentHashMap<>();

    public CatalogDataService() {
        // Seed initial enterprise catalog data
        brands.put("B1", new Brand("B1", "Apple Inc.", "USA"));
        brands.put("B2", new Brand("B2", "Sony Electronics", "Japan"));

        products.put("P100", new Product("P100", "IPHONE-15", "iPhone 15 Pro", new BigDecimal("999.00"), "B1"));
        products.put("P200", new Product("P200", "SONY-WH1000", "Sony WH-1000XM5", new BigDecimal("399.00"), "B2"));

        reviewsByProduct.put("P100", List.of(
                new Review("R1", "P100", 5, "Incredible titanium design and camera!", Instant.now()),
                new Review("R2", "P100", 4, "Great battery, but runs slightly warm under load.", Instant.now())
        ));
        reviewsByProduct.put("P200", List.of(
                new Review("R3", "P200", 5, "Industry-leading active noise cancellation.", Instant.now())
        ));
    }

    public Optional<Product> findProductById(String id) {
        return Optional.ofNullable(products.get(id));
    }

    public List<Product> findAllProducts() {
        return new ArrayList<>(products.values());
    }

    public Optional<Brand> findBrandById(String brandId) {
        return Optional.ofNullable(brands.get(brandId));
    }

    public List<Review> findReviewsForProduct(String productId) {
        return reviewsByProduct.getOrDefault(productId, List.of());
    }

    public Product saveProduct(CreateProductInput input) {
        String id = "P" + (products.size() + 100);
        Product p = new Product(id, input.sku(), input.title(), input.price(), input.brandId());
        products.put(id, p);
        return p;
    }
}

// ============================================================================
// 3. GRAPHQL CONTROLLER (QUERY, MUTATION, BATCHMAPPING & SUBSCRIPTIONS)
// ============================================================================

@Controller
class CatalogGraphQLController {

    private static final Logger log = LoggerFactory.getLogger(CatalogGraphQLController.class);

    private final CatalogDataService dataService;
    // Thread-safe multicast sink for real-time stock event streaming
    private final Sinks.Many<StockUpdate> stockSink = Sinks.many().multicast().onBackpressureBuffer();

    public CatalogGraphQLController(CatalogDataService dataService) {
        this.dataService = dataService;
    }

    // 1. Root Query: productById(id: ID!): Product
    @QueryMapping
    public Optional<Product> productById(@Argument String id) {
        log.info("[QUERY] Fetching product by id={}", id);
        return dataService.findProductById(id);
    }

    // 2. Root Query: products: [Product!]!
    @QueryMapping
    public List<Product> products() {
        log.info("[QUERY] Fetching all catalog products");
        return dataService.findAllProducts();
    }

    // 3. Child Field Resolver: Resolves 'brand' on 'Product'
    @SchemaMapping(typeName = "Product", field = "brand")
    public Optional<Brand> brand(Product product) {
        return dataService.findBrandById(product.brandId());
    }

    // 4. CRITICAL BATCH MAPPING: Eliminates N+1 query problem for Product.reviews
    @BatchMapping(typeName = "Product", field = "reviews")
    public Map<Product, List<Review>> reviews(List<Product> products) {
        log.info("[BATCH-MAPPING] Batch-resolving reviews for {} products in single execution tick", products.size());
        Map<Product, List<Review>> resultMap = new HashMap<>();
        for (Product product : products) {
            resultMap.put(product, dataService.findReviewsForProduct(product.id()));
        }
        return resultMap;
    }

    // 5. Root Mutation: createProduct(input: CreateProductInput!): Product!
    @MutationMapping
    public Product createProduct(@Argument("input") CreateProductInput input) {
        log.info("[MUTATION] Creating new product SKU={}", input.sku());
        return dataService.saveProduct(input);
    }

    // 6. Root Mutation: updateStock(sku: String!, newStock: Int!): StockUpdate!
    @MutationMapping
    public StockUpdate updateStock(@Argument String sku, @Argument int newStock) {
        StockUpdate update = new StockUpdate(sku, newStock, Instant.now());
        stockSink.tryEmitNext(update); // Broadcast to active subscribers
        return update;
    }

    // 7. Root Subscription: stockAlerts(sku: String!): StockUpdate!
    @SubscriptionMapping
    public Flux<StockUpdate> stockAlerts(@Argument String sku) {
        log.info("[SUBSCRIPTION] Client subscribed to stock updates for SKU={}", sku);
        return stockSink.asFlux()
                .filter(update -> update.sku().equalsIgnoreCase(sku))
                .timeout(Duration.ofMinutes(30)); // Prevent zombie session leaks
    }
}

// ============================================================================
// 4. SECURITY, OBSERVABILITY & ERROR HANDLING CONFIGURATION
// ============================================================================

@Configuration
class GraphQlInfrastructureConfig {

    private static final Logger log = LoggerFactory.getLogger(GraphQlInfrastructureConfig.class);

    // 1. Enforce Max Query Depth Defense (Blocks recursive denial-of-service queries)
    @Bean
    public MaxQueryDepthInstrumentation maxQueryDepthInstrumentation() {
        return new MaxQueryDepthInstrumentation(7);
    }

    // 2. Custom Scalar Registration for BigDecimal
    @Bean
    public RuntimeWiringConfigurer runtimeWiringConfigurer() {
        return wiringBuilder -> wiringBuilder.scalar(ExtendedScalars.GraphQLBigDecimal);
    }

    // 3. Global Request Interceptor: Propagates correlation tokens and MDC
    @Bean
    public WebGraphQlInterceptor correlationMdcInterceptor() {
        return (request, chain) -> {
            String correlationId = request.getHeaders().getFirst("X-Correlation-ID");
            if (correlationId == null) {
                correlationId = UUID.randomUUID().toString();
            }
            final String finalCorrId = correlationId;
            MDC.put("correlationId", finalCorrId);

            request.configureExecutionInput((executionInput, builder) ->
                    builder.graphQLContext(Map.of("correlationId", finalCorrId)).build()
            );

            return chain.next(request).doFinally(signalType -> MDC.clear());
        };
    }

    // 4. Global Exception Resolver: Sanitizes internal errors to RFC-7807 Error Graphs
    @Bean
    public DataFetcherExceptionResolverAdapter customExceptionResolver() {
        return new DataFetcherExceptionResolverAdapter() {
            @Override
            protected GraphQLError resolveToSingleError(Throwable ex, graphql.schema.DataFetchingEnvironment env) {
                log.error("[GRAPHQL-ERROR] Uncaught resolver exception at path={}: {}",
                        env.getExecutionStepInfo().getPath(), ex.getMessage(), ex);

                return GraphqlErrorBuilder.newError(env)
                        .message("An internal service error occurred. Please quote tracking ID.")
                        .errorType(ErrorType.INTERNAL_ERROR)
                        .extensions(Map.of("timestamp", Instant.now().toString()))
                        .build();
            }
        };
    }
}

// ============================================================================
// 5. APPLICATION ENTRYPOINT
// ============================================================================

@SpringBootApplication
public class OmnichannelCatalogApplication {
    public static void main(String[] args) {
        SpringApplication.run(OmnichannelCatalogApplication.class, args);
    }
}
