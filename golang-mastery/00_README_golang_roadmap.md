| [🏠 Back to Home](../README.md) | [🐹 Module 01: Basics to Advanced & Stdlib](01_golang_basics_to_advanced_and_stdlib.md) | [🌐 Module 02: Web & gRPC](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) | [🖥️ Module 03: CLI & TUI](03_golang_cli_tools_cobra_viper_bubbletea.md) | [🧪 Module 04: Testing & Prod](04_golang_testing_profiling_and_production.md) |
| :--- | :--- | :--- | :--- | :--- |

# 🐹 Golang Mastery Curriculum: Zero-to-Production (Java-to-Go Edition)

[![Go](https://img.shields.io/badge/Go-1.23%2B-00ADD8?style=for-the-badge&logo=go&logoColor=white)](https://go.dev/)
[![Architecture](https://img.shields.io/badge/Focus-Internals%20%7C%20Web%20%7C%20CLI%20%7C%20Production-blueviolet?style=for-the-badge)](https://go.dev/doc/)
[![Audience](https://img.shields.io/badge/Track-Plain%20English%20%2B%20Java%20Devs-success?style=for-the-badge)](https://go.dev/tour/)

> **Built for both complete beginners (Plain-English First) and experienced Java/Spring Boot Engineers transitioning to Go.**
> Every core module contains: **Detailed Plain-English Explanation FIRST**, **For Java Developers SECOND**, **Deep Runtime & Memory Internals**, **Without-Framework vs With-Framework Comparisons**, **5+ War Room RCAs**, and a **Complete Real-Time Production Project**.

---

## 📚 Curriculum Modules (`golang-mastery/`)

| Module | Title | Key Topics Covered | Line Target | Link |
| :--- | :--- | :--- | :--- | :--- |
| **00** | **Master Roadmap & Index** | Curriculum map, Java-to-Go translation table, existing systems-languages companions | Index | [00_README_golang_roadmap.md](00_README_golang_roadmap.md) |
| **01** | **Basics to Advanced & Stdlib** | Variables, pointers, `slice` header, `hmap`/`bmap`, `iface`/`eface`, generics, escape analysis, GMP scheduler, tri-color GC, `context`, `sync`, `encoding/json`, `io`/`os` + **5 War Room RCAs** + **Concurrent Rate-Limited Log & Metric Aggregator** | 2,050+ lines | [01_golang_basics_to_advanced_and_stdlib.md](01_golang_basics_to_advanced_and_stdlib.md) |
| **02** | **Web Frameworks & gRPC** | `net/http` (stdlib) vs `Chi` vs `Gin` vs `Echo` vs `Fiber` vs `gRPC`/Protobuf, `database/sql`, `pgx`, `sqlc`, `GORM`, `fasthttp` vs `net/http`, radix tree routing, HTTP/2 framing, benchmarks + **5 War Room RCAs** + **Production Order & Auth Microservice** | 2,050+ lines | [02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) |
| **03** | **CLI Tools & Interactive TUIs** | `os.Args` & `flag` (stdlib) vs `Cobra` (subcommands, persistent flags, shell completions) + `Viper` (YAML/JSON/env precedence) + `Bubble Tea` & `Lip Gloss` (Elm-architecture TUIs) + **5 War Room RCAs** + **DevOps & Cloud Deployment CLI + TUI** | 2,050+ lines | [03_golang_cli_tools_cobra_viper_bubbletea.md](03_golang_cli_tools_cobra_viper_bubbletea.md) |
| **04** | **Testing, Profiling & Production** | `testing`, table-driven tests, `testify`, `httptest`, `go test -race`, `fuzz` testing, `pprof` CPU/heap/goroutine profiling, `go.mod` workspaces (`go.work`), multi-stage `scratch`/`distroless` Dockerfiles + **5 War Room RCAs** + **Benchmarked, Race-Free, Profiled Service + Full Test Suite** | 2,050+ lines | [04_golang_testing_profiling_and_production.md](04_golang_testing_profiling_and_production.md) |

---

## 🔗 Companion Systems-Languages Guides (Already in Repo)

This curriculum complements and links directly to the existing deep-dive systems guides in `../systems-languages/`:

| Companion Guide | Purpose & Focus | Link |
| :--- | :--- | :--- |
| **Golang Systems Architecture Master Guide** | Dual-track Junior-to-Principal deep dive into GMP scheduler internals, channels vs mutexes, memory layout, and 50+ concurrency scenarios | [golang_master_guide.md](../systems-languages/golang_master_guide.md) |
| **Golang Technical Terms Master Guide** | Comprehensive encyclopedia of Go runtime, compiler, GC, scheduler, and stdlib terminology | [golang_technical_terms_master_guide.md](../systems-languages/golang_technical_terms_master_guide.md) |
| **Rust & Golang Technical Terms Master Guide** | Side-by-side systems programming glossary comparing Go's GC/GMP model with Rust's ownership/borrow checker/Tokio model | [rust_golang_technical_terms_master_guide.md](../systems-languages/rust_golang_technical_terms_master_guide.md) |

---

## 🧭 Java $\to$ Go Big-Picture Translation Map

| Domain | Java / Spring Boot Ecosystem | Go Ecosystem | Where to Learn |
| :--- | :--- | :--- | :--- |
| **Build & Dependencies** | Maven (`pom.xml`) / Gradle (`build.gradle`) | `go mod` (`go.mod`, `go.sum`), `go.work` workspaces | [Module 01](01_golang_basics_to_advanced_and_stdlib.md), [Module 04](04_golang_testing_profiling_and_production.md) |
| **Core Types & Collections** | `ArrayList`, `HashMap`, `Optional`, Generics | `slice` (`[]T`), `map[K]V`, pointers (`*T`), Go 1.18+ Generics | [Module 01](01_golang_basics_to_advanced_and_stdlib.md) |
| **OOP & Polymorphism** | `class`, `extends`, `implements`, `interface` | `struct` composition (embedding), implicit `interface` (`iface`/`eface`) | [Module 01](01_golang_basics_to_advanced_and_stdlib.md) |
| **Error Handling** | `try / catch / finally`, checked/unchecked exceptions | Explicit `(T, error)` return values, `errors.Is` / `errors.As` / `%w` | [Module 01](01_golang_basics_to_advanced_and_stdlib.md) |
| **Concurrency** | `Thread`, Virtual Threads (Loom), `ExecutorService`, `CompletableFuture` | Goroutines (`go fn()`), Channels (`chan T`), `select`, `sync`, `context` | [Module 01](01_golang_basics_to_advanced_and_stdlib.md), [Systems Guide](../systems-languages/golang_master_guide.md) |
| **HTTP / REST APIs** | Spring Web MVC / WebFlux, Tomcat / Netty | `net/http` (1.22+ routing), `Chi`, `Gin`, `Echo`, `Fiber` | [Module 02](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) |
| **RPC & Serialization** | gRPC-Java, Jackson | `google.golang.org/grpc`, `encoding/json`, `encoding/json/v2` | [Module 01](01_golang_basics_to_advanced_and_stdlib.md), [Module 02](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) |
| **Database & Persistence** | JDBC, HikariCP, Hibernate/JPA, jOOQ | `database/sql`, `pgx/v5` (`pgxpool`), `sqlc` (compile-time SQL), `GORM` | [Module 02](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) |
| **CLI & Terminal UI** | Picocli, JLine, Spring Shell | `flag`, `Cobra`, `Viper`, `Bubble Tea`, `Lip Gloss` | [Module 03](03_golang_cli_tools_cobra_viper_bubbletea.md) |
| **Testing & Mocking** | JUnit 5, AssertJ, Mockito, MockMvc | `testing`, table-driven tests, `testify`, `httptest`, `go test -race`, `fuzz` | [Module 04](04_golang_testing_profiling_and_production.md) |
| **Profiling & Containers** | JFR, VisualVM, `jstack`, Jib / Distroless | `net/http/pprof`, `go tool pprof`, `GODEBUG`, `scratch` / `distroless` | [Module 04](04_golang_testing_profiling_and_production.md) |

---

## 🗺️ Recommended 4-Week Mastery Path

1. **Week 1 — Language Foundations & Runtime Internals ([Module 01](01_golang_basics_to_advanced_and_stdlib.md))**:
   Master slices, maps, pointers, interfaces, generics, escape analysis, GMP scheduler, tri-color GC, `context`, and `sync`. Build the **Concurrent Rate-Limited Log & Metric Aggregator**.
2. **Week 2 — Web Services, Databases & gRPC ([Module 02](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md))**:
   Start with raw `net/http`, compare `Chi`, `Gin`, `Echo`, and `Fiber`, master `pgx` + `sqlc` + `GORM`, and build the **Production Order & Auth Microservice (REST + gRPC + PostgreSQL)**.
3. **Week 3 — Developer Tooling, CLIs & TUIs ([Module 03](03_golang_cli_tools_cobra_viper_bubbletea.md))**:
   Build raw `flag` CLIs, graduate to `Cobra` + `Viper` config precedence, and craft Elm-architecture interactive terminal UIs with `Bubble Tea` + `Lip Gloss`. Build the **DevOps & Cloud Deployment CLI + TUI**.
4. **Week 4 — Testing, Profiling & Production Hardening ([Module 04](04_golang_testing_profiling_and_production.md))**:
   Write table-driven tests, `httptest` suites, `-race` checks, and fuzz targets; hunt CPU/heap/goroutine leaks with `pprof`; package tiny multi-stage `scratch`/`distroless` containers.
