# Module 04: Async Rust, `Tokio`, `Rayon`, Testing & Cargo Packaging

> **Prerequisites**: [Module 01](./01_rust_basics_ownership_lifetimes_traits.md), [Module 02](./02_rust_web_frameworks_axum_actix_tonic_sqlx.md).
> **Companion References**:
> - [Rust Master Guide](../systems-languages/rust_master_guide.md)
> - [Rust Technical Terms Master Guide](../systems-languages/rust_technical_terms_master_guide.md)
> - [Rust & Golang Technical Terms Master Guide](../systems-languages/rust_golang_technical_terms_master_guide.md)
> - [Rust Mastery Roadmap](./00_README_rust_roadmap.md)

---

## 1. Async Rust (`Future` Polling, `Pin`/`Unpin`, `Tokio`)

### 1.1 Plain-English Explanation FIRST

Imagine a **chess grandmaster playing 1,000 games simultaneously**:
- **OS Threads (1 thread per connection)**: Hiring 1,000 separate grandmasters. Each one needs their own table, chair, and 2–8 MB stack of memory—even while sitting idle waiting for the opponent to move.
- **Async / `Tokio` (10 worker threads handling 100,000 tasks)**: One grandmaster walks from board to board. At Board #1, she makes a move and leaves—she does **not** stand there staring at the board waiting for the opponent! When the opponent finally moves, a bell rings (**`Waker`**), and the grandmaster comes back to Board #1.

#### How Rust Async Differs From JavaScript, Python & Go
In JavaScript (`Promise`), Python (`asyncio`), and Go (goroutines), async tasks **start running immediately** when created and allocate on the heap (or a 2 KB+ resizable stack in Go).
In Rust:
1. **`Future`s are LAZY**: Calling an `async fn fetch_user()` does **nothing** until you `.await` it or pass it to `tokio::spawn(...)`! It just constructs a tiny state-machine struct on the stack.
2. **Zero-Allocation State Machines**: `rustc` compiles every `async fn` into an `enum` where each `.await` point is a variant holding *only* the local variables that survive across that `.await`.
3. **Poll-Based (Pull) Model**: Nothing advances unless an executor (`Tokio`) calls `Future::poll(&mut self, cx)`:
   - Returns **`Poll::Ready(val)`** -> done!
   - Returns **`Poll::Pending`** -> not ready yet; the I/O driver (`epoll`/`kqueue`/`IOCP`) saves `cx.waker().clone()` and will wake the task when the socket becomes readable.

---

### 1.2 For Java Developers SECOND

| Java Concurrency / Project Loom | Rust Async (`Tokio`) & `Rayon` | Key Difference |
|---|---|---|
| `CompletableFuture<T>` (eager, callback-chained) | `Future<Output = T>` (lazy state machine, `.await`) | Zero per-stage heap allocation unless `Box::pin` is used |
| **Java 21 Virtual Threads** (stackful, M:N mounted on ForkJoinPool) | **Tokio Tasks** (stackless state machines) | Virtual threads store a heap stack chunk (~few KB); Rust futures use exact compile-time bytes (~100–500 B) and have **zero** runtime GC |
| `ForkJoinPool.commonPool()` / Parallel Streams | **`Rayon`** (`par_iter()`) | Dedicated CPU-bound work-stealing pool; never mix blocking CPU work onto Tokio's I/O pool! |
| `BlockingQueue` / `SynchronousQueue` | `tokio::sync::mpsc`, `oneshot`, `broadcast`, `watch` | Async-aware (never blocks OS thread!) with compile-time `Send` checks |
| `StructuredTaskScope` / `CompletableFuture.anyOf` | `tokio::join!`, `tokio::try_join!`, `tokio::select!` | `select!` cancels losing branches deterministically by dropping their `Future`! |

---

### 1.3 Deep Technical Internals: `Future`, `Pin<P>` & `Unpin`

#### 1. What `Future` Actually Looks Like
```rust
use std::future::Future;
use std::pin::Pin;
use std::task::{Context, Poll};

pub struct CountdownFuture {
    remaining: u8,
}

impl Future for CountdownFuture {
    type Output = &'static str;

    fn poll(mut self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<Self::Output> {
        if self.remaining == 0 {
            Poll::Ready("liftoff!")
        } else {
            self.remaining -= 1;
            // Tell the executor we are ready to be polled again!
            // (For real I/O, the OS epoll reactor calls `waker.wake()` when bytes arrive.)
            cx.waker().wake_by_ref();
            Poll::Pending
        }
    }
}
```

#### 2. Why Does `Pin<&mut Self>` Exist? (The Self-Referential State Machine Problem)
Consider this completely normal `async fn`:
```rust,ignore
async fn self_ref_example() {
    let buf = [1_u8; 64];
    let slice = &buf[0..16]; // `slice` is a pointer INTO `buf`!
    some_io(slice).await;    // <-- SUSPENSION POINT! Both `buf` and `slice` live inside the Future struct!
    println!("{:?}", slice);
}
```
When `rustc` compiles `self_ref_example()` into a state machine struct:
```text
enum __SelfRefFuture {
    Start,
    AwaitingSomeIo {
        buf: [u8; 64],
        slice: *const [u8], // POINTS DIRECTLY TO `self.buf`!
    },
    Done,
}
```
If you moved `__SelfRefFuture` to a different memory address (e.g., `mem::swap` or pushing into a `Vec`) **after** it was polled once, `buf` would move to the new address, **while `slice` would still point to the old address** -> Use-After-Free!

**`Pin<P>` solves this at compile time**:
- **`Pin<&mut T>`** is a wrapper that **forbids moving `T` in memory** (you cannot get `&mut T` out of `Pin<&mut T>` unless `T: Unpin`).
- **`Unpin`** is an auto-trait implemented by 99% of normal types (`i32`, `String`, `Vec<T>`—types with no self-referential pointers). For `T: Unpin`, `Pin<&mut T>` is a no-op!
- Compiler-generated `async fn` futures are **`!Unpin`** (pinned!). Once polled, they stay pinned in one spot (either on the heap via `Box::pin(fut)` or pinned to the current stack frame via `tokio::pin!(fut)`).

---

## 2. `Tokio` Multi-Threaded Work-Stealing Runtime & Channels

### 2.1 Plain-English Explanation FIRST

**`Tokio`** is not just an event loop—it has **three** engines working together:
1. **The I/O Reactor (`mio` -> `epoll` / `kqueue` / `IOCP`)**: Watches thousands of TCP/UDP sockets and wakes tasks when bytes arrive.
2. **The Timer Wheel**: Hierarchical hashed timing wheel for `tokio::time::sleep` and `timeout` (`O(1)` insert/cancel).
3. **The Work-Stealing Multi-Threaded Scheduler**: Runs `N` worker threads (1 per CPU core). Each thread has its own local task queue (lock-free LIFO/FIFO). If Worker 1 runs out of tasks, it **steals half of Worker 2's queue**—keeping all CPU cores balanced!

### 2.2 `tokio::spawn`, `JoinSet` & `spawn_blocking`
- **`tokio::spawn(async move { ... })`**: Schedules a new independent task onto the work-stealing pool. Requires `Send + 'static`.
- **`tokio::task::JoinSet`**: Manages a dynamic group of spawned tasks and yields their results as each finishes (great for bounded fan-out!).
- **`tokio::task::spawn_blocking(|| ...)`**: Runs synchronous/CPU-heavy/blocking-FS code on a separate expandable thread pool (up to 512 threads) so Tokio's I/O workers never stall!

### 2.3 The 4 Tokio Channels (Choose the Right Pipe)

| Channel | Pattern | Backpressure? | Best Use Case |
|---|---|---|---|
| **`mpsc::channel(cap)`** | Many producers -> 1 consumer | **Yes** (`send().await` waits when full) | Job queues, log pipelines, actor mailboxes |
| **`oneshot::channel()`** | 1 producer -> 1 consumer (single value) | N/A | Returning an RPC/actor reply to a specific caller |
| **`broadcast::channel(cap)`** | Many producers -> Many consumers (every receiver gets every msg) | Ring buffer (slow receivers get `Lagged`) | WebSocket chat, event buses, shutdown signals |
| **`watch::channel(init)`** | 1+ producers -> Many consumers (latest value only) | Overwrites old value | Live config reload, health status, shutdown flag |

---

## 3. `tokio::select!` & Cancellation Safety

### 3.1 Plain-English Explanation FIRST

`tokio::select!` races multiple async operations concurrently and runs the branch that finishes **first**, **automatically cancelling (dropping) all other branches**:
```rust,ignore
tokio::select! {
    msg = rx.recv() => { /* handle message */ }
    _ = tokio::time::sleep(Duration::from_secs(5)) => { /* timeout! */ }
}
```

#### The Hidden Trap: **Cancellation Safety**
When a `select!` branch loses the race, **its `Future` is dropped immediately—even if it was halfway through an `.await`!**
- **Cancellation-Safe**: `mpsc::Receiver::recv()`, `watch::Receiver::changed()`, `TcpListener::accept()`, `tokio::io::AsyncReadExt::read_buf()`. If dropped before returning, **no data is lost**.
- **NOT Cancellation-Safe**: `tokio::io::AsyncReadExt::read_exact(&mut buf)` or `Lines::next_line()`! If `read_exact` already read 50 of 100 bytes from the socket and another `select!` branch wins, `read_exact` is dropped and those 50 bytes are **gone forever**!

**How to Fix Non-Cancellation-Safe Futures in a `select!` Loop**:
Create the future **outside** the `loop`, pin it with `tokio::pin!`, and poll `&mut fut` inside `select!` so it **resumes** on the next iteration instead of recreating and dropping it!
```rust,ignore
async fn loop_with_pinned_sleep(mut rx: tokio::sync::mpsc::Receiver<String>) {
    let deadline = tokio::time::sleep(std::time::Duration::from_secs(10));
    tokio::pin!(deadline); // Pin ONCE outside the loop!

    loop {
        tokio::select! {
            // `&mut deadline` is NOT dropped when `rx.recv()` wins!
            // The 10-second timer keeps counting down across iterations!
            _ = &mut deadline => {
                println!("overall 10s deadline expired");
                break;
            }
            Some(msg) = rx.recv() => {
                println!("got: {msg}");
            }
        }
    }
}
```

---

## 4. `Rayon` CPU Parallelism (`Tokio` vs `Rayon`)

### 4.1 Plain-English Explanation FIRST

A common beginner mistake is using `tokio::spawn` to parallelize heavy CPU work (image resizing, JSON compression, SHA-256 hashing, matrix math).
- **`Tokio`** is built for **waiting** (millions of I/O sockets spending 99% of their time waiting on the network).
- **`Rayon`** is built for **computing** (saturating 100% of CPU cores with zero-overhead work-stealing over data).

Turning any sequential `.iter()` into parallel execution across all CPU cores takes **3 characters**: `.par_iter()`!
```rust,ignore
use rayon::prelude::*;

pub fn parallel_sum_of_squares(nums: &[u64]) -> u64 {
    nums.par_iter().map(|&x| x * x).sum()
}
```

#### Bridging `Tokio` + `Rayon` Safely (Never Block Tokio Workers!)
If an async `Tokio` handler needs to run a `Rayon` computation, bridge them with `rayon::spawn` + `tokio::sync::oneshot` (zero blocking on Tokio threads!):
```rust,ignore
pub async fn compute_in_rayon(data: Vec<u64>) -> u64 {
    let (tx, rx) = tokio::sync::oneshot::channel();
    rayon::spawn(move || {
        let sum = parallel_sum_of_squares(&data);
        let _ = tx.send(sum);
    });
    rx.await.expect("rayon task panicked")
}
```

---

## 5. Testing, Property Testing, Benchmarking & Quality Tooling

### 5.1 Plain-English Explanation FIRST + Java Bridge

| Tool | Plain-English Purpose | Java Equivalent | Command |
|---|---|---|---|
| **`cargo test`** | Unit (`#[test]`), integration (`tests/*.rs`), and doc-tests (`///` examples!) | JUnit 5 + Maven Surefire | `cargo test` (or `cargo nextest run` for 3x faster parallel runner) |
| **`proptest`** | Generates hundreds of random edge-case inputs and shrinks failing cases to minimal repro | jqwik | `cargo test` |
| **`criterion`** | Statistical microbenchmarks with warmup, outlier detection, and regression % reports | JMH (Java Microbenchmark Harness) | `cargo bench` |
| **`clippy`** | 700+ lints catching performance bugs, anti-patterns, and subtle mistakes | SpotBugs / SonarLint / ErrorProne | `cargo clippy --all-targets -- -D warnings` |
| **`miri`** | Executes tests in a strict MIR VM to catch Undefined Behavior in `unsafe` code | (No direct JVM equivalent; closest is ASan/UBSan) | `cargo +nightly miri test` |
| **`cargo-deny` / `cargo-audit`** | Scans `Cargo.lock` for CVEs (RustSec) and banned licenses | OWASP Dependency-Check | `cargo audit` |

### 5.2 Property-Based Testing With `proptest`
Instead of writing 3 hand-picked unit tests, **`proptest`** verifies invariants across **hundreds of randomized inputs** (empty strings, Unicode emojis, `u64::MAX`, whitespace) and automatically **shrinks** any failure to the smallest failing input:
```rust,ignore
use proptest::prelude::*;

fn normalize_url_path(raw: &str) -> String {
    let trimmed = raw.trim().trim_end_matches('/');
    if trimmed.is_empty() {
        "/".to_string()
    } else if trimmed.starts_with('/') {
        trimmed.to_string()
    } else {
        format!("/{trimmed}")
    }
}

proptest! {
    #[test]
    fn normalized_path_always_starts_with_slash_and_is_idempotent(s in ".*") {
        let once = normalize_url_path(&s);
        let twice = normalize_url_path(&once);
        prop_assert!(once.starts_with('/'));
        prop_assert_eq!(once, twice); // Idempotence invariant!
    }
}
```

### 5.3 Statistical Microbenchmarking With `criterion` (`std::hint::black_box`)
**Crucial Rule**: Without `std::hint::black_box(...)`, LLVM sees that your benchmark's return value isn't used or its input is constant, and **deletes your entire function at compile time**, reporting `0.2 ns`!
```rust,ignore
// benches/parse_bench.rs
use criterion::{black_box, criterion_group, criterion_main, Criterion};

fn bench_url_normalize(c: &mut Criterion) {
    let sample = "/api/v1/orders/// ";
    c.bench_function("normalize_url_path", |b| {
        b.iter(|| {
            // `black_box` prevents LLVM from constant-folding or dead-code-eliminating!
            let res = super::normalize_url_path(black_box(sample));
            black_box(res)
        })
    });
}

criterion_group!(benches, bench_url_normalize);
criterion_main!(benches);
```

### 5.4 Strict CI `clippy` Configuration
Add `[workspace.lints.clippy]` in `Cargo.toml` (or run in CI):
```toml
[lints.clippy]
all = { level = "deny", priority = -1 }
unwrap_used = "warn"
expect_used = "warn"
```
Run in CI: `cargo clippy --workspace --all-targets -- -D warnings`.

---

## 6. Cargo Workspaces, `musl` Static Binaries & `< 12 MB` Docker Containers

### 6.1 Cargo Workspaces (Multi-Crate Monorepo)
When a project grows, split it into a **Cargo Workspace** (`Cargo.toml` at root with `[workspace] members = ["crates/core", "crates/api", "crates/cli"]`).
Benefits:
- Shared `Cargo.lock` and `target/` build cache across all crates.
- `[workspace.dependencies]` pins crate versions in one place.
- Clean compile-time boundaries (e.g., `core` cannot accidentally import `axum`).

### 6.2 Building True 100% Static `musl` Binaries (`< 12 MB` `FROM scratch` Docker!)
By default on Linux, `cargo build --release` dynamically links against `glibc` (`libc.so.6`). If you build on Ubuntu 24.04 (`glibc 2.39`) and copy the binary into Debian 11 (`glibc 2.31`), it crashes with `GLIBC_2.39 not found`!

**Solution**: Compile against **`x86_64-unknown-linux-musl`** (with pure-Rust `rustls` instead of OpenSSL!). The resulting binary has **zero dynamic library dependencies** (`ldd` prints `not a dynamic executable`) and runs on **any** Linux kernel in a `FROM scratch` container!

#### Production `Dockerfile` With `cargo-chef` Layer Caching + `musl` + `scratch`
```dockerfile
# Stage 1: Install cargo-chef + musl target
FROM rust:1.83-alpine AS chef
RUN apk add --no-cache musl-dev
RUN cargo install cargo-chef --locked
WORKDIR /app

# Stage 2: Compute dependency recipe
FROM chef AS planner
COPY . .
RUN cargo chef prepare --recipe-path recipe.json

# Stage 3: Build & cache dependencies (only re-runs when Cargo.toml/Cargo.lock change!)
FROM chef AS builder
COPY --from=planner /app/recipe.json recipe.json
RUN cargo chef cook --release --target x86_64-unknown-linux-musl --recipe-path recipe.json

# Stage 4: Build application binary
COPY . .
RUN cargo build --release --locked --target x86_64-unknown-linux-musl --bin my_service \
    && strip target/x86_64-unknown-linux-musl/release/my_service

# Stage 5: Ultra-minimal `scratch` runtime (~8-12 MB total image!)
FROM scratch
COPY --from=builder /etc/ssl/certs/ca-certificates.crt /etc/ssl/certs/
COPY --from=builder /app/target/x86_64-unknown-linux-musl/release/my_service /my_service
USER 65534:65534
ENTRYPOINT ["/my_service"]
```
*(Note: `rust-alpine` uses `musl` natively, or on Debian/Ubuntu run `rustup target add x86_64-unknown-linux-musl`. If your app makes HTTPS calls with `rustls-native-certs` or `webpki-roots`, include `/etc/ssl/certs/ca-certificates.crt`.)*

---

## 7. Production War Room: 7 Async, Tokio & Cargo RCAs

### RCA #1: `tokio::select!` Dropped Non-Cancellation-Safe `read_exact` Losing Framed Packets
- **Symptom**: Under high load, TCP binary protocol decoder randomly reported corrupted frame headers every few thousand messages.
- **Root Cause**: A `tokio::select!` loop raced `socket.read_exact(&mut header)` against `shutdown_rx.recv()`. Whenever a heartbeat or unrelated branch triggered, `read_exact` was dropped after reading 2 of 4 header bytes, permanently desynchronizing the TCP stream.
- **Fix**: Use **`tokio_util::codec::Framed`** (cancellation-safe internal `BytesMut` buffer) or `tokio::pin!` the `read_exact` future outside the `loop`.

### RCA #2: `std::thread::sleep` / `std::fs::read` Starved Tokio Runtime Workers
- **Symptom**: Adding a legacy sync library call inside an `async fn` caused unrelated WebSocket heartbeats and `/healthz` endpoints to stall for 5+ seconds.
- **Root Cause**: `std::thread::sleep` blocks the **OS worker thread**, preventing Tokio from polling the 500 other tasks queued on that thread.
- **Fix**: Always use `tokio::time::sleep` / `tokio::fs` for async I/O, and wrap unavoidable sync/CPU calls in `tokio::task::spawn_blocking(...)`. Detect accidental blocking in tests using `tokio-console`!

### RCA #3: `std::sync::MutexGuard` Held Across `.await` Deadlocked Worker Pool
- **Symptom**: Service deadlocked completely at ~200 RPS; CPU usage dropped to 0%.
- **Root Cause**: `let guard = map.lock().unwrap();` was held while calling `http_client.get(...).await`. Task A suspended while holding the OS mutex; Task B on the same thread called `map.lock()` and blocked the OS thread, preventing Task A from ever being woken.
- **Fix**: Drop `std::sync::MutexGuard` in a tight `{ ... }` scope *before* any `.await`, or switch to `tokio::sync::Mutex` when the lock must span `.await`.

### RCA #4: Unbounded `tokio::sync::mpsc::unbounded_channel` Caused OOMKill
- **Symptom**: Downstream Postgres slowdown caused Rust service RSS to spike from 20 MB to 4 GB in 90 seconds and OOMKill.
- **Root Cause**: Producer tasks pushed events into `mpsc::unbounded_channel()` faster than the DB writer could drain them, buffering millions of structs in RAM with zero backpressure.
- **Fix**: Always use **bounded** `mpsc::channel(1024)` so `tx.send().await` applies natural backpressure (or `try_send()` to shed load cleanly).

### RCA #5: `Future` Created Without `.await` or `tokio::spawn` Never Executed
- **Symptom**: Audit log webhook silently never fired in production despite tests passing.
- **Root Cause**: Developer wrote `send_audit_event(payload);` without `.await`—and ignored the compiler's `#[must_use]` warning (`unused implementer of Future that must be used`).
- **Fix**: Enable `#![deny(unused_must_use)]` in `lib.rs`/`main.rs` and always `.await` or `tokio::spawn(...)` every `Future`.

### RCA #6: `Rayon` `par_iter()` Called Directly Inside `tokio::spawn` Starved I/O
- **Symptom**: P99 HTTP latency spiked whenever a batch report endpoint ran `data.par_iter()`.
- **Root Cause**: Calling `par_iter()` directly on a Tokio worker thread blocks that Tokio thread until the entire Rayon job finishes.
- **Fix**: Bridge via `rayon::spawn` + `tokio::sync::oneshot` (or `spawn_blocking`) so Tokio worker threads stay 100% non-blocking.

### RCA #7: `musl` Allocator Performance Regression Under High Concurrency
- **Symptom**: Switching from `glibc` to `x86_64-unknown-linux-musl` cut Docker image size to 10 MB, **but** multi-threaded JSON throughput dropped by 40%!
- **Root Cause**: `musl`'s default `mallocng` allocator has a global lock/high contention under many threads allocating small `String`/`Vec`s simultaneously.
- **Fix**: Add **`tikv-jemallocator`** (or **`mimalloc`**) as `#[global_allocator]` in `main.rs`—restores (and often beats!) `glibc` throughput on `musl` static binaries!

---

## 8. Real-Time Project: Async Concurrent Crawler & Benchmark Suite (`turbo_crawl`)

This project demonstrates **every** concept in Module 04:
- **`Tokio`** bounded concurrency via `Arc<tokio::sync::Semaphore>` + `JoinSet`.
- **`tokio::sync::watch`** for cancellation-safe graceful shutdown across all worker tasks.
- **`Rayon`** CPU-parallel link extraction bridged cleanly via `oneshot` (zero blocking on Tokio I/O workers!).
- **`proptest`** property-based tests for URL normalization & deduplication invariants.
- **`criterion`** microbenchmarks with `std::hint::black_box`.

### Project Structure
```text
turbo_crawl/
├── Cargo.toml
├── src/
│   ├── lib.rs
│   ├── parser.rs
│   ├── crawler.rs
│   └── main.rs
├── tests/
│   └── prop_tests.rs
└── benches/
    └── crawl_bench.rs
```

### `Cargo.toml`
```toml
[package]
name = "turbo_crawl"
version = "0.1.0"
edition = "2021"

[dependencies]
anyhow = "1"
rayon = "1.10"
reqwest = { version = "0.12", default-features = false, features = ["rustls-tls"] }
tokio = { version = "1", features = ["full"] }
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter"] }
url = "2"

[dev-dependencies]
criterion = { version = "0.5", features = ["html_reports"] }
proptest = "1"

[[bench]]
name = "crawl_bench"
harness = false
```

### `src/lib.rs`
```rust,ignore
#![deny(unused_must_use)]

pub mod crawler;
pub mod parser;
```

### `src/parser.rs` (CPU-Parallel Link Extraction With `Rayon` + URL Normalization)
```rust,ignore
use rayon::prelude::*;
use url::Url;

/// Normalizes a URL by stripping fragments (`#section`) and trailing slashes.
pub fn normalize_url(base: &Url, href: &str) -> Option<String> {
    let mut resolved = base.join(href.trim()).ok()?;
    if !matches!(resolved.scheme(), "http" | "https") {
        return None;
    }
    resolved.set_fragment(None);
    let mut s = resolved.to_string();
    if s.ends_with('/') && resolved.path() != "/" {
        s.pop();
    }
    Some(s)
}

/// Extracts `<a href="...">` links from an HTML body.
/// Uses `Rayon` in parallel across chunks when HTML is large.
pub fn extract_links_sync(base_url: &str, html: &str) -> Vec<String> {
    let Ok(base) = Url::parse(base_url) else {
        return Vec::new();
    };

    let lines: Vec<&str> = html.lines().collect();
    let mut links: Vec<String> = lines
        .par_iter()
        .flat_map_iter(|line| extract_hrefs_from_line(line))
        .filter_map(|href| normalize_url(&base, href))
        .collect();

    links.sort();
    links.dedup();
    links
}

fn extract_hrefs_from_line(mut line: &str) -> Vec<&str> {
    let mut out = Vec::new();
    while let Some(idx) = line.find("href=\"") {
        let rest = &line[idx + 6..];
        if let Some(end) = rest.find('"') {
            out.push(&rest[..end]);
            line = &rest[end + 1..];
        } else {
            break;
        }
    }
    out
}

/// Bridges Tokio async world -> Rayon CPU thread pool without blocking Tokio workers!
pub async fn extract_links_async(base_url: String, html: String) -> Vec<String> {
    let (tx, rx) = tokio::sync::oneshot::channel();
    rayon::spawn(move || {
        let links = extract_links_sync(&base_url, &html);
        let _ = tx.send(links);
    });
    rx.await.unwrap_or_default()
}
```

### `src/crawler.rs` (Bounded `Semaphore` + `mpsc` + `watch` Cancellation-Safe Loop)
```rust,ignore
use std::collections::HashSet;
use std::sync::{Arc, Mutex};
use std::time::Duration;
use tokio::sync::{mpsc, watch, Semaphore};
use tokio::task::JoinSet;

use crate::parser::extract_links_async;

#[derive(Debug, Clone)]
pub struct CrawlConfig {
    pub max_concurrency: usize,
    pub max_pages: usize,
    pub request_timeout: Duration,
}

#[derive(Debug, Clone)]
pub struct CrawlResult {
    pub url: String,
    pub status: u16,
    pub discovered_links: usize,
}

pub async fn run_crawler(
    seed_url: String,
    cfg: CrawlConfig,
    mut shutdown_rx: watch::Receiver<bool>,
) -> anyhow::Result<Vec<CrawlResult>> {
    let client = reqwest::Client::builder()
        .timeout(cfg.request_timeout)
        .user_agent("turbo-crawl/0.1")
        .build()?;

    let visited = Arc::new(Mutex::new(HashSet::<String>::new()));
    let sem = Arc::new(Semaphore::new(cfg.max_concurrency));
    let (url_tx, mut url_rx) = mpsc::channel::<String>(256);

    visited.lock().unwrap().insert(seed_url.clone());
    url_tx.send(seed_url).await?;

    let mut tasks = JoinSet::new();
    let mut results = Vec::new();
    let mut active_workers = 0usize;

    loop {
        tokio::select! {
            // Cancellation-safe: `watch::Receiver::changed()` preserves state if dropped
            res = shutdown_rx.changed() => {
                if res.is_ok() && *shutdown_rx.borrow() {
                    tracing::warn!("shutdown requested, draining active crawl tasks");
                    break;
                }
            }
            // Wait for next queued URL (cancellation-safe!)
            Some(next_url) = url_rx.recv(), if results.len() + active_workers < cfg.max_pages => {
                let permit = sem.clone().acquire_owned().await?;
                let client_c = client.clone();
                let visited_c = Arc::clone(&visited);
                let tx_c = url_tx.clone();
                active_workers += 1;

                tasks.spawn(async move {
                    let _permit = permit; // Released automatically on Drop!
                    let res = fetch_and_extract(&client_c, &next_url).await;
                    if let Ok((status, links)) = res {
                        let count = links.len();
                        for link in links {
                            let is_new = visited_c.lock().unwrap().insert(link.clone());
                            if is_new {
                                // Best-effort enqueue; drop if channel full (backpressure)
                                let _ = tx_c.try_send(link);
                            }
                        }
                        Some(CrawlResult { url: next_url, status, discovered_links: count })
                    } else {
                        None
                    }
                });
            }
            // Reap completed worker tasks
            Some(joined) = tasks.join_next(), if !tasks.is_empty() => {
                active_workers = active_workers.saturating_sub(1);
                if let Ok(Some(crawl_res)) = joined {
                    results.push(crawl_res);
                }
                if (results.len() >= cfg.max_pages) || (active_workers == 0 && url_rx.is_empty()) {
                    break;
                }
            }
            else => {
                if active_workers == 0 {
                    break;
                }
            }
        }
    }

    Ok(results)
}

async fn fetch_and_extract(
    client: &reqwest::Client,
    url: &str,
) -> anyhow::Result<(u16, Vec<String>)> {
    let resp = client.get(url).send().await?;
    let status = resp.status().as_u16();
    let body = resp.text().await?;
    let links = extract_links_async(url.to_string(), body).await;
    Ok((status, links))
}
```

### `src/main.rs`
```rust,ignore
use std::time::Duration;
use tokio::sync::watch;
use turbo_crawl::crawler::{run_crawler, CrawlConfig};

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    tracing_subscriber::fmt::init();

    let (shutdown_tx, shutdown_rx) = watch::channel(false);
    tokio::spawn(async move {
        let _ = tokio::signal::ctrl_c().await;
        let _ = shutdown_tx.send(true);
    });

    let cfg = CrawlConfig {
        max_concurrency: 16,
        max_pages: 50,
        request_timeout: Duration::from_secs(5),
    };

    let results = run_crawler("https://example.com".into(), cfg, shutdown_rx).await?;
    println!("Crawled {} pages", results.len());
    Ok(())
}
```

### `tests/prop_tests.rs` (`proptest`)
```rust,ignore
use proptest::prelude::*;
use turbo_crawl::parser::{extract_links_sync, normalize_url};
use url::Url;

proptest! {
    #[test]
    fn normalize_never_returns_fragment(path in "[a-zA-Z0-9/_-]{0,30}", frag in "[a-z0-9]{0,10}") {
        let base = Url::parse("https://example.com").unwrap();
        let raw = format!("/{path}#{frag}");
        if let Some(norm) = normalize_url(&base, &raw) {
            prop_assert!(!norm.contains('#'));
            prop_assert!(norm.starts_with("https://example.com"));
        }
    }

    #[test]
    fn extract_links_deduplicates_identical_hrefs(count in 1usize..20) {
        let html = "<a href=\"/docs\">docs</a>\n".repeat(count);
        let links = extract_links_sync("https://example.com", &html);
        prop_assert_eq!(links, vec!["https://example.com/docs".to_string()]);
    }
}
```

### `benches/crawl_bench.rs` (`criterion`)
```rust,ignore
use criterion::{black_box, criterion_group, criterion_main, Criterion};
use turbo_crawl::parser::extract_links_sync;

fn bench_link_extraction(c: &mut Criterion) {
    let html = (0..500)
        .map(|i| format!("<a href=\"/item/{i}#top\">Item {i}</a>"))
        .collect::<Vec<_>>()
        .join("\n");

    c.bench_function("extract_500_links_rayon", |b| {
        b.iter(|| {
            let out = extract_links_sync(black_box("https://example.com"), black_box(&html));
            black_box(out)
        })
    });
}

criterion_group!(benches, bench_link_extraction);
criterion_main!(benches);
```

---

## 9. Async Streams (`Stream`), `AsyncRead`/`AsyncWrite` & `tokio_util::codec`

### 9.1 Plain-English Explanation FIRST

A `Future` produces **one** value asynchronously (`Future<Output = T>`).
A **`Stream`** is the async equivalent of an **`Iterator`**—it produces **zero, one, or many** values over time (`Stream<Item = T>`), such as:
- Incoming TCP connections (`TcpListenerStream`)
- Rows from a Postgres cursor (`sqlx::query!(...).fetch(pool)`)
- WebSocket frames or SSE events
- Paginated HTTP API results

Because Rust doesn't yet have `async gen` stabilized in `std`, you create streams either with:
1. **`tokio_stream::wrappers::ReceiverStream`** (wrap an `mpsc::Receiver<T>`),
2. **`async_stream::stream!`** macro (`yield item;` syntax), or
3. Implementing `futures_core::Stream` directly (`poll_next(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<Option<Self::Item>>`).

### 9.2 Cancellation-Safe Network Framing With `tokio_util::codec::Framed`
Never manually parse newline-delimited or length-prefixed TCP packets with `read_exact` inside `tokio::select!` (remember RCA #1!).
Instead, wrap `TcpStream` in **`Framed::new(socket, LengthDelimitedCodec::new())`** (or `LinesCodec::new()`):
```rust,ignore
use futures_util::{SinkExt, StreamExt};
use tokio::net::TcpStream;
use tokio_util::codec::{Framed, LinesCodec};

pub async fn handle_line_protocol(socket: TcpStream) -> anyhow::Result<()> {
    let mut framed = Framed::new(socket, LinesCodec::new_with_max_length(8192));

    // `framed.next()` is 100% cancellation-safe inside `tokio::select!`!
    while let Some(line_res) = framed.next().await {
        let line = line_res?;
        if line == "PING" {
            framed.send("PONG").await?;
        } else {
            framed.send(format!("ECHO: {line}")).await?;
        }
    }
    Ok(())
}
```
Why is `Framed` so fast and safe? It keeps an internal `BytesMut` ring buffer on the `Framed` struct; if `framed.next()` is cancelled mid-packet, the partial bytes stay safely inside `BytesMut` for the next call!

---

## 10. Tokio Synchronization Primitives & Hierarchical Shutdown (`CancellationToken`)

### 10.1 Plain-English Explanation FIRST

| Primitive | Purpose | Fairness / Behavior |
|---|---|---|
| **`tokio::sync::Semaphore`** | Limit max concurrent operations (e.g., max 32 in-flight HTTP calls or DB queries) | FIFO fair! `acquire_owned().await` returns an RAII `OwnedSemaphorePermit` |
| **`tokio::sync::Notify`** | Lightweight 0-byte event signal ("wake up, new work arrived!") | `notify_one()` stores 1 permit if nobody is waiting yet; `notify_waiters()` wakes all current waiters |
| **`tokio::sync::OnceCell`** | Async lazy singleton initialization (e.g., fetch OIDC JWKS keys once on first request) | Guaranteed to run initializer at most once, even under 1,000 concurrent callers |
| **`tokio::sync::RwLock`** | Async reader-writer lock when lock **must** span `.await` | Write-preferring (prevents writer starvation) |
| **`tokio_util::sync::CancellationToken`** | Tree-structured shutdown signal (`parent.child_token()`) | Cancelling parent automatically cancels all child tasks! |

### 10.2 Graceful Shutdown With `CancellationToken` + `TaskTracker`
In production servers, you want two things on `SIGTERM`:
1. Signal all background loops to stop accepting new work (`token.cancel()`).
2. **Wait** until every in-flight task finishes cleanly (`tracker.close(); tracker.wait().await;`).

```rust,ignore
use std::time::Duration;
use tokio_util::sync::CancellationToken;
use tokio_util::task::TaskTracker;

pub async fn run_managed_workers() {
    let token = CancellationToken::new();
    let tracker = TaskTracker::new();

    for worker_id in 0..4 {
        let child_token = token.child_token();
        tracker.spawn(async move {
            loop {
                tokio::select! {
                    _ = child_token.cancelled() => {
                        println!("worker {worker_id} draining and exiting");
                        break;
                    }
                    _ = tokio::time::sleep(Duration::from_millis(250)) => {
                        // Do periodic async work
                    }
                }
            }
        });
    }

    // Simulate running for 600ms, then shutting down gracefully
    tokio::time::sleep(Duration::from_millis(600)).await;
    token.cancel();
    tracker.close();
    tracker.wait().await; // Guaranteed all 4 workers finished!
}
```
Notice the order: `token.cancel()` -> `tracker.close()` -> `tracker.wait().await`. Zero leaked background tasks!

---

## 11. Async Functions in Traits (Native Rust 1.75+ vs `#[async_trait]`)

### 11.1 Plain-English Explanation FIRST

For years, you could **not** write `async fn fetch(&self)` inside a `trait` in Rust—you had to use the `#[async_trait]` macro, which boxed every future on the heap (`Pin<Box<dyn Future>>`).
Since **Rust 1.75**, **`async fn` in traits is natively supported** via **RPITIT (Return Position `impl Trait` in Traits)**!

#### When to Use Native `async fn` vs `#[async_trait]`
1. **Static Dispatch (`impl MyRepo` or `<R: MyRepo>`)**:
   Use **native `async fn`** in your trait—**zero heap allocation**, zero macros, full monomorphization!
   *(Pro tip: if your trait is used in `tokio::spawn`, desugar to `fn fetch(&self) -> impl Future<Output = ...> + Send` so callers know the returned future is `Send`!)*
2. **Dynamic Dispatch (`Vec<Box<dyn MyRepo>>` or `Arc<dyn MyRepo>`)**:
   Native `async fn` in traits is **not yet dyn-compatible** (because each concrete `impl` returns a different sized state-machine `Future`). For `dyn Trait`, use the **`#[async_trait::async_trait]`** crate (or `trait-variant` crate)!

```rust,ignore
use std::future::Future;

// 1. Native zero-cost async trait with explicit `+ Send` bound for `tokio::spawn`:
pub trait UserStore: Send + Sync {
    fn find_email(&self, user_id: u64) -> impl Future<Output = Option<String>> + Send;
}

pub struct InMemoryUsers;

impl UserStore for InMemoryUsers {
    async fn find_email(&self, user_id: u64) -> Option<String> {
        Some(format!("user{user_id}@example.com"))
    }
}

// 2. Dynamic dispatch (`dyn PaymentGateway`) via `#[async_trait]`:
#[async_trait::async_trait]
pub trait PaymentGateway: Send + Sync {
    async fn charge(&self, cents: u64) -> Result<String, String>;
}
```

---

## 12. Profiling, Tracing & Debugging Async Rust (`tokio-console`, `flamegraph`, `loom`, `dhat`)

### 12.1 `tokio-console`: Live `htop` for Async Tasks
Ever had a Tokio task hang forever or silently block a worker thread?
**`tokio-console`** connects to your running Rust binary (compiled with `RUSTFLAGS="--cfg tokio_unstable"` and `console_subscriber::init()`) and shows in real time:
- Every spawned task, its name, state (`IDLE`, `RUNNABLE`, `POLLING`), and how many times it has been woken.
- **Poll duration warnings**: Highlights tasks whose single `.poll()` call took > 1 ms (a smoking gun for accidental blocking I/O or CPU work on an async thread!).
- **Lost wakers**: Tasks stuck `IDLE` forever waiting on a `Notify` or channel that was dropped.

### 12.2 CPU Flamegraphs (`cargo-flamegraph`) & Heap Profiling (`dhat`)
- **CPU Flamegraphs**:
  ```bash
  cargo install flamegraph
  cargo flamegraph --release --bin turbo_crawl
  ```
  Generates an interactive `flamegraph.svg` showing exact function-level CPU time (enable `[profile.release] debug = 1` temporarily for crisp Rust symbol names without slowing down `--release`!).
- **Exact Heap Allocation Profiling (`dhat`)**:
  Wrap `#[global_allocator] static ALLOC: dhat::Alloc = dhat::Alloc;` in a benchmark/test binary to get a Chrome-viewable JSON profile showing **every single `String`/`Vec` allocation site**, peak heap bytes, and short-lived allocations you can eliminate with `Cow` or buffer reuse!

### 12.3 Proving Lock-Free & Concurrent Code Bug-Free With `loom`
Standard tests run on one OS thread schedule and can miss a 1-in-1,000,000 atomic race condition.
**`loom`** replaces `std::sync::atomic` and `std::thread` during `cargo test` and **exhaustively permutes every possible thread interleaving and memory-ordering visibility**—mathematically proving your lock-free queue or `Mutex` protocol has zero data races or deadlocks!

---

## 13. Cargo Deep Dive: Features, `Cargo.lock`, Profiles & Cross-Compilation

### 13.1 Feature Flags (The Additive Rule)
In `Cargo.toml`, `[features]` lets consumers opt-in to optional dependencies (`features = ["postgres", "tls-rustls"]`).
**The Golden Rule of Cargo Features**:
> **Features MUST be strictly additive!** Never create a feature like `no-std` or `disable-tls` that *removes* functionality. Why? Because Cargo **unifies** features across the entire dependency graph—if Crate A enables `serde/derive` and Crate B doesn't, both get `serde/derive`. Mutually exclusive features break workspace builds!

### 13.2 `Cargo.lock` Rules (Binary vs Library)
- **Binaries / Services / CLIs**: **Always commit `Cargo.lock`** to Git and build with `--locked` (`cargo build --release --locked`) for 100% reproducible builds.
- **Libraries**: Traditionally omitted `Cargo.lock` (though modern Rust teams often commit it so CI runs against pinned versions while `crates.io` consumers resolve fresh).

### 13.3 Fast Incremental Dev Builds (`.cargo/config.toml`)
On Linux/macOS/Windows, linking can take 50% of `cargo test` time. Speed up local compiles by 2x–5x by switching to **`lld`** or **`mold`** in `.cargo/config.toml`:
```toml
# .cargo/config.toml (Linux example with mold/lld)
[target.x86_64-unknown-linux-gnu]
linker = "clang"
rustflags = ["-C", "link-arg=-fuse-ld=lld"]
```
Also, in `Cargo.toml`, compile your *dependencies* with `opt-level = 2` even in `dev` mode so tests run fast while your own crate compiles instantaneously:
```toml
[profile.dev.package."*"]
opt-level = 2
```

### 13.4 Cross-Compilation Without Tears (`cargo-zigbuild` & `cross`)
Building a Linux `x86_64-unknown-linux-musl` or `aarch64-unknown-linux-musl` binary from macOS or Windows used to require painful C cross-compiler toolchains.
Today, **`cargo-zigbuild`** uses Zig's built-in C linker to cross-compile Rust crates (even crates with C dependencies like `sqlite` or `zstd`) in one command:
```bash
cargo install cargo-zigbuild
rustup target add x86_64-unknown-linux-musl aarch64-unknown-linux-musl
cargo zigbuild --release --target x86_64-unknown-linux-musl
cargo zigbuild --release --target aarch64-unknown-linux-musl
```

---

## 14. Advanced Testing: Time-Travel Async Tests, `wiremock` & Doc-Tests

### 14.1 Time-Travel Async Tests (`#[tokio::test(start_paused = true)]`)
Suppose you want to test a 30-second exponential backoff retry loop without making `cargo test` wait 30 real seconds!
With **`start_paused = true`**, Tokio **virtualizes the clock**—whenever all tasks are sleeping on timers, Tokio **auto-advances** the virtual clock instantaneously to the next timer!
```rust,ignore
#[cfg(test)]
mod async_time_tests {
    use std::time::Duration;

    #[tokio::test(start_paused = true)]
    async fn thirty_second_timeout_runs_in_zero_milliseconds() {
        let start = tokio::time::Instant::now();
        tokio::time::sleep(Duration::from_secs(30)).await;
        assert!(start.elapsed() >= Duration::from_secs(30));
        // Real wall-clock test runtime: < 1 millisecond!
    }
}
```

### 14.2 Mocking HTTP Dependencies With `wiremock`
Never hit live external APIs in unit/integration tests. **`wiremock`** spins up an ephemeral local HTTP server on `127.0.0.1:0` in milliseconds:
```rust,ignore
#[cfg(test)]
mod http_tests {
    use wiremock::{matchers::method, Mock, MockServer, ResponseTemplate};

    #[tokio::test]
    async fn retries_on_503_then_succeeds() {
        let server = MockServer::start().await;

        Mock::given(method("GET"))
            .respond_with(ResponseTemplate::new(200).set_body_string("<html>ok</html>"))
            .expect(1) // Verifies exact request count on Drop!
            .mount(&server)
            .await;

        let resp = reqwest::get(server.uri()).await.unwrap();
        assert_eq!(resp.status(), 200);
    }
}
```

### 14.3 Doc-Tests (Executable Documentation!)
Every ```` ```rust ```` code block inside a `///` doc comment is **automatically compiled and executed by `cargo test`**! Your examples in README/docs can never silently rot out of sync with your API.

---

## 15. Complete Rust Mastery Capstone & Production Checklist

1. **Memory & Ownership**: Prefer owned types in long-lived structs, `&str`/`&[T]` in function params, `Cow<'a, str>` for zero-copy conditional transforms.
2. **Error Architecture**: `thiserror` typed enums in libraries, `anyhow` + `.context()` in binaries, `#![deny(unused_must_use)]` everywhere.
3. **Web & Data**: `Axum` + `Tower` + `Tonic` + `Serde` + `SQLx` (`SQLX_OFFLINE=true`), bounded `RequestBodyLimitLayer`, `rustls` TLS, graceful `SIGTERM` drain.
4. **CLIs & TUIs**: `clap` v4 + `debug_assert()`, locked `BufWriter` + `BrokenPipe` handling, `TerminalGuard` + panic hook for `ratatui`, `indicatif` on `stderr`.
5. **Async & Parallelism**: Never hold `std::sync::Mutex` across `.await`; never run blocking I/O or `Rayon` directly on Tokio workers; use bounded `mpsc` channels; verify `select!` cancellation safety.
6. **Quality & Shipping**: `cargo clippy -- -D warnings`, `proptest`, `criterion` with `black_box`, `miri` for `unsafe`, and `musl` + `cargo-chef` + `scratch` for `< 12 MB` containers.

---

## 16. Tokio Scheduler Internals: Work-Stealing, LIFO Slot, `coop` Budgeting & `LocalSet`

### 16.1 Plain-English Explanation FIRST

Suppose you have 10,000 active WebSocket connections on an 8-core server, and Connection #1 has a backlog of 50,000 buffered messages ready to read right now.
In a naive event loop, Connection #1's `while let Some(msg) = rx.recv().await` would **never return `Poll::Pending`** because `rx` already has messages waiting—so Task #1 would hog the worker thread and **starve the other 9,999 connections!**

**Tokio solves this automatically with Cooperative Budgeting (`coop`)**:
- Every time Tokio polls a task, it gives the task a **budget of 128 async operations**.
- Each Tokio channel/socket `.await` decrements that budget by 1.
- When the budget hits `0`, even if `rx.recv()` has a message ready, Tokio forces it to return **`Poll::Pending` once**, calls `waker.wake_by_ref()`, and puts the task at the **back of the run queue** so other tasks get a turn!

### 16.2 The LIFO Slot Optimization & Work-Stealing
Each Tokio worker thread has:
1. A **LIFO slot** (1-task cache): When Task A wakes Task B (e.g., via `oneshot::send`), Task B goes into the hot CPU L1-cache LIFO slot so it runs *immediately* on the same core (minimal latency!).
2. A **local 256-slot lock-free ring buffer**: Overflow goes to the global injection queue.
3. **Work-stealing**: Idle workers steal half of another worker's local queue using atomic CAS, keeping all CPU cores busy.

### 16.3 Running `!Send` Futures With `tokio::task::LocalSet`
If you must run an async task that holds `Rc<RefCell<T>>` (not `Send`), use `LocalSet` + `tokio::task::spawn_local`:
```rust,ignore
use std::rc::Rc;
use tokio::task::LocalSet;

pub async fn run_non_send_tasks() {
    let local = LocalSet::new();
    let shared = Rc::new(String::from("thread-local-data"));

    local.run_until(async move {
        let s = Rc::clone(&shared);
        tokio::task::spawn_local(async move {
            println!("running on current thread with Rc: {s}");
        })
        .await
        .unwrap();
    }).await;
}
```

---

## 17. The Zero-Boilerplate Tokio Actor Pattern (`mpsc` + `oneshot`)

### 17.1 Plain-English Explanation FIRST

Instead of wrapping complex state in `Arc<Mutex<State>>` and worrying about lock ordering or holding `MutexGuard` across `.await`, Rust's **Actor Pattern** gives **one dedicated Tokio task exclusive ownership** of the state!
Other tasks communicate with the actor by sending enum commands over an `mpsc::Sender<Command>`—and if a caller needs a reply, the command carries a **`oneshot::Sender<Reply>`**!

```rust,ignore
use std::collections::HashMap;
use tokio::sync::{mpsc, oneshot};

pub enum CacheCmd {
    Get {
        key: String,
        reply: oneshot::Sender<Option<String>>,
    },
    Set {
        key: String,
        val: String,
    },
}

#[derive(Clone)]
pub struct CacheHandle {
    tx: mpsc::Sender<CacheCmd>,
}

impl CacheHandle {
    pub fn spawn(buffer: usize) -> Self {
        let (tx, mut rx) = mpsc::channel::<CacheCmd>(buffer);
        tokio::spawn(async move {
            let mut store: HashMap<String, String> = HashMap::new(); // NO Mutex needed!
            while let Some(cmd) = rx.recv().await {
                match cmd {
                    CacheCmd::Get { key, reply } => {
                        let _ = reply.send(store.get(&key).cloned());
                    }
                    CacheCmd::Set { key, val } => {
                        store.insert(key, val);
                    }
                }
            }
        });
        Self { tx }
    }

    pub async fn set(&self, key: impl Into<String>, val: impl Into<String>) -> anyhow::Result<()> {
        self.tx
            .send(CacheCmd::Set { key: key.into(), val: val.into() })
            .await
            .map_err(|_| anyhow::anyhow!("cache actor stopped"))
    }

    pub async fn get(&self, key: impl Into<String>) -> anyhow::Result<Option<String>> {
        let (reply_tx, reply_rx) = oneshot::channel();
        self.tx
            .send(CacheCmd::Get { key: key.into(), reply: reply_tx })
            .await
            .map_err(|_| anyhow::anyhow!("cache actor stopped"))?;
        Ok(reply_rx.await?)
    }
}
```
Notice:
- **Zero `Mutex`**, **zero deadlocks**, **automatic backpressure** (bounded `mpsc` buffer), and **automatic shutdown** when all `CacheHandle` clones are dropped!

---

## 18. `Rayon` Deep Dive: `join()`, Custom Pools & Parallel Sorting

### 18.1 Plain-English Explanation FIRST

Beyond `.par_iter()`, `Rayon` gives you three superpowers for divide-and-conquer CPU algorithms:
1. **`rayon::join(a, b)`**: Runs two closures potentially in parallel across two CPU cores using work-stealing—with **zero heap allocation** if the current core stays busy!
2. **`vec.par_sort_unstable()`**: Multi-threaded parallel sort (3x–8x faster than `vec.sort_unstable()` on large slices).
3. **`rayon::ThreadPoolBuilder`**: Isolates a dedicated thread pool (e.g., 4 threads for low-priority background compression) so it never competes with your primary pool.

```rust,ignore
use rayon::prelude::*;

pub fn parallel_quicksort_demo(mut data: Vec<i64>) -> Vec<i64> {
    data.par_sort_unstable();
    data
}

pub fn parallel_divide_and_conquer(slice: &[i32]) -> i64 {
    if slice.len() <= 1024 {
        return slice.iter().map(|&x| x as i64).sum();
    }
    let mid = slice.len() / 2;
    let (left, right) = slice.split_at(mid);
    let (sum_l, sum_r) = rayon::join(
        || parallel_divide_and_conquer(left),
        || parallel_divide_and_conquer(right),
    );
    sum_l + sum_r
}

pub fn build_isolated_pool() -> Result<rayon::ThreadPool, rayon::ThreadPoolBuildError> {
    rayon::ThreadPoolBuilder::new()
        .num_threads(4)
        .thread_name(|idx| format!("bg-compute-{idx}"))
        .build()
}
```

---

## 19. Complete `Cargo` Power-User Ecosystem Reference

| Tool | Install / Run | What It Solves |
|---|---|---|
| **`cargo-nextest`** | `cargo nextest run` | Runs each test in its own isolated process in parallel (up to 3x faster than `cargo test`, clean JUnit XML for CI) |
| **`cargo-machete`** | `cargo machete` | Instantly finds unused dependencies in `Cargo.toml` |
| **`cargo-expand`** | `cargo expand` | Prints the exact Rust code generated by `#[derive(...)]` and `#[tokio::main]` macros |
| **`cargo-semver-checks`** | `cargo semver-checks` | Prevents accidental breaking API changes in library crates |
| **`sccache`** | `RUSTC_WRAPPER=sccache` | Shared compilation cache across branches & CI runners |
| **`cargo-llvm-cov`** | `cargo llvm-cov --html` | Accurate LLVM source-based code coverage reports |

### Workspace Dependency Inheritance (`Cargo.toml`)
In a multi-crate workspace, define versions **once** at the root:
```toml
# Root Cargo.toml
[workspace]
resolver = "2"
members = ["crates/core", "crates/api"]

[workspace.dependencies]
tokio = { version = "1.42", features = ["full"] }
serde = { version = "1.0", features = ["derive"] }

# crates/api/Cargo.toml
[dependencies]
tokio = { workspace = true }
serde = { workspace = true }
```

---

## 20. Bonus Production War Room RCAs & Async Decision Matrix

### RCA #8: `tokio::time::interval` Burst Stampede After CPU Spike
- **Symptom**: After a brief 2-second CPU pause, a background metrics flusher fired **20 ticks in 1 millisecond**, hammering downstream Prometheus.
- **Root Cause**: `tokio::time::interval`'s default `MissedTickBehavior` is **`Burst`**—it catches up on every missed tick back-to-back!
- **Fix**: Set `interval.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay)` (or `Skip`) so missed ticks don't cause a thundering herd.

### RCA #9: Unbounded `FuturesUnordered` / `tokio::spawn` Loop Exhausted File Descriptors
- **Symptom**: Batch job processing 100,000 URLs opened 100,000 simultaneous sockets and crashed with `Too many open files (os error 24)`.
- **Root Cause**: Spawning all 100,000 futures at once without a `Semaphore` or `buffer_unordered(N)` overwhelmed OS `ulimit -n`.
- **Fix**: Bound concurrency with `futures::stream::iter(urls).map(fetch).buffer_unordered(32)` or `tokio::sync::Semaphore`.

### RCA #10: Tests Passed in `cargo test`, Failed in `--release` Due to `debug_assertions`
- **Symptom**: Arithmetic overflow panicked in `cargo test` only on some inputs, or side-effectful code inside `debug_assert!(save_to_db().is_ok())` was **completely stripped out** in `--release`!
- **Root Cause**: `debug_assert!` and `#[cfg(debug_assertions)]` are **removed** in `--release` builds!
- **Fix**: Never put side effects inside `debug_assert!(...)`; use `assert!` or normal `if` checks for production invariants.

### Async Concurrency & Parallelism Decision Matrix

```mermaid
flowchart LR
    Root["What kind of work are you doing?"]:::primary

    IO["Waiting on network, timers, DB, gRPC, HTTP?"]:::accent
    CPU["Heavy CPU math (sorting, hashing, parsing, ML)?"]:::accent
    Sync["Blocking legacy sync I/O (std::fs, C FFI)?"]:::accent

    Root --> IO --> Tokio["Tokio (async/await + Semaphore)"]:::success
    Tokio -->|One-shot fan-out (2-5 tasks)| T1["tokio::join! / tokio::try_join!"]:::neutral
    Tokio -->|Dynamic fan-out (N tasks)| T2["JoinSet or buffer_unordered(N)"]:::neutral
    Tokio -->|Race futures (first wins)| T3["tokio::select! (check cancellation safety!)"]:::neutral
    Tokio -->|Shared mutable state without locks| T4["Tokio Actor (mpsc + oneshot)"]:::neutral

    Root --> CPU --> Rayon["Rayon (par_iter() / rayon::join)"]:::success
    Rayon -->|Triggered from inside Tokio| R1["rayon::spawn + oneshot"]:::neutral

    Root --> Sync --> SB["tokio::task::spawn_blocking"]:::success

    classDef primary fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef accent fill:#312e81,stroke:#818cf8,stroke-width:2px,color:#e0e7ff
    classDef success fill:#064e3b,stroke:#10b981,stroke-width:2px,color:#ecfdf5
    classDef neutral fill:#0f172a,stroke:#475569,stroke-width:1.5px,color:#cbd5e1
```

---

## 21. Building a Custom `Future` & `Waker` From Scratch (Zero Dependencies)

### 21.1 Plain-English Explanation FIRST

To truly demystify `async/await`, let's build a real timer `Future` using **zero external crates**—just `std::future::Future`, `std::task::Waker`, and `std::thread`!
How does `tokio::time::sleep` work conceptually?
1. The first time `poll()` is called, the timer isn't done yet, so it stores `cx.waker().clone()` in shared state, spawns a background thread (or registers with a timer wheel), and returns `Poll::Pending`.
2. When the timer expires, the background thread sets `completed = true` and calls **`waker.wake()`**.
3. `waker.wake()` puts the task back into the executor's runnable queue.
4. The executor calls `poll()` a second time; `completed == true`, so it returns `Poll::Ready(())`!

### 21.2 Complete Working `TimerFuture`
```rust
use std::future::Future;
use std::pin::Pin;
use std::sync::{Arc, Mutex};
use std::task::{Context, Poll, Waker};
use std::thread;
use std::time::Duration;

struct SharedState {
    completed: bool,
    waker: Option<Waker>,
}

pub struct TimerFuture {
    shared_state: Arc<Mutex<SharedState>>,
}

impl Future for TimerFuture {
    type Output = ();

    fn poll(self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<Self::Output> {
        let mut state = self.shared_state.lock().unwrap();
        if state.completed {
            Poll::Ready(())
        } else {
            // IMPORTANT: Always overwrite with the LATEST `cx.waker().clone()`,
            // because the future may have been moved to a different task/executor!
            state.waker = Some(cx.waker().clone());
            Poll::Pending
        }
    }
}

impl TimerFuture {
    pub fn new(duration: Duration) -> Self {
        let shared_state = Arc::new(Mutex::new(SharedState {
            completed: false,
            waker: None,
        }));

        let thread_state = Arc::clone(&shared_state);
        thread::spawn(move || {
            thread::sleep(duration);
            let mut state = thread_state.lock().unwrap();
            state.completed = true;
            if let Some(waker) = state.waker.take() {
                drop(state); // Drop lock BEFORE waking!
                waker.wake();
            }
        });

        Self { shared_state }
    }
}
```
Look at two subtle production details in `TimerFuture`:
1. Always update `state.waker = Some(cx.waker().clone())` on *every* `Poll::Pending` (a future can be polled by one task, then moved to another!).
2. Drop the `MutexGuard` **before** calling `waker.wake()`—otherwise the woken task might immediately wake up on another core and contend on the lock you're still holding!

---

## 22. `tokio::io` Async I/O & A 25-Line L4 TCP Reverse Proxy

### 22.1 Plain-English Explanation FIRST

`tokio::io::AsyncRead` and `AsyncWrite` mirror `std::io::Read` and `Write`, except every operation is `.await`ed so thousands of connections share a handful of OS threads.
Two indispensable helpers in `tokio::io`:
- **`tokio::io::split(stream)`**: Splits a `TcpStream` into `(ReadHalf, WriteHalf)` so one task can read while another writes.
- **`tokio::io::copy_bidirectional(&mut inbound, &mut outbound)`**: Copies bytes in **both** directions concurrently with zero extra `tokio::spawn` tasks—building a production-grade L4 TCP proxy in 25 lines!

```rust,ignore
use tokio::io::copy_bidirectional;
use tokio::net::{TcpListener, TcpStream};

pub async fn run_tcp_proxy(listen_addr: &str, upstream_addr: &'static str) -> anyhow::Result<()> {
    let listener = TcpListener::bind(listen_addr).await?;
    loop {
        let (mut inbound, peer) = listener.accept().await?;
        tokio::spawn(async move {
            match TcpStream::connect(upstream_addr).await {
                Ok(mut outbound) => {
                    if let Err(err) = copy_bidirectional(&mut inbound, &mut outbound).await {
                        tracing::debug!(%peer, %err, "proxy stream closed");
                    }
                }
                Err(err) => {
                    tracing::warn!(%peer, %err, "upstream connect failed");
                }
            }
        });
    }
}
```

---

## 23. Zero-Lock Hot Config Reload (`tokio::sync::watch` + `broadcast` Lag Recovery)

### 23.1 `watch` Channel for Lock-Free Live Config Updates
In Java Spring Cloud, `@RefreshScope` uses runtime proxies to swap config beans.
In Rust, **`tokio::sync::watch<Arc<AppConfig>>`** lets 10,000 request handlers read the latest config with **zero locks** (`rx.borrow().clone()`), while a background `SIGHUP` or etcd/Consul watcher pushes new configs via `tx.send(Arc::new(new_cfg))`:

```rust,ignore
use std::sync::Arc;
use tokio::sync::watch;

#[derive(Debug, Clone)]
pub struct DynamicConfig {
    pub rate_limit_rps: u32,
    pub feature_flag_v2: bool,
}

pub async fn config_watcher_demo() {
    let initial = Arc::new(DynamicConfig {
        rate_limit_rps: 100,
        feature_flag_v2: false,
    });
    let (tx, mut rx) = watch::channel(initial);

    let reader = tokio::spawn(async move {
        // Read current snapshot without waiting
        let current = rx.borrow().clone();
        println!("initial rps = {}", current.rate_limit_rps);

        // Wait until config changes!
        while rx.changed().await.is_ok() {
            let updated = rx.borrow_and_update().clone();
            println!("hot-reloaded rps = {}", updated.rate_limit_rps);
        }
    });

    tx.send(Arc::new(DynamicConfig {
        rate_limit_rps: 500,
        feature_flag_v2: true,
    }))
    .unwrap();
    drop(tx); // Closes channel so reader exits cleanly
    let _ = reader.await;
}
```

### 23.2 Handling `RecvError::Lagged(n)` in `tokio::sync::broadcast`
If a slow `broadcast` subscriber falls behind by more than `capacity` messages, `rx.recv().await` returns `Err(RecvError::Lagged(skipped_count))`—it does **not** close the channel! Always `match` on `Lagged(n)` to log/increment a metric and continue receiving the latest messages instead of breaking out of your loop.

---

## 24. Memory Allocators, Binary Size (`cargo-bloat`), PGO & Rust vs Go Async

### 24.1 Swapping Global Allocators (`tikv-jemallocator` / `mimalloc`)
On Linux `musl` containers or allocation-heavy JSON/Protobuf services, replacing the system allocator takes **3 lines**:
```rust,ignore
#[cfg(not(target_env = "msvc"))]
#[global_allocator]
static GLOBAL: tikv_jemallocator::Jemalloc = tikv_jemallocator::Jemalloc;
```

### 24.2 Finding Binary Bloat (`cargo-bloat`) & Profile-Guided Optimization (PGO)
- **`cargo bloat --release --crates`**: Shows which crates/monomorphized generics consume the most KB in your binary.
- **PGO (`cargo-pgo`)**: Compiles with instrumentation, runs a realistic traffic workload, and recompiles using LLVM branch-prediction/inlining data—often yielding **10–20% higher throughput** on parsers and web servers!

### 24.3 Rust (`Tokio`) vs Go (Goroutines) Quick Summary
For a deep side-by-side glossary, see **[Rust & Golang Technical Terms Master Guide](../systems-languages/rust_golang_technical_terms_master_guide.md)**.
- **Go**: Stackful goroutines (2 KB+ dynamic stack), runtime GC, simpler mental model for rapid CRUD, higher tail latency under GC pressure.
- **Rust (`Tokio`)**: Stackless `Future` state machines (~bytes), deterministic `Drop`, zero GC pauses, compile-time `Send`/`Sync` race freedom, steepest learning curve (`Pin`, lifetimes), unmatched tail latency and memory footprint.

---

## 25. `miri` Soundness Testing & `proptest` Strategies Cheat Sheet

### 25.1 Running `miri` on `unsafe` Helpers
```bash
rustup +nightly component add miri
cargo +nightly miri test
```
**What `miri` catches that `cargo test` misses**:
- Reading uninitialized memory (`MaybeUninit` bugs)
- Stacked Borrows / Tree Borrows aliasing violations
- Out-of-bounds pointer arithmetic (`ptr.add(n)`)
- Memory leaks (`Box::into_raw` without `Box::from_raw`)

### 25.2 `proptest` Strategy Cheat Sheet

| Strategy | Generated Values |
|---|---|
| `any::<u64>()` | Full `0..=u64::MAX` range (biased toward edge cases: `0`, `1`, `MAX`) |
| `1..=100_u32` | Inclusive integer range |
| `"[a-z0-9_-]{1,20}"` | Regex-matched `String` |
| `prop::collection::vec(any::<i32>(), 0..50)` | `Vec<i32>` of length 0..50 |
| `prop::option::of(any::<u16>())` | `None` or `Some(u16)` |
| `prop_oneof![Just("GET"), Just("POST"), Just("DELETE")]` | Random choice from variants |

---

## 26. Async Resilience: `timeout`, Full-Jitter Backoff, `JoinSet` & Stream Timeouts

### 26.1 Plain-English Explanation FIRST

In distributed systems, an `.await` without a timeout is a **ticking time bomb**: if a downstream server hangs without closing the TCP socket, your Tokio task sits in `Poll::Pending` forever!
Three rules keep async Rust services resilient:
1. **Wrap every external `.await` in `tokio::time::timeout(dur, fut)`**: If the future doesn't finish in time, `timeout` **drops (cancels)** the inner future and returns `Err(Elapsed)`.
2. **Always add random jitter to retries**: Plain exponential backoff (`100ms, 200ms, 400ms`) causes synchronized retry storms ("thundering herd") when 1,000 clients fail at the same millisecond. **Full jitter** spreads retries evenly across `[0, cap]`.
3. **Bound every fan-out**: Never spawn unbounded tasks; use `JoinSet` + `Semaphore` or `StreamExt::buffer_unordered(N)`.

### 26.2 Reusable Generic Async Retry With Timeout & Full Jitter
```rust,ignore
use std::future::Future;
use std::time::Duration;

pub async fn retry_with_timeout<T, E, F, Fut>(
    max_attempts: u32,
    per_attempt_timeout: Duration,
    base_delay: Duration,
    mut op: F,
) -> Result<T, String>
where
    F: FnMut() -> Fut,
    Fut: Future<Output = Result<T, E>>,
    E: std::fmt::Display,
{
    let mut attempt = 0_u32;
    loop {
        attempt += 1;
        match tokio::time::timeout(per_attempt_timeout, op()).await {
            Ok(Ok(val)) => return Ok(val),
            Ok(Err(err)) if attempt < max_attempts => {
                let exp = base_delay.saturating_mul(2_u32.saturating_pow(attempt - 1));
                let capped = exp.min(Duration::from_secs(10));
                // Simple deterministic-free jitter using subsec nanos (or `rand` in prod)
                let jitter_nanos = std::time::SystemTime::now()
                    .duration_since(std::time::UNIX_EPOCH)
                    .map_or(0, |d| d.subsec_nanos() as u64);
                let jittered = Duration::from_nanos(jitter_nanos % (capped.as_nanos().max(1) as u64));
                tracing::warn!(attempt, %err, sleep_ms = jittered.as_millis(), "retrying after error");
                tokio::time::sleep(jittered).await;
            }
            Ok(Err(err)) => return Err(format!("failed after {attempt} attempts: {err}")),
            Err(_elapsed) if attempt < max_attempts => {
                tracing::warn!(attempt, "attempt timed out, retrying");
                tokio::time::sleep(base_delay).await;
            }
            Err(_elapsed) => return Err(format!("timed out after {attempt} attempts")),
        }
    }
}
```

### 26.3 Bounded Parallel Fan-Out With `JoinSet`
```rust,ignore
use tokio::task::JoinSet;

pub async fn fetch_all_bounded(urls: Vec<String>, max_in_flight: usize) -> Vec<Result<String, String>> {
    let mut iter = urls.into_iter();
    let mut set = JoinSet::new();
    let mut results = Vec::new();

    // Seed initial window of `max_in_flight` tasks
    for url in iter.by_ref().take(max_in_flight) {
        set.spawn(async move { Ok(format!("fetched:{url}")) });
    }

    // Each time one finishes, spawn the next!
    while let Some(res) = set.join_next().await {
        match res {
            Ok(val) => results.push(val),
            Err(join_err) => results.push(Err(format!("task panicked: {join_err}"))),
        }
        if let Some(next_url) = iter.next() {
            set.spawn(async move { Ok(format!("fetched:{next_url}")) });
        }
    }
    results
}
```
Notice how clean that sliding window is: at most `max_in_flight` tasks exist in memory at any instant—even if `urls` has 1,000,000 entries!

---

## 27. Production Rust CI/CD Pipeline (`GitHub Actions`, `rust-toolchain.toml`, `deny.toml`)

### 27.1 Pinning Your Toolchain (`rust-toolchain.toml`)
Always commit a `rust-toolchain.toml` at your repo root so every developer and CI runner compiles with the **exact same `rustc`, `clippy`, and `rustfmt` version**:
```toml
[toolchain]
channel = "1.83.0"
components = ["rustfmt", "clippy"]
targets = ["x86_64-unknown-linux-musl"]
```

### 27.2 Supply-Chain & License Guard (`deny.toml` for `cargo-deny`)
```toml
[advisories]
vulnerability = "deny"
unmaintained = "warn"

[licenses]
allow = ["MIT", "Apache-2.0", "BSD-3-Clause", "ISC", "Unicode-3.0"]
confidence-threshold = 0.8

[bans]
multiple-versions = "warn"
```

### 27.3 Complete `.github/workflows/ci.yml`
```yaml
name: Rust CI

on:
  push:
    branches: [main]
  pull_request:

env:
  CARGO_TERM_COLOR: always

jobs:
  check:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: dtolnay/rust-toolchain@master
      - uses: Swatinem/rust-cache@v2

      - name: Check formatting
        run: cargo fmt --all -- --check

      - name: Clippy lints
        run: cargo clippy --workspace --all-targets -- -D warnings

      - name: Run unit, integration & doc tests
        run: cargo test --workspace --locked

      - name: Compile benchmarks
        run: cargo check --benches --locked

  security:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: EmbarkStudios/cargo-deny-action@v2
```

---

## 28. Async, Testing & Cargo Quick-Reference Cheat Sheet

| Command / Construct | What It Does |
|---|---|
| `tokio::spawn(fut)` | Spawn independent `Send + 'static` async task onto work-stealing pool |
| `tokio::task::spawn_blocking(f)` | Offload sync I/O or CPU work without starving Tokio I/O workers |
| `tokio::select! { ... }` | Race multiple futures; cancels losers by dropping them |
| `tokio::pin!(fut)` | Pin `!Unpin` future on stack so `&mut fut` survives across `select!` iterations |
| `rayon::spawn` + `oneshot` | Bridge heavy `Rayon` CPU work into async `Tokio` without blocking |
| `#[tokio::test(start_paused = true)]` | Virtualize Tokio clock for instant timer/retry tests |
| `std::hint::black_box(x)` | Prevent LLVM from optimizing away `criterion` benchmark code |
| `cargo clippy -- -D warnings` | Fail build on any Clippy lint |
| `cargo +nightly miri test` | Run tests in Miri UB detector |
| `cargo build --release --target x86_64-unknown-linux-musl` | Build 100% static Linux binary for `< 12 MB` `scratch` Docker |

---

## 29. `tokio::runtime::Builder`: Manual Runtime Tuning & FFI Embedding

### 29.1 Plain-English Explanation FIRST

`#[tokio::main]` is just a convenience macro that expands into `tokio::runtime::Runtime::new()?.block_on(async { ... })`.
When you need fine-grained control—or when you are embedding an async Rust library inside a **synchronous CLI, C/C++ app, or Python/Java FFI extension**—you build the `Runtime` explicitly with **`tokio::runtime::Builder`**:

```rust,ignore
use tokio::runtime::Builder;

pub fn run_with_custom_runtime() -> anyhow::Result<()> {
    let runtime = Builder::new_multi_thread()
        .worker_threads(4)                   // Pin exact worker count (e.g., match container cgroup CPU limit!)
        .max_blocking_threads(64)            // Cap `spawn_blocking` pool
        .thread_name("orders-tokio-worker")
        .thread_stack_size(3 * 1024 * 1024)  // 3 MB stack per worker
        .enable_all()                        // Enable I/O reactor + timer wheel
        .build()?;

    runtime.block_on(async {
        println!("running inside custom-tuned Tokio runtime");
        Ok(())
    })
}
```

### 29.2 `current_thread` vs `multi_thread` Runtime
- **`new_multi_thread()`**: Default for servers (`Axum`, `Tonic`). Work-stealing across `N` cores; requires `Send` futures for `tokio::spawn`.
- **`new_current_thread()`**: Runs everything on the calling thread—**zero thread-spawn overhead, zero cross-thread synchronization**! Ideal for:
  - Unit tests (`#[tokio::test]` uses `current_thread` by default!)
  - Lightweight CLI tools making 10–100 concurrent HTTP requests
  - Thread-per-core architectures (1 `current_thread` runtime pinned per CPU core)

### 29.3 Container CPU Limit Gotcha (`worker_threads`)
Inside a Kubernetes pod with `limits.cpu: "2"` on a 64-core host, `num_cpus` historically saw 64 host cores and spawned 64 Tokio worker threads, causing massive context-switching! Modern Tokio (1.28+) reads Linux cgroup v1/v2 quotas, **or** you can set `TOKIO_WORKER_THREADS=2` or `.worker_threads(2)` explicitly.

---

## 30. `tokio_stream` Combinators (`StreamMap`, `throttle`, `timeout`) & `try_join!`

### 30.1 Dynamic Stream Multiplexing With `StreamMap`
Suppose you have `N` dynamic Kafka partitions, WebSocket rooms, or file watchers, and you want to read from **whichever stream produces an item next** without writing a giant `select!` macro:
```rust,ignore
use tokio_stream::{StreamExt, StreamMap};

pub async fn multiplex_streams() {
    let mut map = StreamMap::new();
    map.insert("room_a", tokio_stream::iter(vec!["hello", "world"]));
    map.insert("room_b", tokio_stream::iter(vec!["ping", "pong"]));

    while let Some((stream_key, msg)) = map.next().await {
        println!("[{stream_key}] {msg}");
    }
}
```

### 30.2 Rate-Throttling & Per-Item Timeouts on Streams
```rust,ignore
use std::time::Duration;
use tokio_stream::StreamExt;

pub async fn throttled_stream_demo() {
    let stream = tokio_stream::iter(1..=5_u32)
        .throttle(Duration::from_millis(50))
        .timeout(Duration::from_secs(1));

    tokio::pin!(stream);
    while let Some(item_res) = stream.next().await {
        match item_res {
            Ok(val) => println!("item={val}"),
            Err(_elapsed) => eprintln!("stream item timed out"),
        }
    }
}
```

### 30.3 `tokio::join!` vs `tokio::try_join!`
- **`tokio::join!(a, b)`**: Runs `a` and `b` concurrently on the same task; waits for **both** to finish and returns `(res_a, res_b)`.
- **`tokio::try_join!(a, b)`**: Runs `a` and `b` concurrently where both return `Result`; **immediately cancels the other** if either returns `Err(e)`!

---

## 31. `tokio::task_local!` Context Propagation & `Runtime::shutdown_timeout`

### 31.1 Plain-English Explanation FIRST

In Java, `ThreadLocal<RequestContext>` breaks when work hops across threads in a pool.
In Tokio, tasks migrate between worker threads! **`tokio::task_local!`** attaches context (e.g., `trace_id` or `tenant_id`) to the **async task itself**, surviving `.await` points and thread migrations:

```rust,ignore
tokio::task_local! {
    static REQUEST_ID: String;
}

async fn log_with_context(msg: &str) {
    REQUEST_ID.with(|id| println!("[req={id}] {msg}"));
}

pub async fn task_local_demo() {
    REQUEST_ID
        .scope("req-9981".to_string(), async {
            log_with_context("started").await;
            tokio::time::sleep(std::time::Duration::from_millis(10)).await;
            log_with_context("finished").await;
        })
        .await;
}
```
*(Note: `tokio::spawn(...)` creates a *new* task that does **not** inherit `task_local!` automatically—use `tracing::Span::current()` with `.instrument(span)` for spawned child tasks!)*

### 31.2 Preventing Hung `spawn_blocking` Tasks on Shutdown (`shutdown_timeout`)
When dropping a `tokio::runtime::Runtime`, it waits indefinitely for `spawn_blocking` tasks to finish. In CLI/test harnesses or graceful shutdowns, cap the wait with `runtime.shutdown_timeout(Duration::from_secs(5))`.

---

## 32. `criterion` Parameterized Throughput Benchmarks & Baseline Comparisons

### 32.1 Comparing Sequential vs `Rayon` Parallel Throughput (`Throughput::Bytes`)
`criterion` can measure **MB/s or GB/s** across multiple input sizes (`1 KB`, `64 KB`, `1 MB`) and save a baseline (`--save-baseline main`) to detect regressions on PRs!

```rust,ignore
use criterion::{black_box, criterion_group, criterion_main, BenchmarkId, Criterion, Throughput};
use rayon::prelude::*;

fn sum_seq(data: &[u64]) -> u64 {
    data.iter().copied().sum()
}

fn sum_par(data: &[u64]) -> u64 {
    data.par_iter().copied().sum()
}

fn bench_seq_vs_rayon(c: &mut Criterion) {
    let mut group = c.benchmark_group("sum_u64");
    for size in [1_000_usize, 100_000, 1_000_000] {
        let data: Vec<u64> = (0..size as u64).collect();
        group.throughput(Throughput::Bytes((size * std::mem::size_of::<u64>()) as u64));

        group.bench_with_input(BenchmarkId::new("sequential", size), &data, |b, d| {
            b.iter(|| black_box(sum_seq(black_box(d))))
        });
        group.bench_with_input(BenchmarkId::new("rayon", size), &data, |b, d| {
            b.iter(|| black_box(sum_par(black_box(d))))
        });
    }
    group.finish();
}

criterion_group!(benches, bench_seq_vs_rayon);
criterion_main!(benches);
```
Notice how this benchmark reveals the exact **crossover point** where `Rayon` work-stealing overhead pays off over sequential SIMD iteration (typically around 10,000–50,000 elements for simple math, or 10+ items for heavy work)!

---

## 33. `proptest` Custom `Arbitrary` Generators for Domain Structs

When testing parsers, caches, or state machines, you can generate random valid domain structs cleanly with `prop_compose!`:

```rust,ignore
use proptest::prelude::*;

#[derive(Debug, Clone)]
pub struct CrawlJob {
    pub host: String,
    pub depth: u8,
    pub timeout_ms: u64,
}

prop_compose! {
    fn arb_crawl_job()(
        host in "[a-z]{3,10}\\.example\\.com",
        depth in 1_u8..=5_u8,
        timeout_ms in 50_u64..=5_000_u64,
    ) -> CrawlJob {
        CrawlJob { host, depth, timeout_ms }
    }
}

proptest! {
    #[test]
    fn crawl_job_invariants_hold(job in arb_crawl_job()) {
        prop_assert!(job.depth >= 1 && job.depth <= 5);
        prop_assert!(job.host.ends_with(".example.com"));
        prop_assert!(job.timeout_ms >= 50);
    }
}
```

---

## 34. `tokio::sync::OnceCell`, `Notify` & `Barrier` Patterns

### 34.1 Lazy Async Singleton With `tokio::sync::OnceCell`
In Java, double-checked locking or `CompletableFuture` caches lazy async initialization. In Rust, `tokio::sync::OnceCell` guarantees the async initializer runs **exactly once** even if 500 concurrent requests arrive simultaneously:

```rust,ignore
use tokio::sync::OnceCell;

static JWKS_KEYS: OnceCell<String> = OnceCell::const_new();

pub async fn get_jwks_keys() -> &'static str {
    JWKS_KEYS
        .get_or_init(|| async {
            // Runs ONCE across all concurrent Tokio tasks!
            "{\"keys\":[\"rsa-2048-pub\"]}".to_string()
        })
        .await
        .as_str()
}
```

### 34.2Coordinated Startup / Test Rendezvous With `tokio::sync::Barrier`
```rust,ignore
use std::sync::Arc;
use tokio::sync::Barrier;

pub async fn barrier_herd_test() {
    let barrier = Arc::new(Barrier::new(10));
    let mut handles = Vec::new();
    for id in 0..10 {
        let b = Arc::clone(&barrier);
        handles.push(tokio::spawn(async move {
            b.wait().await; // All 10 tasks fire simultaneously!
            id
        }));
    }
    for h in handles {
        let _ = h.await;
    }
}
```

---

## 35. Cargo Build-Speed & `build.rs` Rebuild Playbook

### 35.1 Why `cargo build` Unexpectedly Rebuilds Everything
1. **Missing `cargo:rerun-if-changed` in `build.rs`**: Without `println!("cargo:rerun-if-changed=proto/orders.proto");`, Cargo re-runs `build.rs` whenever *any* file in the repo changes!
2. **Changing `RUSTFLAGS` or `--features` between IDE (`rust-analyzer`) and terminal**: If `rust-analyzer` runs `cargo check` with different features than your terminal, they invalidate each other's `target/` fingerprints. Fix: use a dedicated target dir for `rust-analyzer` (`"rust-analyzer.cargo.targetDir": true`).
3. **Massive proc-macro crates**: Split large workspace crates into smaller focused crates so changing one handler only recompiles a tiny crate instead of a 100-file monolith.

### 35.2 `cargo` Essential Subcommands Reference
- `cargo check`: Type-checks & borrow-checks **without** running LLVM codegen (2x–5x faster than `cargo build`!).
- `cargo tree -d`: Finds duplicate crate versions in your dependency tree.
- `cargo doc --no-deps --open`: Builds & opens offline HTML docs for your crate and all dependencies.
- `cargo update -p <crate>`: Updates a single dependency in `Cargo.lock` without touching anything else.

---

## 36. `tokio::sync::Notify` Coalescing Wakeups & `yield_now()`

### 36.1 Plain-English Explanation FIRST
When you have a background worker that flushes a dirty buffer to disk whenever new writes arrive, you don't want to queue 10,000 identical "flush!" messages into an `mpsc` channel.
**`tokio::sync::Notify`** acts like a **coalescing doorbell**: if 500 writers call `notify.notify_one()` while the flusher is busy, `Notify` remembers **at most 1 pending permit**, so the flusher wakes up once right after finishing to sweep all 500 updates!

```rust,ignore
use std::sync::Arc;
use tokio::sync::Notify;

pub async fn coalescing_flusher_demo() {
    let notify = Arc::new(Notify::new());
    let worker_notify = Arc::clone(&notify);

    let worker = tokio::spawn(async move {
        for batch in 0..3 {
            worker_notify.notified().await;
            println!("flushing batch {batch}");
        }
    });

    for _ in 0..3 {
        notify.notify_one();
        tokio::task::yield_now().await; // Cooperative yield to let worker run
    }
    let _ = worker.await;
}
```

### 36.2 When to Use `tokio::task::yield_now().await`
If you have an async loop doing pure in-memory work without hitting I/O or Tokio channels, calling `yield_now().await` periodically yields control back to the Tokio scheduler so other tasks on the same worker thread never starve.

---

## 37. Container Packaging Matrix: `scratch` vs `distroless` vs `alpine`

| Base Image | Typical Size | Shell / Debugging | Static `musl` Needed? | Best For |
|---|---|---|---|---|
| **`FROM scratch`** | **5–12 MB** | None (zero binaries, zero CVEs!) | **Yes** (`x86_64-unknown-linux-musl`) | Pure-Rust microservices (`Axum`, `Tonic`, `rustls`) |
| **`gcr.io/distroless/cc-debian12:nonroot`** | **22–30 MB** | None (`nonroot` user built in) | No (`glibc` OK) | Services linking C libs (`libpq`, `openssl`, `sqlite`) |
| **`alpine:3.20`** | **15–25 MB** | `sh`, `apk`, `ca-certificates` | Yes (native `musl`) | CLIs/services needing shell healthchecks or `curl` |

### Key `musl` Build Gotchas Checklist
1. **TLS**: Always use **`rustls`** (`tls-rustls`, `rustls-tls`) instead of `native-tls` (OpenSSL) so you don't have to cross-compile `libssl.a`.
2. **Allocator**: Add `tikv-jemallocator` or `mimalloc` for high-concurrency allocation speed on `musl`.
3. **DNS**: `reqwest` with `hickory-dns` (or `trust-dns`) avoids `musl`'s synchronous `getaddrinfo` quirks in static binaries.
4. **CA Certs**: Copy `/etc/ssl/certs/ca-certificates.crt` into `FROM scratch` if making outbound HTTPS calls (or bundle `webpki-roots` in `rustls`).

---

## 38. `cargo test` Organization: Unit vs Integration vs Doc-Tests & `#[ignore]`

### 38.1 Where Tests Live in a Rust Crate
1. **Unit Tests (`src/*.rs` inside `#[cfg(test)] mod tests`)**:
   - Compiled **only** during `cargo test` (zero impact on `cargo build --release`).
   - Can test **private functions and structs** inside the same module!
2. **Integration Tests (`tests/*.rs`)**:
   - Each `.rs` file in `tests/` is compiled as a **separate binary crate** that imports your library's **public API** only.
   - Share test helpers in `tests/common/mod.rs` (NOT `tests/common.rs`, otherwise Cargo treats `common.rs` as an empty test suite!).
3. **Doc-Tests (`///` examples in `src/`)**:
   - Compiled and run by `cargo test --doc`. Use `# ` prefix on setup lines to hide boilerplate in rendered docs while still compiling it!
4. **Slow / External Tests (`#[ignore]`)**:
   - Mark Docker/live-DB tests with `#[ignore = "requires live Postgres"]`; run locally via `cargo test -- --ignored` or `cargo test -- --include-ignored`.

### 38.2 Capturing vs Showing `println!` Output in `cargo test`
By default, `cargo test` captures `stdout` and only prints it when a test **fails**. To see `println!` output for passing tests during debugging:
```bash
cargo test -- --nocapture
```
To run a single test by substring:
```bash
cargo test retry_with_timeout -- --nocapture
```

---

## 39. Async Pitfalls & `Send` Bounds Across `.await` (The `MutexGuard` Rule)

Why does holding a non-`Send` type (like `Rc<T>` or `std::sync::MutexGuard<T>`) across an `.await` fail to compile inside `tokio::spawn`?
Because `tokio::spawn` requires the entire state-machine `Future` to be **`Send`** (so the work-stealing scheduler can resume the task on **any** worker thread after `.await`).
Every local variable that is **still alive across an `.await`** becomes a field in the compiler-generated `Future` enum!
- If `let guard = mutex.lock().unwrap();` is still alive at `foo().await`, `MutexGuard` becomes a field of the `Future`.
- Since `MutexGuard: !Send`, the `Future` becomes `!Send`, and `tokio::spawn` rejects it at compile time!

**The 2-Second Fix**: Scope non-`Send` values inside `{ ... }` before `.await`, or `drop(guard);` explicitly!
```rust,ignore
use std::sync::{Arc, Mutex};

pub async fn safe_lock_before_await(counter: Arc<Mutex<u64>>) {
    let snapshot = {
        let mut guard = counter.lock().unwrap();
        *guard += 1;
        *guard
    }; // `MutexGuard` drops HERE — before `.await`!

    tokio::time::sleep(std::time::Duration::from_millis(10)).await;
    println!("snapshot = {snapshot}");
}
```

---

## 40. `tokio::select!` Advanced Patterns: `biased;`, Preconditions & `fuse()`

### 40.1 Controlling Branch Priority With `biased;`
By default, `tokio::select!` **randomly picks** which ready branch to poll first on each iteration (fairness, preventing starvation).
However, if you have a **high-priority shutdown signal** and want to guarantee it is *always* checked before draining queued work, add `biased;` at the top of `select!`:
```rust,ignore
use tokio::sync::mpsc;

pub async fn prioritized_select(
    mut shutdown: mpsc::Receiver<()>,
    mut jobs: mpsc::Receiver<String>,
) {
    loop {
        tokio::select! {
            biased; // Polls branches strictly top-to-bottom!

            _ = shutdown.recv() => {
                println!("shutdown prioritized immediately");
                break;
            }
            Some(job) = jobs.recv() => {
                println!("processing {job}");
            }
        }
    }
}
```

### 40.2 `if` Preconditions Inside `select!` Arms
Instead of nesting `if` statements around `select!`, guard individual branches inline:
```rust,ignore
async fn conditional_arm_demo(rx_ready: bool, mut rx: tokio::sync::mpsc::Receiver<i32>) {
    tokio::select! {
        // Branch is completely disabled when `rx_ready == false`!
        Some(v) = rx.recv(), if rx_ready => {
            println!("received {v}");
        }
        _ = tokio::time::sleep(std::time::Duration::from_millis(50)) => {
            println!("tick");
        }
    }
}
```

### 40.3 `FutureExt::fuse()` for Optional One-Shot Futures in Loops
If you have an optional one-shot `Future` inside a `loop` (e.g., an in-flight DB write that completes once and shouldn't be polled again after returning `Ready`), wrap it with `futures::future::Fuse` (`.fuse()`) or `tokio::select!` on an `Option<Fut>` via `futures::future::OptionFuture`: once fused, polling it again returns `Poll::Pending` forever instead of panicking on "future polled after completion"!

---

## 41. `tokio::fs` vs `std::fs` & `BufWriter` Flush Discipline in Async Rust

### 41.1 Plain-English Explanation FIRST
Why is `tokio::fs::File` slower than `std::fs::File` for small, frequent reads?
Because Linux/macOS/Windows do not have universally fast non-blocking local-disk `read(2)`/`write(2)` syscalls (outside `io_uring`), **`tokio::fs` actually runs `std::fs` inside `tokio::task::spawn_blocking` on every single call!**
- **Best Practice**: Wrap `tokio::fs::File` in **`tokio::io::BufReader` / `BufWriter`** (64 KB buffer) so you make 1 `spawn_blocking` call per 64 KB instead of 1 per line—and **always call `writer.flush().await?` and `writer.shutdown().await?`** before dropping an async `BufWriter`! (Unlike sync `BufWriter`, dropping an async `BufWriter` cannot `.await` a flush!)

```rust,ignore
use tokio::fs::File;
use tokio::io::{AsyncWriteExt, BufWriter};

pub async fn write_lines_async(path: &str, lines: &[&str]) -> anyhow::Result<()> {
    let file = File::create(path).await?;
    let mut writer = BufWriter::with_capacity(64 * 1024, file);
    for line in lines {
        writer.write_all(line.as_bytes()).await?;
        writer.write_all(b"\n").await?;
    }
    writer.flush().await?;
    writer.shutdown().await?;
    Ok(())
}
```

---

## 42. `cargo-workspaces`, `cargo-release` & Versioning Discipline

When managing a multi-crate Rust workspace, automate version bumps, `CHANGELOG.md` updates, Git tags, and `crates.io` publish ordering (`core` -> `api` -> `cli`) with **`cargo-release`** (`cargo release patch --execute`).
Always keep `#[deny(missing_docs)]` on public library crates so `cargo doc` stays 100% documented for downstream consumers.

---

## 43. Async & `Rayon` Common Compiler Errors Decoded

| Error / Symptom | Root Cause | Fix |
|---|---|---|
| `future cannot be sent between threads safely` | Non-`Send` value (`Rc`, `MutexGuard`) held across `.await` | Drop guard in `{ ... }` block before `.await`, or use `Arc` / `tokio::sync::Mutex` |
| `future is not Unpin` inside `select!` | Polling `&mut fut` without pinning `fut` first | Add `tokio::pin!(fut);` before the `select!` loop |
| `cannot start a runtime from within a runtime` | Calling `Runtime::block_on` inside an async Tokio task | Use `.await`, or `tokio::task::spawn_blocking` if bridging sync code |
| `futures` do nothing / no output | Forgot `.await` or `tokio::spawn(...)` on a lazy `Future` | Add `#![deny(unused_must_use)]` and `.await` or spawn it |

---

## 44. Complete `Cargo.toml` Production Template (Workspace + Lints + Release)

```toml
[workspace]
resolver = "2"
members = ["crates/core", "crates/server", "crates/cli"]

[workspace.package]
edition = "2021"
license = "MIT OR Apache-2.0"

[workspace.lints.rust]
unsafe_code = "forbid"
unused_must_use = "deny"

[workspace.lints.clippy]
all = { level = "deny", priority = -1 }
unwrap_used = "warn"

[profile.release]
opt-level = 3
lto = "thin"
codegen-units = 1
strip = "symbols"
```

### Summary of Module 04
You now understand **`Future` polling**, **`Pin`/`Unpin`**, **`Tokio`'s work-stealing runtime and channels**, **`select!` cancellation safety**, **`Rayon` CPU parallelism**, **`proptest` / `criterion` / `clippy` / `miri`**, and **`musl` `< 12 MB` static Docker packaging**.
Return to the **[Rust Mastery Roadmap](./00_README_rust_roadmap.md)** to review the full 4-week study plan.

---

## 45. `tokio_util::time::DelayQueue` & `tokio::signal` Graceful Drain Checklist

### 45.1 Expiring Millions of Keys With `DelayQueue`
Instead of spawning 100,000 separate `tokio::time::sleep` tasks for TTL cache entries or session expirations, push keys into a single **`tokio_util::time::DelayQueue<K>`** and poll `queue.next().await` in one background task—using `O(1)` tasks and minimal memory!

```rust,ignore
use futures_util::StreamExt;
use std::time::Duration;
use tokio_util::time::DelayQueue;

pub async fn delay_queue_demo() {
    let mut queue = DelayQueue::new();
    queue.insert("session_a", Duration::from_millis(30));
    queue.insert("session_b", Duration::from_millis(10));

    while let Some(expired) = queue.next().await {
        println!("expired key: {}", expired.into_inner());
    }
}
```

### 45.2 Final Production Async Shutdown Checklist
1. Catch both **`Ctrl+C` (`SIGINT`)** and **`SIGTERM`** (Kubernetes pod termination).
2. Cancel root **`CancellationToken`** so all background loops stop accepting new work.
3. Call **`TaskTracker::close()` + `TaskTracker::wait().await`** (wrapped in `tokio::time::timeout`) so in-flight requests drain cleanly without hanging forever.
4. Flush async `BufWriter`s and close DB pools (`pool.close().await`) before exiting `main()`.

---

## 46. `cargo` Environment Variables & Conditional Compilation (`#[cfg(...)]`)

Cargo injects useful environment variables at compile time that you can read with `env!("...")` or `option_env!("...")`:
- `env!("CARGO_PKG_VERSION")` — Package version from `Cargo.toml`
- `env!("CARGO_PKG_NAME")` — Crate name
- `option_env!("GIT_SHA")` — Optional commit hash injected in CI

Use `#[cfg(...)]` for zero-cost platform-specific code:
- `#[cfg(target_os = "linux")]` / `#[cfg(windows)]` / `#[cfg(target_env = "musl")]`
- `#[cfg(all(unix, not(target_os = "macos")))]`
- `#[cfg(test)]` — Compiled only during `cargo test`!
- `#[cfg(debug_assertions)]` — Compiled only in debug/test builds, stripped in `--release`.

---

## 47. Portable `SIGINT` + `SIGTERM` Shutdown Helper

```rust,ignore
pub async fn wait_for_shutdown_signal() {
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
}
```
