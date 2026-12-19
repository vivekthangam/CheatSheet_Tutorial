# Rust Mastery Roadmap — From Zero & Java Mental Models to Production Systems

> **Target Audience**: Complete beginners to Rust, backend engineers, and **Java / JVM developers** transitioning to zero-cost abstractions, fearless concurrency, and systems-grade reliability.
> **Pedagogy**: Every module teaches **Plain-English Intuition FIRST**, **For Java Developers SECOND**, **Deep Compiler & Runtime Internals THIRD**, **5+ Production War Room RCAs**, and a **Complete Real-Time Project**.

---

## Learning Path & Module Index

| # | Module | Core Focus | Key Crates & Concepts | Target Depth |
|---|---|---|---|---|
| **00** | **[00_README_rust_roadmap.md](./00_README_rust_roadmap.md)** | Master index, learning order, existing guide integration | Roadmap, Java-to-Rust translation table, study plan | Index |
| **01** | **[01_rust_basics_ownership_lifetimes_traits.md](./01_rust_basics_ownership_lifetimes_traits.md)** | Core language, memory model, type system, smart pointers | Stack vs Heap, Ownership, Borrowing, Lifetimes, NLL, Drop Flags, `Result`/`Option`, Traits, Generics, `dyn Trait` vtables, `Box`/`Rc`/`Arc`/`RefCell`/`Mutex`, `UnsafeCell`, `Send`/`Sync` | 2,050+ lines |
| **02** | **[02_rust_web_frameworks_axum_actix_tonic_sqlx.md](./02_rust_web_frameworks_axum_actix_tonic_sqlx.md)** | HTTP, gRPC, middleware, serialization, compile-time SQL | `TcpListener`/`hyper`, `Axum` + `Tower` (`Service`/`Layer`), `Actix-Web`, `Tonic` (gRPC), `Serde`, `SQLx` vs `Diesel` | 2,050+ lines |
| **03** | **[03_rust_cli_tools_clap_ratatui_indicatif.md](./03_rust_cli_tools_clap_ratatui_indicatif.md)** | Production CLIs, TUIs, structured logging, error ergonomics | `std::env::args` vs `clap` v4, `indicatif`, `dialoguer`, `ratatui`, `tracing`, `anyhow`/`thiserror` | 2,050+ lines |
| **04** | **[04_rust_async_tokio_testing_and_cargo.md](./04_rust_async_tokio_testing_and_cargo.md)** | Async runtime internals, parallelism, testing, static builds | `Future` polling, `Pin`/`Unpin`, `Tokio` work-stealing, `select!` cancellation safety, `Rayon`, `cargo test`/`proptest`/`criterion`/`clippy`/`miri`, musl & distroless Docker | 2,050+ lines |

---

## Companion Guides in `systems-languages/`

This `rust-mastery/` suite builds directly on top of the existing foundational guides in `../systems-languages/`. Use them side-by-side:

1. **[Rust Master Guide](../systems-languages/rust_master_guide.md)** — Comprehensive reference covering Rust syntax, standard library idioms, memory safety patterns, and core language mechanics.
2. **[Rust Technical Terms Master Guide](../systems-languages/rust_technical_terms_master_guide.md)** — Deep glossary of Rust compiler, type-system, and systems terminology (borrow checker, MIR, monomorphization, fat pointers, variance, coherence, orphan rule).
3. **[Rust & Golang Technical Terms Master Guide](../systems-languages/rust_golang_technical_terms_master_guide.md)** — Side-by-side comparison of Rust and Go runtime models, concurrency primitives, garbage collection vs ownership, and systems trade-offs.

---

## Quick Java-to-Rust Mental Model Bridge

| Java / Spring Boot Concept | Rust Equivalent | Key Difference |
|---|---|---|
| JVM Garbage Collector (G1/ZGC) | Ownership + RAII (`Drop` trait) | Deterministic deallocation at compile time; zero GC pauses |
| `Object` reference (nullable by default) | `T`, `&T`, `&mut T`, `Option<T>` | Null does not exist; optionality is encoded in the type system |
| Checked & Unchecked Exceptions (`try/catch`) | `Result<T, E>` + `?` operator | Errors are values; impossible to silently ignore unhandled `Result` |
| `interface` + dynamic dispatch | `trait` (static `impl Trait` or dynamic `dyn Trait`) | Zero-cost monomorphization by default; opt-in vtables via `dyn` |
| `synchronized` / `ReentrantLock` | `Mutex<T>` / `RwLock<T>` | Lock **owns** the data inside it; compiler prevents accessing `T` without locking |
| `ThreadLocal` / `volatile` / `Atomic*` | `Send` / `Sync` marker traits + `std::sync::atomic` | Data-race freedom enforced at compile time |
| `ExecutorService` / Virtual Threads (Loom) | `Tokio` runtime (`Future` + `async/await`) | Stackless state machines; zero per-task stack allocation |
| Spring Web / Tomcat / Netty | `Axum` + `Tower` / `Actix-Web` / `hyper` | Composable `Service` middleware without reflection or runtime proxies |
| Jackson (`ObjectMapper`) | `Serde` (`#[derive(Serialize, Deserialize)]`) | Compile-time code generation; zero runtime reflection |
| JPA / Hibernate / JDBC | `SQLx` (compile-time checked SQL) / `Diesel` | SQL syntax & column types verified against live DB schema at compile time |
| Picocli / JLine | `clap` v4 + `ratatui` + `indicatif` + `dialoguer` | Single static native binary with sub-millisecond startup |
| Maven / Gradle + JUnit + JMH | `Cargo` + `cargo test` + `proptest` + `criterion` | Unified package manager, build tool, test runner, linter (`clippy`), and UB detector (`miri`) |

---

## Recommended Study Plan (4-Week Mastery Track)

### Week 1: Ownership, Lifetimes, Traits & Smart Pointers
- Read **[01_rust_basics_ownership_lifetimes_traits.md](./01_rust_basics_ownership_lifetimes_traits.md)** end-to-end.
- Cross-reference terms in **[Rust Technical Terms Master Guide](../systems-languages/rust_technical_terms_master_guide.md)**.
- Build the **Zero-Copy In-Memory Cache & Rule Engine** project in Module 01.

### Week 2: Production Web Services, gRPC & Compile-Time SQL
- Read **[02_rust_web_frameworks_axum_actix_tonic_sqlx.md](./02_rust_web_frameworks_axum_actix_tonic_sqlx.md)**.
- Trace how `TcpListener` -> `hyper` -> `Tower` -> `Axum` layers compose without reflection.
- Build the **Production Axum + SQLx + Tower Rate-Limited REST & gRPC API** in Module 02.

### Week 3: High-Speed CLIs, TUIs & Observability
- Read **[03_rust_cli_tools_clap_ratatui_indicatif.md](./03_rust_cli_tools_clap_ratatui_indicatif.md)**.
- Compare manual `std::env::args` parsing with `clap` v4 derive macros and `thiserror`/`anyhow` error boundaries.
- Build the **Blazing-Fast Parallel Log & File Inspector CLI + Ratatui Dashboard** in Module 03.

### Week 4: Async Internals, Tokio, Testing & Static Deployment
- Read **[04_rust_async_tokio_testing_and_cargo.md](./04_rust_async_tokio_testing_and_cargo.md)**.
- Compare Rust's `Tokio` vs Go's goroutines in **[Rust & Golang Technical Terms Master Guide](../systems-languages/rust_golang_technical_terms_master_guide.md)**.
- Build the **Async Concurrent Crawler & Benchmark Suite** in Module 04 and package a `< 15 MB` musl distroless container.
