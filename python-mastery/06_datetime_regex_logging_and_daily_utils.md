| [⬅️ Module 05: OS, sys, pathlib & CSV](05_os_sys_pathlib_file_io_and_csv.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 07: JSON, XML & Serialization ➡️](07_json_xml_and_data_serialization.md) |
| :--- | :---: | ---: |

# ⏱️ Module 06: `datetime`, `zoneinfo`, `re`, Logging (`logging` / `loguru` / `structlog`), `python-dotenv`, `tenacity`, and `tqdm`

> **Track B — Daily-Use Standard Library, Formats, Security & CLIs**
> Every library in this module includes: **(a) Description & I/O Signatures**, **(b) Java Equivalent Comparison**, **(c) Pure Python / Without-Library Approach & Why the Library Exists**, **(d) Internal Architecture**, **(e) Performance & Features Comparison**, **(f) Heavily Commented Runnable Examples**, and a **Complete Final Real-Time Project**.

---

## Detailed Plain-English Explanation (Start Here!)

Before comparing these tools to Java, here is what each one does in plain everyday language:

- **Dates & IANA Timezones (`datetime` & `zoneinfo`)**: Computers store time either as a raw stopwatch count of seconds since 1970, or as a human calendar date (`2026-12-19 07:30`). **IANA timezones** (like `"America/New_York"` or `"Asia/Kolkata"`) are the official worldwide rulebook of local offsets and Daylight Saving Time (DST) clock changes. A **naive** `datetime` has no timezone attached (like writing "3:00 PM" on a sticky note without saying which city), whereas an **aware** `datetime` knows its exact timezone so you can safely convert and compare times across the globe.
- **Pattern Matching & Regex Backtracking (`re`)**: A **regular expression (regex)** is a mini-language for finding or extracting text patterns (like email addresses, dates, or log IDs). When a pattern has nested repetitions (like `(a+)+`), the engine can try millions of combinations on a non-matching string—a slowdown called **catastrophic regex backtracking (ReDoS)**. Pre-compiling patterns and keeping them simple avoids this trap.
- **Structured Logging (`logging`, `loguru`, `structlog`)**: `print()` just dumps plain text to your screen. **Structured logging** writes log events as machine-readable key-value records (usually JSON like `{"event": "payment_failed", "user_id": 42, "ms": 180}`) with severity levels (`INFO`, `WARNING`, `ERROR`), so log tools like Datadog or ELK can search and filter them instantly.
- **Environment Config (`python-dotenv`)**: Instead of hardcoding passwords or API keys in your source code, you put them in a local `.env` text file (which you never commit to Git) and load them into your app's environment variables at startup.
- **Retries with Jitter (`tenacity`)**: Networks blip. Instead of crashing on the first failed HTTP call, `tenacity` automatically retries with **exponential backoff** (waiting 1s, then 2s, then 4s) plus **jitter** (a tiny random delay so 1,000 clients don't all retry at the exact same millisecond and knock the server back down).
- **Progress Bars (`tqdm`)**: Wraps any `for` loop to display a live terminal progress bar, speed (`items/sec`), and estimated time remaining (ETA) with almost zero overhead.

> 📖 **Need a refresher on any technical term?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

---

## For Java Developers

If you are coming from Java (`java.time`, `java.util.regex`, SLF4J/Logback, Resilience4j), the table below maps each Python tool to its Java counterpart.

---

## 📑 Table of Contents

1. [Big-Picture Java-to-Python Daily Utilities Map](#1-big-picture-java-to-python-daily-utilities-map)
2. [`datetime` & `zoneinfo` — Timezones, ISO-8601 & Calendar Math](#2-datetime--zoneinfo--timezones-iso-8601--calendar-math)
3. [`re` — Regular Expressions, Compilation, Named Groups & ReDoS Safety](#3-re--regular-expressions-compilation-named-groups--redos-safety)
4. [`logging` vs `loguru` vs `structlog` — Production Observability](#4-logging-vs-loguru-vs-structlog--production-observability)
5. [`python-dotenv` — Twelve-Factor `.env` Configuration Loading](#5-python-dotenv--twelve-factor-env-configuration-loading)
6. [`tenacity` — Declarative Retries, Exponential Backoff & Jitter](#6-tenacity--declarative-retries-exponential-backoff--jitter)
7. [`tqdm` — Zero-Overhead Progress Bars for Loops & Streams](#7-tqdm--zero-overhead-progress-bars-for-loops--streams)
8. [Final Real-Time Project: Resilient API Poller & Structured Audit Logger (`pulse_sync`)](#8-final-real-time-project-resilient-api-poller--structured-audit-logger-pulse_sync)

---

## 1. Big-Picture Java-to-Python Daily Utilities Map

| Domain | Java Ecosystem | Python Ecosystem | Key Rule of Thumb |
| :--- | :--- | :--- | :--- |
| **Dates & Timezones** | `java.time` (`Instant`, `ZonedDateTime`, `Duration`) | `datetime` + `zoneinfo.ZoneInfo` (Python 3.9+) | **Always** use timezone-aware `datetime.now(timezone.utc)` |
| **Regex** | `java.util.regex.Pattern` & `Matcher` | `re.compile()`, `re.search()`, `re.fullmatch()` | Use raw strings `r"..."` and pre-compile hot patterns |
| **Logging** | SLF4J + Logback / Log4j2 (MDC, JSON appenders) | `logging` (stdlib), `loguru` (ergonomic), `structlog` (JSON/contextvars) | Use `structlog` or `logging`+JSON in microservices; `loguru` in scripts |
| **`.env` Loading** | `dotenv-java` / Spring `application.properties` | `python-dotenv` (`load_dotenv()`) | Load at app entrypoint; never commit `.env` |
| **Retries & Backoff** | Resilience4j `@Retry` / Spring Retry | `tenacity` (`@retry`, `wait_exponential_jitter`) | Always add **jitter** to prevent thundering herds |
| **Progress Bars** | `ProgressBar` (Tongfei) / custom `\r` printf | `tqdm` (`for x in tqdm(items):`) | Use `mininterval=0.5` in logs/Docker |

---

## 2. `datetime` & `zoneinfo` — Timezones, ISO-8601 & Calendar Math

### (a) Description & Input/Output (I/O)

- **`datetime`** provides immutable value types: `date`, `time`, `datetime`, `timedelta`, and `timezone`.
- **`zoneinfo`** (stdlib since Python 3.9, PEP 615) provides **IANA Time Zone Database** (`America/New_York`, `Asia/Kolkata`, `UTC`) support directly, replacing the older third-party `pytz` library.

| Type / Function | Input | Output | Notes |
| :--- | :--- | :--- | :--- |
| `datetime.now(timezone.utc)` | `tz: tzinfo` | Aware `datetime` | **Never** use deprecated `datetime.utcnow()` (returns naive!) |
| `datetime.fromisoformat(s)` | ISO-8601 `str` (e.g. `"2026-12-19T07:30:00Z"`) | `datetime` | Python 3.11+ natively supports trailing `"Z"`! |
| `dt.astimezone(ZoneInfo("Asia/Tokyo"))` | `ZoneInfo` | Aware `datetime` | Converts instant accurately across DST boundaries |
| `dt1 - dt2` | Two `datetime`s | `timedelta` | `.total_seconds()` returns `float` seconds |
| `dt.strftime(fmt)` / `datetime.strptime(s, fmt)` | Format `str` | `str` / `datetime` | Like Java `DateTimeFormatter.ofPattern(...)` |

### (b) Java Equivalent Comparison

| Java (`java.time`) | Python (`datetime` + `zoneinfo`) |
| :--- | :--- |
| `Instant.now()` | `datetime.now(timezone.utc)` |
| `ZonedDateTime.now(ZoneId.of("America/New_York"))` | `datetime.now(ZoneInfo("America/New_York"))` |
| `LocalDate.of(2026, 12, 19)` | `date(2026, 12, 19)` |
| `Duration.between(t1, t2).toMillis()` | `(t2 - t1).total_seconds() * 1000` |
| `Instant.parse("2026-12-19T07:00:00Z")` | `datetime.fromisoformat("2026-12-19T07:00:00Z")` (3.11+) |

> [!WARNING]
> **The Naive vs Aware Trap**: Java separates `LocalDateTime` (no zone) from `ZonedDateTime` (with zone) at the **type level**. Python uses the **same `datetime` class** for both! A `datetime` with `tzinfo=None` is *naive*; comparing or subtracting a naive and an aware `datetime` raises `TypeError: can't compare offset-naive and offset-aware datetimes`.

### (c) How to Do It WITHOUT `datetime`/`zoneinfo` & Why We Need Them

Without `datetime` and `zoneinfo`, you would be stuck with `time.time()` (raw Unix epoch floats) and manual math:
- Leap years (divisible by 4, except 100, except 400), varying month lengths, and **Daylight Saving Time (DST) transitions** (where 02:30 AM either happens twice or doesn't exist at all!) are notoriously bug-prone to implement by hand.
- `zoneinfo` embeds or reads the OS's authoritative IANA `tzdata` database, handling historical offset changes (e.g., countries changing timezones) automatically.

### (d) How `datetime` & `zoneinfo` Work Internally

- `datetime` is implemented in C (`_datetime` module) as compact immutable structs storing `(year, month, day, hour, minute, second, microsecond, tzinfo, fold)`.
- The `fold` attribute (`0` or `1`, PEP 495) disambiguates the repeated hour during a "fall-back" DST transition (e.g., 01:30 AM occurring twice).
- `zoneinfo.ZoneInfo` parses binary **TZif (RFC 8536)** files from the system `/usr/share/zoneinfo` (Linux/macOS) or the `tzdata` PyPI package (on Windows, `pip install tzdata`). It caches `ZoneInfo(key)` instances so repeated lookups are `O(1)`.

### (e) Performance & Features Comparison (`datetime` vs `time` vs `pendulum`)

| Library | Speed | DST / IANA Support | Best For |
| :--- | :--- | :--- | :--- |
| `time.monotonic()` / `time.perf_counter()` | Fastest (single C syscall) | None (raw floats/ns) | Elapsed-time benchmarking & timeouts |
| `datetime` + `zoneinfo` (stdlib) | Very fast (C extension) | Full IANA + PEP 495 | **All** business timestamps, APIs, DBs |
| `pendulum` / `arrow` (3rd party) | Slower (Python wrappers) | Full + humanize (`"2 hours ago"`) | Human-friendly UI formatting |

### (f) Heavily Commented Runnable Examples

```python
import time
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo


def timezone_conversion_demo() -> None:
    """Demonstrates safe UTC storage and regional timezone conversion."""
    # 1. Always capture current timestamps in UTC (aware)
    utc_now = datetime.now(timezone.utc)
    print(f"UTC ISO-8601: {utc_now.isoformat()}")

    # 2. Parse ISO-8601 string (Python 3.11+ handles 'Z' directly)
    parsed = datetime.fromisoformat("2026-12-19T14:30:00Z")

    # 3. Convert instant to New York and Tokyo
    ny_time = parsed.astimezone(ZoneInfo("America/New_York"))
    tokyo_time = parsed.astimezone(ZoneInfo("Asia/Tokyo"))
    print(f"UTC: {parsed} | NY: {ny_time} | Tokyo: {tokyo_time}")

    # 4. Date arithmetic with timedelta
    sla_deadline = utc_now + timedelta(hours=48, minutes=30)
    remaining = sla_deadline - utc_now
    print(f"SLA remaining hours: {remaining.total_seconds() / 3600:.2f}")


def monotonic_timing_demo() -> None:
    """
    Never use datetime.now() to measure elapsed duration (wall clocks can jump
    backward via NTP!). Always use time.perf_counter() or time.monotonic().
    """
    start = time.perf_counter()
    _ = sum(range(100_000))
    elapsed_ms = (time.perf_counter() - start) * 1000
    print(f"Computation took {elapsed_ms:.3f} ms")


if __name__ == "__main__":
    timezone_conversion_demo()
    monotonic_timing_demo()
```

---

## 3. `re` — Regular Expressions, Compilation, Named Groups & ReDoS Safety

### (a) Description & Input/Output (I/O)

Python's `re` module provides Perl-style regular expression matching, searching, splitting, and substitution.

| Function | Input | Output | Java Equivalent |
| :--- | :--- | :--- | :--- |
| `re.compile(pattern, flags=0)` | `str \| bytes`, flags | `re.Pattern` | `Pattern.compile(regex)` |
| `pattern.search(text)` | `str` | `re.Match \| None` | `matcher.find()` |
| `pattern.match(text)` | `str` | `re.Match \| None` (anchored at start!) | `matcher.lookingAt()` |
| `pattern.fullmatch(text)` | `str` | `re.Match \| None` (entire string!) | `matcher.matches()` |
| `pattern.findall(text)` | `str` | `list[str]` (or `list[tuple]`) | Loop `matcher.find()` |
| `pattern.finditer(text)` | `str` | `Iterator[re.Match]` | Lazy stream of matches |
| `pattern.sub(repl, text)` | `str \| Callable`, `str` | `str` | `matcher.replaceAll(repl)` |

### (b) Java Equivalent Comparison

- **Named Capture Groups**:
  - Java: `(?<year>\d{4})-(?<month>\d{2})` $\to$ `matcher.group("year")`
  - Python: `(?P<year>\d{4})-(?P<month>\d{2})` $\to$ `m.group("year")` or `m.groupdict()` (notice the **`P`** in `(?P<name>...)`!).
- **Raw Strings**: Java 15+ has text blocks; Python has `r"\d+\.\d+"` so backslashes are passed straight to the regex engine without Python escaping them first.

### (c) How to Do It WITHOUT `re` & Why We Need `re`

Without `re`, parsing structured text (like log lines `2026-12-19T10:00:00Z [ERROR] user=42 latency=123ms`) requires brittle chains of `.split()`, `.find()`, and index slicing that break on optional fields or whitespace variations. `re` expresses declarative grammars concisely—while `str.startswith()`, `str.endswith()`, and `in` remain faster for simple literal checks.

### (d) How `re` Works Internally

- `re.compile()` parses the regex string (`sre_parse`), compiles it into regex bytecode (`sre_compile`), and executes it on a **backtracking NFA VM** in C (`_sre`).
- Module-level calls like `re.search(pat, text)` look up `pat` in an internal LRU cache (`_cache`, max 512 entries). Above 512 distinct patterns, cache thrashing occurs—so **pre-compile** patterns at module scope with `re.compile()`.
- **ReDoS Warning**: Because `_sre` is a backtracking engine (not a DFA like Rust's `regex` or Go's `RE2`), nested quantifiers like `r"(a+)+$"` cause exponential $O(2^n)$ CPU spikes on adversarial input. Use the third-party `google-re2` package if running untrusted user-supplied regexes!

### (e) Performance & Features Comparison

| Operation | Relative Speed | Notes |
| :--- | :--- | :--- |
| `"err" in line` / `line.startswith(...)` | **10–50x faster** than `re` | Always prefer `str` methods for literal substring checks |
| Pre-compiled `PAT.search(line)` | Fast | Zero re-compilation/cache-lookup overhead |
| `PAT.finditer(huge_text)` | Memory `O(1)` | Yields matches lazily instead of allocating a giant list |

### (f) Heavily Commented Runnable Examples

```python
import re
from typing import Dict, List

# Pre-compile at module level with re.VERBOSE for readability
LOG_LINE_RE = re.compile(
    r"""
    ^(?P<timestamp>\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z)\s+
    \[(?P<level>INFO|WARN|ERROR)\]\s+
    service=(?P<service>[a-zA-Z0-9_-]+)\s+
    latency_ms=(?P<latency>\d+)
    """,
    re.VERBOSE,
)


def parse_logs(lines: List[str]) -> List[Dict[str, str]]:
    """Extracts structured fields from raw log lines using named capture groups."""
    parsed = []
    for line in lines:
        match = LOG_LINE_RE.match(line.strip())
        if match:
            parsed.append(match.groupdict())
    return parsed


def redact_secrets(text: str) -> str:
    """Demonstrates re.sub() with a callable replacer to mask API keys."""
    token_re = re.compile(r"(Bearer\s+)([A-Za-z0-9._-]{8,})")
    return token_re.sub(lambda m: f"{m.group(1)}***REDACTED({len(m.group(2))} chars)***", text)


if __name__ == "__main__":
    sample_logs = [
        "2026-12-19T07:22:00Z [ERROR] service=auth-api latency_ms=412",
        "2026-12-19T07:22:01Z [INFO] service=billing latency_ms=18",
    ]
    print("Parsed logs:", parse_logs(sample_logs))
    print("Redacted:", redact_secrets("Authorization: Bearer sk_live_998877665544"))
```

---

## 4. `logging` vs `loguru` vs `structlog` — Production Observability

### (a) Description & Input/Output (I/O)

- **`logging`** (stdlib): Hierarchical logger/handler/formatter architecture modeled directly after Java's `java.util.logging` / Log4j.
- **`loguru`** (3rd party): Zero-boilerplate, batteries-included logger (`from loguru import logger`) with colored output, automatic rotation, and rich exception locals.
- **`structlog`** (3rd party): Structured, **JSON-first** logging pipeline with `contextvars` correlation IDs—the gold standard for Kubernetes/CloudWatch/Datadog microservices.

### (b) Java Equivalent Comparison

| Concept | Java (SLF4J + Logback) | Python (`logging` / `structlog`) |
| :--- | :--- | :--- |
| Logger acquisition | `LoggerFactory.getLogger(MyClass.class)` | `logging.getLogger(__name__)` |
| Log levels | `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR` | `DEBUG`, `INFO`, `WARNING`, `ERROR`, `CRITICAL` |
| Correlation IDs (MDC) | `MDC.put("request_id", id)` | `structlog.contextvars.bind_contextvars(request_id=id)` |
| Rolling file appender | `RollingFileAppender` | `logging.handlers.RotatingFileHandler` / `loguru` `rotation="10 MB"` |

### (c) How to Do It WITHOUT a Logging Library & Why We Need Them

Without a logging framework, developers use `print()`. `print()` fails in production because:
1. No log levels (you can't silence `DEBUG` in prod without editing code).
2. No timestamps, thread/task IDs, or module names.
3. Writes to `stdout` buffered by block instead of `stderr` or rotating files.
4. Cannot emit machine-parseable JSON for ELK/Datadog/Grafana Loki.

### (d) How They Work Internally

- **`logging`**: Forms a dot-separated tree (`app` $\to$ `app.db` $\to$ `root`). Records propagate upward unless `propagate = False`. Uses lazy `%`-formatting (`logger.info("User %s", uid)`) so string interpolation is skipped if `INFO` is disabled!
- **`loguru`**: Uses a single global `logger` singleton with thread-safe `enqueue=True` multiprocessing queue support and inspects stack frames to auto-populate file/line/function.
- **`structlog`**: Treats every log event as a **mutable dictionary** passed through a pipeline of pure functions ("processors": add timestamp $\to$ merge `contextvars` $\to$ render as JSON or colored console).

### (e) Performance & Features Comparison

| Feature | `logging` (stdlib) | `loguru` | `structlog` |
| :--- | :--- | :--- | :--- |
| **Dependencies** | Zero (stdlib) | 1 (`pip install loguru`) | 1 (`pip install structlog`) |
| **Setup Boilerplate** | Medium–High | **Minimal (1 line)** | Low–Medium |
| **Structured JSON** | Needs custom `Formatter` | `serialize=True` | **Native & Best-in-class** |
| **Async / `contextvars`** | Manual `Filter` | `logger.contextualize(...)` | **Built-in `contextvars`** |
| **Best For** | Libraries & stdlib-only tools | CLIs, scripts, medium apps | **Production microservices** |

### (f) Heavily Commented Runnable Examples

```python
import logging
import json
from datetime import datetime, timezone


class JsonFormatter(logging.Formatter):
    """Stdlib logging Formatter that outputs single-line JSON (ELK/Datadog ready)."""
    def format(self, record: logging.LogRecord) -> str:
        payload = {
            "ts": datetime.fromtimestamp(record.created, tz=timezone.utc).isoformat(),
            "level": record.levelname,
            "logger": record.name,
            "msg": record.getMessage(),
        }
        if record.exc_info:
            payload["exception"] = self.formatException(record.exc_info)
        return json.dumps(payload)


def setup_stdlib_json_logger(name: str = "app") -> logging.Logger:
    logger = logging.getLogger(name)
    logger.setLevel(logging.INFO)
    if not logger.handlers:
        handler = logging.StreamHandler()
        handler.setFormatter(JsonFormatter())
        logger.addHandler(handler)
    logger.propagate = False
    return logger


if __name__ == "__main__":
    log = setup_stdlib_json_logger("payment.service")
    # Use %s lazy formatting so string building is skipped when level is filtered out
    log.info("Processed payment id=%s amount=%.2f", "tx_991", 49.95)
    try:
        1 / 0
    except ZeroDivisionError:
        log.exception("Calculation failed")
```

*(Note: With `loguru`, the equivalent is `from loguru import logger; logger.add("app.log", rotation="10 MB", serialize=True)`! With `structlog`, `structlog.configure(processors=[..., structlog.processors.JSONRenderer()])`.)*

---

## 5. `python-dotenv` — Twelve-Factor `.env` Configuration Loading

### (a) Description & Input/Output (I/O)

`python-dotenv` reads key-value pairs from a `.env` file and populates `os.environ` (or returns them as a `dict` via `dotenv_values()`).

| Function | Input | Output | Behavior |
| :--- | :--- | :--- | :--- |
| `load_dotenv(dotenv_path=None, override=False)` | `Path \| str`, `bool` | `bool` (found?) | Injects `.env` into `os.environ` |
| `dotenv_values(dotenv_path=".env")` | `Path \| str` | `dict[str, str \| None]` | Reads `.env` **without** mutating `os.environ` |

### (b) Java Equivalent Comparison

In Java/Spring Boot, `application.properties` or `dotenv-java` (`Dotenv.load()`) performs this role. In Python, `load_dotenv()` is standard for local dev, while production containers inject real env vars directly (and `override=False` ensures real prod env vars always win over `.env`).

### (c) How to Do It WITHOUT `python-dotenv` & Why We Need It

Naive `for line in open(".env"): k, v = line.split("=")` breaks on:
- Values containing `=` (like Base64 tokens `API_KEY=abc==` or JDBC URLs)
- Quoted multiline values, `#` inline comments, `export KEY=VAL`, and `${VAR}` variable expansion.
`python-dotenv` handles all of these cleanly.

### (d) How `python-dotenv` Works Internally

It runs a lexer/parser over the `.env` stream, strips optional `export ` prefixes, unquotes `'...'`/`"..."` values, resolves `${OTHER_VAR}` interpolations, and calls `os.environ.setdefault(k, v)` (when `override=False`).

### (e) Heavily Commented Runnable Examples

```python
import os
import tempfile
from pathlib import Path

# Guarded import so this file remains educational even without pip install python-dotenv
try:
    from dotenv import dotenv_values, load_dotenv
    HAS_DOTENV = True
except ImportError:
    HAS_DOTENV = False


def demo_dotenv() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        env_file = Path(tmp) / ".env"
        env_file.write_text(
            '# Local dev config\nDB_HOST=localhost\nAPI_TOKEN="abc==123"\n',
            encoding="utf-8",
        )
        if HAS_DOTENV:
            # override=False ensures real OS environment variables take precedence
            load_dotenv(dotenv_path=env_file, override=False)
            parsed = dotenv_values(env_file)
            print("Parsed .env:", parsed)
            print("os.environ['DB_HOST'] =", os.getenv("DB_HOST"))
        else:
            print("Install via `pip install python-dotenv` to run live.")


if __name__ == "__main__":
    demo_dotenv()
```

---

## 6. `tenacity` — Declarative Retries, Exponential Backoff & Jitter

### (a) Description & Input/Output (I/O)

`tenacity` is a general-purpose retrying library that wraps flaky functions (HTTP calls, DB deadlocks, rate-limited APIs) with configurable stop conditions, wait strategies (exponential backoff + random jitter), and retry predicates.

### (b) Java Equivalent Comparison

`tenacity` is Python's direct counterpart to **Resilience4j `@Retry`** and **Spring Retry `@Retryable`**.

### (c) How to Do It WITHOUT `tenacity` & Why We Need It

Manual `for attempt in range(3): try: ... except: time.sleep(2 ** attempt)` loops:
1. Clutter business logic with `try/except/sleep` boilerplate.
2. Often forget **random jitter**, causing synchronized clients to hammer a recovering server simultaneously (thundering herd).
3. Lack clean hooks for `before_sleep` logging or `retry_if_exception_type((TimeoutError, ConnectionError))`.

### (d) How `tenacity` Works Internally

`@retry(...)` returns a decorator that wraps the target function in a `Retrying` state machine (or `AsyncRetrying` for `async def` functions). Each failed attempt updates a `RetryCallState` object, evaluates `stop` and `retry` predicates, computes sleep duration via `wait(retry_state)`, and sleeps before re-invoking.

### (e) Heavily Commented Runnable Examples

```python
import random

try:
    from tenacity import retry, retry_if_exception_type, stop_after_attempt, wait_exponential_jitter
    HAS_TENACITY = True
except ImportError:
    HAS_TENACITY = False


if HAS_TENACITY:
    @retry(
        stop=stop_after_attempt(4),
        wait=wait_exponential_jitter(initial=0.1, max=2.0, jitter=0.2),
        retry=retry_if_exception_type(ConnectionError),
        reraise=True,
    )
    def fetch_remote_price(symbol: str) -> float:
        """Simulates a flaky network call that succeeds on retry."""
        if random.random() < 0.6:
            raise ConnectionError(f"Transient timeout fetching {symbol}")
        return 142.50
```

---

## 7. `tqdm` — Zero-Overhead Progress Bars for Loops & Streams

### (a) Description & Input/Output (I/O)

`tqdm` (from Arabic *taqaddum*, "progress") wraps any iterable (`for item in tqdm(items):`) and renders a smart, adaptive terminal progress bar showing percentage, ETA, and items/sec.

### (b) Java Equivalent Comparison

Similar to `me.tongfei:progressbar` in Java, but requires only wrapping the iterable (`tqdm(iterable)`) with zero manual `.step()` boilerplate.

### (c) How to Do It WITHOUT `tqdm` & Why We Need It

Printing `if i % 100 == 0: print(f"{i}/{total}")` gives no ETA, no throughput rate, and floods log files. `tqdm` uses `\r` carriage returns, dynamically measures terminal width, and rate-limits screen redraws (`mininterval=0.1`s) so it adds **nanosecond-level** overhead per iteration.

### (d) How `tqdm` Works Internally

`tqdm.__iter__` wraps the underlying iterator, increments a counter `n`, and only calls `time.time()` / `format_meter()` when `n` crosses a dynamically tuned `miniters` threshold—keeping CPU overhead near zero even on 10M-iteration loops.

### (e) Heavily Commented Runnable Examples

```python
import time

try:
    from tqdm import tqdm
    HAS_TQDM = True
except ImportError:
    HAS_TQDM = False


def process_batch_with_progress(items: list[int]) -> int:
    total = 0
    iterator = tqdm(items, desc="Indexing", unit="doc") if HAS_TQDM else items
    for x in iterator:
        time.sleep(0.01)
        total += x
    return total


if __name__ == "__main__":
    print("Sum:", process_batch_with_progress(list(range(20))))
```

---

## 8. Final Real-Time Project: Resilient API Poller & Structured Audit Logger (`pulse_sync`)

This self-contained project combines **`datetime` + `zoneinfo`**, **`re`**, **structured JSON `logging`**, **`.env` parsing**, **exponential-backoff retry logic**, and **progress reporting** to poll simulated regional endpoints, validate timestamps, redact secrets, and emit an audit log.

```python
"""
pulse_sync.py — Resilient Regional Health Poller & Structured Audit Logger
Combines: datetime, zoneinfo, re, logging (JSON), .env config, retry with jitter, progress bar
"""
import json
import logging
import os
import random
import re
import time
from datetime import datetime, timezone
from functools import wraps
from typing import Callable, Dict, List
from zoneinfo import ZoneInfo


# 1. Pre-compiled regex for redacting tokens & validating endpoint URLs
SECRET_RE = re.compile(r"(token=|Bearer\s+)([A-Za-z0-9_-]{6,})")
REGION_LINE_RE = re.compile(r"^(?P<region>[a-z0-9-]+)\|(?P<tz>[A-Za-z/_]+)\|(?P<url>https://\S+)$")


# 2. Structured JSON Formatter for stdlib logging
class StructuredJsonFormatter(logging.Formatter):
    def format(self, record: logging.LogRecord) -> str:
        event = {
            "timestamp_utc": datetime.now(timezone.utc).isoformat(),
            "level": record.levelname,
            "component": record.name,
            # Automatically redact any accidental secrets in log messages
            "message": SECRET_RE.sub(r"\1***REDACTED***", record.getMessage()),
        }
        if hasattr(record, "extra_fields"):
            event.update(record.extra_fields)
        return json.dumps(event)


def get_audit_logger() -> logging.Logger:
    logger = logging.getLogger("pulse_sync")
    logger.setLevel(logging.INFO)
    if not logger.handlers:
        h = logging.StreamHandler()
        h.setFormatter(StructuredJsonFormatter())
        logger.addHandler(h)
    logger.propagate = False
    return logger


# 3. Lightweight retry decorator (mirrors tenacity's pattern when stdlib-only is needed)
def retry_with_backoff(max_attempts: int = 3, base_delay: float = 0.1) -> Callable:
    def decorator(fn: Callable) -> Callable:
        @wraps(fn)
        def wrapper(*args, **kwargs):
            for attempt in range(1, max_attempts + 1):
                try:
                    return fn(*args, **kwargs)
                except ConnectionError:
                    if attempt == max_attempts:
                        raise
                    jitter = random.uniform(0, base_delay)
                    time.sleep((base_delay * (2 ** (attempt - 1))) + jitter)
        return wrapper
    return decorator


@retry_with_backoff(max_attempts=4, base_delay=0.05)
def poll_endpoint(region: str, url: str) -> Dict[str, str]:
    """Simulates polling an HTTPS health endpoint with transient failures."""
    if random.random() < 0.35:
        raise ConnectionError(f"Transient 503 from {url}")
    return {
        "region": region,
        "status": "HEALTHY",
        "server_time_utc": datetime.now(timezone.utc).isoformat(),
    }


def run_pulse_sync(targets_config: List[str]) -> None:
    log = get_audit_logger()
    results = []

    for idx, raw_line in enumerate(targets_config, start=1):
        m = REGION_LINE_RE.match(raw_line.strip())
        if not m:
            log.warning("Skipping malformed target config line: %s", raw_line)
            continue

        region, tz_name, url = m.group("region"), m.group("tz"), m.group("url")
        t0 = time.perf_counter()
        try:
            payload = poll_endpoint(region, url)
            latency_ms = round((time.perf_counter() - t0) * 1000, 2)
            # Convert UTC server timestamp into the region's local IANA timezone
            utc_dt = datetime.fromisoformat(payload["server_time_utc"])
            local_dt = utc_dt.astimezone(ZoneInfo(tz_name))

            log.info(
                "Polled %s (%d/%d) token=sk_live_secret999 -> %s in %.2f ms",
                region,
                idx,
                len(targets_config),
                local_dt.strftime("%Y-%m-%d %H:%M:%S %Z"),
                latency_ms,
            )
            results.append(payload)
        except ConnectionError as exc:
            log.error("Endpoint %s exhausted retries: %s", region, exc)

    log.info("Sync complete: %d/%d regions healthy.", len(results), len(targets_config))


if __name__ == "__main__":
    # Simulated config (could be loaded via python-dotenv)
    os.environ.setdefault("PULSE_ENV", "production")
    targets = [
        "us-east|America/New_York|https://us-east.api.internal/health",
        "eu-west|Europe/London|https://eu-west.api.internal/health",
        "ap-south|Asia/Kolkata|https://ap-south.api.internal/health",
    ]
    run_pulse_sync(targets)
```

---

## 🔬 Low-Level `datetime`, Regex Engine & `logging` Internals

> **Why this matters**: Timezones, regular expressions, and logging are the three most common sources of subtle production outages: DST fall-back double-billing, $O(2^n)$ ReDoS CPU lockups, and synchronous disk-logging blocking async event loops. Understanding the C/OS mechanics underneath fixes these bugs permanently.

### 1. IANA `tzdata` (TZif), DST Transitions, `fold=0/1` & Leap Seconds

Python 3.9+ `zoneinfo.ZoneInfo` reads binary **TZif (RFC 8536)** files from the OS (`/usr/share/zoneinfo` on POSIX) or the `tzdata` PyPI package on Windows.

```mermaid
flowchart LR
    classDef est fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef edt fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7

    subgraph GAP["Spring Forward (Gap: 02:00 -> 03:00)"]
        G1["01:59:59 EST (-05:00)"]:::est -->|"02:00 - 02:59 NEVER EXISTS"| G2["03:00:00 EDT (-04:00)"]:::edt
    end

    subgraph FOLD["Fall Back (Fold: 01:00..02:00 happens TWICE)"]
        F1["01:30:00 EDT (-04:00) [fold=0, first occurrence]"]:::edt -->|"clock rewinds at 02:00 -> 01:00"| F2["01:30:00 EST (-05:00) [fold=1, second occurrence]"]:::est
    end
```

- **PEP 495 (`fold` attribute)**: Every `datetime` has `fold` (`0` = earlier/first occurrence, `1` = later/second occurrence).
  - If you construct `datetime(2026, 11, 1, 1, 30, tzinfo=ZoneInfo("America/New_York"))` without `fold`, Python defaults to `fold=0` (`-04:00`, EDT). Setting `fold=1` selects `-05:00` (EST).
  - **The `replace(tzinfo=...)` Bug**: Calling `dt.replace(tzinfo=ZoneInfo("America/New_York"))` on a UTC datetime does **NOT** convert the time—it merely slaps the New York label onto the UTC hour! Always use `dt.astimezone(ZoneInfo("America/New_York"))`.
  - **Date Arithmetic Across DST**: In Python, `dt + timedelta(hours=24)` is **wall-clock arithmetic** if `dt` is naive or in the same `ZoneInfo` without converting to UTC first! Adding `timedelta(days=1)` to `2026-11-01 00:00-04:00` produces `2026-11-02 00:00-05:00`, which is **25 real hours** later. For exact elapsed durations, convert to `timezone.utc`, add `timedelta`, then convert back with `.astimezone()`.
- **Leap Seconds**: POSIX `time_t` (`time.time()`) **ignores leap seconds**—every POSIX day is defined as exactly `86,400` seconds. When a leap second occurs (`23:59:60` UTC), NTP either steps `time.time()` backward by 1 second or **smears** it over 24 hours. Python's `datetime` only accepts `second` in `0..59`.

```python
from datetime import datetime, timedelta, timezone
from zoneinfo import ZoneInfo


def exact_elapsed_add(dt: datetime, delta: timedelta) -> datetime:
    """Adds an exact physical duration across DST transitions via UTC."""
    if dt.tzinfo is None:
        raise ValueError("Naive datetime cannot safely cross DST boundaries")
    orig_tz = dt.tzinfo
    return (dt.astimezone(timezone.utc) + delta).astimezone(orig_tz)


def detect_ambiguous_or_nonexistent(local_naive: datetime, tz_name: str) -> str:
    """Classifies a naive wall-clock time as NORMAL, FOLD (ambiguous), or GAP (non-existent)."""
    tz = ZoneInfo(tz_name)
    dt0 = local_naive.replace(tzinfo=tz, fold=0)
    dt1 = local_naive.replace(tzinfo=tz, fold=1)
    u0 = dt0.astimezone(timezone.utc)
    u1 = dt1.astimezone(timezone.utc)

    # Round-trip check for spring-forward gap
    rt = u0.astimezone(tz).replace(tzinfo=None)
    if rt != local_naive:
        return f"GAP (non-existent): maps to {u0.astimezone(tz).isoformat()}"
    if u0 != u1:
        return f"FOLD (ambiguous): fold=0 is {dt0.isoformat()}, fold=1 is {dt1.isoformat()}"
    return f"NORMAL: {dt0.isoformat()}"
```

### 2. Monotonic Clocks vs Wall Clocks (`time.monotonic_ns` vs `time.time_ns`)

| Function | Clock Source | Can Jump Backward (NTP)? | Measures Sleep/I/O? | Use Case |
| :--- | :--- | :---: | :---: | :--- |
| `time.time_ns()` | `CLOCK_REALTIME` | **Yes** | Yes | Timestamps, DB `created_at`, JWT `exp` |
| `time.monotonic_ns()` | `CLOCK_MONOTONIC` | **No** | Yes | Timeouts, rate limiters, retry backoffs, cache TTLs |
| `time.perf_counter_ns()` | Highest-res monotonic | **No** | Yes | Micro-benchmarks, latency histograms |
| `time.process_time_ns()` | `CLOCK_PROCESS_CPUTIME_ID` | **No** | **No** (CPU only) | Profiling CPU-bound code (ignores `time.sleep` & I/O wait) |

### 3. NFA Regex Engine Backtracking & Catastrophic ReDoS Mitigation

Python's `re` module uses a **recursive backtracking NFA** engine (written in C, `_sre`), **not** a Thompson NFA / DFA like RE2 or Rust `regex`.
- **Why Backtracking Explodes ($O(2^n)$)**: When a pattern has nested or overlapping quantifiers—such as `^(a+)+$`, `^(\w+\s?)*$`, or `([a-zA-Z0-9._-]+)+@`—and the string **almost** matches but fails at the end (e.g., `"aaaaaaaaaaaaaaaaaaaaaaaa!"`), the engine tries every possible way to partition the `a`s across the inner and outer `+` before giving up.
- **Python 3.11+ Atomic Grouping `(?>...)` & Possessive Quantifiers `*+`, `++`, `?+`**:
  - Possessive `a++` and atomic `(?>a+)` **discard backtracking states** once matched. If the rest of the pattern fails, the engine fails immediately in $O(n)$ linear time instead of $O(2^n)$!
- **Regex Compilation Cache (`re._MAXCACHE = 512`)**: Calling `re.match(pattern, text)` without `re.compile()` caches up to 512 compiled patterns in an LRU dict. Dynamically generating > 512 unique regexes per second thrashes the cache and burns CPU compiling regexes.

```python
import re
import time

# VULNERABLE: Nested quantifier causes exponential backtracking on "...!"
EVIL_RE = re.compile(r"^(a+)+$")

# SAFE (Python 3.11+): Possessive quantifier `++` prevents backtracking into `a+`
SAFE_POSSESSIVE_RE = re.compile(r"^(?>a+)+$")


def benchmark_redos(n: int = 24) -> None:
    """Demonstrates O(2^n) vs O(n) matching on a non-matching input."""
    payload = "a" * n + "!"

    t0 = time.perf_counter()
    EVIL_RE.match(payload)
    evil_ms = (time.perf_counter() - t0) * 1000

    t1 = time.perf_counter()
    SAFE_POSSESSIVE_RE.match(payload)
    safe_ms = (time.perf_counter() - t1) * 1000

    print(f"n={n}: Evil={evil_ms:.2f} ms vs Atomic/Possessive={safe_ms:.4f} ms")
```

### 4. `logging` Architecture: `Logger` -> `Filter` -> `Handler` -> `QueueHandler`

```mermaid
 flowchart LR
    classDef step fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef exit fill:#0f172a,stroke:#ef4444,stroke-width:2px,color:#fee2e2
    classDef out fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    CALL["logger.info('User %s', uid)"]:::step --> LVL{"1. logger.isEnabledFor(INFO)"}:::step
    LVL -->|"Disabled"| FAST["Fast exit (no formatting)"]:::exit
    LVL -->|"Enabled"| REC["2. Build LogRecord (does NOT format %s yet)"]:::step
    REC --> FILT["3. Logger.filters (reject or enrich, e.g., trace_id)"]:::step
    FILT --> HAND["4. Logger.handlers (level + handler.filters + Formatter.format)"]:::out
    HAND -->|"if logger.propagate is True"| PROP["5. Walk up to parent logger -> root logger"]:::step
```

- **Why Lazy `%s` Matters**: `logger.debug(f"Payload: {expensive_json(obj)}")` evaluates `expensive_json(obj)` **even when `DEBUG` is disabled**! Passing `logger.debug("Payload: %s", obj)` defers `str(obj)` until a handler actually emits the record.
- **Non-Blocking Async Logging (`QueueHandler` + `QueueListener`)**: Standard `FileHandler` and `HTTPHandler` perform **blocking I/O** under a `threading.RLock`. In `asyncio` (FastAPI/aiohttp) or high-throughput APIs, a stalled NFS disk or slow log collector freezes the entire event loop! `QueueHandler` pushes `LogRecord`s into an in-memory `queue.SimpleQueue` in nanoseconds, while a background `QueueListener` thread drains it to disk/network.

```python
import logging
import logging.handlers
import queue
from contextlib import contextmanager
from typing import Iterator


@contextmanager
def setup_nonblocking_logger(log_path: str) -> Iterator[logging.Logger]:
    """
    Configures a non-blocking logger using QueueHandler + QueueListener.
    Main/async threads never block on disk I/O.
    """
    log_queue: queue.SimpleQueue[logging.LogRecord] = queue.SimpleQueue()
    file_handler = logging.FileHandler(log_path, encoding="utf-8")
    file_handler.setFormatter(
        logging.Formatter("%(asctime)s %(levelname)s [%(name)s] %(message)s")
    )

    listener = logging.handlers.QueueListener(log_queue, file_handler, respect_handler_level=True)
    listener.start()

    logger = logging.getLogger("async_safe_app")
    logger.setLevel(logging.INFO)
    logger.propagate = False
    logger.handlers.clear()
    logger.addHandler(logging.handlers.QueueHandler(log_queue))

    try:
        yield logger
    finally:
        listener.stop()  # Flushes remaining queued records cleanly before exit
```

---

## 🚨 Production War Room: Real-World Incident RCAs

### Incident 1: ReDoS Outage Pinning 100% CPU Across All Gunicorn Workers
- **Symptom**: API latency spiked to 30s+ and all 16 Gunicorn workers hit 100% CPU with zero database load, triggered by a single malformed `Authorization` / email header.
- **Root Cause**: An input validator used `re.match(r"^([a-zA-Z0-9]+[_.-]?)+@([a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}$", email)`. An attacker sent `"a" * 35 + "@!"`, triggering $2^{35}$ backtracking steps in C (`_sre`), holding the GIL and starving the entire worker process.
- **Fix**: Replaced nested quantifiers with linear-time character classes / possessive quantifiers (`++`) and added a hard `len(email) <= 254` length guard before running regexes.

### Incident 2: DST Fall-Back Double-Billing & Missed Scheduled Jobs
- **Symptom**: On the first Sunday of November (`America/New_York` 01:00–02:00 fall-back), a billing cron ran twice for `01:15` and an SLA timer computed `-45 minutes` elapsed duration.
- **Root Cause**:
  1. Cron compared naive `datetime.now()` strings without `fold` awareness.
  2. Duration math used `end_local - start_local` on wall-clock datetimes instead of UTC instants (`astimezone(timezone.utc)`).
- **Fix**: Standardized all internal timestamps, DB columns (`TIMESTAMPTZ`), and cron state to **UTC**, converting to `ZoneInfo` **only** at the UI/report presentation boundary.

### Incident 3: `FileHandler` Blocking FastAPI Event Loop During Disk I/O Stall
- **Symptom**: Every 60 seconds, a FastAPI service dropped health checks for 4–8 seconds while CPU was < 5%.
- **Root Cause**: EBS volume burst credits depleted during log bursts; `logging.FileHandler.emit()` blocked on `write()`/`flush()` directly inside `async def` request handlers, freezing the single-threaded `asyncio` loop.
- **Fix**: Switched to `QueueHandler` + `QueueListener` (with a bounded `queue.Queue(maxsize=10_000)` or `SimpleQueue`) so request handlers enqueue in microseconds.

### Incident 4: Multi-Worker `RotatingFileHandler` Log Corruption & `PermissionError`
- **Symptom**: Under 8 Gunicorn worker processes writing to `app.log`, logs were interleaved mid-line, rotated files vanished, and Windows dev servers crashed with `PermissionError: [WinError 32]` during `doRollover()`.
- **Root Cause**: `logging.handlers.RotatingFileHandler` uses a **process-local** `threading.RLock`, NOT an inter-process lock! When two workers hit `maxBytes` simultaneously, they race to `os.rename("app.log", "app.log.1")`.
- **Fix**: In multi-process deployments, log to `stdout`/`stderr` (12-Factor App) and let `systemd`/`journald`/Docker/FluentBit rotate, OR use `WatchedFileHandler` (POSIX) with external `logrotate` (`copytruncate` or `SIGUSR1`), OR route workers over `SocketHandler` to a single collector process.

### Incident 5: `time.time()` NTP Backward Step Breaking Distributed Lock TTLs
- **Symptom**: A leader-election lease using `expires_at = time.time() + 10` stayed locked for 45 minutes after a VM's clock jumped backward during NTP resync.
- **Root Cause**: `time.time()` uses `CLOCK_REALTIME`, which jumps backward or forward on NTP steps.
- **Fix**: Switched all in-process elapsed-time, timeout, rate-limit, and TTL checks to `time.monotonic()` / `time.monotonic_ns()`.

---

## 🛠️ 15+ Production Deep-Dive Scenarios (Heavily Commented)

### Scenario 1: Structured JSON Logger with `contextvars` Request/Trace ID Injection
*Why*: In concurrent `asyncio` or threaded web servers, interleaving logs from 100 simultaneous requests is unreadable without automatic `trace_id` correlation.

```python
import contextvars
import json
import logging
from datetime import datetime, timezone
from typing import Any, Dict

trace_id_var: contextvars.ContextVar[str] = contextvars.ContextVar("trace_id", default="-")


class TraceContextFilter(logging.Filter):
    """Injects the current asyncio/thread contextvar trace_id into every LogRecord."""
    def filter(self, record: logging.LogRecord) -> bool:
        record.trace_id = trace_id_var.get()  # type: ignore[attr-defined]
        return True


class JsonLineFormatter(logging.Formatter):
    """Formats LogRecords as single-line JSON for Datadog/ELK/CloudWatch."""
    def format(self, record: logging.LogRecord) -> str:
        payload: Dict[str, Any] = {
            "ts": datetime.fromtimestamp(record.created, tz=timezone.utc).isoformat(),
            "level": record.levelname,
            "logger": record.name,
            "trace_id": getattr(record, "trace_id", "-"),
            "msg": record.getMessage(),
        }
        if record.exc_info:
            payload["exc"] = self.formatException(record.exc_info)
        return json.dumps(payload, ensure_ascii=False)
```

### Scenario 2: PII & Secret Redaction Filter (`logging.Filter`)
*Why*: Prevents accidental leakage of Bearer tokens, Stripe keys, or SSNs into centralized log aggregators.

```python
import logging
import re

SECRET_PATTERNS = [
    (re.compile(r"(Bearer\s+)[A-Za-z0-9\-._~+/]+=*", re.IGNORECASE), r"\1[REDACTED]"),
    (re.compile(r"\bsk_(?:live|test)_[A-Za-z0-9]{8,}\b"), "[REDACTED_STRIPE_KEY]"),
    (re.compile(r"\b\d{3}-\d{2}-\d{4}\b"), "[REDACTED_SSN]"),
]


class PiiRedactingFilter(logging.Filter):
    """Scrubs sensitive tokens from the formatted message and args before emission."""
    def filter(self, record: logging.LogRecord) -> bool:
        rendered = record.getMessage()
        for pattern, repl in SECRET_PATTERNS:
            rendered = pattern.sub(repl, rendered)
        record.msg = rendered
        record.args = ()
        return True
```

### Scenario 3: `re.Scanner` High-Speed Tokenizer for DSLs / Log Parsing
*Why*: `re.Scanner` (undocumented-but-standard C-backed lexer in `re`) compiles multiple token rules into a single combined regex alternation, scanning text in one pass.

```python
import re
from typing import List, Tuple


def tokenize_filter_expr(expr: str) -> List[Tuple[str, str]]:
    """Tokenizes a search query like `status:500 latency>120.5 "timeout error"` in one pass."""
    scanner = re.Scanner([  # type: ignore[attr-defined]
        (r'"[^"]*"', lambda _s, tok: ("QUOTED", tok[1:-1])),
        (r"[a-zA-Z_][a-zA-Z0-9_]*", lambda _s, tok: ("IDENT", tok)),
        (r"\d+\.\d+|\d+", lambda _s, tok: ("NUMBER", tok)),
        (r">=|<=|!=|[:=<>]", lambda _s, tok: ("OP", tok)),
        (r"\s+", None),  # Skip whitespace
    ])
    tokens, remainder = scanner.scan(expr)
    if remainder:
        raise ValueError(f"Unexpected syntax near: {remainder!r}")
    return tokens
```

### Scenario 4: Monotonic Token-Bucket Rate Limiter (Thread-Safe)
*Why*: Protects downstream APIs from burst traffic using `time.monotonic_ns()` so NTP clock steps never break refill math.

```python
import threading
import time


class TokenBucket:
    """Thread-safe monotonic token bucket rate limiter."""
    def __init__(self, rate_per_sec: float, capacity: float) -> None:
        self._rate = rate_per_sec
        self._capacity = capacity
        self._tokens = capacity
        self._last_ns = time.monotonic_ns()
        self._lock = threading.Lock()

    def allow(self, cost: float = 1.0) -> bool:
        with self._lock:
            now_ns = time.monotonic_ns()
            elapsed_s = (now_ns - self._last_ns) / 1_000_000_000
            self._last_ns = now_ns
            self._tokens = min(self._capacity, self._tokens + elapsed_s * self._rate)
            if self._tokens >= cost:
                self._tokens -= cost
                return True
            return False
```

### Scenario 5: Parsing Strict ISO-8601 Timestamps (Python <3.11 `"Z"` Suffix Gotcha)
*Why*: Before Python 3.11, `datetime.fromisoformat("2026-05-01T12:00:00Z")` raised `ValueError`! Even in 3.11+, untrusted APIs may send naive timestamps without timezone offsets.

```python
from datetime import datetime, timezone


def parse_utc_iso8601(raw: str) -> datetime:
    """
    Parses an ISO-8601 timestamp across Python 3.9-3.13+,
    normalizing 'Z' and rejecting naive timestamps if offset is missing.
    """
    normalized = raw.strip()
    if normalized.endswith(("Z", "z")):
        normalized = normalized[:-1] + "+00:00"
    dt = datetime.fromisoformat(normalized)
    if dt.tzinfo is None:
        raise ValueError(f"Timezone-naive timestamp rejected: {raw!r}")
    return dt.astimezone(timezone.utc)
```

### Scenario 6: Business-Day Calculator & Month-End Clamping Without `dateutil`
*Why*: Adding "1 month" to `2026-01-31` cannot produce `2026-02-31`—it must clamp to `2026-02-28` (or `29` in leap years).

```python
import calendar
from datetime import date, timedelta


def add_months_clamped(d: date, months: int) -> date:
    """Adds `months` (positive or negative) and clamps day to month's last valid day."""
    total_months = (d.year * 12 + (d.month - 1)) + months
    year, month_zero = divmod(total_months, 12)
    month = month_zero + 1
    last_day = calendar.monthrange(year, month)[1]
    return date(year, month, min(d.day, last_day))


def add_business_days(start: date, n: int) -> date:
    """Advances `n` Mon-Fri business days (O(1) arithmetic, no day-by-day loop)."""
    if n < 0:
        raise ValueError("n must be >= 0")
    weeks, rem = divmod(n, 5)
    result = start + timedelta(weeks=weeks)
    while rem > 0:
        result += timedelta(days=1)
        if result.weekday() < 5:  # 0=Mon .. 4=Fri
            rem -= 1
    return result
```

### Scenario 7: Time-Ordered UUIDv7 Generator (Pure Stdlib Python)
*Why*: Random `uuid.uuid4()` causes severe B-Tree page fragmentation in PostgreSQL/MySQL primary keys. UUIDv7 (RFC 9562) embeds a 48-bit millisecond Unix timestamp in the high bits for sequential index inserts!

```python
import os
import time
import uuid


def uuid7() -> uuid.UUID:
    """Generates an RFC 9562 UUIDv7 (48-bit ms timestamp + random bits)."""
    ts_ms = time.time_ns() // 1_000_000
    rand_bytes = os.urandom(10)
    # 48 bits timestamp | 4 bits version (0111) | 12 bits rand_a | 2 bits variant (10) | 62 bits rand_b
    rand_a = int.from_bytes(rand_bytes[:2], "big") & 0x0FFF
    rand_b = int.from_bytes(rand_bytes[2:], "big") & 0x3FFFFFFFFFFFFFFF

    val = (ts_ms << 80) | (0x7 << 76) | (rand_a << 64) | (0x2 << 62) | rand_b
    return uuid.UUID(int=val)
```

### Scenario 8: Safe `shlex.split()` vs `shlex.quote()` Command Builder
*Why*: Prevents shell injection when logging or invoking shell commands, while handling quoted arguments with spaces cleanly.

```python
import shlex
import subprocess
from typing import List


def run_safe_parsed_cmd(user_cmd_line: str, allowed_bins: set[str]) -> str:
    """Tokenizes a command string safely without shell=True and enforces an allowlist."""
    argv: List[str] = shlex.split(user_cmd_line)
    if not argv or argv[0] not in allowed_bins:
        raise PermissionError(f"Command not allowed: {argv[0] if argv else '<empty>'}")
    proc = subprocess.run(argv, capture_output=True, text=True, check=True)
    return proc.stdout
```

### Scenario 9: `functools.lru_cache` Memory Leak on Instance Methods (`self`)
*Why*: Decorating a method `def fetch(self, key):` with `@lru_cache` stores `self` in the class-level cache dict, preventing the instance from ever being garbage-collected!

```python
from functools import lru_cache


class SafeCachedClient:
    """Avoids `self` retention by storing a per-instance lru_cache in __init__."""
    def __init__(self, endpoint: str) -> None:
        self.endpoint = endpoint
        # Bound per instance; garbage-collected when `self` is collected!
        self.resolve = lru_cache(maxsize=256)(self._resolve_uncached)

    def _resolve_uncached(self, key: str) -> str:
        return f"{self.endpoint}/{key}"
```

### Scenario 10: Dynamic Log-Level Switching via `SIGUSR1` / Admin Endpoint
*Why*: Toggle `DEBUG` logging in a live production worker without restarting it or losing in-flight connections.

```python
import logging
import signal


def install_dynamic_loglevel_signal(logger_name: str = "") -> None:
    """Toggles a logger between INFO and DEBUG on SIGUSR1 (POSIX)."""
    if not hasattr(signal, "SIGUSR1"):
        return

    def _toggle(_signum: int, _frame: object) -> None:
        target = logging.getLogger(logger_name)
        new_level = logging.DEBUG if target.level != logging.DEBUG else logging.INFO
        target.setLevel(new_level)
        target.warning("Log level dynamically switched to %s", logging.getLevelName(new_level))

    signal.signal(signal.SIGUSR1, _toggle)
```

### Scenario 11: Multi-Pattern Regex Alternation Ordering & Named-Group Dispatch
*Why*: In NFA engines, `foo|foobar` matches `foo` and stops, leaving `bar` unmatched! Always order longer/more-specific alternatives first, or anchor with `\b`.

```python
import re
from typing import Dict

LOG_EVENT_RE = re.compile(
    r"^(?P<ts>\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?Z)\s+"
    r"(?P<level>CRITICAL|ERROR|WARN(?:ING)?|INFO|DEBUG)\s+"
    r"\[(?P<service>[a-zA-Z0-9_.-]+)\]\s+"
    r"(?P<message>.+)$"
)


def parse_structured_log_line(line: str) -> Dict[str, str] | None:
    """Parses a canonical log line into named fields using a pre-compiled pattern."""
    m = LOG_EVENT_RE.match(line.rstrip("\r\n"))
    return m.groupdict() if m else None
```

### Scenario 12: `re.sub()` with Callback Function for Dynamic Transformations
*Why*: When replacing matches with computed values (e.g., redacting credit cards while keeping last 4 digits, or converting `snake_case` to `camelCase`).

```python
import re

PAN_RE = re.compile(r"\b(?:\d[ -]?){12,15}(\d{4})\b")
SNAKE_RE = re.compile(r"_([a-z])")


def mask_card_numbers(text: str) -> str:
    """Masks PANs while preserving the last 4 digits for support correlation."""
    return PAN_RE.sub(lambda m: f"****-****-****-{m.group(1)}", text)


def snake_to_camel(identifier: str) -> str:
    """Converts snake_case to camelCase using a regex callback."""
    return SNAKE_RE.sub(lambda m: m.group(1).upper(), identifier)
```

### Scenario 13: ReDoS-Safe Regex Testing Harness (Timeout / Complexity Smoke Test)
*Why*: Before deploying user-provided or complex regexes in CI, test them against pathological inputs (repeated prefixes + failing suffix).

```python
import re
import time


def assert_linear_regex(pattern: str, probe_char: str = "a", fail_char: str = "!") -> None:
    """
    Smoke-tests a regex for catastrophic backtracking by comparing n=18 vs n=26.
    Exponential O(2^n) engines jump >100x; linear O(n) engines stay <2x.
    """
    compiled = re.compile(pattern)
    t_small_start = time.perf_counter()
    compiled.search(probe_char * 18 + fail_char)
    t_small = max(time.perf_counter() - t_small_start, 1e-6)

    t_large_start = time.perf_counter()
    compiled.search(probe_char * 26 + fail_char)
    t_large = time.perf_counter() - t_large_start

    if t_large > 0.05 and (t_large / t_small) > 20:
        raise AssertionError(
            f"Potential ReDoS in {pattern!r}: n=18 took {t_small*1000:.2f}ms, "
            f"n=26 took {t_large*1000:.2f}ms"
        )
```

### Scenario 14: `ZoneInfo` TZif Transition Inspector & DST Audit Helper
*Why*: Auditing upcoming DST transitions for a region (e.g., for airline scheduling, shift billing, or cron maintenance windows).

```python
from datetime import datetime, timedelta, timezone
from typing import List, Tuple
from zoneinfo import ZoneInfo


def find_dst_transitions(tz_name: str, year: int) -> List[Tuple[datetime, str, str]]:
    """Finds all UTC offset transitions in `year` for `tz_name` by hourly probing."""
    tz = ZoneInfo(tz_name)
    transitions: List[Tuple[datetime, str, str]] = []
    cur = datetime(year, 1, 1, 0, 0, tzinfo=timezone.utc)
    end = datetime(year + 1, 1, 1, 0, 0, tzinfo=timezone.utc)
    prev_offset = cur.astimezone(tz).utcoffset()

    while cur < end:
        nxt = cur + timedelta(hours=1)
        nxt_offset = nxt.astimezone(tz).utcoffset()
        if nxt_offset != prev_offset:
            transitions.append((
                nxt.astimezone(tz),
                str(prev_offset),
                str(nxt_offset),
            ))
            prev_offset = nxt_offset
        cur = nxt
    return transitions
```

### Scenario 15: `logging.config.dictConfig` Production Blueprint (Console + Rotating + Error File)
*Why*: Declarative `dictConfig` prevents duplicate handlers on module reload and cleanly separates `INFO` stdout from `ERROR` file alerts.

```python
import logging
import logging.config


def configure_production_logging(error_log_path: str = "errors.log", level: str = "INFO") -> None:
    """Configures root + app loggers declaratively via dictConfig."""
    logging.config.dictConfig({
        "version": 1,
        "disable_existing_loggers": False,
        "formatters": {
            "standard": {
                "format": "%(asctime)s | %(levelname)-8s | %(name)s:%(lineno)d | %(message)s",
                "datefmt": "%Y-%m-%dT%H:%M:%S%z",
            },
        },
        "handlers": {
            "console": {
                "class": "logging.StreamHandler",
                "level": level,
                "formatter": "standard",
                "stream": "ext://sys.stdout",
            },
            "error_file": {
                "class": "logging.handlers.RotatingFileHandler",
                "level": "ERROR",
                "formatter": "standard",
                "filename": error_log_path,
                "maxBytes": 10 * 1024 * 1024,
                "backupCount": 5,
                "encoding": "utf-8",
            },
        },
        "root": {
            "level": level,
            "handlers": ["console", "error_file"],
        },
    })
```

### Scenario 16: `logging.MemoryHandler` — Buffering Debug Logs Until an Error Occurs
*Why*: You want `DEBUG` breadcrumbs **only** when a request fails with `ERROR`/`CRITICAL`, avoiding 99% of disk/network log volume during healthy traffic!

```python
import logging
import logging.handlers


def attach_flight_recorder_handler(target_handler: logging.Handler, capacity: int = 200) -> logging.handlers.MemoryHandler:
    """
    Buffers up to 200 DEBUG/INFO records in RAM and flushes them to `target_handler`
    ONLY when a record of level >= ERROR is logged.
    """
    mem_handler = logging.handlers.MemoryHandler(
        capacity=capacity,
        flushLevel=logging.ERROR,
        target=target_handler,
        flushOnClose=False,
    )
    mem_handler.setLevel(logging.DEBUG)
    return mem_handler
```

### Scenario 17: Exponential Backoff with Full Jitter & Deadline Cap
*Why*: Classic exponential backoff without jitter causes "thundering herd" synchronized retries when a downstream database recovers.

```python
import random
import time
from typing import Callable, TypeVar

T = TypeVar("T")


def retry_full_jitter(
    fn: Callable[[], T],
    max_attempts: int = 5,
    base_delay_s: float = 0.1,
    max_delay_s: float = 5.0,
    total_deadline_s: float = 15.0,
) -> T:
    """AWS-style Full Jitter retry bounded by a monotonic total deadline."""
    deadline = time.monotonic() + total_deadline_s
    for attempt in range(max_attempts):
        try:
            return fn()
        except Exception:
            if attempt == max_attempts - 1:
                raise
            cap = min(max_delay_s, base_delay_s * (2 ** attempt))
            sleep_s = random.uniform(0.0, cap)
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise TimeoutError("Retry deadline exceeded")
            time.sleep(min(sleep_s, remaining))
    raise AssertionError("Unreachable")
```

### Scenario 18: `datetime` Precision Truncation & Bucketing (Flooring to 5-Minute Windows)
*Why*: Aggregating metrics or time-series events into fixed 5-minute or 1-hour tumbling windows.

```python
from datetime import datetime, timezone


def floor_datetime_minutes(dt: datetime, bucket_minutes: int = 5) -> datetime:
    """Floors an aware datetime to the nearest `bucket_minutes` boundary in UTC."""
    utc_dt = dt.astimezone(timezone.utc)
    floored_min = (utc_dt.minute // bucket_minutes) * bucket_minutes
    return utc_dt.replace(minute=floored_min, second=0, microsecond=0)
```

---

## 📊 Complete Reference Tables

### Table 1: `re` Engine Syntax, Quantifiers & Python 3.11+ Safety Features

| Construct | Meaning | Backtracking? | Note |
| :--- | :--- | :---: | :--- |
| `*`, `+`, `?`, `{m,n}` | Greedy quantifiers | Yes | Match as much as possible, backtrack on failure |
| `*?`, `+?`, `??`, `{m,n}?` | Lazy (non-greedy) quantifiers | Yes | Match as little as possible, expand on failure |
| `*+`, `++`, `?+`, `{m,n}+` | **Possessive quantifiers (3.11+)** | **No** | Never give back matched characters; prevents ReDoS |
| `(?>...)` | **Atomic group (3.11+)** | **No** | Locks sub-match once exited; prevents ReDoS |
| `(?:...)` | Non-capturing group | Yes | Avoids allocating group slots when capture isn't needed |
| `(?P<name>...)` | Named capturing group | Yes | Access via `m.group("name")` or `m.groupdict()` |
| `(?=...)` / `(?!...)` | Positive / negative lookahead | Yes | Zero-width assertion; doesn't consume characters |
| `(?<=...)` / `(?<!...)` | Positive / negative lookbehind | Yes | Requires fixed-width pattern in stdlib `re` |

### Table 2: `re` Compilation Flags

| Flag | Short | Effect |
| :--- | :--- | :--- |
| `re.IGNORECASE` | `re.I` | Case-insensitive matching |
| `re.MULTILINE` | `re.M` | `^` and `$` match start/end of **each line** (not just string) |
| `re.DOTALL` | `re.S` | `.` matches `\n` as well |
| `re.VERBOSE` | `re.X` | Allows whitespace and `# comments` inside multi-line regexes |
| `re.ASCII` | `re.A` | Restricts `\w`, `\d`, `\s`, `\b` to ASCII instead of full Unicode |

### Table 3: `logging` Levels, Numeric Values & `LogRecord` Attributes

| Level | Numeric | When to Use |
| :--- | :---: | :--- |
| `CRITICAL` | `50` | Process cannot continue; immediate page/alert |
| `ERROR` | `40` | Operation failed; requires investigation |
| `WARNING` | `30` | Unexpected/degraded state, but recovered or continuing |
| `INFO` | `20` | Normal lifecycle milestones (startup, job complete, config loaded) |
| `DEBUG` | `10` | Detailed diagnostic state (disabled in production by default) |

Common `Formatter` attributes: `%(asctime)s`, `%(levelname)s`, `%(name)s`, `%(filename)s`, `%(lineno)d`, `%(funcName)s`, `%(process)d`, `%(threadName)s`, `%(message)s`.

### Table 4: `datetime` Format Codes (`strftime` / `strptime`) & Pitfalls

| Code | Meaning | Example | Pitfall |
| :--- | :--- | :--- | :--- |
| `%Y-%m-%d` | ISO Date (4-digit year) | `2026-12-19` | Use `%G-W%V-%u` for ISO week-year (`%Y` mismatches near Jan 1!) |
| `%H:%M:%S` | 24-hour time | `14:33:23` | `%I` is 12-hour (requires `%p` AM/PM) |
| `%f` | Microseconds (6 digits) | `042500` | `strptime` fails if input has 9-digit nanoseconds! |
| `%z` | UTC offset | `+0000` / `-05:00` | Naive `datetime` produces empty string `""` |
| `%Z` | Timezone abbreviation | `EST`, `UTC` | **Ambiguous** (`CST` = China, Cuba, or US Central); never parse with `%Z` |

---

## ⚙️ Deep-Dive Architecture: Unicode Regex Pitfalls, `NullHandler` for Libraries, `TimedRotatingFileHandler` & Cron DST Scheduling

### 1. Unicode Normalization (`unicodedata`) Before Regex Matching & Comparisons

Two strings that look identical on screen—`"café"` (`U+00E9` precomposed NFC) and `"cafe\u0301"` (`e` + combining acute accent NFD)—**fail `==` and fail regexes** unless normalized first!
Furthermore, homoglyph/compatibility characters like `"１２３"` (full-width digits) match `\d` in Python `re` (unless `re.ASCII` is set), which can bypass naive validation.

```python
import re
import unicodedata

ASCII_ALNUM_RE = re.compile(r"^[A-Za-z0-9_-]{3,32}$", re.ASCII)


def normalize_and_validate_username(raw: str) -> str:
    """
    Applies NFKC normalization (folds full-width/compatibility chars) and validates
    with re.ASCII so Unicode lookalike digits cannot sneak past \\w or \\d.
    """
    normalized = unicodedata.normalize("NFKC", raw).strip()
    if not ASCII_ALNUM_RE.match(normalized):
        raise ValueError(f"Invalid username after NFKC normalization: {raw!r}")
    return normalized
```

### 2. Library Logging Rule: Always Attach `logging.NullHandler()` (Never `basicConfig()`)

If you author a reusable Python library:
- **NEVER** call `logging.basicConfig()` or attach `StreamHandler` at import time—it hijacks the host application's root logger!
- **ALWAYS** attach `logging.getLogger(__name__).addHandler(logging.NullHandler())` so users who haven't configured logging don't see `"No handlers could be found"` warnings, while applications that do configure logging receive your library's records cleanly via propagation.

```python
import logging

# Inside your_library/__init__.py
library_logger = logging.getLogger("my_sdk")
library_logger.addHandler(logging.NullHandler())
```

### 3. `TimedRotatingFileHandler(utc=True)` vs Local-Time Rollover Bugs

By default, `TimedRotatingFileHandler(..., when="midnight")` uses **local wall-clock time** (`utc=False`). On DST spring-forward/fall-back nights, `23:59` -> `00:00` can trigger duplicate rollovers or skip a day! Always set `utc=True` in production services.

```python
import logging
import logging.handlers


def create_utc_midnight_handler(log_path: str, backup_days: int = 30) -> logging.Handler:
    """Creates a daily rotating file handler anchored to UTC midnight."""
    handler = logging.handlers.TimedRotatingFileHandler(
        filename=log_path,
        when="midnight",
        interval=1,
        backupCount=backup_days,
        encoding="utf-8",
        utc=True,
    )
    handler.suffix = "%Y-%m-%d"
    return handler
```

### 4. `datetime.isocalendar()` vs `%Y` Year-Boundary Trap

On `2026-12-31` or `2025-12-29`, the calendar year and the **ISO week-year** can differ!
- `date(2024, 12, 30).strftime("%Y-W%V")` produces `"2024-W01"` (WRONG! Week 1 of 2025!).
- `date(2024, 12, 30).strftime("%G-W%V-%u")` produces `"2025-W01-1"` (CORRECT!).
Always pair `%G` (ISO week-year) with `%V` (ISO week) and `%u` (ISO weekday 1–7).

```python
from datetime import date


def iso_week_label(d: date) -> str:
    """Formats a date using consistent ISO week-year (%G) and ISO week (%V)."""
    iso = d.isocalendar()
    return f"{iso.year}-W{iso.week:02d}-{iso.weekday}"
```

### 5. DST-Safe Daily Scheduler: Computing Next Run in a Target `ZoneInfo`

If a customer schedules a daily report for `"02:30"` in `"America/New_York"`:
- On normal days: runs at `02:30` local time.
- On **Spring Forward** (`02:30` does not exist): `fold=0` vs `fold=1` check detects the gap and schedules immediately after the gap (`03:00`) or skips cleanly according to policy.
- On **Fall Back** (`01:30` happens twice): `fold=0` ensures it runs **once** on the first occurrence rather than firing twice!

```python
from datetime import datetime, time, timedelta, timezone
from zoneinfo import ZoneInfo


def next_daily_run_utc(
    now_utc: datetime,
    target_time: time,
    tz_name: str,
) -> datetime:
    """
    Computes the next UTC instant for a daily local-time schedule in `tz_name`,
    running once on fall-back days (fold=0) and advancing past spring-forward gaps.
    """
    tz = ZoneInfo(tz_name)
    local_now = now_utc.astimezone(tz)
    candidate_date = local_now.date()

    for _ in range(3):  # Check today, tomorrow, day after
        naive_cand = datetime.combine(candidate_date, target_time)
        aware_cand = naive_cand.replace(tzinfo=tz, fold=0)
        cand_utc = aware_cand.astimezone(timezone.utc)

        # Detect spring-forward gap: round-trip back to tz changes the wall clock
        round_trip = cand_utc.astimezone(tz).replace(tzinfo=None)
        if round_trip != naive_cand:
            # Shift to the exact transition instant (just after the gap)
            aware_cand = round_trip.replace(tzinfo=tz)
            cand_utc = aware_cand.astimezone(timezone.utc)

        if cand_utc > now_utc:
            return cand_utc
        candidate_date += timedelta(days=1)

    raise RuntimeError("Failed to compute next run")
```

### 6. `timeit` & Benchmarking Pitfalls: Warmup, GC & `perf_counter_ns`

- **Don't benchmark with `time.time()`**: Subject to NTP drift and lower resolution on Windows.
- **Avoid `list` / `dict` allocation skew**: `gc` pauses can spike a single iteration; report **median / p95** across multiple rounds rather than `min` alone, or use `timeit.repeat()`.

```python
import statistics
import time
from typing import Callable, Dict


def microbenchmark(fn: Callable[[], object], rounds: int = 7, iters_per_round: int = 10_000) -> Dict[str, float]:
    """Runs a warmup + multi-round benchmark using perf_counter_ns()."""
    fn()  # Warmup caches / imports
    per_iter_ns: list[float] = []
    for _ in range(rounds):
        t0 = time.perf_counter_ns()
        for _ in range(iters_per_round):
            fn()
        t1 = time.perf_counter_ns()
        per_iter_ns.append((t1 - t0) / iters_per_round)
    return {
        "min_ns": round(min(per_iter_ns), 2),
        "median_ns": round(statistics.median(per_iter_ns), 2),
        "stdev_ns": round(statistics.stdev(per_iter_ns), 2) if len(per_iter_ns) > 1 else 0.0,
    }
```

### 7. Complete Production Observability & Audit Pipeline (End-to-End Blueprint)

Combines `QueueHandler`, `QueueListener`, `TraceContextFilter`, `PiiRedactingFilter`, `JsonLineFormatter`, `ZoneInfo`, and monotonic latency measurement into one cohesive module.

```python
import contextvars
import json
import logging
import logging.handlers
import queue
import re
import time
from contextlib import contextmanager
from datetime import datetime, timezone
from typing import Any, Dict, Iterator
from zoneinfo import ZoneInfo

REQ_ID: contextvars.ContextVar[str] = contextvars.ContextVar("req_id", default="none")
SECRET_RE = re.compile(r"(Bearer\s+)[A-Za-z0-9._-]+", re.IGNORECASE)


class ObservabilityFilter(logging.Filter):
    """Attaches req_id and redacts Bearer tokens in one pass."""
    def filter(self, record: logging.LogRecord) -> bool:
        record.req_id = REQ_ID.get()  # type: ignore[attr-defined]
        msg = record.getMessage()
        record.msg = SECRET_RE.sub(r"\1[REDACTED]", msg)
        record.args = ()
        return True


class StructuredJsonFormatter(logging.Formatter):
    """Emits compact UTC ISO-8601 JSON log lines."""
    def format(self, record: logging.LogRecord) -> str:
        doc: Dict[str, Any] = {
            "ts": datetime.fromtimestamp(record.created, tz=timezone.utc).isoformat(),
            "level": record.levelname,
            "req_id": getattr(record, "req_id", "none"),
            "logger": record.name,
            "msg": record.getMessage(),
        }
        if record.exc_info:
            doc["exc"] = self.formatException(record.exc_info)
        return json.dumps(doc, separators=(",", ":"))


@contextmanager
def async_observability_logger(log_file: str) -> Iterator[logging.Logger]:
    """Starts a non-blocking QueueListener backed by a UTF-8 file handler."""
    q: queue.SimpleQueue[logging.LogRecord] = queue.SimpleQueue()
    fh = logging.FileHandler(log_file, encoding="utf-8")
    fh.setFormatter(StructuredJsonFormatter())
    fh.addFilter(ObservabilityFilter())

    listener = logging.handlers.QueueListener(q, fh, respect_handler_level=True)
    listener.start()

    log = logging.getLogger("obs.pipeline")
    log.setLevel(logging.INFO)
    log.propagate = False
    log.handlers.clear()
    log.addHandler(logging.handlers.QueueHandler(q))
    try:
        yield log
    finally:
        listener.stop()
```

---

## 📋 Table 5: `logging` Handler Catalog & Selection Guide

| Handler | Destination | Thread-Safe? | Multi-Process Safe? | Best For |
| :--- | :--- | :---: | :---: | :--- |
| `StreamHandler` | `sys.stdout` / `sys.stderr` | Yes | Yes (line-buffered OS pipe) | Containers, Kubernetes, 12-Factor apps |
| `FileHandler` | Single file | Yes | **No** (interleaving on large writes) | Single-process CLI tools |
| `RotatingFileHandler` | Size-capped files | Yes | **No** (rollover race!) | Single-process daemons |
| `TimedRotatingFileHandler` | Time-rolled files | Yes | **No** (rollover race!) | Single-process services (set `utc=True`) |
| `WatchedFileHandler` | Reopens if rotated externally | Yes | Yes (with `logrotate`) | Linux `systemd` / `logrotate` services |
| `QueueHandler` + `QueueListener` | In-memory queue -> worker thread | Yes | N/A (in-process) | `asyncio` / FastAPI / high-RPS APIs |
| `NullHandler` | `/dev/null` (no-op) | Yes | Yes | Reusable libraries & SDKs |

## 📋 Table 6: Datetime, Regex & Logging Anti-Patterns vs Production Fixes

| Anti-Pattern | Failure Mode | Production Fix |
| :--- | :--- | :--- |
| `datetime.now()` (naive) | Breaks across DST & multi-region servers | `datetime.now(timezone.utc)` |
| `dt.replace(tzinfo=ZoneInfo(...))` | Corrupts timestamp by offset hours | `dt.astimezone(ZoneInfo(...))` |
| `time.time()` for TTL / duration | Negative elapsed time on NTP step | `time.monotonic()` / `time.monotonic_ns()` |
| Nested quantifiers `(a+)+$` in `re` | $O(2^n)$ ReDoS CPU lockup | Possessive `++` / atomic `(?>...)` (3.11+) + length cap |
| `re.match(dyn_pat, s)` in loop | Thrashing 512-entry `re` cache | `re.compile()` once at module scope |
| `logger.debug(f"{heavy()}")` | Evaluates `heavy()` even when `DEBUG` is off | `logger.debug("val=%s", val)` or `isEnabledFor()` |
| `RotatingFileHandler` in 8 workers | Corrupted logs / `PermissionError` on rollover | Log JSON to `stdout` or use `WatchedFileHandler` |
| `FileHandler` inside `async def` | Blocks `asyncio` event loop on disk flush | `QueueHandler` + `QueueListener` |

---

## 🔍 Advanced Internals: `re.DEBUG` Opcodes, `LoggerAdapter`, `ZoneInfo` Caching & Daily Utilities

### 8. Inspecting Compiled Regex Bytecode with `re.DEBUG`

Just like `dis.dis()` shows Python bytecode, `re.compile(pattern, re.DEBUG)` prints the `_sre` VM opcodes (`BRANCH`, `MAX_REPEAT`, `SUBPATTERN`, `IN`). Spotting nested `MAX_REPEAT` blocks inside `MAX_REPEAT` immediately reveals ReDoS risk during code review!

```python
import io
import re
from contextlib import redirect_stdout


def dump_regex_opcodes(pattern: str) -> str:
    """Captures the internal _sre opcode tree for a regex pattern."""
    buf = io.StringIO()
    with redirect_stdout(buf):
        re.compile(pattern, re.DEBUG)
    return buf.getvalue()
```

### 9. `logging.LoggerAdapter` vs `extra={...}` (Avoiding `KeyError` in Formatters)

Passing `logger.info("Paid", extra={"tenant_id": "t_42"})` works—**until** another module logs without `extra={"tenant_id": ...}` and your `Formatter("%(tenant_id)s ...")` crashes with `KeyError: 'tenant_id'`!
Use `logging.LoggerAdapter` or a `logging.Filter` that guarantees default values for custom fields on every `LogRecord`.

```python
import logging
from typing import Any, MutableMapping, Tuple


class TenantLoggerAdapter(logging.LoggerAdapter):
    """Automatically merges `tenant_id` into every log record's extra dict."""
    def process(self, msg: Any, kwargs: MutableMapping[str, Any]) -> Tuple[Any, MutableMapping[str, Any]]:
        extra = dict(self.extra or {})
        extra.update(kwargs.get("extra") or {})
        kwargs["extra"] = extra
        return msg, kwargs
```

### 10. Scenario 19: Sliding-Window Rate Limiter & Sub-Second Precision Debouncer
*Why*: Fixed 1-minute buckets allow 2x burst traffic at `:59` and `:00`. A monotonic sliding-window deque enforces exact N requests per `window_seconds`.

```python
import collections
import threading
import time
from typing import Deque


class SlidingWindowLimiter:
    """Exact sliding-window rate limiter backed by monotonic_ns timestamps."""
    def __init__(self, max_calls: int, window_seconds: float) -> None:
        self._max_calls = max_calls
        self._window_ns = int(window_seconds * 1_000_000_000)
        self._timestamps: Deque[int] = collections.deque()
        self._lock = threading.Lock()

    def allow(self) -> bool:
        now = time.monotonic_ns()
        cutoff = now - self._window_ns
        with self._lock:
            while self._timestamps and self._timestamps[0] <= cutoff:
                self._timestamps.popleft()
            if len(self._timestamps) < self._max_calls:
                self._timestamps.append(now)
                return True
            return False
```

### 11. Scenario 20: Human-Readable Duration Parser & Formatter (`"2h30m15s"` <-> `timedelta`)
*Why*: CLI flags and config files are far friendlier with `"15m"` or `"2h30m"` than raw `"900"` or `"9000"` seconds.

```python
import re
from datetime import timedelta

DURATION_TOKEN_RE = re.compile(r"(?P<value>\d+(?:\.\d+)?)(?P<unit>ms|s|m|h|d|w)", re.IGNORECASE)
UNIT_SECONDS = {
    "ms": 0.001,
    "s": 1.0,
    "m": 60.0,
    "h": 3600.0,
    "d": 86400.0,
    "w": 604800.0,
}


def parse_duration(spec: str) -> timedelta:
    """Parses compound duration strings like '1d2h30m' into a timedelta."""
    cleaned = spec.strip()
    if not cleaned:
        raise ValueError("Empty duration string")
    total_sec = 0.0
    pos = 0
    for m in DURATION_TOKEN_RE.finditer(cleaned):
        if m.start() != pos:
            raise ValueError(f"Invalid duration syntax near {cleaned[pos:]!r}")
        total_sec += float(m.group("value")) * UNIT_SECONDS[m.group("unit").lower()]
        pos = m.end()
    if pos != len(cleaned):
        raise ValueError(f"Trailing invalid duration syntax: {cleaned[pos:]!r}")
    return timedelta(seconds=total_sec)
```

### 12. Scenario 21: `ZoneInfo.clear_cache()` & Memory Footprint in Multi-Tenant Timezone Apps
*Why*: `ZoneInfo("America/New_York")` caches `ZoneInfo` instances globally. In unit tests mocking `TZPATH` or long-running apps loading thousands of custom TZif files, `ZoneInfo.clear_cache()` resets the cache cleanly.

```python
from datetime import datetime, timezone
from zoneinfo import ZoneInfo, available_timezones


def is_valid_iana_tz(tz_name: str) -> bool:
    """Validates an IANA timezone name against the system/tzdata database."""
    return tz_name in available_timezones()


def convert_utc_to_many(utc_dt: datetime, tz_names: list[str]) -> dict[str, str]:
    """Converts a single UTC instant into multiple validated IANA timezones."""
    if utc_dt.tzinfo is None:
        utc_dt = utc_dt.replace(tzinfo=timezone.utc)
    return {
        name: utc_dt.astimezone(ZoneInfo(name)).isoformat()
        for name in tz_names
        if is_valid_iana_tz(name)
    }
```

### 13. Scenario 22: Safe Multiline Log Parser (`re.MULTILINE` + `re.DOTALL` Streaming)
*Why*: Java/Python stack traces span multiple lines inside a single log event. Splitting by `\n` breaks stack traces! Use a timestamp-anchored lookahead `(?=^\d{4}-\d{2}-\d{2}T|\Z)` to group each event cleanly.

```python
import re
from typing import Iterator

MULTILINE_EVENT_RE = re.compile(
    r"^(?P<ts>\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z)\s+(?P<level>INFO|WARN|ERROR)\s+"
    r"(?P<body>.*?)(?=^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z\s+|\Z)",
    re.MULTILINE | re.DOTALL,
)


def iter_multiline_log_events(raw_log: str) -> Iterator[dict[str, str]]:
    """Groups multiline stack traces with their parent timestamped log entry."""
    for m in MULTILINE_EVENT_RE.finditer(raw_log):
        yield {
            "ts": m.group("ts"),
            "level": m.group("level"),
            "body": m.group("body").strip(),
        }
```

### 14. Scenario 23: `logging.captureWarnings(True)` — Unifying `warnings.warn()` into `logging`
*Why*: Libraries emit `DeprecationWarning` / `UserWarning` to `sys.stderr` via `warnings`, bypassing your JSON log formatter. `logging.captureWarnings(True)` routes all Python warnings through the `"py.warnings"` logger!

```python
import logging
import warnings


def route_warnings_to_logging(level: int = logging.WARNING) -> None:
    """Captures stdlib/third-party warnings into the structured logging pipeline."""
    logging.captureWarnings(True)
    warn_logger = logging.getLogger("py.warnings")
    warn_logger.setLevel(level)
    # Example: warnings.warn("Legacy API deprecated", DeprecationWarning)
```

### 15. Scenario 24: `calendar.monthrange` & Quarter / Fiscal-Year Date Utilities
*Why*: Financial reporting often requires exact quarter start/end dates and leap-year-safe fiscal period calculations.

```python
import calendar
from datetime import date
from typing import Tuple


def quarter_bounds(d: date) -> Tuple[date, date]:
    """Returns (first_day, last_day) of the calendar quarter containing `d`."""
    q_index = (d.month - 1) // 3
    start_month = q_index * 3 + 1
    end_month = start_month + 2
    last_day = calendar.monthrange(d.year, end_month)[1]
    return date(d.year, start_month, 1), date(d.year, end_month, last_day)
```

### 16. Table 7: `time` / `datetime` / `zoneinfo` Precision & Limits

| Type / Function | Resolution | Range | Timezone-Aware? |
| :--- | :--- | :--- | :---: |
| `datetime.datetime` | 1 microsecond (`1e-6` s) | Year `0001`–`9999` | Optional (`tzinfo` / `ZoneInfo`) |
| `time.time_ns()` | OS-dependent (ns/us) | Epoch `1970-01-01`+ | Always UTC epoch (int nanoseconds) |
| `time.monotonic_ns()` | OS-dependent (ns/us) | Process/boot relative | N/A (monotonic counter only) |
| `uuid.uuid4()` | N/A (122 random bits) | $2^{122}$ space | N/A |
| `uuid7()` (RFC 9562) | 1 millisecond (48 bits) | Year `1970`–`10889` | Always UTC epoch ms |

### Quick Diagnostic Checklist for Datetime, Regex & Logging
1. **Are all stored/wire datetimes UTC-aware?** Use `datetime.now(timezone.utc)` and convert to `ZoneInfo` only at display time.
2. **Are timeouts and rate limiters monotonic?** Use `time.monotonic_ns()`, never `time.time()`.
3. **Are all regexes free of nested quantifiers?** Use Python 3.11+ `++` / `(?>...)` and pre-compile at module scope.
4. **Is `asyncio` / web-worker logging non-blocking?** Use `QueueHandler` + `QueueListener` or `stdout` JSON.
5. **Are secrets/PII scrubbed?** Attach a `logging.Filter` that redacts `Bearer` tokens, API keys, and card numbers.

---

## 🧠 Deep-Dive Extras: TZif Binary Header Inspector, `re` Lookaround Traps, `SocketHandler` Wire Format & Scheduling

### Scenario 25: Inspecting Raw IANA TZif Binary Headers
*Why*: Understanding how `zoneinfo` reads `/usr/share/zoneinfo` or `tzdata` TZif files (magic bytes `TZif2` / `TZif3`) helps debug mismatched OS vs container timezone databases.

```python
import struct
from pathlib import Path
from typing import Dict


def parse_tzif_header(tzif_bytes: bytes) -> Dict[str, object]:
    """Parses the 44-byte RFC 8536 TZif header from a zoneinfo binary file."""
    if len(tzif_bytes) < 44 or tzif_bytes[:4] != b"TZif":
        raise ValueError("Not a valid TZif binary file")
    version_byte = tzif_bytes[4:5].decode("ascii", errors="replace")
    # 15 reserved zero bytes, followed by six 32-bit big-endian counts
    isutcnt, isstdcnt, leapcnt, timecnt, typecnt, charcnt = struct.unpack(">6I", tzif_bytes[20:44])
    return {
        "version": version_byte or "1",
        "transition_count": timecnt,
        "local_time_types": typecnt,
        "leap_seconds": leapcnt,
        "tz_abbrev_bytes": charcnt,
        "isut_flags": isutcnt,
        "isstd_flags": isstdcnt,
    }
```

### Scenario 26: Regex Lookbehind Fixed-Width Limitation & Workarounds
*Why*: In Python's stdlib `re`, `(?<=\s+)` raises `re.error: look-behind requires fixed-width pattern`. You can either use a capturing group `r"\s+(\w+)"`, or use `regex` (third-party), or split/match anchors cleanly.

```python
import re
from typing import List

# Fixed-width lookbehind works in stdlib `re`: (?<=prefix)
DOLLAR_AMOUNT_RE = re.compile(r"(?<=\$)\d+(?:,\d{3})*(?:\.\d{2})?")
# Variable-width prefix? Match prefix outside capture group instead of lookbehind!
KV_VALUE_RE = re.compile(r"(?:^|[;\s])token=([A-Za-z0-9._-]+)")


def extract_dollar_amounts(text: str) -> List[str]:
    return DOLLAR_AMOUNT_RE.findall(text)


def extract_tokens(text: str) -> List[str]:
    return KV_VALUE_RE.findall(text)
```

### Scenario 27: `logging.handlers.SocketHandler` Custom Receiver Warning (Pickle Security!)
*Why*: `logging.handlers.SocketHandler` serializes `LogRecord`s using **`pickle`** over TCP! Never expose a `SocketHandler` receiver port (`9020`) to untrusted networks—anyone who can connect can execute arbitrary code via `pickle`! For network logging, use TLS + JSON over TCP/HTTP or OpenTelemetry/syslog.

```python
import json
import logging
import urllib.request


class JsonWebhookHandler(logging.Handler):
    """
    Sends ERROR/CRITICAL logs as JSON (never pickle!) over HTTPS to a webhook.
    Should be wrapped behind QueueHandler + QueueListener so callers never block.
    """
    def __init__(self, webhook_url: str, timeout_s: float = 2.0) -> None:
        super().__init__(level=logging.ERROR)
        self.webhook_url = webhook_url
        self.timeout_s = timeout_s

    def emit(self, record: logging.LogRecord) -> None:
        try:
            body = json.dumps({
                "level": record.levelname,
                "logger": record.name,
                "message": self.format(record),
            }).encode("utf-8")
            req = urllib.request.Request(
                self.webhook_url,
                data=body,
                headers={"Content-Type": "application/json"},
                method="POST",
            )
            with urllib.request.urlopen(req, timeout=self.timeout_s):
                pass
        except Exception:
            self.handleError(record)
```

### Scenario 28: `re.finditer()` Streaming Memory Efficiency vs `re.findall()`
*Why*: `re.findall()` materializes a `list` of every match string in RAM at once. `re.finditer()` yields `Match` objects lazily one by one—critical when scanning multi-megabyte buffers or `mmap`ped files.

```python
import re
from typing import Iterator

IPV4_RE = re.compile(r"\b(?:(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\.){3}(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\b")


def iter_valid_ipv4(text: str) -> Iterator[str]:
    """Lazily yields validated IPv4 addresses without allocating a full list."""
    for match in IPV4_RE.finditer(text):
        yield match.group(0)
```

### Scenario 29: `datetime` Age & Anniversary Calculation (Leap-Day `Feb 29` Safe)
*Why*: Subtracting `timedelta(days=365 * years)` drifts by leap days! Always compare `(month, day)` tuples for exact calendar-year anniversaries.

```python
from datetime import date


def exact_age_years(birth_date: date, as_of: date) -> int:
    """Computes exact completed calendar years, handling Feb 29 birthdays cleanly."""
    if as_of < birth_date:
        raise ValueError("as_of cannot precede birth_date")
    years = as_of.year - birth_date.year
    if (as_of.month, as_of.day) < (birth_date.month, birth_date.day):
        years -= 1
    return years
```

### Scenario 30: Thread-Safe Periodic Background Scheduler (`threading.Event.wait`)
*Why*: `time.sleep(60)` ignores shutdown signals for up to 60 seconds! `stop_event.wait(timeout=60)` wakes up **immediately** when `stop_event.set()` is called on `SIGTERM`.

```python
import logging
import threading
import time
from typing import Callable


def run_periodic_task(
    stop_event: threading.Event,
    interval_s: float,
    task: Callable[[], None],
    logger: logging.Logger,
) -> None:
    """
    Runs `task()` every `interval_s` using monotonic drift compensation
    and instant wake-up on shutdown via `stop_event.wait()`.
    """
    next_run = time.monotonic()
    while not stop_event.is_set():
        try:
            task()
        except Exception:
            logger.exception("Periodic task failed")
        next_run += interval_s
        delay = max(0.0, next_run - time.monotonic())
        stop_event.wait(timeout=delay)
```

### Table 8: `datetime` vs `time` vs `calendar` Module Responsibility Map

| Module | Primary Responsibility | Key Classes / Functions |
| :--- | :--- | :--- |
| `datetime` | Calendar dates, wall-clock times, durations, UTC offsets | `date`, `time`, `datetime`, `timedelta`, `timezone` |
| `zoneinfo` | IANA timezone database (DST rules, historical offsets) | `ZoneInfo`, `available_timezones()`, `clear_cache()` |
| `time` | OS clocks, monotonic timers, sleeping, struct_time | `monotonic_ns()`, `perf_counter_ns()`, `time_ns()`, `sleep()` |
| `calendar` | Month lengths, leap years, weekday grids | `monthrange()`, `isleap()`, `weekday()` |

---

### Scenario 31: `re.escape()` Dynamic Keyword Highlighting & Safe User Search
*Why*: Passing raw user input like `"C++ (2026)"` into `re.compile(query)` crashes with `re.error: multiple repeat` or enables regex-injection ReDoS. Always wrap literal user search strings in `re.escape()`.

```python
import re
from typing import Iterable


def build_keyword_highlighter(keywords: Iterable[str]) -> re.Pattern[str]:
    """Safely compiles an alternation of literal user keywords, longest-first."""
    escaped = [re.escape(k) for k in sorted(set(keywords), key=len, reverse=True) if k]
    if not escaped:
        return re.compile(r"(?!x)x")  # Never matches anything
    return re.compile(r"\b(" + "|".join(escaped) + r")\b", re.IGNORECASE)
```

### Scenario 32: Hierarchical Component Loggers (`logger.getChild`) & Per-Module Sampling
*Why*: High-volume healthcheck or cache-hit logs can drown out real errors. A `SamplingFilter` keeps 1% of noisy `INFO` logs while always passing `WARNING`+ logs.

```python
import logging
import random


class ProbabilisticSamplingFilter(logging.Filter):
    """Samples INFO/DEBUG records at `sample_rate` while always emitting >= WARNING."""
    def __init__(self, sample_rate: float = 0.05) -> None:
        super().__init__()
        self._sample_rate = sample_rate

    def filter(self, record: logging.LogRecord) -> bool:
        if record.levelno >= logging.WARNING:
            return True
        return random.random() < self._sample_rate


def get_component_logger(parent: logging.Logger, component: str) -> logging.Logger:
    """Creates a child logger inheriting parent handlers and trace filters."""
    return parent.getChild(component)
```

### Scenario 33: `datetime` Overlap Detection for Booking / Maintenance Windows
*Why*: Classic interval-overlap bug: checking only `start_a < end_b` misses containment! Two half-open intervals `[start_a, end_a)` and `[start_b, end_b)` overlap iff `start_a < end_b and start_b < end_a`.

```python
from datetime import datetime, timedelta


def intervals_overlap(
    start_a: datetime,
    end_a: datetime,
    start_b: datetime,
    end_b: datetime,
) -> timedelta:
    """
    Returns the overlap duration between two UTC-aware half-open intervals [start, end).
    Returns timedelta(0) if they are disjoint or merely touch at a boundary.
    """
    if start_a.tzinfo is None or start_b.tzinfo is None:
        raise ValueError("All interval bounds must be timezone-aware")
    latest_start = max(start_a, start_b)
    earliest_end = min(end_a, end_b)
    return max(timedelta(0), earliest_end - latest_start)
```

### Table 9: `datetime` & `ZoneInfo` Edge-Case Matrix

| Edge Case | Naive `datetime` Behavior | Aware `ZoneInfo` Behavior | Recommended Pattern |
| :--- | :--- | :--- | :--- |
| Spring-forward gap (`02:30` on DST start) | Treated as valid | Maps to wrong instant or shifts on round-trip | Store UTC; validate user input via round-trip check |
| Fall-back fold (`01:30` twice) | Ambiguous | `fold=0` (1st) vs `fold=1` (2nd) | Explicit `fold=0/1`; convert to UTC before arithmetic |
| Subtracting two datetimes | Wall-clock difference | Wall-clock difference in same `tz`! | Convert both to `timezone.utc` before `dt2 - dt1` |
| Sorting mixed timezones | `TypeError` if mixing naive & aware | Exact chronological order | Normalize to `timezone.utc` at API/DB boundary |
| Comparing `date` vs `datetime` | `TypeError` on `<`, `False` on `==` | `TypeError` on `<`, `False` on `==` | Explicitly convert via `dt.date()` or `datetime.combine()` |

### Scenario 34: `re.split()` Capturing-Group Trick & Windows Negative Epoch Trap
*Why*: `re.split(r"[,;]", text)` discards the delimiters. Wrapping the pattern in parentheses `r"([,;])"` keeps the delimiters in the returned list! Also, `datetime.fromtimestamp(-1, tz=timezone.utc)` raises `OSError: [Errno 22] Invalid argument` on Windows C `localtime`/`gmtime`—use `EPOCH + timedelta(seconds=ts)` for pre-1970 timestamps!

```python
import re
from datetime import datetime, timedelta, timezone
from typing import List

UNIX_EPOCH = datetime(1970, 1, 1, tzinfo=timezone.utc)


def split_preserving_delimiters(text: str) -> List[str]:
    """Splits on commas/semicolons while retaining the matched delimiters."""
    return [tok for tok in re.split(r"(\s*[,;]\s*)", text) if tok]


def safe_from_epoch_seconds(ts: float) -> datetime:
    """Cross-platform epoch conversion that handles negative (pre-1970) timestamps on Windows."""
    return UNIX_EPOCH + timedelta(seconds=ts)
```

### Scenario 35: Graceful `logging.shutdown()` & `atexit` Flush Guarantees
*Why*: In containers killed with `SIGTERM`, buffered `FileHandler` or `QueueListener` records can be lost if `logging.shutdown()` isn't wired into your signal/cleanup path.

```python
import atexit
import logging
import signal


def register_logging_shutdown() -> None:
    """Ensures all logging handlers flush and close cleanly on exit or SIGTERM."""
    atexit.register(logging.shutdown)
    if hasattr(signal, "SIGTERM"):
        prev_handler = signal.getsignal(signal.SIGTERM)

        def _on_sigterm(signum: int, frame: object) -> None:
            logging.shutdown()
            if callable(prev_handler):
                prev_handler(signum, frame)
            raise SystemExit(143)

        signal.signal(signal.SIGTERM, _on_sigterm)
```

### Scenario 36: Complete Self-Contained SLA & Log Audit Pipeline
*Why*: Demonstrates combining `ZoneInfo`, `re.finditer`, `time.monotonic_ns`, and `QueueHandler` into a single testable SLA analyzer.

```python
import logging
import re
import time
from datetime import datetime, timezone
from zoneinfo import ZoneInfo

SLA_LINE_RE = re.compile(
    r"^(?P<iso>\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z)\s+endpoint=(?P<ep>\S+)\s+ms=(?P<ms>\d+(?:\.\d+)?)$"
)


def summarize_sla_breaches(
    lines: list[str],
    threshold_ms: float = 250.0,
    display_tz: str = "America/New_York",
) -> list[dict[str, object]]:
    """Parses UTC log lines, flags latency breaches, and formats local display times."""
    t0 = time.perf_counter_ns()
    tz = ZoneInfo(display_tz)
    breaches: list[dict[str, object]] = []

    for line in lines:
        m = SLA_LINE_RE.match(line.strip())
        if not m:
            continue
        latency = float(m.group("ms"))
        if latency > threshold_ms:
            utc_dt = datetime.fromisoformat(m.group("iso").replace("Z", "+00:00"))
            breaches.append({
                "endpoint": m.group("ep"),
                "latency_ms": latency,
                "utc": utc_dt.isoformat(),
                "local": utc_dt.astimezone(tz).isoformat(),
            })

    elapsed_ms = (time.perf_counter_ns() - t0) / 1_000_000
    logging.getLogger("sla").info("Scanned %d lines in %.3f ms; breaches=%d", len(lines), elapsed_ms, len(breaches))
    return breaches
```

---

| [⬅️ Module 05: OS, sys, pathlib & CSV](05_os_sys_pathlib_file_io_and_csv.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 07: JSON, XML & Serialization ➡️](07_json_xml_and_data_serialization.md) |
| :--- | :---: | ---: |
