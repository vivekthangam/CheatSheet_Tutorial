# Module 02: Rust Web Frameworks — `hyper`, `Axum` + `Tower`, `Actix-Web`, `Tonic` (gRPC), `Serde` & `SQLx`

> **Prerequisites**: [Module 01: Rust Basics, Ownership, Lifetimes, Traits](./01_rust_basics_ownership_lifetimes_traits.md).
> **Companion References**:
> - [Rust Master Guide](../systems-languages/rust_master_guide.md)
> - [Rust Technical Terms Master Guide](../systems-languages/rust_technical_terms_master_guide.md)
> - [Rust Mastery Roadmap](./00_README_rust_roadmap.md)

---

## 1. How Web Servers Work in Rust: Plain-English & Java Bridge

### 1.1 Plain-English Explanation FIRST

Every web framework—whether Spring Boot, Express, FastAPI, or Axum—is just a **pipeline that turns bytes on a TCP socket into a response**:
1. **Accept a TCP connection** from the operating system (`TcpListener`).
2. **Parse HTTP/1.1 or HTTP/2** headers and body bytes (`hyper`).
3. **Run middleware** (logging, authentication, rate limiting, timeouts, CORS) around your business logic (`Tower`).
4. **Route & extract** URL path params, query strings, and JSON bodies into strongly typed structs (`Axum` or `Actix-Web`).
5. **Query a database** (`SQLx` or `Diesel`) and **serialize** the result back to JSON (`Serde`) or Protobuf (`Tonic`/`prost`).

Why is Rust's web stack so fast and memory-efficient compared to JVM/Python/Node?
- **No Reflection**: Spring Boot scans `@RestController` annotations at startup using reflection and builds dynamic proxies. Rust's `Axum`, `Serde`, and `Tonic` generate all routing, JSON parsing, and Protobuf code **at compile time**. Startup takes **2–10 milliseconds** instead of 5–20 seconds.
- **No Garbage Collector**: A typical Rust Axum + SQLx microservice uses **8–25 MB of RSS RAM** under load (vs 300 MB–1.5 GB for a Spring Boot JVM container) with **flat P99.9 tail latency** (zero GC stop-the-world pauses).
- **Zero-Copy & Streaming by Default**: Request bodies are streamed directly from kernel sockets into `Serde` or `prost` buffers without allocating intermediate `String`s everywhere.

---

### 1.2 For Java Developers SECOND

| Spring Boot / Java Ecosystem | Rust Web Ecosystem | Key Architectural Difference |
|---|---|---|
| **Tomcat / Jetty / Netty** | `hyper` (built on `tokio::net::TcpListener`) | `hyper` is a pure-Rust async HTTP/1.1 & HTTP/2 engine |
| **Spring Web / Spring WebFlux** | `Axum` (Tokio team) or `Actix-Web` | `Axum` has zero macros on handlers and composes directly with `Tower` |
| **Servlet `Filter` / Spring `OncePerRequestFilter` / AOP** | `tower::Layer` & `tower::Service` | **Protocol-agnostic** middleware! The *exact same* Tower rate-limiter or timeout works for both Axum REST AND Tonic gRPC |
| **Spring `@Autowired` / IoC Container** | `State<Arc<AppState>>` (Axum) / `web::Data<T>` (Actix) | Explicit dependency injection via function arguments; missing dependency = **compile error**, not runtime `NoSuchBeanDefinitionException` |
| **Jackson (`ObjectMapper`)** | `Serde` (`serde_json`) | Compile-time `#[derive(Serialize, Deserialize)]`; 5x–10x faster, zero reflection |
| **gRPC-Java (`grpc-netty`)** | `Tonic` + `prost` | Runs on `hyper` + `tower` natively; `.proto` compiled via `build.rs` |
| **JPA / Hibernate / Spring Data** | `SQLx` (async, compile-time checked SQL) or `Diesel` (type-safe DSL) | `SQLx` verifies your raw SQL syntax and column types against PostgreSQL/MySQL **at compile time**! |

---

## 2. Level 0: Without a Framework (`TcpListener` & Raw `hyper`)

Before using `Axum`, understanding what happens *underneath* demystifies every compiler error you will ever see.

### 2.1 Raw `std::net::TcpListener` (Blocking Thread-Per-Connection)
This is the simplest possible HTTP server in pure Rust `std`—no crates, no async:
```rust
use std::io::{BufRead, BufReader, Write};
use std::net::{TcpListener, TcpStream};
use std::thread;

fn handle_client(mut stream: TcpStream) {
    let mut reader = BufReader::new(&stream);
    let mut request_line = String::new();
    if reader.read_line(&mut request_line).is_err() {
        return;
    }

    let body = if request_line.starts_with("GET /health ") {
        r#"{"status":"ok"}"#
    } else {
        r#"{"error":"not found"}"#
    };

    let status = if request_line.starts_with("GET /health ") {
        "200 OK"
    } else {
        "404 Not Found"
    };

    let response = format!(
        "HTTP/1.1 {status}\r\nContent-Type: application/json\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{body}",
        body.len()
    );
    let _ = stream.write_all(response.as_bytes());
}

fn run_raw_tcp() -> std::io::Result<()> {
    let listener = TcpListener::bind("127.0.0.1:8080")?;
    for stream in listener.incoming() {
        if let Ok(stream) = stream {
            thread::spawn(|| handle_client(stream));
        }
    }
    Ok(())
}
```
**Why we don't stop here**:
1. Spawning 1 OS thread per connection breaks down at ~10,000 concurrent connections (each OS thread reserves ~2–8 MB of virtual stack memory).
2. Manually parsing HTTP/1.1 chunked encoding, keep-alive pipelining, header smuggling protection, and HTTP/2 binary framing is notoriously error-prone.

### 2.2 Raw `hyper` v1 (Async HTTP/1.1 & HTTP/2 Engine)
`hyper` is the low-level HTTP engine powering both `Axum` and `Tonic`. In `hyper` v1:
- `hyper` handles **HTTP framing, keep-alive, HTTP/2 multiplexing, and body streaming**.
- You provide a `hyper::service::service_fn` that takes `Request<Incoming>` and returns `Result<Response<Full<Bytes>>, Infallible>`.

```rust
use bytes::Bytes;
use http_body_util::Full;
use hyper::server::conn::http1;
use hyper::service::service_fn;
use hyper::{Request, Response, StatusCode};
use hyper_util::rt::TokioIo;
use std::convert::Infallible;
use std::net::SocketAddr;
use tokio::net::TcpListener;

async fn raw_hyper_handler(
    req: Request<hyper::body::Incoming>,
) -> Result<Response<Full<Bytes>>, Infallible> {
    let resp = match (req.method().as_str(), req.uri().path()) {
        ("GET", "/health") => Response::builder()
            .status(StatusCode::OK)
            .header("content-type", "application/json")
            .body(Full::new(Bytes::from_static(br#"{"status":"ok"}"#)))
            .unwrap(),
        _ => Response::builder()
            .status(StatusCode::NOT_FOUND)
            .body(Full::new(Bytes::from_static(b"Not Found")))
            .unwrap(),
    };
    Ok(resp)
}

pub async fn start_raw_hyper() -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
    let addr = SocketAddr::from(([127, 0, 0, 1], 8080));
    let listener = TcpListener::bind(addr).await?;

    loop {
        let (stream, _) = listener.accept().await?;
        let io = TokioIo::new(stream);
        tokio::task::spawn(async move {
            if let Err(err) = http1::Builder::new()
                .serve_connection(io, service_fn(raw_hyper_handler))
                .await
            {
                eprintln!("hyper connection error: {err}");
            }
        });
    }
}
```
Notice how `hyper` gives you raw speed and zero magic, **but** you still have to manually match URLs, parse query params, deserialize JSON bodies, and handle errors. That is why **`Axum` + `Tower`** exists!

---

## 3. `Axum` + `Tower` (`Service` & `Layer` Architecture)

### 3.1 Plain-English Explanation FIRST

**`Axum`** is an ergonomic web framework built by the Tokio team directly on top of **`hyper`** and **`Tower`**.
Think of **`Tower`** as **industrial Lego bricks for request/response pipelines**:
- Every brick in `Tower` implements **one single trait**: `tower::Service<Request>`.
  It means: *"Give me a `Request`, tell me when you're ready (`poll_ready`), and I'll give you back a `Future` that resolves to `Result<Response, Error>`."*
- A **`tower::Layer`** is a **wrapper brick** (middleware): it wraps an inner `Service` to add behavior before/after the request—like timeouts, rate limiting, retries, compression, or tracing.

Because `Axum` routers, handlers, and `Tonic` gRPC services **all implement `tower::Service`**, you get an entire ecosystem of battle-tested middleware (`tower-http`) for free—with **zero** framework-specific plugin traits!

### 3.2 For Java Developers SECOND

In Spring Boot, you have `HandlerInterceptor`, `OncePerRequestFilter`, and `WebFilter`—each tied to Servlet or WebFlux.
In Rust `Axum`:
- **Handlers are just `async fn`s**: No `@GetMapping` or `@RequestBody` annotations. You declare what you need in the function parameters (`State`, `Path`, `Query`, `Json`), and `Axum` extracts them at compile time.
- **Extractors (`FromRequestParts` vs `FromRequest`)**:
  - Extractors that only read headers/URL/state (`Path`, `Query`, `HeaderMap`, `State`) implement **`FromRequestParts`** and can appear in **any order**.
  - Extractors that **consume the HTTP body stream** (`Json<T>`, `String`, `Bytes`) implement **`FromRequest`** and **MUST be the LAST parameter** in your handler! (Because a network stream can only be consumed once!)

```rust
use axum::{
    extract::{Path, Query, State},
    http::StatusCode,
    response::IntoResponse,
    routing::{get, post},
    Json, Router,
};
use serde::{Deserialize, Serialize};
use std::sync::Arc;

#[derive(Clone)]
struct AppState {
    service_name: String,
}

#[derive(Deserialize)]
struct Pagination {
    page: Option<u32>,
    limit: Option<u32>,
}

#[derive(Deserialize)]
struct CreateOrderReq {
    sku: String,
    qty: u32,
}

#[derive(Serialize)]
struct OrderResp {
    order_id: u64,
    sku: String,
    qty: u32,
    handled_by: String,
}

// `Path`, `Query`, `State` implement `FromRequestParts` (any order!).
// `Json<CreateOrderReq>` implements `FromRequest` (MUST be last!).
async fn create_order(
    State(state): State<Arc<AppState>>,
    Path(tenant_id): Path<String>,
    Query(pag): Query<Pagination>,
    Json(payload): Json<CreateOrderReq>,
) -> Result<(StatusCode, Json<OrderResp>), (StatusCode, String)> {
    if payload.qty == 0 {
        return Err((StatusCode::BAD_REQUEST, "qty must be > 0".into()));
    }
    let _page = pag.page.unwrap_or(1);
    Ok((
        StatusCode::CREATED,
        Json(OrderResp {
            order_id: 9001,
            sku: payload.sku,
            qty: payload.qty,
            handled_by: format!("{} ({})", state.service_name, tenant_id),
        }),
    ))
}

pub fn build_router(state: Arc<AppState>) -> Router {
    Router::new()
        .route("/tenants/{tenant_id}/orders", post(create_order))
        .route("/health", get(|| async { StatusCode::OK }))
        .with_state(state)
}
```

---

### 3.3 Deep Technical Internals: `tower::Service`, `poll_ready` & `Layer` Composition

Let's look at the actual `tower::Service` trait definition—it is the heart of Rust's networked ecosystem:
```rust,ignore
pub trait Service<Request> {
    type Response;
    type Error;
    type Future: Future<Output = Result<Self::Response, Self::Error>>;

    /// Backpressure check! Returns `Poll::Ready(Ok(()))` when the service
    /// has capacity to accept a request (e.g., DB pool slot or rate-limit token).
    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>>;

    /// Process the request. Must only be called AFTER `poll_ready` returned Ready!
    fn call(&mut self, req: Request) -> Self::Future;
}
```

#### Why `poll_ready` Matters (Built-in Backpressure!)
In Spring/Tomcat, if 10,000 requests arrive when your DB pool has 10 connections, all 10,000 threads block inside `dataSource.getConnection()`.
In `Tower`:
- A rate-limiter or concurrency-limiter checks its token bucket inside `poll_ready`.
- If no capacity is available, `poll_ready` returns `Poll::Pending` **before `call(req)` is even invoked**—propagating backpressure all the way up to the TCP accept loop without allocating a request future!

#### Writing a Custom `Tower` Middleware (`Layer` + `Service`)
While `axum::middleware::from_fn` is great for simple route middleware, writing a real `tower::Layer` works across Axum **and** Tonic:
```rust
use std::task::{Context, Poll};
use std::pin::Pin;
use std::future::Future;
use tower::{Layer, Service};

#[derive(Clone)]
pub struct RequestTimerLayer;

impl<S> Layer<S> for RequestTimerLayer {
    type Service = RequestTimerService<S>;

    fn layer(&self, inner: S) -> Self::Service {
        RequestTimerService { inner }
    }
}

#[derive(Clone)]
pub struct RequestTimerService<S> {
    inner: S,
}

impl<S, Req> Service<Req> for RequestTimerService<S>
where
    S: Service<Req>,
    S::Future: Send + 'static,
{
    type Response = S::Response;
    type Error = S::Error;
    type Future = Pin<Box<dyn Future<Output = Result<Self::Response, Self::Error>> + Send>>;

    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>> {
        self.inner.poll_ready(cx)
    }

    fn call(&mut self, req: Req) -> Self::Future {
        let start = std::time::Instant::now();
        let fut = self.inner.call(req);
        Box::pin(async move {
            let res = fut.await;
            tracing::debug!(elapsed_us = start.elapsed().as_micros(), "request completed");
            res
        })
    }
}
```
Notice `Router::layer(...)` wraps **bottom-to-top** (the last `.layer()` called is the *outermost* layer that runs first on incoming requests!). Use `tower::ServiceBuilder::new().layer(A).layer(B)` so layers read **top-to-bottom** (`A` runs first, then `B`).

---

## 4. `Actix-Web` vs `Axum`: Architecture & Trade-Offs

### 4.1 Plain-English Explanation FIRST

**`Actix-Web`** is Rust's battle-tested, ultra-high-throughput web framework that predates `Axum`.
While `Axum` uses **Tokio's work-stealing multi-threaded runtime** (tasks can migrate between CPU cores), `Actix-Web` uses a **thread-per-core `LocalSet` architecture**:
- `HttpServer::new(|| App::new()...)` runs the factory closure **once per CPU core**.
- Each worker thread has its own single-threaded `actix_rt` event loop. Requests stay pinned to the thread that accepted them—**zero cross-thread task migration, zero `Send` requirement on handlers!**

### 4.2 Actix-Web Idiomatic Example
```rust,ignore
use actix_web::{get, post, web, App, HttpResponse, HttpServer, Responder};
use serde::{Deserialize, Serialize};
use std::sync::atomic::{AtomicU64, Ordering};

struct AppMetrics {
    requests: AtomicU64,
}

#[derive(Deserialize)]
struct EchoInput {
    message: String,
}

#[derive(Serialize)]
struct EchoOutput {
    echo: String,
    total_requests: u64,
}

#[get("/health")]
async fn health() -> impl Responder {
    HttpResponse::Ok().json(serde_json::json!({ "status": "ok" }))
}

#[post("/echo")]
async fn echo(
    data: web::Data<AppMetrics>,
    payload: web::Json<EchoInput>,
) -> impl Responder {
    let count = data.requests.fetch_add(1, Ordering::Relaxed) + 1;
    HttpResponse::Ok().json(EchoOutput {
        echo: payload.into_inner().message,
        total_requests: count,
    })
}

#[actix_web::main]
async fn main() -> std::io::Result<()> {
    // Created ONCE outside the closure so all worker threads share the same Arc!
    let metrics = web::Data::new(AppMetrics {
        requests: AtomicU64::new(0),
    });

    HttpServer::new(move || {
        App::new()
            .app_data(metrics.clone())
            .service(health)
            .service(echo)
    })
    .bind(("0.0.0.0", 8080))?
    .run()
    .await
}
```

### 4.3 `Axum` vs `Actix-Web` Decision Matrix

| Dimension | `Axum` | `Actix-Web` |
|---|---|---|
| **Runtime Model** | Tokio work-stealing (`Send` futures) | Thread-per-core (`LocalSet`, `!Send` OK) |
| **Middleware Ecosystem** | `Tower` (`tower-http`, shared with `Tonic`) | Actix-specific `Transform` / `Service` traits |
| **Routing Style** | Pure functions (`Router::new().route(...)`) | Proc-macros (`#[get("/path")]`) or `.route(...)` |
| **Compile-time Ergonomics** | Very clean; `#[debug_handler]` macro gives crystal-clear extractor errors | Fast, mature, slightly more verbose `Transform` boilerplate |
| **Raw Throughput** | Top-tier (~100k–500k+ req/s depending on workload) | Marginally higher on pure CPU-bound/in-memory microbenchmarks |
| **When to Choose** | **Default choice** for new microservices, REST+gRPC hybrids, and Tokio stacks | Teams already on Actix or needing thread-local `!Send` resources |

---

## 5. `Tonic` (gRPC over HTTP/2 + Protobuf)

### 5.1 Plain-English Explanation FIRST

REST + JSON is human-readable, **but** JSON repeats field names (`"user_id": 42`) on every payload and requires parsing text into numbers.
**gRPC** uses **Protocol Buffers (Protobuf)**—a compact binary format—over **HTTP/2** (multiplexed streams on a single TCP connection, bidirectional streaming, built-in deadlines/cancellation).

**`Tonic`** is Rust's premier gRPC library. Just like `Axum`, `Tonic` sits directly on top of **`hyper`** and **`Tower`**:
1. You write a `.proto` contract file (`service InventoryService { rpc CheckStock (...) returns (...); }`).
2. A **`build.rs`** script runs `tonic_build` during `cargo build`, generating strongly typed Rust structs (`prost`) and an `async_trait` server/client stub.
3. You implement that trait—and can attach the **exact same `Tower` layers** (auth, rate-limiting, tracing) as your `Axum` REST server!

### 5.2 For Java Developers SECOND

| gRPC-Java (`grpc-netty` + `protobuf-java`) | Rust `Tonic` + `prost` |
|---|---|
| Generates heavy mutable Builder classes (`OrderRequest.newBuilder()...build()`) | Generates clean, plain Rust structs (`OrderRequest { sku: "...".into(), qty: 2 }`) |
| `StreamObserver<T>` callback hell for server/bidi streaming | Idiomatic `tokio_stream::Stream<Item = Result<T, Status>>` (`async/await`) |
| `ServerInterceptor` (gRPC-specific) | `tonic::service::Interceptor` OR any **`tower::Layer`**! |

### 5.3 Complete `Tonic` Unary + Server-Streaming Example

#### `proto/inventory.proto`
```protobuf
syntax = "proto3";
package inventory.v1;

service InventoryService {
  rpc CheckStock (StockRequest) returns (StockResponse);
  rpc WatchStockUpdates (StockRequest) returns (stream StockResponse);
}

message StockRequest {
  string sku = 1;
}

message StockResponse {
  string sku = 1;
  uint32 available = 2;
}
```

#### `build.rs`
```rust,ignore
fn main() -> Result<(), Box<dyn std::error::Error>> {
    tonic_build::compile_protos("proto/inventory.proto")?;
    Ok(())
}
```

#### Implementing the Service & Interceptor
```rust,ignore
use std::pin::Pin;
use tokio_stream::{wrappers::ReceiverStream, Stream};
use tonic::{Request, Response, Status};

pub mod pb {
    tonic::include_proto!("inventory.v1");
}

use pb::inventory_service_server::{InventoryService, InventoryServiceServer};
use pb::{StockRequest, StockResponse};

#[derive(Default)]
pub struct MyInventoryService;

#[tonic::async_trait]
impl InventoryService for MyInventoryService {
    async fn check_stock(
        &self,
        request: Request<StockRequest>,
    ) -> Result<Response<StockResponse>, Status> {
        let req = request.into_inner();
        if req.sku.is_empty() {
            return Err(Status::invalid_argument("sku cannot be empty"));
        }
        Ok(Response::new(StockResponse {
            sku: req.sku,
            available: 42,
        }))
    }

    type WatchStockUpdatesStream =
        Pin<Box<dyn Stream<Item = Result<StockResponse, Status>> + Send>>;

    async fn watch_stock_updates(
        &self,
        request: Request<StockRequest>,
    ) -> Result<Response<Self::WatchStockUpdatesStream>, Status> {
        let sku = request.into_inner().sku;
        let (tx, rx) = tokio::sync::mpsc::channel(16);

        tokio::spawn(async move {
            for qty in [42_u32, 41, 40] {
                if tx.send(Ok(StockResponse { sku: sku.clone(), available: qty })).await.is_err() {
                    break; // Client disconnected!
                }
                tokio::time::sleep(std::time::Duration::from_secs(1)).await;
            }
        });

        Ok(Response::new(Box::pin(ReceiverStream::new(rx))))
    }
}
```

---

## 6. `Serde` Deep Dive: Zero-Copy & Tagged Enums

### 6.1 Plain-English Explanation FIRST

In Java, `Jackson` uses **runtime reflection** to inspect class fields, read `@JsonProperty` annotations, and call getters/setters.
In Rust, **`Serde`** (`SERialize / DEserialize`) has **zero runtime reflection**:
- `#[derive(Serialize, Deserialize)]` generates specialized Rust code at **compile time** for your exact struct.
- It decouples **data structure** (`serde`) from **data format** (`serde_json`, `serde_yaml`, `toml`, `bincode`, `rmp-serde` MessagePack).

### 6.2 Production `Serde` Patterns You Need Every Day

#### 1. Zero-Copy Deserialization (`#[serde(borrow)]`)
If you parse a 10 MB JSON payload into `&'a str` fields instead of `String`, `serde_json` points directly into the input buffer—**zero heap allocations for strings!**
```rust
use serde::Deserialize;
use std::borrow::Cow;

#[derive(Deserialize, Debug)]
struct LogEvent<'a> {
    #[serde(borrow)]
    service: &'a str, // Points straight into input JSON slice if no escapes!
    #[serde(borrow)]
    message: Cow<'a, str>, // Borrows when unescaped, allocates only if `\n` or `\"` escapes exist!
    status: u16,
}
```

#### 2. Discriminated Unions (Tagged Enums) & Field Attributes
```rust
use serde::{Deserialize, Serialize};

#[derive(Debug, Serialize, Deserialize)]
#[serde(tag = "event_type", rename_all = "snake_case")]
pub enum WebhookEvent {
    PaymentSucceeded {
        #[serde(rename = "txId")]
        tx_id: String,
        amount_cents: u64,
    },
    PaymentFailed {
        reason: String,
        #[serde(default)] // Uses `false` if omitted in JSON!
        retryable: bool,
    },
}
// Serializes to: {"event_type":"payment_succeeded","txId":"tx_1","amount_cents":500}
```

#### 3. Never Expose Internal Fields (`#[serde(skip_serializing)]`)
- `#[serde(skip_serializing)]` on `password_hash: String` ensures secrets are **never** serialized in API responses.
- `#[serde(deny_unknown_fields)]` rejects typos in config/API payloads instead of silently ignoring unknown keys.

---

## 7. `SQLx` (Compile-Time Checked SQL) vs `Diesel`

### 7.1 Plain-English Explanation FIRST

In Java JPA/Hibernate or MyBatis, if you write a typo in a SQL query (`SELECT emial FROM users`), you don't find out until **that exact line runs in QA or production**!
**`SQLx`** solves this in a mind-blowing way:
- `SQLx` is an **async, pure-Rust SQL toolkit** (not an ORM).
- When you use the **`sqlx::query!`** or **`sqlx::query_as!`** macro, **`SQLx` connects to your Postgres/MySQL/SQLite database AT COMPILE TIME**, runs `PREPARE` on your SQL string, and verifies:
  1. The SQL syntax is valid.
  2. Every table and column name actually exists.
  3. Every bind parameter (`$1`, `$2`) and returned column matches your Rust struct's exact types (including `NULL`ability -> `Option<T>`!).

*"Wait—what about CI/CD pipelines that don't have a live Postgres database during `docker build`?"*
`SQLx` has **Offline Mode (`cargo sqlx prepare`)**: it saves the verified query metadata into a `.sqlx/` JSON directory committed to Git, so `SQLX_OFFLINE=true cargo build` compiles with full type safety and **zero database connection**!

### 7.2 For Java Developers SECOND

| Java Persistence | Rust `SQLx` | Rust `Diesel` |
|---|---|---|
| **JPA / Hibernate** (ORM, dirty-checking, lazy loading N+1 traps) | **Not an ORM**: explicit SQL + `PgPool` + `FromRow` | **Type-safe DSL ORM**: schema macro generates Rust query builders |
| **Flyway / Liquibase** | `sqlx::migrate!("./migrations")` (embedded into binary!) | `diesel_migrations` |
| **HikariCP** | `sqlx::postgres::PgPoolOptions` (built-in async pool) | `diesel-async` + `deadpool` / `bb8` |
| **Runtime SQL errors** | **Compile-time SQL errors** via `query!` / `query_as!` | **Compile-time DSL errors** via traits |

### 7.3 `SQLx` Production Patterns: Pool, `query_as!`, Transactions & Migrations

```rust,ignore
use sqlx::{postgres::PgPoolOptions, PgPool, FromRow};
use uuid::Uuid;

#[derive(Debug, FromRow, serde::Serialize)]
pub struct OrderRow {
    pub id: Uuid,
    pub tenant_id: String,
    pub amount_cents: i64, // Postgres BIGINT maps to i64
    pub notes: Option<String>, // Nullable column MUST be Option<T>!
}

pub async fn init_db(database_url: &str) -> Result<PgPool, sqlx::Error> {
    let pool = PgPoolOptions::new()
        .max_connections(20)
        .min_connections(2)
        .acquire_timeout(std::time::Duration::from_secs(3))
        .connect(database_url)
        .await?;

    // Run embedded migrations automatically on startup!
    sqlx::migrate!("./migrations").run(&pool).await?;
    Ok(pool)
}

pub async fn create_order_tx(
    pool: &PgPool,
    tenant_id: &str,
    amount_cents: i64,
) -> Result<OrderRow, sqlx::Error> {
    // Begin an ACID transaction; if dropped without `.commit()`, it AUTOMATICALLY rolls back!
    let mut tx = pool.begin().await?;

    let row = sqlx::query_as!(
        OrderRow,
        r#"
        INSERT INTO orders (id, tenant_id, amount_cents, notes)
        VALUES ($1, $2, $3, NULL)
        RETURNING id, tenant_id, amount_cents, notes
        "#,
        Uuid::new_v4(),
        tenant_id,
        amount_cents
    )
    .fetch_one(&mut *tx)
    .await?;

    tx.commit().await?;
    Ok(row)
}
```
Notice the RAII safety on `let mut tx = pool.begin().await?;`: if *any* `?` returns an error before `tx.commit().await?`, `tx` is dropped and **`SQLx` automatically issues `ROLLBACK`**!

---

## 8. Production War Room: 6 Web Framework RCAs

### RCA #1: Axum Handler Fails to Compile (`FromRequest` Body Extractor Ordering)
- **Symptom**: `error[E0277]: the trait bound fn(...) -> ...: Handler<_, _> is not satisfied` on an `async fn` handler with `Json<T>` and `Path<String>`.
- **Root Cause**: Developer put `Json(body): Json<Req>` *before* `Path(id): Path<String>`. Because `Json` consumes the streaming HTTP body (`FromRequest`), it must be the **last** argument; only `FromRequestParts` extractors (`Path`, `Query`, `HeaderMap`, `State`) can precede it.
- **Fix**: Move `Json(body)` to the final parameter position (and add `#[axum::debug_handler]` during development for pinpoint error messages).

### RCA #2: `tower::limit::RateLimitLayer` Fails to Clone in Axum `.layer()`
- **Symptom**: `Router::new().layer(RateLimitLayer::new(100, Duration::from_secs(1)))` fails with `the trait Clone is not implemented for RateLimit<Route>`.
- **Root Cause**: Axum requires `Route` services to be `Clone`, whereas `tower::limit::RateLimit` is `!Clone` (it holds stateful token-bucket counters directly) and expects `poll_ready` backpressure.
- **Fix**: Wrap stateful `!Clone` Tower services in **`tower::buffer::BufferLayer`** (or `HandleErrorLayer` + `BufferLayer`) OR use `tower_governor` for per-IP HTTP rate limiting!

### RCA #3: `SQLx` Docker Build Fails With `DATABASE_URL must be set`
- **Symptom**: `cargo test` passed locally, but `docker build` crashed inside `sqlx::query!` macro expansion.
- **Root Cause**: `sqlx::query!` tries to connect to Postgres during `cargo build`, which isn't running inside the isolated Docker build stage.
- **Fix**: Run `cargo sqlx prepare --workspace` locally to generate `.sqlx/`, commit `.sqlx/` to Git, and set `ENV SQLX_OFFLINE=true` in the `Dockerfile`.

### RCA #4: Blocking CPU/Sync Code Inside Axum Handler Freezes All Endpoints
- **Symptom**: Adding a `bcrypt::hash(password, 12)` or `std::fs::read` call inside an Axum `async fn` caused `/health` probes to time out (504) under 50 concurrent logins.
- **Root Cause**: `bcrypt` takes ~250 ms of synchronous CPU work without yielding at `.await`, starving all other Tokio tasks scheduled on that worker thread.
- **Fix**: Offload CPU-heavy or blocking I/O work onto Tokio's dedicated blocking pool via `tokio::task::spawn_blocking(move || bcrypt::hash(...)).await?`.

### RCA #5: Actix-Web `web::Data` Created *Inside* `HttpServer::new(|| ...)` Closure
- **Symptom**: In-memory counters and DB pools were duplicated `N` times (once per CPU core), causing `N * max_connections` to exhaust Postgres `max_connections`!
- **Root Cause**: `HttpServer::new(|| App::new().app_data(web::Data::new(create_pool())))` executes the closure **once per worker thread**.
- **Fix**: Construct `let pool = web::Data::new(create_pool());` **outside** `HttpServer::new(move || ...)` and `.clone()` the `web::Data` (`Arc`) inside each worker.

### RCA #6: Tonic gRPC Connections Silently Dropped by AWS ALB / NLB After 60s Idle
- **Symptom**: Long-lived gRPC clients hit `Status::Unavailable("transport error")` after 60 seconds of inactivity.
- **Root Cause**: Cloud load balancers (AWS NLB/ALB) silently close idle TCP sockets without sending RST/FIN, and HTTP/2 `PING` keep-alives were disabled by default.
- **Fix**: Enable HTTP/2 keep-alive pings on both `Server::builder().http2_keepalive_interval(Some(Duration::from_secs(20)))` and `Endpoint::http2_keep_alive_interval(...)`.

---

## 9. Real-Time Project: Production Axum + SQLx + Tower Rate-Limited REST & gRPC API

This production template runs **both** an **Axum REST API** (port `8080`) and a **Tonic gRPC API** (port `50051`) inside the **same binary**, sharing a single `PgPool`, a custom **Tower token-bucket rate limiter**, structured `tracing`, unified error mapping, and graceful `SIGTERM` shutdown.

### Project Structure
```text
orders_service/
├── Cargo.toml
├── build.rs
├── migrations/
│   └── 0001_create_orders.sql
├── proto/
│   └── orders.proto
└── src/
    ├── main.rs
    ├── error.rs
    ├── db.rs
    ├── rate_limit.rs
    ├── rest.rs
    └── grpc.rs
```

### `Cargo.toml`
```toml
[package]
name = "orders_service"
version = "0.1.0"
edition = "2021"

[dependencies]
axum = "0.8"
tokio = { version = "1", features = ["full", "signal"] }
tower = { version = "0.5", features = ["timeout", "limit", "buffer"] }
tower-http = { version = "0.6", features = ["trace", "cors", "limit"] }
tonic = "0.12"
prost = "0.13"
serde = { version = "1", features = ["derive"] }
serde_json = "1"
sqlx = { version = "0.8", features = ["runtime-tokio", "tls-rustls", "postgres", "uuid", "chrono"] }
uuid = { version = "1", features = ["v4", "serde"] }
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter", "json"] }

[build-dependencies]
tonic-build = "0.12"
```

### `migrations/0001_create_orders.sql`
```sql
CREATE TABLE IF NOT EXISTS orders (
    id UUID PRIMARY KEY,
    tenant_id TEXT NOT NULL,
    sku TEXT NOT NULL,
    qty INTEGER NOT NULL CHECK (qty > 0),
    amount_cents BIGINT NOT NULL CHECK (amount_cents >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_orders_tenant ON orders (tenant_id, created_at DESC);
```

### `proto/orders.proto`
```protobuf
syntax = "proto3";
package orders.v1;

service OrdersRpc {
  rpc CreateOrder (CreateOrderRequest) returns (OrderReply);
  rpc GetOrder (GetOrderRequest) returns (OrderReply);
}

message CreateOrderRequest {
  string tenant_id = 1;
  string sku = 2;
  uint32 qty = 3;
  int64 amount_cents = 4;
}

message GetOrderRequest {
  string id = 1;
}

message OrderReply {
  string id = 1;
  string tenant_id = 2;
  string sku = 3;
  uint32 qty = 4;
  int64 amount_cents = 5;
}
```

### `build.rs`
```rust,ignore
fn main() -> Result<(), Box<dyn std::error::Error>> {
    tonic_build::compile_protos("proto/orders.proto")?;
    Ok(())
}
```

### `src/error.rs` (Unified Error Type for Both Axum REST & Tonic gRPC!)
```rust,ignore
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};
use axum::Json;
use serde::Serialize;

#[derive(Debug)]
pub enum ApiError {
    Validation(String),
    NotFound(String),
    RateLimited,
    Database(sqlx::Error),
}

impl From<sqlx::Error> for ApiError {
    fn from(err: sqlx::Error) -> Self {
        match err {
            sqlx::Error::RowNotFound => ApiError::NotFound("record not found".into()),
            other => ApiError::Database(other),
        }
    }
}

#[derive(Serialize)]
struct ErrorBody {
    error: &'static str,
    message: String,
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let (status, code, msg) = match self {
            ApiError::Validation(m) => (StatusCode::BAD_REQUEST, "validation_error", m),
            ApiError::NotFound(m) => (StatusCode::NOT_FOUND, "not_found", m),
            ApiError::RateLimited => (
                StatusCode::TOO_MANY_REQUESTS,
                "rate_limited",
                "rate limit exceeded".into(),
            ),
            ApiError::Database(e) => {
                tracing::error!(error = %e, "database failure");
                (
                    StatusCode::INTERNAL_SERVER_ERROR,
                    "internal_error",
                    "internal database error".into(),
                )
            }
        };

        (status, Json(ErrorBody { error: code, message: msg })).into_response()
    }
}

impl From<ApiError> for tonic::Status {
    fn from(err: ApiError) -> Self {
        match err {
            ApiError::Validation(m) => tonic::Status::invalid_argument(m),
            ApiError::NotFound(m) => tonic::Status::not_found(m),
            ApiError::RateLimited => tonic::Status::resource_exhausted("rate limit exceeded"),
            ApiError::Database(e) => {
                tracing::error!(error = %e, "grpc database failure");
                tonic::Status::internal("internal database error")
            }
        }
    }
}
```

### `src/db.rs`
```rust,ignore
use sqlx::{FromRow, PgPool};
use uuid::Uuid;

use crate::error::ApiError;

#[derive(Debug, Clone, FromRow, serde::Serialize)]
pub struct OrderRecord {
    pub id: Uuid,
    pub tenant_id: String,
    pub sku: String,
    pub qty: i32,
    pub amount_cents: i64,
}

pub async fn insert_order(
    pool: &PgPool,
    tenant_id: &str,
    sku: &str,
    qty: u32,
    amount_cents: i64,
) -> Result<OrderRecord, ApiError> {
    if tenant_id.trim().is_empty() || sku.trim().is_empty() {
        return Err(ApiError::Validation("tenant_id and sku are required".into()));
    }
    if qty == 0 || amount_cents < 0 {
        return Err(ApiError::Validation("qty must be > 0 and amount >= 0".into()));
    }

    let id = Uuid::new_v4();
    let rec = sqlx::query_as!(
        OrderRecord,
        r#"
        INSERT INTO orders (id, tenant_id, sku, qty, amount_cents)
        VALUES ($1, $2, $3, $4, $5)
        RETURNING id, tenant_id, sku, qty, amount_cents
        "#,
        id,
        tenant_id,
        sku,
        qty as i32,
        amount_cents
    )
    .fetch_one(pool)
    .await?;

    Ok(rec)
}

pub async fn find_order(pool: &PgPool, id: Uuid) -> Result<OrderRecord, ApiError> {
    let rec = sqlx::query_as!(
        OrderRecord,
        r#"SELECT id, tenant_id, sku, qty, amount_cents FROM orders WHERE id = $1"#,
        id
    )
    .fetch_one(pool)
    .await?;

    Ok(rec)
}
```

### `src/rate_limit.rs` (Clone-Safe `Tower` Token-Bucket Middleware)
```rust,ignore
use axum::http::StatusCode;
use axum::response::{IntoResponse, Response};
use std::future::Future;
use std::pin::Pin;
use std::sync::{Arc, Mutex};
use std::task::{Context, Poll};
use std::time::Instant;
use tower::{Layer, Service};

#[derive(Clone)]
pub struct TokenBucketLayer {
    state: Arc<Mutex<BucketState>>,
}

struct BucketState {
    tokens: f64,
    capacity: f64,
    refill_per_sec: f64,
    last_refill: Instant,
}

impl TokenBucketLayer {
    pub fn new(capacity: u32, refill_per_sec: f64) -> Self {
        Self {
            state: Arc::new(Mutex::new(BucketState {
                tokens: capacity as f64,
                capacity: capacity as f64,
                refill_per_sec,
                last_refill: Instant::now(),
            })),
        }
    }

    fn try_acquire(&self) -> bool {
        let mut guard = self.state.lock().expect("bucket lock");
        let now = Instant::now();
        let elapsed = now.duration_since(guard.last_refill).as_secs_f64();
        guard.tokens = (guard.tokens + elapsed * guard.refill_per_sec).min(guard.capacity);
        guard.last_refill = now;

        if guard.tokens >= 1.0 {
            guard.tokens -= 1.0;
            true
        } else {
            false
        }
    }
}

impl<S> Layer<S> for TokenBucketLayer {
    type Service = TokenBucketService<S>;
    fn layer(&self, inner: S) -> Self::Service {
        TokenBucketService {
            inner,
            limiter: self.clone(),
        }
    }
}

#[derive(Clone)]
pub struct TokenBucketService<S> {
    inner: S,
    limiter: TokenBucketLayer,
}

impl<S, Req> Service<Req> for TokenBucketService<S>
where
    S: Service<Req, Response = Response> + Clone + Send + 'static,
    S::Future: Send + 'static,
{
    type Response = Response;
    type Error = S::Error;
    type Future = Pin<Box<dyn Future<Output = Result<Self::Response, Self::Error>> + Send>>;

    fn poll_ready(&mut self, cx: &mut Context<'_>) -> Poll<Result<(), Self::Error>> {
        self.inner.poll_ready(cx)
    }

    fn call(&mut self, req: Req) -> Self::Future {
        if !self.limiter.try_acquire() {
            return Box::pin(async move {
                Ok((StatusCode::TOO_MANY_REQUESTS, "rate limit exceeded").into_response())
            });
        }
        let fut = self.inner.call(req);
        Box::pin(fut)
    }
}
```

### `src/rest.rs` & `src/grpc.rs`
```rust,ignore
// src/rest.rs
use axum::{
    extract::{Path, State},
    http::StatusCode,
    routing::{get, post},
    Json, Router,
};
use serde::Deserialize;
use sqlx::PgPool;
use std::time::Duration;
use tower::ServiceBuilder;
use tower_http::{limit::RequestBodyLimitLayer, trace::TraceLayer};
use uuid::Uuid;

use crate::db::{find_order, insert_order, OrderRecord};
use crate::error::ApiError;
use crate::rate_limit::TokenBucketLayer;

#[derive(Deserialize)]
pub struct CreateOrderPayload {
    pub tenant_id: String,
    pub sku: String,
    pub qty: u32,
    pub amount_cents: i64,
}

async fn create_order_handler(
    State(pool): State<PgPool>,
    Json(body): Json<CreateOrderPayload>,
) -> Result<(StatusCode, Json<OrderRecord>), ApiError> {
    let rec = insert_order(&pool, &body.tenant_id, &body.sku, body.qty, body.amount_cents).await?;
    Ok((StatusCode::CREATED, Json(rec)))
}

async fn get_order_handler(
    State(pool): State<PgPool>,
    Path(id): Path<Uuid>,
) -> Result<Json<OrderRecord>, ApiError> {
    let rec = find_order(&pool, id).await?;
    Ok(Json(rec))
}

pub fn router(pool: PgPool, limiter: TokenBucketLayer) -> Router {
    let middleware = ServiceBuilder::new()
        .layer(TraceLayer::new_for_http())
        .layer(RequestBodyLimitLayer::new(1024 * 1024)) // 1 MB max body!
        .layer(limiter)
        .timeout(Duration::from_secs(10));

    Router::new()
        .route("/health", get(|| async { StatusCode::OK }))
        .route("/v1/orders", post(create_order_handler))
        .route("/v1/orders/{id}", get(get_order_handler))
        .layer(middleware)
        .with_state(pool)
}
```

```rust,ignore
// src/grpc.rs
use sqlx::PgPool;
use tonic::{Request, Response, Status};
use uuid::Uuid;

use crate::db::{find_order, insert_order};

pub mod pb {
    tonic::include_proto!("orders.v1");
}

use pb::orders_rpc_server::OrdersRpc;
use pb::{CreateOrderRequest, GetOrderRequest, OrderReply};

pub struct OrdersGrpcService {
    pub pool: PgPool,
}

#[tonic::async_trait]
impl OrdersRpc for OrdersGrpcService {
    async fn create_order(
        &self,
        request: Request<CreateOrderRequest>,
    ) -> Result<Response<OrderReply>, Status> {
        let req = request.into_inner();
        let rec = insert_order(
            &self.pool,
            &req.tenant_id,
            &req.sku,
            req.qty,
            req.amount_cents,
        )
        .await
        .map_err(Status::from)?;

        Ok(Response::new(OrderReply {
            id: rec.id.to_string(),
            tenant_id: rec.tenant_id,
            sku: rec.sku,
            qty: rec.qty as u32,
            amount_cents: rec.amount_cents,
        }))
    }

    async fn get_order(
        &self,
        request: Request<GetOrderRequest>,
    ) -> Result<Response<OrderReply>, Status> {
        let id = Uuid::parse_str(&request.into_inner().id)
            .map_err(|_| Status::invalid_argument("invalid uuid"))?;
        let rec = find_order(&self.pool, id).await.map_err(Status::from)?;

        Ok(Response::new(OrderReply {
            id: rec.id.to_string(),
            tenant_id: rec.tenant_id,
            sku: rec.sku,
            qty: rec.qty as u32,
            amount_cents: rec.amount_cents,
        }))
    }
}
```

### `src/main.rs` (Dual REST + gRPC Server With Graceful Shutdown)
```rust,ignore
mod db;
mod error;
mod grpc;
mod rate_limit;
mod rest;

use sqlx::postgres::PgPoolOptions;
use std::net::SocketAddr;
use std::time::Duration;
use tonic::transport::Server as TonicServer;

use grpc::pb::orders_rpc_server::OrdersRpcServer;
use grpc::OrdersGrpcService;
use rate_limit::TokenBucketLayer;

async fn shutdown_signal() {
    let ctrl_c = async {
        tokio::signal::ctrl_c()
            .await
            .expect("failed to install Ctrl+C handler");
    };

    #[cfg(unix)]
    let terminate = async {
        tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate())
            .expect("failed to install SIGTERM handler")
            .recv()
            .await;
    };
    #[cfg(not(unix))]
    let terminate = std::future::pending::<()>();

    tokio::select! {
        _ = ctrl_c => {},
        _ = terminate => {},
    }
    tracing::info!("shutdown signal received, draining connections");
}

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    tracing_subscriber::fmt()
        .json()
        .with_env_filter("info,orders_service=debug")
        .init();

    let db_url = std::env::var("DATABASE_URL")
        .unwrap_or_else(|_| "postgres://postgres:postgres@localhost:5432/orders".into());

    let pool = PgPoolOptions::new()
        .max_connections(20)
        .acquire_timeout(Duration::from_secs(3))
        .connect(&db_url)
        .await?;

    sqlx::migrate!("./migrations").run(&pool).await?;

    let limiter = TokenBucketLayer::new(100, 50.0);
    let rest_app = rest::router(pool.clone(), limiter);
    let rest_listener = tokio::net::TcpListener::bind("0.0.0.0:8080").await?;

    let grpc_addr: SocketAddr = "0.0.0.0:50051".parse()?;
    let grpc_service = OrdersRpcServer::new(OrdersGrpcService { pool });

    let rest_fut = axum::serve(rest_listener, rest_app)
        .with_graceful_shutdown(shutdown_signal());

    let grpc_fut = TonicServer::builder()
        .http2_keepalive_interval(Some(Duration::from_secs(20)))
        .add_service(grpc_service)
        .serve_with_shutdown(grpc_addr, shutdown_signal());

    tracing::info!("listening: REST=0.0.0.0:8080, gRPC=0.0.0.0:50051");
    tokio::try_join!(
        async { rest_fut.await.map_err(Box::<dyn std::error::Error>::from) },
        async { grpc_fut.await.map_err(Box::<dyn std::error::Error>::from) },
    )?;

    Ok(())
}
```

---

## 10. `Diesel` ORM Deep Dive & `SQLx` vs `Diesel`

### 10.1 Plain-English Explanation FIRST

While **`SQLx`** lets you write raw SQL strings and checks them against your live DB at compile time, **`Diesel`** takes the opposite approach: it gives you a **strongly typed Rust DSL (Domain-Specific Language)** that generates SQL for you—much like **jOOQ** in Java!

In `Diesel`:
- A `diesel print-schema` CLI generates a `schema.rs` file with `table! { orders (id) { ... } }` macros.
- If you try to compare an integer column `orders::qty` with a string `"abc"`, or join two unrelated tables without an `allow_tables_to_appear_in_same_query!`, **it fails to compile before ever touching a database!**

### 10.2 `Diesel` Example (`schema.rs` + Type-Safe Query)
```rust,ignore
// src/schema.rs (generated by `diesel print-schema`)
diesel::table! {
    orders (id) {
        id -> Uuid,
        tenant_id -> Text,
        sku -> Text,
        qty -> Int4,
        amount_cents -> Int8,
    }
}

// src/repo.rs
use diesel::prelude::*;
use crate::schema::orders;

#[derive(Queryable, Selectable, serde::Serialize)]
#[diesel(table_name = orders)]
pub struct Order {
    pub id: uuid::Uuid,
    pub tenant_id: String,
    pub sku: String,
    pub qty: i32,
    pub amount_cents: i64,
}

#[derive(Insertable)]
#[diesel(table_name = orders)]
pub struct NewOrder<'a> {
    pub id: uuid::Uuid,
    pub tenant_id: &'a str,
    pub sku: &'a str,
    pub qty: i32,
    pub amount_cents: i64,
}

pub fn list_large_orders(
    conn: &mut PgConnection,
    tenant: &str,
    min_cents: i64,
) -> QueryResult<Vec<Order>> {
    orders::table
        .filter(orders::tenant_id.eq(tenant))
        .filter(orders::amount_cents.ge(min_cents))
        .order(orders::amount_cents.desc())
        .limit(50)
        .select(Order::as_select())
        .load(conn)
}
```

### 10.3 `SQLx` vs `Diesel` — Which Should You Choose?

| Criterion | `SQLx` | `Diesel` (with `diesel-async`) |
|---|---|---|
| **Query style** | Raw SQL (`SELECT ... WHERE ...`) | Type-safe Rust DSL (`.filter(...).select(...)`) |
| **Async native?** | **Yes** (built for Tokio/async-std from day 1) | Sync by default; async via `diesel-async` crate |
| **Complex SQL (CTEs, window functions, JSONB)** | **Trivial**—just write Postgres SQL | Requires `sql_query(...)` escape hatch |
| **Dynamic `WHERE` filters (10 optional search params)** | Requires `QueryBuilder` (loses `query!` compile-time check) | **Shines!** `.into_boxed()` composes dynamic filters with full type safety |
| **Compile-time DB needed?** | Yes (or `.sqlx` offline cache) | **No!** Checks against `schema.rs` only |

---

## 11. Custom Auth Extractors, SSE, WebSockets & Streaming Uploads in Axum

### 11.1 Custom `FromRequestParts` Extractor (Zero-Boilerplate JWT Auth)

In Spring Boot, you inject `@AuthenticationPrincipal UserPrincipal user` into controller methods.
In `Axum`, you implement **`FromRequestParts<S>`** on your `AuthUser` struct! Any handler that adds `user: AuthUser` to its parameters **automatically enforces authentication and rejects unauthenticated requests with `401 Unauthorized`** before the handler body even runs!

```rust,ignore
use axum::{
    extract::FromRequestParts,
    http::{header::AUTHORIZATION, request::Parts, StatusCode},
};

#[derive(Debug, Clone)]
pub struct AuthUser {
    pub user_id: String,
    pub role: String,
}

impl<S> FromRequestParts<S> for AuthUser
where
    S: Send + Sync,
{
    type Rejection = (StatusCode, &'static str);

    async fn from_request_parts(parts: &mut Parts, _state: &S) -> Result<Self, Self::Rejection> {
        let auth_header = parts
            .headers
            .get(AUTHORIZATION)
            .and_then(|v| v.to_str().ok())
            .ok_or((StatusCode::UNAUTHORIZED, "missing Authorization header"))?;

        let token = auth_header
            .strip_prefix("Bearer ")
            .ok_or((StatusCode::UNAUTHORIZED, "expected Bearer token"))?;

        // In production: verify JWT signature & expiry using `jsonwebtoken` crate!
        if token == "invalid" || token.is_empty() {
            return Err((StatusCode::UNAUTHORIZED, "invalid token"));
        }

        Ok(AuthUser {
            user_id: "usr_123".into(),
            role: "admin".into(),
        })
    }
}

// Usage in any handler:
async fn protected_route(user: AuthUser) -> String {
    format!("Hello {}, role={}", user.user_id, user.role)
}
```
Notice how clean that is: **zero middleware ordering bugs**, **zero thread-local `SecurityContextHolder`**, and if a route doesn't take `AuthUser`, it doesn't pay the auth cost!

### 11.2 Server-Sent Events (SSE) for Real-Time Streaming
```rust,ignore
use axum::response::sse::{Event, KeepAlive, Sse};
use futures_util::stream::{self, Stream};
use std::{convert::Infallible, time::Duration};
use tokio_stream::StreamExt as _;

pub async fn sse_metrics() -> Sse<impl Stream<Item = Result<Event, Infallible>>> {
    let stream = stream::repeat_with(|| {
        Event::default()
            .event("heartbeat")
            .data(r#"{"active_conns":42}"#)
    })
    .map(Ok)
    .throttle(Duration::from_secs(2));

    Sse::new(stream).keep_alive(KeepAlive::default())
}
```

### 11.3 Streaming Large Uploads Without OOM (No Buffering in RAM!)
Never accept `Bytes` or `String` for a 5 GB file upload—that buffers the entire file in RAM! Instead, extract `axum::extract::BodyStream` (or `Multipart`) and stream chunks directly to disk or S3:
```rust,ignore
use axum::body::Body;
use axum::http::StatusCode;
use futures_util::StreamExt;
use tokio::io::AsyncWriteExt;

pub async fn stream_upload(body: Body) -> Result<StatusCode, (StatusCode, String)> {
    let mut stream = body.into_data_stream();
    let mut file = tokio::fs::File::create("/tmp/upload.bin")
        .await
        .map_err(|e| (StatusCode::INTERNAL_SERVER_ERROR, e.to_string()))?;

    while let Some(chunk_res) = stream.next().await {
        let chunk = chunk_res.map_err(|e| (StatusCode::BAD_REQUEST, e.to_string()))?;
        file.write_all(&chunk)
            .await
            .map_err(|e| (StatusCode::INTERNAL_SERVER_ERROR, e.to_string()))?;
    }
    file.flush()
        .await
        .map_err(|e| (StatusCode::INTERNAL_SERVER_ERROR, e.to_string()))?;

    Ok(StatusCode::CREATED)
}
```
Memory usage stays **constant (~64 KB)** regardless of whether the user uploads 10 MB or 50 GB!

---

## 12. Integration Testing (`oneshot`, `#[sqlx::test]`) & Production Hardening

### 12.1 Zero-Port HTTP Integration Testing With `tower::ServiceExt::oneshot`
In Spring Boot, `@SpringBootTest(webEnvironment = RANDOM_PORT)` boots a real Tomcat socket.
In `Axum`, because `Router` implements `tower::Service<Request<Body>>`, you can test your entire routing, middleware, serialization, and error handling stack **in-memory with zero TCP sockets** in **< 1 millisecond**:

```rust,ignore
#[cfg(test)]
mod tests {
    use axum::{
        body::Body,
        http::{Request, StatusCode},
    };
    use http_body_util::BodyExt;
    use tower::ServiceExt; // provides `.oneshot()`

    #[tokio::test]
    async fn health_endpoint_returns_200() {
        let app = super::build_test_router();

        let response = app
            .oneshot(
                Request::builder()
                    .uri("/health")
                    .body(Body::empty())
                    .unwrap(),
            )
            .await
            .unwrap();

        assert_eq!(response.status(), StatusCode::OK);
        let body = response.into_body().collect().await.unwrap().to_bytes();
        assert_eq!(&body[..], b"");
    }
}
```

### 12.2 Ephemeral Isolated Postgres Tests With `#[sqlx::test]`
`#[sqlx::test]` automatically creates a **fresh temporary database** per test, runs your `./migrations/`, injects a `PgPool`, and drops the database when the test finishes—allowing 100% parallel DB tests with zero shared-state flakiness!
```rust,ignore
#[sqlx::test(migrations = "./migrations")]
async fn creates_and_fetches_order(pool: sqlx::PgPool) {
    let created = crate::db::insert_order(&pool, "acme", "sku_1", 2, 1500)
        .await
        .expect("insert order");
    let fetched = crate::db::find_order(&pool, created.id)
        .await
        .expect("find order");
    assert_eq!(fetched.sku, "sku_1");
}
```

### 12.3 Bonus Production War Room RCAs

#### RCA #7: `CorsLayer::permissive()` Deployed to Production API
- **Symptom**: Security audit flagged that any malicious third-party website could make credentialed cross-origin requests to the admin API.
- **Root Cause**: Developer copied `tower_http::cors::CorsLayer::permissive()` from a local prototype into `main.rs`, allowing `Access-Control-Allow-Origin: *` and all methods/headers.
- **Fix**: Explicitly whitelist `AllowOrigin::list(["https://app.acme.com".parse().unwrap()])`, specific HTTP methods, and allowed headers.

#### RCA #8: Unbounded JSON Body OOM Crash
- **Symptom**: Single malformed 800 MB POST request crashed a 512 MB Kubernetes pod with OOMKill (`Exit Code 137`).
- **Root Cause**: Custom `Bytes` / `Body` extractor without `RequestBodyLimitLayer` (or overriding `DefaultBodyLimit::disable()` globally).
- **Fix**: Keep Axum's default 2 MB `DefaultBodyLimit` (or enforce `RequestBodyLimitLayer::new(1024 * 1024)` in `Tower`) on JSON endpoints, and stream large file uploads to disk/object storage.

### 12.4 Production Hardening Checklist for Rust Web Services
1. **Use `rustls` instead of OpenSSL**: Pure-Rust TLS (`tls-rustls`) eliminates C `libssl.so` CVEs and makes musl static Docker builds trivial.
2. **Enforce timeouts at every boundary**: `tower::timeout::TimeoutLayer` on HTTP handlers + `acquire_timeout` on `PgPool` + `statement_timeout` in Postgres.
3. **Propagate `x-request-id`**: Use `tower_http::request_id::SetRequestIdLayer` + `PropagateRequestIdLayer` + `tracing::info_span!`.
4. **Always implement graceful shutdown**: Drain in-flight HTTP/gRPC requests on `SIGTERM` before closing `PgPool`.
5. **Run `SQLX_OFFLINE=true`** in CI/Docker builds with committed `.sqlx/` query metadata.

---

## 13. Outbound HTTP Clients (`reqwest`), Connection Pooling & Retries

### 13.1 Plain-English Explanation FIRST

A Rust microservice rarely lives alone—it calls payment gateways, auth providers, or downstream APIs.
In Rust, the standard async HTTP client is **`reqwest`** (built on top of `hyper` and `rustls`).

**The #1 `reqwest` Mistake**:
Calling `reqwest::Client::new()` or `reqwest::get(url)` **inside** your request handler!
Every `reqwest::Client` owns an internal **HTTP/1.1 & HTTP/2 connection pool and TLS session cache**. Creating a new `Client` per request forces a fresh TCP 3-way handshake + TLS handshake on every call and can exhaust ephemeral ports (`TIME_WAIT`) under load.
**Fix**: Create **one** `reqwest::Client` at startup, store it in `AppState` (cloning `reqwest::Client` is an `O(1)` `Arc` bump!), and reuse it across all handlers.

### 13.2 For Java Developers SECOND

| Java HTTP Client | Rust `reqwest::Client` |
|---|---|
| `java.net.http.HttpClient` / `WebClient` (singleton bean) | `reqwest::Client` stored in `AppState` (internally `Arc`-wrapped, `Clone` is cheap) |
| `RestTemplate` (blocking) | `reqwest::blocking::Client` (never use inside `async fn`—blocks Tokio worker!) |

### 13.3 Production `reqwest::Client` Configuration & Exponential Backoff
```rust,ignore
use reqwest::Client;
use std::time::Duration;

pub fn build_http_client() -> Result<Client, reqwest::Error> {
    Client::builder()
        .connect_timeout(Duration::from_secs(2))
        .timeout(Duration::from_secs(10)) // Total request + body timeout
        .pool_max_idle_per_host(32)
        .pool_idle_timeout(Duration::from_secs(90))
        .user_agent("orders-service/1.0")
        .build()
}

pub async fn fetch_with_retry(client: &Client, url: &str) -> Result<String, reqwest::Error> {
    let mut attempt = 0_u32;
    loop {
        match client.get(url).send().await {
            Ok(resp) if resp.status().is_server_error() && attempt < 3 => {
                attempt += 1;
                let backoff = Duration::from_millis(100 * 2_u64.pow(attempt));
                tokio::time::sleep(backoff).await;
            }
            Ok(resp) => return resp.error_for_status()?.text().await,
            Err(e) if (e.is_timeout() || e.is_connect()) && attempt < 3 => {
                attempt += 1;
                let backoff = Duration::from_millis(100 * 2_u64.pow(attempt));
                tokio::time::sleep(backoff).await;
            }
            Err(e) => return Err(e),
        }
    }
}
```

---

## 14. WebSockets in `Axum` + `tokio::sync::broadcast` Hub

### 14.1 Plain-English Explanation FIRST

HTTP is request-response; **WebSockets** upgrade an HTTP/1.1 connection into a **persistent, full-duplex (two-way) pipe** where both server and client can push messages at any time.
In `Axum`, a WebSocket handler splits the socket into a **`sender`** (`SplitSink`) and **`receiver`** (`SplitStream`) so two concurrent tasks can read from the client and broadcast to all connected clients simultaneously without blocking each other.

### 14.2 Complete Multi-Client WebSocket Broadcast Hub
```rust,ignore
use axum::{
    extract::{
        ws::{Message, WebSocket, WebSocketUpgrade},
        State,
    },
    response::IntoResponse,
    routing::get,
    Router,
};
use futures_util::{SinkExt, StreamExt};
use std::sync::Arc;
use tokio::sync::broadcast;

#[derive(Clone)]
pub struct WsHub {
    tx: broadcast::Sender<String>,
}

impl WsHub {
    pub fn new(capacity: usize) -> Self {
        let (tx, _) = broadcast::channel(capacity);
        Self { tx }
    }
}

pub async fn ws_upgrade(
    ws: WebSocketUpgrade,
    State(hub): State<Arc<WsHub>>,
) -> impl IntoResponse {
    ws.on_upgrade(move |socket| handle_socket(socket, hub))
}

async fn handle_socket(socket: WebSocket, hub: Arc<WsHub>) {
    let (mut sender, mut receiver) = socket.split();
    let mut rx = hub.tx.subscribe();

    // Task 1: Forward broadcast messages -> this WebSocket client
    let mut send_task = tokio::spawn(async move {
        while let Ok(msg) = rx.recv().await {
            if sender.send(Message::Text(msg.into())).await.is_err() {
                break; // Client disconnected
            }
        }
    });

    // Task 2: Read incoming messages from this client -> broadcast to all
    let tx = hub.tx.clone();
    let mut recv_task = tokio::spawn(async move {
        while let Some(Ok(Message::Text(text))) = receiver.next().await {
            let _ = tx.send(text.to_string());
        }
    });

    // Wait for EITHER task to finish (disconnect or error), then abort the other!
    tokio::select! {
        _ = (&mut send_task) => recv_task.abort(),
        _ = (&mut recv_task) => send_task.abort(),
    }
}

pub fn ws_router() -> Router {
    let hub = Arc::new(WsHub::new(256));
    Router::new().route("/ws", get(ws_upgrade)).with_state(hub)
}
```

---

## 15. Observability: `tracing`, Prometheus Metrics & Kubernetes Health Probes

### 15.1 Plain-English Explanation FIRST

In async Rust, traditional `log::info!()` fails to correlate logs across concurrent requests because **thousands of requests interleave on the same 8 worker threads**.
**`tracing`** solves this with **Spans**: structured, async-aware contexts (`#[tracing::instrument]`) that automatically attach `request_id`, `tenant_id`, and `trace_id` to every log line—even across `.await` points and `tokio::spawn`!

### 15.2 Liveness (`/healthz`) vs Readiness (`/readyz`) Probes
- **`/healthz` (Liveness)**: Returns `200 OK` immediately if the event loop is alive (never checks external DBs—otherwise a brief Postgres hiccup causes Kubernetes to restart *all* pods in a death spiral!).
- **`/readyz` (Readiness)**: Runs `SELECT 1` on `PgPool` with a short timeout; returns `503 Service Unavailable` if the DB is unreachable so Kubernetes stops sending new traffic until recovered.

```rust,ignore
use axum::{extract::State, http::StatusCode, Json};
use serde_json::{json, Value};
use sqlx::PgPool;
use std::time::Duration;

pub async fn liveness() -> StatusCode {
    StatusCode::OK
}

pub async fn readiness(State(pool): State<PgPool>) -> (StatusCode, Json<Value>) {
    let check = tokio::time::timeout(
        Duration::from_secs(2),
        sqlx::query_scalar::<_, i32>("SELECT 1").fetch_one(&pool),
    )
    .await;

    match check {
        Ok(Ok(_)) => (StatusCode::OK, Json(json!({ "db": "up" }))),
        _ => (StatusCode::SERVICE_UNAVAILABLE, Json(json!({ "db": "down" }))),
    }
}
```

### 15.3 `#[tracing::instrument]` Without Leaking Secrets
Always use `skip(...)` on passwords, JWTs, or large payloads in `#[tracing::instrument]`:
```rust,ignore
#[tracing::instrument(
    name = "orders.create",
    skip(pool, secret_token),
    fields(tenant = %tenant_id, sku = %sku)
)]
pub async fn audited_create(
    pool: &PgPool,
    secret_token: &str,
    tenant_id: &str,
    sku: &str,
) -> Result<(), sqlx::Error> {
    let _ = (pool, secret_token);
    tracing::info!("creating order");
    Ok(())
}
```

---

## 16. Module 02 Summary & Next Steps

You now know how to build, structure, secure, and test production Rust web services across **`hyper`**, **`Axum` + `Tower`**, **`Actix-Web`**, **`Tonic` gRPC**, **`Serde`**, **`SQLx`**, and **`Diesel`**.
Proceed to **[Module 03: Rust CLI Tools (`clap`, `ratatui`, `indicatif`, `tracing`, `anyhow`/`thiserror`)](./03_rust_cli_tools_clap_ratatui_indicatif.md)**.

---

## 17. Domain Validation (Newtype Pattern), Cursor Pagination & Idempotency Keys

### 17.1 Plain-English Explanation FIRST

In Spring Boot, you annotate DTO fields with `@NotBlank`, `@Min(1)`, `@Email` (`jakarta.validation`), and remember to put `@Valid` on the controller parameter—if you forget `@Valid`, invalid data slips into your service layer.
In Rust, you can make **invalid states unrepresentable** using **Newtypes + `TryFrom` + `Serde`**, so an email or positive quantity **cannot even be constructed** unless it is valid!

### 17.2 Parse, Don't Validate: Validated Newtypes With `Serde`
```rust,ignore
use serde::{Deserialize, Deserializer};

#[derive(Debug, Clone)]
pub struct PositiveQty(u32);

impl PositiveQty {
    pub fn get(&self) -> u32 {
        self.0
    }
}

impl<'de> Deserialize<'de> for PositiveQty {
    fn deserialize<D>(deserializer: D) -> Result<Self, D::Error>
    where
        D: Deserializer<'de>,
    {
        let raw = u32::deserialize(deserializer)?;
        if raw == 0 || raw > 10_000 {
            return Err(serde::de::Error::custom("qty must be between 1 and 10000"));
        }
        Ok(PositiveQty(raw))
    }
}
```
Now any handler receiving `Json<CreateOrderPayload>` where `qty: PositiveQty` **guarantees** `qty` is in `1..=10_000`—zero `if qty == 0` checks needed anywhere in your business logic!

### 17.3 Cursor-Based Pagination (Keyset Pagination) vs `OFFSET`
`OFFSET 100000 LIMIT 20` forces Postgres to scan and discard 100,000 rows. Use **keyset (cursor) pagination** with `(created_at, id)`:
```rust,ignore
use serde::{Deserialize, Serialize};
use uuid::Uuid;

#[derive(Deserialize)]
pub struct CursorQuery {
    pub after_id: Option<Uuid>,
    pub limit: Option<i64>,
}

#[derive(Serialize)]
pub struct PagedResponse<T> {
    pub items: Vec<T>,
    pub next_cursor: Option<Uuid>,
}
```

### 17.4 Idempotency Keys for Payment / Order Endpoints
To prevent duplicate charges when a client retries a timed-out `POST /v1/orders`, accept an `Idempotency-Key` header and store `(tenant_id, idempotency_key)` with a `UNIQUE` constraint in Postgres (`INSERT ... ON CONFLICT DO NOTHING`), returning the previously persisted `OrderRecord` if the key already exists.

---

## 18. gRPC Interceptors, Binary `Serde` & Production `Dockerfile`

### 18.1 `Tonic` Auth Interceptor (Attaching Verified Principal to `Request::extensions`)
```rust,ignore
use tonic::{Request, Status};

#[derive(Clone, Debug)]
pub struct GrpcPrincipal {
    pub tenant_id: String,
}

pub fn check_grpc_auth(mut req: Request<()>) -> Result<Request<()>, Status> {
    let token = req
        .metadata()
        .get("authorization")
        .and_then(|v| v.to_str().ok())
        .and_then(|s| s.strip_prefix("Bearer "))
        .ok_or_else(|| Status::unauthenticated("missing bearer token"))?;

    if token.is_empty() {
        return Err(Status::unauthenticated("empty token"));
    }

    // Attach principal so downstream RPC handlers read `req.extensions().get::<GrpcPrincipal>()`
    req.extensions_mut().insert(GrpcPrincipal {
        tenant_id: "acme".into(),
    });
    Ok(req)
}
```

### 18.2 `Serde` Binary Formats (`bincode` / `rmp-serde` vs `serde_json`)
For internal Redis caches or service-to-service Kafka/NATS messages, switching from `serde_json` to `bincode` or `rmp-serde` (MessagePack) requires **changing 1 line** (zero changes to your `#[derive(Serialize, Deserialize)]` structs!) and typically cuts payload size by 50–70% and serialization CPU by 3x–5x.

### 18.3 Production Multi-Stage `Dockerfile` (`SQLX_OFFLINE=true` + Distroless)
```dockerfile
# Stage 1: Cache dependencies with cargo-chef or dummy build
FROM rust:1.83-bookworm AS builder
WORKDIR /app
ENV SQLX_OFFLINE=true

COPY Cargo.toml Cargo.lock build.rs ./
COPY proto ./proto
COPY migrations ./migrations
COPY .sqlx ./.sqlx
COPY src ./src

RUN cargo build --release --locked

# Stage 2: Minimal distroless runtime (~25 MB total image!)
FROM gcr.io/distroless/cc-debian12:nonroot
COPY --from=builder /app/target/release/orders_service /usr/local/bin/orders_service
EXPOSE 8080 50051
USER nonroot:nonroot
ENTRYPOINT ["/usr/local/bin/orders_service"]
```
*(In Module 04, we will go even smaller—down to `< 12 MB` `FROM scratch` using `x86_64-unknown-linux-musl` static linking!)*

---

## 19. Modular Routing in `Axum`: `nest`, `merge`, `FromRef` & Fallbacks

### 19.1 Plain-English Explanation FIRST

As a web service grows from 3 endpoints to 80 endpoints, putting everything in one `Router::new()` becomes unmanageable. `Axum` gives you three clean composition tools:
1. **`Router::nest("/v1/orders", orders_router)`**: Mounts a sub-router under a path prefix (like Spring `@RequestMapping("/v1/orders")`).
2. **`Router::merge(health_router)`**: Combines two routers at the root level without a prefix.
3. **`FromRef` Sub-State Extraction**: Your `AppState` might hold `{ db: PgPool, redis: RedisPool, jwt_secret: String }`, while `orders_router` only needs `State<PgPool>`! Deriving `#[derive(Clone, axum::extract::FromRef)]` on `AppState` lets handlers request `State(pool): State<PgPool>` directly without coupling to the whole `AppState`!

```rust,ignore
use axum::{
    extract::{FromRef, State},
    http::StatusCode,
    response::IntoResponse,
    routing::get,
    Json, Router,
};
use serde_json::json;

#[derive(Clone, FromRef)]
pub struct AppState {
    pub db_url: String,
    pub service_tag: &'static str,
}

async fn get_tag(State(tag): State<&'static str>) -> &'static str {
    tag // Extracted ONLY `service_tag` via `FromRef`!
}

async fn fallback_404() -> impl IntoResponse {
    (StatusCode::NOT_FOUND, Json(json!({ "error": "route_not_found" })))
}

pub fn composed_router(state: AppState) -> Router {
    let admin_routes = Router::new().route("/tag", get(get_tag));

    Router::new()
        .nest("/v1/admin", admin_routes)
        .fallback(fallback_404)
        .with_state(state)
}
```

---

## 20. `tower-http` Production Middleware Stack & `Serde` Cheat Sheet

### 20.1 Recommended `tower-http` Layer Stack (Order Matters!)

Remember: `ServiceBuilder::new().layer(A).layer(B).layer(C)` executes **top-to-bottom** on incoming requests (`A -> B -> C -> handler -> C -> B -> A`):
```rust,ignore
use std::time::Duration;
use tower::ServiceBuilder;
use tower_http::{
    compression::CompressionLayer,
    decompression::RequestDecompressionLayer,
    limit::RequestBodyLimitLayer,
    request_id::{MakeRequestUuid, PropagateRequestIdLayer, SetRequestIdLayer},
    timeout::TimeoutLayer,
    trace::TraceLayer,
};

pub fn production_middleware_stack() {
    let _layers = ServiceBuilder::new()
        // 1. Assign UUID x-request-id first so TraceLayer logs include it
        .layer(SetRequestIdLayer::x_request_id(MakeRequestUuid))
        // 2. Structured HTTP request/response span
        .layer(TraceLayer::new_for_http())
        // 3. Hard request timeout (returns 408 Request Timeout)
        .layer(TimeoutLayer::new(Duration::from_secs(15)))
        // 4. Reject oversized payloads before reading into RAM
        .layer(RequestBodyLimitLayer::new(2 * 1024 * 1024))
        // 5. Decompress gzip request bodies & compress responses
        .layer(RequestDecompressionLayer::new())
        .layer(CompressionLayer::new())
        // 6. Echo x-request-id back to caller
        .layer(PropagateRequestIdLayer::x_request_id());
}
```

### 20.2 `Serde` Attribute Quick Reference

| Attribute | Effect |
|---|---|
| `#[serde(rename_all = "camelCase")]` | Converts `snake_case` Rust fields to `camelCase` JSON keys |
| `#[serde(default)]` | Falls back to `Default::default()` if field is missing in JSON |
| `#[serde(default = "my_fn")]` | Calls `my_fn()` if field is missing |
| `#[serde(skip_serializing_if = "Option::is_none")]` | Omits `"field": null` from JSON output |
| `#[serde(skip)]` | Completely ignores field during both serialize and deserialize |
| `#[serde(flatten)]` | Inlines fields of a nested struct into the parent JSON object |
| `#[serde(deny_unknown_fields)]` | Fails deserialization if unexpected JSON keys appear |
| `#[serde(borrow)]` | Enables zero-copy `&'a str` / `Cow<'a, str>` borrowing from input buffer |
| `#[serde(tag = "type")]` | Internally tagged enum (`{"type": "Variant", ...}`) |
| `#[serde(untagged)]` | Tries variants in order without a type tag (useful for polymorphic APIs) |

---

## 21. Custom `AppJson<T>` Rejection Formatting & Multipart Uploads

### 21.1 Plain-English Explanation FIRST

By default, if a client sends invalid JSON to Axum's built-in `Json<T>` extractor, Axum responds with `422 Unprocessable Entity` and a **plain-text** body (`Failed to deserialize the JSON body into the target type...`).
Most production REST APIs require **all** errors—including malformed JSON—to return structured JSON (`{"error":"bad_json","message":"..."}`).

You can fix this once for your entire service by wrapping `axum::Json` in a 20-line **`AppJson<T>`** newtype implementing `FromRequest`:

```rust,ignore
use axum::{
    extract::{rejection::JsonRejection, FromRequest, Request},
    http::StatusCode,
    response::{IntoResponse, Response},
    Json,
};
use serde::Serialize;

pub struct AppJson<T>(pub T);

#[derive(Serialize)]
struct JsonErrorPayload {
    error: &'static str,
    message: String,
}

impl<S, T> FromRequest<S> for AppJson<T>
where
    Json<T>: FromRequest<S, Rejection = JsonRejection>,
    S: Send + Sync,
{
    type Rejection = Response;

    async fn from_request(req: Request, state: &S) -> Result<Self, Self::Rejection> {
        match Json::<T>::from_request(req, state).await {
            Ok(Json(value)) => Ok(AppJson(value)),
            Err(rejection) => {
                let status = rejection.status();
                let body = Json(JsonErrorPayload {
                    error: "invalid_json_payload",
                    message: rejection.body_text(),
                });
                Err((status, body).into_response())
            }
        }
    }
}

impl<T: Serialize> IntoResponse for AppJson<T> {
    fn into_response(self) -> Response {
        Json(self.0).into_response()
    }
}
```
Now replace `Json(body): Json<CreateOrderPayload>` with `AppJson(body): AppJson<CreateOrderPayload>` in your handlers and every malformed JSON error is automatically formatted as structured JSON!

### 21.2 Multipart Form Uploads (`axum::extract::Multipart`)
For browser `<form enctype="multipart/form-data">` uploads, use `axum::extract::Multipart` (enabled via `features = ["multipart"]`) and stream each field chunk-by-chunk:
```rust,ignore
use axum::{extract::Multipart, http::StatusCode};

pub async fn upload_multipart(mut multipart: Multipart) -> Result<StatusCode, (StatusCode, String)> {
    while let Some(mut field) = multipart
        .next_field()
        .await
        .map_err(|e| (StatusCode::BAD_REQUEST, e.to_string()))?
    {
        let name = field.name().unwrap_or("unknown").to_string();
        let mut total_bytes = 0usize;

        while let Some(chunk) = field
            .chunk()
            .await
            .map_err(|e| (StatusCode::BAD_REQUEST, e.to_string()))?
        {
            total_bytes += chunk.len();
            // Stream `chunk` to S3 / disk here without buffering whole file!
        }

        tracing::info!(field = %name, bytes = total_bytes, "received multipart field");
    }
    Ok(StatusCode::OK)
}
```

### 21.3 Serving Static Assets & SPA Fallback (`tower_http::services::ServeDir`)
To serve a Vite/React/Vue frontend alongside your Axum API in a single binary:
```rust,ignore
use tower_http::services::{ServeDir, ServeFile};

pub fn spa_router() -> axum::Router {
    let serve_dir = ServeDir::new("dist").not_found_service(ServeFile::new("dist/index.html"));
    axum::Router::new().fallback_service(serve_dir)
}
```

---

## 22. `SQLx` Dynamic Filtering (`QueryBuilder`) & High-Speed Bulk `UNNEST` Inserts

### 22.1 Plain-English Explanation FIRST

`sqlx::query!` is unbeatable for static queries, **but** what if you have a search endpoint with 4 optional filters (`tenant_id`, `min_amount`, `sku`, `limit`)? You can't write $2^4 = 16$ static `query!` branches!
Instead, use **`sqlx::QueryBuilder`**, which safely appends SQL fragments and automatically numbers `$1, $2, $3...` bind parameters (**zero SQL injection risk**):

```rust,ignore
use sqlx::{PgPool, Postgres, QueryBuilder};
use crate::db::OrderRecord;

pub async fn search_orders(
    pool: &PgPool,
    tenant_id: Option<&str>,
    min_cents: Option<i64>,
    sku_prefix: Option<&str>,
) -> Result<Vec<OrderRecord>, sqlx::Error> {
    let mut qb: QueryBuilder<Postgres> = QueryBuilder::new(
        "SELECT id, tenant_id, sku, qty, amount_cents FROM orders WHERE 1=1",
    );

    if let Some(t) = tenant_id {
        qb.push(" AND tenant_id = ").push_bind(t);
    }
    if let Some(min) = min_cents {
        qb.push(" AND amount_cents >= ").push_bind(min);
    }
    if let Some(prefix) = sku_prefix {
        qb.push(" AND sku LIKE ").push_bind(format!("{prefix}%"));
    }

    qb.push(" ORDER BY created_at DESC LIMIT 100");
    qb.build_query_as::<OrderRecord>().fetch_all(pool).await
}
```

### 22.2 Bulk Insert 10,000 Rows in 1 Round-Trip With Postgres `UNNEST`
Instead of running 10,000 `INSERT` statements in a loop (or hitting Postgres's 65,535 bind-parameter limit), pass column arrays into `UNNEST(...)`:
```rust,ignore
pub async fn bulk_insert_skus(
    pool: &PgPool,
    ids: &[uuid::Uuid],
    tenants: &[String],
    skus: &[String],
) -> Result<u64, sqlx::Error> {
    let res = sqlx::query!(
        r#"
        INSERT INTO orders (id, tenant_id, sku, qty, amount_cents)
        SELECT id, tenant_id, sku, 1, 0
        FROM UNNEST($1::uuid[], $2::text[], $3::text[]) AS t(id, tenant_id, sku)
        "#,
        ids,
        tenants,
        skus
    )
    .execute(pool)
    .await?;

    Ok(res.rows_affected())
}
```
This inserts 10,000 rows in a **single network round-trip** (~3–8 ms) while remaining **100% compile-time type-checked** by `sqlx::query!`!

---

## 23. Native TLS (`rustls`) With `axum-server`

### 23.1 Plain-English Explanation FIRST
While Kubernetes/ALB often terminates TLS at the ingress, internal zero-trust meshes (mTLS) or standalone binaries need native HTTPS. **`axum-server`** with **`rustls`** gives you pure-Rust TLS 1.3 + HTTP/2 ALPN with zero OpenSSL C dependencies:

```rust,ignore
use axum::{routing::get, Router};
use axum_server::tls_rustls::RustlsConfig;
use std::net::SocketAddr;
use std::path::PathBuf;

pub async fn serve_tls() -> Result<(), Box<dyn std::error::Error>> {
    let config = RustlsConfig::from_pem_file(
        PathBuf::from("certs/cert.pem"),
        PathBuf::from("certs/key.pem"),
    )
    .await?;

    let app = Router::new().route("/health", get(|| async { "ok" }));
    let addr = SocketAddr::from(([0, 0, 0, 0], 8443));

    axum_server::bind_rustls(addr, config)
        .serve(app.into_make_service())
        .await?;
    Ok(())
}
```
For zero-downtime certificate rotation, call `config.reload_from_pem_file(...)` on a `SIGHUP` or periodic timer without restarting the server.
