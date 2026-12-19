---

## Low-Level Internals: Arrow Columnar Buffers, Query Optimizer, `rayon`, and Streaming

### 1. Apache Arrow Memory Layout (`Validity Bitmap`, `Offsets`, and `Utf8View`)

Polars is written in Rust on top of a custom Apache Arrow implementation (`polars-arrow`). Unlike row-oriented memory (Java `List<Record>`) or Pandas `object` arrays of `PyObject*` pointers, every Polars `Series` is a sequence of contiguous **Arrow buffers**:

```mermaid
flowchart TD
    classDef buf fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc

    subgraph ARROW["Arrow String / Binary Column (e.g., ['aws', None, 'gcp'])"]
        VB["Validity Bitmap: [ 1, 0, 1 ] (1 bit per row; 0 = SQL NULL)"]:::buf
        OB["Offsets Buffer: [ 0, 3, 3, 6 ] (i64 byte offsets)"]:::buf
        DB["Data Buffer: b'awsgcp' (single contiguous UTF-8 slab)"]:::buf
    end
```

In Polars 1.x+, strings use **`Utf8View` (Arrow StringView)**:
- Each row has a fixed **16-byte view slot**: `[4B length | 4B inline prefix | 8B buffer_idx+offset]` (or 12 bytes inline if `len <= 12`).
- **Why this is huge**: Short strings (`"US"`, `"PAID"`, `"ERROR"`) fit **inline** without pointer chasing, and filtering `col == "CRITICAL"` compares the 4-byte integer prefix first before ever touching the heap buffer!

---

### 2. Catalyst-Style Logical Plan Optimizer (`LazyFrame`)

When you build a `LazyFrame` pipeline, Polars constructs an **IR (Intermediate Representation) DAG** and runs multiple optimization passes before touching a single byte of data:

1. **Projection Pushdown**: Walks the plan top-down to find the exact subset of columns actually used in the final output, instructing `PARQUET SCAN` to skip reading all other columns from disk.
2. **Predicate Pushdown**: Pushes `.filter()` expressions down into the scan node. On Parquet files, Polars reads **row-group min/max statistics** and skips entire multi-megabyte row groups that cannot match!
3. **Slice Pushdown**: Pushes `.head(100)` / `.limit(100)` down to stop reading once 100 matching rows are produced.
4. **Common Subplan Elimination (CSE)**: Detects identical sub-plans (especially in `pl.collect_all([lf1, lf2])`) and executes the shared scan/join once.
5. **Expression Simplification**: Constant folding (`1 + 2` $\to$ `3`), algebraic identities, and `type_coercion`.

---

### 3. Rust `rayon` Work-Stealing Thread Pool & Morsel-Driven Parallelism

Polars never touches the Python GIL during expression evaluation, joins, or aggregations:
- It runs on Rust's **`rayon` work-stealing thread pool** (defaulting to the number of physical/logical CPU cores, configurable via `POLARS_MAX_THREADS`).
- Large DataFrames are split into **morsels** (~50,000 rows per chunk). Idle worker threads steal morsels from busy threads' local deques.
- `group_by` and `join` use **lock-free thread-local partitioned hash tables** that merge in a fast final pass—scaling nearly linearly to 64+ cores.

---

### 4. Streaming Out-of-Core Execution (`engine="streaming"` & `sink_parquet`)

In-memory execution materializes intermediate `DataFrame`s in RAM. When datasets exceed RAM (e.g., 100 GB Parquet on a 16 GB container):
- `lf.collect(engine="streaming")` and `lf.sink_parquet("out.parquet")` execute the plan as a **pipelined stream of morsels** with bounded memory.
- **Pipelined (Streaming-Native)**: `scan_parquet`, `filter`, `with_columns`, `select`, `group_by` (partitioned), `sink_parquet`, `sink_ndjson`.
- **Pipeline Breakers (May Spill or Buffer)**: Global `sort()`, `join_asof()`, and `unique(maintain_order=True)`. Avoid unnecessary `.sort()` on 100M-row pipelines unless required!

---

## Complete Reference Tables

### Table 1: Polars Arrow Data Types & Memory Characteristics

| Polars Type | Backing Storage | Null Representation | Key Engineering Note |
| :--- | :--- | :--- | :--- |
| `pl.Int64` / `pl.Int32` | Contiguous `i64`/`i32` buffer | 1-bit validity bitmap | No float upcasting on `null`! |
| `pl.Float64` / `pl.Float32` | Contiguous IEEE-754 buffer | Validity bitmap (`null`) **+ `NaN`** | `null != NaN`; use `.fill_nan(None)` |
| `pl.String` (`Utf8View`) | 16B inline/prefix views + UTF-8 slabs | 1-bit validity bitmap | Zero `PyObject*` heap overhead |
| `pl.Enum(["a", "b"])` | `u8`/`u16`/`u32` integer codes | Validity bitmap | **Preferred** over `Categorical` when categories are known |
| `pl.Categorical` | Integer codes + local/global `StringCache` | Validity bitmap | Requires `pl.StringCache()` for cross-DF joins |
| `pl.List(T)` | Offsets buffer + flat child `Series` | Validity bitmap | Process via `.list.eval(pl.element()...)` |
| `pl.Struct({...})` | Zero-copy bundle of child `Series` | Validity bitmap | Access fields via `.struct.field("x")` or `.unnest()` |

### Table 2: Polars vs Pandas Mental Model Translation

| Concept | Pandas | Polars | Why Polars Differs |
| :--- | :--- | :--- | :--- |
| Row Index | `df.index` (`MultiIndex`, `DatetimeIndex`) | **None** (pure integer row position) | Eliminates index alignment bugs & memory overhead |
| Missing Values | `NaN` / `None` / `pd.NA` (mixed) | `null` (missing) vs `NaN` (IEEE float) | Clean separation; `mean()` skips `null`, propagates `NaN` |
| Mutation | In-place or CoW | **Immutable** (returns new `DataFrame`) | Safe multi-threaded sharing of Arrow buffers |
| Row Iteration | `iterrows()` / `apply(axis=1)` | **Expressions** (`pl.when()`, `.over()`) | Never use `map_elements()` in hot paths |
| Execution | Eager | **Lazy** (`scan_*` + `collect()`) | Enables projection/predicate pushdown & CSE |

### Table 3: Streaming & Sink Support Matrix

| Operator / Sink | Streaming Support | Memory Behavior |
| :--- | :--- | :--- |
| `scan_parquet` / `scan_ndjson` / `scan_csv` | **Full** | Reads in bounded row-group / byte chunks |
| `filter` / `select` / `with_columns` | **Full** | Stateless per-morsel SIMD transform |
| `group_by().agg()` | **Full** (Out-of-Core) | Hash-partitioned with disk spill if needed |
| `sink_parquet()` / `sink_ipc()` / `sink_csv()` | **Full** | Writes directly to disk without collecting to RAM |
| `sort()` | **Out-of-core / Buffered** | Expensive on 100M+ rows; avoid unless needed |

---

## 20 Technical Deep-Dive Scenarios

### Scenario 1: Auditing Query Plans with `explain(optimized=True)`

Always inspect the optimized query plan before running a heavy pipeline to confirm `PARQUET SCAN` shows `SELECTION` (predicate pushdown) and `PROJECT` (projection pushdown).

```python
import polars as pl


def inspect_plan(parquet_glob: str) -> str:
    lf = (
        pl.scan_parquet(parquet_glob)
        .filter(pl.col("country") == "US")
        .select(["user_id", "amount"])
        .group_by("user_id")
        .agg(pl.col("amount").sum())
    )
    return lf.explain(optimized=True)
```

### Scenario 2: Out-of-Core Streaming ETL (`scan_parquet` $\to$ `sink_parquet`)

Process a 100 GB dataset in a 4 GB container by streaming morsels directly from disk to disk without ever materializing the full table in RAM.

```python
from pathlib import Path
import polars as pl


def stream_filter_and_enrich(in_glob: str, out_path: Path) -> None:
    (
        pl.scan_parquet(in_glob)
        .filter(pl.col("status") == "COMPLETED")
        .with_columns(
            net_usd=(pl.col("amount_cents") / 100.0) * pl.col("fx_rate")
        )
        .select(["order_id", "user_id", "net_usd", "created_at"])
        .sink_parquet(out_path, compression="zstd")
    )
```

### Scenario 3: `pl.Enum` vs `pl.Categorical` (`StringCache` Pitfall)

`pl.Enum` fixes the category mapping at schema definition time, enabling instant zero-cost joins and comparisons without `pl.StringCache()`.

```python
import polars as pl

STATUS_ENUM = pl.Enum(["PENDING", "PAID", "FAILED", "REFUNDED"])


def enforce_enum_schema(df: pl.DataFrame) -> pl.DataFrame:
    # Raises InvalidOperationError if an unexpected status appears!
    return df.with_columns(pl.col("status").cast(STATUS_ENUM))
```

### Scenario 4: `null` vs `NaN` Trap in Numerical Aggregations

In Polars, `NaN` is an IEEE-754 floating-point value (not SQL `NULL`). `pl.col("x").mean()` ignores `null`, **but `NaN` poisons the entire mean to `NaN`**!

```python
import polars as pl


def sanitize_float_nans(df: pl.DataFrame) -> pl.DataFrame:
    # Convert IEEE NaN -> SQL null so aggregations & fill_null() behave as expected
    return df.with_columns(
        pl.col(pl.Float64, pl.Float32).fill_nan(None)
    ).with_columns(
        pl.col("score").fill_null(pl.col("score").median())
    )
```

### Scenario 5: Window Functions (`.over()`) with `order_by` & Partitioned Ranks

Compute per-user running totals, prior-event lags, and top-1 ranks in parallel without `group_by` + `join`.

```python
import polars as pl


def add_user_session_features(df: pl.DataFrame) -> pl.DataFrame:
    return df.with_columns(
        prev_ts=pl.col("ts").shift(1).over("user_id", order_by="ts"),
        cum_spend=pl.col("amount").cum_sum().over("user_id", order_by="ts"),
        spend_rank=pl.col("amount").rank("dense", descending=True).over("user_id"),
    )
```

### Scenario 6: `group_by_dynamic()` Tumbling & Sliding Time Windows

Aggregate irregular event streams into exact 15-minute tumbling windows per `region` (requires `ts` sorted within groups or globally).

```python
import polars as pl


def aggregate_15m_windows(lf: pl.LazyFrame) -> pl.LazyFrame:
    return (
        lf.sort("ts")
        .group_by_dynamic("ts", every="15m", period="15m", group_by="region", closed="left")
        .agg(
            events=pl.len(),
            p95_latency=pl.col("latency_ms").quantile(0.95),
            error_rate=(pl.col("status_code") >= 500).mean(),
        )
    )
```

### Scenario 7: `join_asof()` for Nearest/Backward Time-Series Alignment

Align each sensor reading to the most recent calibration event within a 10-minute lookback window.

```python
from datetime import timedelta
import polars as pl


def attach_latest_calibration(readings: pl.LazyFrame, calibrations: pl.LazyFrame) -> pl.LazyFrame:
    return readings.sort("ts").join_asof(
        calibrations.sort("cal_ts"),
        left_on="ts",
        right_on="cal_ts",
        by="sensor_id",
        strategy="backward",
        tolerance=timedelta(minutes=10),
    )
```

### Scenario 8: Vectorized `List` & `Struct` Processing (`.list.eval()` / `.unnest()`)

Process nested JSON arrays and structs natively in Rust without Python `map_elements()`.

```python
import polars as pl


def score_nested_items(df: pl.DataFrame) -> pl.DataFrame:
    # Compute sum of (price * qty) inside a List[Struct{price, qty}] column!
    return df.with_columns(
        order_total=pl.col("items").list.eval(
            pl.element().struct.field("price") * pl.element().struct.field("qty")
        ).list.sum()
    )
```

### Scenario 9: Column Selectors (`polars.selectors`) for Bulk Transformations

Apply rounding, null-filling, or regex-matched transformations across dozens of columns declaratively.

```python
import polars as pl
import polars.selectors as cs


def normalize_feature_table(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.with_columns(
        cs.float().fill_nan(None).round(4),
        cs.string().str.strip_chars().str.to_lowercase(),
        cs.starts_with("flag_").fill_null(False),
    )
```

### Scenario 10: `pl.collect_all()` for Common Subplan Elimination Across Multiple Outputs

When deriving two different reports from the same expensive `scan_parquet` + `join`, `pl.collect_all([lf1, lf2])` executes the shared scan/join **once** in parallel.

```python
import polars as pl


def build_dual_reports(parquet_path: str) -> tuple[pl.DataFrame, pl.DataFrame]:
    base = pl.scan_parquet(parquet_path).filter(pl.col("is_valid"))
    by_region = base.group_by("region").agg(pl.col("revenue").sum())
    by_tier = base.group_by("tier").agg(pl.len().alias("orders"))
    return tuple(pl.collect_all([by_region, by_tier]))  # type: ignore[return-value]
```


# ⚡ Module 12: Polars High-Performance DataFrames (Rust + Apache Arrow)

## Detailed Plain-English Explanation (Start Here!)

Before comparing Polars to Java Spark, here is what Polars does in plain everyday language:

- **What Polars Is**: Polars is a super-fast table/DataFrame library written in **Rust** instead of Python. It feels similar to Pandas, but it is designed from the ground up to use **all of your CPU cores** at once without being slowed down by Python's **GIL** (Global Interpreter Lock, which normally limits Python threads to one core at a time).
- **Apache Arrow Zero-Copy & SIMD**: Under the hood, Polars stores every column in **Apache Arrow** format—tight, continuous memory blocks with a tiny 1-bit-per-row map for missing (`null`) values. Because the data is laid out cleanly in memory, Polars can share data with other tools without copying it (**zero-copy**) and process multiple values per CPU instruction (**SIMD**).
- **`LazyFrame`, Predicate Pushdown & Projection Pushdown**: When you use `pl.scan_parquet(...)` (a **`LazyFrame`**), Polars does *not* load the file right away. Instead, it writes down a recipe of everything you asked for (filters, column selections, aggregations) and optimizes that recipe first:
  - **Projection Pushdown**: If a file has 100 columns and you only use 2, Polars only reads those 2 columns from disk.
  - **Predicate Pushdown**: If you filter `year == 2026`, Polars checks file metadata and skips reading chunks that don't contain `2026` at all.
- **Out-of-Core Streaming**: If a 20 GB file is bigger than your 16 GB laptop RAM, `sink_parquet(...)` processes the data in small chunks from disk to disk so your program never runs out of memory.

> 📖 **Need a refresher on any technical term?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

---

## For Java Developers

> **Target Audience:** Java Engineers familiar with Apache Spark `Dataset<Row>` (Catalyst Optimizer + Tungsten), Flink Table API, and `Stream.parallel()`.
> **Core Shift:** Think of Polars as **"Single-Node Apache Spark with zero JVM startup, no Python GIL bottlenecks, and native Rust + SIMD speed."**

---

## 📚 Table of Contents

1. [Polars (`polars`): Lazy Execution, Expressions & Arrow Internals](#-1-polars-polars-lazy-execution-expressions--arrow-internals)
   - [(a) Description & Input/Output (I/O) Signatures](#a-description--inputoutput-io-signatures)
   - [(b) Java Equivalent Comparison](#b-java-equivalent-comparison)
   - [(c) How to Do It WITHOUT Polars (Pure Python) & Why We Need It](#c-how-to-do-it-without-polars-pure-python--why-we-need-it)
   - [(d) How Polars Works Internally (Apache Arrow, Rust Rayon, SIMD, Query Optimizer, Streaming)](#d-how-polars-works-internally-apache-arrow-rust-rayon-simd-query-optimizer-streaming)
   - [(e) Performance Benchmarks & Tradeoffs](#e-performance-benchmarks--tradeoffs)
   - [(f) Heavily Commented Runnable Examples](#f-heavily-commented-runnable-examples)
     - [1. `DataFrame` vs `LazyFrame`, `scan_parquet`, `scan_csv` & `.explain()`](#example-1-dataframe-vs-lazyframe-scan_parquet-scan_csv--explain)
     - [2. The Expression API (`pl.col`, `with_columns`, `select`, Selectors)](#example-2-the-expression-api-plcol-with_columns-select-selectors)
     - [3. Conditionals & Nested Types (`pl.when/then/otherwise`, `List`, `Struct`)](#example-3-conditionals--nested-types-plwhenthenotherwise-list-struct)
     - [4. Window Functions (`.over()` SQL `PARTITION BY` + `ORDER BY`)](#example-4-window-functions-over-sql-partition-by--order-by)
     - [5. Joins (`join`, `join_asof`), `group_by` & `group_by_dynamic`](#example-5-joins-join-join_asof-group_by--group_by_dynamic)
     - [6. Streaming Out-of-Core Execution (`sink_parquet`, `collect(engine="streaming")`)](#example-6-streaming-out-of-core-execution-sink_parquet-collectenginestreaming)
     - [7. Complete Pandas-to-Polars Migration Guide](#example-7-complete-pandas-to-polars-migration-guide)
2. [Final Real-Time Project: High-Throughput IoT Telemetry & Anomaly Detection Pipeline](#-2-final-real-time-project-high-throughput-iot-telemetry--anomaly-detection-pipeline)

---

## 📦 Installation

```bash
pip install polars
# Or using uv:
uv pip install polars
```

---

## 🚀 1. Polars (`polars`): Lazy Execution, Expressions & Arrow Internals

### (a) Description & Input/Output (I/O) Signatures

**Polars** is a blazingly fast DataFrame library written from the ground up in **Rust** on top of the **Apache Arrow** columnar memory format, exposed to Python via zero-overhead PyO3 bindings. Unlike Pandas (which is eager and single-threaded by default), Polars features a **Lazy Query Optimizer** and **multi-core parallel execution engine** that saturates all CPU cores without touching the Python GIL.

| API / Type | Primary Input Types | Output Type | Purpose |
| :--- | :--- | :--- | :--- |
| `pl.DataFrame(data)` | `dict[str, list] \| list[dict] \| pd.DataFrame` | `pl.DataFrame` | Eager in-memory Arrow-backed table |
| `pl.LazyFrame(data)` / `df.lazy()` | `dict \| DataFrame` | `pl.LazyFrame` | Builds a logical query plan (no execution yet!) |
| `pl.scan_parquet(source)` | `str \| Path \| list[Path]` (globs supported!) | `pl.LazyFrame` | Lazy Parquet scan with predicate & projection pushdown |
| `pl.scan_csv(source)` | `str \| Path` | `pl.LazyFrame` | Lazy streaming multi-threaded CSV parser |
| `pl.col(name)` | `str \| list[str] \| pl.DataType` | `pl.Expr` | Lazy AST node representing a column transformation |
| `pl.when(cond).then(x).otherwise(y)` | `pl.Expr, pl.Expr, pl.Expr` | `pl.Expr` | Vectorized SQL `CASE WHEN ... THEN ... ELSE ... END` |
| `expr.over(partition_by, order_by=...)` | `str \| list[str] \| pl.Expr` | `pl.Expr` | Window function (keeps row count, computes per group) |
| `lf.explain(optimized=True)` | `bool` | `str` | Inspect Catalyst-style query plan before running |
| `lf.collect(engine="auto" \| "streaming")` | `str` | `pl.DataFrame` | Executes optimized physical plan in Rust |
| `lf.sink_parquet(path)` | `str \| Path` | `None` | Streams out-of-core directly to Parquet (handles > RAM!) |

---

### (b) Java Equivalent Comparison

For Java engineers, **Polars is the closest Python equivalent to Apache Spark's `Dataset<Row>`** — except it runs natively on a single machine in Rust without JVM heap/GC tuning, serialization overhead, or cluster setup.

| Concept | Java (`Apache Spark Dataset<Row>` / `Stream.parallel()`) | Python (`polars`) |
| :--- | :--- | :--- |
| **Lazy Plan** | `spark.read().parquet(...).filter(...).groupBy(...)` | `pl.scan_parquet(...).filter(...).group_by(...)` |
| **Trigger Execution** | `.collectAsList()` / `.write().parquet(...)` | `.collect()` / `.sink_parquet(...)` |
| **Query Plan Inspection** | `df.explain(true)` | `lf.explain(optimized=True)` |
| **Column Expression** | `functions.col("price").multiply(col("qty"))` | `pl.col("price") * pl.col("qty")` |
| **Conditional (`CASE WHEN`)** | `when(col("x").gt(0), "pos").otherwise("neg")` | `pl.when(pl.col("x") > 0).then(pl.lit("pos")).otherwise(pl.lit("neg"))` |
| **Window Function** | `avg("x").over(Window.partitionBy("g").orderBy("t"))` | `pl.col("x").mean().over("g", order_by="t")` |
| **Parallelism** | JVM ForkJoinPool / Spark Executors | Rust `rayon` work-stealing thread pool (all cores) |
| **Memory Format** | Spark Tungsten off-heap binary rows | Apache Arrow columnar buffers + SIMD |

---

### (c) How to Do It WITHOUT Polars (Pure Python) & Why We Need It

To process a multi-file CSV/Parquet dataset across multiple CPU cores in pure Python without Polars, you would have to combine `csv`, `glob`, and `concurrent.futures.ProcessPoolExecutor` — manually implementing projection, predicate filtering, and partial map-reduce aggregation:

```python
import csv
import glob
from collections import defaultdict
from concurrent.futures import ProcessPoolExecutor

def process_chunk_file(filepath: str) -> dict[str, float]:
    """Map step: read only needed columns, filter early, aggregate locally."""
    local_totals: dict[str, float] = defaultdict(float)
    with open(filepath, mode="r", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            if row["status"] == "COMPLETED":  # Manual predicate pushdown
                local_totals[row["region"]] += float(row["amount"])
    return dict(local_totals)

def pure_python_parallel_agg(pattern: str) -> dict[str, float]:
    files = glob.glob(pattern)
    global_totals: dict[str, float] = defaultdict(float)
    with ProcessPoolExecutor() as pool:
        for partial in pool.map(process_chunk_file, files):
            for k, v in partial.items():
                global_totals[k] += v
    return dict(global_totals)
```

#### Why We Need Polars
1. **Multiprocessing IPC Overhead:** Pure Python `ProcessPoolExecutor` works around the GIL by spawning separate OS processes and serializing/copying ("pickling") data back and forth across pipes. Polars uses **Rust threads (`rayon`)** that share zero-copy Apache Arrow memory inside a single process.
2. **Automatic Query Optimization (Pushdowns):** In pure Python (and eager Pandas), `df = read_parquet("100_cols.parquet"); df = df[df["year"] == 2026][["id", "amt"]]` reads *all 100 columns* and *all years* into RAM before filtering. Polars' optimizer automatically rewrites the plan to **read only 2 columns (projection pushdown) and skip non-2026 Parquet row groups (predicate pushdown)**.
3. **Out-of-Core Streaming:** Pure Python/Pandas crashes with `MemoryError` (OOM) if a 20 GB Parquet file exceeds your 16 GB laptop RAM. Polars `scan_parquet(...).sink_parquet(...)` streams batches through memory in bounded chunks so you can process larger-than-RAM datasets. See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for plain-English definitions of Arrow, SIMD, and the GIL.

---

### (d) How Polars Works Internally (Apache Arrow, Rust Rayon, SIMD, Query Optimizer, Streaming)

#### 1. Apache Arrow Columnar Memory Format
Unlike row-oriented formats, Arrow stores each column in contiguous memory buffers:
- **Validity Bitmap**: 1 bit per row (`0` = null, `1` = valid) — even integers and booleans support `null` with zero `float64` upcasting!
- **Value Buffer**: Contiguous primitive values (`int64`, `float32`, etc.) aligned to 64-byte cache lines for **SIMD** (`AVX2`/`NEON`).
- **StringView (`Utf8View`)**: Stores short strings (≤ 12 bytes) *inline* inside a 16-byte struct, and longer strings in shared contiguous data buffers — eliminating millions of heap allocations.

#### 2. Rust `rayon` + SIMD Parallelism (No GIL!)
Every Polars expression (`select`, `with_columns`, `filter`, `agg`) is compiled into physical Rust operators. Polars splits columns into Morsels/Chunks and distributes them across all CPU cores using **Rayon's work-stealing thread pool**, completely bypassing Python's GIL.

#### 3. The Polars Query Optimizer (Catalyst-Style)
When you chain operations on a `LazyFrame`, Polars builds a **Logical Plan (DAG)** and applies optimization passes before executing a single byte:
- **Projection Pushdown**: Reads *only* the columns referenced anywhere in the final query from CSV/Parquet.
- **Predicate Pushdown**: Pushes `.filter(...)` conditions down into the file scanner — skipping entire Parquet row groups using min/max column statistics!
- **Slice Pushdown**: `.head(100)` stops scanning as soon as 100 rows are produced.
- **Common Subplan Elimination (CSE)**: Deduplicates identical sub-expressions/scans in the DAG.
- **Expression Simplification**: Constant folding (`pl.lit(2) * pl.lit(3)` -> `6`) and algebraic simplification.

#### 4. Streaming Engine (`engine="streaming"` / `sink_parquet`)
Instead of materializing intermediate tables in RAM, the streaming engine processes data in fixed-size **morsels** (e.g., 50k rows) through a pipelined execution graph, spilling to disk only when necessary for huge sorts/joins.

---

### (e) Performance Benchmarks & Tradeoffs

| Workload (10,000,000 rows, ~1 GB CSV / Parquet) | Pandas 2.x (NumPy) | Polars (Eager) | Polars (Lazy + Streaming) |
| :--- | :--- | :--- | :--- |
| Read CSV + Filter + GroupBy (5 cols) | ~4,800 ms | ~650 ms | **~320 ms** (**15× faster**) |
| Parquet Scan (2 of 30 cols) + Filter | ~1,900 ms | ~450 ms | **~85 ms** (**22× faster**) |
| Peak RAM Usage (10M rows, 10 cols) | ~2,400 MB | ~950 MB | **~280 MB** (**8.5× less RAM**) |
| Multi-core CPU Utilization | 1 core (~12%) | All cores (~95%) | All cores (~95%) |

#### Tradeoffs: When to Use Polars vs. Pandas
- **Use Polars when:** Performance, memory efficiency, multi-core scaling, >500 MB datasets, or clean SQL-like expression pipelines matter.
- **Stick to Pandas (or convert at the boundary with `df.to_pandas()`) when:** A downstream library strictly requires a `pd.DataFrame` (e.g., `statsmodels`, `seaborn` older versions, or legacy internal codebases). Note: `scikit-learn` 1.4+ and `plotly` natively accept Polars DataFrames!

---

### (f) Heavily Commented Runnable Examples

#### Example 1: `DataFrame` vs `LazyFrame`, `scan_parquet`, `scan_csv` & `.explain()`

```python
import tempfile
from pathlib import Path
import polars as pl

with tempfile.TemporaryDirectory() as tmp:
    pq_path = Path(tmp) / "events.parquet"

    # Create and save a sample Parquet file
    pl.DataFrame({
        "event_id": [1, 2, 3, 4, 5],
        "region": ["US", "EU", "US", "APAC", "US"],
        "amount": [120.0, 45.0, 300.0, 80.0, 25.0],
        "unused_blob": ["x" * 100] * 5,
    }).write_parquet(pq_path)

    # LAZY: Nothing is read from disk yet!
    lazy_query = (
        pl.scan_parquet(pq_path)
        .filter(pl.col("region") == "US")
        .group_by("region")
        .agg(
            total_amt=pl.col("amount").sum(),
            tx_count=pl.len(),
        )
    )

    # Inspect the optimized physical plan: notice projection [region, amount] & predicate pushdown!
    print("=== OPTIMIZED QUERY PLAN ===")
    print(lazy_query.explain(optimized=True))

    # Execute in Rust
    result_df = lazy_query.collect()
    print("\n=== RESULT ===")
    print(result_df)
```

#### Example 2: The Expression API (`pl.col`, `with_columns`, `select`, Selectors)

In Polars, **expressions are composable ASTs** executed in parallel across columns inside `select()` or `with_columns()`.

```python
import polars as pl
import polars.selectors as cs

df = pl.DataFrame({
    "order_id": [101, 102, 103],
    "price": [25.0, 40.0, 15.0],
    "qty": [2, 3, 5],
    "tax_rate": [0.08, 0.10, 0.05],
    "customer": ["alice", "bob", "charlie"],
})

# 1. Parallel column creation in a single with_columns() call
enriched = df.with_columns(
    subtotal=(pl.col("price") * pl.col("qty")),
    customer_upper=pl.col("customer").str.to_uppercase(),
).with_columns(
    # Subsequent with_columns can reference 'subtotal' created above!
    total=(pl.col("subtotal") * (1.0 + pl.col("tax_rate"))).round(2),
)
print("Enriched:\n", enriched)

# 2. Polars Selectors (cs) — operate on all numeric or string columns at once!
scaled = df.select(
    cs.by_name("order_id"),
    (cs.float() * 100).name.suffix("_cents"),
    cs.string().str.to_titlecase(),
)
print("\nSelectors output:\n", scaled)
```

#### Example 3: Conditionals & Nested Types (`pl.when/then/otherwise`, `List`, `Struct`)

```python
import polars as pl

df = pl.DataFrame({
    "user": ["Alice", "Bob", "Clara"],
    "spend": [1200.0, 350.0, 50.0],
    "tags": ["vip,cloud,ml", "cloud,api", "free"],
})

out = df.with_columns(
    # 1. Vectorized CASE WHEN
    tier=(
        pl.when(pl.col("spend") >= 1000)
        .then(pl.lit("Enterprise"))
        .when(pl.col("spend") >= 200)
        .then(pl.lit("Pro"))
        .otherwise(pl.lit("Starter"))
    ),
    # 2. Native Arrow List column via .str.split() + .list.* operations
    tag_list=pl.col("tags").str.split(","),
).with_columns(
    tag_count=pl.col("tag_list").list.len(),
    has_ml=pl.col("tag_list").list.contains("ml"),
    # 3. Native Arrow Struct (like a typed nested JSON object!)
    profile=pl.struct(["user", "spend"]),
)
print(out)

# Explode list column (1 row per tag)
print("\nExploded tags:\n", out.select("user", "tag_list").explode("tag_list"))
```

---
#### Example 4: Window Functions (`.over()` SQL `PARTITION BY` + `ORDER BY`)

In Polars, `.over()` replaces Pandas `groupby().transform()` and Spark `Window.partitionBy().orderBy()` in a single clean expression!

```python
import polars as pl

trades = pl.DataFrame({
    "desk": ["Rates", "Rates", "Rates", "FX", "FX"],
    "day": [1, 2, 3, 1, 2],
    "pnl": [100.0, -40.0, 220.0, 50.0, 150.0],
})

windowed = trades.with_columns(
    desk_total_pnl=pl.col("pnl").sum().over("desk"),
    desk_cum_pnl=pl.col("pnl").cum_sum().over("desk", order_by="day"),
    desk_rank=pl.col("pnl").rank(descending=True).over("desk"),
    prev_day_pnl=pl.col("pnl").shift(1).over("desk", order_by="day"),
)
print(windowed)
```

#### Example 5: Joins (`join`, `join_asof`), `group_by` & `group_by_dynamic`

```python
from datetime import datetime, timedelta
import polars as pl

# 1. Standard Hash Join
orders = pl.DataFrame({"order_id": [1, 2, 3], "cust_id": [10, 20, 10], "amt": [50.0, 80.0, 120.0]})
custs = pl.DataFrame({"cust_id": [10, 20], "tier": ["Gold", "Silver"]})
print("Left Join:\n", orders.join(custs, on="cust_id", how="left"))

# 2. Time-series group_by_dynamic (tumbling 15-minute windows)
base = datetime(2026, 5, 1, 9, 0, 0)
ticks = pl.DataFrame({
    "ts": [base + timedelta(minutes=m) for m in [1, 5, 14, 16, 28, 32]],
    "symbol": ["NVDA"] * 6,
    "price": [900.0, 902.5, 901.0, 905.0, 908.0, 906.5],
}).sort("ts")

ohlc = ticks.group_by_dynamic("ts", every="15m", group_by="symbol").agg(
    open=pl.col("price").first(),
    high=pl.col("price").max(),
    low=pl.col("price").min(),
    close=pl.col("price").last(),
    ticks=pl.len(),
)
print("\n15-Min OHLC Bars:\n", ohlc)
```

#### Example 6: Streaming Out-of-Core Execution (`sink_parquet`, `collect(engine="streaming")`)

```python
import tempfile
from pathlib import Path
import polars as pl

with tempfile.TemporaryDirectory() as tmp:
    src = Path(tmp) / "raw_100k.parquet"
    dst = Path(tmp) / "agg_out.parquet"

    # Generate 100k rows
    pl.DataFrame({
        "sensor_id": [f"S-{i % 50:02d}" for i in range(100_000)],
        "temp_c": [20.0 + (i % 35) * 0.5 for i in range(100_000)],
    }).write_parquet(src)

    # Stream from disk -> aggregate -> sink directly to Parquet without full RAM materialization
    (
        pl.scan_parquet(src)
        .filter(pl.col("temp_c") > 25.0)
        .group_by("sensor_id")
        .agg(
            avg_temp=pl.col("temp_c").mean(),
            max_temp=pl.col("temp_c").max(),
            alerts=pl.len(),
        )
        .sink_parquet(dst)
    )

    print("Streamed Parquet output sample:\n", pl.read_parquet(dst).head(5))
```

#### Example 7: Complete Pandas-to-Polars Migration Guide

| Operation | Pandas | Polars |
| :--- | :--- | :--- |
| **Row Index** | `df.set_index("id")`, `.loc[]` | **No Index!** Just columns + `.filter(pl.col("id") == ...)` |
| **Mutate / Add Col** | `df["c"] = df["a"] + df["b"]` | `df = df.with_columns((pl.col("a") + pl.col("b")).alias("c"))` |
| **In-place mutation** | `inplace=True` (discouraged) | **Immutable!** Always reassign `df = df.filter(...)` |
| **Filter rows** | `df[(df["a"] > 5) & (df["b"] == "x")]` | `df.filter((pl.col("a") > 5) & (pl.col("b") == "x"))` |
| **GroupBy + Window** | `df.groupby("g")["x"].transform("mean")` | `df.with_columns(pl.col("x").mean().over("g"))` |
| **Conditional** | `np.where(cond, a, b)` | `pl.when(cond).then(a).otherwise(b)` |
| **String ops** | `df["s"].str.lower()` | `pl.col("s").str.to_lowercase()` |
| **Custom Python UDF** | `df["x"].apply(fn)` | Avoid `map_elements()`! Compose native `pl.Expr` instead |
| **Convert at boundary** | `pl.from_pandas(pdf)` | `df.to_pandas()` |

---
---

## 🛠️ 1.5 Advanced Polars Expressions, SQL Context, Schema Validation & Production Pitfalls

### 1. `pl.SQLContext`: Run ANSI SQL Directly on `DataFrame` & `LazyFrame`
Java engineers coming from **Spark SQL** or **JDBC** can execute standard SQL queries directly against Polars `LazyFrame`s — and Polars still compiles the SQL into the same **optimized Rust + Arrow query plan**!

```python
import polars as pl

orders_lf = pl.LazyFrame({
    "order_id": [1, 2, 3, 4],
    "cust_id": [10, 20, 10, 30],
    "amount": [150.0, 45.0, 320.0, 90.0],
})
customers_lf = pl.LazyFrame({
    "cust_id": [10, 20, 30],
    "tier": ["Enterprise", "Starter", "Pro"],
})

ctx = pl.SQLContext(orders=orders_lf, customers=customers_lf)
sql_result = ctx.execute("""
    SELECT
        c.tier,
        COUNT(o.order_id) AS order_cnt,
        SUM(o.amount) AS total_revenue
    FROM orders o
    LEFT JOIN customers c ON o.cust_id = c.cust_id
    WHERE o.amount >= 50.0
    GROUP BY c.tier
    ORDER BY total_revenue DESC
""").collect()

print("SQLContext Result:\n", sql_result)
```

### 2. JSON Decoding, Regex Group Extraction & Temporal Truncation
Polars parses nested JSON strings and regex capture groups natively in Rust without `json.loads()` or Python `re`:

```python
import polars as pl

raw = pl.DataFrame({
    "ts": ["2026-07-01T10:14:22Z", "2026-07-01T10:47:05Z"],
    "payload": ['{"user": "u1", "latency": 24}', '{"user": "u2", "latency": 118}'],
    "path": ["/api/v2/orders/991", "/api/v2/users/42"],
})

parsed = raw.with_columns(
    # 1. Parse ISO-8601 UTC string & truncate to 30-minute buckets
    bucket=pl.col("ts").str.to_datetime(time_zone="UTC").dt.truncate("30m"),
    # 2. Decode JSON string into a typed Arrow Struct in Rust!
    meta=pl.col("payload").str.json_decode(
        dtype=pl.Struct({"user": pl.String, "latency": pl.Int64})
    ),
    # 3. Extract multiple regex capture groups into a Struct
    route=pl.col("path").str.extract_groups(r"^/api/v2/(?P<resource>\w+)/(?P<id>\d+)$"),
).unnest("meta", "route")

print(parsed.select("bucket", "user", "latency", "resource", "id"))
```

### 3. Dynamic Expressions, `pivot` & `unpivot` (Wide ↔ Long)
Because `pl.Expr` objects are plain Python values, you can generate dozens of parallel column transformations using list comprehensions — Polars executes all of them concurrently across CPU cores:

```python
import polars as pl

metrics = pl.DataFrame({
    "service": ["auth", "billing", "search"],
    "p50_ms": [12.0, 28.0, 45.0],
    "p99_ms": [48.0, 120.0, 210.0],
})

# 1. Generate parallel expressions dynamically (e.g., convert ms -> seconds)
latency_cols = ["p50_ms", "p99_ms"]
in_seconds = metrics.with_columns([
    (pl.col(c) / 1000.0).alias(c.replace("_ms", "_sec"))
    for c in latency_cols
])
print("Dynamic expressions:\n", in_seconds)

# 2. unpivot (wide -> long, formerly .melt())
long_df = metrics.unpivot(index="service", on=["p50_ms", "p99_ms"], variable_name="percentile", value_name="ms")
print("\nUnpivoted (tidy):\n", long_df)

# 3. pivot (long -> wide)
wide_df = long_df.pivot(on="percentile", index="service", values="ms")
print("\nPivoted back:\n", wide_df)
```

### 4. Schema Contracts (`pl.Schema`), `strict` Casting & Zero-Copy Arrow Interop
In production ETLs, silent schema drift breaks downstream ML models. Polars provides explicit `pl.Schema` validation and zero-copy conversion to PyArrow and NumPy:

```python
import polars as pl

expected_schema = pl.Schema({
    "id": pl.Int64,
    "score": pl.Float32,
    "active": pl.Boolean,
})

df = pl.DataFrame({"id": ["1", "2"], "score": [0.95, 0.88], "active": [True, False]})
# Enforce exact schema & cast (raises InvalidOperationError if unparseable when strict=True)
validated = df.cast(expected_schema, strict=True)
print("Validated Schema:", validated.schema)

# Zero-copy Arrow Table export (for PyArrow / DuckDB / Parquet)
arrow_tbl = validated.to_arrow()
print("Zero-copy Arrow schema:", arrow_tbl.schema)
```

### 5. Partitioned Parquet Output, `upsample` Time-Series & `join_where` (Non-Equi Joins)
Polars supports **Hive-partitioned Parquet writes** (`partition_by=["year", "region"]`), regular time-grid **`upsample`** (filling missing timestamps with `forward_fill`), and **non-equi inequality joins (`join_where`)** (e.g., matching transactions that fall inside a promotional `[start_ts, end_ts]` window):

```python
from datetime import datetime, timedelta
import tempfile
from pathlib import Path
import polars as pl

# 1. Non-equi interval join (join_where): match orders to active promo campaigns!
orders = pl.DataFrame({
    "order_id": [1, 2, 3],
    "order_ts": [datetime(2026, 5, 2), datetime(2026, 5, 10), datetime(2026, 5, 20)],
    "amt": [100.0, 200.0, 150.0],
})
promos = pl.DataFrame({
    "promo_name": ["MAY_FLASH", "MEMORIAL_SALE"],
    "start_ts": [datetime(2026, 5, 1), datetime(2026, 5, 18)],
    "end_ts": [datetime(2026, 5, 5), datetime(2026, 5, 22)],
    "discount": [0.10, 0.20],
})

matched_promos = orders.join_where(
    promos,
    pl.col("order_ts") >= pl.col("start_ts"),
    pl.col("order_ts") <= pl.col("end_ts"),
)
print("Non-equi join_where result:\n", matched_promos)

# 2. Time-series upsample + forward_fill for sparse sensor ticks
sparse_ticks = pl.DataFrame({
    "ts": [datetime(2026, 5, 1, 9, 0), datetime(2026, 5, 1, 9, 2)],
    "temp": [22.5, 23.1],
}).sort("ts")

dense_ticks = sparse_ticks.upsample(time_column="ts", every="1m").with_columns(
    pl.col("temp").forward_fill()
)
print("\nUpsampled 1-minute grid:\n", dense_ticks)

# 3. Hive-partitioned Parquet write
with tempfile.TemporaryDirectory() as tmp:
    out_dir = Path(tmp) / "lake"
    pl.DataFrame({"region": ["us", "eu", "us"], "val": [1, 2, 3]}).write_parquet(
        out_dir, partition_by=["region"]
    )
    print("\nHive partitions created:", [p.name for p in out_dir.iterdir()])
```

### 6. `list.*` & `arr.*` Expressions, `coalesce`, and `fold` / `horizontal` Aggregations
In Polars, row-wise horizontal operations across multiple columns (`pl.max_horizontal`, `pl.sum_horizontal`, `pl.coalesce`) execute in compiled Rust without Python loops:

```python
import polars as pl

df = pl.DataFrame({
    "primary_email": [None, "bob@corp.com", None],
    "backup_email": ["alice@gmail.com", None, None],
    "score_q1": [80, 90, 70],
    "score_q2": [85, 88, 95],
    "score_q3": [92, 84, 88],
})

out = df.with_columns(
    # First non-null email across columns
    contact_email=pl.coalesce(["primary_email", "backup_email", pl.lit("missing@example.com")]),
    # Horizontal row-wise max & mean across multiple columns
    best_score=pl.max_horizontal("score_q1", "score_q2", "score_q3"),
    avg_score=pl.mean_horizontal("score_q1", "score_q2", "score_q3").round(1),
)
print(out.select("contact_email", "best_score", "avg_score"))
```

### 7. Complete Apache Spark (`Dataset<Row>`) $\to$ Polars Reference

| Operation | Apache Spark (Java `Dataset<Row>`) | Python (`polars`) |
| :--- | :--- | :--- |
| **Scan Parquet** | `spark.read().parquet("data/*.parquet")` | `pl.scan_parquet("data/*.parquet")` |
| **Select / Project** | `df.select(col("a"), col("b").plus(1))` | `lf.select(pl.col("a"), pl.col("b") + 1)` |
| **Add Column** | `df.withColumn("c", col("a").multiply(2))` | `lf.with_columns((pl.col("a") * 2).alias("c"))` |
| **Filter** | `df.filter(col("age").gt(18))` | `lf.filter(pl.col("age") > 18)` |
| **GroupBy + Agg** | `df.groupBy("dept").agg(sum("sal"), count("*"))` | `lf.group_by("dept").agg(pl.col("sal").sum(), pl.len())` |
| **Window Function** | `avg("sal").over(Window.partitionBy("dept"))` | `pl.col("sal").mean().over("dept")` |
| **Case When** | `when(col("x").gt(0), "pos").otherwise("neg")` | `pl.when(pl.col("x") > 0).then(pl.lit("pos")).otherwise(pl.lit("neg"))` |
| **Explode Array** | `df.withColumn("tag", explode(col("tags")))` | `df.explode("tags")` |
| **Explain Plan** | `df.explain(true)` | `lf.explain(optimized=True)` |
| **Execute / Sink** | `df.write().parquet("out/")` | `lf.sink_parquet("out.parquet")` |

### 8. Top 10 Java-to-Polars Production Pitfalls

| # | Pitfall | Why It Happens | Production Fix |
| :--- | :--- | :--- | :--- |
| 1 | **Calling `map_elements()` (Python UDF)** | Acquires the GIL and runs row-by-row in Python (~50× slower) | Compose native `pl.col(...)` / `pl.when(...)` expressions |
| 2 | **Expecting Pandas `Index` / `.loc[]`** | Polars has no row index; all keys are regular columns | Use `.filter(pl.col("id") == ...)` |
| 3 | **Forgetting Reassignment (Immutability)** | `df.filter(...)` returns a new `DataFrame`, does not mutate `df` | Always assign: `df = df.filter(...)` |
| 4 | **`null` vs `NaN` Distinction** | In Polars, `null` is missing (`is_null()`), `NaN` is IEEE float (`is_nan()`) | Call `.fill_nan(None)` after NumPy imports if needed |
| 5 | **Unsorted `join_asof` / `group_by_dynamic`** | Time-series joins/windows require sorted join keys | Always call `.sort("ts")` (or `.sort(["by_col", "ts"])`) first |
| 6 | **Referencing New Column in Same `with_columns`** | All expressions in one `with_columns(...)` run in parallel | Chain a second `.with_columns(...)` for dependent columns |
| 7 | **Using `pl.read_parquet` Instead of `scan_parquet`** | Eager read disables predicate & projection pushdown | Always start pipelines with `pl.scan_parquet(...)` |
| 8 | **Calling `len(lf)` on a `LazyFrame`** | `LazyFrame` hasn't executed yet (`TypeError`) | Use `pl.len()` inside `.select()` / `.agg()` |
| 9 | **String Literals vs Column Names** | `pl.col("a") + "foo"` treats `"foo"` as a column name! | Wrap constants in `pl.lit("foo")` |
| 10 | **Collecting Huge Results Before Filtering** | `.collect().filter(...)` materializes full table in RAM | Put `.filter(...)` *before* `.collect()` or use `.sink_parquet()` |

---

## 🚀 2. Final Real-Time Project: High-Throughput IoT Telemetry & Anomaly Detection Pipeline

### Project Overview & Architecture
In industrial IoT & observability platforms, millions of sensor readings arrive continuously across partitioned Parquet/CSV files. Using **Polars LazyFrame + Streaming**, we build an out-of-core telemetry pipeline that:
1. **Scans multi-file partitioned Parquet telemetry** (`pl.scan_parquet("telemetry_*.parquet")`) with **Predicate & Projection Pushdown** (ignoring unused metadata blobs and out-of-window sensors).
2. **Joins Maintenance Windows** via `join_asof` so sensors undergoing scheduled calibration are flagged and excluded from false-positive paging.
3. **Computes Rolling Z-Score Anomalies** per `device_id` using `.rolling_mean()` / `.rolling_std()` inside `.over("device_id", order_by="ts")` + `pl.when().then().otherwise()` severity classification (`CRITICAL`, `WARN`, `OK`).
4. **Aggregates 5-Minute Tumbling Windows** with `group_by_dynamic` and streams the final anomaly report directly to disk via `sink_parquet`.

```mermaid
 flowchart LR
    classDef src fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef op fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef out fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    TEL["Partitioned Parquet Telemetry"]:::src -->|"scan_parquet (Lazy) / Predicate + Projection Pushdown"| FILT["Filter active regions & valid voltages"]:::op
    MAINT["Maintenance Log Parquet"]:::src -->|"scan_parquet"| JOIN["join_asof (by device_id)"]:::op
    FILT --> JOIN
    JOIN -->|".over('device_id', order_by='ts')"| ZSCORE["Rolling Mean/Std + Z-Score Anomaly Flag"]:::op
    ZSCORE --> SINK["sink_parquet('anomalies.parquet')"]:::out
    ZSCORE --> SUM["group_by_dynamic('5m') -> Summary Table"]:::out
```

### Complete Runnable Implementation

```python
"""
High-Throughput IoT Telemetry & Anomaly Detection Pipeline (Polars Lazy + Streaming)
------------------------------------------------------------------------------------
Demonstrates: multi-file scan_parquet, predicate/projection pushdown, .explain(),
join_asof, rolling window expressions with .over(), group_by_dynamic, and sink_parquet.
"""

from __future__ import annotations

from datetime import datetime, timedelta
import tempfile
import time
from pathlib import Path
import numpy as np
import polars as pl


def generate_iot_partitions(base_dir: Path, n_files: int = 4, rows_per_file: int = 25_000) -> Path:
    """Create multi-file Parquet telemetry partitions + maintenance log."""
    rng = np.random.default_rng(2026)
    start_ts = datetime(2026, 6, 1, 0, 0, 0)
    devices = [f"DEV-{i:03d}" for i in range(1, 21)]
    regions = ["us-east", "eu-west", "ap-south"]

    for part_idx in range(n_files):
        offset_sec = part_idx * 3600
        ts_offsets = rng.integers(0, 3600, size=rows_per_file)
        temps = rng.normal(loc=65.0, scale=4.0, size=rows_per_file)

        # Inject 0.5% thermal runaway spikes
        spike_mask = rng.random(rows_per_file) < 0.005
        temps[spike_mask] += rng.uniform(20.0, 35.0, size=spike_mask.sum())

        df = pl.DataFrame({
            "ts": [start_ts + timedelta(seconds=int(offset_sec + s)) for s in ts_offsets],
            "device_id": rng.choice(devices, size=rows_per_file),
            "region": rng.choice(regions, size=rows_per_file),
            "temp_c": temps.round(2),
            "voltage": rng.normal(loc=220.0, scale=2.0, size=rows_per_file).round(2),
            "raw_firmware_blob": ["fw_v2.4.1_ok"] * rows_per_file,  # Unused column (pruned by projection pushdown!)
        }).sort(["device_id", "ts"])
        df.write_parquet(base_dir / f"telemetry_part_{part_idx}.parquet")

    # Maintenance log: DEV-003 had calibration at hour 1, DEV-007 at hour 2
    maint_df = pl.DataFrame({
        "device_id": ["DEV-003", "DEV-007"],
        "maint_ts": [start_ts + timedelta(hours=1), start_ts + timedelta(hours=2)],
        "maint_type": ["CALIBRATION", "FIRMWARE_FLASH"],
    }).sort(["device_id", "maint_ts"])
    maint_path = base_dir / "maintenance.parquet"
    maint_df.write_parquet(maint_path)
    return maint_path


def build_anomaly_pipeline(telemetry_glob: str, maint_path: Path) -> pl.LazyFrame:
    """Construct the lazy Polars DAG for anomaly detection."""
    telemetry_lf = (
        pl.scan_parquet(telemetry_glob)
        # Predicate pushdown: only inspect us-east & eu-west, and valid sensor readings
        .filter(
            pl.col("region").is_in(["us-east", "eu-west"])
            & pl.col("voltage").is_between(180.0, 260.0)
        )
        # Projection pushdown: raw_firmware_blob is never selected, so never read from disk!
        .select(["ts", "device_id", "region", "temp_c", "voltage"])
        .sort(["device_id", "ts"])
    )

    maint_lf = pl.scan_parquet(maint_path).sort(["device_id", "maint_ts"])

    # Flag readings within 15 minutes after a maintenance event
    joined_lf = telemetry_lf.join_asof(
        maint_lf,
        left_on="ts",
        right_on="maint_ts",
        by="device_id",
        strategy="backward",
        tolerance=timedelta(minutes=15),
    ).with_columns(
        in_maintenance=pl.col("maint_type").is_not_null()
    )

    # Compute per-device baseline & z-score using .over()
    scored_lf = joined_lf.with_columns(
        dev_mean_temp=pl.col("temp_c").mean().over("device_id"),
        dev_std_temp=pl.col("temp_c").std().over("device_id"),
    ).with_columns(
        z_score=((pl.col("temp_c") - pl.col("dev_mean_temp")) / pl.col("dev_std_temp")).round(2)
    ).with_columns(
        severity=(
            pl.when(pl.col("in_maintenance"))
            .then(pl.lit("SUPPRESSED_MAINT"))
            .when(pl.col("z_score") >= 4.0)
            .then(pl.lit("CRITICAL"))
            .when(pl.col("z_score") >= 3.0)
            .then(pl.lit("WARN"))
            .otherwise(pl.lit("OK"))
        )
    )
    return scored_lf


def main() -> None:
    t0 = time.perf_counter()
    print("=" * 72)
    print("HIGH-THROUGHPUT IoT TELEMETRY & ANOMALY DETECTION PIPELINE (POLARS)")
    print("=" * 72)

    with tempfile.TemporaryDirectory() as tmp:
        base_dir = Path(tmp)
        maint_path = generate_iot_partitions(base_dir, n_files=4, rows_per_file=25_000)
        telemetry_glob = str(base_dir / "telemetry_part_*.parquet")

        lf = build_anomaly_pipeline(telemetry_glob, maint_path)

        print("\n1. Optimized Query Plan (Predicate + Projection Pushdown):")
        print(lf.explain(optimized=True))

        # Stream anomalous events directly to Parquet
        anomalies_pq = base_dir / "anomalies_only.parquet"
        (
            lf.filter(pl.col("severity").is_in(["CRITICAL", "WARN"]))
            .sink_parquet(anomalies_pq)
        )

        # Collect 15-minute tumbling window summary per region
        summary_df = (
            lf.sort("ts")
            .group_by_dynamic("ts", every="15m", group_by="region")
            .agg(
                readings=pl.len(),
                avg_temp=pl.col("temp_c").mean().round(2),
                critical_alerts=(pl.col("severity") == "CRITICAL").sum(),
                warn_alerts=(pl.col("severity") == "WARN").sum(),
            )
            .collect(engine="streaming")
        )

        elapsed_ms = (time.perf_counter() - t0) * 1000.0
        anomalies_df = pl.read_parquet(anomalies_pq)
        print(f"\n2. Detected {len(anomalies_df)} anomalies (streamed to {anomalies_pq.name}):")
        print(anomalies_df.head(6))

        print("\n3. 15-Minute Regional Telemetry Summary (first 6 windows):")
        print(summary_df.head(6))
        print(f"\nCompleted 100,000-row multi-partition pipeline in {elapsed_ms:.1f} ms.")


if __name__ == "__main__":
    main()
```

### Key Takeaways for Java Engineers
- **Default to `pl.scan_parquet` / `LazyFrame`** instead of `pl.read_parquet` / `DataFrame` — you get predicate pushdown, projection pushdown, and multi-core Rust execution for free.
- **Think in `.over()` and `pl.when().then().otherwise()`** rather than UDFs (`map_elements()`), which fall back to single-threaded Python and kill performance.

---

---

## Low-Level Internals: Arrow Columnar Buffers, Query Optimizer, `rayon`, and Streaming

### 1. Apache Arrow Memory Layout (`Validity Bitmap`, `Offsets`, and `Utf8View`)

Polars is written in Rust on top of a custom Apache Arrow implementation (`polars-arrow`). Unlike row-oriented memory (Java `List<Record>`) or Pandas `object` arrays of `PyObject*` pointers, every Polars `Series` is a sequence of contiguous **Arrow buffers**:

```mermaid
flowchart TD
    classDef buf fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc

    subgraph ARROW["Arrow String / Binary Column (e.g., ['aws', None, 'gcp'])"]
        VB["Validity Bitmap: [ 1, 0, 1 ] (1 bit per row; 0 = SQL NULL)"]:::buf
        OB["Offsets Buffer: [ 0, 3, 3, 6 ] (i64 byte offsets)"]:::buf
        DB["Data Buffer: b'awsgcp' (single contiguous UTF-8 slab)"]:::buf
    end
```

In Polars 1.x+, strings use **`Utf8View` (Arrow StringView)**:
- Each row has a fixed **16-byte view slot**: `[4B length | 4B inline prefix | 8B buffer_idx+offset]` (or 12 bytes inline if `len <= 12`).
- **Why this is huge**: Short strings (`"US"`, `"PAID"`, `"ERROR"`) fit **inline** without pointer chasing, and filtering `col == "CRITICAL"` compares the 4-byte integer prefix first before ever touching the heap buffer!

---

### 2. Catalyst-Style Logical Plan Optimizer (`LazyFrame`)

When you build a `LazyFrame` pipeline, Polars constructs an **IR (Intermediate Representation) DAG** and runs multiple optimization passes before touching a single byte of data:

1. **Projection Pushdown**: Walks the plan top-down to find the exact subset of columns actually used in the final output, instructing `PARQUET SCAN` to skip reading all other columns from disk.
2. **Predicate Pushdown**: Pushes `.filter()` expressions down into the scan node. On Parquet files, Polars reads **row-group min/max statistics** and skips entire multi-megabyte row groups that cannot match!
3. **Slice Pushdown**: Pushes `.head(100)` / `.limit(100)` down to stop reading once 100 matching rows are produced.
4. **Common Subplan Elimination (CSE)**: Detects identical sub-plans (especially in `pl.collect_all([lf1, lf2])`) and executes the shared scan/join once.
5. **Expression Simplification**: Constant folding (`1 + 2` $\to$ `3`), algebraic identities, and `type_coercion`.

---

### 3. Rust `rayon` Work-Stealing Thread Pool & Morsel-Driven Parallelism

Polars never touches the Python GIL during expression evaluation, joins, or aggregations:
- It runs on Rust's **`rayon` work-stealing thread pool** (defaulting to the number of physical/logical CPU cores, configurable via `POLARS_MAX_THREADS`).
- Large DataFrames are split into **morsels** (~50,000 rows per chunk). Idle worker threads steal morsels from busy threads' local deques.
- `group_by` and `join` use **lock-free thread-local partitioned hash tables** that merge in a fast final pass—scaling nearly linearly to 64+ cores.

---

### 4. Streaming Out-of-Core Execution (`engine="streaming"` & `sink_parquet`)

In-memory execution materializes intermediate `DataFrame`s in RAM. When datasets exceed RAM (e.g., 100 GB Parquet on a 16 GB container):
- `lf.collect(engine="streaming")` and `lf.sink_parquet("out.parquet")` execute the plan as a **pipelined stream of morsels** with bounded memory.
- **Pipelined (Streaming-Native)**: `scan_parquet`, `filter`, `with_columns`, `select`, `group_by` (partitioned), `sink_parquet`, `sink_ndjson`.
- **Pipeline Breakers (May Spill or Buffer)**: Global `sort()`, `join_asof()`, and `unique(maintain_order=True)`. Avoid unnecessary `.sort()` on 100M-row pipelines unless required!

---

## Complete Reference Tables

### Table 1: Polars Arrow Data Types & Memory Characteristics

| Polars Type | Backing Storage | Null Representation | Key Engineering Note |
| :--- | :--- | :--- | :--- |
| `pl.Int64` / `pl.Int32` | Contiguous `i64`/`i32` buffer | 1-bit validity bitmap | No float upcasting on `null`! |
| `pl.Float64` / `pl.Float32` | Contiguous IEEE-754 buffer | Validity bitmap (`null`) **+ `NaN`** | `null != NaN`; use `.fill_nan(None)` |
| `pl.String` (`Utf8View`) | 16B inline/prefix views + UTF-8 slabs | 1-bit validity bitmap | Zero `PyObject*` heap overhead |
| `pl.Enum(["a", "b"])` | `u8`/`u16`/`u32` integer codes | Validity bitmap | **Preferred** over `Categorical` when categories are known |
| `pl.Categorical` | Integer codes + local/global `StringCache` | Validity bitmap | Requires `pl.StringCache()` for cross-DF joins |
| `pl.List(T)` | Offsets buffer + flat child `Series` | Validity bitmap | Process via `.list.eval(pl.element()...)` |
| `pl.Struct({...})` | Zero-copy bundle of child `Series` | Validity bitmap | Access fields via `.struct.field("x")` or `.unnest()` |

### Table 2: Polars vs Pandas Mental Model Translation

| Concept | Pandas | Polars | Why Polars Differs |
| :--- | :--- | :--- | :--- |
| Row Index | `df.index` (`MultiIndex`, `DatetimeIndex`) | **None** (pure integer row position) | Eliminates index alignment bugs & memory overhead |
| Missing Values | `NaN` / `None` / `pd.NA` (mixed) | `null` (missing) vs `NaN` (IEEE float) | Clean separation; `mean()` skips `null`, propagates `NaN` |
| Mutation | In-place or CoW | **Immutable** (returns new `DataFrame`) | Safe multi-threaded sharing of Arrow buffers |
| Row Iteration | `iterrows()` / `apply(axis=1)` | **Expressions** (`pl.when()`, `.over()`) | Never use `map_elements()` in hot paths |
| Execution | Eager | **Lazy** (`scan_*` + `collect()`) | Enables projection/predicate pushdown & CSE |

### Table 3: Streaming & Sink Support Matrix

| Operator / Sink | Streaming Support | Memory Behavior |
| :--- | :--- | :--- |
| `scan_parquet` / `scan_ndjson` / `scan_csv` | **Full** | Reads in bounded row-group / byte chunks |
| `filter` / `select` / `with_columns` | **Full** | Stateless per-morsel SIMD transform |
| `group_by().agg()` | **Full** (Out-of-Core) | Hash-partitioned with disk spill if needed |
| `sink_parquet()` / `sink_ipc()` / `sink_csv()` | **Full** | Writes directly to disk without collecting to RAM |
| `sort()` | **Out-of-core / Buffered** | Expensive on 100M+ rows; avoid unless needed |

---

## 20 Technical Deep-Dive Scenarios

### Scenario 1: Auditing Query Plans with `explain(optimized=True)`

Always inspect the optimized query plan before running a heavy pipeline to confirm `PARQUET SCAN` shows `SELECTION` (predicate pushdown) and `PROJECT` (projection pushdown).

```python
import polars as pl


def inspect_plan(parquet_glob: str) -> str:
    lf = (
        pl.scan_parquet(parquet_glob)
        .filter(pl.col("country") == "US")
        .select(["user_id", "amount"])
        .group_by("user_id")
        .agg(pl.col("amount").sum())
    )
    return lf.explain(optimized=True)
```

### Scenario 2: Out-of-Core Streaming ETL (`scan_parquet` $\to$ `sink_parquet`)

Process a 100 GB dataset in a 4 GB container by streaming morsels directly from disk to disk without ever materializing the full table in RAM.

```python
from pathlib import Path
import polars as pl


def stream_filter_and_enrich(in_glob: str, out_path: Path) -> None:
    (
        pl.scan_parquet(in_glob)
        .filter(pl.col("status") == "COMPLETED")
        .with_columns(
            net_usd=(pl.col("amount_cents") / 100.0) * pl.col("fx_rate")
        )
        .select(["order_id", "user_id", "net_usd", "created_at"])
        .sink_parquet(out_path, compression="zstd")
    )
```

### Scenario 3: `pl.Enum` vs `pl.Categorical` (`StringCache` Pitfall)

`pl.Enum` fixes the category mapping at schema definition time, enabling instant zero-cost joins and comparisons without `pl.StringCache()`.

```python
import polars as pl

STATUS_ENUM = pl.Enum(["PENDING", "PAID", "FAILED", "REFUNDED"])


def enforce_enum_schema(df: pl.DataFrame) -> pl.DataFrame:
    # Raises InvalidOperationError if an unexpected status appears!
    return df.with_columns(pl.col("status").cast(STATUS_ENUM))
```

### Scenario 4: `null` vs `NaN` Trap in Numerical Aggregations

In Polars, `NaN` is an IEEE-754 floating-point value (not SQL `NULL`). `pl.col("x").mean()` ignores `null`, **but `NaN` poisons the entire mean to `NaN`**!

```python
import polars as pl


def sanitize_float_nans(df: pl.DataFrame) -> pl.DataFrame:
    # Convert IEEE NaN -> SQL null so aggregations & fill_null() behave as expected
    return df.with_columns(
        pl.col(pl.Float64, pl.Float32).fill_nan(None)
    ).with_columns(
        pl.col("score").fill_null(pl.col("score").median())
    )
```

### Scenario 5: Window Functions (`.over()`) with `order_by` & Partitioned Ranks

Compute per-user running totals, prior-event lags, and top-1 ranks in parallel without `group_by` + `join`.

```python
import polars as pl


def add_user_session_features(df: pl.DataFrame) -> pl.DataFrame:
    return df.with_columns(
        prev_ts=pl.col("ts").shift(1).over("user_id", order_by="ts"),
        cum_spend=pl.col("amount").cum_sum().over("user_id", order_by="ts"),
        spend_rank=pl.col("amount").rank("dense", descending=True).over("user_id"),
    )
```

### Scenario 6: `group_by_dynamic()` Tumbling & Sliding Time Windows

Aggregate irregular event streams into exact 15-minute tumbling windows per `region` (requires `ts` sorted within groups or globally).

```python
import polars as pl


def aggregate_15m_windows(lf: pl.LazyFrame) -> pl.LazyFrame:
    return (
        lf.sort("ts")
        .group_by_dynamic("ts", every="15m", period="15m", group_by="region", closed="left")
        .agg(
            events=pl.len(),
            p95_latency=pl.col("latency_ms").quantile(0.95),
            error_rate=(pl.col("status_code") >= 500).mean(),
        )
    )
```

### Scenario 7: `join_asof()` for Nearest/Backward Time-Series Alignment

Align each sensor reading to the most recent calibration event within a 10-minute lookback window.

```python
from datetime import timedelta
import polars as pl


def attach_latest_calibration(readings: pl.LazyFrame, calibrations: pl.LazyFrame) -> pl.LazyFrame:
    return readings.sort("ts").join_asof(
        calibrations.sort("cal_ts"),
        left_on="ts",
        right_on="cal_ts",
        by="sensor_id",
        strategy="backward",
        tolerance=timedelta(minutes=10),
    )
```

### Scenario 8: Vectorized `List` & `Struct` Processing (`.list.eval()` / `.unnest()`)

Process nested JSON arrays and structs natively in Rust without Python `map_elements()`.

```python
import polars as pl


def score_nested_items(df: pl.DataFrame) -> pl.DataFrame:
    # Compute sum of (price * qty) inside a List[Struct{price, qty}] column!
    return df.with_columns(
        order_total=pl.col("items").list.eval(
            pl.element().struct.field("price") * pl.element().struct.field("qty")
        ).list.sum()
    )
```

### Scenario 9: Column Selectors (`polars.selectors`) for Bulk Transformations

Apply rounding, null-filling, or regex-matched transformations across dozens of columns declaratively.

```python
import polars as pl
import polars.selectors as cs


def normalize_feature_table(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.with_columns(
        cs.float().fill_nan(None).round(4),
        cs.string().str.strip_chars().str.to_lowercase(),
        cs.starts_with("flag_").fill_null(False),
    )
```

### Scenario 10: `pl.collect_all()` for Common Subplan Elimination Across Multiple Outputs

When deriving two different reports from the same expensive `scan_parquet` + `join`, `pl.collect_all([lf1, lf2])` executes the shared scan/join **once** in parallel.

```python
import polars as pl


def build_dual_reports(parquet_path: str) -> tuple[pl.DataFrame, pl.DataFrame]:
    base = pl.scan_parquet(parquet_path).filter(pl.col("is_valid"))
    by_region = base.group_by("region").agg(pl.col("revenue").sum())
    by_tier = base.group_by("tier").agg(pl.len().alias("orders"))
    return tuple(pl.collect_all([by_region, by_tier]))  # type: ignore[return-value]
```



### Scenario 11: Zero-Copy Arrow & NumPy Interop (`to_arrow()`, `to_numpy(allow_copy=False)`)

Avoid serialization overhead when handing numeric feature matrices to PyTorch, XGBoost, or DuckDB.

```python
import numpy as np
import polars as pl


def extract_zero_copy_matrix(df: pl.DataFrame, feature_cols: list[str]) -> np.ndarray:
    # Single-chunk, null-free homogeneous float64 columns can export zero-copy
    sub = df.select(feature_cols).rechunk()
    return sub.to_numpy(order="fortran", allow_copy=False)
```

### Scenario 12: Hybrid SQL + Expression Pipelines with `pl.SQLContext`

Let SQL-native analysts register `LazyFrame`s in `pl.SQLContext` while keeping full lazy optimization and streaming execution.

```python
import polars as pl


def run_sql_over_lazy(orders_lf: pl.LazyFrame, users_lf: pl.LazyFrame) -> pl.DataFrame:
    ctx = pl.SQLContext(orders=orders_lf, users=users_lf)
    return ctx.execute(
        """
        SELECT u.country, COUNT(*) AS orders, SUM(o.amount) AS revenue
        FROM orders o
        JOIN users u ON o.user_id = u.user_id
        WHERE o.amount > 0
        GROUP BY u.country
        ORDER BY revenue DESC
        """
    ).collect()
```

### Scenario 13: `map_batches()` with NumPy/SciPy vs Row-by-Row `map_elements()`

When you genuinely need an external C library (e.g., `scipy.special.erf`), pass the entire Arrow/NumPy batch via `map_batches()` instead of invoking a Python lambda per row.

```python
import numpy as np
import polars as pl


def fast_batch_transform(df: pl.DataFrame) -> pl.DataFrame:
    return df.with_columns(
        log1p_amt=pl.col("amount").map_batches(
            lambda s: pl.Series(np.log1p(s.to_numpy())),
            return_dtype=pl.Float64,
        )
    )
```

### Scenario 14: Hive-Partitioned Parquet Scanning (`hive_partitioning=True`)

Reading `s3://lake/events/dt=2026-01-*/part-*.parquet` with `hive_partitioning=True` parses directory keys (`dt=...`) as virtual columns and prunes non-matching directories before opening any files.

```python
import polars as pl


def scan_hive_partitioned(root_glob: str) -> pl.LazyFrame:
    return (
        pl.scan_parquet(root_glob, hive_partitioning=True)
        .filter(pl.col("dt") >= "2026-01-15")
        .select(["dt", "user_id", "event_type"])
    )
```

### Scenario 15: `unpivot()` (Wide-to-Long) & `pivot()` (Long-to-Wide)

Reshape wide metric snapshots into tidy long format lazily (`unpivot()` works on `LazyFrame`!), or build summary crosstabs eagerly with `pivot()`.

```python
import polars as pl


def unpivot_metrics_lazy(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.unpivot(
        index=["service", "ts"],
        on=["cpu_pct", "mem_pct", "p99_ms"],
        variable_name="metric_name",
        value_name="metric_value",
    )
```

### Scenario 16: Fast Deduplication (`unique`) & $O(N)$ `top_k()`

Avoid full $O(N \log N)$ `.sort().head(k)` when you only need the top $k$ rows—use `.top_k(k, by=...)`!

```python
import polars as pl


def top_k_latest_orders(lf: pl.LazyFrame, k: int = 10) -> pl.DataFrame:
    return (
        lf.unique(subset=["order_id"], keep="last", maintain_order=False)
        .top_k(k, by="net_amount")
        .collect()
    )
```

### Scenario 17: Resilient CSV Ingestion (`infer_schema_length`, `schema_overrides`, `ignore_errors`)

Real-world CSVs have dirty rows and mixed types after row 1,000. Override fragile columns explicitly and capture/skip bad lines safely.

```python
from pathlib import Path
import polars as pl


def scan_dirty_csv(csv_path: Path) -> pl.LazyFrame:
    return pl.scan_csv(
        csv_path,
        infer_schema_length=10_000,
        schema_overrides={"zip_code": pl.String, "user_id": pl.Int64},
        null_values=["", "NULL", "N/A", "NaN"],
        ignore_errors=True,
    )
```

### Scenario 18: Inequality & Range Joins (`join_where()`) Without Cartesian OOM

Matching IP addresses to CIDR ranges or events to promo windows (`promo_start <= order_ts <= promo_end`) uses `join_where()` instead of cross-join + filter.

```python
import polars as pl


def match_promo_windows(orders: pl.LazyFrame, promos: pl.LazyFrame) -> pl.LazyFrame:
    return orders.join_where(
        promos,
        pl.col("order_ts") >= pl.col("promo_start"),
        pl.col("order_ts") <= pl.col("promo_end"),
    )
```

### Scenario 19: Multi-Condition Vectorized Rules (`pl.when().then().otherwise()`)

Chain arbitrarily complex business rules in a single Rust SIMD pass.

```python
import polars as pl


def assign_sla_bucket(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.with_columns(
        sla_tier=(
            pl.when(pl.col("latency_ms") <= 50)
            .then(pl.lit("FAST"))
            .when(pl.col("latency_ms") <= 250)
            .then(pl.lit("ACCEPTABLE"))
            .otherwise(pl.lit("BREACH"))
        )
    )
```

### Scenario 20: Tuning `POLARS_MAX_THREADS` & Container Resource Limits

In multi-tenant Docker/Kubernetes containers with CPU quotas (e.g., 2 vCPUs on a 64-core host), `rayon` may inspect host core count instead of cgroup limits unless configured.

```python
import os

# Set BEFORE `import polars as pl` in container entrypoints
os.environ.setdefault("POLARS_MAX_THREADS", "4")
```

### Scenario 21: `semi` & `anti` Joins for High-Speed Filtering & Reconciliation

Instead of `.filter(pl.col("id").is_in(other_df["id"]))`, use `join(..., how="semi")` and `join(..., how="anti")`—both stay 100% lazy and streamable.

```python
import polars as pl


def find_unmatched_orders(orders: pl.LazyFrame, payments: pl.LazyFrame) -> pl.LazyFrame:
    # Returns orders with NO matching payment_id without duplicating columns
    return orders.join(payments, on="order_id", how="anti")
```

### Scenario 22: `explode()` & `implode()` List Aggregations

Expand tag arrays for per-tag metrics and re-aggregate into deduplicated lists.

```python
import polars as pl


def count_events_by_tag(df: pl.DataFrame) -> pl.DataFrame:
    return (
        df.explode("tags")
        .drop_nulls("tags")
        .group_by("tags")
        .agg(
            event_count=pl.len(),
            unique_users=pl.col("user_id").n_unique(),
        )
        .sort("event_count", descending=True)
    )
```

### Scenario 23: Rolling Time-Window Aggregations (`.rolling()`) Per Entity

Compute trailing 1-hour max temperature per device over irregular timestamps.

```python
import polars as pl


def rolling_1h_device_max(lf: pl.LazyFrame) -> pl.LazyFrame:
    return (
        lf.sort(["device_id", "ts"])
        .rolling(index_column="ts", period="1h", group_by="device_id", closed="both")
        .agg(max_temp_1h=pl.col("temp_c").max())
    )
```

### Scenario 24: `Decimal` Exact Arithmetic for Financial Ledgers

Never use IEEE `Float64` for currency ledgers where `0.1 + 0.2 != 0.3`. Polars supports native 128-bit fixed-point `pl.Decimal(precision=18, scale=4)`.

```python
import polars as pl


def compute_exact_ledger_totals(df: pl.DataFrame) -> pl.DataFrame:
    return df.with_columns(
        unit_price=pl.col("unit_price").cast(pl.Decimal(18, 4)),
        tax_rate=pl.col("tax_rate").cast(pl.Decimal(6, 4)),
    ).with_columns(
        tax_amount=(pl.col("unit_price") * pl.col("qty") * pl.col("tax_rate"))
    )
```

### Scenario 25: Handling Schema Drift Across Multi-File Parquet Globs (`extra_columns="ignore"`, `missing_columns="insert"`)

When upstream producers add optional columns mid-month, `scan_parquet(..., missing_columns="insert", extra_columns="ignore")` prevents `SchemaError` crashes.

```python
import polars as pl


def scan_evolving_parquet(glob_pattern: str, expected_schema: pl.Schema) -> pl.LazyFrame:
    return pl.scan_parquet(
        glob_pattern,
        schema=expected_schema,
        missing_columns="insert",
        extra_columns="ignore",
    )
```

### Scenario 26: `approx_n_unique()` (HyperLogLog) for Fast Cardinality Estimation

Exact `n_unique()` on 500M rows requires a massive hash set. `approx_n_unique()` uses HyperLogLog++ in $O(1)$ memory with ~2% error.

```python
import polars as pl


def fast_dau_estimate(lf: pl.LazyFrame) -> pl.DataFrame:
    return (
        lf.group_by("dt")
        .agg(approx_dau=pl.col("user_id").approx_n_unique())
        .collect(engine="streaming")
    )
```

---

## Production War Room RCAs

### RCA 1: `map_elements()` Causing 100× Slowdown & Single-Core CPU Saturation
- **Symptom:** A Polars migration ran **slower** than the legacy Pandas pipeline on a 32-core server, pinning only 1 CPU core at 100%.
- **Root Cause:** An engineer wrote `pl.col("payload").map_elements(parse_json_str)`, which acquired the Python GIL for every row and disabled Rust `rayon` parallelism.
- **Fix:** Replaced with native `pl.col("payload").str.json_path_match("$.event_id")` (or `str.json_decode()`); runtime dropped from 14 minutes to 3.8 seconds.

### RCA 2: `NaN` Values Slipping Past `.is_null()` and Poisoning Downstream Means
- **Symptom:** Daily ML feature averages suddenly turned into `NaN` even after `.filter(pl.col("x").is_not_null())` and `.fill_null(0.0)`.
- **Root Cause:** An upstream Pandas/NumPy export wrote IEEE `NaN` floats into Parquet. Polars treats `NaN != null`, so `is_not_null()` kept them and `mean()` propagated `NaN`.
- **Fix:** Added `.with_columns(cs.float().fill_nan(None))` immediately after `scan_parquet()`.

### RCA 3: Joining Two `Categorical` Columns Failing Without `StringCache`
- **Symptom:** Joining `orders` and `users` on `country: pl.Categorical` failed with `ComputeError: cannot compare categoricals coming from different sources`.
- **Root Cause:** Each `Categorical` column builds its own local integer-to-string dictionary unless created inside a `with pl.StringCache():` context.
- **Fix:** Migrated fixed-domain columns (`country`, `status`) to `pl.Enum([...])`, which encodes a deterministic global mapping with zero runtime lock overhead.

### RCA 4: `LazyFrame.collect()` OOMKill Due to Unnecessary `.sort()` Breaking Streaming
- **Symptom:** A streaming pipeline (`collect(engine="streaming")`) over 80 GB of Parquet OOMKilled a 16 GB pod.
- **Root Cause:** The query called `.sort("ts")` *before* `.group_by("user_id").agg(...)`, forcing Polars to materialize and sort all 80 GB in memory.
- **Fix:** Removed the premature `.sort("ts")` and instead sorted only inside `.over("user_id", order_by="ts")` or after aggregation reduced the dataset to 50 MB.

### RCA 5: Multi-Partition `scan_parquet` Crashing with `SchemaError` on `int64` vs `float64`
- **Symptom:** `pl.scan_parquet("events/*.parquet").collect()` failed after a schema migration changed `latency_ms` from `Int64` to `Float64` in newer files.
- **Root Cause:** Parquet files in the glob had mismatched physical types; `scan_parquet` enforces strict schema equality by default.
- **Fix:** Passed `cast_options=pl.ScanCastOptions(integer_cast="upcast")` (or `allow_missing_columns=True` / `missing_columns="insert"`) to unify schemas cleanly at scan time.

### RCA 6: `pl.col("x").mean()` Inside `with_columns()` Collapsing to Global Mean
- **Symptom:** Group z-scores were wrong because `df.with_columns(mu=pl.col("x").mean())` assigned the *entire table's* mean to every row instead of the per-group mean.
- **Root Cause:** Unlike SQL `AVG(x) OVER (PARTITION BY g)`, `pl.col("x").mean()` in `with_columns()` computes a global scalar unless `.over("g")` is attached.
- **Fix:** Updated to `pl.col("x").mean().over("group_col")`.

---

## Polars Production Checklist

| Check | Why It Matters |
| :--- | :--- |
| Default to `scan_parquet` / `LazyFrame` | Enables projection/predicate pushdown & CSE |
| Inspect `lf.explain(optimized=True)` | Verifies filters & column pruning reached the scan node |
| Normalize `NaN` with `.fill_nan(None)` | Prevents IEEE `NaN` from bypassing `is_null()` & `fill_null()` |
| Use `pl.Enum` over `pl.Categorical` | Avoids `StringCache` locks and cross-DF join errors |
| Zero `map_elements()` in hot paths | Keeps execution 100% in lock-free Rust `rayon` threads |
| Use `sink_parquet()` for 100GB+ ETL | Streams morsels disk-to-disk in bounded RAM |

---

## Deep Dive: Memory Profiling (`estimated_size`), Horizontal Expressions, and Testing

### 5. `estimated_size()` & `shrink_dtype()`

Unlike Pandas' `memory_usage(deep=True)`, which walks millions of Python `PyObject*` pointers, Polars computes exact Arrow buffer sizes in $O(\text{columns})$ time via `df.estimated_size("mb")`. Calling `df.select(pl.all().shrink_dtype())` automatically narrows `Int64` $\to$ `Int8`/`Int16`/`Int32` and `Float64` $\to$ `Float32` based on observed min/max bounds.

---

## 8 More Technical Deep-Dive Scenarios (Scenarios 27–34)

### Scenario 27: Memory Auditing (`estimated_size`) & Automatic `shrink_dtype()`

Inspect exact Arrow buffer sizes per column and shrink over-provisioned integer/float widths before caching to RAM.

```python
import polars as pl


def audit_and_shrink(df: pl.DataFrame) -> pl.DataFrame:
    before = df.estimated_size("mb")
    shrunk = df.select(pl.all().shrink_dtype())
    after = shrunk.estimated_size("mb")
    print(f"Polars Arrow RAM: {before:.2f} MB -> {after:.2f} MB")
    return shrunk
```

### Scenario 28: `upsample()` + `interpolate()` for Regularizing Time-Series

Fill missing 1-minute sensor ticks with `upsample(time_column="ts", every="1m")` and linearly interpolate numeric readings per device.

```python
import polars as pl


def regularize_sensor_grid(df: pl.DataFrame) -> pl.DataFrame:
    return (
        df.sort(["device_id", "ts"])
        .upsample(time_column="ts", every="1m", group_by="device_id")
        .with_columns(
            pl.col("temp_c").interpolate().over("device_id"),
            pl.col("device_id").forward_fill(),
        )
    )
```

### Scenario 29: Horizontal Row-Wise Expressions (`sum_horizontal`, `coalesce`, `max_horizontal`)

Never transpose or loop to sum/coalesce across columns (`col_a`, `col_b`, `col_c`). Polars horizontal expressions operate across columns in SIMD registers.

```python
import polars as pl


def compute_horizontal_features(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.with_columns(
        first_non_null_id=pl.coalesce(["primary_id", "secondary_id", "fallback_id"]),
        total_3q_spend=pl.sum_horizontal(["q1_spend", "q2_spend", "q3_spend"]),
        peak_latency=pl.max_horizontal(["eu_p99", "us_p99", "apac_p99"]),
    )
```

### Scenario 30: `pl.concat(..., how="diagonal_relaxed")` for Evolving Schemas

When combining DataFrames with partially overlapping columns and slightly different numeric types (`Int32` vs `Int64`), `"diagonal_relaxed"` aligns by name, inserts `null` for missing columns, and super-types mismatched numeric columns.

```python
import polars as pl


def merge_heterogeneous_batches(batches: list[pl.DataFrame]) -> pl.DataFrame:
    return pl.concat(batches, how="diagonal_relaxed")
```

### Scenario 31: Multi-Match Regex Extraction (`str.extract_groups` & `str.extract_all`)

Extract structured fields from unstructured log strings into a `Struct` column in one Rust pass, then `.unnest()` into top-level columns.

```python
import polars as pl


def parse_structured_logs(lf: pl.LazyFrame) -> pl.LazyFrame:
    pattern = r"^(?P<level>INFO|WARN|ERROR)\s+svc=(?P<svc>\S+)\s+ms=(?P<ms>\d+)"
    return (
        lf.with_columns(parsed=pl.col("raw_log").str.extract_groups(pattern))
        .unnest("parsed")
        .with_columns(pl.col("ms").cast(pl.Int64))
    )
```

### Scenario 32: `partition_by(..., as_dict=True)` for Per-Tenant Parallel Processing

Split a collected DataFrame into zero-copy per-tenant slices for downstream per-tenant ML training or isolated Parquet exports.

```python
import polars as pl


def split_by_tenant(df: pl.DataFrame) -> dict[tuple, pl.DataFrame]:
    return df.partition_by("tenant_id", as_dict=True, maintain_order=True)
```

### Scenario 33: `approx_n_unique` vs Exact `n_unique` + `value_counts(sort=True)`

Inspect top-N categorical distributions rapidly with `value_counts(sort=True)` and `.unnest()`.

```python
import polars as pl


def top_error_codes(lf: pl.LazyFrame, n: int = 10) -> pl.DataFrame:
    return (
        lf.select(pl.col("error_code").value_counts(sort=True))
        .unnest("error_code")
        .head(n)
        .collect()
    )
```

### Scenario 34: Deterministic Unit Testing with `polars.testing.assert_frame_equal`

Because Polars parallelizes `group_by`, output row order is non-deterministic unless `maintain_order=True` or `check_row_order=False` is passed in tests.

```python
import polars as pl
from polars.testing import assert_frame_equal


def test_revenue_aggregation() -> None:
    inp = pl.DataFrame({"region": ["US", "US", "EU"], "amt": [10.0, 20.0, 5.0]})
    actual = inp.group_by("region").agg(pl.col("amt").sum())
    expected = pl.DataFrame({"region": ["EU", "US"], "amt": [5.0, 30.0]})
    assert_frame_equal(actual, expected, check_row_order=False)
```

---

## Additional Production War Room RCAs (RCAs 7–10)

### RCA 7: `pl.concat([df1, df2])` Failing on Column Order or `Int32` vs `Int64`
- **Symptom:** Combining monthly DataFrames with `pl.concat(dfs)` crashed with `ShapeError: unable to append to a DataFrame of width ...` or `SchemaError: type Int32 is incompatible with Int64`.
- **Root Cause:** `how="vertical"` (default) requires identical column names, order, and exact dtypes.
- **Fix:** Used `pl.concat(dfs, how="diagonal_relaxed")` (or aligned schemas explicitly with `.cast()`).

### RCA 8: `group_by()` Non-Deterministic Row Order Breaking Downstream Snapshots
- **Symptom:** Golden-file integration tests failed intermittently in CI even though the aggregated numbers were identical.
- **Root Cause:** Polars' parallel `rayon` hash-table `group_by()` does not preserve input group order by default (`maintain_order=False`).
- **Fix:** Added `.sort("group_key")` after `group_by().agg(...)` or used `maintain_order=True` when order matters.

### RCA 9: `join()` Null-Key Semantics (`nulls_equal=False` Default)
- **Symptom:** Migrating a Pandas merge where `None == None` matched to Polars `join()` dropped rows with null keys—or vice versa when `nulls_equal=True` was expected.
- **Root Cause:** Polars follows SQL semantics (`null != null` by default, `nulls_equal=False`), whereas Pandas `pd.merge()` matches `NaN == NaN`.
- **Fix:** Explicitly set `nulls_equal=False` (SQL) or `nulls_equal=True` depending on business requirements.

### RCA 10: `sink_parquet()` Falling Back or Failing on Non-Streaming Operators
- **Symptom:** Adding `.sort("ts")` before `.sink_parquet()` caused high memory usage in a 4 GB container.
- **Root Cause:** Global sorting is a pipeline-breaker that must inspect all rows before emitting the first sorted row.
- **Fix:** Removed global `.sort()` when writing partitioned Parquet, or partitioned by date first so each partition fits comfortably in streaming memory.

---

## Lakehouse Interop: Delta Lake, Iceberg, S3, and DuckDB Zero-Copy

Polars integrates natively with modern lakehouse formats via `deltalake` (`pl.scan_delta`), `pyiceberg` (`pl.scan_iceberg`), and `fsspec`/`object_store` (S3, GCS, Azure Blob). Because Polars speaks Arrow natively, DuckDB can query any Polars `DataFrame` or `LazyFrame` in-process with zero serialization overhead:

```mermaid
flowchart LR
    classDef polars fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef target fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    DF["Polars DataFrame (Arrow C Data Interface)"]:::polars -->|"zero-copy"| DUCK["DuckDB SQL Engine"]:::target
    DF -->|"zero-copy"| PY["PyArrow / PyTorch / LanceDB"]:::target
```

---

## 6 More Production-Grade Polars Scenarios (Scenarios 35–40)

### Scenario 35: Delta Lake Time-Travel & Partition-Pruned Scans (`scan_delta`)

Query a specific historical version of a Delta table while still benefiting from Polars predicate pushdown.

```python
import polars as pl


def read_delta_snapshot(table_uri: str, version: int) -> pl.DataFrame:
    return (
        pl.scan_delta(table_uri, version=version)
        .filter(pl.col("event_date") >= "2026-01-01")
        .group_by("region")
        .agg(total_revenue=pl.col("revenue").sum())
        .collect()
    )
```

### Scenario 36: Zero-Copy Polars $\leftrightarrow$ DuckDB Hybrid Pipeline

Use Polars for fast parallel ingestion/cleaning and DuckDB for complex multi-way SQL analytics on the exact same Arrow buffers.

```python
import polars as pl


def duckdb_over_polars(df: pl.DataFrame) -> pl.DataFrame:
    import duckdb

    # DuckDB reads `df` directly via Arrow C Data Interface (0 bytes copied)
    rel = duckdb.sql("SELECT region, COUNT(*) AS n, AVG(amount) AS avg_amt FROM df GROUP BY region")
    return rel.pl()
```

### Scenario 37: Native `rolling_sum` / `rolling_mean` vs `rolling_map`

Always prefer built-in Rust `rolling_sum` / `rolling_std` / `rolling_quantile` (which run in $O(N)$ sliding-window Rust loops) over `rolling_map` (which invokes Python per window).

```python
import polars as pl


def fast_rolling_metrics(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.with_columns(
        ma_7=pl.col("price").rolling_mean(window_size=7).over("symbol", order_by="ts"),
        vol_30=pl.col("price").rolling_std(window_size=30).over("symbol", order_by="ts"),
    )
```

### Scenario 38: Streaming NDJSON Logs to Compressed Parquet (`scan_ndjson` $\to$ `sink_parquet`)

Convert gigabytes of raw `.jsonl` application logs into columnar `zstd` Parquet in bounded memory.

```python
from pathlib import Path
import polars as pl


def compact_ndjson_logs(ndjson_glob: str, out_parquet: Path) -> None:
    (
        pl.scan_ndjson(ndjson_glob, infer_schema_length=5_000, ignore_errors=True)
        .filter(pl.col("level").is_in(["WARN", "ERROR", "CRITICAL"]))
        .select(["ts", "service", "level", "trace_id", "message"])
        .sink_parquet(out_parquet, compression="zstd")
    )
```

### Scenario 39: `join(..., coalesce=True)` & Multi-Key Star-Schema Enrichment

In Polars 1.x+, `join()` drops duplicate right-hand join keys by default (`coalesce=True` for equi-joins). Use `suffix="_dim"` to avoid column name collisions cleanly.

```python
import polars as pl


def enrich_star_schema(facts: pl.LazyFrame, dim_users: pl.LazyFrame, dim_items: pl.LazyFrame) -> pl.LazyFrame:
    return (
        facts.join(dim_users, on="user_id", how="left", suffix="_user")
        .join(dim_items, on="item_id", how="left", suffix="_item")
    )
```

### Scenario 40: `pl.Config` Scoped Formatting for Production Logs & Notebooks

Control table truncation, float precision, and string length cleanly inside a `with pl.Config(...)` context without mutating global display state.

```python
import polars as pl


def log_sample_preview(df: pl.DataFrame) -> None:
    with pl.Config(tbl_rows=10, tbl_cols=8, fmt_str_lengths=40, float_precision=3):
        print(df)
```

---

## Additional Production War Room RCAs (RCAs 11–12)

### RCA 11: `scan_parquet("s3://...")` Failing on Region / Credential Mismatch
- **Symptom:** `pl.scan_parquet("s3://my-bucket/data/*.parquet")` worked locally via AWS SSO but failed in ECS/Lambda with `Generic S3 error: Missing region`.
- **Root Cause:** Rust's `object_store` crate requires explicit `aws_region` (or `AWS_DEFAULT_REGION`) in `storage_options` when EC2/ECS IMDS metadata is restricted.
- **Fix:** Passed `storage_options={"aws_region": "us-east-1"}` explicitly to `scan_parquet()` and `sink_parquet()`.

### RCA 12: `Datetime` Precision/Timezone Mismatch Breaking `join()` & `join_asof()`
- **Symptom:** Joining two Parquet-backed `LazyFrame`s on `"ts"` raised `SchemaError: datatypes of join keys don't match - Datetime(time_unit='us', time_zone='UTC') on left and Datetime(time_unit='ns', time_zone=None) on right`.
- **Root Cause:** Spark wrote `us` UTC timestamps while Pandas wrote `ns` timezone-naive timestamps.
- **Fix:** Standardized both join keys at scan time with `.with_columns(pl.col("ts").dt.cast_time_unit("us").dt.replace_time_zone("UTC"))`.

---

## Polars Expression & Selector Quick Reference

| Category | Idiomatic Polars Expression | Replaces Legacy / Slow Pattern |
| :--- | :--- | :--- |
| Conditional Agg | `pl.col("amt").filter(pl.col("ok")).sum()` | Separate `filter()` + `join()` |
| Row Numbering | `df.with_row_index("row_id", offset=1)` | `range(len(df))` |
| Timezone Convert | `pl.col("ts").dt.convert_time_zone("UTC")` | `tz_convert` in Python |
| Null Coalesce | `pl.coalesce(["a", "b", pl.lit("default")])` | Chained `fillna()` |
| Conditional Update | `pl.when(c).then(x).otherwise(y)` | `np.where` / `apply()` |
| Profiling | `df, timings = lf.profile()` | Manual `time.perf_counter()` per stage |

---

## 5 More Technical Deep-Dive Scenarios (Scenarios 41–45)

### Scenario 41: Conditional Aggregations (`col().filter().sum()`, SQL `FILTER (WHERE ...)`)

Compute multiple conditional KPIs in a **single** `group_by()` pass without scanning the table multiple times.

```python
import polars as pl


def conditional_channel_kpis(lf: pl.LazyFrame) -> pl.DataFrame:
    return (
        lf.group_by("channel")
        .agg(
            total_orders=pl.len(),
            paid_revenue=pl.col("amount").filter(pl.col("status") == "PAID").sum(),
            refund_count=(pl.col("status") == "REFUNDED").sum(),
        )
        .collect()
    )
```

### Scenario 42: Node-by-Node Performance Profiling (`LazyFrame.profile()`)

`lf.profile()` executes the optimized plan and returns `(DataFrame, timings_df)` showing exact microsecond/millisecond duration of every scan, filter, join, and aggregation node.

```python
import polars as pl


def profile_pipeline(lf: pl.LazyFrame) -> tuple[pl.DataFrame, pl.DataFrame]:
    result_df, timings_df = lf.profile()
    print(timings_df.sort("end", descending=False))
    return result_df, timings_df
```

### Scenario 43: `str.to_datetime(..., strict=False)` & DST-Safe Timezone Conversion

Parse heterogeneous timestamp strings safely (`strict=False` turns unparseable strings into `null` instead of crashing) and convert to UTC.

```python
import polars as pl


def parse_and_normalize_utc(lf: pl.LazyFrame) -> pl.LazyFrame:
    return lf.with_columns(
        ts_utc=(
            pl.col("raw_ts")
            .str.to_datetime(format="%Y-%m-%d %H:%M:%S", strict=False)
            .dt.replace_time_zone("America/New_York", ambiguous="earliest", non_existent="raise")
            .dt.convert_time_zone("UTC")
        )
    )
```

### Scenario 44: Fast API Response Serialization (`to_dicts()` vs `iter_rows(named=True)`)

When returning Polars query results from FastAPI/Litestar, `iter_rows(named=True)` avoids materializing a giant list of dicts if streaming, whereas `to_dicts()` is fastest for small-to-medium payloads.

```python
import polars as pl


def serialize_for_api(df: pl.DataFrame, limit: int = 100) -> list[dict]:
    return df.head(limit).to_dicts()
```

### Scenario 45: Deterministic Keyset Pagination (`with_row_index` vs `filter`)

For large API exports, avoid `offset/limit` scanning; use keyset filtering `(ts, id) > (last_ts, last_id)` which pushes straight down to Parquet row-group statistics.

```python
import polars as pl


def keyset_page(lf: pl.LazyFrame, after_id: int, page_size: int = 500) -> pl.DataFrame:
    return (
        lf.filter(pl.col("event_id") > after_id)
        .sort("event_id")
        .head(page_size)
        .collect()
    )
```

### Scenario 46: Inspecting Wide Feature Tables with `glimpse()`

For 200-column ML feature tables where `print(df)` truncates most columns, `df.glimpse()` prints a vertical column-by-column summary with dtype and sample values.

```python
import polars as pl


def inspect_wide_features(df: pl.DataFrame) -> None:
    df.glimpse(max_items_per_column=5)
```

### Scenario 47: Bulk Aggregation Across All Non-Key Columns

Aggregate dozens of telemetry metrics simultaneously without listing every column name manually.

```python
import polars as pl


def mean_all_metrics_by_host(lf: pl.LazyFrame) -> pl.DataFrame:
    return (
        lf.group_by("host")
        .agg(pl.all().exclude(["host", "ts"]).mean().name.suffix("_avg"))
        .collect()
    )
```

### Scenario 48: Composable Lazy/Eager Transforms with `.pipe()`

```python
import polars as pl


def add_fx_usd(lf: pl.LazyFrame, rate_col: str = "fx_rate") -> pl.LazyFrame:
    return lf.with_columns(amount_usd=pl.col("amount") * pl.col(rate_col))


def run_composed_pipeline(lf: pl.LazyFrame) -> pl.DataFrame:
    return lf.filter(pl.col("amount") > 0).pipe(add_fx_usd).collect()
```

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 11: Pandas Data Analysis](11_pandas_data_analysis_and_cleaning.md) | [➡️ Module 13: Visualization Suite](13_matplotlib_seaborn_plotly_visualization.md) |
| :--- | :--- | :--- |