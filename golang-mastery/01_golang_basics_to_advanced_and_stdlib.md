| [🏠 Roadmap](00_README_golang_roadmap.md) | [🌐 Module 02: Web & gRPC](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) | [🖥️ Module 03: CLI & TUI](03_golang_cli_tools_cobra_viper_bubbletea.md) | [🧪 Module 04: Testing & Prod](04_golang_testing_profiling_and_production.md) |
| :--- | :--- | :--- | :--- |

# 🐹 Module 01: Golang Basics to Advanced, Runtime Internals & Standard Library

[![Go](https://img.shields.io/badge/Go-1.23%2B-00ADD8?style=for-the-badge&logo=go&logoColor=white)](https://go.dev/)
[![Internals](https://img.shields.io/badge/Internals-Slice%20%7C%20Hmap%20%7C%20Iface%20%7C%20GMP%20%7C%20GC-orange?style=for-the-badge)](https://go.dev/doc/)
[![Stdlib](https://img.shields.io/badge/Stdlib-context%20%7C%20sync%20%7C%20json%20%7C%20io%2Fos-green?style=for-the-badge)](https://pkg.go.dev/std)

> **Module Goal:** Take you from zero Go knowledge (or a Java/Spring Boot background) to principal-level mastery of Go's syntax, memory model, runtime internals, standard library, production failure modes, and concurrent systems design.

---

## 📑 Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers](#2-for-java-developers)
3. [Core Language & Type System Deep Dive](#3-core-language--type-system-deep-dive)
4. [Runtime & Memory Internals](#4-runtime--memory-internals)
5. [Standard Library Mastery (`context`, `sync`, `encoding/json`, `io`/`os`)](#5-standard-library-mastery-context-sync-encodingjson-ioos)
6. [War Room RCAs (6 Production Postmortems)](#6-war-room-rcas-6-production-postmortems)
7. [Real-Time Production Project: Concurrent Rate-Limited Log & Metric Aggregator](#7-real-time-production-project-concurrent-rate-limited-log--metric-aggregator)

---

## 1. Detailed Plain-English Explanation (Start Here!)

If you have never written a single line of Go, imagine building a modern, high-throughput shipping warehouse. In some languages (like Python or Ruby), workers are flexible and fast to hire, but they can only carry one box at a time through a narrow door. In other languages (like C or C++), workers can carry anything at supersonic speed, but if one worker drops a box on the wrong shelf, the whole building catches fire.

Go was designed at Google to give you **the safety and simplicity of a modern high-level language** with **the raw speed and small footprint of a compiled systems language**.

Here is every core Go building block explained in plain English:

### 1.1 Variables & Zero Values
A **variable** is a labeled box in memory. Unlike JavaScript or Python, every box in Go has a strict shape (its **type**): an `int` box only holds whole numbers, a `string` box only holds text, and a `bool` box only holds `true` or `false`.
- **Zero Values:** In many languages, an uninitialized variable holds `null` or garbage memory. In Go, **every variable starts with a safe, predictable zero value**: `0` for numbers, `""` for strings, `false` for booleans, and `nil` for pointers, slices, maps, channels, and interfaces. You never have to wonder what an uninitialized `int` contains.

### 1.2 Pointers (`*T` and `&x`)
Normally, when you pass a variable to a function in Go, Go **makes a photocopy** of it. If the function edits the photocopy, your original variable is untouched.
- A **pointer** (`*T`) is simply the **street address** of the original variable in memory, instead of a photocopy.
- `&x` means **"give me the address of `x`"**.
- `*p` means **"go to the address `p` and read/modify the actual value there"**.
- Unlike C/C++, Go pointers are **memory-safe**: there is no pointer arithmetic (`p + 1` is illegal), and the garbage collector automatically keeps memory alive as long as a pointer points to it.

### 1.3 Slices (`[]T`)
An **array** in Go (`[5]int`) has a fixed size baked into its type—you cannot grow it. Because fixed arrays are rigid, you almost always use a **slice** (`[]int`).
- Think of a slice as a **sliding window** looking onto an underlying array.
- It knows three things: where the window starts (`Pointer`), how many items are currently in use (`Len`), and how much room exists before it hits the wall (`Cap`).
- When you call `append(s, item)` and run out of room, Go automatically allocates a bigger backing array, copies the items over, and returns the updated window.

### 1.4 Maps (`map[K]V`)
A **map** is a fast **key-value dictionary** (like a phonebook: look up `"alice"` to get `555-0199`).
- Under the hood, Go uses a hash table so lookups take $O(1)$ average time.
- **Crucial rule:** Standard Go maps are **not safe for concurrent writes**. If two goroutines write to the same map at the same time without a lock, Go immediately crashes the entire program with a fatal error rather than letting silent data corruption happen.

### 1.5 Structs (`struct`)
Go does **not** have classes or inheritance. Instead, it has **structs**—plain bundles of named fields (like a `User` struct with `ID int64`, `Email string`, `Active bool`).
- You attach behavior to a struct by writing **methods** (functions with a receiver `(u User)` or `(u *User)`).
- Instead of inheritance (`Dog extends Animal`), Go uses **composition** (embedding an `Address` struct inside a `User` struct).

### 1.6 Interfaces (`interface`)
An **interface** is a contract of **what a type can do**, not what it is.
- In Go, interfaces are **implicit** (compile-time duck typing). You never write `implements Reader`. If your struct has a `Read(p []byte) (int, error)` method, it **automatically** satisfies `io.Reader`.
- This keeps packages decoupled: you can define an interface in the consumer package for a third-party struct without touching the third-party code.

### 1.7 Generics (`[T any]`)
Added in Go 1.18, **generics** let you write a single function or data structure (like `Filter[T any](items []T, fn func(T) bool) []T`) that works safely across `int`, `string`, or `User` without duplicating code or losing compile-time type safety.

### 1.8 Error Values (`error`)
Go does **not** have `try/catch` exceptions. Why? Because exceptions create invisible control-flow jumps—you never know which line might explode.
- In Go, errors are **ordinary return values**: `data, err := os.ReadFile("config.yaml")`.
- You handle them right where they happen:
  ```go
  if err != nil {
      return fmt.Errorf("loading config: %w", err)
  }
  ```
- This makes failure paths explicit, readable, and easy to wrap with context.

### 1.9 Goroutines (`go fn()`) & Channels (`chan T`)
- A **goroutine** is an ultra-lightweight concurrent task managed by Go's runtime, starting at just **2 KB of stack memory** (compared to ~1 MB for a traditional OS thread). You can launch 100,000 goroutines on a laptop without breaking a sweat.
- A **channel** (`chan T`) is a typed, thread-safe **conveyor belt** connecting goroutines. One goroutine sends a value (`ch <- val`), and another receives it (`val := <-ch`).
- Go's famous proverb summarizes this philosophy:
  > *"Do not communicate by sharing memory; instead, share memory by communicating."*

---

## 2. For Java Developers

If you are coming from **Java (8/17/21), Spring Boot, Maven/Gradle, and the JVM**, Go will feel both liberatingly simple and occasionally counter-intuitive.

### 2.1 Complete Java $\to$ Go Translation Table

| Concept | Java / JVM | Go | Key Difference / Gotcha |
| :--- | :--- | :--- | :--- |
| **Compilation & Runtime** | `javac` $\to$ `.class` bytecode $\to$ JVM (JIT) | `go build` $\to$ single native static binary | No JVM warmup; ~10–25 MB binary; instant cold start (~5 ms). |
| **Build & Dependencies** | `pom.xml` (Maven) / `build.gradle` (Gradle) | `go.mod` & `go.sum` | Built into the `go` toolchain (`go mod tidy`, `go get`). |
| **Package & Visibility** | `public`, `protected`, `private`, package-private | **Capitalized = Exported (`Public`)**, lowercase = package-private | No `public`/`private` keywords! `User.Name` is exported; `user.age` is unexported. |
| **Variables & Constants** | `final var x = 10;` | `x := 10`, `const MaxRetries = 3` | `:=` only works inside functions; package-level requires `var`. |
| **Null Safety** | `null` for all objects, `NullPointerException` | `nil` only for pointers, slices, maps, funcs, chans, interfaces | Value types (`int`, `struct`, `string`) **cannot** be `nil`. |
| **Collections** | `ArrayList<T>`, `HashMap<K,V>`, `HashSet<T>` | `[]T` (slice), `map[K]V`, `map[T]struct{}` (set) | No built-in `Set`; `struct{}` takes 0 bytes! |
| **OOP & Inheritance** | `class Dog extends Animal implements Pet` | `struct` embedding + implicit `interface` | **No inheritance, no `super`, no constructors** (use `NewFoo()` factory funcs). |
| **Generics** | Type erasure (`List<String>` $\to$ `List`) | Reified / GC-shape stenciling (`[]T`) | No covariance (`[]Dog` is NOT `[]Animal`); constraints use interfaces. |
| **Exceptions** | `try / catch / finally`, `throws IOException` | `(T, error)` return values + `defer` | `defer` replaces `finally` (and `try-with-resources`); runs LIFO on function return. |
| **Concurrency** | `Thread`, Virtual Threads (Loom), `ExecutorService` | Goroutines (`go fn()`), GMP Scheduler | Go has had M:N green threads since 2009; `GOMAXPROCS` controls OS cores. |
| **Synchronization** | `synchronized`, `ReentrantLock`, `BlockingQueue` | `sync.Mutex`, `sync.RWMutex`, `chan T`, `select` | **`sync.Mutex` is NOT reentrant!** |
| **Thread-Safe Map** | `ConcurrentHashMap<K,V>` | `sync.Map` or `map[K]V` + `sync.RWMutex` | Standard `map` panics/fatals on concurrent write. |
| **GC** | G1GC / ZGC (generational, compacting) | Tri-color concurrent mark-sweep (non-compacting) | Tune with `GOGC` (default 100) and `GOMEMLIMIT` (Go 1.19+). |

### 2.2 The 6 Biggest Java Traps in Go

1. **`sync.Mutex` is NOT Reentrant:**
   In Java, `synchronized` and `ReentrantLock` let the same thread re-acquire a lock it already holds. In Go, if `MethodA()` calls `mu.Lock()` and then calls `MethodB()` which also calls `mu.Lock()`, **your goroutine deadlocks permanently**.
2. **Typed `nil` Interface != `nil`:**
   In Java, `MyInterface x = (MyImpl) null; x == null` is `true`. In Go, an interface holds `(type, value)`. If you assign a `(*MyError)(nil)` pointer to an `error` interface, the interface has `type = *MyError` and `value = nil`, so **`err == nil` is `false`!** Always return literal `nil` for errors.
3. **Slice Aliasing (`append` Mutating the Caller's Slice):**
   Passing a `[]int` to a function passes a copy of the 24-byte slice header, **not** a copy of the backing array. Modifying `s[0] = 99` mutates the caller's slice! Even `append` can overwrite unused capacity in the caller's backing array unless you use full-slice expressions `s[:len(s):len(s)]` or `slices.Clone(s)`.
4. **Loop Variable Capture (Pre-Go 1.22 vs Go 1.22+):**
   Before Go 1.22, `for _, v := range items { go func() { use(v) }() }` captured the single loop variable `v`, causing every goroutine to see the last item. **Go 1.22 fixed this** by giving each iteration its own variable, but you will still see `v := v` in older codebases.
5. **No Implicit Numeric Widening:**
   In Java, `int a = 5; long b = a;` compiles. In Go, `var a int = 5; var b int64 = a` is a **compile error**. You must explicitly convert: `int64(a)`.
6. **`defer` Runs at Function Exit, Not Block Exit:**
   In Java, `try (var f = ...) {}` closes `f` at the end of the `try` block. In Go, `defer f.Close()` inside a `for` loop **does not run until the entire function returns**—leaking file descriptors until the loop finishes! Wrap loop bodies in a helper function.

---

## 3. Core Language & Type System Deep Dive

### 3.1 Variables, Constants, `iota`, and Zero Values

```go
package main

import "fmt"

// Package-level constants can be untyped until assigned to a typed variable.
const (
	DefaultTimeoutSeconds = 30
	AppName               = "order-engine"
)

// iota auto-increments starting at 0 within a const block.
// Useful for bitmasks and enum-like constants.
type Permission uint8

const (
	PermRead    Permission = 1 << iota // 1 (001)
	PermWrite                          // 2 (010)
	PermExecute                        // 4 (100)
)

func main() {
	// Zero values: safe defaults without initialization
	var count int       // 0
	var label string    // ""
	var active bool     // false
	var ptr *int        // nil

	// Short variable declaration (only inside functions)
	name := "Go 1.23"

	fmt.Printf("count=%d label=%q active=%v ptr=%v name=%s\n",
		count, label, active, ptr, name)
	fmt.Printf("perms: R=%d W=%d X=%d\n", PermRead, PermWrite, PermExecute)
}
```

### 3.2 Pointers & Value Semantics

Go is strictly **pass-by-value**. Even when you pass a pointer `*User`, Go copies the 8-byte memory address by value.

```go
type Account struct {
	ID      string
	Balance int64
}

// Value receiver: operates on a COPY of Account. Cannot mutate caller's Balance.
func (a Account) Display() string {
	return fmt.Sprintf("Account(%s): $%d", a.ID, a.Balance)
}

// Pointer receiver: operates on the ORIGINAL Account via its memory address.
func (a *Account) Deposit(cents int64) {
	a.Balance += cents
}
```

**Rule of Thumb for Value vs Pointer Receivers:**
1. If **any** method needs to mutate the receiver, use a **pointer receiver** (`*T`) for **all** methods on `T` (consistency).
2. If the struct is large (> 64 bytes) or contains a `sync.Mutex` (which must NEVER be copied), always use a pointer receiver (`*T`).
3. For small, immutable value types (like `time.Time` or a 2D `Point`), use value receivers (`T`).

### 3.3 Strings, Runes, and UTF-8

In Go, a `string` is an **immutable slice of raw bytes** (usually UTF-8 encoded), **not** a sequence of UTF-16 characters like Java's `String`.
- `len(s)` returns the **byte count**, not the character (rune) count!
- A `rune` is an alias for `int32` representing a Unicode code point.
- Iterating with `for i := 0; i < len(s); i++` walks **bytes**.
- Iterating with `for idx, r := range s` decodes **UTF-8 runes**.

```go
s := "Go🚀"
fmt.Println(len(s))                    // 6 bytes ('G'=1, 'o'=1, '🚀'=4)
fmt.Println(utf8.RuneCountInString(s)) // 3 runes
```

### 3.4 Struct Composition & Implicit Interfaces

Go replaces class inheritance with **struct embedding**. Methods on an embedded struct are "promoted" to the outer struct.

```go
type Logger struct {
	Prefix string
}

func (l Logger) Log(msg string) {
	fmt.Printf("[%s] %s\n", l.Prefix, msg)
}

// Service embeds Logger (composition, NOT inheritance).
type Service struct {
	Logger // Embedded field: Service gains .Log() automatically
	Name   string
}

// Notifier is an implicit interface. Any type with Notify(string) error satisfies it.
type Notifier interface {
	Notify(message string) error
}
```

### 3.5 Generics (Go 1.18+)

Generics use **type parameter lists** `[T Constraint]` and `~T` (tilde) to match underlying types.

```go
package main

import (
	"cmp"
	"fmt"
)

// Number matches any type whose UNDERLYING type is int64 or float64
// (e.g., type UserID int64 also satisfies ~int64).
type Number interface {
	~int64 | ~float64
}

func Sum[T Number](vals []T) T {
	var total T
	for _, v := range vals {
		total += v
	}
	return total
}

// Generic MapKeys using the built-in comparable constraint.
func MapKeys[K comparable, V any](m map[K]V) []K {
	keys := make([]K, 0, len(m))
	for k := range m {
		keys = append(keys, k)
	}
	return keys
}

// cmp.Ordered (Go 1.21+) covers all ordered types (<, <=, >, >=).
func Max[T cmp.Ordered](a, b T) T {
	if a > b {
		return a
	}
	return b
}

func main() {
	type Score float64
	fmt.Println(Sum([]Score{10.5, 20.5})) // 31
	fmt.Println(Max("apple", "zebra"))    // zebra
}
```

---

## 4. Runtime & Memory Internals

Understanding how Go lays out memory and schedules work is what separates someone who writes Go syntax from someone who debugs production outages.

### 4.1 `slice` Header Internals (`Data`, `Len`, `Cap`)

A slice is a **24-byte header struct** (on 64-bit systems) defined in `runtime/slice.go`:

```mermaid
flowchart LR
    subgraph Header["Slice Header (24 bytes on stack)"]
        direction TB
        Data["Data (*T)"]
        Len["Len (int = 4)"]
        Cap["Cap (int = 6)"]
    end

    subgraph Backing["Backing Array (heap or stack) — Len: 4, Cap: 6"]
        direction LR
        E0["0"] --- E1["1"] --- E2["2"] --- E3["3"] --- E4["_"] --- E5["_"]
    end

    Data --> E0

    classDef header fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef used fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    classDef cap fill:#0f172a,stroke:#64748b,stroke-dasharray:4 4,color:#94a3b8
    class Data,Len,Cap header
    class E0,E1,E2,E3 used
    class E4,E5 cap
```

**How `append` Grows Capacity (Go 1.18+):**
- Before Go 1.18: doubled capacity (`2x`) until 1024 elements, then grew by `1.25x`.
- Go 1.18+: doubles (`2x`) for small slices `< 256` elements, then transitions smoothly via `newcap += (newcap + 3*256) / 4` (gradually tapering from `2x` down toward `1.25x`).
- **Preallocation Rule:** Always use `make([]T, 0, expectedCap)` when you know the approximate size! It eliminates repeated allocations and `memmove` copies.

**Full-Slice Expression (`s[low:high:max]`):**
Sets `Len = high - low` and `Cap = max - low`. Use `s[0:4:4]` before returning a subslice if you want `append` on the subslice to allocate a fresh array instead of overwriting the parent's elements!

**Memory Leak Trap:**
If you read a 100 MB file into `buf []byte` and keep `header := buf[:64]`, the **entire 100 MB backing array stays pinned in memory** because `header.Data` points to it! Fix:
```go
header := make([]byte, 64)
copy(header, buf[:64]) // buf can now be garbage collected!
```

### 4.2 `map` Internals (`hmap` & `bmap`)

A Go `map` variable is a **pointer** (`*runtime.hmap`) to a heap-allocated `hmap` header:

```mermaid
flowchart LR
    subgraph Hmap["hmap (Header)"]
        direction TB
        Count["count (len)"]
        B["B (log2 buckets)"]
        Hash0["hash0 (seed)"]
        Buckets["buckets (*bmap)"]
        OldBuckets["oldbuckets (*bmap)\n(non-nil during resize)"]
    end

    subgraph Bmap["bmap (Bucket — up to 8 K/V pairs)"]
        direction TB
        Tophash["tophash [8]uint8\n(top 8 bits of each hash)"]
        Keys["keys [8]KeyType\n(all 8 keys packed first)"]
        Values["values [8]ValType\n(all 8 values packed next)"]
        Overflow["overflow (*bmap)\n(linked list if >8 items)"]
    end

    B -->|allocates| BucketCount["2^B buckets"]
    Buckets --> Bmap
    Overflow -.->|chains| NextBmap["overflow bmap"]

    classDef header fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef bucket fill:#0f172a,stroke:#8b5cf6,stroke-width:2px,color:#f8fafc
    classDef meta fill:#1e293b,stroke:#64748b,stroke-dasharray:4 4,color:#cbd5e1
    class Count,B,Hash0,Buckets,OldBuckets header
    class Tophash,Keys,Values,Overflow bucket
    class BucketCount,NextBmap meta
```

**Why is `bmap` laid out as `keys[8]` then `values[8]` instead of `kv[8]`?**
Padding! For `map[int64]bool`, packing all `int64` keys together and all `bool` values together avoids 7 bytes of alignment padding per entry.

**Key Map Behaviors Explained by Internals:**
1. **Load Factor 6.5:** When average items per bucket exceeds `6.5` (or too many overflow buckets exist), Go allocates a `2x` larger bucket array and **evacuates incrementally** (1–2 buckets per write/delete) to avoid latency spikes.
2. **Randomized Iteration Order:** Go intentionally picks a random starting bucket and random offset on every `for k, v := range m` so developers never depend on insertion order.
3. **Never Addressable (`&m[k]` is illegal):** Because bucket evacuation moves keys/values to new memory addresses, taking the address of a map value is forbidden.
4. **Concurrent Write = Fatal Crash (not a recoverable `panic`!):** `hmap.flags` tracks active writers; concurrent writes trigger `throw("concurrent map read and map write")`, which kills the process immediately.

### 4.3 `interface` Internals (`iface` vs `eface`)

Every interface value in Go is a **two-word (16-byte) fat pointer**:

```mermaid
flowchart TD
    subgraph Eface["Empty Interface: any / interface{} (eface)"]
        direction LR
        EType["_type (*_type)"]
        EData["data (unsafe.Pointer)"]
    end

    subgraph Iface["Non-Empty Interface: io.Reader (iface)"]
        direction LR
        ITab["tab (*itab)"]
        IData["data (unsafe.Pointer)"]
    end

    ITab --> ItabStruct["itab: { inter *interfacetype, _type *_type, hash uint32, fun [1]uintptr }\n(caches vtable of method pointers for concrete type)"]

    classDef eface fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef iface fill:#1e293b,stroke:#10b981,stroke-width:2px,color:#f8fafc
    classDef itab fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    class EType,EData eface
    class ITab,IData iface
    class ItabStruct itab
```

**Why Typed-`nil` != `nil`:**
`err == nil` checks whether **both words** (`tab`/`_type` AND `data`) are zero.
If you return a `var p *MyError = nil` as `error`, then `iface.tab` points to `*MyError`'s `itab` (non-zero!) while `iface.data` is `nil`. Therefore `err != nil` evaluates to **`true`**!

### 4.4 Escape Analysis (`go build -gcflags="-m"`)

Go's compiler decides at compile time whether each variable lives on the **Goroutine Stack** (fast, zero GC overhead, freed automatically on function return) or escapes to the **Heap** (managed by GC).

```go
func createUserStack() User {
	u := User{Name: "Alice"} // Stays on stack! Copied on return.
	return u
}

func createUserHeap() *User {
	u := User{Name: "Bob"} // Escapes to heap! Caller receives pointer after stack frame pops.
	return &u
}
```

Inspect escape analysis yourself:
```powershell
go build -gcflags="-m" ./...
```
**Common causes of heap escapes:**
1. Returning a pointer `&x` to a local variable.
2. Passing a concrete value into an `interface{}` / `any` (e.g., `fmt.Println(x)` often boxes `x` onto the heap).
3. Slices whose size is unknown at compile time (`make([]byte, n)`).
4. Closures capturing and mutating local variables.

### 4.5 The GMP Scheduler

Go multiplexes millions of **G**oroutines onto a small number of OS threads (**M**achines) using logical **P**rocessors (`GOMAXPROCS`, defaulting to CPU core count):

```mermaid
flowchart TD
    GRQ["Global Run Queue (GRQ): [G] [G] [G]"]

    subgraph P0["P0 (Logical Processor)"]
        LRQ0["LRQ (lock-free, up to 256 Gs): [G1] [G2]"]
    end

    subgraph P1["P1 (Logical Processor)"]
        LRQ1["LRQ (lock-free, up to 256 Gs): [G4] [G5]"]
    end

    M0["M0 (OS Thread)"]
    M1["M1 (OS Thread)"]

    GRQ --> P0
    GRQ --> P1
    P0 <-->|"Work Stealing (steals half)"| P1
    P0 --- M0
    P1 --- M1

    classDef grq fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef proc fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef thread fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    class GRQ grq
    class LRQ0,LRQ1 proc
    class M0,M1 thread
```

**How GMP achieves massive throughput:**
1. **Work Stealing:** When `P1`'s Local Run Queue (LRQ) is empty, `M1` steals **half** of `P0`'s LRQ, or checks the Global Run Queue / Netpoller.
2. **Non-Blocking Network I/O (Netpoller):** When `G1` waits on a socket (`epoll`/`kqueue`/IOCP), `G1` is parked off `M0` into the Netpoller, and `M0` immediately runs `G2`—zero OS threads blocked!
3. **Blocking Syscalls:** When `G1` makes a blocking OS syscall (like `os.ReadFile`), `M0` detaches from `P0`. `P0` attaches to a spare/new `M2` so other goroutines keep running.
4. **`sysmon` & Asynchronous Preemption (Go 1.14+):** A background monitor (`sysmon`) detects any goroutine hogging a CPU for `> 10 ms` and sends an OS signal (`SIGURG` on Unix) to preempt it—even in tight `for {}` loops with no function calls.

### 4.6 Tri-Color Concurrent Mark-and-Sweep GC

Go's Garbage Collector is **concurrent, non-generational, non-compacting** and targets sub-millisecond Stop-The-World (STW) pauses:
1. **STW Mark Setup (<100 µs):** Enables the **Write Barrier** (records pointer mutations made by running goroutines during marking).
2. **Concurrent Marking:** Background GC workers color objects:
   - **White:** Unvisited (garbage candidates).
   - **Grey:** Visited, but children not yet scanned.
   - **Black:** Visited, all children scanned (live!).
3. **STW Mark Termination (<100 µs):** Disables write barrier and finalizes stats.
4. **Concurrent Sweeping:** Reclaims White objects lazily in the background.

**Production GC Tuning Knobs:**
- `GOGC` (default `100`): Triggers next GC when live heap grows by `100%` (doubles). Set `GOGC=200` to trade more RAM for fewer GC cycles.
- `GOMEMLIMIT` (Go 1.19+, e.g., `GOMEMLIMIT=1800MiB` in a 2 GiB container): Sets a soft memory ceiling. When heap approaches `GOMEMLIMIT`, Go runs GC more aggressively to prevent Kubernetes `OOMKill`—and you can even pair `GOGC=off` with `GOMEMLIMIT`!

---

## 5. Standard Library Mastery (`context`, `sync`, `encoding/json`, `io`/`os`)

Go's standard library is famously batteries-included. Production Go engineers rely heavily on four packages: `context`, `sync`, `encoding/json`, and `io`/`os`.

### 5.1 `context` — Cancellation, Deadlines & Request-Scoped Values

`context.Context` is the **first parameter** of almost every I/O-bound function in Go: `func FetchUser(ctx context.Context, id string) (User, error)`.

| Constructor | Purpose | Always `defer cancel()`? |
| :--- | :--- | :--- |
| `context.Background()` | Root context at `main()` or top-level server startup | N/A |
| `context.TODO()` | Placeholder when refactoring legacy code | N/A |
| `context.WithCancel(parent)` | Manual cancellation signal | **Yes** |
| `context.WithCancelCause(parent)` | Go 1.20+: attach a custom error reason (`context.Cause(ctx)`) | **Yes** |
| `context.WithTimeout(parent, d)` | Auto-cancels after duration `d` | **Yes** (frees timer immediately!) |
| `context.WithDeadline(parent, t)` | Auto-cancels at wall-clock time `t` | **Yes** |
| `context.WithValue(parent, k, v)` | Request-scoped metadata (trace ID, auth claims) | N/A (use unexported key type!) |

```go
package main

import (
	"context"
	"errors"
	"fmt"
	"time"
)

type ctxKey string

const traceIDKey ctxKey = "trace_id"

var ErrUpstreamSlow = errors.New("upstream service too slow")

func callDownstream(ctx context.Context) error {
	traceID, _ := ctx.Value(traceIDKey).(string)
	select {
	case <-time.After(500 * time.Millisecond):
		fmt.Printf("[%s] downstream completed\n", traceID)
		return nil
	case <-ctx.Done():
		// context.Cause(ctx) returns the custom cause if WithCancelCause/WithTimeoutCause was used.
		return fmt.Errorf("[%s] aborted: %w (cause: %v)", traceID, ctx.Err(), context.Cause(ctx))
	}
}

func main() {
	root := context.WithValue(context.Background(), traceIDKey, "req-9f2a")
	ctx, cancel := context.WithTimeoutCause(root, 100*time.Millisecond, ErrUpstreamSlow)
	defer cancel() // Always defer cancel to avoid leaking timer goroutines!

	if err := callDownstream(ctx); err != nil {
		fmt.Println("error:", err)
	}
}
```

**`context` Golden Rules:**
1. Never store `context.Context` inside a struct; pass it explicitly as the first argument.
2. Never pass `nil` as a `context.Context`; use `context.TODO()` if unsure.
3. Never put optional function parameters or database connections in `context.WithValue`; reserve it for cross-cutting request-scoped metadata (trace IDs, user IDs).
4. Always use an **unexported struct/type** for `WithValue` keys (`type ctxKey struct{}`) so third-party packages cannot collide with your key.

### 5.2 `sync`, `sync/atomic`, and `errgroup`

| Primitive | When to Use | Gotcha |
| :--- | :--- | :--- |
| `sync.Mutex` | Exclusive lock protecting shared state | **Non-reentrant**; never copy after first use |
| `sync.RWMutex` | Many concurrent readers, rare writers | Writers can starve if readers continuously overlap |
| `sync.WaitGroup` | Wait for `N` goroutines to finish | Call `wg.Add(1)` **before** `go func()`, never inside it! |
| `sync.Once` / `sync.OnceValue` | Thread-safe lazy singleton initialization | Go 1.21+ `sync.OnceValue(fn)` returns cached result cleanly |
| `sync.Pool` | Reuse temporary heap allocations (e.g., `bytes.Buffer`) | Objects may be cleared at any GC cycle; never store stateful connections |
| `sync.Map` | Concurrent map optimized for write-once / read-many or disjoint keys | Type-unsafe (`any`); for general workloads `map + RWMutex` is faster |
| `atomic.Int64` / `atomic.Pointer[T]` | Lock-free counters, flags, hot-reloaded configs | Go 1.19+ typed atomics prevent alignment bugs |
| `golang.org/x/sync/errgroup` | Run parallel tasks, collect first error, auto-cancel `ctx` | `g.SetLimit(n)` caps concurrency cleanly |

```go
package main

import (
	"bytes"
	"fmt"
	"sync"
	"sync/atomic"
)

var bufPool = sync.Pool{
	New: func() any {
		return new(bytes.Buffer)
	},
}

type Metrics struct {
	mu       sync.RWMutex
	counters map[string]int64
	total    atomic.Int64
}

func NewMetrics() *Metrics {
	return &Metrics{counters: make(map[string]int64)}
}

func (m *Metrics) Inc(name string) {
	m.total.Add(1)
	m.mu.Lock()
	m.counters[name]++
	m.mu.Unlock()
}

func (m *Metrics) Snapshot() (int64, map[string]int64) {
	m.mu.RLock()
	defer m.mu.RUnlock()
	cp := make(map[string]int64, len(m.counters))
	for k, v := range m.counters {
		cp[k] = v
	}
	return m.total.Load(), cp
}

func formatLine(msg string) string {
	buf := bufPool.Get().(*bytes.Buffer)
	buf.Reset() // CRITICAL: always reset before reuse!
	defer bufPool.Put(buf)

	buf.WriteString("LOG: ")
	buf.WriteString(msg)
	return buf.String()
}

func main() {
	m := NewMetrics()
	var wg sync.WaitGroup
	for i := 0; i < 10; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			m.Inc("requests")
		}()
	}
	wg.Wait()
	total, snap := m.Snapshot()
	fmt.Println(formatLine(fmt.Sprintf("total=%d map=%v", total, snap)))
}
```

### 5.3 `encoding/json` — Struct Tags, Streaming & Zero-Copy Tricks

`encoding/json` uses reflection, so understanding its edge cases saves both bugs and CPU:

```go
package main

import (
	"bytes"
	"encoding/json"
	"fmt"
	"strings"
	"time"
)

type Event struct {
	ID        string          `json:"id"`
	Type      string          `json:"type"`
	UserAgent string          `json:"user_agent,omitempty"` // omitted if ""
	Secret    string          `json:"-"`                    // never serialized/deserialized
	Payload   json.RawMessage `json:"payload"`              // defer parsing until Type is known!
	CreatedAt time.Time       `json:"created_at"`
}

func main() {
	raw := `{"id":"e1","type":"order.created","Secret":"leak","payload":{"amount":4200},"created_at":"2026-01-15T10:00:00Z"}`

	// Strict decoding: reject unknown fields instead of silently ignoring them
	dec := json.NewDecoder(strings.NewReader(raw))
	dec.DisallowUnknownFields()

	var ev Event
	// Note: "Secret" has tag json:"-", so DisallowUnknownFields() rejects it!
	if err := dec.Decode(&ev); err != nil {
		fmt.Println("strict decode rejected:", err)
	}

	// Standard Unmarshal ignores unknown fields
	_ = json.Unmarshal([]byte(raw), &ev)
	fmt.Printf("event=%s rawPayload=%s\n", ev.Type, string(ev.Payload))

	// Streaming Encoder avoids allocating an intermediate []byte
	var out bytes.Buffer
	enc := json.NewEncoder(&out)
	enc.SetEscapeHTML(false) // prevents &, <, > from becoming \u0026 etc.
	_ = enc.Encode(ev)
	fmt.Print("encoded:", out.String())
}
```

**Important `encoding/json` Gotchas:**
1. **`omitempty` on structs:** `omitempty` does **not** omit a nested zero-value struct unless it is a pointer (`*Address`) or (in Go 1.24+) you use `omitzero`.
2. **Numbers into `any` (`map[string]any`):** By default, JSON numbers decode as `float64`, which **loses precision** for 64-bit snowflake IDs (`> 2^53`). Call `dec.UseNumber()` to decode them as `json.Number`!
3. **`json.NewEncoder.Encode` appends a trailing `\n`**, whereas `json.Marshal` does not.

### 5.4 `io` and `os` — Composable Streaming Interfaces

`io.Reader` and `io.Writer` are the two most influential interfaces in Go:
```go
type Reader interface { Read(p []byte) (n int, err error) }
type Writer interface { Write(p []byte) (n int, err error) }
```
Because `os.File`, `net.Conn`, `bytes.Buffer`, `gzip.Writer`, `sha256.New()`, and `http.Response.Body` all implement `io.Reader` or `io.Writer`, you can snap them together like LEGO bricks:

```go
package main

import (
	"bufio"
	"crypto/sha256"
	"fmt"
	"io"
	"os"
	"strings"
)

func streamAndHash(r io.Reader, dstPath string) (string, int64, error) {
	f, err := os.OpenFile(dstPath, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, 0o600)
	if err != nil {
		return "", 0, fmt.Errorf("open dst: %w", err)
	}
	defer f.Close()

	hasher := sha256.New()
	bw := bufio.NewWriterSize(f, 64*1024) // 64 KB buffered writes

	// io.MultiWriter writes simultaneously to both the buffered file and the SHA-256 hasher!
	mw := io.MultiWriter(bw, hasher)

	written, err := io.Copy(mw, r)
	if err != nil {
		return "", 0, fmt.Errorf("copy: %w", err)
	}
	if err := bw.Flush(); err != nil {
		return "", 0, fmt.Errorf("flush: %w", err)
	}
	return fmt.Sprintf("%x", hasher.Sum(nil)), written, nil
}

func main() {
	sum, n, err := streamAndHash(strings.NewReader("production-payload\n"), "out.tmp")
	if err != nil {
		panic(err)
	}
	_ = os.Remove("out.tmp")
	fmt.Printf("wrote=%d bytes sha256=%s\n", n, sum[:16])
}
```

---

## 6. War Room RCAs (6 Production Postmortems)

Each Root Cause Analysis (RCA) below is modeled after real-world Go production incidents.

### RCA-1: Goroutine Leak & OOM from Unbuffered Channel + Missing `context` Timeout
- **Symptom:** Service RSS memory climbed steadily by ~40 MB/hour until Kubernetes `OOMKilled` the pod every 18 hours. `runtime.NumGoroutine()` showed 140,000+ parked goroutines.
- **Root Cause:** An HTTP handler spawned a background goroutine to query a slow downstream cache and send the result on an **unbuffered** channel `ch := make(chan Result)`. When the client disconnected or the handler timed out early via `select`, the handler returned—leaving nobody reading from `ch`. The background goroutine blocked **forever** on `ch <- res`, retaining its stack and closure variables.
- **Fix:**
  1. Make one-shot result channels **buffered with capacity 1** (`make(chan Result, 1)`) so the sender never blocks if the receiver leaves early.
  2. Propagate `ctx` into the downstream call and select on `<-ctx.Done()`.
  ```go
  ch := make(chan Result, 1) // Buffered 1: prevents goroutine leak on early return
  go func() {
      res, err := fetchWithCtx(ctx)
      select {
      case ch <- Result{Val: res, Err: err}:
      case <-ctx.Done():
      }
  }()
  ```

### RCA-2: `fatal error: concurrent map read and map write` Under Burst Traffic
- **Symptom:** Payment webhook service crashed with exit code 2 (`fatal error: concurrent map read and map write`) during a flash sale; `recover()` could not catch it.
- **Root Cause:** A package-level `featureFlags := map[string]bool{}` was read by every HTTP handler goroutine while a background ticker goroutine refreshed it every 60 seconds by mutating the same map in place.
- **Fix:** Replaced in-place mutation with **copy-on-write + `atomic.Pointer`**:
  ```go
  var flagStore atomic.Pointer[map[string]bool]

  func refreshFlags(next map[string]bool) {
      flagStore.Store(&next) // Atomic swap; readers are 100% lock-free!
  }

  func isEnabled(key string) bool {
      m := flagStore.Load()
      if m == nil {
          return false
      }
      return (*m)[key]
  }
  ```

### RCA-3: Typed-`nil` Interface Trap Returning `err != nil` on Success Path
- **Symptom:** Health-check endpoint returned `500 Internal Server Error` with body `"error: <nil>"` on 100% of requests after a refactor.
- **Root Cause:** A helper returned `*AppError` (`var appErr *AppError = nil`) and the caller returned `return appErr` from a function with signature `func check() error`. Because `error` is an `iface`, `tab = *AppError` and `data = nil` made `err != nil` evaluate to **`true`**.
- **Fix:** Always declare and return the `error` interface type directly, and return literal `nil` on success:
  ```go
  func validate() error {
      if ok {
          return nil // NEVER return a typed nil pointer as error!
      }
      return &AppError{Code: 400}
  }
  ```

### RCA-4: Sub-slicing a 50 MB Response Body Pinning Entire Backing Array in Heap
- **Symptom:** A microservice parsing large webhook payloads consumed 4 GB RAM despite holding only 5,000 tiny 100-byte strings in an in-memory LRU cache.
- **Root Cause:** The parser read each 50 MB JSON body into `raw []byte`, sliced out a 100-byte token `token := string(raw[120:220])` or `sub := raw[120:220]`, and cached `sub`. In Go, `sub` shares the exact same backing array pointer (`Data`) as `raw`, keeping all 50 MB alive per cached item!
- **Fix:** Use `bytes.Clone(raw[120:220])` (Go 1.20+) or `strings.Clone(...)` to allocate a tiny independent copy, allowing the 50 MB buffer to be GC'd immediately.

### RCA-5: `sync.Mutex` Copied by Value + Reentrant Deadlock in Nested Callback
- **Symptom:** Background job worker froze at 0% CPU after ~10 minutes; `SIGQUIT` stack dump showed goroutines stuck in `sync.(*Mutex).Lock`.
- **Root Cause:** Two bugs combined: (1) A `Cache` struct containing `mu sync.Mutex` was passed by value to a helper, copying the locked mutex state. (2) `Cache.GetOrCompute` acquired `mu.Lock()`, then invoked a user callback that called `Cache.Get()`, which called `mu.Lock()` again on the same goroutine (non-reentrant deadlock).
- **Fix:**
  1. Always pass structs containing `sync.Mutex` by pointer (`*Cache`) and run `go vet` (which flags copied locks!).
  2. Never hold a mutex while invoking external callbacks; unlock before calling the callback or separate `getLocked()` (assumes lock held) from `Get()` (acquires lock).

### RCA-6: GC Thrashing & Latency Spikes Fixed with `GOMEMLIMIT` and `sync.Pool`
- **Symptom:** P99 API latency spiked from 12 ms to 480 ms under load; `pprof` showed 38% of CPU time spent in `runtime.gcBgMarkWorker`.
- **Root Cause:** Every request allocated a fresh 128 KB `bytes.Buffer` for JSON serialization, triggering GC cycles every ~150 ms in a 512 MiB container.
- **Fix:**
  1. Pooled serialization buffers using `sync.Pool` (cutting heap allocations by 82%).
  2. Set `GOMEMLIMIT=420MiB` and `GOGC=200` in the container environment, reducing GC frequency by 3x while staying safely below the 512 MiB cgroup limit.

---

## 7. Real-Time Production Project: Concurrent Rate-Limited Log & Metric Aggregator

Let's combine everything from this module—**pointers, slices, maps, generics, `context`, `sync`, `sync.Pool`, `encoding/json`, `io`, `os`, and `slog`**—into a complete, production-grade **Concurrent Rate-Limited Log & Metric Aggregator** (`logagg`).

### 7.1 Architecture & Data Flow

```mermaid
 flowchart LR
    Producers["Producers / Stdin / File"] -->|"JSONL events"| Limiter["TokenBucket Rate Limiter\n(drops/throttles bursts)"]
    Limiter -->|"bounded channel (cap 1024)"| Workers["Worker Pool (N=8): Parse & Validate\n(sync.Pool buffer reuse + context.Context)"]
    Workers --> Aggregator["ShardedAggregator (16 FNV-1a shards, RWMutex)\n(minimizes mutex contention)"]
    Aggregator -->|"periodic flush + graceful shutdown drain"| Sink["Buffered JSONL Sink\n(bufio.Writer + os.OpenFile + rotation-ready)"]

    classDef source fill:#1e293b,stroke:#94a3b8,stroke-width:2px,color:#f8fafc
    classDef limiter fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef worker fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef agg fill:#1e293b,stroke:#8b5cf6,stroke-width:2px,color:#f8fafc
    classDef sink fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    class Producers source
    class Limiter limiter
    class Workers worker
    class Aggregator agg
    class Sink sink
```

### 7.2 Project Layout

```text
logagg/
├── go.mod
├── cmd/
│   └── aggregator/
│       └── main.go
└── internal/
    ├── aggregator/
    │   └── sharded_store.go
    ├── config/
    │   └── config.go
    ├── limiter/
    │   └── token_bucket.go
    ├── model/
    │   └── event.go
    ├── pipeline/
    │   └── worker_pool.go
    └── sink/
        └── jsonl_writer.go
```

### 7.3 `go.mod`

```go
module github.com/example/logagg

go 1.23.0
```

### 7.4 `internal/model/event.go` — Struct Alignment, Tags & Validation

Notice how fields are ordered from largest alignment (8-byte pointers/ints/time) to smallest to minimize struct padding!

```go
package model

import (
	"encoding/json"
	"errors"
	"fmt"
	"time"
)

// Level represents log severity.
type Level string

const (
	LevelDebug Level = "DEBUG"
	LevelInfo  Level = "INFO"
	LevelWarn  Level = "WARN"
	LevelError Level = "ERROR"
)

var (
	ErrEmptyService = errors.New("service name is required")
	ErrInvalidLevel = errors.New("invalid log level")
	ErrNegativeLat  = errors.New("latency_ms cannot be negative")
)

// LogEvent represents a single structured log + latency metric event.
// Fields are ordered to minimize memory padding on 64-bit architectures.
type LogEvent struct {
	Timestamp time.Time       `json:"ts"`
	Tags      map[string]any  `json:"tags,omitempty"`
	RawBody   json.RawMessage `json:"body,omitempty"`
	Service   string          `json:"service"`
	Route     string          `json:"route"`
	Level     Level           `json:"level"`
	TraceID   string          `json:"trace_id,omitempty"`
	LatencyMs float64         `json:"latency_ms"`
	Status    int             `json:"status"`
}

// Validate checks domain invariants and returns joined errors if multiple fail.
func (e *LogEvent) Validate() error {
	var errs []error
	if e.Service == "" {
		errs = append(errs, ErrEmptyService)
	}
	switch e.Level {
	case LevelDebug, LevelInfo, LevelWarn, LevelError:
	default:
		errs = append(errs, fmt.Errorf("%w: %q", ErrInvalidLevel, e.Level))
	}
	if e.LatencyMs < 0 {
		errs = append(errs, ErrNegativeLat)
	}
	if e.Timestamp.IsZero() {
		e.Timestamp = time.Now().UTC()
	}
	return errors.Join(errs...)
}

// ServiceSummary holds aggregated metrics for a single service + route pair.
type ServiceSummary struct {
	Service      string  `json:"service"`
	Route        string  `json:"route"`
	TotalCount   int64   `json:"total_count"`
	ErrorCount   int64   `json:"error_count"`
	AvgLatencyMs float64 `json:"avg_latency_ms"`
	MaxLatencyMs float64 `json:"max_latency_ms"`
}
```

### 7.5 `internal/config/config.go` — Functional Options Pattern

```go
package config

import "time"

// Config controls the aggregator pipeline behavior.
type Config struct {
	Workers       int
	QueueCapacity int
	RatePerSec    float64
	BurstSize     float64
	FlushInterval time.Duration
	OutputPath    string
}

// Option mutates Config cleanly (Go's idiomatic replacement for Java Builders).
type Option func(*Config)

func Default() Config {
	return Config{
		Workers:       8,
		QueueCapacity: 1024,
		RatePerSec:    5000,
		BurstSize:     500,
		FlushInterval: 2 * time.Second,
		OutputPath:    "aggregated_metrics.jsonl",
	}
}

func WithWorkers(n int) Option {
	return func(c *Config) {
		if n > 0 {
			c.Workers = n
		}
	}
}

func WithRateLimit(rps, burst float64) Option {
	return func(c *Config) {
		if rps > 0 {
			c.RatePerSec = rps
		}
		if burst > 0 {
			c.BurstSize = burst
		}
	}
}

func WithFlushInterval(d time.Duration) Option {
	return func(c *Config) {
		if d > 0 {
			c.FlushInterval = d
		}
	}
}

func WithOutputPath(path string) Option {
	return func(c *Config) {
		if path != "" {
			c.OutputPath = path
		}
	}
}

func New(opts ...Option) Config {
	cfg := Default()
	for _, opt := range opts {
		opt(&cfg)
	}
	return cfg
}
```

### 7.6 `internal/limiter/token_bucket.go` — Lock-Guarded Token Bucket

```go
package limiter

import (
	"context"
	"sync"
	"time"
)

// TokenBucket implements a thread-safe token-bucket rate limiter.
type TokenBucket struct {
	mu         sync.Mutex
	rate       float64   // tokens added per second
	capacity   float64   // max burst tokens
	tokens     float64   // current available tokens
	lastRefill time.Time // last time tokens were refilled
}

// NewTokenBucket creates a limiter allowing `rps` sustained events/sec with `burst` capacity.
func NewTokenBucket(rps, burst float64) *TokenBucket {
	return &TokenBucket{
		rate:       rps,
		capacity:   burst,
		tokens:     burst, // start full so initial burst succeeds
		lastRefill: time.Now(),
	}
}

func (tb *TokenBucket) refillLocked(now time.Time) {
	elapsed := now.Sub(tb.lastRefill).Seconds()
	if elapsed <= 0 {
		return
	}
	tb.tokens += elapsed * tb.rate
	if tb.tokens > tb.capacity {
		tb.tokens = tb.capacity
	}
	tb.lastRefill = now
}

// Allow returns true immediately if 1 token is available, or false (non-blocking drop).
func (tb *TokenBucket) Allow() bool {
	tb.mu.Lock()
	defer tb.mu.Unlock()

	tb.refillLocked(time.Now())
	if tb.tokens >= 1.0 {
		tb.tokens -= 1.0
		return true
	}
	return false
}

// Wait blocks until 1 token is available or ctx is cancelled.
func (tb *TokenBucket) Wait(ctx context.Context) error {
	for {
		tb.mu.Lock()
		now := time.Now()
		tb.refillLocked(now)
		if tb.tokens >= 1.0 {
			tb.tokens -= 1.0
			tb.mu.Unlock()
			return nil
		}
		// Compute exact wait duration until 1 token accumulates.
		missing := 1.0 - tb.tokens
		waitDur := time.Duration((missing / tb.rate) * float64(time.Second))
		tb.mu.Unlock()

		timer := time.NewTimer(waitDur)
		select {
		case <-ctx.Done():
			timer.Stop()
			return ctx.Err()
		case <-timer.C:
		}
	}
}
```

### 7.7 `internal/aggregator/sharded_store.go` — 16-Shard Concurrent Map

Why 16 shards? Instead of 8 workers contending on a single `sync.RWMutex`, hashing `(service, route)` to 1 of 16 independent buckets cuts lock contention by ~16x!

```go
package aggregator

import (
	"hash/fnv"
	"sort"
	"sync"

	"github.com/example/logagg/internal/model"
)

const defaultShards = 16

type metricBucket struct {
	service    string
	route      string
	totalCount int64
	errorCount int64
	sumLatency float64
	maxLatency float64
}

type shard struct {
	mu      sync.RWMutex
	buckets map[string]*metricBucket
}

// ShardedStore aggregates log metrics across 16 lock-striped shards.
type ShardedStore struct {
	shards [defaultShards]*shard
}

func NewShardedStore() *ShardedStore {
	s := &ShardedStore{}
	for i := range s.shards {
		s.shards[i] = &shard{
			buckets: make(map[string]*metricBucket),
		}
	}
	return s
}

func shardIndex(key string) uint32 {
	h := fnv.New32a()
	_, _ = h.Write([]byte(key))
	return h.Sum32() % defaultShards
}

// Record adds one validated LogEvent into the appropriate shard.
func (s *ShardedStore) Record(ev *model.LogEvent) {
	key := ev.Service + "|" + ev.Route
	sh := s.shards[shardIndex(key)]

	sh.mu.Lock()
	defer sh.mu.Unlock()

	b, ok := sh.buckets[key]
	if !ok {
		b = &metricBucket{
			service: ev.Service,
			route:   ev.Route,
		}
		sh.buckets[key] = b
	}
	b.totalCount++
	if ev.Level == model.LevelError || ev.Status >= 500 {
		b.errorCount++
	}
	b.sumLatency += ev.LatencyMs
	if ev.LatencyMs > b.maxLatency {
		b.maxLatency = ev.LatencyMs
	}
}

// SnapshotAndReset atomically drains each shard and returns sorted summaries.
func (s *ShardedStore) SnapshotAndReset() []model.ServiceSummary {
	var out []model.ServiceSummary
	for _, sh := range s.shards {
		sh.mu.Lock()
		for _, b := range sh.buckets {
			avg := 0.0
			if b.totalCount > 0 {
				avg = b.sumLatency / float64(b.totalCount)
			}
			out = append(out, model.ServiceSummary{
				Service:      b.service,
				Route:        b.route,
				TotalCount:   b.totalCount,
				ErrorCount:   b.errorCount,
				AvgLatencyMs: avg,
				MaxLatencyMs: b.maxLatency,
			})
		}
		// Reset shard map cleanly
		sh.buckets = make(map[string]*metricBucket)
		sh.mu.Unlock()
	}

	sort.Slice(out, func(i, j int) bool {
		if out[i].Service != out[j].Service {
			return out[i].Service < out[j].Service
		}
		return out[i].Route < out[j].Route
	})
	return out
}
```

### 7.8 `internal/sink/jsonl_writer.go` — Buffered File & `sync.Pool` JSONL Sink

```go
package sink

import (
	"bufio"
	"bytes"
	"encoding/json"
	"fmt"
	"io"
	"os"
	"sync"

	"github.com/example/logagg/internal/model"
)

var encodeBufPool = sync.Pool{
	New: func() any {
		return bytes.NewBuffer(make([]byte, 0, 512))
	},
}

// JSONLSink writes aggregated summaries as newline-delimited JSON.
type JSONLSink struct {
	mu     sync.Mutex
	file   *os.File
	writer *bufio.Writer
}

func NewJSONLSink(path string) (*JSONLSink, error) {
	f, err := os.OpenFile(path, os.O_CREATE|os.O_WRONLY|os.O_APPEND, 0o644)
	if err != nil {
		return nil, fmt.Errorf("open sink %q: %w", path, err)
	}
	return &JSONLSink{
		file:   f,
		writer: bufio.NewWriterSize(f, 32*1024),
	}, nil
}

// WriteBatch serializes summaries using pooled buffers and flushes to disk.
func (s *JSONLSink) WriteBatch(summaries []model.ServiceSummary) error {
	if len(summaries) == 0 {
		return nil
	}

	s.mu.Lock()
	defer s.mu.Unlock()

	buf := encodeBufPool.Get().(*bytes.Buffer)
	defer encodeBufPool.Put(buf)

	for _, item := range summaries {
		buf.Reset()
		enc := json.NewEncoder(buf)
		enc.SetEscapeHTML(false)
		if err := enc.Encode(item); err != nil {
			return fmt.Errorf("encode summary: %w", err)
		}
		if _, err := io.Copy(s.writer, buf); err != nil {
			return fmt.Errorf("write summary: %w", err)
		}
	}
	return s.writer.Flush()
}

func (s *JSONLSink) Close() error {
	s.mu.Lock()
	defer s.mu.Unlock()
	if err := s.writer.Flush(); err != nil {
		_ = s.file.Close()
		return err
	}
	return s.file.Close()
}
```

### 7.9 `internal/pipeline/worker_pool.go` — Worker Pool, `context` & `atomic` Counters

```go
package pipeline

import (
	"context"
	"encoding/json"
	"log/slog"
	"sync"
	"sync/atomic"

	"github.com/example/logagg/internal/aggregator"
	"github.com/example/logagg/internal/limiter"
	"github.com/example/logagg/internal/model"
)

// Stats tracks lock-free pipeline health metrics.
type Stats struct {
	Accepted atomic.Int64
	Dropped  atomic.Int64
	Invalid  atomic.Int64
}

// Engine coordinates rate-limited ingestion, worker parsing, and aggregation.
type Engine struct {
	queue   chan []byte
	workers int
	limiter *limiter.TokenBucket
	store   *aggregator.ShardedStore
	logger  *slog.Logger
	Stats   Stats
}

func NewEngine(workers, queueCap int, lim *limiter.TokenBucket, store *aggregator.ShardedStore, logger *slog.Logger) *Engine {
	return &Engine{
		queue:   make(chan []byte, queueCap),
		workers: workers,
		limiter: lim,
		store:   store,
		logger:  logger,
	}
}

// Submit enqueues a raw JSON payload if rate-limit and queue capacity allow.
func (e *Engine) Submit(raw []byte) bool {
	if !e.limiter.Allow() {
		e.Stats.Dropped.Add(1)
		return false
	}
	select {
	case e.queue <- raw:
		e.Stats.Accepted.Add(1)
		return true
	default:
		// Non-blocking backpressure: drop rather than stalling callers
		e.Stats.Dropped.Add(1)
		return false
	}
}

// Run starts N workers and blocks until ctx is cancelled AND all queued items drain.
func (e *Engine) Run(ctx context.Context) {
	var wg sync.WaitGroup
	for i := 0; i < e.workers; i++ {
		wg.Add(1)
		go func(workerID int) {
			defer wg.Done()
			e.workerLoop(ctx, workerID)
		}(i)
	}
	<-ctx.Done()
	close(e.queue) // Signal workers to drain remaining buffered items and exit
	wg.Wait()
}

func (e *Engine) workerLoop(_ context.Context, _ int) {
	for raw := range e.queue {
		var ev model.LogEvent
		if err := json.Unmarshal(raw, &ev); err != nil {
			e.Stats.Invalid.Add(1)
			continue
		}
		if err := ev.Validate(); err != nil {
			e.Stats.Invalid.Add(1)
			e.logger.Debug("invalid event", "err", err)
			continue
		}
		e.store.Record(&ev)
	}
}
```

### 7.10 `cmd/aggregator/main.go` — Graceful Shutdown & Periodic Flusher

```go
package main

import (
	"context"
	"fmt"
	"log/slog"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/example/logagg/internal/aggregator"
	"github.com/example/logagg/internal/config"
	"github.com/example/logagg/internal/limiter"
	"github.com/example/logagg/internal/pipeline"
	"github.com/example/logagg/internal/sink"
)

func main() {
	logger := slog.New(slog.NewJSONHandler(os.Stdout, &slog.HandlerOptions{Level: slog.LevelInfo}))

	cfg := config.New(
		config.WithWorkers(8),
		config.WithRateLimit(5000, 500),
		config.WithFlushInterval(1*time.Second),
		config.WithOutputPath("aggregated_metrics.jsonl"),
	)

	lim := limiter.NewTokenBucket(cfg.RatePerSec, cfg.BurstSize)
	store := aggregator.NewShardedStore()
	outSink, err := sink.NewJSONLSink(cfg.OutputPath)
	if err != nil {
		logger.Error("failed to initialize sink", "err", err)
		os.Exit(1)
	}
	defer outSink.Close()

	engine := pipeline.NewEngine(cfg.Workers, cfg.QueueCapacity, lim, store, logger)

	// Graceful shutdown on SIGINT / SIGTERM
	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	// Start worker pool
	done := make(chan struct{})
	go func() {
		engine.Run(ctx)
		close(done)
	}()

	// Periodic flusher goroutine
	flushDone := make(chan struct{})
	go func() {
		defer close(flushDone)
		ticker := time.NewTicker(cfg.FlushInterval)
		defer ticker.Stop()
		for {
			select {
			case <-ticker.C:
				batch := store.SnapshotAndReset()
				if err := outSink.WriteBatch(batch); err != nil {
					logger.Error("flush failed", "err", err)
				}
			case <-ctx.Done():
				return
			}
		}
	}()

	// Simulate high-throughput producer burst
	go func() {
		routes := []string{"/api/v1/orders", "/api/v1/auth", "/api/v1/payments"}
		for i := 0; i < 2000; i++ {
			payload := fmt.Sprintf(
				`{"service":"checkout","route":%q,"level":"INFO","latency_ms":%.2f,"status":200}`,
				routes[i%len(routes)], float64(10+(i%50)),
			)
			engine.Submit([]byte(payload))
		}
		logger.Info("simulation complete; press Ctrl+C or wait for shutdown")
		time.Sleep(1500 * time.Millisecond)
		stop()
	}()

	<-done
	<-flushDone

	// Final drain flush after all workers finish
	if err := outSink.WriteBatch(store.SnapshotAndReset()); err != nil {
		logger.Error("final flush failed", "err", err)
	}

	logger.Info("shutdown complete",
		"accepted", engine.Stats.Accepted.Load(),
		"dropped", engine.Stats.Dropped.Load(),
		"invalid", engine.Stats.Invalid.Load(),
	)
}
```

---

## 8. Advanced Patterns, Idioms & Cheat-Sheet Reference

### 8.1 Error Handling Mastery (`errors.Is`, `errors.As`, `errors.Join`, `%w`)

In Java, you catch exception subclasses (`catch (SQLException e)`). In Go, errors are values that can wrap other errors into a tree or chain using `fmt.Errorf("context: %w", err)` or `errors.Join(e1, e2)`.

| Mechanism | Purpose | Java Equivalent |
| :--- | :--- | :--- |
| `var ErrNotFound = errors.New("not found")` | Sentinel error for exact value comparison | Singleton exception class |
| `errors.Is(err, ErrNotFound)` | Unwraps chain/tree to check if `ErrNotFound` is anywhere inside | `e instanceof NotFoundException` |
| `errors.As(err, &target)` | Unwraps chain/tree and extracts a structured custom error type | `catch (HttpStatusException e)` |
| `fmt.Errorf("op: %w", err)` | Wraps an error while preserving its identity for `Is`/`As` | `new ServiceException("op", cause)` |
| `fmt.Errorf("op: %v", err)` | Formats error as string **and breaks** the unwrap chain (hides internal type) | Re-throwing without `cause` |
| `errors.Join(err1, err2)` | Combines multiple errors into a multi-error tree (Go 1.20+) | `Throwable.addSuppressed()` |

```go
package main

import (
	"errors"
	"fmt"
)

var ErrPermission = errors.New("permission denied")

type ValidationError struct {
	Field   string
	Message string
}

func (e *ValidationError) Error() string {
	return fmt.Sprintf("validation failed on %s: %s", e.Field, e.Message)
}

func saveRecord(role string) error {
	if role != "admin" {
		return fmt.Errorf("saveRecord: %w", ErrPermission)
	}
	return &ValidationError{Field: "email", Message: "must contain @"}
}

func main() {
	err := saveRecord("guest")
	if errors.Is(err, ErrPermission) {
		fmt.Println("Handled sentinel error:", err)
	}

	err2 := saveRecord("admin")
	var valErr *ValidationError
	if errors.As(err2, &valErr) {
		fmt.Printf("Handled structured error: field=%s msg=%s\n", valErr.Field, valErr.Message)
	}
}
```

### 8.2 Concurrency Patterns Reference

#### Pattern A: Fan-Out / Fan-In Pipeline
```go
package main

import (
	"context"
	"fmt"
	"sync"
)

func generate(ctx context.Context, nums ...int) <-chan int {
	out := make(chan int)
	go func() {
		defer close(out)
		for _, n := range nums {
			select {
			case out <- n:
			case <-ctx.Done():
				return
			}
		}
	}()
	return out
}

func squareWorker(ctx context.Context, in <-chan int) <-chan int {
	out := make(chan int)
	go func() {
		defer close(out)
		for n := range in {
			select {
			case out <- n * n:
			case <-ctx.Done():
				return
			}
		}
	}()
	return out
}

func merge(ctx context.Context, chans ...<-chan int) <-chan int {
	var wg sync.WaitGroup
	out := make(chan int)

	forward := func(c <-chan int) {
		defer wg.Done()
		for v := range c {
			select {
			case out <- v:
			case <-ctx.Done():
				return
			}
		}
	}

	wg.Add(len(chans))
	for _, c := range chans {
		go forward(c)
	}
	go func() {
		wg.Wait()
		close(out)
	}()
	return out
}

func main() {
	ctx, cancel := context.WithCancel(context.Background())
	defer cancel()

	in := generate(ctx, 1, 2, 3, 4, 5, 6)
	// Fan-out across 2 workers
	c1 := squareWorker(ctx, in)
	c2 := squareWorker(ctx, in)
	// Fan-in results
	for res := range merge(ctx, c1, c2) {
		fmt.Println(res)
	}
}
```

#### Pattern B: Bounded Concurrency Semaphore (Buffered Channel)
```go
func processBounded(ctx context.Context, items []string, maxConcurrent int) error {
	sem := make(chan struct{}, maxConcurrent)
	var wg sync.WaitGroup

	for _, item := range items {
		select {
		case sem <- struct{}{}: // acquire slot
		case <-ctx.Done():
			wg.Wait()
			return ctx.Err()
		}

		wg.Add(1)
		go func(val string) {
			defer wg.Done()
			defer func() { <-sem }() // release slot
			_ = val                 // do work
		}(item)
	}
	wg.Wait()
	return nil
}
```

#### Pattern C: `select` with `time.After` vs `time.NewTimer`
- **Warning:** Inside a `for` loop, `case <-time.After(5 * time.Second):` allocates a **new timer on every iteration** that is not garbage collected until it fires!
- **Best Practice:** Create `timer := time.NewTimer(5 * time.Second)` outside the loop (or reuse with `timer.Reset(d)` after draining), or use Go 1.23+ where `time.After` timers are GC-eligible immediately once unreferenced.

### 8.3 Struct Memory Alignment & Padding Optimization

On 64-bit CPUs, fields are aligned to their natural size (8 bytes for `int64`, `string` header, `[]T` header, `*T`; 1 byte for `bool`/`uint8`). Poor field ordering wastes up to 50% of RAM!

```go
// BAD: 40 bytes due to 14 bytes of internal padding
type BadLayout struct {
	Active bool   // 1 byte + 7 bytes padding
	ID     int64  // 8 bytes
	Retry  uint8  // 1 byte + 7 bytes padding
	Score  float64 // 8 bytes
	Flag   bool   // 1 byte + 7 bytes padding
}

// GOOD: 24 bytes (40% smaller!) — pack largest fields first, smallest last
type GoodLayout struct {
	ID     int64   // 8 bytes
	Score  float64 // 8 bytes
	Active bool    // 1 byte
	Retry  uint8   // 1 byte
	Flag   bool    // 1 byte (+ 5 bytes trailing padding)
}
```

Check struct sizes and padding automatically with `fieldalignment` (`go install golang.org/x/tools/go/analysis/passes/fieldalignment/cmd/fieldalignment@latest`).

### 8.4 Structured Logging with `log/slog` (Go 1.21+)

`log/slog` is Go's zero-dependency, high-performance structured logger (similar to SLF4J + Logback JSON in Java, or `zap`/`zerolog` in Go).

```go
package main

import (
	"context"
	"log/slog"
	"os"
)

func main() {
	handler := slog.NewJSONHandler(os.Stdout, &slog.HandlerOptions{
		Level:     slog.LevelInfo,
		AddSource: true,
	})
	logger := slog.New(handler).With("service", "billing", "env", "prod")
	slog.SetDefault(logger)

	// Strongly-typed slog attributes avoid heap-allocating interface{} slices!
	slog.LogAttrs(context.Background(), slog.LevelInfo, "invoice_paid",
		slog.String("invoice_id", "inv_991"),
		slog.Int64("amount_cents", 4990),
		slog.Bool("retried", false),
	)
}
```

### 8.5 Go Idioms & Anti-Patterns Quick Reference

| Idiom (Do This) | Anti-Pattern (Avoid This) | Why |
| :--- | :--- | :--- |
| Accept interfaces, return concrete structs | Return interfaces from constructors | Keeps callers decoupled without hiding concrete types |
| Keep interfaces small (1–3 methods, e.g., `io.Reader`) | Java-style 15-method `UserServiceInterface` | Small interfaces are easy to mock and compose |
| Early return (`if err != nil { return err }`) | Deeply nested `if/else` pyramids | Keeps the "happy path" left-aligned |
| Preallocate slices (`make([]T, 0, n)`) | Repeatedly `append`ing to `nil` slice in hot loops | Eliminates `O(log N)` reallocations and GC pressure |
| `defer mu.Unlock()` immediately after `mu.Lock()` | Manual `mu.Unlock()` on multiple return paths | Prevents deadlocks if an early return or panic occurs |
| `strings.Builder` for loop concatenation | `s += part` inside a `for` loop | `s +=` is $O(N^2)$ allocations; `Builder` is $O(N)$ |
| `sync/atomic` for simple counters/flags | `sync.Mutex` around a single `int64` | Atomics are lock-free and 5–10x faster under contention |
| Pass `context.Context` as 1st arg | Store `ctx` inside a struct | Preserves per-request cancellation & deadline scope |
| Use `slices` & `maps` stdlib packages (Go 1.21+) | Hand-rolling `contains`, `clone`, `sort` | Generic, tested, and optimized in stdlib |
| Run `go test -race ./...` in CI | Only running `go test ./...` | Catches silent data races before production |

### 8.6 Essential Go Toolchain Commands

```powershell
# Initialize a module
go mod init github.com/org/project

# Clean up unused/missing dependencies
go mod tidy

# Run static analysis (catches copied locks, printf mismatches, unreachable code)
go vet ./...

# Inspect compiler escape analysis & inlining decisions
go build -gcflags="-m -m" ./...

# Format all files canonically
gofmt -w .

# Run tests with the race detector enabled
go test -race -v ./...
```

---

## 9. Modern Go (1.21–1.23+) Stdlib & Deep-Dive Labs

### 9.1 `slices`, `maps`, and `cmp` Packages (Go 1.21+)

Before Go 1.21, every Go repo had its own `containsString`, `sortInts`, and `cloneMap` helpers. Today, the standard library provides generic, zero-dependency, highly optimized implementations.

```go
package main

import (
	"cmp"
	"fmt"
	"maps"
	"slices"
)

type Task struct {
	Name     string
	Priority int
}

func main() {
	tasks := []Task{
		{Name: "deploy", Priority: 2},
		{Name: "backup", Priority: 1},
		{Name: "audit", Priority: 2},
	}

	// SortStableFunc preserves relative order for equal priorities
	slices.SortStableFunc(tasks, func(a, b Task) int {
		if n := cmp.Compare(a.Priority, b.Priority); n != 0 {
			return n
		}
		return cmp.Compare(a.Name, b.Name)
	})
	fmt.Println("sorted:", tasks)

	// ContainsFunc, IndexFunc, DeleteFunc
	hasDeploy := slices.ContainsFunc(tasks, func(t Task) bool { return t.Name == "deploy" })
	fmt.Println("hasDeploy:", hasDeploy)

	// Compact removes consecutive duplicates (must sort first for global dedup)
	nums := []int{1, 1, 2, 3, 3, 3, 4}
	nums = slices.Compact(nums)
	fmt.Println("compacted:", nums)

	// maps.Clone, maps.Equal, maps.DeleteFunc
	cfg := map[string]string{"env": "prod", "debug": "true", "region": "us-east-1"}
	cloned := maps.Clone(cfg)
	maps.DeleteFunc(cloned, func(k, v string) bool {
		return k == "debug"
	})
	fmt.Println("cloned:", cloned, "equal:", maps.Equal(cfg, cloned))
}
```

### 9.2 Range-Over-Function Iterators (`iter.Seq` & `iter.Seq2` in Go 1.23)

Go 1.23 introduced **range-over-function** iterators, enabling lazy, zero-slice-allocation streaming over custom data structures (like trees, paginated APIs, or SQL cursors) using native `for v := range myIter`.

```go
package main

import (
	"fmt"
	"iter"
	"slices"
)

// FilterSeq returns a lazy iterator yielding only elements matching pred.
// Zero intermediate slice allocation!
func FilterSeq[T any](seq iter.Seq[T], pred func(T) bool) iter.Seq[T] {
	return func(yield func(T) bool) {
		for v := range seq {
			if pred(v) {
				if !yield(v) {
					return // Caller broke out of loop (break / return)
				}
			}
		}
	}
}

// Paginate simulates a lazy paginated API cursor using iter.Seq2[Page, error].
func Paginate(totalPages int) iter.Seq2[int, []string] {
	return func(yield func(int, []string) bool) {
		for page := 1; page <= totalPages; page++ {
			items := []string{fmt.Sprintf("item-%d-a", page), fmt.Sprintf("item-%d-b", page)}
			if !yield(page, items) {
				return
			}
		}
	}
}

func main() {
	raw := []int{1, 2, 3, 4, 5, 6, 7, 8}
	evens := FilterSeq(slices.Values(raw), func(n int) bool { return n%2 == 0 })

	// Collect back to slice only when needed
	fmt.Println("evens:", slices.Collect(evens))

	for page, items := range Paginate(3) {
		fmt.Printf("page %d: %v\n", page, items)
		if page == 2 {
			break // yield returns false cleanly!
		}
	}
}
```

### 9.3 `embed` Package — Bundling Static Assets into the Single Binary

Unlike Java JAR resources (`getResourceAsStream`), Go compiles static files (SQL migrations, HTML templates, default configs) **directly into the executable** using `//go:embed`.

```go
package main

import (
	"embed"
	"fmt"
	"io/fs"
)

// Embed a single file as string or []byte, or a whole directory as embed.FS.
// (Commented directive shown for reference; requires actual file on disk to compile)
//
// //go:embed migrations/*.sql
// var migrationFS embed.FS

func listEmbedded(fsys embed.FS) error {
	return fs.WalkDir(fsys, ".", func(path string, d fs.DirEntry, err error) error {
		if err != nil {
			return err
		}
		if !d.IsDir() {
			fmt.Println("embedded file:", path)
		}
		return nil
	})
}
```

### 9.4 `unique` Package (Go 1.23) — Canonical String/Value Interning

When processing millions of logs with repeated service names or region strings (`"us-east-1"`), `unique.Make(s)` interns values using weak pointers so identical values share a single canonical copy in memory—and are automatically garbage-collected when no longer referenced!

```go
package main

import (
	"fmt"
	"unique"
)

func main() {
	h1 := unique.Make("us-east-1")
	h2 := unique.Make(string([]byte("us-east-1"))) // distinct backing string

	// Handle comparison is a single pointer equality check (O(1), no byte scan!)
	fmt.Println("same handle:", h1 == h2)
	fmt.Println("value:", h1.Value())
}
```

### 9.5 Deep Lab: Implementing a Thread-Safe Generic Ring Buffer

A ring buffer (circular queue) is a classic systems data structure used in telemetry, audio buffers, and bounded log queues—zero heap allocations after initialization.

```go
package main

import (
	"errors"
	"fmt"
	"sync"
)

var (
	ErrBufferFull  = errors.New("ring buffer is full")
	ErrBufferEmpty = errors.New("ring buffer is empty")
)

// RingBuffer is a bounded, thread-safe FIFO circular buffer.
type RingBuffer[T any] struct {
	mu    sync.Mutex
	items []T
	head  int
	tail  int
	count int
}

func NewRingBuffer[T any](capacity int) *RingBuffer[T] {
	if capacity <= 0 {
		panic("capacity must be > 0")
	}
	return &RingBuffer[T]{
		items: make([]T, capacity),
	}
}

func (rb *RingBuffer[T]) Push(val T) error {
	rb.mu.Lock()
	defer rb.mu.Unlock()

	if rb.count == len(rb.items) {
		return ErrBufferFull
	}
	rb.items[rb.tail] = val
	rb.tail = (rb.tail + 1) % len(rb.items)
	rb.count++
	return nil
}

func (rb *RingBuffer[T]) Pop() (T, error) {
	rb.mu.Lock()
	defer rb.mu.Unlock()

	var zero T
	if rb.count == 0 {
		return zero, ErrBufferEmpty
	}
	val := rb.items[rb.head]
	rb.items[rb.head] = zero // Clear slot so GC can reclaim pointer references!
	rb.head = (rb.head + 1) % len(rb.items)
	rb.count--
	return val, nil
}

func (rb *RingBuffer[T]) Len() int {
	rb.mu.Lock()
	defer rb.mu.Unlock()
	return rb.count
}

func main() {
	rb := NewRingBuffer[string](3)
	_ = rb.Push("alpha")
	_ = rb.Push("beta")
	_ = rb.Push("gamma")
	fmt.Println("push 4th:", rb.Push("delta")) // ErrBufferFull

	for rb.Len() > 0 {
		v, _ := rb.Pop()
		fmt.Println("popped:", v)
	}
}
```

### 9.6 Unit Tests for the Log & Metric Aggregator (`cmd/aggregator/main_test.go`)

Always verify concurrent pipelines with `go test -race`:

```go
package main

import (
	"context"
	"log/slog"
	"os"
	"sync"
	"testing"
	"time"

	"github.com/example/logagg/internal/aggregator"
	"github.com/example/logagg/internal/limiter"
	"github.com/example/logagg/internal/model"
	"github.com/example/logagg/internal/pipeline"
)

func TestShardedStoreConcurrency(t *testing.T) {
	store := aggregator.NewShardedStore()
	var wg sync.WaitGroup

	const workers = 16
	const perWorker = 500

	for w := 0; w < workers; w++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			for i := 0; i < perWorker; i++ {
				store.Record(&model.LogEvent{
					Service:   "orders",
					Route:     "/v1/create",
					Level:     model.LevelInfo,
					LatencyMs: 12.5,
					Status:    200,
				})
			}
		}()
	}
	wg.Wait()

	summaries := store.SnapshotAndReset()
	if len(summaries) != 1 {
		t.Fatalf("expected 1 summary, got %d", len(summaries))
	}
	want := int64(workers * perWorker)
	if summaries[0].TotalCount != want {
		t.Fatalf("got TotalCount=%d, want %d", summaries[0].TotalCount, want)
	}
}

func TestEngineGracefulDrain(t *testing.T) {
	lim := limiter.NewTokenBucket(10000, 100)
	store := aggregator.NewShardedStore()
	logger := slog.New(slog.NewTextHandler(os.Stderr, nil))
	eng := pipeline.NewEngine(4, 128, lim, store, logger)

	ctx, cancel := context.WithCancel(context.Background())
	done := make(chan struct{})
	go func() {
		eng.Run(ctx)
		close(done)
	}()

	for i := 0; i < 25; i++ {
		ok := eng.Submit([]byte(`{"service":"auth","route":"/login","level":"INFO","latency_ms":5.0,"status":200}`))
		if !ok {
			t.Fatalf("submit %d unexpectedly dropped", i)
		}
	}

	cancel()
	select {
	case <-done:
	case <-time.After(2 * time.Second):
		t.Fatal("engine did not drain within 2s")
	}

	summaries := store.SnapshotAndReset()
	if len(summaries) != 1 || summaries[0].TotalCount != 25 {
		t.Fatalf("unexpected summaries: %+v", summaries)
	}
}
```

### 9.7 Memory Model & Happens-Before Guarantees (Summary)

Go's memory model defines when a write in goroutine A is guaranteed to be visible to a read in goroutine B:
1. **Goroutine Creation:** The `go` statement *happens before* the goroutine's execution begins.
2. **Channel Communication:**
   - A send on a channel *happens before* the corresponding receive completes.
   - Closing a channel *happens before* a receive that returns a zero value because the channel is closed.
   - A receive from an unbuffered channel *happens before* the send completes.
3. **Locks (`sync.Mutex` / `sync.RWMutex`):** Call $n$ to `Unlock()` *happens before* call $m$ to `Lock()` returns ($n < m$).
4. **`sync.Once`:** A single call to `f()` from `once.Do(f)` *happens before* any call to `once.Do(f)` returns.
5. **`sync/atomic`:** Atomic operations establish sequential consistency across goroutines without mutexes.

> **Never use `time.Sleep` for synchronization!** Even if it "works" on your laptop, under CPU contention in CI or production it creates a data race. Always use channels, `WaitGroup`, mutexes, or atomics.
