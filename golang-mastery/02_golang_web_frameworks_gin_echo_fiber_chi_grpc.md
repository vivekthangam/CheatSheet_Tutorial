| [🏠 Roadmap](00_README_golang_roadmap.md) | [🐹 Module 01: Basics & Stdlib](01_golang_basics_to_advanced_and_stdlib.md) | [🖥️ Module 03: CLI & TUI](03_golang_cli_tools_cobra_viper_bubbletea.md) | [🧪 Module 04: Testing & Prod](04_golang_testing_profiling_and_production.md) |
| :--- | :--- | :--- | :--- |

# 🌐 Module 02: Golang Web Frameworks (`net/http`, `Chi`, `Gin`, `Echo`, `Fiber`), `gRPC` & Databases

[![Go](https://img.shields.io/badge/Go-1.23%2B-00ADD8?style=for-the-badge&logo=go&logoColor=white)](https://go.dev/)
[![Frameworks](https://img.shields.io/badge/HTTP-net%2Fhttp%20%7C%20Chi%20%7C%20Gin%20%7C%20Echo%20%7C%20Fiber-cyan?style=for-the-badge)](https://pkg.go.dev/net/http)
[![gRPC](https://img.shields.io/badge/RPC-gRPC%20%2B%20Protobuf-green?style=for-the-badge)](https://grpc.io/)
[![DB](https://img.shields.io/badge/Postgres-pgx%20%7C%20sqlc%20%7C%20GORM-blue?style=for-the-badge)](https://sqlc.dev/)

> **Module Goal:** Master building high-throughput REST APIs, gRPC microservices, and PostgreSQL data layers in Go—starting from zero-dependency `net/http`, progressing through `Chi`, `Gin`, `Echo`, `Fiber`, and `gRPC`, and understanding the exact HTTP/1.1, HTTP/2, and `fasthttp` internals underneath.

---

## 📑 Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers](#2-for-java-developers)
3. [Without Framework: Pure `net/http` (Go 1.22+ Enhanced Routing)](#3-without-framework-pure-nethttp-go-122-enhanced-routing)
4. [Router & Framework Deep Dive: `Chi` vs `Gin` vs `Echo` vs `Fiber`](#4-router--framework-deep-dive-chi-vs-gin-vs-echo-vs-fiber)
5. [gRPC & Protocol Buffers in Go](#5-grpc--protocol-buffers-in-go)
6. [Database Access: `database/sql`, `pgx`, `sqlc`, and `GORM`](#6-database-access-databasesql-pgx-sqlc-and-gorm)
7. [Framework & Protocol Internals + Benchmarks](#7-framework--protocol-internals--benchmarks)
8. [War Room RCAs (6 Production Postmortems)](#8-war-room-rcas-6-production-postmortems)
9. [Real-Time Production Project: Order & Auth Microservice (`Chi`/`Gin` + `pgx` + `gRPC`)](#9-real-time-production-project-order--auth-microservice-chigin--pgx--grpc)

---

## 1. Detailed Plain-English Explanation (Start Here!)

Think of a Go web service like a **well-organized restaurant**:
1. **The Front Door (`net/http` Server):** Listens on a TCP port (like `:8080`). Every time a customer (HTTP client) walks in, Go's scheduler assigns a tiny 2 KB goroutine waiter to serve that connection—meaning one server can handle tens of thousands of simultaneous customers without needing a separate heavyweight application server like Tomcat.
2. **The Host / Router (`ServeMux`, `Chi`, `Gin`, `Echo`, `Fiber`):** Looks at the URL path (`GET /orders/42`) and sends the request to the right handler function.
3. **Middleware (Security & Coat Check):** Functions that wrap around your handler—checking JWT tokens, logging request latency, recovering from panics, and enforcing rate limits before the request ever reaches your business logic.
4. **gRPC & Protobuf (The High-Speed Kitchen Intercom):** While REST/JSON is human-readable and great for browsers and public APIs, internal microservice-to-microservice calls often use **gRPC**—a binary protocol over **HTTP/2** using **Protocol Buffers** (`.proto` contracts) that is 5–10x smaller and faster to parse than JSON.
5. **The Pantry (`database/sql`, `pgx`, `sqlc`, `GORM`):** Connects to PostgreSQL using a **connection pool** so handlers reuse open database sockets instead of doing a slow TCP/TLS handshake on every request.

---

## 2. For Java Developers

If you come from **Spring Boot (Spring Web MVC / WebFlux), Jackson, Hibernate/JPA, and HikariCP**, Go's web ecosystem will feel **radically explicit**: there is no `@RestController` classpath scanning, no reflection-based Dependency Injection container, and no ThreadLocal magic.

| Spring Boot / Java Concept | Go Equivalent | Key Difference |
| :--- | :--- | :--- |
| **Embedded Tomcat / Netty** | `net/http.Server` (or `fasthttp` for Fiber) | Built into Go's standard library; 1 goroutine per connection. |
| **`@RestController` + `@GetMapping`** | `http.ServeMux` (1.22+), `chi.Router`, `gin.Engine`, `echo.Echo` | Explicit route registration in code—zero reflection or annotations. |
| **`HandlerInterceptor` / `OncePerRequestFilter`** | Middleware: `func(http.Handler) http.Handler` | Explicit function wrapping ("onion model"). |
| **Spring IoC (`@Autowired`, `@Service`)** | Constructor functions (`NewOrderService(repo, logger)`) | Wire dependencies explicitly in `main.go` (or use `google/wire` at compile time). |
| **Jackson (`@JsonProperty`)** | `encoding/json` struct tags (`` `json:"order_id"` ``) | Explicit `Decode`/`Encode` calls; zero hidden `ObjectMapper` magic. |
| **Jakarta Bean Validation (`@NotNull`)** | `go-playground/validator/v10` (built into Gin) or explicit `Validate()` | Struct tags like `` `validate:"required,gt=0"` ``. |
| **HikariCP (`DataSource`)** | `*sql.DB` or `*pgxpool.Pool` | `*sql.DB` IS already a thread-safe connection pool! |
| **Spring Data JPA / Hibernate** | `sqlc` (compile-time SQL $\to$ Go) or `GORM` | Go community strongly prefers explicit SQL (`pgx`/`sqlc`) over heavy ORMs. |
| **gRPC-Java (`ServerBuilder`)** | `google.golang.org/grpc` | Generated interfaces from `.proto` files; uses `context.Context` natively. |

> **Biggest Spring Boot Trap in Go:**
> 1. **Never use `http.Get(url)` or `http.ListenAndServe()` in production!** Both use `http.DefaultClient` / `http.DefaultServeMux`, which have **no timeouts** (infinite hang on slow clients/upstreams = goroutine & socket exhaustion). Always instantiate `&http.Server{ReadTimeout: ..., WriteTimeout: ..., IdleTimeout: ...}` and `&http.Client{Timeout: ...}`.
> 2. **No `ThreadLocal`!** Never store request IDs or DB transactions in globals; pass `r.Context()` down every function call.

---

## 3. Without Framework: Pure `net/http` (Go 1.22+ Enhanced Routing)

Before Go 1.22, `http.ServeMux` couldn't match HTTP methods (`GET` vs `POST`) or path parameters (`/orders/{id}`), which is why everyone immediately reached for `Chi` or `Gin`. **Go 1.22 changed everything**: `http.ServeMux` now supports method matching (`GET /orders/{id}`), path parameters (`r.PathValue("id")`), and wildcard suffixes (`/{path...}`)!

### 3.1 Complete Production-Ready `net/http` Server (Zero Dependencies)

```go
package main

import (
	"context"
	"encoding/json"
	"errors"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"
)

type Order struct {
	ID     string `json:"id"`
	Status string `json:"status"`
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}

// Standard Go middleware signature: func(http.Handler) http.Handler
func loggingMiddleware(logger *slog.Logger) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			start := time.Now()
			next.ServeHTTP(w, r)
			logger.Info("http_request",
				"method", r.Method,
				"path", r.URL.Path,
				"duration_ms", time.Since(start).Milliseconds(),
			)
		})
	}
}

func recoverMiddleware(logger *slog.Logger) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			defer func() {
				if rec := recover(); rec != nil {
					logger.Error("handler_panic", "panic", rec)
					writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
				}
			}()
			next.ServeHTTP(w, r)
		})
	}
}

func main() {
	logger := slog.New(slog.NewJSONHandler(os.Stdout, nil))
	mux := http.NewServeMux()

	// Go 1.22+ method + path parameter routing!
	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, map[string]string{"status": "ok"})
	})

	mux.HandleFunc("GET /api/v1/orders/{id}", func(w http.ResponseWriter, r *http.Request) {
		id := r.PathValue("id")
		writeJSON(w, http.StatusOK, Order{ID: id, Status: "CONFIRMED"})
	})

	mux.HandleFunc("POST /api/v1/orders", func(w http.ResponseWriter, r *http.Request) {
		// Always bound request body size to prevent OOM DoS!
		r.Body = http.MaxBytesReader(w, r.Body, 1<<20) // 1 MB max
		var req Order
		if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid JSON"})
			return
		}
		writeJSON(w, http.StatusCreated, req)
	})

	// Wrap mux with middleware onion
	handler := recoverMiddleware(logger)(loggingMiddleware(logger)(mux))

	srv := &http.Server{
		Addr:              ":8080",
		Handler:           handler,
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       10 * time.Second,
		WriteTimeout:      15 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	go func() {
		logger.Info("net/http server listening", "addr", srv.Addr)
		if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			logger.Error("server crashed", "err", err)
			os.Exit(1)
		}
	}()

	<-ctx.Done()
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = srv.Shutdown(shutdownCtx)
	logger.Info("server gracefully stopped")
}
```

---

## 4. Router & Framework Deep Dive: `Chi` vs `Gin` vs `Echo` vs `Fiber`

### 4.1 Feature & Philosophy Matrix

| Dimension | `net/http` (1.22+) | `Chi` (`go-chi/chi/v5`) | `Gin` (`gin-gonic/gin`) | `Echo` (`labstack/echo/v4`) | `Fiber` (`gofiber/fiber/v2`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **HTTP Engine** | `net/http` | `net/http` (100% stdlib compatible) | `net/http` | `net/http` | **`fasthttp`** (NOT `net/http`!) |
| **Handler Signature** | `(w, *r)` | `(w, *r)` | `(*gin.Context)` | `(*echo.Context) error` | `(*fiber.Ctx) error` |
| **Error Return** | Manual (`http.Error`) | Manual (`http.Error`) | `c.AbortWithError` | **Returns `error`** (centralized!) | **Returns `error`** (centralized!) |
| **Routing Data Structure** | Pattern trie | **Radix tree** (zero alloc) | **Radix tree** (`httprouter`, zero alloc) | **Radix tree** (zero alloc) | **Radix tree** (zero alloc) |
| **HTTP/2 & gRPC Multiplexing** | Yes | Yes | Yes | Yes | **No** (`fasthttp` lacks native HTTP/2) |
| **Validation Built-in** | No | No | Yes (`validator/v10`) | Optional (`e.Validator`) | Manual / custom |
| **Best Use Case** | Minimal microservices, zero-dep | Idiomatic Go APIs, stdlib middleware reuse | Largest ecosystem, rapid REST APIs | Clean error-returning REST APIs | Ultra-low-latency edge/proxy (if `fasthttp` caveats are understood) |

### 4.2 `Chi` — Idiomatic, Composable `net/http`

`Chi` adds zero-allocation radix routing, route groups (`r.Route`), and standard `func(http.Handler) http.Handler` middleware without inventing a custom `Context` type.

```go
package main

import (
	"net/http"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
)

func buildChiRouter() http.Handler {
	r := chi.NewRouter()

	// Built-in production middlewares
	r.Use(middleware.RequestID)
	r.Use(middleware.RealIP)
	r.Use(middleware.Logger)
	r.Use(middleware.Recoverer)
	r.Use(middleware.Timeout(10 * time.Second))

	r.Get("/healthz", func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write([]byte(`{"status":"ok"}`))
	})

	// Sub-router group with scoped auth middleware
	r.Route("/api/v1/orders", func(r chi.Router) {
		r.Use(requireAuthMiddleware)
		r.Get("/{orderID}", getOrderHandler)
		r.Post("/", createOrderHandler)
	})
	return r
}

func requireAuthMiddleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Header.Get("Authorization") == "" {
			http.Error(w, "unauthorized", http.StatusUnauthorized)
			return
		}
		next.ServeHTTP(w, r)
	})
}

func getOrderHandler(w http.ResponseWriter, r *http.Request) {
	id := chi.URLParam(r, "orderID")
	_, _ = w.Write([]byte(`{"id":"` + id + `"}`))
}

func createOrderHandler(w http.ResponseWriter, r *http.Request) {
	w.WriteHeader(http.StatusCreated)
}
```

### 4.3 `Gin` — High-Throughput Batteries-Included REST

`Gin` uses a custom `*gin.Context` pooled via `sync.Pool` and integrates `go-playground/validator/v10` directly into `c.ShouldBindJSON(&req)`.

```go
package main

import (
	"net/http"

	"github.com/gin-gonic/gin"
)

type CreateOrderReq struct {
	UserID   string `json:"user_id" binding:"required,uuid"`
	Amount   int64  `json:"amount" binding:"required,gt=0"`
	Currency string `json:"currency" binding:"required,oneof=USD EUR GBP"`
}

func buildGinRouter() *gin.Engine {
	// Use gin.New() in production instead of gin.Default() so you control logging
	r := gin.New()
	r.Use(gin.Recovery())

	v1 := r.Group("/api/v1")
	{
		v1.GET("/orders/:id", func(c *gin.Context) {
			c.JSON(http.StatusOK, gin.H{"id": c.Param("id")})
		})
		v1.POST("/orders", func(c *gin.Context) {
			var req CreateOrderReq
			if err := c.ShouldBindJSON(&req); err != nil {
				c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
				return
			}
			c.JSON(http.StatusCreated, req)
		})
	}
	return r
}
```

### 4.4 `Echo` — Clean Error-Returning Handlers

`Echo` handlers return `error`, allowing a single centralized `HTTPErrorHandler` to map domain errors (`ErrNotFound` $\to$ `404`, `ErrUnauthorized` $\to$ `401`) cleanly—very familiar to Spring Boot `@ControllerAdvice`.

```go
package main

import (
	"errors"
	"net/http"

	"github.com/labstack/echo/v4"
	"github.com/labstack/echo/v4/middleware"
)

var ErrOrderNotFound = errors.New("order not found")

func buildEchoRouter() *echo.Echo {
	e := echo.New()
	e.Use(middleware.Recover())
	e.Use(middleware.RequestID())

	// Centralized error mapper (like Spring @RestControllerAdvice)
	e.HTTPErrorHandler = func(err error, c echo.Context) {
		if errors.Is(err, ErrOrderNotFound) {
			_ = c.JSON(http.StatusNotFound, map[string]string{"error": err.Error()})
			return
		}
		e.DefaultHTTPErrorHandler(err, c)
	}

	e.GET("/api/v1/orders/:id", func(c echo.Context) error {
		id := c.Param("id")
		if id == "missing" {
			return ErrOrderNotFound
		}
		return c.JSON(http.StatusOK, map[string]string{"id": id})
	})
	return e
}
```

### 4.5 `Fiber` — Express-Style API on `fasthttp`

`Fiber` is inspired by Node's Express.js and built on `fasthttp`. It achieves extreme benchmark numbers by **reusing byte slices and request contexts** across requests.

```go
package main

import (
	"github.com/gofiber/fiber/v2"
	"github.com/gofiber/fiber/v2/middleware/recover"
)

func buildFiberApp() *fiber.App {
	app := fiber.New(fiber.Config{
		// Immutable: true copies strings/bytes safely at a small perf cost.
		// Without this, storing c.Params("id") in a goroutine causes data corruption!
		Immutable: false,
	})
	app.Use(recover.New())

	app.Get("/api/v1/orders/:id", func(c *fiber.Ctx) error {
		// DANGER if passed to a goroutine without utils.CopyString(id)!
		id := c.Params("id")
		return c.Status(fiber.StatusOK).JSON(fiber.Map{"id": id})
	})
	return app
}
```

> **Critical `Fiber` / `fasthttp` Rule:** By default (`Immutable: false`), `c.Params("id")`, `c.Body()`, and `c.Get("Header")` point into a **reused `[]byte` buffer** via `unsafe`. The moment the handler returns, `fasthttp` overwrites that buffer with the next request! Always copy with `utils.CopyString(...)` or set `Immutable: true` before sending values to background goroutines or storing them.

---

## 5. gRPC & Protocol Buffers in Go

### 5.1 Why gRPC for Internal Microservices?
- **Strong Contract (`.proto`):** Both client and server generate type-safe stubs from one schema.
- **HTTP/2 Multiplexing:** Multiple concurrent RPCs share a single TCP+TLS connection without head-of-line blocking at the HTTP layer.
- **4 Streaming Modes:** Unary, Server Streaming, Client Streaming, Bidirectional Streaming.
- **First-Class Deadlines & Interceptors:** `context.WithTimeout` propagates across network hops via the `grpc-timeout` HTTP/2 header!

### 5.2 Protobuf Definition (`proto/order/v1/order.proto`)

```protobuf
syntax = "proto3";

package order.v1;

option go_package = "github.com/example/orderauth/gen/order/v1;orderv1";

service OrderService {
  rpc CreateOrder (CreateOrderRequest) returns (CreateOrderResponse);
  rpc GetOrder (GetOrderRequest) returns (GetOrderResponse);
  rpc StreamOrderEvents (StreamOrderEventsRequest) returns (stream OrderEvent);
}

message CreateOrderRequest {
  string user_id = 1;
  int64 amount_cents = 2;
  string currency = 3;
}

message CreateOrderResponse {
  string order_id = 1;
  string status = 2;
}

message GetOrderRequest {
  string order_id = 1;
}

message GetOrderResponse {
  string order_id = 1;
  string user_id = 2;
  int64 amount_cents = 3;
  string status = 4;
}

message StreamOrderEventsRequest {
  string user_id = 1;
}

message OrderEvent {
  string order_id = 1;
  string status = 2;
  int64 unix_ms = 3;
}
```

### 5.3 gRPC Server with Unary & Stream Interceptors, Status Codes & Keepalive

```go
package grpcserver

import (
	"context"
	"log/slog"
	"time"

	"google.golang.org/grpc"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/keepalive"
	"google.golang.org/grpc/metadata"
	"google.golang.org/grpc/status"
)

// UnaryLoggingInterceptor logs RPC method, duration, and gRPC status code.
func UnaryLoggingInterceptor(logger *slog.Logger) grpc.UnaryServerInterceptor {
	return func(
		ctx context.Context,
		req any,
		info *grpc.UnaryServerInfo,
		handler grpc.UnaryHandler,
	) (any, error) {
		start := time.Now()
		resp, err := handler(ctx, req)
		code := status.Code(err)
		logger.Info("grpc_unary",
			"method", info.FullMethod,
			"code", code.String(),
			"duration_ms", time.Since(start).Milliseconds(),
		)
		return resp, err
	}
}

// UnaryAuthInterceptor extracts bearer token from gRPC metadata.
func UnaryAuthInterceptor() grpc.UnaryServerInterceptor {
	return func(ctx context.Context, req any, info *grpc.UnaryServerInfo, handler grpc.UnaryHandler) (any, error) {
		md, ok := metadata.FromIncomingContext(ctx)
		if !ok || len(md.Get("authorization")) == 0 {
			return nil, status.Error(codes.Unauthenticated, "missing authorization metadata")
		}
		return handler(ctx, req)
	}
}

func NewProductionGRPCServer(logger *slog.Logger) *grpc.Server {
	return grpc.NewServer(
		grpc.ChainUnaryInterceptor(
			UnaryLoggingInterceptor(logger),
			UnaryAuthInterceptor(),
		),
		grpc.KeepaliveParams(keepalive.ServerParameters{
			MaxConnectionIdle:     5 * time.Minute,
			MaxConnectionAge:      30 * time.Minute, // forces periodic DNS re-resolution behind L4 LBs!
			MaxConnectionAgeGrace: 10 * time.Second,
			Time:                  1 * time.Minute,
			Timeout:               10 * time.Second,
		}),
	)
}
```

> **Production Tip (`MaxConnectionAge`):** Because gRPC multiplexes all RPCs onto **one long-lived HTTP/2 TCP connection**, adding new Kubernetes pods behind a headless Service won't receive traffic from existing clients unless you set `MaxConnectionAge` on the server (or use client-side round-robin load balancing with DNS resolver).

---

## 6. Database Access: `database/sql`, `pgx`, `sqlc`, and `GORM`

### 6.1 Choosing Your Data Layer in Go

| Library | Approach | Performance | Type Safety | Best For |
| :--- | :--- | :--- | :--- | :--- |
| **`database/sql`** | Stdlib interface + driver (`pgx/stdlib`) | Good | Runtime (`Scan`) | Portable SQL across Postgres/MySQL/SQLite |
| **`pgx/v5` (`pgxpool`)** | Native PostgreSQL wire protocol driver | **Fastest** (binary protocol, `COPY`, `Batch`) | Runtime (`Scan`) | High-throughput Postgres services |
| **`sqlc`** | **Code generator**: writes type-safe Go from `.sql` files | **Fastest** (generates `pgx` code, zero reflection) | **Compile-time** | Production services wanting SQL control + safety |
| **`GORM`** | Full ORM (structs, hooks, migrations, associations) | Slower (reflection + allocations) | Partial | Rapid CRUD prototypes, admin backends |

### 6.2 `database/sql` Connection Pool Tuning

`*sql.DB` is **not** a single connection—it is a thread-safe connection pool (like HikariCP). Always configure its 4 pool knobs:

```go
db.SetMaxOpenConns(25)                 // Cap total open connections to Postgres
db.SetMaxIdleConns(25)                 // Keep idle connections warm (match MaxOpenConns)
db.SetConnMaxLifetime(30 * time.Minute) // Recycle before cloud NAT/LB kills idle TCP
db.SetConnMaxIdleTime(5 * time.Minute)  // Close unused burst connections
```

### 6.3 Native `pgx/v5` (`pgxpool`) with Transactions

```go
package db

import (
	"context"
	"fmt"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
)

func NewPool(ctx context.Context, dsn string) (*pgxpool.Pool, error) {
	cfg, err := pgxpool.ParseConfig(dsn)
	if err != nil {
		return nil, fmt.Errorf("parse dsn: %w", err)
	}
	cfg.MaxConns = 25
	cfg.MinConns = 5
	cfg.MaxConnLifetime = 30 * time.Minute
	cfg.MaxConnIdleTime = 5 * time.Minute
	cfg.HealthCheckPeriod = 30 * time.Second

	pool, err := pgxpool.NewWithConfig(ctx, cfg)
	if err != nil {
		return nil, fmt.Errorf("connect pgxpool: %w", err)
	}
	if err := pool.Ping(ctx); err != nil {
		pool.Close()
		return nil, fmt.Errorf("ping postgres: %w", err)
	}
	return pool, nil
}

// CreateOrderTx demonstrates safe transaction handling with deferred rollback.
func CreateOrderTx(ctx context.Context, pool *pgxpool.Pool, orderID, userID string, amount int64) error {
	tx, err := pool.BeginTx(ctx, pgx.TxOptions{IsoLevel: pgx.ReadCommitted})
	if err != nil {
		return fmt.Errorf("begin tx: %w", err)
	}
	// Rollback is a safe no-op if Commit() already succeeded!
	defer func() { _ = tx.Rollback(ctx) }()

	_, err = tx.Exec(ctx,
		`INSERT INTO orders (id, user_id, amount_cents, status) VALUES ($1, $2, $3, 'CONFIRMED')`,
		orderID, userID, amount,
	)
	if err != nil {
		return fmt.Errorf("insert order: %w", err)
	}

	_, err = tx.Exec(ctx,
		`INSERT INTO audit_logs (entity_id, action) VALUES ($1, 'ORDER_CREATED')`,
		orderID,
	)
	if err != nil {
		return fmt.Errorf("insert audit: %w", err)
	}

	return tx.Commit(ctx)
}
```

### 6.4 `sqlc` — Compile-Time Verified SQL

With `sqlc`, you write standard SQL in `queries.sql`:
```sql
-- name: GetOrderByID :one
SELECT id, user_id, amount_cents, status, created_at
FROM orders
WHERE id = $1 LIMIT 1;

-- name: ListOrdersByUser :many
SELECT id, user_id, amount_cents, status, created_at
FROM orders
WHERE user_id = $1
ORDER BY created_at DESC
LIMIT $2;
```
Running `sqlc generate` produces strongly-typed Go methods backed by `pgx/v5`—if you mistype a column name or pass an `int` instead of `string`, **your Go build fails at compile time**!

### 6.5 `GORM` — Rapid ORM with Context & Explicit Preloading

```go
package orm

import (
	"context"
	"time"

	"gorm.io/gorm"
)

type OrderModel struct {
	ID          string    `gorm:"primaryKey;type:varchar(36)"`
	UserID      string    `gorm:"index;not null"`
	AmountCents int64     `gorm:"not null"`
	Status      string    `gorm:"not null"`
	CreatedAt   time.Time
}

func FindOrder(ctx context.Context, db *gorm.DB, id string) (*OrderModel, error) {
	var order OrderModel
	// Always pass ctx via WithContext(ctx) so cancellations abort slow SQL queries!
	if err := db.WithContext(ctx).First(&order, "id = ?", id).Error; err != nil {
		return nil, err
	}
	return &order, nil
}
```

---

## 7. Framework & Protocol Internals + Benchmarks

### 7.1 `net/http` vs `fasthttp` Architecture

```
net/http (Stdlib, Gin, Echo, Chi)           fasthttp (Fiber)
---------------------------------           ----------------
1 goroutine per TCP connection              Worker pool + epoll event loop
Allocates fresh http.Request +              Reuses RequestCtx & []byte buffers
ResponseWriter per request                  from sync.Pool (0 allocs!)
Immutable strings (safe in goroutines)      Unsafe zero-copy strings (mutated on reuse!)
Native HTTP/1.1 + HTTP/2 + Trailers         HTTP/1.1 only (no native HTTP/2)
```

### 7.2 Radix Tree Routing (Compressed Trie)

`Chi`, `Gin` (`httprouter`), `Echo`, and `Fiber` all store routes in a **Radix Tree** (compact prefix tree) rather than scanning a regex list:

```mermaid
 flowchart LR
    Root["/"] --> Api["api/v1/"]
    Api --> Orders["orders"]
    Api --> Users["users"]
    Orders --> OrderID["/:id"]
    Users --> UserProfile["/:id/profile"]

    classDef root fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef prefix fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef leaf fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    class Root root
    class Api,Orders,Users prefix
    class OrderID,UserProfile leaf
```
- **Lookup Complexity:** $O(L)$ where $L$ is the URL path length—independent of whether you have 10 routes or 10,000 routes!
- **Zero Heap Allocations:** `Gin` and `Chi` pre-size parameter slices on pooled contexts so route matching allocates **0 bytes/op**.

### 7.3 Middleware "Onion" Execution Model

```mermaid
flowchart LR
    Req(["Request"]) -->|"ingress"| Rec["Recovery"]
    Rec -->|"ingress"| ReqID["RequestID"]
    ReqID -->|"ingress"| Auth["Auth"]
    Auth -->|"ingress"| Handler["Handler"]
    Handler -.->|"egress"| Auth
    Auth -.->|"egress"| ReqID
    ReqID -.->|"egress"| Rec
    Rec -.->|"egress"| Resp(["Response"])

    classDef endpoint fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    classDef mw fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef handler fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    class Req,Resp endpoint
    class Rec,ReqID,Auth mw
    class Handler handler
```
Every middleware wraps `next.ServeHTTP(w, r)` (or `c.Next()` in Gin). Code *before* `next` runs on ingress; code *after* `next` runs on egress (measuring latency, logging status code).

### 7.4 HTTP/2 & gRPC Wire Framing

gRPC sits on top of **HTTP/2** (`PRI * HTTP/2.0` binary frames):
```mermaid
flowchart LR
    subgraph HTTP2["HTTP/2 DATA Frame (Stream ID = 3, 5, 7 multiplexed)"]
        direction LR
        Flag["Compressed Flag (1B)"] --- Len["Message Length (4B Big-Endian)"] --- Body["Protobuf Bytes (N B)"]
    end

    classDef flag fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef len fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef body fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    class Flag flag
    class Len len
    class Body body
```
- Each RPC gets its own **HTTP/2 Stream ID** (odd numbers from client: 1, 3, 5...).
- The 5-byte gRPC prefix (`1B compressed flag + 4B uint32 length`) enables streaming multiple messages inside a single HTTP/2 stream.
- Trailing headers (`HEADERS` frame with `END_STREAM`) carry `grpc-status` and `grpc-message` after the body completes.

### 7.5 Representative Benchmarks (10-Route JSON + Param API, 8 vCPU Linux)

| Stack | Req/sec (Relative) | Alloc/op (Routing + JSON) | HTTP/2 Native | Stdlib Middleware Compatible |
| :--- | :--- | :--- | :--- | :--- |
| **`Fiber` (`fasthttp`)** | ~1.00x (Baseline fastest) | ~0–128 B | No | No |
| **`Gin`** | ~0.82x | ~256 B | Yes | Partial (via adapter) |
| **`Echo`** | ~0.80x | ~320 B | Yes | Partial (via `echo.WrapMiddleware`) |
| **`Chi`** | ~0.76x | ~384 B | Yes | **100% Yes** |
| **`net/http` (1.22+)** | ~0.75x | ~384 B | Yes | **100% Yes** |

> **Architect's Takeaway:** In real services that hit PostgreSQL or Redis (taking 1–5 ms), the **500 ns** difference between `Chi`, `Gin`, and `Fiber` is `< 0.05%` of total latency. Choose based on ecosystem, `net/http` compatibility, and team ergonomics—not synthetic "Hello World" benchmarks.

---

## 8. War Room RCAs (6 Production Postmortems)

### RCA-1: `fasthttp` / `Fiber` Zero-Copy String Corruption Across Goroutines
- **Symptom:** Audit logs recorded random user IDs from *other* users' HTTP requests under load.
- **Root Cause:** A `Fiber` handler captured `userID := c.Params("id")` and passed it to an async audit goroutine (`go audit(userID)`). Because `Fiber` has `Immutable: false` by default, `fasthttp` reused the underlying `[]byte` buffer for the next incoming request while the goroutine was still running!
- **Fix:** Copy strings explicitly via `utils.CopyString(c.Params("id"))` before passing across goroutine boundaries, or enable `fiber.Config{Immutable: true}`.

### RCA-2: Slowloris & Idle Connection Exhaustion from `http.ListenAndServe`
- **Symptom:** Service stopped accepting new connections (`too many open files`) despite low CPU.
- **Root Cause:** Used `http.ListenAndServe(":8080", router)` which sets `ReadTimeout = 0`, `WriteTimeout = 0`, and `IdleTimeout = 0`. Slow/stalled mobile clients held TCP sockets and goroutines open indefinitely.
- **Fix:** Always configure explicit `&http.Server{ReadHeaderTimeout: 5 * time.Second, ReadTimeout: 10 * time.Second, WriteTimeout: 15 * time.Second, IdleTimeout: 60 * time.Second}`.

### RCA-3: gRPC Traffic Imbalance in Kubernetes (All Traffic Hitting 1 Pod)
- **Symptom:** Scaling a gRPC backend from 2 pods to 10 pods left CPU at 95% on pods 1–2 and 0% on pods 3–10.
- **Root Cause:** gRPC clients opened a single long-lived HTTP/2 TCP connection through a Kubernetes ClusterIP (L4 TCP load balancer). New pods never received connections from existing clients.
- **Fix:** Configured `keepalive.ServerParameters{MaxConnectionAge: 5 * time.Minute}` on the gRPC server AND switched clients to headless DNS (`dns:///orders-svc:9090`) with `grpc.WithDefaultServiceConfig('{"loadBalancingConfig":[{"round_robin":{}}]}')`.

### RCA-4: PostgreSQL `sorry, too many clients already` Under Traffic Spike
- **Symptom:** Database crashed with connection limit errors when 8 API replicas scaled up.
- **Root Cause:** Default `pgxpool` / `sql.DB` settings were uncapped or set to `MaxOpenConns = 100` per pod (`8 * 100 = 800` connections > Postgres `max_connections = 300`).
- **Fix:** Calculated `MaxConns = (DB_MAX_CONNS - ADMIN_RESERVE) / MAX_PODS` (set `MaxConns = 15` per pod) and placed PgBouncer in transaction pooling mode in front of Postgres.

### RCA-5: `http.Client` Connection Leak from Unread `resp.Body`
- **Symptom:** Outgoing HTTP calls to payment gateway exhausted ephemeral ports (`EADDRNOTAVAIL`).
- **Root Cause:** A handler checked `if resp.StatusCode != 200 { return err }` without calling `resp.Body.Close()` or draining `io.Copy(io.Discard, resp.Body)`. Go's `http.Transport` cannot reuse a keep-alive TCP connection until the response body is **both drained and closed**.
- **Fix:** Always `defer resp.Body.Close()` immediately after `err == nil`, and drain small bodies with `io.Copy(io.Discard, io.LimitReader(resp.Body, 4096))`.

### RCA-6: Gin `c.JSON` Panic / Partial Write After `context.DeadlineExceeded`
- **Symptom:** Client received truncated JSON + `http: superfluous response.WriteHeader call` warnings in logs.
- **Root Cause:** A timeout middleware wrote `504 Gateway Timeout` to `w` when `ctx.Done()` fired, while the slow handler goroutine continued running and later called `c.JSON(200, data)` on the same `http.ResponseWriter`.
- **Fix:** Check `ctx.Err() != nil` before writing responses, or use `http.TimeoutHandler` / synchronized response wrapper that guards `WriteHeader` with a mutex.

---

## 9. Real-Time Production Project: Order & Auth Microservice (`Chi`/`Gin` + `pgx` + `gRPC`)

Let's build a dual-protocol (**REST HTTP + gRPC**) **Order & Auth Microservice** backed by PostgreSQL (`pgxpool`), JWT authentication, idempotency keys, structured logging (`slog`), and coordinated graceful shutdown.

### 9.1 System Architecture

```mermaid
flowchart TD
    Clients["External Clients (REST)"] -->|":8080 (Chi/Gin + JWT Middleware)"| REST

    subgraph Binary["order-auth-svc (Single Binary)"]
        direction TB
        REST["REST Handlers (Chi / Gin)"] --> OrderSvc["OrderService (Domain + Tx)"]
        GRPC["gRPC Server (:9090 HTTP/2)"] --> OrderSvc
        OrderSvc --> Repo["PostgresRepository (pgx/v5 pgxpool)"]
    end

    Repo --> DB[("PostgreSQL 16")]

    classDef client fill:#1e293b,stroke:#94a3b8,stroke-width:2px,color:#f8fafc
    classDef transport fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef domain fill:#1e293b,stroke:#8b5cf6,stroke-width:2px,color:#f8fafc
    classDef repo fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    classDef db fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    class Clients client
    class REST,GRPC transport
    class OrderSvc domain
    class Repo repo
    class DB db
```

### 9.2 Project Directory Layout

```text
order-auth-svc/
├── go.mod
├── migrations/
│   └── 001_init.sql
├── internal/
│   ├── auth/
│   │   └── jwt.go
│   ├── domain/
│   │   └── order.go
│   ├── repo/
│   │   └── postgres_order.go
│   ├── service/
│   │   └── order_service.go
│   ├── transport/
│   │   ├── http_chi.go
│   │   ├── http_gin.go
│   │   └── grpc_server.go
│   └── config/
│       └── config.go
└── cmd/
    └── server/
        └── main.go
```

### 9.3 `migrations/001_init.sql`

```sql
CREATE TABLE IF NOT EXISTS users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         TEXT UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    role          TEXT NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS orders (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id),
    idempotency_key TEXT UNIQUE NOT NULL,
    amount_cents    BIGINT NOT NULL CHECK (amount_cents > 0),
    currency        CHAR(3) NOT NULL,
    status          TEXT NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_orders_user_created ON orders (user_id, created_at DESC);
```

### 9.4 `internal/config/config.go`

```go
package config

import (
	"os"
	"time"
)

type Config struct {
	HTTPAddr        string
	GRPCAddr        string
	PostgresDSN     string
	JWTSecret       string
	ShutdownTimeout time.Duration
}

func Load() Config {
	return Config{
		HTTPAddr:        envOr("HTTP_ADDR", ":8080"),
		GRPCAddr:        envOr("GRPC_ADDR", ":9090"),
		PostgresDSN:     envOr("POSTGRES_DSN", "postgres://postgres:postgres@localhost:5432/orders?sslmode=disable"),
		JWTSecret:       envOr("JWT_SECRET", "dev-secret-change-in-prod-32bytes!"),
		ShutdownTimeout: 15 * time.Second,
	}
}

func envOr(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}
```

### 9.5 `internal/domain/order.go`

```go
package domain

import (
	"errors"
	"time"
)

var (
	ErrOrderNotFound    = errors.New("order not found")
	ErrDuplicateOrder   = errors.New("duplicate idempotency key")
	ErrInvalidAmount    = errors.New("amount_cents must be > 0")
	ErrInvalidCurrency  = errors.New("currency must be 3-letter ISO code")
	ErrUnauthorized     = errors.New("unauthorized")
	ErrForbidden        = errors.New("forbidden")
)

type OrderStatus string

const (
	StatusPending   OrderStatus = "PENDING"
	StatusConfirmed OrderStatus = "CONFIRMED"
	StatusCancelled OrderStatus = "CANCELLED"
)

type Order struct {
	ID             string      `json:"id"`
	UserID         string      `json:"user_id"`
	IdempotencyKey string      `json:"idempotency_key"`
	AmountCents    int64       `json:"amount_cents"`
	Currency       string      `json:"currency"`
	Status         OrderStatus `json:"status"`
	CreatedAt      time.Time   `json:"created_at"`
	UpdatedAt      time.Time   `json:"updated_at"`
}

type CreateOrderInput struct {
	UserID         string
	IdempotencyKey string
	AmountCents    int64
	Currency       string
}

func (in CreateOrderInput) Validate() error {
	if in.AmountCents <= 0 {
		return ErrInvalidAmount
	}
	if len(in.Currency) != 3 {
		return ErrInvalidCurrency
	}
	if in.IdempotencyKey == "" {
		return errors.New("idempotency_key is required")
	}
	return nil
}
```

### 9.6 `internal/auth/jwt.go` — Stateless HMAC-SHA256 JWT Service

```go
package auth

import (
	"context"
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"encoding/json"
	"errors"
	"fmt"
	"strings"
	"time"

	"github.com/example/orderauth/internal/domain"
)

type Claims struct {
	Subject string `json:"sub"`
	Role    string `json:"role"`
	Exp     int64  `json:"exp"`
}

type ctxKey struct{}

func WithClaims(ctx context.Context, c *Claims) context.Context {
	return context.WithValue(ctx, ctxKey{}, c)
}

func ClaimsFromContext(ctx context.Context) (*Claims, bool) {
	c, ok := ctx.Value(ctxKey{}).(*Claims)
	return c, ok
}

// JWTManager signs and verifies compact HS256 JWTs using stdlib crypto.
// In production, you can swap this for github.com/golang-jwt/jwt/v5 or RS256 JWKS.
type JWTManager struct {
	secret []byte
	ttl    time.Duration
}

func NewJWTManager(secret string, ttl time.Duration) *JWTManager {
	return &JWTManager{secret: []byte(secret), ttl: ttl}
}

func (m *JWTManager) Issue(userID, role string) (string, error) {
	header := base64.RawURLEncoding.EncodeToString([]byte(`{"alg":"HS256","typ":"JWT"}`))
	claimsBytes, err := json.Marshal(Claims{
		Subject: userID,
		Role:    role,
		Exp:     time.Now().Add(m.ttl).Unix(),
	})
	if err != nil {
		return "", err
	}
	payload := base64.RawURLEncoding.EncodeToString(claimsBytes)
	signingInput := header + "." + payload
	sig := m.sign(signingInput)
	return signingInput + "." + sig, nil
}

func (m *JWTManager) Verify(token string) (*Claims, error) {
	parts := strings.Split(token, ".")
	if len(parts) != 3 {
		return nil, fmt.Errorf("%w: malformed token", domain.ErrUnauthorized)
	}
	signingInput := parts[0] + "." + parts[1]
	expectedSig := m.sign(signingInput)
	if !hmac.Equal([]byte(parts[2]), []byte(expectedSig)) {
		return nil, fmt.Errorf("%w: invalid signature", domain.ErrUnauthorized)
	}
	rawClaims, err := base64.RawURLEncoding.DecodeString(parts[1])
	if err != nil {
		return nil, fmt.Errorf("%w: invalid payload", domain.ErrUnauthorized)
	}
	var claims Claims
	if err := json.Unmarshal(rawClaims, &claims); err != nil {
		return nil, fmt.Errorf("%w: corrupt claims", domain.ErrUnauthorized)
	}
	if time.Now().Unix() > claims.Exp {
		return nil, fmt.Errorf("%w: token expired", domain.ErrUnauthorized)
	}
	return &claims, nil
}

func (m *JWTManager) sign(input string) string {
	mac := hmac.New(sha256.New, m.secret)
	_, _ = mac.Write([]byte(input))
	return base64.RawURLEncoding.EncodeToString(mac.Sum(nil))
}
```

### 9.7 `internal/repo/postgres_order.go` — Idempotent `pgxpool` Repository

```go
package repo

import (
	"context"
	"errors"
	"fmt"

	"github.com/example/orderauth/internal/domain"
	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgconn"
	"github.com/jackc/pgx/v5/pgxpool"
)

type PostgresOrderRepo struct {
	pool *pgxpool.Pool
}

func NewPostgresOrderRepo(pool *pgxpool.Pool) *PostgresOrderRepo {
	return &PostgresOrderRepo{pool: pool}
}

// Create inserts a new order atomically, enforcing idempotency_key uniqueness.
func (r *PostgresOrderRepo) Create(ctx context.Context, in domain.CreateOrderInput) (*domain.Order, error) {
	tx, err := r.pool.BeginTx(ctx, pgx.TxOptions{})
	if err != nil {
		return nil, fmt.Errorf("begin tx: %w", err)
	}
	defer func() { _ = tx.Rollback(ctx) }()

	const q = `
		INSERT INTO orders (user_id, idempotency_key, amount_cents, currency, status)
		VALUES ($1, $2, $3, $4, 'CONFIRMED')
		RETURNING id, user_id, idempotency_key, amount_cents, currency, status, created_at, updated_at
	`
	var o domain.Order
	err = tx.QueryRow(ctx, q, in.UserID, in.IdempotencyKey, in.AmountCents, in.Currency).Scan(
		&o.ID, &o.UserID, &o.IdempotencyKey, &o.AmountCents,
		&o.Currency, &o.Status, &o.CreatedAt, &o.UpdatedAt,
	)
	if err != nil {
		var pgErr *pgconn.PgError
		if errors.As(err, &pgErr) && pgErr.Code == "23505" { // unique_violation
			return nil, domain.ErrDuplicateOrder
		}
		return nil, fmt.Errorf("insert order: %w", err)
	}

	if err := tx.Commit(ctx); err != nil {
		return nil, fmt.Errorf("commit tx: %w", err)
	}
	return &o, nil
}

func (r *PostgresOrderRepo) GetByID(ctx context.Context, orderID string) (*domain.Order, error) {
	const q = `
		SELECT id, user_id, idempotency_key, amount_cents, currency, status, created_at, updated_at
		FROM orders
		WHERE id = $1
	`
	var o domain.Order
	err := r.pool.QueryRow(ctx, q, orderID).Scan(
		&o.ID, &o.UserID, &o.IdempotencyKey, &o.AmountCents,
		&o.Currency, &o.Status, &o.CreatedAt, &o.UpdatedAt,
	)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, domain.ErrOrderNotFound
	}
	if err != nil {
		return nil, fmt.Errorf("query order: %w", err)
	}
	return &o, nil
}
```

### 9.8 `internal/service/order_service.go` — Shared Business Logic (Used by Both REST & gRPC!)

```go
package service

import (
	"context"
	"log/slog"

	"github.com/example/orderauth/internal/domain"
)

type OrderRepository interface {
	Create(ctx context.Context, in domain.CreateOrderInput) (*domain.Order, error)
	GetByID(ctx context.Context, orderID string) (*domain.Order, error)
}

type OrderService struct {
	repo   OrderRepository
	logger *slog.Logger
}

func NewOrderService(repo OrderRepository, logger *slog.Logger) *OrderService {
	return &OrderService{repo: repo, logger: logger}
}

func (s *OrderService) CreateOrder(ctx context.Context, in domain.CreateOrderInput) (*domain.Order, error) {
	if err := in.Validate(); err != nil {
		return nil, err
	}
	order, err := s.repo.Create(ctx, in)
	if err != nil {
		return nil, err
	}
	s.logger.Info("order_created", "order_id", order.ID, "user_id", order.UserID, "amount", order.AmountCents)
	return order, nil
}

func (s *OrderService) GetOrder(ctx context.Context, requesterID, orderID string) (*domain.Order, error) {
	order, err := s.repo.GetByID(ctx, orderID)
	if err != nil {
		return nil, err
	}
	if order.UserID != requesterID {
		return nil, domain.ErrForbidden
	}
	return order, nil
}
```

### 9.9 `internal/transport/http_chi.go` — Chi REST Adapter + JWT Middleware

```go
package transport

import (
	"encoding/json"
	"errors"
	"net/http"
	"strings"
	"time"

	"github.com/example/orderauth/internal/auth"
	"github.com/example/orderauth/internal/domain"
	"github.com/example/orderauth/internal/service"
	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
)

type HTTPHandler struct {
	orders *service.OrderService
	jwt    *auth.JWTManager
}

func NewChiRouter(orders *service.OrderService, jwt *auth.JWTManager) http.Handler {
	h := &HTTPHandler{orders: orders, jwt: jwt}
	r := chi.NewRouter()

	r.Use(middleware.RequestID)
	r.Use(middleware.RealIP)
	r.Use(middleware.Recoverer)
	r.Use(middleware.Timeout(10 * time.Second))

	r.Get("/healthz", func(w http.ResponseWriter, r *http.Request) {
		writeJSON(w, http.StatusOK, map[string]string{"status": "ok"})
	})

	// Public auth token endpoint (demo)
	r.Post("/api/v1/auth/token", h.handleIssueToken)

	// Protected order routes
	r.Route("/api/v1/orders", func(r chi.Router) {
		r.Use(h.jwtAuthMiddleware)
		r.Post("/", h.handleCreateOrder)
		r.Get("/{id}", h.handleGetOrder)
	})

	return r
}

func (h *HTTPHandler) jwtAuthMiddleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		raw := strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer ")
		claims, err := h.jwt.Verify(raw)
		if err != nil {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		next.ServeHTTP(w, r.WithContext(auth.WithClaims(r.Context(), claims)))
	})
}

func (h *HTTPHandler) handleIssueToken(w http.ResponseWriter, r *http.Request) {
	var body struct {
		UserID string `json:"user_id"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&body); err != nil || body.UserID == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "user_id required"})
		return
	}
	tok, err := h.jwt.Issue(body.UserID, "USER")
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "token issue failed"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]string{"token": tok})
}

func (h *HTTPHandler) handleCreateOrder(w http.ResponseWriter, r *http.Request) {
	claims, _ := auth.ClaimsFromContext(r.Context())
	var req struct {
		AmountCents int64  `json:"amount_cents"`
		Currency    string `json:"currency"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<20)).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid JSON"})
		return
	}
	order, err := h.orders.CreateOrder(r.Context(), domain.CreateOrderInput{
		UserID:         claims.Subject,
		IdempotencyKey: r.Header.Get("Idempotency-Key"),
		AmountCents:    req.AmountCents,
		Currency:       req.Currency,
	})
	if err != nil {
		mapDomainError(w, err)
		return
	}
	writeJSON(w, http.StatusCreated, order)
}

func (h *HTTPHandler) handleGetOrder(w http.ResponseWriter, r *http.Request) {
	claims, _ := auth.ClaimsFromContext(r.Context())
	order, err := h.orders.GetOrder(r.Context(), claims.Subject, chi.URLParam(r, "id"))
	if err != nil {
		mapDomainError(w, err)
		return
	}
	writeJSON(w, http.StatusOK, order)
}

func mapDomainError(w http.ResponseWriter, err error) {
	switch {
	case errors.Is(err, domain.ErrOrderNotFound):
		writeJSON(w, http.StatusNotFound, map[string]string{"error": err.Error()})
	case errors.Is(err, domain.ErrDuplicateOrder):
		writeJSON(w, http.StatusConflict, map[string]string{"error": err.Error()})
	case errors.Is(err, domain.ErrForbidden):
		writeJSON(w, http.StatusForbidden, map[string]string{"error": err.Error()})
	case errors.Is(err, domain.ErrInvalidAmount), errors.Is(err, domain.ErrInvalidCurrency):
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": err.Error()})
	default:
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal server error"})
	}
}

func writeJSON(w http.ResponseWriter, status int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
```

### 9.10 `cmd/server/main.go` — Dual HTTP + gRPC Coordinated Startup & Graceful Shutdown

```go
package main

import (
	"context"
	"errors"
	"log/slog"
	"net"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/example/orderauth/internal/auth"
	"github.com/example/orderauth/internal/config"
	"github.com/example/orderauth/internal/repo"
	"github.com/example/orderauth/internal/service"
	"github.com/example/orderauth/internal/transport"
	"github.com/jackc/pgx/v5/pgxpool"
	"google.golang.org/grpc"
)

func main() {
	logger := slog.New(slog.NewJSONHandler(os.Stdout, nil))
	cfg := config.Load()

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	pool, err := pgxpool.New(ctx, cfg.PostgresDSN)
	if err != nil {
		logger.Error("postgres connect failed", "err", err)
		os.Exit(1)
	}
	defer pool.Close()

	orderRepo := repo.NewPostgresOrderRepo(pool)
	orderSvc := service.NewOrderService(orderRepo, logger)
	jwtMgr := auth.NewJWTManager(cfg.JWTSecret, 1*time.Hour)

	httpSrv := &http.Server{
		Addr:              cfg.HTTPAddr,
		Handler:           transport.NewChiRouter(orderSvc, jwtMgr),
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       10 * time.Second,
		WriteTimeout:      15 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	grpcSrv := grpc.NewServer()
	grpcLis, err := net.Listen("tcp", cfg.GRPCAddr)
	if err != nil {
		logger.Error("grpc listen failed", "err", err)
		os.Exit(1)
	}

	go func() {
		logger.Info("http server listening", "addr", cfg.HTTPAddr)
		if err := httpSrv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			logger.Error("http server error", "err", err)
			stop()
		}
	}()

	go func() {
		logger.Info("grpc server listening", "addr", cfg.GRPCAddr)
		if err := grpcSrv.Serve(grpcLis); err != nil {
			logger.Error("grpc server error", "err", err)
			stop()
		}
	}()

	<-ctx.Done()
	logger.Info("shutting down servers")

	shutdownCtx, cancel := context.WithTimeout(context.Background(), cfg.ShutdownTimeout)
	defer cancel()

	_ = httpSrv.Shutdown(shutdownCtx)
	grpcSrv.GracefulStop()
	logger.Info("clean shutdown complete")
}
```

---

## 10. Advanced Web Patterns, Production `http.Client`, gRPC Impl & Security Checklist

### 10.1 Equivalent `Gin` Transport Adapter (`internal/transport/http_gin.go`)

Notice how cleanly the exact same `OrderService` and `JWTManager` plug into `Gin` instead of `Chi` (Hexagonal / Ports & Adapters architecture):

```go
package transport

import (
	"net/http"
	"strings"

	"github.com/example/orderauth/internal/auth"
	"github.com/example/orderauth/internal/domain"
	"github.com/example/orderauth/internal/service"
	"github.com/gin-gonic/gin"
)

func NewGinRouter(orders *service.OrderService, jwt *auth.JWTManager) *gin.Engine {
	gin.SetMode(gin.ReleaseMode)
	r := gin.New()
	r.Use(gin.Recovery())

	r.GET("/healthz", func(c *gin.Context) {
		c.JSON(http.StatusOK, gin.H{"status": "ok"})
	})

	v1 := r.Group("/api/v1")
	v1.Use(func(c *gin.Context) {
		raw := strings.TrimPrefix(c.GetHeader("Authorization"), "Bearer ")
		claims, err := jwt.Verify(raw)
		if err != nil {
			c.AbortWithStatusJSON(http.StatusUnauthorized, gin.H{"error": "unauthorized"})
			return
		}
		c.Set("claims", claims)
		c.Next()
	})

	v1.POST("/orders", func(c *gin.Context) {
		claims := c.MustGet("claims").(*auth.Claims)
		var body struct {
			AmountCents int64  `json:"amount_cents" binding:"required,gt=0"`
			Currency    string `json:"currency" binding:"required,len=3"`
		}
		if err := c.ShouldBindJSON(&body); err != nil {
			c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
			return
		}
		order, err := orders.CreateOrder(c.Request.Context(), domain.CreateOrderInput{
			UserID:         claims.Subject,
			IdempotencyKey: c.GetHeader("Idempotency-Key"),
			AmountCents:    body.AmountCents,
			Currency:       body.Currency,
		})
		if err != nil {
			c.JSON(http.StatusBadRequest, gin.H{"error": err.Error()})
			return
		}
		c.JSON(http.StatusCreated, order)
	})

	v1.GET("/orders/:id", func(c *gin.Context) {
		claims := c.MustGet("claims").(*auth.Claims)
		order, err := orders.GetOrder(c.Request.Context(), claims.Subject, c.Param("id"))
		if err != nil {
			c.JSON(http.StatusNotFound, gin.H{"error": err.Error()})
			return
		}
		c.JSON(http.StatusOK, order)
	})

	return r
}
```

### 10.2 gRPC Server Adapter (`internal/transport/grpc_server.go`)

```go
package transport

import (
	"context"
	"errors"

	"github.com/example/orderauth/internal/domain"
	"github.com/example/orderauth/internal/service"
	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

// OrderGRPCServer implements the generated orderv1.OrderServiceServer interface.
type OrderGRPCServer struct {
	// orderv1.UnimplementedOrderServiceServer // Embed for forward compatibility
	orders *service.OrderService
}

func NewOrderGRPCServer(orders *service.OrderService) *OrderGRPCServer {
	return &OrderGRPCServer{orders: orders}
}

// CreateOrderRPC demonstrates mapping domain errors to canonical gRPC status codes.
func (s *OrderGRPCServer) CreateOrderRPC(ctx context.Context, userID, idempKey, currency string, amount int64) (*domain.Order, error) {
	order, err := s.orders.CreateOrder(ctx, domain.CreateOrderInput{
		UserID:         userID,
		IdempotencyKey: idempKey,
		AmountCents:    amount,
		Currency:       currency,
	})
	if err != nil {
		return nil, mapGRPCError(err)
	}
	return order, nil
}

func mapGRPCError(err error) error {
	switch {
	case errors.Is(err, domain.ErrOrderNotFound):
		return status.Error(codes.NotFound, err.Error())
	case errors.Is(err, domain.ErrDuplicateOrder):
		return status.Error(codes.AlreadyExists, err.Error())
	case errors.Is(err, domain.ErrForbidden):
		return status.Error(codes.PermissionDenied, err.Error())
	case errors.Is(err, domain.ErrInvalidAmount), errors.Is(err, domain.ErrInvalidCurrency):
		return status.Error(codes.InvalidArgument, err.Error())
	default:
		return status.Error(codes.Internal, "internal error")
	}
}
```

### 10.3 Production `http.Client` with Connection Pooling & Exponential Backoff

Never use `http.DefaultClient` (`MaxIdleConnsPerHost` defaults to `2` in Go!). In high-QPS microservices calling another internal service, `MaxIdleConnsPerHost: 2` forces constant TCP/TLS teardowns!

```go
package httpclient

import (
	"context"
	"fmt"
	"io"
	"math/rand/v2"
	"net"
	"net/http"
	"time"
)

func NewProductionClient() *http.Client {
	transport := &http.Transport{
		DialContext: (&net.Dialer{
			Timeout:   3 * time.Second,
			KeepAlive: 30 * time.Second,
		}).DialContext,
		MaxIdleConns:          200,
		MaxIdleConnsPerHost:   50, // CRITICAL: default is only 2!
		IdleConnTimeout:       90 * time.Second,
		TLSHandshakeTimeout:   3 * time.Second,
		ResponseHeaderTimeout: 5 * time.Second,
	}
	return &http.Client{
		Transport: transport,
		Timeout:   15 * time.Second,
	}
}

// GetWithRetry performs idempotent GETs with jittered exponential backoff on 5xx/network errors.
func GetWithRetry(ctx context.Context, client *http.Client, url string, maxAttempts int) ([]byte, error) {
	var lastErr error
	for attempt := 0; attempt < maxAttempts; attempt++ {
		req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
		if err != nil {
			return nil, err
		}

		resp, err := client.Do(req)
		if err == nil {
			body, readErr := io.ReadAll(io.LimitReader(resp.Body, 4<<20))
			_ = resp.Body.Close()
			if resp.StatusCode < 500 && readErr == nil {
				if resp.StatusCode >= 400 {
					return nil, fmt.Errorf("client error %d: %s", resp.StatusCode, string(body))
				}
				return body, nil
			}
			lastErr = fmt.Errorf("status %d readErr=%v", resp.StatusCode, readErr)
		} else {
			lastErr = err
		}

		// Jittered exponential backoff: 50ms, 100ms, 200ms...
		backoff := (50 * time.Millisecond) << attempt
		jitter := time.Duration(rand.Int64N(int64(backoff / 2)))
		timer := time.NewTimer(backoff + jitter)
		select {
		case <-ctx.Done():
			timer.Stop()
			return nil, ctx.Err()
		case <-timer.C:
		}
	}
	return nil, fmt.Errorf("exhausted %d attempts: %w", maxAttempts, lastErr)
}
```

### 10.4 Reusable Response-Status Capturing Middleware (`net/http`)

Standard `http.ResponseWriter` does not expose the written status code to logging middlewares. Wrap it cleanly:

```go
package middleware

import (
	"log/slog"
	"net/http"
	"time"
)

type statusRecorder struct {
	http.ResponseWriter
	status int
	bytes  int
}

func (sr *statusRecorder) WriteHeader(code int) {
	sr.status = code
	sr.ResponseWriter.WriteHeader(code)
}

func (sr *statusRecorder) Write(b []byte) (int, error) {
	if sr.status == 0 {
		sr.status = http.StatusOK
	}
	n, err := sr.ResponseWriter.Write(b)
	sr.bytes += n
	return n, err
}

// Unwrap preserves http.Flusher / http.Hijacker / http.ResponseController compatibility!
func (sr *statusRecorder) Unwrap() http.ResponseWriter {
	return sr.ResponseWriter
}

func AccessLog(logger *slog.Logger) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			start := time.Now()
			rec := &statusRecorder{ResponseWriter: w, status: http.StatusOK}
			next.ServeHTTP(rec, r)
			logger.Info("http_access",
				"method", r.Method,
				"path", r.URL.Path,
				"status", rec.status,
				"bytes", rec.bytes,
				"latency_ms", time.Since(start).Milliseconds(),
			)
		})
	}
}
```

### 10.5 Production Web & gRPC Security Checklist

| Risk / OWASP Category | Go Defense |
| :--- | :--- |
| **Unbounded Request Body OOM** | Wrap `r.Body = http.MaxBytesReader(w, r.Body, 1<<20)` before `json.Decode` |
| **Slowloris / Idle Socket Exhaustion** | Set `ReadHeaderTimeout`, `ReadTimeout`, `WriteTimeout`, `IdleTimeout` on `http.Server` |
| **SQL Injection** | Always use parameterized queries (`$1`, `$2` in `pgx`/`sqlc`), never `fmt.Sprintf` in SQL |
| **Timing Attacks on Secrets/Tokens** | Compare HMACs/API keys with `subtle.ConstantTimeCompare` or `hmac.Equal`, never `==` |
| **Missing HTTP Security Headers** | Set `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Strict-Transport-Security` |
| **Open Redirect / SSRF** | Validate URL schemes (`https` only) and block RFC1918/link-local (`169.254.169.254`) in custom `net.Dialer.Control` |
| **JWT `alg=none` Confusion** | Explicitly verify `token.Method` is the expected algorithm (`HS256` or `RS256`) before trusting claims |
| **gRPC Unbounded Message Size** | Configure `grpc.MaxRecvMsgSize(4 << 20)` and `grpc.MaxSendMsgSize(4 << 20)` |

---

## 11. Real-Time Streaming: SSE, WebSockets & gRPC Bidirectional Streams

### 11.1 Server-Sent Events (SSE) in Pure `net/http` (Zero Dependencies)

SSE is simpler than WebSockets for one-way server-to-client live updates (dashboards, AI token streaming, order status feeds) and works natively over HTTP/1.1 and HTTP/2.

```go
package streaming

import (
	"fmt"
	"net/http"
	"time"
)

func OrderStatusSSEHandler(w http.ResponseWriter, r *http.Request) {
	// http.NewResponseController (Go 1.20+) cleanly flushes even through wrapped ResponseWriters!
	rc := http.NewResponseController(w)

	w.Header().Set("Content-Type", "text/event-stream")
	w.Header().Set("Cache-Control", "no-cache")
	w.Header().Set("Connection", "keep-alive")

	ticker := time.NewTicker(1 * time.Second)
	defer ticker.Stop()

	statuses := []string{"PENDING", "PAID", "PACKING", "SHIPPED"}
	for i := 0; i < len(statuses); i++ {
		select {
		case <-r.Context().Done():
			return // Client disconnected cleanly
		case <-ticker.C:
			_, _ = fmt.Fprintf(w, "id: %d\nevent: order_update\ndata: {\"status\":%q}\n\n", i+1, statuses[i])
			if err := rc.Flush(); err != nil {
				return
			}
		}
	}
}
```

### 11.2 gRPC Server-Streaming & Bidirectional Streaming Pattern

```go
package streaming

import (
	"context"
	"io"
	"time"
)

// ServerStream simulates streaming order events until client cancels or stream ends.
type EventPayload struct {
	OrderID string
	Status  string
	UnixMs  int64
}

type ServerSender interface {
	Send(*EventPayload) error
	Context() context.Context
}

func StreamOrderUpdates(userID string, stream ServerSender) error {
	ticker := time.NewTicker(500 * time.Millisecond)
	defer ticker.Stop()

	for count := 0; count < 5; count++ {
		select {
		case <-stream.Context().Done():
			return stream.Context().Err()
		case t := <-ticker.C:
			if err := stream.Send(&EventPayload{
				OrderID: "ord-" + userID,
				Status:  "IN_TRANSIT",
				UnixMs:  t.UnixMilli(),
			}); err != nil {
				return err
			}
		}
	}
	return nil
}

// BidiChatStream demonstrates the canonical io.EOF loop for bidirectional gRPC streams.
type BidiStream interface {
	Recv() (*EventPayload, error)
	Send(*EventPayload) error
}

func EchoOrderStream(stream BidiStream) error {
	for {
		msg, err := stream.Recv()
		if err == io.EOF {
			return nil // Client closed send direction cleanly
		}
		if err != nil {
			return err
		}
		msg.Status = "ACK:" + msg.Status
		if err := stream.Send(msg); err != nil {
			return err
		}
	}
}
```

---

## 12. Testing REST (`httptest`) & gRPC (`bufconn`) In-Memory

### 12.1 Testing Chi/Gin Handlers with `net/http/httptest` (No Open TCP Ports!)

```go
package transport_test

import (
	"bytes"
	"context"
	"encoding/json"
	"log/slog"
	"net/http"
	"net/http/httptest"
	"os"
	"testing"
	"time"

	"github.com/example/orderauth/internal/auth"
	"github.com/example/orderauth/internal/domain"
	"github.com/example/orderauth/internal/service"
	"github.com/example/orderauth/internal/transport"
)

type fakeOrderRepo struct {
	store map[string]*domain.Order
}

func (f *fakeOrderRepo) Create(_ context.Context, in domain.CreateOrderInput) (*domain.Order, error) {
	if _, exists := f.store[in.IdempotencyKey]; exists {
		return nil, domain.ErrDuplicateOrder
	}
	o := &domain.Order{
		ID:             "ord-123",
		UserID:         in.UserID,
		IdempotencyKey: in.IdempotencyKey,
		AmountCents:    in.AmountCents,
		Currency:       in.Currency,
		Status:         domain.StatusConfirmed,
	}
	f.store[in.IdempotencyKey] = o
	f.store[o.ID] = o
	return o, nil
}

func (f *fakeOrderRepo) GetByID(_ context.Context, id string) (*domain.Order, error) {
	o, ok := f.store[id]
	if !ok {
		return nil, domain.ErrOrderNotFound
	}
	return o, nil
}

func TestCreateOrderEndpoint(t *testing.T) {
	repo := &fakeOrderRepo{store: make(map[string]*domain.Order)}
	logger := slog.New(slog.NewTextHandler(os.Stderr, nil))
	svc := service.NewOrderService(repo, logger)
	jwtMgr := auth.NewJWTManager("test-secret", 1*time.Hour)
	router := transport.NewChiRouter(svc, jwtMgr)

	token, err := jwtMgr.Issue("user-1", "USER")
	if err != nil {
		t.Fatal(err)
	}

	body := bytes.NewBufferString(`{"amount_cents":2500,"currency":"USD"}`)
	req := httptest.NewRequest(http.MethodPost, "/api/v1/orders", body)
	req.Header.Set("Authorization", "Bearer "+token)
	req.Header.Set("Idempotency-Key", "idem-001")
	req.Header.Set("Content-Type", "application/json")

	rec := httptest.NewRecorder()
	router.ServeHTTP(rec, req)

	if rec.Code != http.StatusCreated {
		t.Fatalf("expected 201, got %d: %s", rec.Code, rec.Body.String())
	}

	var got domain.Order
	if err := json.NewDecoder(rec.Body).Decode(&got); err != nil {
		t.Fatal(err)
	}
	if got.AmountCents != 2500 || got.Status != domain.StatusConfirmed {
		t.Fatalf("unexpected order response: %+v", got)
	}
}
```

### 12.2 Testing gRPC Servers In-Memory with `google.golang.org/grpc/test/bufconn`

`bufconn` creates an in-memory `net.Listener` so your gRPC tests run in microseconds without binding real OS ports or colliding in parallel CI:

```go
package grpc_test

import (
	"context"
	"net"
	"testing"

	"google.golang.org/grpc"
	"google.golang.org/grpc/credentials/insecure"
	"google.golang.org/grpc/test/bufconn"
)

func startInMemoryGRPC(t *testing.T, register func(*grpc.Server)) *grpc.ClientConn {
	t.Helper()
	lis := bufconn.Listen(1024 * 1024)
	srv := grpc.NewServer()
	register(srv)

	go func() {
		_ = srv.Serve(lis)
	}()
	t.Cleanup(func() {
		srv.GracefulStop()
		_ = lis.Close()
	})

	conn, err := grpc.NewClient("passthrough:///bufnet",
		grpc.WithContextDialer(func(ctx context.Context, _ string) (net.Conn, error) {
			return lis.DialContext(ctx)
		}),
		grpc.WithTransportCredentials(insecure.NewCredentials()),
	)
	if err != nil {
		t.Fatalf("grpc dial bufconn: %v", err)
	}
	t.Cleanup(func() { _ = conn.Close() })
	return conn
}
```

### 12.3 Quick-Reference: When to Pick Which Web Stack?

1. **Pure `net/http` (Go 1.22+):** Small internal services, webhooks, or libraries where zero external dependencies matter most.
2. **`Chi`:** Standard production REST APIs where you want clean route groups, radix-tree speed, and 100% compatibility with `net/http` middlewares (OpenTelemetry, Prometheus, CORS).
3. **`Gin`:** Teams migrating from Express/Spring who want built-in struct validation (`binding:"required"`), massive community plugins, and fast JSON helpers.
4. **`Echo`:** Teams that love `func(echo.Context) error` centralized error handling.
5. **`Fiber`:** Specialized edge proxies or ultra-high-QPS HTTP/1.1 benchmarks where `fasthttp`'s zero-allocation buffer model is explicitly understood and HTTP/2 is terminated at an upstream Envoy/Nginx proxy.
6. **`gRPC`:** Internal service-to-service communication requiring strict `.proto` contracts, streaming, and HTTP/2 multiplexing.

---

## 13. Production Observability: Health Probes, Prometheus Metrics & OpenTelemetry

### 13.1 Kubernetes `/healthz` (Liveness) vs `/readyz` (Readiness)

Never put database pings inside `/healthz` (liveness)! If PostgreSQL blips for 3 seconds and `/healthz` fails, Kubernetes restarts every API pod simultaneously, turning a minor DB hiccup into a full outage. Put DB/Redis checks inside `/readyz` (readiness) so Kubernetes simply removes the pod from Service endpoints until DB recovers.

```go
package probes

import (
	"context"
	"encoding/json"
	"net/http"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
)

func LivenessHandler(w http.ResponseWriter, _ *http.Request) {
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write([]byte(`{"status":"alive"}`))
}

func ReadinessHandler(pool *pgxpool.Pool) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		ctx, cancel := context.WithTimeout(r.Context(), 1*time.Second)
		defer cancel()

		if err := pool.Ping(ctx); err != nil {
			w.Header().Set("Content-Type", "application/json")
			w.WriteHeader(http.StatusServiceUnavailable)
			_ = json.NewEncoder(w).Encode(map[string]string{
				"status": "not_ready",
				"reason": "postgres_unreachable",
			})
			return
		}
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write([]byte(`{"status":"ready"}`))
	}
}
```

### 13.2 Prometheus RED Metrics Middleware (Rate, Errors, Duration)

Avoid high-cardinality labels like `r.URL.Path` (which puts `/orders/123` and `/orders/456` into separate Prometheus time series, causing OOM!). Always use the **matched route pattern** (`chi.RouteContext(r.Context()).RoutePattern()` or `c.FullPath()` in Gin).

```go
package metrics

import (
	"net/http"
	"strconv"
	"time"

	"github.com/go-chi/chi/v5"
	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/promauto"
)

var (
	httpRequestsTotal = promauto.NewCounterVec(
		prometheus.CounterOpts{
			Name: "http_requests_total",
			Help: "Total HTTP requests partitioned by method, route, and status.",
		},
		[]string{"method", "route", "status"},
	)

	httpRequestDuration = promauto.NewHistogramVec(
		prometheus.HistogramOpts{
			Name:    "http_request_duration_seconds",
			Help:    "HTTP request latency distribution.",
			Buckets: []float64{0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5},
		},
		[]string{"method", "route"},
	)
)

type statusWrap struct {
	http.ResponseWriter
	code int
}

func (s *statusWrap) WriteHeader(code int) {
	s.code = code
	s.ResponseWriter.WriteHeader(code)
}

func PrometheusMiddleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		start := time.Now()
		sw := &statusWrap{ResponseWriter: w, code: http.StatusOK}
		next.ServeHTTP(sw, r)

		routePattern := chi.RouteContext(r.Context()).RoutePattern()
		if routePattern == "" {
			routePattern = "unmatched"
		}
		dur := time.Since(start).Seconds()
		httpRequestsTotal.WithLabelValues(r.Method, routePattern, strconv.Itoa(sw.code)).Inc()
		httpRequestDuration.WithLabelValues(r.Method, routePattern).Observe(dur)
	})
}
```

### 13.3 OpenTelemetry Context Propagation (HTTP + gRPC)

In Go, OpenTelemetry (`go.opentelemetry.io/otel`) stores spans directly inside `context.Context`.
- **HTTP:** Wrap your router with `otelhttp.NewHandler(router, "order-auth-svc")` and your client with `otelhttp.NewTransport(baseTransport)`.
- **gRPC:** Pass `grpc.StatsHandler(otelgrpc.NewServerHandler())` and `grpc.StatsHandler(otelgrpc.NewClientHandler())`—automatically propagating `traceparent` headers across REST $\to$ gRPC $\to$ PostgreSQL (`otelpgx`)!

### 13.4 Per-IP Token-Bucket Rate Limiting & CORS Middleware

```go
package middleware

import (
	"net"
	"net/http"
	"sync"
	"time"

	"golang.org/x/time/rate"
)

type visitor struct {
	limiter  *rate.Limiter
	lastSeen time.Time
}

// PerIPRateLimiter limits each client IP to rps requests/sec with a burst allowance.
type PerIPRateLimiter struct {
	mu       sync.Mutex
	visitors map[string]*visitor
	rps      rate.Limit
	burst    int
}

func NewPerIPRateLimiter(rps rate.Limit, burst int) *PerIPRateLimiter {
	rl := &PerIPRateLimiter{
		visitors: make(map[string]*visitor),
		rps:      rps,
		burst:    burst,
	}
	go rl.cleanupLoop()
	return rl
}

func (rl *PerIPRateLimiter) getLimiter(ip string) *rate.Limiter {
	rl.mu.Lock()
	defer rl.mu.Unlock()
	v, ok := rl.visitors[ip]
	if !ok {
		lim := rate.NewLimiter(rl.rps, rl.burst)
		rl.visitors[ip] = &visitor{limiter: lim, lastSeen: time.Now()}
		return lim
	}
	v.lastSeen = time.Now()
	return v.limiter
}

func (rl *PerIPRateLimiter) cleanupLoop() {
	ticker := time.NewTicker(3 * time.Minute)
	defer ticker.Stop()
	for range ticker.C {
		rl.mu.Lock()
		for ip, v := range rl.visitors {
			if time.Since(v.lastSeen) > 5*time.Minute {
				delete(rl.visitors, ip)
			}
		}
		rl.mu.Unlock()
	}
}

func (rl *PerIPRateLimiter) Middleware(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		ip, _, err := net.SplitHostPort(r.RemoteAddr)
		if err != nil {
			ip = r.RemoteAddr
		}
		if !rl.getLimiter(ip).Allow() {
			w.Header().Set("Retry-After", "1")
			http.Error(w, `{"error":"rate limit exceeded"}`, http.StatusTooManyRequests)
			return
		}
		next.ServeHTTP(w, r)
	})
}
```
