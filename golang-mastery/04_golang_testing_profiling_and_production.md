| [🏠 Roadmap](00_README_golang_roadmap.md) | [🐹 Module 01: Basics & Stdlib](01_golang_basics_to_advanced_and_stdlib.md) | [🌐 Module 02: Web & gRPC](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) | [🖥️ Module 03: CLI & TUI](03_golang_cli_tools_cobra_viper_bubbletea.md) |
| :--- | :--- | :--- | :--- |

# 🧪 Module 04: Golang Testing, Fuzzing, `pprof` Profiling, Workspaces & Production Containers

[![Go](https://img.shields.io/badge/Go-1.23%2B-00ADD8?style=for-the-badge&logo=go&logoColor=white)](https://go.dev/)
[![Testing](https://img.shields.io/badge/Testing-Table--Driven%20%7C%20Race%20%7C%20Fuzz%20%7C%20httptest-green?style=for-the-badge)](https://pkg.go.dev/testing)
[![Profiling](https://img.shields.io/badge/Profiling-pprof%20%7C%20trace%20%7C%20benchstat-orange?style=for-the-badge)](https://pkg.go.dev/net/http/pprof)
[![Docker](https://img.shields.io/badge/Containers-scratch%20%7C%20distroless-blue?style=for-the-badge&logo=docker)](https://github.com/GoogleContainerTools/distroless)

> **Module Goal:** Master Go's built-in testing, race detection, fuzzing, benchmarking, `pprof` CPU/heap/goroutine profiling, `go.work` multi-module workspaces, and hardened 15 MB `scratch`/`distroless` container builds—culminating in a **Benchmarked, Race-Free, Profiled Production Service + Full Test Suite**.

---

## 📑 Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers](#2-for-java-developers)
3. [`testing` Stdlib, Table-Driven Tests, `testify` & `httptest`](#3-testing-stdlib-table-driven-tests-testify--httptest)
4. [Race Detector (`-race`), Fuzz Testing (`testing.F`) & Benchmarks (`testing.B`)](#4-race-detector--race-fuzz-testing-testingf--benchmarks-testingb)
5. [`pprof` CPU, Heap, Goroutine & Execution Trace Profiling](#5-pprof-cpu-heap-goroutine--execution-trace-profiling)
6. [`go.mod`, Workspaces (`go.work`), `govulncheck` & `scratch`/`distroless` Dockerfiles](#6-gomod-workspaces-gowork-govulncheck--scratchdistroless-dockerfiles)
7. [War Room RCAs (6 Production Postmortems)](#7-war-room-rcas-6-production-postmortems)
8. [Real-Time Production Project: Benchmarked, Race-Free, Profiled Service + Full Test Suite](#8-real-time-production-project-benchmarked-race-free-profiled-service--full-test-suite)

---

## 1. Detailed Plain-English Explanation (Start Here!)

Shipping Go code to production is about **proving three things before users ever touch it**:
1. **Does it work for every edge case? (`testing`, `httptest`, `fuzz`)**
   - **Table-driven tests** let you write one clean test loop and feed 20 input/output rows into it—like a spreadsheet of test cases.
   - **Fuzz testing** throws thousands of randomized, weird, malformed inputs (empty strings, negative numbers, corrupt UTF-8) at your parser until it finds a crash or panic you never imagined.
2. **Is it safe under heavy concurrency and fast? (`-race`, `testing.B`, `pprof`)**
   - **The Race Detector (`go test -race`)** watches every memory read and write while tests run and catches invisible concurrency bugs (two goroutines touching the same variable without a lock) before they cause random production crashes.
   - **`pprof`** is an X-ray machine built directly into Go: with one HTTP endpoint, you can take a 30-second snapshot of **which functions burn CPU**, **which lines allocate heap memory**, and **which goroutines are stuck**.
3. **Is the deployment artifact tiny and secure? (`scratch` / `distroless`)**
   - Because Go compiles to a single static binary, your final Docker image doesn't need Ubuntu, `bash`, `curl`, or a package manager. You copy your 15 MB binary into an empty `scratch` or `distroless` image—zero shell, minimal CVEs, and < 1 second container pull times!

---

## 2. For Java Developers

If you come from **JUnit 5, AssertJ, Mockito, MockMvc, JMH, JFR/VisualVM, and Maven Multi-Module + Distroless/Jib**, Go's toolchain will surprise you by how much is **built directly into `go test` and the stdlib**:

| Java / JVM Tool | Go Equivalent | Key Difference |
| :--- | :--- | :--- |
| **JUnit 5 (`@Test`, `@ParameterizedTest`)** | `testing.T` + `t.Run(...)` table-driven tests | Built into `go test`; no annotations or test runner JARs. |
| **AssertJ / Hamcrest** | Stdlib `if got != want` or `testify/assert` & `require` | `require` stops the test immediately (like `assertThrows` / fatal); `assert` continues. |
| **Mockito (`@Mock`, `when().thenReturn()`)** | Small implicit interfaces + hand-written fakes (or `testify/mock`) | Go devs prefer 5-line struct fakes over heavy mocking frameworks. |
| **Spring `MockMvc` / WireMock** | `net/http/httptest` (`NewRecorder` & `NewServer`) | `httptest.NewServer` spins up a real local HTTP server in ~100 µs! |
| **JMH (Java Microbenchmark Harness)** | `testing.B` (`go test -bench=. -benchmem`) + `benchstat` | Built into `go test`; automatically reports `ns/op`, `B/op`, and `allocs/op`. |
| **jqwik / Jazzer** | `testing.F` (`go test -fuzz=Fuzz...`) | Native coverage-guided fuzzer built into `go` since Go 1.18! |
| **ThreadSanitizer / JCStress** | `go test -race` | Built-in dynamic race detector (ThreadSanitizer v2). |
| **JFR / VisualVM / async-profiler** | `net/http/pprof` + `go tool pprof` + `go tool trace` | Built into stdlib; safe to keep enabled on an internal admin port in prod! |
| **Maven Multi-Module (`pom.xml`)** | `go.work` (`go work init`, `go work use`) | Local multi-module development without editing `go.mod` `replace` lines. |
| **Distroless Java (`gcr.io/distroless/java21`)** | `gcr.io/distroless/static-debian12` or `FROM scratch` | Final Go image is **10–20 MB** vs 200+ MB for JVM images. |

> **Biggest Java Trap in Go Testing:**
> 1. **Don't forget `t.Helper()`!** In helper functions like `assertStatus(t, rec, 200)`, always call `t.Helper()` on the first line—otherwise `go test` reports the failure line inside the helper instead of the caller test!
> 2. **Parallel subtest variable capture (Pre-1.22):** When calling `t.Parallel()` inside a `for _, tc := range tests` loop in Go < 1.22, you had to write `tc := tc`. Go 1.22+ fixes loop variable scoping, but `t.Parallel()` still requires care with shared mutable state.

---

## 3. `testing` Stdlib, Table-Driven Tests, `testify` & `httptest`

### 3.1 Canonical Table-Driven Test (`t.Run`, `t.Helper`, `t.Cleanup`, `t.TempDir`)

```go
package discount_test

import (
	"os"
	"path/filepath"
	"testing"
)

func CalculateDiscount(tier string, amountCents int64) int64 {
	if amountCents <= 0 {
		return 0
	}
	switch tier {
	case "GOLD":
		return amountCents * 20 / 100
	case "SILVER":
		return amountCents * 10 / 100
	default:
		return 0
	}
}

func TestCalculateDiscount(t *testing.T) {
	t.Parallel()

	tests := []struct {
		name        string
		tier        string
		amountCents int64
		want        int64
	}{
		{name: "gold_standard", tier: "GOLD", amountCents: 10000, want: 2000},
		{name: "silver_standard", tier: "SILVER", amountCents: 10000, want: 1000},
		{name: "free_tier", tier: "FREE", amountCents: 10000, want: 0},
		{name: "negative_amount", tier: "GOLD", amountCents: -500, want: 0},
		{name: "zero_amount", tier: "GOLD", amountCents: 0, want: 0},
	}

	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			t.Parallel()
			got := CalculateDiscount(tc.tier, tc.amountCents)
			if got != tc.want {
				t.Errorf("CalculateDiscount(%q, %d) = %d; want %d",
					tc.tier, tc.amountCents, got, tc.want)
			}
		})
	}
}

// t.TempDir() creates an isolated directory and auto-deletes it when the test finishes!
func TestConfigFileWrite(t *testing.T) {
	dir := t.TempDir()
	path := filepath.Join(dir, "rules.json")
	if err := os.WriteFile(path, []byte(`{"gold":20}`), 0o600); err != nil {
		t.Fatalf("write failed: %v", err)
	}
}
```

### 3.2 `testify/assert` vs `testify/require`

- **`require.NoError(t, err)`**: Calls `t.FailNow()` immediately—use for setup steps where continuing would panic (e.g., `resp == nil`).
- **`assert.Equal(t, want, got)`**: Marks the test failed but continues running remaining assertions in the same test.

```go
package discount_test

import (
	"testing"

	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

func TestWithTestify(t *testing.T) {
	res, err := parseRule(`{"tier":"GOLD","pct":20}`)
	require.NoError(t, err)       // Stops immediately if err != nil
	require.NotNil(t, res)        // Prevents nil-pointer panic on next lines
	assert.Equal(t, "GOLD", res.Tier)
	assert.Equal(t, 20, res.Pct)
}
```

### 3.3 `httptest.NewRecorder` (Testing Handlers) vs `httptest.NewServer` (Testing Clients)

```go
package client_test

import (
	"io"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestUpstreamClientWithMockServer(t *testing.T) {
	// Spins up a real local HTTP server on an ephemeral 127.0.0.1 port
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Header.Get("X-API-Key") != "secret" {
			w.WriteHeader(http.StatusUnauthorized)
			return
		}
		w.Header().Set("Content-Type", "application/json")
		_, _ = w.Write([]byte(`{"rate":0.85}`))
	}))
	defer srv.Close() // Always close!

	req, err := http.NewRequest(http.MethodGet, srv.URL+"/fx", nil)
	if err != nil {
		t.Fatal(err)
	}
	req.Header.Set("X-API-Key", "secret")

	resp, err := srv.Client().Do(req)
	if err != nil {
		t.Fatal(err)
	}
	defer resp.Body.Close()

	body, _ := io.ReadAll(resp.Body)
	if resp.StatusCode != http.StatusOK || string(body) != `{"rate":0.85}` {
		t.Fatalf("unexpected response: status=%d body=%s", resp.StatusCode, body)
	}
}
```

---

## 4. Race Detector (`-race`), Fuzz Testing (`testing.F`) & Benchmarks (`testing.B`)

### 4.1 The Race Detector (`go test -race`)

Go's race detector instruments memory accesses at compile time (`CGO_ENABLED=1` required) and detects unsynchronized concurrent read/write pairs at runtime:
```powershell
go test -race -count=1 ./...
```
- **Cost:** ~2–10x slower CPU and ~5–10x more RAM—run it in **CI and local tests**, not in production binaries.
- **Tip:** Pass `-count=1` to bypass Go's test result cache when verifying flaky concurrency tests.

### 4.2 Native Fuzz Testing (`testing.F`)

Fuzzing automatically mutates seed inputs to discover panics, infinite loops, or invariant violations:

```go
package parser

import (
	"testing"
	"unicode/utf8"
)

func ParseCouponCode(raw string) (string, int, error) {
	// Imagine a subtle slice-bounds bug if raw is malformed...
	if len(raw) < 3 {
		return "", 0, nil
	}
	return raw[:3], len(raw), nil
}

func FuzzParseCouponCode(f *testing.F) {
	// 1. Seed corpus
	f.Add("SAVE20")
	f.Add("")
	f.Add("A")
	f.Add("🚀🔥")

	// 2. Fuzz target: must NEVER panic on any arbitrary string!
	f.Fuzz(func(t *testing.T, input string) {
		prefix, n, err := ParseCouponCode(input)
		if err != nil {
			return
		}
		if n < 0 {
			t.Fatalf("negative length %d for input %q", n, input)
		}
		if utf8.ValidString(input) && len(prefix) > len(input) {
			t.Fatalf("prefix %q longer than input %q", prefix, input)
		}
	})
}
```
Run fuzzing for 30 seconds:
```powershell
go test -fuzz=FuzzParseCouponCode -fuzztime=30s ./...
```
When Go finds a failing input, it saves it to `testdata/fuzz/FuzzParseCouponCode/<hash>` so it runs automatically as a regression test in every future `go test ./...`!

### 4.3 Benchmarks (`testing.B`) & `benchstat`

```go
package bench_test

import (
	"strings"
	"testing"
)

func BenchmarkConcatPlus(b *testing.B) {
	b.ReportAllocs()
	for b.Loop() { // Go 1.24+: b.Loop() replaces `for i := 0; i < b.N; i++` and prevents dead-code elimination!
		s := ""
		for j := 0; j < 50; j++ {
			s += "x"
		}
		_ = s
	}
}

func BenchmarkConcatBuilder(b *testing.B) {
	b.ReportAllocs()
	for i := 0; i < b.N; i++ {
		var sb strings.Builder
		sb.Grow(50)
		for j := 0; j < 50; j++ {
			sb.WriteByte('x')
		}
		_ = sb.String()
	}
}
```

Compare two runs statistically using `benchstat`:
```powershell
go test -bench=. -benchmem -count=10 ./... > old.txt
# Make optimization...
go test -bench=. -benchmem -count=10 ./... > new.txt
go install golang.org/x/perf/cmd/benchstat@latest
benchstat old.txt new.txt
```

---

## 5. `pprof` CPU, Heap, Goroutine & Execution Trace Profiling

### 5.1 Exposing `net/http/pprof` Safely (Internal Admin Port ONLY!)

Never register `net/http/pprof` on your public API port (`:8080`), or attackers can dump your heap and trigger CPU-profiling DoS! Bind it to a **separate localhost/internal port** (`127.0.0.1:6060`):

```go
package main

import (
	"log/slog"
	"net/http"
	_ "net/http/pprof" // Registers /debug/pprof/* on http.DefaultServeMux
	"time"
)

func startAdminPprof(logger *slog.Logger) {
	go func() {
		srv := &http.Server{
			Addr:              "127.0.0.1:6060",
			Handler:           http.DefaultServeMux,
			ReadHeaderTimeout: 5 * time.Second,
		}
		logger.Info("pprof listening on internal port", "addr", srv.Addr)
		if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			logger.Error("pprof server failed", "err", err)
		}
	}()
}
```

### 5.2 Essential `pprof` Commands & Profile Types

| Profile | URL / Command | What It Answers |
| :--- | :--- | :--- |
| **CPU** | `go tool pprof -http=:8081 http://localhost:6060/debug/pprof/profile?seconds=30` | Which functions burn CPU cycles? (Flame graph!) |
| **Heap (Live)** | `go tool pprof -http=:8081 http://localhost:6060/debug/pprof/heap` | Which allocations are **still alive** (`inuse_space`) vs total churn (`alloc_space`)? |
| **Allocs** | `go tool pprof -alloc_space http://localhost:6060/debug/pprof/allocs` | Which lines generate GC pressure (even if short-lived)? |
| **Goroutines** | `curl http://localhost:6060/debug/pprof/goroutine?debug=2` | Why are 50,000 goroutines stuck, and on which exact line? |
| **Mutex Contention** | Set `runtime.SetMutexProfileFraction(5)` + `/debug/pprof/mutex` | Which `sync.Mutex` is stalling goroutines? |
| **Block Profile** | Set `runtime.SetBlockProfileRate(1)` + `/debug/pprof/block` | Where are goroutines blocking on channels/selects? |
| **Execution Tracer** | `curl -o trace.out http://localhost:6060/debug/pprof/trace?seconds=5` + `go tool trace trace.out` | Microsecond timeline of GMP scheduler, GC STW pauses, and network I/O! |

### 5.3 Profiling Directly from `go test`

```powershell
# Generate CPU & Memory profiles during benchmark
go test -bench=BenchmarkPriceEngine -cpuprofile=cpu.prof -memprofile=mem.prof ./...

# Open interactive Flame Graph UI in browser
go tool pprof -http=:8081 cpu.prof
```

---

## 6. `go.mod`, Workspaces (`go.work`), `govulncheck` & `scratch`/`distroless` Dockerfiles

### 6.1 `go.mod` & Go Workspaces (`go.work`)

When developing two local Go modules together (e.g., `shared-sdk` and `order-svc`), editing `replace ../shared-sdk` in `go.mod` risks accidentally committing broken local paths to Git.
**Go Workspaces (`go.work`, Go 1.18+)** solve this cleanly—add `go.work` to `.gitignore`:

```powershell
# Create a workspace spanning two local modules
go work init ./shared-sdk ./order-svc

# Inspect active workspace
cat go.work
```
```go
// go.work (local dev only — do NOT commit if using CI per-module builds)
go 1.23.0

use (
	./order-svc
	./shared-sdk
)
```

### 6.2 Security & Lint Hygiene (`govulncheck` + `golangci-lint`)

```powershell
# Scan ONLY functions your binary actually calls (zero false-positive noise!)
go install golang.org/x/vuln/cmd/govulncheck@latest
govulncheck ./...

# Run standard static checks
go vet ./...
```

### 6.3 Production Multi-Stage `distroless` & `scratch` Dockerfiles

#### Option A: `gcr.io/distroless/static-debian12:nonroot` (~18 MB total image)
Includes CA certificates (`ca-certificates`), `tzdata`, `/etc/passwd` (`nonroot` UID `65532`), and **no shell/apt/curl**!

```dockerfile
# syntax=docker/dockerfile:1

# --- Stage 1: Build static binary ---
FROM golang:1.23-alpine AS builder
WORKDIR /src

# Cache dependency downloads separately from source edits
COPY go.mod go.sum ./
RUN go mod download

COPY . .
RUN CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
    go build -trimpath -ldflags="-s -w" -o /out/server ./cmd/server

# --- Stage 2: Minimal hardened runtime ---
FROM gcr.io/distroless/static-debian12:nonroot
WORKDIR /app

COPY --from=builder /out/server /app/server

USER 65532:65532
EXPOSE 8080 9090

ENTRYPOINT ["/app/server"]
```

#### Option B: `FROM scratch` (~12 MB total image)
If you use `FROM scratch`, your binary has **no CA certificates** (TLS HTTPS calls fail with `x509: certificate signed by unknown authority`) and **no timezone database** (`time.LoadLocation("America/New_York")` fails) unless you copy/embed them:
```dockerfile
FROM alpine:3.20 AS certs
RUN apk add --no-cache ca-certificates tzdata

FROM scratch
COPY --from=certs /etc/ssl/certs/ca-certificates.crt /etc/ssl/certs/
COPY --from=certs /usr/share/zoneinfo /usr/share/zoneinfo
COPY --from=builder /out/server /server
USER 65532:65532
ENTRYPOINT ["/server"]
```
> **Pro Tip:** In Go 1.15+, `import _ "time/tzdata"` embeds the timezone database directly inside your binary (~450 KB), removing the need to copy `/usr/share/zoneinfo`!

---

## 7. War Room RCAs (6 Production Postmortems)

### RCA-1: `scratch` Container Failed All Outbound HTTPS Webhooks (`x509: unknown authority`)
- **Symptom:** Payment service worked locally on macOS, but in Kubernetes (`FROM scratch`) every Stripe/PayPal webhook failed with `tls: failed to verify certificate: x509: certificate signed by unknown authority`.
- **Root Cause:** `FROM scratch` is completely empty—no `/etc/ssl/certs/ca-certificates.crt`.
- **Fix:** Switched to `gcr.io/distroless/static-debian12:nonroot` (which includes Mozilla CA roots) or copied `/etc/ssl/certs/ca-certificates.crt` from an Alpine stage.

### RCA-2: `CGO_ENABLED=1` Binary Crashed in Alpine (`exec /server: no such file or directory`)
- **Symptom:** Multi-stage build compiled on `golang:1.23` (Debian `glibc`) and copied the binary to `alpine` (`musl libc`). Container failed immediately with a confusing `no such file or directory` error.
- **Root Cause:** Dynamically linked ELF binary pointed to `/lib64/ld-linux-x86-64.so.2`, which doesn't exist in Alpine or `scratch`.
- **Fix:** Built with `CGO_ENABLED=0` to produce a 100% static binary (verified with `ldd /out/server` $\to$ `not a dynamic executable`).

### RCA-3: Unit Tests Passed Locally but Flaked Randomly in CI (Hidden Data Race)
- **Symptom:** `TestCacheExpiration` passed 99% of runs locally, failed once every 20 CI runs.
- **Root Cause:** Background cleanup goroutine mutated a `map` while test assertions read it; `go test ./...` didn't catch it until `go test -race ./...` flagged `WARNING: DATA RACE` immediately.
- **Fix:** Added `go test -race -count=1 ./...` as a mandatory GitHub Actions CI gate and guarded the map with `sync.RWMutex`.

### RCA-4: Fuzz Test Exposed Slice-Out-of-Bounds Panic on 1-Byte UTF-8 Input
- **Symptom:** Production API panicked with `slice bounds out of range [:4] with length 1` on a malformed `Authorization` header.
- **Root Cause:** Manual prefix check did `header[:4] == "Bear"` without checking `len(header) >= 4` first.
- **Fix:** Replaced manual slicing with `strings.HasPrefix(header, "Bearer ")` and added a `FuzzParseAuthHeader` target to CI.

### RCA-5: `pprof` Exposed on Public Port `:8080` Caused Production CPU Spike
- **Symptom:** External scraper hit `/debug/pprof/profile?seconds=30` repeatedly, triggering continuous profiling overhead and leaking internal symbol names.
- **Root Cause:** Blank import `_ "net/http/pprof"` registers handlers on `http.DefaultServeMux`, which the app accidentally passed to its public `http.Server`.
- **Fix:** Always use an explicit `http.NewServeMux()` for public servers and bind `pprof` exclusively to `127.0.0.1:6060` (or behind admin RBAC).

### RCA-6: Microbenchmark Lied (`0.3 ns/op`) Due to Compiler Dead-Code Elimination
- **Symptom:** A benchmark showed a hash function running in `0.3 ns/op` (faster than a CPU cycle!), but production CPU usage didn't drop.
- **Root Cause:** The benchmark ignored the return value (`computeHash(input)`), so Go's compiler optimized the entire call away!
- **Fix:** Assign results to a package-level sink variable (`var BenchSink uint64`) or use Go 1.24+'s `for b.Loop()` (which automatically prevents dead-code elimination).

---

## 8. Real-Time Production Project: Benchmarked, Race-Free, Profiled Service + Full Test Suite (`priceengine`)

Let's build **`priceengine`**—a high-throughput dynamic pricing & discount microservice demonstrating:
- **Lock-free hot-reloaded pricing rules** (`atomic.Pointer`)
- **Before/After microbenchmarks** (`Naive` vs `Optimized` zero-alloc path)
- **Full test suite**: table-driven unit tests, `testify`, `httptest`, `-race` stress tests, and a `testing.F` fuzz target
- **Isolated internal `pprof` admin server** (`127.0.0.1:6060`)
- **Hardened multi-stage `distroless` Dockerfile**

### 8.1 Project Layout

```text
priceengine/
├── go.mod
├── Dockerfile
├── cmd/
│   └── priceengine/
│       └── main.go
└── internal/
    ├── api/
    │   ├── handler.go
    │   └── handler_test.go
    └── pricing/
        ├── engine.go
        ├── engine_test.go
        ├── engine_fuzz_test.go
        └── engine_bench_test.go
```

### 8.2 `go.mod`

```go
module github.com/example/priceengine

go 1.23.0

require github.com/stretchr/testify v1.9.0
```

### 8.3 `internal/pricing/engine.go` — Naive vs Optimized Zero-Alloc Pricing Engine

```go
package pricing

import (
	"errors"
	"fmt"
	"strings"
	"sync/atomic"
)

var (
	ErrEmptySKU      = errors.New("sku is required")
	ErrInvalidQty    = errors.New("quantity must be > 0")
	ErrNegativePrice = errors.New("unit_price_cents cannot be negative")
)

type LineItem struct {
	SKU            string `json:"sku"`
	Quantity       int64  `json:"quantity"`
	UnitPriceCents int64  `json:"unit_price_cents"`
}

type QuoteRequest struct {
	Tier       string     `json:"tier"`
	CouponCode string     `json:"coupon_code"`
	Items      []LineItem `json:"items"`
}

type QuoteResponse struct {
	SubtotalCents int64  `json:"subtotal_cents"`
	DiscountCents int64  `json:"discount_cents"`
	TotalCents    int64  `json:"total_cents"`
	AppliedRule   string `json:"applied_rule"`
}

type RuleSet struct {
	TierDiscounts   map[string]int64 // e.g. "GOLD" -> 15 (%)
	CouponDiscounts map[string]int64 // e.g. "SAVE10" -> 10 (%)
}

// Engine evaluates quotes concurrently using lock-free atomic RuleSet snapshots.
type Engine struct {
	rules atomic.Pointer[RuleSet]
}

func NewEngine(initial RuleSet) *Engine {
	e := &Engine{}
	e.UpdateRules(initial)
	return e
}

// UpdateRules atomically swaps the active RuleSet without blocking readers.
func (e *Engine) UpdateRules(next RuleSet) {
	// Defensive clone so caller mutations cannot race with readers
	cloned := RuleSet{
		TierDiscounts:   make(map[string]int64, len(next.TierDiscounts)),
		CouponDiscounts: make(map[string]int64, len(next.CouponDiscounts)),
	}
	for k, v := range next.TierDiscounts {
		cloned.TierDiscounts[strings.ToUpper(k)] = v
	}
	for k, v := range next.CouponDiscounts {
		cloned.CouponDiscounts[strings.ToUpper(k)] = v
	}
	e.rules.Store(&cloned)
}

// CalculateQuoteNaive intentionally allocates strings/maps per call (used in benchmark comparison).
func (e *Engine) CalculateQuoteNaive(req QuoteRequest) (QuoteResponse, error) {
	if len(req.Items) == 0 {
		return QuoteResponse{}, errors.New("at least one item required")
	}
	rs := e.rules.Load()
	var subtotal int64
	var applied []string

	for _, item := range req.Items {
		if strings.TrimSpace(item.SKU) == "" {
			return QuoteResponse{}, ErrEmptySKU
		}
		if item.Quantity <= 0 {
			return QuoteResponse{}, ErrInvalidQty
		}
		if item.UnitPriceCents < 0 {
			return QuoteResponse{}, ErrNegativePrice
		}
		subtotal += item.Quantity * item.UnitPriceCents
	}

	var bestPct int64
	tierKey := strings.ToUpper(strings.TrimSpace(req.Tier))
	if pct, ok := rs.TierDiscounts[tierKey]; ok && pct > bestPct {
		bestPct = pct
		applied = append(applied, fmt.Sprintf("TIER:%s(%d%%)", tierKey, pct))
	}
	couponKey := strings.ToUpper(strings.TrimSpace(req.CouponCode))
	if pct, ok := rs.CouponDiscounts[couponKey]; ok && pct > bestPct {
		bestPct = pct
		applied = append(applied, fmt.Sprintf("COUPON:%s(%d%%)", couponKey, pct))
	}

	discount := subtotal * bestPct / 100
	ruleLabel := "NONE"
	if len(applied) > 0 {
		ruleLabel = applied[len(applied)-1]
	}

	return QuoteResponse{
		SubtotalCents: subtotal,
		DiscountCents: discount,
		TotalCents:    subtotal - discount,
		AppliedRule:   ruleLabel,
	}, nil
}

// CalculateQuoteOptimized eliminates slice/fmt allocations on the hot path.
func (e *Engine) CalculateQuoteOptimized(req QuoteRequest) (QuoteResponse, error) {
	if len(req.Items) == 0 {
		return QuoteResponse{}, errors.New("at least one item required")
	}
	rs := e.rules.Load()
	var subtotal int64

	for i := range req.Items {
		item := &req.Items[i]
		if item.SKU == "" {
			return QuoteResponse{}, ErrEmptySKU
		}
		if item.Quantity <= 0 {
			return QuoteResponse{}, ErrInvalidQty
		}
		if item.UnitPriceCents < 0 {
			return QuoteResponse{}, ErrNegativePrice
		}
		subtotal += item.Quantity * item.UnitPriceCents
	}

	var bestPct int64
	ruleLabel := "NONE"

	if req.Tier != "" {
		if pct, ok := rs.TierDiscounts[req.Tier]; ok && pct > bestPct {
			bestPct = pct
			ruleLabel = "TIER:" + req.Tier
		}
	}
	if req.CouponCode != "" {
		if pct, ok := rs.CouponDiscounts[req.CouponCode]; ok && pct > bestPct {
			bestPct = pct
			ruleLabel = "COUPON:" + req.CouponCode
		}
	}

	discount := subtotal * bestPct / 100
	return QuoteResponse{
		SubtotalCents: subtotal,
		DiscountCents: discount,
		TotalCents:    subtotal - discount,
		AppliedRule:   ruleLabel,
	}, nil
}
```

### 8.4 `internal/pricing/engine_test.go` — Table-Driven, `testify` & `-race` Stress Test

```go
package pricing_test

import (
	"sync"
	"testing"

	"github.com/example/priceengine/internal/pricing"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

func newTestEngine() *pricing.Engine {
	return pricing.NewEngine(pricing.RuleSet{
		TierDiscounts:   map[string]int64{"GOLD": 20, "SILVER": 10},
		CouponDiscounts: map[string]int64{"FLASH25": 25, "SAVE5": 5},
	})
}

func TestCalculateQuote_TableDriven(t *testing.T) {
	t.Parallel()
	eng := newTestEngine()

	tests := []struct {
		name         string
		req          pricing.QuoteRequest
		wantTotal    int64
		wantDiscount int64
		wantErr      error
	}{
		{
			name: "gold_tier_discount",
			req: pricing.QuoteRequest{
				Tier:  "GOLD",
				Items: []pricing.LineItem{{SKU: "BOOK-1", Quantity: 2, UnitPriceCents: 5000}},
			},
			wantTotal:    8000,
			wantDiscount: 2000,
		},
		{
			name: "coupon_beats_tier",
			req: pricing.QuoteRequest{
				Tier:       "SILVER",
				CouponCode: "FLASH25",
				Items:      []pricing.LineItem{{SKU: "LAPTOP", Quantity: 1, UnitPriceCents: 10000}},
			},
			wantTotal:    7500,
			wantDiscount: 2500,
		},
		{
			name: "invalid_quantity",
			req: pricing.QuoteRequest{
				Items: []pricing.LineItem{{SKU: "PEN", Quantity: 0, UnitPriceCents: 100}},
			},
			wantErr: pricing.ErrInvalidQty,
		},
		{
			name: "negative_unit_price",
			req: pricing.QuoteRequest{
				Items: []pricing.LineItem{{SKU: "PEN", Quantity: 1, UnitPriceCents: -10}},
			},
			wantErr: pricing.ErrNegativePrice,
		},
	}

	for _, tc := range tests {
		t.Run(tc.name, func(t *testing.T) {
			t.Parallel()
			got, err := eng.CalculateQuoteOptimized(tc.req)
			if tc.wantErr != nil {
				require.ErrorIs(t, err, tc.wantErr)
				return
			}
			require.NoError(t, err)
			assert.Equal(t, tc.wantDiscount, got.DiscountCents)
			assert.Equal(t, tc.wantTotal, got.TotalCents)
		})
	}
}

// Run with: go test -race -v ./...
func TestEngine_ConcurrentReadsAndRuleUpdates(t *testing.T) {
	eng := newTestEngine()
	var wg sync.WaitGroup

	// 16 concurrent readers
	for i := 0; i < 16; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			for j := 0; j < 500; j++ {
				resp, err := eng.CalculateQuoteOptimized(pricing.QuoteRequest{
					Tier:  "GOLD",
					Items: []pricing.LineItem{{SKU: "SKU-1", Quantity: 1, UnitPriceCents: 1000}},
				})
				require.NoError(t, err)
				assert.Positive(t, resp.TotalCents)
			}
		}()
	}

	// 2 concurrent writers hot-swapping rules
	for w := 0; w < 2; w++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			for j := 0; j < 50; j++ {
				eng.UpdateRules(pricing.RuleSet{
					TierDiscounts:   map[string]int64{"GOLD": 15},
					CouponDiscounts: map[string]int64{"FLASH25": 25},
				})
			}
		}()
	}

	wg.Wait()
}
```

### 8.5 `internal/pricing/engine_fuzz_test.go` — Native Fuzz Target

```go
package pricing_test

import (
	"testing"

	"github.com/example/priceengine/internal/pricing"
)

func FuzzCalculateQuote(f *testing.F) {
	eng := newTestEngine()

	f.Add("GOLD", "FLASH25", "SKU-1", int64(2), int64(5000))
	f.Add("", "", "", int64(0), int64(-1))

	f.Fuzz(func(t *testing.T, tier, coupon, sku string, qty, price int64) {
		resp, err := eng.CalculateQuoteNaive(pricing.QuoteRequest{
			Tier:       tier,
			CouponCode: coupon,
			Items: []pricing.LineItem{
				{SKU: sku, Quantity: qty, UnitPriceCents: price},
			},
		})
		if err != nil {
			return
		}
		// Invariants that must ALWAYS hold for valid quotes:
		if resp.DiscountCents < 0 || resp.TotalCents < 0 {
			t.Fatalf("negative monetary output: %+v", resp)
		}
		if resp.TotalCents > resp.SubtotalCents {
			t.Fatalf("total %d exceeded subtotal %d", resp.TotalCents, resp.SubtotalCents)
		}
	})
}
```

### 8.6 `internal/pricing/engine_bench_test.go` — Microbenchmarks

```go
package pricing_test

import (
	"testing"

	"github.com/example/priceengine/internal/pricing"
)

var benchSink pricing.QuoteResponse

func BenchmarkQuoteNaive(b *testing.B) {
	eng := newTestEngine()
	req := pricing.QuoteRequest{
		Tier:       "GOLD",
		CouponCode: "FLASH25",
		Items: []pricing.LineItem{
			{SKU: "A1", Quantity: 2, UnitPriceCents: 1500},
			{SKU: "B2", Quantity: 5, UnitPriceCents: 800},
		},
	}
	b.ReportAllocs()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		resp, err := eng.CalculateQuoteNaive(req)
		if err != nil {
			b.Fatal(err)
		}
		benchSink = resp
	}
}

func BenchmarkQuoteOptimized(b *testing.B) {
	eng := newTestEngine()
	req := pricing.QuoteRequest{
		Tier:       "GOLD",
		CouponCode: "FLASH25",
		Items: []pricing.LineItem{
			{SKU: "A1", Quantity: 2, UnitPriceCents: 1500},
			{SKU: "B2", Quantity: 5, UnitPriceCents: 800},
		},
	}
	b.ReportAllocs()
	b.ResetTimer()
	for i := 0; i < b.N; i++ {
		resp, err := eng.CalculateQuoteOptimized(req)
		if err != nil {
			b.Fatal(err)
		}
		benchSink = resp
	}
}
```

**Typical `benchstat` Comparison:**
```text
name              old time/op    new time/op    delta
Quote-8           284ns ± 2%     52ns ± 1%      -81.69%
name              old alloc/op   new alloc/op   delta
Quote-8           96.0B ± 0%     0.0B ± 0%      -100.00%
name              old allocs/op  new allocs/op  delta
Quote-8            4.00 ± 0%     0.00 ± 0%      -100.00%
```

### 8.7 `internal/api/handler.go` & `internal/api/handler_test.go` (`httptest`)

```go
// internal/api/handler.go
package api

import (
	"encoding/json"
	"net/http"

	"github.com/example/priceengine/internal/pricing"
)

func NewRouter(eng *pricing.Engine) http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, r *http.Request) {
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write([]byte(`{"status":"ok"}`))
	})
	mux.HandleFunc("POST /api/v1/quote", func(w http.ResponseWriter, r *http.Request) {
		r.Body = http.MaxBytesReader(w, r.Body, 1<<20)
		var req pricing.QuoteRequest
		if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
			http.Error(w, `{"error":"invalid JSON"}`, http.StatusBadRequest)
			return
		}
		resp, err := eng.CalculateQuoteOptimized(req)
		if err != nil {
			w.Header().Set("Content-Type", "application/json")
			w.WriteHeader(http.StatusBadRequest)
			_ = json.NewEncoder(w).Encode(map[string]string{"error": err.Error()})
			return
		}
		w.Header().Set("Content-Type", "application/json")
		w.WriteHeader(http.StatusOK)
		_ = json.NewEncoder(w).Encode(resp)
	})
	return mux
}
```

```go
// internal/api/handler_test.go
package api_test

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/example/priceengine/internal/api"
	"github.com/example/priceengine/internal/pricing"
	"github.com/stretchr/testify/assert"
	"github.com/stretchr/testify/require"
)

func TestQuoteHTTPHandler(t *testing.T) {
	eng := pricing.NewEngine(pricing.RuleSet{
		TierDiscounts: map[string]int64{"GOLD": 20},
	})
	router := api.NewRouter(eng)

	payload := `{"tier":"GOLD","items":[{"sku":"ITEM1","quantity":2,"unit_price_cents":2500}]}`
	req := httptest.NewRequest(http.MethodPost, "/api/v1/quote", bytes.NewBufferString(payload))
	req.Header.Set("Content-Type", "application/json")

	rec := httptest.NewRecorder()
	router.ServeHTTP(rec, req)

	require.Equal(t, http.StatusOK, rec.Code)

	var got pricing.QuoteResponse
	require.NoError(t, json.NewDecoder(rec.Body).Decode(&got))
	assert.Equal(t, int64(5000), got.SubtotalCents)
	assert.Equal(t, int64(1000), got.DiscountCents)
	assert.Equal(t, int64(4000), got.TotalCents)
}
```

### 8.8 `cmd/priceengine/main.go` — Production Server + Isolated `pprof`

```go
package main

import (
	"context"
	"errors"
	"log/slog"
	"net/http"
	_ "net/http/pprof"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/example/priceengine/internal/api"
	"github.com/example/priceengine/internal/pricing"
)

func main() {
	logger := slog.New(slog.NewJSONHandler(os.Stdout, nil))

	eng := pricing.NewEngine(pricing.RuleSet{
		TierDiscounts:   map[string]int64{"GOLD": 20, "SILVER": 10},
		CouponDiscounts: map[string]int64{"FLASH25": 25},
	})

	publicSrv := &http.Server{
		Addr:              ":8080",
		Handler:           api.NewRouter(eng),
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       10 * time.Second,
		WriteTimeout:      15 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	adminPprofSrv := &http.Server{
		Addr:              "127.0.0.1:6060",
		Handler:           http.DefaultServeMux,
		ReadHeaderTimeout: 5 * time.Second,
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	go func() {
		logger.Info("pprof admin listening", "addr", adminPprofSrv.Addr)
		if err := adminPprofSrv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			logger.Error("pprof error", "err", err)
		}
	}()

	go func() {
		logger.Info("public API listening", "addr", publicSrv.Addr)
		if err := publicSrv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			logger.Error("public server error", "err", err)
			stop()
		}
	}()

	<-ctx.Done()
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = publicSrv.Shutdown(shutdownCtx)
	_ = adminPprofSrv.Shutdown(shutdownCtx)
	logger.Info("priceengine cleanly stopped")
}
```

---

## 9. Advanced Testing Patterns: Interfaces, Golden Files, `testify/suite` & Coverage

### 9.1 Idiomatic Interface Fakes vs `testify/mock`

In Java, Mockito generates dynamic proxies at runtime for massive interfaces. In Go, **small 1–2 method interfaces** make 10-line hand-written fakes faster, clearer, and immune to brittle mock-setup boilerplate:

```go
package billing_test

import (
	"context"
	"errors"
	"testing"
)

type PaymentGateway interface {
	Charge(ctx context.Context, userID string, amountCents int64) (string, error)
}

type CheckoutService struct {
	gw PaymentGateway
}

func (s *CheckoutService) Checkout(ctx context.Context, userID string, cents int64) (string, error) {
	if cents <= 0 {
		return "", errors.New("amount must be positive")
	}
	return s.gw.Charge(ctx, userID, cents)
}

// 8-line deterministic fake — zero reflection, compile-time checked!
type fakeGateway struct {
	txID string
	err  error
	calls int
}

func (f *fakeGateway) Charge(_ context.Context, _ string, _ int64) (string, error) {
	f.calls++
	return f.txID, f.err
}

func TestCheckoutService(t *testing.T) {
	gw := &fakeGateway{txID: "tx_999"}
	svc := &CheckoutService{gw: gw}

	id, err := svc.Checkout(context.Background(), "u1", 2500)
	if err != nil || id != "tx_999" || gw.calls != 1 {
		t.Fatalf("got (%q, %v, calls=%d)", id, err, gw.calls)
	}
}
```

### 9.2 Golden File Testing (`-update` Flag Pattern)

When testing complex JSON, HTML, or CLI table outputs, comparing against a `testdata/*.golden` file is far cleaner than embedding 100-line multiline strings in Go code:

```go
package golden_test

import (
	"flag"
	"os"
	"path/filepath"
	"testing"
)

var update = flag.Bool("update", false, "update .golden files")

func assertGolden(t *testing.T, name string, got []byte) {
	t.Helper()
	goldenPath := filepath.Join("testdata", name+".golden")

	if *update {
		if err := os.MkdirAll("testdata", 0o755); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(goldenPath, got, 0o644); err != nil {
			t.Fatal(err)
		}
	}

	want, err := os.ReadFile(goldenPath)
	if err != nil {
		t.Fatalf("read golden %s: %v (run with -update to create)", goldenPath, err)
	}
	if string(got) != string(want) {
		t.Fatalf("mismatch for %s:\ngot:\n%s\nwant:\n%s", name, got, want)
	}
}
```
Run `go test ./... -update` whenever you intentionally change output format, then review the `git diff testdata/`!

### 9.3 `testify/suite` for Integration Tests with Shared Setup/Teardown

When running database or Docker integration tests (e.g., via `testcontainers-go`), `testify/suite` gives JUnit-style `SetupSuite`, `TearDownSuite`, `SetupTest`, and `TearDownTest` hooks:

```go
package integration_test

import (
	"testing"

	"github.com/stretchr/testify/suite"
)

type OrderRepoSuite struct {
	suite.Suite
	dbURL string
}

func (s *OrderRepoSuite) SetupSuite() {
	// Runs ONCE before all tests in this suite (e.g., start Postgres container)
	s.dbURL = "postgres://postgres:postgres@localhost:5432/testdb"
}

func (s *OrderRepoSuite) SetupTest() {
	// Runs before EACH test method (e.g., TRUNCATE tables)
}

func (s *OrderRepoSuite) TearDownSuite() {
	// Runs ONCE after all tests complete (e.g., terminate container)
}

func (s *OrderRepoSuite) TestCreateAndFetchOrder() {
	s.Require().NotEmpty(s.dbURL)
	s.Assert().True(true)
}

func TestOrderRepoSuite(t *testing.T) {
	if testing.Short() {
		t.Skip("skipping integration suite in -short mode")
	}
	suite.Run(t, new(OrderRepoSuite))
}
```

### 9.4 Code Coverage & `testing.Short()`

```powershell
# Run fast unit tests only (skips integration suites checking testing.Short())
go test -short -race ./...

# Generate coverage profile & open HTML line-by-line report
go test -coverprofile=coverage.out -covermode=atomic ./...
go tool cover -html=coverage.out -o coverage.html
go tool cover -func=coverage.out
```

> **Note:** Always use `-covermode=atomic` when combining `-coverprofile` with `-race` or `t.Parallel()`; the default `set` mode is not race-safe!

### 9.5 `testable` Examples (`Example...`) in `go doc`

Functions starting with `Example` in `_test.go` files with an `// Output:` comment are **both compiled, executed by `go test`, and rendered in `pkg.go.dev` documentation**:

```go
package pricing_test

import (
	"fmt"

	"github.com/example/priceengine/internal/pricing"
)

func ExampleEngine_CalculateQuoteOptimized() {
	eng := pricing.NewEngine(pricing.RuleSet{
		TierDiscounts: map[string]int64{"GOLD": 20},
	})
	resp, _ := eng.CalculateQuoteOptimized(pricing.QuoteRequest{
		Tier:  "GOLD",
		Items: []pricing.LineItem{{SKU: "SKU1", Quantity: 1, UnitPriceCents: 1000}},
	})
	fmt.Println(resp.TotalCents)
	// Output: 800
}
```

---

## 10. Deep-Dive `pprof` & `go tool trace` Diagnostic Playbook

### 10.1 Step-by-Step Playbook: Hunting a Memory Leak in Production

1. **Confirm it's Go heap vs RSS/off-heap:**
   Check `/debug/pprof/heap?debug=1` or Prometheus `go_memstats_heap_inuse_bytes`.
   - If `HeapInuse` grows monotonically $\to$ **Go object/goroutine leak**.
   - If `HeapInuse` is flat but container RSS grows $\to$ **CGO C-memory leak** or OS page cache.
2. **Take two heap snapshots 10 minutes apart (`--diff_base`):**
   ```powershell
   curl -s http://localhost:6060/debug/pprof/heap -o heap1.pb.gz
   # Wait 10 minutes under traffic...
   curl -s http://localhost:6060/debug/pprof/heap -o heap2.pb.gz

   # Diff shows ONLY what grew between t1 and t2!
   go tool pprof -http=:8081 -diff_base=heap1.pb.gz heap2.pb.gz
   ```
3. **Check Goroutine Leaks Simultaneously:**
   ```powershell
   curl -s "http://localhost:6060/debug/pprof/goroutine?debug=2" > goroutines.txt
   ```
   Look for thousands of goroutines parked on the exact same `chan send` or `select` line!

### 10.2 Understanding `flat` vs `cum` in `pprof top`

```text
(pprof) top10 -cum
      flat  flat%   sum%        cum   cum%
     120ms  4.00%  4.00%     2400ms 80.00%  api.HandleQuote
    1800ms 60.00% 64.00%     1800ms 60.00%  encoding/json.Marshal
     480ms 16.00% 80.00%      480ms 16.00%  runtime.mallocgc
```
- **`flat`:** Time/bytes spent **inside** that function itself (excluding functions it called).
- **`cum` (cumulative):** Time/bytes spent in that function **plus everything it called**.
- Use `list <funcName>` inside `go tool pprof` to see **line-by-line** CPU or memory costs!

### 10.3 `go tool trace` — Diagnosing Latency Tail Spikes (P99)

When CPU is only at 30% (`pprof` looks normal) yet P99 latency spikes to 200 ms, **`go tool trace`** reveals:
- **Scheduler latency:** Goroutines waiting runnable in a queue because `GOMAXPROCS` is too low (e.g., running on a 2-vCPU Kubernetes pod where `runtime.GOMAXPROCS(0)` saw 64 host cores!).
  - **Fix:** Use `go.uber.org/automaxprocs` (or Go 1.25+ cgroup-aware `GOMAXPROCS`) in containerized Go services!
- **STW GC Pauses & Mark Assist:** Goroutines forced to pause and help GC mark when allocation rate outpaces background workers.
- **Lock Contention (`Sync` view):** Goroutines blocked waiting on a hot `sync.Mutex`.

### 10.4 `GODEBUG` Runtime Diagnostics (Zero-Code Env Vars)

```powershell
# Print one summary line per GC cycle (heap size, pause time, CPU %)
$env:GODEBUG="gctrace=1"; ./priceengine

# Print scheduler state every 1000ms (runqueues, idle Ms, idle Ps)
$env:GODEBUG="schedtrace=1000"; ./priceengine
```

---

## 11. Production CI/CD, `golangci-lint`, `Makefile` & Hardening Checklist

### 11.1 `.golangci.yml` (Essential Linters for Production Go)

```yaml
run:
  timeout: 3m

linters:
  enable:
    - errcheck      # Flag unchecked error return values
    - govet         # Flag copied locks, bad printf verbs, shadowed vars
    - staticcheck   # Deep static analysis (SA* checks)
    - unused        # Dead code detection
    - ineffassign   # Detect assignments never read
    - bodyclose     # Catch unclosed http.Response.Body (connection leaks!)
    - contextcheck  # Catch non-inherited context.Background() in request paths
    - nilerr        # Catch `if err != nil { return nil }` bugs
    - prealloc      # Suggest slice preallocation
```

### 11.2 Production `Makefile`

```makefile
.PHONY: test race lint bench vuln docker

test:
	go test -short -v ./...

race:
	go test -race -count=1 -coverprofile=coverage.out -covermode=atomic ./...

bench:
	go test -bench=. -benchmem -run=^$$ ./...

lint:
	golangci-lint run ./...

vuln:
	govulncheck ./...

docker:
	docker build -t priceengine:latest .
```

### 11.3 GitHub Actions CI Workflow (`.github/workflows/ci.yml`)

```yaml
name: Go CI
on: [push, pull_request]

jobs:
  verify:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-go@v5
        with:
          go-version: "1.23"
          cache: true

      - name: Vet & Lint
        run: |
          go vet ./...
          go install github.com/golangci/golangci-lint/cmd/golangci-lint@latest
          golangci-lint run ./...

      - name: Test with Race Detector
        run: go test -race -count=1 -covermode=atomic -coverprofile=coverage.out ./...

      - name: Vulnerability Scan
        run: |
          go install golang.org/x/vuln/cmd/govulncheck@latest
          govulncheck ./...

      - name: Build Static Binary
        run: CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o bin/priceengine ./cmd/priceengine
```

### 11.4 Production Readiness Checklist

| Area | Requirement | Verification |
| :--- | :--- | :--- |
| **Correctness** | Table-driven unit + `httptest` + fuzz tests pass | `go test -race -count=1 ./...` |
| **Security** | Static binary, non-root `65532`, `distroless`/`scratch`, `govulncheck` clean | `govulncheck ./...` & `docker build` |
| **Observability** | Structured `slog` JSON logs, `/healthz` + `/readyz`, isolated `pprof` (`127.0.0.1:6060`) | `curl localhost:6060/debug/pprof/` |
| **Container Runtime** | `automaxprocs` + `GOMEMLIMIT` set to ~85% of K8s memory limit | `env: GOMEMLIMIT=430MiB` |
| **HTTP Timeouts** | `ReadHeaderTimeout`, `ReadTimeout`, `WriteTimeout`, `IdleTimeout`, `MaxBytesReader` | Code review of `http.Server` |
| **Graceful Shutdown** | `signal.NotifyContext` + `srv.Shutdown(ctx)` + `pool.Close()` | `SIGTERM` drain test |

---

## 12. Multi-Module `go.work` Lab & `go.mod` Dependency Internals (`MVS`, `retract`, `toolchain`)

### 12.1 Minimal Version Selection (MVS) — Why Go Builds Are Reproducible

Unlike Maven or npm (which often pick the *newest* compatible version), Go's **Minimal Version Selection (MVS)** picks the **oldest** version that satisfies every module's `go.mod` requirement:
- **Deterministic:** Your build today and 6 months from now produces the exact same dependency graph.
- **No `lockfile` conflicts:** `go.mod` is the single source of truth; `go.sum` only stores cryptographic SHA-256 hashes to verify integrity.

### 12.2 Hands-On `go.work` Multi-Module Workspace

Suppose your monorepo has a shared library `pkg/money` and two services `services/pricing` and `services/billing`:

```text
monorepo/
├── go.work              <-- local dev only!
├── pkg/money/
│   ├── go.mod
│   └── money.go
└── services/pricing/
    ├── go.mod
    └── main.go
```

```powershell
# Initialize workspace at repo root
go work init ./pkg/money ./services/pricing

# Verify which modules are active
go work edit -json
```

```go
// pkg/money/money.go
package money

import "fmt"

type Cents int64

func (c Cents) FormatUSD() string {
	dollars := c / 100
	rem := c % 100
	if rem < 0 {
		rem = -rem
	}
	return fmt.Sprintf("$%d.%02d", dollars, rem)
}
```

Now edits in `pkg/money/money.go` are **immediately visible** to `services/pricing` without publishing a Git tag or editing `services/pricing/go.mod`!

### 12.3 `retract` & `toolchain` Directives in `go.mod`

- **`retract v1.2.0`:** If you accidentally published a buggy library tag `v1.2.0`, add `retract v1.2.0` in `v1.2.1`'s `go.mod` so `go get` warns users and skips `v1.2.0`.
- **`toolchain go1.23.4` (Go 1.21+):** Specifies the exact Go compiler toolchain version; `go` automatically downloads and runs it if a developer has an older patch version installed.

---

## 13. Advanced Testing Recipes: `goleak`, `testcontainers-go` & `testing/synctest`

### 13.1 Catching Goroutine Leaks Automatically with `go.uber.org/goleak`

A unit test can pass while silently leaking 5 background goroutines! Add `goleak.VerifyTestMain(m)` to fail any test that leaves goroutines behind:

```go
package pricing_test

import (
	"testing"

	"go.uber.org/goleak"
)

func TestMain(m *testing.M) {
	// Fails the entire test binary if ANY test leaks a goroutine!
	goleak.VerifyTestMain(m,
		goleak.IgnoreTopFunction("internal/poll.runtime_pollWait"),
	)
}
```

Or check per-test with one line:
```go
func TestWorkerPoolNoLeaks(t *testing.T) {
	defer goleak.VerifyNone(t)
	// Start worker pool, run jobs, shut down...
}
```

### 13.2 Real PostgreSQL Integration Tests with `testcontainers-go`

Mocks never catch SQL syntax errors, `pgx` scan mismatches, or constraint violations. Spin up a real ephemeral PostgreSQL container per test suite:

```go
package repo_test

import (
	"context"
	"testing"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/stretchr/testify/require"
	"github.com/testcontainers/testcontainers-go"
	"github.com/testcontainers/testcontainers-go/modules/postgres"
	"github.com/testcontainers/testcontainers-go/wait"
)

func TestPostgresIntegration(t *testing.T) {
	if testing.Short() {
		t.Skip("skipping Docker integration test in -short mode")
	}

	ctx := context.Background()
	pgContainer, err := postgres.Run(ctx,
		"postgres:16-alpine",
		postgres.WithDatabase("testdb"),
		postgres.WithUsername("postgres"),
		postgres.WithPassword("postgres"),
		testcontainers.WithWaitStrategy(
			wait.ForLog("database system is ready to accept connections").
				WithOccurrence(2).
				WithStartupTimeout(30*time.Second),
		),
	)
	require.NoError(t, err)
	t.Cleanup(func() {
		_ = pgContainer.Terminate(ctx)
	})

	dsn, err := pgContainer.ConnectionString(ctx, "sslmode=disable")
	require.NoError(t, err)

	pool, err := pgxpool.New(ctx, dsn)
	require.NoError(t, err)
	defer pool.Close()

	var one int
	require.NoError(t, pool.QueryRow(ctx, "SELECT 1").Scan(&one))
	require.Equal(t, 1, one)
}
```

### 13.3 Deterministic Time & Concurrency Testing (`testing/synctest` in Go 1.24+)

Historically, testing timeouts, retries, or debounce timers meant either sleeping for real milliseconds (slow, flaky in CI) or injecting a fake `Clock` interface everywhere.
Go 1.24 introduced `testing/synctest` (`GOEXPERIMENT=synctest` in 1.24, graduated in 1.25+): it runs goroutines inside an isolated **fake-clock bubble** where `time.Sleep(5 * time.Second)` advances **instantly in 0 real milliseconds** once all goroutines in the bubble are durably blocked!

```go
// Conceptual Go 1.24+ synctest pattern:
// synctest.Run(func() {
//     ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
//     defer cancel()
//     time.Sleep(5 * time.Second) // Advances virtual clock instantly!
//     synctest.Wait()             // Waits until all goroutines in bubble are durably blocked
//     if ctx.Err() != context.DeadlineExceeded {
//         t.Fatal("expected deadline exceeded")
//     }
// })
```

### 13.4 Subtest Resource Cleanup Order (`t.Cleanup` vs `defer`)

`t.Cleanup(fn)` runs **after all subtests (`t.Run`)—including `t.Parallel()` subtests—have finished**, whereas `defer` inside the parent test function runs *before* parallel subtests finish!

```go
func TestParallelDBWithCleanup(t *testing.T) {
	db := openTestDB(t)
	// CORRECT: t.Cleanup waits for all t.Parallel() subtests to complete before closing db!
	t.Cleanup(func() { db.Close() })

	t.Run("sub1", func(t *testing.T) {
		t.Parallel()
		_ = db.Ping()
	})
	t.Run("sub2", func(t *testing.T) {
		t.Parallel()
		_ = db.Ping()
	})
}
```

### 13.5 Complete `Dockerfile` for `priceengine` (Multi-Stage `distroless`)

```dockerfile
# syntax=docker/dockerfile:1

FROM golang:1.23-alpine AS builder
WORKDIR /src

COPY go.mod go.sum ./
RUN go mod download

COPY . .
RUN CGO_ENABLED=0 GOOS=linux GOARCH=amd64 \
    go build -trimpath -ldflags="-s -w" -o /out/priceengine ./cmd/priceengine

FROM gcr.io/distroless/static-debian12:nonroot
WORKDIR /app

COPY --from=builder /out/priceengine /app/priceengine

USER 65532:65532
EXPOSE 8080

ENTRYPOINT ["/app/priceengine"]
```

### 13.6 Quick-Reference Command Cheat Sheet

| Goal | Command |
| :--- | :--- |
| Run all tests with race detector | `go test -race -count=1 ./...` |
| Run fast unit tests only | `go test -short -race ./...` |
| Run fuzz test for 60s | `go test -fuzz=FuzzCalculateQuote -fuzztime=60s ./internal/pricing` |
| Run benchmarks with allocation stats | `go test -bench=. -benchmem -run=^$ ./...` |
| Compare two benchmark runs | `benchstat old.txt new.txt` |
| Inspect live CPU flame graph | `go tool pprof -http=:8081 http://localhost:6060/debug/pprof/profile?seconds=30` |
| Diff two heap snapshots | `go tool pprof -http=:8081 -diff_base=heap1.pb.gz heap2.pb.gz` |
| Scan for reachable CVEs | `govulncheck ./...` |
| Build static stripped Linux binary | `CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags="-s -w" -o bin/app .` |

---

## 14. Production Kubernetes, Runtime Tuning & Continuous Profiling

### 14.1 Container CPU & Memory Traps (`automaxprocs` + `GOMEMLIMIT`)

When a Go binary runs inside a Kubernetes pod with `limits.cpu: 1000m` (1 vCPU) on a 64-core host node:
1. **`GOMAXPROCS` Trap:** Before Go 1.25's cgroup-aware `GOMAXPROCS`, `runtime.GOMAXPROCS(0)` saw all **64 host cores**, creating 64 OS threads (`P`s) that fought over 1 vCPU of Linux CFS quota—causing severe CFS throttling and tail-latency spikes!
   - **Fix:** Add `import _ "go.uber.org/automaxprocs"` in `main.go` (or upgrade to Go 1.25+).
2. **`OOMKill` Trap:** Set `GOMEMLIMIT` to ~80–85% of your Kubernetes `limits.memory` (e.g., `GOMEMLIMIT=430MiB` for a `512Mi` pod) so Go's GC runs aggressively before the kernel OOM-killer terminates your pod.

```yaml
# Kubernetes Deployment snippet for Go services
apiVersion: apps/v1
kind: Deployment
metadata:
  name: priceengine
spec:
  template:
    spec:
      securityContext:
        runAsNonRoot: true
        runAsUser: 65532
        seccompProfile:
          type: RuntimeDefault
      containers:
        - name: priceengine
          image: ghcr.io/example/priceengine:1.0.0
          env:
            - name: GOMEMLIMIT
              value: "430MiB"
            - name: GOGC
              value: "100"
          resources:
            requests:
              cpu: "250m"
              memory: "256Mi"
            limits:
              cpu: "1000m"
              memory: "512Mi"
          securityContext:
            allowPrivilegeEscalation: false
            readOnlyRootFilesystem: true
            capabilities:
              drop: ["ALL"]
          livenessProbe:
            httpGet:
              path: /healthz
              port: 8080
            initialDelaySeconds: 3
            periodSeconds: 10
          readinessProbe:
            httpGet:
              path: /healthz
              port: 8080
            initialDelaySeconds: 2
            periodSeconds: 5
```

### 14.2 Programmatic `runtime/pprof` Snapshots (Batch Jobs & CLI Tools)

For short-lived batch jobs or CLI tools that don't run an HTTP server, write CPU and heap profiles directly to disk:

```go
package profiler

import (
	"fmt"
	"os"
	"runtime"
	"runtime/pprof"
)

func StartCPUProfile(path string) (stop func(), err error) {
	f, err := os.Create(path)
	if err != nil {
		return nil, fmt.Errorf("create cpu profile: %w", err)
	}
	if err := pprof.StartCPUProfile(f); err != nil {
		_ = f.Close()
		return nil, fmt.Errorf("start cpu profile: %w", err)
	}
	return func() {
		pprof.StopCPUProfile()
		_ = f.Close()
	}, nil
}

func WriteHeapProfile(path string) error {
	f, err := os.Create(path)
	if err != nil {
		return fmt.Errorf("create heap profile: %w", err)
	}
	defer f.Close()

	runtime.GC() // Force GC first so heap profile reflects live objects only
	if err := pprof.WriteHeapProfile(f); err != nil {
		return fmt.Errorf("write heap profile: %w", err)
	}
	return nil
}
```

### 14.3 Fault-Injection & Chaos Testing in `httptest`

Never assume downstream HTTP APIs always return clean `200 OK` or `500`: test **slowloris delays, truncated JSON, and `context.DeadlineExceeded`** deterministically:

```go
package chaos_test

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"
)

func TestClientHandlesSlowUpstreamTimeout(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		select {
		case <-time.After(2 * time.Second):
			w.WriteHeader(http.StatusOK)
		case <-r.Context().Done():
			return
		}
	}))
	defer srv.Close()

	ctx, cancel := context.WithTimeout(context.Background(), 50*time.Millisecond)
	defer cancel()

	req, err := http.NewRequestWithContext(ctx, http.MethodGet, srv.URL, nil)
	if err != nil {
		t.Fatal(err)
	}

	_, err = srv.Client().Do(req)
	if err == nil {
		t.Fatal("expected timeout error, got nil")
	}
}

func TestClientHandlesTruncatedBody(t *testing.T) {
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Length", "100")
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write([]byte(`{"partial":`)) // Lie about Content-Length -> unexpected EOF!
	}))
	defer srv.Close()

	resp, err := srv.Client().Get(srv.URL)
	if err != nil {
		t.Fatal(err)
	}
	defer resp.Body.Close()

	buf := make([]byte, 128)
	_, readErr := resp.Body.Read(buf)
	if readErr == nil {
		t.Fatal("expected unexpected EOF on truncated response")
	}
}
```

### 14.4 Load Testing with `vegeta` While Profiling

Combine `vegeta` (written in Go!) with `go tool pprof` to capture realistic flame graphs under sustained QPS:

```powershell
# 1. Generate 2,000 req/s for 30s against /api/v1/quote
echo 'POST http://localhost:8080/api/v1/quote' | vegeta attack -rate=2000 -duration=30s -body=quote.json -header="Content-Type: application/json" | vegeta report

# 2. Simultaneously capture 20s CPU profile on internal admin port :6060
go tool pprof -http=:8081 "http://localhost:6060/debug/pprof/profile?seconds=20"
```

### 14.5 Reading `go test -v` & `go test -race` Output Like a Pro

When `go test -race` catches a race condition, it prints **two stack traces**:
1. **Write at `0x...` by goroutine X** (where the unsynchronized write happened, with exact `file.go:line`).
2. **Previous read/write at `0x...` by goroutine Y** (where another goroutine touched the same memory without a happens-before edge).

Fixing a race is always mechanical: protect *both* stack sites with the same `sync.Mutex`/`sync.RWMutex`, replace with `sync/atomic`, or pass ownership via a channel so only one goroutine touches the data at a time.

---

## 15. End-to-End Optimization Case Study: 450 ns / 6 Allocs $\to$ 48 ns / 0 Allocs

Let's walk through a real-world Go optimization cycle from profiling to zero-allocation code—without sacrificing readability.

### 15.1 Baseline (`SlowFormatMetric`)

```go
package metrics

import (
	"fmt"
	"strings"
)

// SlowFormatMetric allocates multiple intermediate strings on every call.
func SlowFormatMetric(service, route string, status int, latencyMs float64) string {
	cleanRoute := strings.ReplaceAll(route, "/", "_")
	return fmt.Sprintf("service=%s route=%s status=%d latency=%.2f",
		service, cleanRoute, status, latencyMs)
}
```

Running `go test -bench=BenchmarkFormatMetric -benchmem`:
```text
BenchmarkSlowFormatMetric-8    2650000    452.1 ns/op    128 B/op    6 allocs/op
```
Why 6 allocations?
1. `strings.ReplaceAll` allocates a new string.
2. `fmt.Sprintf` boxes `service`, `cleanRoute`, `status`, and `latencyMs` into `[]any` (`interface{}` heap escapes!).
3. `fmt.Sprintf` allocates an internal buffer and a final output `string`.

### 15.2 Optimized Version (`FastAppendMetric` with `sync.Pool` + `strconv.Append*`)

```go
package metrics

import (
	"bytes"
	"strconv"
	"sync"
)

var linePool = sync.Pool{
	New: func() any {
		b := make([]byte, 0, 128)
		return &b
	},
}

// FastFormatMetric writes directly into a pooled []byte buffer using strconv.Append*.
// Result: 10x faster and 0 heap allocations on the steady-state hot path!
func FastFormatMetric(dst []byte, service, route string, status int, latencyMs float64) []byte {
	dst = append(dst, "service="...)
	dst = append(dst, service...)
	dst = append(dst, " route="...)
	for i := 0; i < len(route); i++ {
		if route[i] == '/' {
			dst = append(dst, '_')
		} else {
			dst = append(dst, route[i])
		}
	}
	dst = append(dst, " status="...)
	dst = strconv.AppendInt(dst, int64(status), 10)
	dst = append(dst, " latency="...)
	dst = strconv.AppendFloat(dst, latencyMs, 'f', 2, 64)
	return dst
}

// WriteMetricPooled writes to a bytes.Buffer or io.Writer with zero steady-state allocs.
func WriteMetricPooled(w *bytes.Buffer, service, route string, status int, latencyMs float64) {
	bp := linePool.Get().(*[]byte)
	buf := (*bp)[:0]
	buf = FastFormatMetric(buf, service, route, status, latencyMs)
	w.Write(buf)
	*bp = buf
	linePool.Put(bp)
}
```

### 15.3 Benchmark & `benchstat` Verification

```go
package metrics_test

import (
	"bytes"
	"testing"

	"github.com/example/priceengine/internal/metrics"
)

func BenchmarkSlowFormatMetric(b *testing.B) {
	b.ReportAllocs()
	for i := 0; i < b.N; i++ {
		_ = metrics.SlowFormatMetric("orders", "/api/v1/create", 200, 14.35)
	}
}

func BenchmarkFastFormatMetric(b *testing.B) {
	var out bytes.Buffer
	out.Grow(256)
	b.ReportAllocs()
	for i := 0; i < b.N; i++ {
		out.Reset()
		metrics.WriteMetricPooled(&out, "orders", "/api/v1/create", 200, 14.35)
	}
}
```

**Observed `benchstat` Delta:**
```text
name                old time/op    new time/op    delta
FormatMetric-8      452ns ± 2%     48.4ns ± 1%    -89.29%
name                old alloc/op   new alloc/op   delta
FormatMetric-8      128B ± 0%      0.00B ± 0%     -100.00%
name                old allocs/op  new allocs/op  delta
FormatMetric-8      6.00 ± 0%      0.00 ± 0%      -100.00%
```

### 15.4 The 5-Step Go Optimization Rulebook

1. **Measure first with `pprof` & `testing.B`:** Never optimize code that isn't in the top 5 of your CPU or `alloc_space` flame graph.
2. **Eliminate allocations before micro-optimizing CPU:** Reducing `allocs/op` from 6 to 0 also eliminates GC mark/sweep overhead across the entire process.
3. **Reuse buffers via `sync.Pool` or caller-owned `[]byte`:** Prefer `Append*` APIs (`strconv.AppendInt`, `time.Time.AppendFormat`, `encoding/hex.AppendEncode`).
4. **Preallocate slices & maps:** `make([]T, 0, n)` and `make(map[K]V, n)` prevent repeated growth copies.
5. **Re-verify with `go test -race` and `benchstat`:** Every optimization must preserve race-freedom and show statistically significant improvement.

---

## 16. Production Verification Runbook: End-to-End Commands

Run these exact checks before tagging any release:

```powershell
# 1. Static analysis & formatting check
gofmt -l .
go vet ./...

# 2. Full unit + httptest suite with Race Detector & atomic coverage
go test -race -count=1 -covermode=atomic -coverprofile=coverage.out ./...
go tool cover -func=coverage.out

# 3. Run fuzz target for 30s to verify no panics on malformed inputs
go test -fuzz=FuzzCalculateQuote -fuzztime=30s ./internal/pricing

# 4. Run microbenchmarks & inspect allocation counts
go test -bench=. -benchmem -count=5 -run=^$ ./internal/pricing > bench_new.txt
Get-Content bench_new.txt

# 5. Vulnerability scan against Go vulnerability database
govulncheck ./...

# 6. Build static stripped binary and verify zero dynamic library dependencies
$env:CGO_ENABLED="0"; $env:GOOS="linux"; $env:GOARCH="amd64"
go build -trimpath -ldflags="-s -w" -o dist/priceengine ./cmd/priceengine

# 7. Build multi-stage distroless container and verify image size (~15-20 MB)
docker build -t priceengine:v1.0.0 .
docker images priceengine:v1.0.0
```

### 16.1 Final Pre-Release Sign-Off Table

| Gate | Command | Pass Criteria |
| :--- | :--- | :--- |
| **Formatting** | `gofmt -l .` | Empty output (0 unformatted files) |
| **Static Vet** | `go vet ./...` | Exit code 0 |
| **Race-Free Tests** | `go test -race -count=1 ./...` | All tests pass, 0 `WARNING: DATA RACE` |
| **Fuzz Stability** | `go test -fuzz=... -fuzztime=30s` | 0 crashes / invariant failures |
| **Vuln Scan** | `govulncheck ./...` | 0 reachable vulnerabilities |
| **Container Size** | `docker images priceengine` | `< 25 MB` static non-root `distroless` / `scratch` |

### 16.2 Expected Verification Outputs & Troubleshooting

#### Sample `go test -race` Output
```text
=== RUN   TestCalculateQuote_TableDriven
=== RUN   TestCalculateQuote_TableDriven/gold_tier_discount
=== RUN   TestCalculateQuote_TableDriven/coupon_beats_tier
=== RUN   TestCalculateQuote_TableDriven/invalid_quantity
=== RUN   TestCalculateQuote_TableDriven/negative_unit_price
--- PASS: TestCalculateQuote_TableDriven (0.00s)
=== RUN   TestEngine_ConcurrentReadsAndRuleUpdates
--- PASS: TestEngine_ConcurrentReadsAndRuleUpdates (0.02s)
PASS
coverage: 91.4% of statements
ok      github.com/example/priceengine/internal/pricing    1.042s
```

#### Sample `govulncheck ./...` Output
```text
Scanning your code and 14 packages across 2 dependent modules for known vulnerabilities...

No vulnerabilities found.
```

#### Troubleshooting Quick Matrix

| Symptom | Likely Cause | Immediate Fix |
| :--- | :--- | :--- |
| `go test -race` fails on Windows with `gcc not found` | Race detector requires CGO (`gcc` / `mingw-w64`) | Install `mingw-w64` / MSYS2 or run `-race` in WSL2 / Linux CI |
| `go tool pprof` shows hex addresses instead of function names | Binary built with `-ldflags="-s -w"` (stripped symbols) | Build unstripped binary for staging profiling; keep symbols or upload debuginfo |
| `docker build` fails with `permission denied` at runtime | `distroless:nonroot` runs as UID `65532`, app wrote to `/` | Write temp files only to `/tmp` or mounted volume, or run read-only |
| `go.work` breaks CI Docker build | `go.work` references local paths outside `COPY . .` | Add `go.work` and `go.work.sum` to `.gitignore` and `.dockerignore` |
| Fuzz test runs forever | No `-fuzztime` flag specified | Always pass `-fuzztime=30s` or `-fuzztime=10000x` in CI |

### 16.3 Tagging Hot Paths with `pprof.Labels` (`pprof.Do`)

When debugging multi-tenant services in `pprof`, you can tag goroutines with custom key-value labels (like `tenant` or `route`) so flame graphs can be filtered by `tagfocus=route:/api/v1/quote`:

```go
package middleware

import (
	"context"
	"net/http"
	"runtime/pprof"
)

func PprofRouteTagMiddleware(routeName string, next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		labels := pprof.Labels("route", routeName, "method", r.Method)
		pprof.Do(r.Context(), labels, func(ctx context.Context) {
			next.ServeHTTP(w, r.WithContext(ctx))
		})
	})
}
```
Then filter in `go tool pprof`:
```powershell
go tool pprof -tagfocus="route:/api/v1/quote" -http=:8081 http://localhost:6060/debug/pprof/profile?seconds=20
```

---

| [🏠 Roadmap](00_README_golang_roadmap.md) | [🐹 Module 01: Basics & Stdlib](01_golang_basics_to_advanced_and_stdlib.md) | [🌐 Module 02: Web & gRPC](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) | [🖥️ Module 03: CLI & TUI](03_golang_cli_tools_cobra_viper_bubbletea.md) |
| :--- | :--- | :--- | :--- |

### 16.4 Runtime Tuning & `GODEBUG` Cheat Sheet

| Environment Variable | Example Value | Effect in Production |
| :--- | :--- | :--- |
| `GOMEMLIMIT` | `430MiB` | Soft memory limit; triggers GC earlier to prevent container `OOMKill` |
| `GOGC` | `100` (or `200`, `off`) | Heap growth % before next GC cycle (`off` relies purely on `GOMEMLIMIT`) |
| `GOMAXPROCS` | `2` | Caps OS threads executing Go code (match container CPU quota or use `automaxprocs`) |
| `GODEBUG=gctrace=1` | `gctrace=1` | Prints 1 summary line per GC cycle to `stderr` |
| `GODEBUG=schedtrace=1000` | `schedtrace=1000` | Prints GMP scheduler runqueue stats every 1000 ms |
| `GOTRACEBACK=all` | `all` (or `crash`) | Dumps all goroutine stacks on unhandled panic (default `single` only dumps panicking goroutine) |

### 16.5 Further Reading & Next Steps

- Review [Module 01: Basics to Advanced & Stdlib](01_golang_basics_to_advanced_and_stdlib.md) for GMP scheduler, escape analysis, and `sync.Pool` internals.
- Review [Module 02: Web Frameworks & gRPC](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) for `httptest` and `bufconn` service testing.
- Review [Module 03: CLI Tools & Interactive TUIs](03_golang_cli_tools_cobra_viper_bubbletea.md) for Cobra/Viper and `Bubble Tea` unit testing.
- Explore the companion [Golang Systems Architecture Master Guide](../systems-languages/golang_master_guide.md) and [Golang Technical Terms Master Guide](../systems-languages/golang_technical_terms_master_guide.md).

### 16.6 Summary of Production Best Practices

1. Keep `go test -race -count=1 ./...` mandatory in CI.
2. Benchmark hot paths with `b.ReportAllocs()` and `benchstat` before and after optimization.
3. Isolate `net/http/pprof` to `127.0.0.1:6060` and tag hot handlers with `pprof.Labels`.
4. Package static `CGO_ENABLED=0` binaries into `distroless:nonroot` or `scratch` with `GOMEMLIMIT` and `automaxprocs`.
