# Module 03: Rust CLI Tools & TUIs — `clap` v4, `indicatif`, `dialoguer`, `ratatui`, `tracing` & `anyhow`/`thiserror`

> **Prerequisites**: [Module 01: Rust Basics, Ownership, Lifetimes, Traits](./01_rust_basics_ownership_lifetimes_traits.md).
> **Companion References**:
> - [Rust Master Guide](../systems-languages/rust_master_guide.md)
> - [Rust Technical Terms Master Guide](../systems-languages/rust_technical_terms_master_guide.md)
> - [Rust Mastery Roadmap](./00_README_rust_roadmap.md)

---

## 1. Why Rust Dominates Modern CLI & Developer Tooling

### 1.1 Plain-English Explanation FIRST

Look at the fastest developer tools created in the last few years—**`ripgrep` (`rg`)**, **`fd`**, **`bat`**, **`uv`**, **`ruff`**, **`starship`**, **`zellij`**, **`atuin`**—almost all of them are written in **Rust**. Why?

1. **Instant Startup (< 2 ms)**: A Python or Node.js CLI takes 40–150 ms just to boot the interpreter; a Java/Picocli CLI takes 300–800 ms to boot the JVM (unless AOT-compiled with GraalVM). A Rust binary starts executing `main()` in **~1 millisecond**.
2. **Single Self-Contained Binary**: You ship **one executable file** (`mycli` or `mycli.exe`). Users don't need Python 3.12, `venv`, Node 20, or JRE 21 installed.
3. **True Parallelism & Memory Efficiency**: Scanning 100,000 log files across 16 CPU cores using memory-mapped I/O (`memmap2`) or buffered readers takes milliseconds and < 20 MB RAM.
4. **Terminal Polish**: Crates like **`clap` v4**, **`indicatif`**, **`dialoguer`**, and **`ratatui`** give you GNU-grade `--help`, shell autocompletions, multi-progress bars, interactive prompts, and full-screen terminal dashboards out of the box.

---

### 1.2 For Java Developers SECOND

| Java CLI Ecosystem | Rust CLI Ecosystem | Key Difference |
|---|---|---|
| **Picocli** (`@Command`, `@Option`, `@Parameters`) | **`clap` v4** (`#[derive(Parser)]`, `#[arg]`, `#[command]`) | Zero runtime reflection; generates parser & `--help` at compile time |
| **JLine / Lanterna** | **`dialoguer`** (prompts) + **`ratatui`** + **`crossterm`** (TUI) | Cross-platform raw terminal control on Linux, macOS, Windows |
| **ProgressBar / ASCII loops** | **`indicatif`** (`ProgressBar`, `MultiProgress`, `Spinner`) | Thread-safe atomic progress updates with ETA and throughput |
| **SLF4J + Logback** | **`tracing`** + **`tracing-subscriber`** | Structured key-value spans, `RUST_LOG` env filtering, JSON or pretty output |
| **Checked Exceptions vs `RuntimeException`** | **`thiserror`** (libraries) + **`anyhow`** (binaries) | Clean boundary: typed error enums in `lib.rs`, ergonomic `.context()` in `main.rs` |
| **GraalVM `native-image`** | `cargo build --release` (native by default!) | No reflection config JSONs (`reflect-config.json`) needed! |

---

## 2. Level 0: Without a Library (`std::env::args`, `BufRead`, `ExitCode`)

Before reaching for `clap`, understand what the Rust standard library gives you—and where manual parsing breaks down.

### 2.1 Manual CLI Parsing & Fast Buffered Stdin/Stdout
```rust
use std::env;
use std::io::{self, BufRead, BufWriter, Write};
use std::process::ExitCode;

fn run_manual() -> io::Result<ExitCode> {
    // Use `args_os()` if paths might contain non-UTF-8 bytes;
    // `args()` panics if an OS argument isn't valid UTF-8!
    let mut args = env::args().skip(1);

    let Some(pattern) = args.next() else {
        eprintln!("Usage: mini-grep <PATTERN>");
        return Ok(ExitCode::from(2));
    };

    // Lock stdin/stdout ONCE outside the loop!
    // Otherwise every `println!` / `read_line` acquires & releases a global Mutex!
    let stdin = io::stdin().lock();
    let stdout = io::stdout().lock();
    let mut out = BufWriter::new(stdout);

    for line_res in stdin.lines() {
        let line = line_res?;
        if line.contains(&pattern) {
            // Handle BrokenPipe gracefully (e.g., `mini-grep foo | head -n 5`)
            if let Err(e) = writeln!(out, "{line}") {
                if e.kind() == io::ErrorKind::BrokenPipe {
                    return Ok(ExitCode::SUCCESS);
                }
                return Err(e);
            }
        }
    }
    out.flush()?;
    Ok(ExitCode::SUCCESS)
}
```
**Three pro-level `std` lessons in those 30 lines**:
1. **Lock `stdin().lock()` and `stdout().lock()`** once outside tight loops, and wrap `stdout` in `BufWriter`—this makes line-processing CLIs **10x–30x faster** than calling `println!()` per line!
2. **Always check `io::ErrorKind::BrokenPipe`** when writing to stdout: if a user pipes your CLI into `| head -n 10`, `head` closes the pipe after 10 lines. `println!` panics on `BrokenPipe`, whereas `writeln!` lets you exit cleanly!
3. **Why `std::env::args` isn't enough for real CLIs**: Handling `-v`, `-vvv`, `--output=file.json` vs `--output file.json`, subcommands, defaults, `ENV` fallbacks, shell completions, and colored `--help` by hand quickly turns into 500 lines of buggy code. Enter **`clap` v4**.

---

## 3. `clap` v4: Derive API, Builder API, Subcommands & Shell Completions

### 3.1 Plain-English Explanation FIRST

**`clap`** (Command Line Argument Parser) v4 is the undisputed standard for Rust CLIs. It has two APIs:
1. **Derive API (`#[derive(Parser)]`)** *(Recommended for 95% of CLIs)*: You define a plain Rust struct, and `clap` turns your field names, types, and doc comments (`///`) into CLI flags, validation, and `--help` text!
2. **Builder API (`Command::new("app").arg(...)`)**: Imperative runtime construction—useful when CLI flags are loaded dynamically from plugins or config files.

### 3.2 Complete `clap` v4 Derive API Showcase
```rust,ignore
use clap::{Args, Parser, Subcommand, ValueEnum};
use std::path::PathBuf;

/// Blazing-fast log & file inspector CLI.
#[derive(Parser, Debug)]
#[command(name = "logscope", version, about, long_about = None)]
#[command(propagate_version = true)]
pub struct Cli {
    /// Increase verbosity (-v, -vv, -vvv)
    #[arg(short, long, action = clap::ArgAction::Count, global = true)]
    pub verbose: u8,

    /// Output format
    #[arg(long, value_enum, default_value_t = OutputFormat::Pretty, global = true)]
    pub format: OutputFormat,

    /// Optional config file (falls back to LOGSCOPE_CONFIG env var)
    #[arg(long, env = "LOGSCOPE_CONFIG", value_name = "FILE", global = true)]
    pub config: Option<PathBuf>,

    #[command(subcommand)]
    pub command: Commands,
}

#[derive(Copy, Clone, Debug, PartialEq, Eq, ValueEnum)]
pub enum OutputFormat {
    Pretty,
    Json,
    Compact,
}

#[derive(Subcommand, Debug)]
pub enum Commands {
    /// Scan a directory for matching log lines
    Scan(ScanArgs),
    /// Launch interactive live Ratatui dashboard
    Dashboard {
        /// Directory to watch
        #[arg(default_value = ".")]
        path: PathBuf,
    },
    /// Generate shell completions (bash, zsh, fish, powershell)
    Completions {
        #[arg(value_enum)]
        shell: clap_complete::Shell,
    },
}

#[derive(Args, Debug)]
pub struct ScanArgs {
    /// Root path to inspect
    #[arg(default_value = ".")]
    pub path: PathBuf,

    /// Filter pattern (substring or regex)
    #[arg(short, long)]
    pub pattern: Option<String>,

    /// Minimum severity level
    #[arg(long, default_value = "ERROR")]
    pub level: String,

    /// Number of worker threads (0 = auto-detect CPU cores)
    #[arg(short = 'j', long, default_value_t = 0, value_parser = clap::value_parser!(u16).range(0..=256))]
    pub threads: u16,
}
```
Notice the details:
- **`global = true`**: Allows `--verbose` and `--format json` to appear *either* before OR after the subcommand (`logscope --format json scan` AND `logscope scan --format json`).
- **`env = "LOGSCOPE_CONFIG"`**: Automatically reads the environment variable if the CLI flag isn't passed.
- **`value_parser = clap::value_parser!(u16).range(0..=256)`**: Rejects `--threads 9999` with a clean error before `main` logic starts.
- **Doc comments (`///`)**: Automatically become the `--help` description!

### 3.3 Builder API (When You Need Dynamic Flags)
```rust,ignore
use clap::{Arg, ArgAction, Command};

pub fn build_dynamic_cli() -> Command {
    Command::new("plugin-runner")
        .version("1.0")
        .about("Dynamic CLI built without derive macros")
        .arg(
            Arg::new("target")
                .short('t')
                .long("target")
                .value_name("HOST")
                .required(true)
                .help("Target host to probe"),
        )
        .arg(
            Arg::new("dry-run")
                .long("dry-run")
                .action(ArgAction::SetTrue)
                .help("Simulate without making changes"),
        )
}
```

### 3.4 Generating Shell Completions (`clap_complete`)
```rust,ignore
use clap::CommandFactory;
use clap_complete::generate;
use std::io;

pub fn print_completions(shell: clap_complete::Shell) {
    let mut cmd = Cli::command();
    let bin_name = cmd.get_name().to_string();
    generate(shell, &mut cmd, bin_name, &mut io::stdout());
}
// Users run: `logscope completions zsh > ~/.zfunc/_logscope`
```

---

## 4. `indicatif` (Progress Bars) & `dialoguer` (Interactive Prompts)

### 4.1 Plain-English Explanation FIRST

When a CLI scans 50,000 files or downloads 2 GB, a silent terminal looks frozen.
- **`indicatif`** draws silky-smooth progress bars, indeterminate spinners, ETA countdowns, and throughput (`MB/s`), and even coordinates **multiple concurrent bars** (`MultiProgress`) across worker threads.
- **`dialoguer`** handles interactive user input: yes/no confirmations, fuzzy/arrow-key selection menus, multi-select checkboxes, and masked password prompts.

### 4.2 `indicatif`: Single Bar, Spinner & `MultiProgress`
```rust,ignore
use indicatif::{MultiProgress, ProgressBar, ProgressStyle};
use std::time::Duration;

pub fn demo_progress_bars(total_files: u64) {
    let pb = ProgressBar::new(total_files);
    pb.set_style(
        ProgressStyle::with_template(
            "{spinner:.green} [{elapsed_precise}] [{wide_bar:.cyan/blue}] {pos}/{len} ({eta})",
        )
        .unwrap()
        .progress_chars("#>-"),
    );

    for _ in 0..total_files {
        pb.inc(1);
        std::thread::sleep(Duration::from_millis(5));
    }
    pb.finish_with_message("scan complete");
}

pub fn demo_multi_progress() {
    let multi = MultiProgress::new();
    let style = ProgressStyle::with_template("{prefix:.bold.dim} {spinner} {wide_msg}").unwrap();

    let bar1 = multi.add(ProgressBar::new_spinner().with_style(style.clone()));
    bar1.set_prefix("[worker-1]");
    bar1.enable_steady_tick(Duration::from_millis(80));

    let bar2 = multi.add(ProgressBar::new_spinner().with_style(style));
    bar2.set_prefix("[worker-2]");
    bar2.enable_steady_tick(Duration::from_millis(80));

    bar1.set_message("indexing /var/log/nginx");
    bar2.set_message("indexing /var/log/app");
    std::thread::sleep(Duration::from_millis(400));

    bar1.finish_with_message("done (1,240 files)");
    bar2.finish_with_message("done (890 files)");
}
```
**Crucial `indicatif` Tip**: Never call `println!()` while a `ProgressBar` is active—it overwrites the bar and leaves visual artifacts! Always use **`pb.println("...")`** (or `multi.println("...")`), which temporarily clears the bar, prints the line cleanly above it, and redraws the bar underneath.

### 4.3 `dialoguer`: Interactive Prompts (With Non-Interactive CI Guard)
```rust,ignore
use dialoguer::{theme::ColorfulTheme, Confirm, Input, MultiSelect, Password, Select};

pub fn interactive_setup() -> anyhow::Result<()> {
    let theme = ColorfulTheme::default();

    let env_choices = &["staging", "production", "local"];
    let env_idx = Select::with_theme(&theme)
        .with_prompt("Select target environment")
        .items(env_choices)
        .default(0)
        .interact()?;

    let service_name: String = Input::with_theme(&theme)
        .with_prompt("Service name")
        .default("orders-api".into())
        .interact_text()?;

    let modules = &["metrics", "tracing", "rate-limit", "grpc"];
    let selected = MultiSelect::with_theme(&theme)
        .with_prompt("Enable features (Space to toggle, Enter to confirm)")
        .items(modules)
        .interact()?;

    let _token = Password::with_theme(&theme)
        .with_prompt("API token")
        .interact()?;

    let proceed = Confirm::with_theme(&theme)
        .with_prompt(format!("Deploy {service_name} to {}?", env_choices[env_idx]))
        .default(false)
        .interact()?;

    println!("proceed={proceed}, features={selected:?}");
    Ok(())
}
```
**CI/CD Safety Tip**: Before invoking `dialoguer`, check `std::io::IsTerminal` (`std::io::stdin().is_terminal()`). If stdin is not a TTY (e.g., running in GitHub Actions), fail fast with a clear flag hint instead of hanging forever waiting for user input!

---

## 5. `ratatui` Terminal UIs (TUIs) & `crossterm` Internals

### 5.1 Plain-English Explanation FIRST

A **TUI (Terminal User Interface)** turns the entire terminal window into a live, interactive dashboard (like `htop`, `k9s`, or `lazygit`) using ANSI escape codes instead of scrolling text.

**`ratatui`** uses **Immediate-Mode Rendering** (just like game UIs or `egui`):
1. Enter **Raw Mode** (keystrokes are delivered immediately without waiting for `Enter`, and Ctrl+C doesn't kill the process behind your back) and switch to the **Alternate Screen** (so your user's bash/zsh scrollback history is preserved and restored when your TUI exits!).
2. Run a **Render-Event Loop**:
   - **Draw**: Every frame, `terminal.draw(|frame| ...)` describes the entire UI from your current `AppState` (splits screen into `Layout` chunks, renders `Table`, `Gauge`, `Sparkline`, `Paragraph`). `ratatui` diffs the new frame against the previous buffer and sends **only the changed terminal cells**—zero flicker!
   - **Poll Events**: Wait up to `tick_rate` (e.g. 100 ms) using `crossterm::event::poll(timeout)`. Handle keyboard/resize events, or update live metrics on tick.
3. **Restore Terminal on Exit OR Panic**: Always wrap terminal setup/teardown in an **RAII `Drop` guard** + `panic::set_hook`!

### 5.2 The Bulletproof RAII Terminal Guard & Panic Hook
```rust,ignore
use crossterm::{
    execute,
    terminal::{disable_raw_mode, enable_raw_mode, EnterAlternateScreen, LeaveAlternateScreen},
};
use ratatui::{backend::CrosstermBackend, Terminal};
use std::io::{self, Stdout};

pub struct TerminalGuard {
    pub terminal: Terminal<CrosstermBackend<Stdout>>,
}

impl TerminalGuard {
    pub fn enter() -> io::Result<Self> {
        enable_raw_mode()?;
        let mut stdout = io::stdout();
        execute!(stdout, EnterAlternateScreen)?;
        let backend = CrosstermBackend::new(stdout);
        let terminal = Terminal::new(backend)?;

        // Install panic hook so even an unexpected panic restores the terminal!
        let original_hook = std::panic::take_hook();
        std::panic::set_hook(Box::new(move |panic_info| {
            let _ = disable_raw_mode();
            let _ = execute!(io::stdout(), LeaveAlternateScreen);
            original_hook(panic_info);
        }));

        Ok(Self { terminal })
    }
}

impl Drop for TerminalGuard {
    fn drop(&mut self) {
        let _ = disable_raw_mode();
        let _ = execute!(self.terminal.backend_mut(), LeaveAlternateScreen);
        let _ = self.terminal.show_cursor();
    }
}
```
Notice the beauty of Rust's `Drop` trait here: whether `run_tui()` exits via `q` key, an `?` error return, or a `panic!`, `TerminalGuard::drop` **always** runs and leaves the user's shell clean!

---

## 6. `tracing` in CLIs & TUIs (Without Corrupting Terminal Output)

### 6.1 Plain-English Explanation FIRST

In a web server, `tracing` prints JSON logs to `stdout`.
In a **CLI**, `stdout` is often **piped into another command** (`mycli scan | jq .`), and in a **TUI**, `stdout` is **owned by `ratatui`**!
- **Rule 1 (Standard CLI)**: Always send `tracing` logs to **`stderr`** (`std::io::stderr`), keeping `stdout` strictly for machine-readable data!
- **Rule 2 (Ratatui TUI / Indicatif)**: Redirect `tracing` logs to a **log file** (e.g., `tracing_appender::rolling::daily("/tmp", "logscope.log")`) or an in-memory ring buffer displayed inside a TUI Logs pane!

### 6.2 Mapping `-v` / `-vv` / `-vvv` to `tracing` Levels
```rust,ignore
use tracing_subscriber::{fmt, EnvFilter};

pub fn init_cli_tracing(verbosity: u8, to_file: bool) -> anyhow::Result<()> {
    let default_level = match verbosity {
        0 => "warn",
        1 => "info",
        2 => "debug",
        _ => "trace",
    };

    // Respect RUST_LOG if set; otherwise use `-v` count
    let filter = EnvFilter::try_from_default_env()
        .unwrap_or_else(|_| EnvFilter::new(default_level));

    if to_file {
        let file = std::fs::File::create("logscope.log")?;
        fmt()
            .with_env_filter(filter)
            .with_ansi(false)
            .with_writer(file)
            .init();
    } else {
        fmt()
            .with_env_filter(filter)
            .with_writer(std::io::stderr) // Keep stdout clean for pipes!
            .init();
    }
    Ok(())
}
```

---

## 7. `thiserror` vs `anyhow`: The Golden Error-Handling Split

### 7.1 Plain-English Explanation FIRST

Rust has two dominant error crates, and they solve **different problems**:
1. **`thiserror`** — **For Libraries & Domain Modules**:
   Generates `std::error::Error` and `Display` implementations on your **typed `enum`**. Callers can `match` on specific variants (e.g., `ScanError::PermissionDenied(path)` vs `ScanError::InvalidRegex(...)`). Zero runtime overhead!
2. **`anyhow`** — **For Binaries (`main.rs`) & CLI Commands**:
   Provides `anyhow::Result<T>` (a dynamic `Box<dyn Error + Send + Sync>` with backtrace and `.context("...")` chaining). When a CLI command fails, you rarely need to `match` on the error—you just want a **crystal-clear human error chain** printed to stderr!

```rust,ignore
// Library error using `thiserror`
use std::path::PathBuf;
use thiserror::Error;

#[derive(Error, Debug)]
pub enum InspectorError {
    #[error("failed to read file `{path}`")]
    ReadFile {
        path: PathBuf,
        #[source]
        source: std::io::Error,
    },
    #[error("invalid regex pattern `{pattern}`: {source}")]
    InvalidPattern {
        pattern: String,
        #[source]
        source: regex::Error,
    },
}

// Binary entrypoint using `anyhow::Context`
use anyhow::Context;

pub fn load_config(path: &std::path::Path) -> anyhow::Result<String> {
    std::fs::read_to_string(path)
        .with_context(|| format!("could not load CLI config at {}", path.display()))
}
```
When `load_config` fails, `anyhow` prints:
```text
Error: could not load CLI config at /etc/logscope.toml

Caused by:
    No such file or directory (os error 2)
```

---

## 8. Production War Room: 7 CLI & TUI RCAs

### RCA #1: `ratatui` Panic Left User's Terminal Stuck in Raw Mode
- **Symptom**: After an out-of-bounds slice panic in the TUI renderer, the user's terminal echoed garbage escape codes (`^[[A`), didn't wrap lines, and required `reset` to fix.
- **Root Cause**: `disable_raw_mode()` and `LeaveAlternateScreen` were only called at the bottom of `main()` after the event loop, so unwinding skipped cleanup (or didn't restore before panic output printed).
- **Fix**: Encapsulate terminal setup/teardown inside `TerminalGuard::drop` **and** install a `std::panic::set_hook` that restores raw mode + alternate screen *before* printing the panic backtrace.

### RCA #2: `println!` / `tracing` Corrupted `indicatif` Progress Bar & `ratatui` Screen
- **Symptom**: Progress bar duplicated across 40 lines and TUI widgets flickered with random log text.
- **Root Cause**: Background worker threads wrote directly to `stdout` via `println!` or `tracing_subscriber` default writer while `indicatif`/`ratatui` controlled the cursor.
- **Fix**: Use `pb.println(...)` with `indicatif`, and redirect `tracing` to `stderr` (for CLI) or a file / TUI ring-buffer (for `ratatui`).

### RCA #3: CLI Panicked on Linux With Non-UTF-8 Filenames (`std::env::args`)
- **Symptom**: Running `mycli scan /mnt/legacy/*` panicked on startup with `called Result::unwrap() on an Err value: OsString`.
- **Root Cause**: `std::env::args()` panics if *any* argument contains invalid UTF-8 bytes (legal in Linux ext4 filenames!).
- **Fix**: Use `std::env::args_os()` (or `clap`, which uses `OsString` internally and `PathBuf` for file arguments!).

### RCA #4: `BufWriter` Dropped Without `.flush()` Silently Lost Final Output Lines
- **Symptom**: Piping `mycli scan` produced truncated output missing the last ~3 KB of JSON lines.
- **Root Cause**: `BufWriter::drop` flushes on drop, **but silently ignores any I/O error** (like `DiskFull` or `BrokenPipe`)! Or `std::process::exit(0)` was called *before* `BufWriter` dropped, bypassing `Drop` completely!
- **Fix**: Always call `out.flush()?` explicitly before returning from `main`, and return `ExitCode` instead of calling `std::process::exit(...)`.

### RCA #5: `BrokenPipe` Panic When Piping CLI Into `head -n 10`
- **Symptom**: `mycli scan /var/log | head -n 10` printed `thread 'main' panicked at 'failed printing to stdout: Broken pipe (os error 32)'`.
- **Root Cause**: Rust's `println!` macro panics on write errors, and `head` closes its stdin pipe after 10 lines.
- **Fix**: Write via `writeln!(out, ...)` and treat `io::ErrorKind::BrokenPipe` as a clean `ExitCode::SUCCESS`.

### RCA #6: `clap` Short Flag Collision Panic at Runtime
- **Symptom**: CLI crashed immediately on startup (even on `--help`!) with `Short option names must be unique for each argument, but '-p' is in use by both 'path' and 'pattern'`.
- **Root Cause**: Two `#[arg(short)]` fields started with `'p'`.
- **Fix**: Add a unit test `#[test] fn verify_cli() { use clap::CommandFactory; Cli::command().debug_assert(); }`! `debug_assert()` catches flag collisions, invalid defaults, and duplicate names in `cargo test`!

### RCA #7: Blocking `crossterm::event::read()` Froze Live TUI Metrics
- **Symptom**: Dashboard CPU/log counters stopped updating unless the user pressed a key or moved the mouse.
- **Root Cause**: `crossterm::event::read()` blocks the thread indefinitely until an input event arrives.
- **Fix**: Always guard with `if crossterm::event::poll(Duration::from_millis(100))? { ... }` so the loop ticks and redraws every 100 ms even with zero user input.

---

## 9. Real-Time Project: Blazing-Fast Parallel Log & File Inspector CLI + `ratatui` Dashboard (`logscope`)

This complete project combines **`clap` v4**, **`thiserror` + `anyhow`**, **`rayon`**, **`indicatif`**, **`ratatui` + `crossterm`**, **`tracing`**, and **`serde_json`**.

### Project Structure
```text
logscope/
├── Cargo.toml
└── src/
    ├── main.rs
    ├── cli.rs
    ├── error.rs
    ├── scanner.rs
    └── tui.rs
```

### `Cargo.toml`
```toml
[package]
name = "logscope"
version = "0.1.0"
edition = "2021"

[dependencies]
anyhow = "1"
clap = { version = "4.5", features = ["derive", "env"] }
clap_complete = "4.5"
crossterm = "0.28"
dialoguer = "0.11"
indicatif = "0.17"
ratatui = "0.29"
rayon = "1.10"
serde = { version = "1", features = ["derive"] }
serde_json = "1"
thiserror = "2"
tracing = "0.1"
tracing-subscriber = { version = "0.3", features = ["env-filter"] }
walkdir = "2"

[dev-dependencies]
assert_cmd = "2"
predicates = "3"
tempfile = "3"
```

### `src/error.rs`
```rust,ignore
use std::path::PathBuf;
use thiserror::Error;

#[derive(Error, Debug)]
pub enum ScanError {
    #[error("path does not exist: {0}")]
    PathMissing(PathBuf),

    #[error("failed to read {path}: {source}")]
    Io {
        path: PathBuf,
        #[source]
        source: std::io::Error,
    },
}
```

### `src/cli.rs`
```rust,ignore
use clap::{Args, Parser, Subcommand, ValueEnum};
use std::path::PathBuf;

#[derive(Parser, Debug)]
#[command(name = "logscope", version, about = "Parallel log & file inspector + TUI")]
pub struct Cli {
    /// Increase verbosity (-v, -vv, -vvv)
    #[arg(short, long, action = clap::ArgAction::Count, global = true)]
    pub verbose: u8,

    /// Output format for scan results
    #[arg(long, value_enum, default_value_t = OutputFormat::Pretty, global = true)]
    pub format: OutputFormat,

    #[command(subcommand)]
    pub command: Commands,
}

#[derive(Copy, Clone, Debug, PartialEq, Eq, ValueEnum)]
pub enum OutputFormat {
    Pretty,
    Json,
}

#[derive(Subcommand, Debug)]
pub enum Commands {
    /// Scan files in parallel with progress bar
    Scan(ScanArgs),
    /// Open interactive Ratatui dashboard
    Dashboard(ScanArgs),
    /// Generate shell completions
    Completions {
        #[arg(value_enum)]
        shell: clap_complete::Shell,
    },
}

#[derive(Args, Debug, Clone)]
pub struct ScanArgs {
    /// Directory or file to inspect
    #[arg(default_value = ".")]
    pub path: PathBuf,

    /// Substring filter (e.g., ERROR, WARN, timeout)
    #[arg(short = 'q', long)]
    pub query: Option<String>,

    /// Only inspect files with these extensions (e.g., log,txt)
    #[arg(short, long, value_delimiter = ',', default_value = "log,txt")]
    pub ext: Vec<String>,
}

#[cfg(test)]
mod tests {
    use super::*;
    use clap::CommandFactory;

    #[test]
    fn verify_cli_has_no_flag_collisions() {
        Cli::command().debug_assert();
    }
}
```

### `src/scanner.rs`
```rust,ignore
use indicatif::{ProgressBar, ProgressStyle};
use rayon::prelude::*;
use serde::Serialize;
use std::fs::File;
use std::io::{BufRead, BufReader};
use std::path::{Path, PathBuf};
use walkdir::WalkDir;

use crate::error::ScanError;

#[derive(Debug, Clone, Serialize)]
pub struct FileReport {
    pub path: PathBuf,
    pub total_lines: usize,
    pub matched_lines: usize,
    pub error_lines: usize,
    pub warn_lines: usize,
    pub sample_matches: Vec<String>,
}

pub fn collect_files(root: &Path, extensions: &[String]) -> Result<Vec<PathBuf>, ScanError> {
    if !root.exists() {
        return Err(ScanError::PathMissing(root.to_path_buf()));
    }
    if root.is_file() {
        return Ok(vec![root.to_path_buf()]);
    }

    let files = WalkDir::new(root)
        .follow_links(false)
        .into_iter()
        .filter_map(Result::ok)
        .filter(|e| e.file_type().is_file())
        .filter(|e| {
            extensions.is_empty()
                || e.path()
                    .extension()
                    .and_then(|s| s.to_str())
                    .is_some_and(|ext| extensions.iter().any(|allowed| allowed.eq_ignore_ascii_case(ext)))
        })
        .map(|e| e.into_path())
        .collect();

    Ok(files)
}

pub fn scan_parallel(
    files: &[PathBuf],
    query: Option<&str>,
    show_progress: bool,
) -> Vec<FileReport> {
    let pb = if show_progress {
        let bar = ProgressBar::new(files.len() as u64);
        bar.set_style(
            ProgressStyle::with_template(
                "{spinner:.green} [{elapsed_precise}] [{wide_bar:.cyan/blue}] {pos}/{len} files ({eta})",
            )
            .unwrap()
            .progress_chars("=> "),
        );
        Some(bar)
    } else {
        None
    };

    let reports: Vec<FileReport> = files
        .par_iter()
        .filter_map(|path| {
            let res = inspect_file(path, query);
            if let Some(ref bar) = pb {
                bar.inc(1);
            }
            match res {
                Ok(report) => Some(report),
                Err(err) => {
                    tracing::warn!(%err, "skipping unreadable file");
                    None
                }
            }
        })
        .collect();

    if let Some(bar) = pb {
        bar.finish_and_clear();
    }
    reports
}

fn inspect_file(path: &Path, query: Option<&str>) -> Result<FileReport, ScanError> {
    let file = File::open(path).map_err(|source| ScanError::Io {
        path: path.to_path_buf(),
        source,
    })?;
    let mut reader = BufReader::with_capacity(64 * 1024, file);
    let mut line = String::with_capacity(256);

    let mut total_lines = 0;
    let mut matched_lines = 0;
    let mut error_lines = 0;
    let mut warn_lines = 0;
    let mut sample_matches = Vec::new();

    loop {
        line.clear(); // Reuse buffer across lines -> zero per-line String allocation!
        let bytes = reader.read_line(&mut line).map_err(|source| ScanError::Io {
            path: path.to_path_buf(),
            source,
        })?;
        if bytes == 0 {
            break;
        }
        total_lines += 1;

        if line.contains("ERROR") {
            error_lines += 1;
        } else if line.contains("WARN") {
            warn_lines += 1;
        }

        let is_match = query.is_none_or(|q| line.contains(q));
        if is_match {
            matched_lines += 1;
            if sample_matches.len() < 20 {
                sample_matches.push(line.trim_end().to_string());
            }
        }
    }

    Ok(FileReport {
        path: path.to_path_buf(),
        total_lines,
        matched_lines,
        error_lines,
        warn_lines,
        sample_matches,
    })
}
```

### `src/tui.rs` (`ratatui` Live Inspector Dashboard)
```rust,ignore
use crossterm::{
    event::{self, Event, KeyCode, KeyEventKind},
    execute,
    terminal::{disable_raw_mode, enable_raw_mode, EnterAlternateScreen, LeaveAlternateScreen},
};
use ratatui::{
    backend::CrosstermBackend,
    layout::{Constraint, Direction, Layout},
    style::{Color, Modifier, Style},
    widgets::{Block, Borders, Cell, Gauge, Paragraph, Row, Table, TableState},
    Terminal,
};
use std::io::{self, Stdout};
use std::time::Duration;

use crate::scanner::FileReport;

struct TerminalGuard {
    terminal: Terminal<CrosstermBackend<Stdout>>,
}

impl TerminalGuard {
    fn enter() -> io::Result<Self> {
        enable_raw_mode()?;
        let mut stdout = io::stdout();
        execute!(stdout, EnterAlternateScreen)?;
        let terminal = Terminal::new(CrosstermBackend::new(stdout))?;

        let prev_hook = std::panic::take_hook();
        std::panic::set_hook(Box::new(move |info| {
            let _ = disable_raw_mode();
            let _ = execute!(io::stdout(), LeaveAlternateScreen);
            prev_hook(info);
        }));
        Ok(Self { terminal })
    }
}

impl Drop for TerminalGuard {
    fn drop(&mut self) {
        let _ = disable_raw_mode();
        let _ = execute!(self.terminal.backend_mut(), LeaveAlternateScreen);
        let _ = self.terminal.show_cursor();
    }
}

pub fn run_dashboard(reports: Vec<FileReport>) -> anyhow::Result<()> {
    let mut guard = TerminalGuard::enter()?;
    let mut table_state = TableState::default();
    if !reports.is_empty() {
        table_state.select(Some(0));
    }

    let total_errors: usize = reports.iter().map(|r| r.error_lines).sum();
    let total_lines: usize = reports.iter().map(|r| r.total_lines).sum();

    loop {
        guard.terminal.draw(|frame| {
            let chunks = Layout::default()
                .direction(Direction::Vertical)
                .constraints([
                    Constraint::Length(3), // Top summary gauge
                    Constraint::Min(8),    // File table
                    Constraint::Length(8), // Sample matches pane
                ])
                .split(frame.area());

            let error_ratio = if total_lines == 0 {
                0.0
            } else {
                (total_errors as f64 / total_lines as f64).min(1.0)
            };

            let gauge = Gauge::default()
                .block(Block::default().borders(Borders::ALL).title(" LogScope Summary (q: quit, j/k: navigate) "))
                .gauge_style(Style::default().fg(Color::Red))
                .ratio(error_ratio)
                .label(format!("{} files | {} lines | {} ERRORs", reports.len(), total_lines, total_errors));
            frame.render_widget(gauge, chunks[0]);

            let rows = reports.iter().map(|r| {
                Row::new(vec![
                    Cell::from(r.path.display().to_string()),
                    Cell::from(r.total_lines.to_string()),
                    Cell::from(r.error_lines.to_string()).style(Style::default().fg(Color::Red)),
                    Cell::from(r.warn_lines.to_string()).style(Style::default().fg(Color::Yellow)),
                ])
            });

            let table = Table::new(
                rows,
                [
                    Constraint::Percentage(55),
                    Constraint::Percentage(15),
                    Constraint::Percentage(15),
                    Constraint::Percentage(15),
                ],
            )
            .header(
                Row::new(["File", "Lines", "ERROR", "WARN"])
                    .style(Style::default().add_modifier(Modifier::BOLD)),
            )
            .block(Block::default().borders(Borders::ALL).title(" Scanned Files "))
            .row_highlight_style(Style::default().bg(Color::DarkGray));
            frame.render_stateful_widget(table, chunks[1], &mut table_state);

            let selected_samples = table_state
                .selected()
                .and_then(|idx| reports.get(idx))
                .map(|r| r.sample_matches.join("\n"))
                .unwrap_or_else(|| "No matches".into());

            let preview = Paragraph::new(selected_samples)
                .block(Block::default().borders(Borders::ALL).title(" Sample Matches "));
            frame.render_widget(preview, chunks[2]);
        })?;

        if event::poll(Duration::from_millis(100))? {
            if let Event::Key(key) = event::read()? {
                if key.kind != KeyEventKind::Press {
                    continue;
                }
                match key.code {
                    KeyCode::Char('q') | KeyCode::Esc => break,
                    KeyCode::Char('j') | KeyCode::Down => {
                        if !reports.is_empty() {
                            let next = table_state.selected().map_or(0, |i| (i + 1) % reports.len());
                            table_state.select(Some(next));
                        }
                    }
                    KeyCode::Char('k') | KeyCode::Up => {
                        if !reports.is_empty() {
                            let prev = table_state
                                .selected()
                                .map_or(0, |i| if i == 0 { reports.len() - 1 } else { i - 1 });
                            table_state.select(Some(prev));
                        }
                    }
                    _ => {}
                }
            }
        }
    }

    Ok(())
}
```

### `src/main.rs`
```rust,ignore
mod cli;
mod error;
mod scanner;
mod tui;

use anyhow::Context;
use clap::{CommandFactory, Parser};
use std::io::{self, BufWriter, IsTerminal, Write};

use cli::{Cli, Commands, OutputFormat};
use scanner::{collect_files, scan_parallel};

fn init_tracing(verbosity: u8, to_file: bool) -> anyhow::Result<()> {
    let level = match verbosity {
        0 => "warn",
        1 => "info",
        2 => "debug",
        _ => "trace",
    };
    let filter = tracing_subscriber::EnvFilter::try_from_default_env()
        .unwrap_or_else(|_| tracing_subscriber::EnvFilter::new(level));

    if to_file {
        let file = std::fs::File::create("logscope.log").context("open logscope.log")?;
        tracing_subscriber::fmt()
            .with_env_filter(filter)
            .with_ansi(false)
            .with_writer(file)
            .init();
    } else {
        tracing_subscriber::fmt()
            .with_env_filter(filter)
            .with_writer(io::stderr)
            .init();
    }
    Ok(())
}

fn main() -> anyhow::Result<()> {
    let cli = Cli::parse();
    let is_tui = matches!(cli.command, Commands::Dashboard(_));
    init_tracing(cli.verbose, is_tui)?;

    match cli.command {
        Commands::Completions { shell } => {
            let mut cmd = Cli::command();
            let name = cmd.get_name().to_string();
            clap_complete::generate(shell, &mut cmd, name, &mut io::stdout());
        }
        Commands::Scan(args) => {
            let files = collect_files(&args.path, &args.ext)?;
            let show_pb = io::stderr().is_terminal() && cli.format == OutputFormat::Pretty;
            let reports = scan_parallel(&files, args.query.as_deref(), show_pb);

            let stdout = io::stdout().lock();
            let mut out = BufWriter::new(stdout);
            match cli.format {
                OutputFormat::Json => {
                    serde_json::to_writer_pretty(&mut out, &reports)?;
                    writeln!(out)?;
                }
                OutputFormat::Pretty => {
                    for r in &reports {
                        writeln!(
                            out,
                            "{}: {} lines (ERROR={}, WARN={}, matches={})",
                            r.path.display(),
                            r.total_lines,
                            r.error_lines,
                            r.warn_lines,
                            r.matched_lines
                        )?;
                    }
                }
            }
            out.flush()?;
        }
        Commands::Dashboard(args) => {
            let files = collect_files(&args.path, &args.ext)?;
            let reports = scan_parallel(&files, args.query.as_deref(), false);
            tui::run_dashboard(reports)?;
        }
    }

    Ok(())
}
```

---

## 10. CLI Integration Testing (`assert_cmd`, `predicates`, `tempfile`)

### 10.1 Plain-English Explanation FIRST

Unit testing individual functions is great, **but** a CLI can still break on flag parsing, exit codes, `stdout` vs `stderr` separation, or missing files.
In Rust, **`assert_cmd`** compiles your actual binary (`cargo_bin!("logscope")`), runs it as a real OS child process with temporary directories (`tempfile`), and asserts on **exit status, `stdout`, and `stderr`** using **`predicates`**.

### 10.2 Complete `tests/cli_integration.rs`
```rust,ignore
use assert_cmd::Command;
use predicates::prelude::*;
use std::fs;
use tempfile::TempDir;

#[test]
fn scan_outputs_valid_json_and_zero_exit() {
    let dir = TempDir::new().unwrap();
    let log_path = dir.path().join("app.log");
    fs::write(
        &log_path,
        "2026-01-01 INFO started\n2026-01-01 ERROR db timeout\n2026-01-01 WARN slow query\n",
    )
    .unwrap();

    let mut cmd = Command::cargo_bin("logscope").unwrap();
    cmd.arg("--format")
        .arg("json")
        .arg("scan")
        .arg(dir.path())
        .arg("--query")
        .arg("timeout");

    cmd.assert()
        .success()
        .stdout(predicate::str::contains("\"error_lines\": 1"))
        .stdout(predicate::str::contains("\"matched_lines\": 1"));
}

#[test]
fn scan_missing_path_returns_nonzero_exit_and_stderr_message() {
    let mut cmd = Command::cargo_bin("logscope").unwrap();
    cmd.arg("scan").arg("/definitely/missing/path_12345");

    cmd.assert()
        .failure()
        .stderr(predicate::str::contains("path does not exist"));
}

#[test]
fn help_flag_prints_subcommands() {
    let mut cmd = Command::cargo_bin("logscope").unwrap();
    cmd.arg("--help");

    cmd.assert()
        .success()
        .stdout(predicate::str::contains("scan"))
        .stdout(predicate::str::contains("dashboard"))
        .stdout(predicate::str::contains("completions"));
}
```

---

## 11. Advanced `ratatui`: Async Event Loop, `Sparkline`, `Tabs` & Search Input

### 11.1 Plain-English Explanation FIRST

In Section 9, our `ratatui` dashboard scanned files *once* and then looped synchronously. What if you want a **live streaming TUI** (like `k9s` or `htop`) that receives background network/log updates over a `tokio::sync::mpsc` channel **while** responding instantaneously to keyboard input?

Use **`crossterm::event::EventStream`** (behind the `event-stream` feature) inside **`tokio::select!`**:
- Branch 1: `Some(Ok(event)) = events.next()` -> handle key press immediately!
- Branch 2: `Some(log_line) = rx.recv()` -> append new log line & update metrics!
- Branch 3: `_ = tick_interval.tick()` -> redraw `terminal.draw(...)` at 30 FPS (or only when dirty!).

### 11.2 Async `ratatui` Loop + `Sparkline` + Search Filter Pattern
```rust,ignore
use crossterm::event::{Event, EventStream, KeyCode};
use futures_util::StreamExt;
use ratatui::{
    layout::{Constraint, Direction, Layout},
    style::{Color, Style},
    widgets::{Block, Borders, Paragraph, Sparkline, Tabs},
};
use std::time::Duration;
use tokio::sync::mpsc;

pub struct LiveDashboardState {
    pub active_tab: usize,
    pub search_mode: bool,
    pub search_query: String,
    pub throughput_history: Vec<u64>, // Last 60 ticks for Sparkline
    pub dirty: bool,
}

pub async fn run_async_tui(
    terminal: &mut ratatui::Terminal<ratatui::backend::CrosstermBackend<std::io::Stdout>>,
    mut rx: mpsc::Receiver<u64>,
) -> anyhow::Result<()> {
    let mut events = EventStream::new();
    let mut tick = tokio::time::interval(Duration::from_millis(100));
    let mut state = LiveDashboardState {
        active_tab: 0,
        search_mode: false,
        search_query: String::new(),
        throughput_history: vec![0; 60],
        dirty: true,
    };

    loop {
        if state.dirty {
            terminal.draw(|frame| {
                let chunks = Layout::default()
                    .direction(Direction::Vertical)
                    .constraints([
                        Constraint::Length(3),
                        Constraint::Length(5),
                        Constraint::Min(3),
                    ])
                    .split(frame.area());

                let tabs = Tabs::new(vec!["Overview", "Errors", "Settings"])
                    .block(Block::default().borders(Borders::ALL).title(" Views (Tab to switch) "))
                    .select(state.active_tab)
                    .highlight_style(Style::default().fg(Color::Cyan));
                frame.render_widget(tabs, chunks[0]);

                let sparkline = Sparkline::default()
                    .block(Block::default().borders(Borders::ALL).title(" Events / sec "))
                    .data(&state.throughput_history)
                    .style(Style::default().fg(Color::Green));
                frame.render_widget(sparkline, chunks[1]);

                let search_title = if state.search_mode { " Search (ESC to exit) " } else { " Press '/' to search " };
                let search = Paragraph::new(state.search_query.as_str())
                    .block(Block::default().borders(Borders::ALL).title(search_title));
                frame.render_widget(search, chunks[2]);
            })?;
            state.dirty = false;
        }

        tokio::select! {
            _ = tick.tick() => {
                // Only redraw when data actually changed or periodic tick needs refresh
            }
            Some(count) = rx.recv() => {
                state.throughput_history.remove(0);
                state.throughput_history.push(count);
                state.dirty = true;
            }
            Some(Ok(Event::Key(key))) = events.next() => {
                state.dirty = true;
                if state.search_mode {
                    match key.code {
                        KeyCode::Esc | KeyCode::Enter => state.search_mode = false,
                        KeyCode::Backspace => { state.search_query.pop(); }
                        KeyCode::Char(c) => state.search_query.push(c),
                        _ => {}
                    }
                } else {
                    match key.code {
                        KeyCode::Char('q') => break,
                        KeyCode::Char('/') => state.search_mode = true,
                        KeyCode::Tab => state.active_tab = (state.active_tab + 1) % 3,
                        _ => {}
                    }
                }
            }
        }
    }
    Ok(())
}
```
Notice **`state.dirty`**: redrawing *only* when an event or data update arrives keeps idle CPU usage at **0.0%**!

---

## 12. Config Layering, `NO_COLOR` Standard & Man Pages (`clap_mangen`)

### 12.1 Layered Configuration Precedence (12-Factor CLI Standard)
Production CLIs follow a strict precedence order:
1. **CLI flags** (`--threads 8`) — highest priority
2. **Environment variables** (`LOGSCOPE_THREADS=8`)
3. **User config file** (`~/.config/logscope/config.toml` via `directories::ProjectDirs`)
4. **Built-in defaults** — lowest priority

With **`directories` + `serde` + `toml`**, loading user config takes 10 lines:
```rust,ignore
use directories::ProjectDirs;
use serde::Deserialize;
use std::path::PathBuf;

#[derive(Debug, Deserialize, Default)]
pub struct FileConfig {
    pub default_ext: Option<Vec<String>>,
    pub max_threads: Option<u16>,
}

pub fn load_user_config(explicit_path: Option<PathBuf>) -> anyhow::Result<FileConfig> {
    let path = match explicit_path {
        Some(p) => p,
        None => {
            let Some(dirs) = ProjectDirs::from("com", "acme", "logscope") else {
                return Ok(FileConfig::default());
            };
            dirs.config_dir().join("config.toml")
        }
    };
    if !path.exists() {
        return Ok(FileConfig::default());
    }
    let raw = std::fs::read_to_string(&path)?;
    Ok(toml::from_str(&raw)?)
}
```

### 12.2 Respecting `NO_COLOR` & `IsTerminal`
Never emit ANSI color codes when output is piped to a file (`!stdout().is_terminal()`) OR when the **`NO_COLOR`** environment variable is set (`no-color.org` standard). Crates like **`owo-colors`** have `.if_supports_color(Stream::Stdout, |text| text.red())` built in!

### 12.3 Generating Unix Man Pages (`clap_mangen`) in `build.rs`
```rust,ignore
// In build.rs or a `xtask` subcommand:
let cmd = Cli::command();
let man = clap_mangen::Man::new(cmd);
let mut buffer: Vec<u8> = Vec::new();
man.render(&mut buffer)?;
std::fs::write("target/logscope.1", buffer)?;
```

---

## 13. High-Performance File I/O (`memmap2`, `.gitignore` via `ignore`, `ctrlc`)

### 13.1 Plain-English Explanation FIRST
Why is `ripgrep` so much faster than `grep`? Three reasons:
1. **`ignore` crate**: Automatically skips `.git/`, `target/`, `node_modules/`, and anything in `.gitignore` while walking directories in parallel (`WalkParallel`).
2. **`memmap2` (Memory-Mapped Files)** or large `BufReader` buffers: Maps large files directly into virtual address space so the OS kernel streams pages without extra `read()` syscalls.
3. **Graceful `Ctrl+C` (`ctrlc` crate + `AtomicBool`)**: Sets an `Arc<AtomicBool>` flag on `SIGINT` so worker threads finish cleanly and flush partial summaries instead of dying mid-write.

```rust,ignore
use std::sync::{
    atomic::{AtomicBool, Ordering},
    Arc,
};

pub fn install_abort_flag() -> Arc<AtomicBool> {
    let aborted = Arc::new(AtomicBool::new(false));
    let flag = Arc::clone(&aborted);
    let _ = ctrlc::set_handler(move || {
        flag.store(true, Ordering::SeqCst);
    });
    aborted
}
```
Inside your parallel worker loop, check `if aborted.load(Ordering::Relaxed) { break; }`—clean, lock-free, and zero overhead!

---

## 14. Module 03 Summary & Next Steps

You now have the full toolkit to build **sub-millisecond, cross-platform Rust CLIs and TUIs** with `clap` v4, `indicatif`, `dialoguer`, `ratatui`, `tracing`, `thiserror`, and `anyhow`.
Proceed to **[Module 04: Async Rust, `Tokio`, `Rayon`, Testing & Cargo Packaging](./04_rust_async_tokio_testing_and_cargo.md)**.

---

## 14. Deep Technical Internals: `clap`, `indicatif` Draw Throttling & `ratatui` Buffer Diffing

### 14.1 How `indicatif` Handles 10 Million `pb.inc(1)` Calls Without Slowing Down
If `pb.inc(1)` wrote ANSI escape sequences to `stderr` on every single call, a tight loop over 10 million lines would spend 99% of its time in kernel `write()` syscalls!
Instead, `indicatif` separates **state updates** from **terminal rendering**:
1. `pb.inc(1)` performs a **single `AtomicU64::fetch_add`** in memory (nanoseconds, lock-free!).
2. A **draw rate-limiter** (default ~15–20 Hz) checks whether enough milliseconds have elapsed since the last terminal redraw. Only when the timer expires does one thread acquire the draw lock and flush the template string to `stderr`.
3. **Pro Tip**: In ultra-hot loops, batch increments (`pb.inc(1000)` every 1,000 items) or use `pb.inc_length(...)` dynamically as directory walking discovers new files!

### 14.2 How `ratatui` Eliminates Flicker (Double-Buffered Cell Diffing)
Unlike naive ANSI scripts that clear the entire screen (`\x1b[2J`) and reprint everything (causing visible flicker), `ratatui` maintains **two 2D `Buffer` grids** (`current` and `previous`, each storing `Cell { symbol, fg, bg, modifier }`):
1. Your `terminal.draw(|f| ...)` closure writes widgets into `current`.
2. `ratatui` compares `current[x, y]` vs `previous[x, y]` cell-by-cell.
3. Only the **changed cells** are emitted as minimal ANSI cursor-move + SGR color sequences, and `current` is swapped with `previous`!

### 14.3 `clap` v4 Compile-Time Validation & Value Parsers
`clap` v4 supports custom `ValueParser` functions so invalid CLI inputs (like malformed URLs, negative durations, or invalid `KEY=VALUE` pairs) are rejected *during argument parsing* with contextual `--help` hints:
```rust,ignore
use std::time::Duration;

fn parse_duration_secs(s: &str) -> Result<Duration, String> {
    let secs: u64 = s
        .parse()
        .map_err(|_| format!("`{s}` is not a valid positive integer of seconds"))?;
    if secs == 0 {
        return Err("duration must be at least 1 second".into());
    }
    Ok(Duration::from_secs(secs))
}
```
Attach it with `#[arg(long, value_parser = parse_duration_secs)]`.

---

## 15. `comfy-table` Reports, Exit Code Standards & Cross-Platform Distribution

### 15.1 Clean Terminal Tables (`comfy-table`)
When `--format pretty` needs aligned columns that adapt to terminal width, use `comfy-table`:
```rust,ignore
use comfy_table::{presets::UTF8_FULL, Cell, Color, Table};

pub fn print_summary_table(rows: &[(&str, usize, usize)]) {
    let mut table = Table::new();
    table
        .load_preset(UTF8_FULL)
        .set_header(vec!["File", "Total Lines", "Errors"]);

    for &(file, lines, errors) in rows {
        let err_cell = if errors > 0 {
            Cell::new(errors).fg(Color::Red)
        } else {
            Cell::new(errors).fg(Color::Green)
        };
        table.add_row(vec![Cell::new(file), Cell::new(lines), err_cell]);
    }

    println!("{table}");
}
```

### 15.2 Standard Unix Exit Codes (`std::process::ExitCode`)
Never use `std::process::exit(1)` deep inside library functions (it skips all `Drop` destructors and `BufWriter` flushes!). Return `ExitCode` from `main()`:
- `0` (`ExitCode::SUCCESS`): Normal success (or `ripgrep`-style match found).
- `1`: General runtime failure or no matches found.
- `2`: Invalid CLI usage / bad arguments (`clap` uses `2` automatically).
- `130`: Terminated by `Ctrl+C` (`SIGINT`, `128 + 2`).

### 15.3 Shipping Your CLI Everywhere (`cargo-dist` & `Cargo.toml` Release Profile)
Add this to your CLI's `Cargo.toml` to shrink binary size by 60–75% with zero runtime penalty:
```toml
[profile.release]
opt-level = 3
lto = "thin"        # Link-Time Optimization across all crates
codegen-units = 1   # Better inlining, smaller binary
strip = "symbols"   # Strip debug symbols from final executable
panic = "abort"     # Skip unwinding tables (~15% smaller binary; Note: skips Drop on panic!)
```
*(Important: If you use `ratatui` with `TerminalGuard::drop`, keep `panic = "unwind"` — the default — so your panic hook and `Drop` guard always restore the user's terminal!)*

---

## 16. Hybrid Interactive + CI-Friendly CLI Wizard (`init` Subcommand)

### 16.1 Plain-English Explanation FIRST
Great CLIs (`gh`, `flyctl`, `cargo`) follow the **Hybrid Prompt Pattern**:
- If the user runs `logscope init` in an interactive terminal without flags, launch `dialoguer` prompts to guide them step-by-step.
- If the user runs `logscope init --env prod --yes` in a CI script (or `stdin` is not a TTY), **never prompt**—use the flags or fail fast with a clear error message!

```rust,ignore
use anyhow::{bail, Result};
use dialoguer::{theme::ColorfulTheme, Confirm, Input, Select};
use std::io::IsTerminal;

pub struct InitOptions {
    pub env: Option<String>,
    pub service: Option<String>,
    pub yes: bool,
}

pub fn run_init_wizard(opts: InitOptions) -> Result<()> {
    let interactive = std::io::stdin().is_terminal() && !opts.yes;

    let env = match opts.env {
        Some(e) => e,
        None if interactive => {
            let choices = ["dev", "staging", "prod"];
            let idx = Select::with_theme(&ColorfulTheme::default())
                .with_prompt("Environment")
                .items(&choices)
                .default(0)
                .interact()?;
            choices[idx].to_string()
        }
        None => bail!("--env is required in non-interactive mode (pass --env <ENV>)"),
    };

    let service = match opts.service {
        Some(s) => s,
        None if interactive => Input::with_theme(&ColorfulTheme::default())
            .with_prompt("Service name")
            .default("my-service".into())
            .interact_text()?,
        None => bail!("--service is required in non-interactive mode"),
    };

    if interactive {
        let ok = Confirm::with_theme(&ColorfulTheme::default())
            .with_prompt(format!("Write config for `{service}` ({env})?"))
            .default(true)
            .interact()?;
        if !ok {
            println!("Aborted.");
            return Ok(());
        }
    }

    println!("Initialized config: service={service}, env={env}");
    Ok(())
}
```

---

## 17. Spawning Subprocesses Safely Without Pipe Deadlocks

### 17.1 Plain-English Explanation FIRST

Many DevOps and developer CLIs wrap external tools (`git`, `docker`, `kubectl`, `terraform`).
A classic systems bug happens when you spawn a child process with piped `stdout` **and** piped `stderr`, and try to read `stdout` completely before reading `stderr`:
- The OS pipe buffer is only ~64 KB!
- If the child writes 100 KB to `stderr` first, it **blocks forever** waiting for you to drain `stderr`, while you **block forever** waiting for `stdout` -> **Deadlock!**

### 17.2 Safe Subprocess Patterns (`std::process::Command`)
```rust,ignore
use anyhow::{bail, Context, Result};
use std::io::{BufRead, BufReader};
use std::process::{Command, Stdio};

/// 1. Simple capture: `.output()` drains stdout & stderr concurrently via OS polling!
pub fn run_git_status() -> Result<String> {
    let output = Command::new("git")
        .args(["status", "--short"])
        .output()
        .context("failed to execute `git` (is git installed?)")?;

    if !output.status.success() {
        let err = String::from_utf8_lossy(&output.stderr);
        bail!("git status failed ({}): {err}", output.status);
    }
    Ok(String::from_utf8_lossy(&output.stdout).into_owned())
}

/// 2. Live streaming stdout + stderr without deadlock using scoped threads
pub fn stream_command(program: &str, args: &[&str]) -> Result<()> {
    let mut child = Command::new(program)
        .args(args)
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .spawn()
        .with_context(|| format!("failed to spawn `{program}`"))?;

    let stdout = child.stdout.take().expect("piped stdout");
    let stderr = child.stderr.take().expect("piped stderr");

    std::thread::scope(|s| {
        s.spawn(|| {
            for line in BufReader::new(stdout).lines().map_while(Result::ok) {
                println!("[out] {line}");
            }
        });
        s.spawn(|| {
            for line in BufReader::new(stderr).lines().map_while(Result::ok) {
                eprintln!("[err] {line}");
            }
        });
    });

    let status = child.wait()?;
    if !status.success() {
        bail!("`{program}` exited with {status}");
    }
    Ok(())
}
```

---

## 18. `ratatui` Widget Cookbook: Popups, `BarChart`, `Scrollbar` & Vim Keymaps

### 18.1 Centered Modal Popup Helper (`Rect` Math)
```rust,ignore
use ratatui::layout::{Constraint, Direction, Layout, Rect};
use ratatui::widgets::{Block, Borders, Clear, Paragraph};
use ratatui::Frame;

pub fn centered_rect(percent_x: u16, percent_y: u16, area: Rect) -> Rect {
    let vertical = Layout::default()
        .direction(Direction::Vertical)
        .constraints([
            Constraint::Percentage((100 - percent_y) / 2),
            Constraint::Percentage(percent_y),
            Constraint::Percentage((100 - percent_y) / 2),
        ])
        .split(area);

    Layout::default()
        .direction(Direction::Horizontal)
        .constraints([
            Constraint::Percentage((100 - percent_x) / 2),
            Constraint::Percentage(percent_x),
            Constraint::Percentage((100 - percent_x) / 2),
        ])
        .split(vertical[1])[1]
}

pub fn render_help_popup(frame: &mut Frame) {
    let popup_area = centered_rect(60, 40, frame.area());
    frame.render_widget(Clear, popup_area); // Clears underlying widgets before drawing popup!
    let help = Paragraph::new("Keys:\n  j/k : Move\n  /   : Search\n  q   : Quit")
        .block(Block::default().title(" Help ").borders(Borders::ALL));
    frame.render_widget(help, popup_area);
}
```
Notice **`frame.render_widget(Clear, popup_area)`**: without `Clear`, characters from the table underneath bleed through the popup!

### 18.2 `BarChart` & `Scrollbar` Snippet
```rust,ignore
use ratatui::style::{Color, Style};
use ratatui::widgets::{Bar, BarChart, BarGroup, Block, Borders, Scrollbar, ScrollbarOrientation, ScrollbarState};

pub fn render_severity_chart(frame: &mut ratatui::Frame, area: ratatui::layout::Rect, info: u64, warn: u64, err: u64) {
    let chart = BarChart::default()
        .block(Block::default().borders(Borders::ALL).title(" Log Severity "))
        .bar_width(7)
        .bar_gap(3)
        .data(
            BarGroup::default().bars(&[
                Bar::default().value(info).label("INFO".into()).style(Style::default().fg(Color::Green)),
                Bar::default().value(warn).label("WARN".into()).style(Style::default().fg(Color::Yellow)),
                Bar::default().value(err).label("ERR".into()).style(Style::default().fg(Color::Red)),
            ]),
        );
    frame.render_widget(chart, area);
}

pub fn render_scrollbar(frame: &mut ratatui::Frame, area: ratatui::layout::Rect, total: usize, pos: usize) {
    let mut state = ScrollbarState::new(total).position(pos);
    let scrollbar = Scrollbar::new(ScrollbarOrientation::VerticalRight);
    frame.render_stateful_widget(scrollbar, area, &mut state);
}
```

---

## 19. `clap` Mutually Exclusive Flags (`ArgGroup`) & `miette` Diagnostics

### 19.1 Mutually Exclusive & Dependent Flags in `clap` v4
Real CLIs often need rules like *"allow `--json` OR `--quiet`, never both"* or *"if `--tls` is set, `--cert` is required"*:
```rust,ignore
use clap::{Args, Parser};
use std::path::PathBuf;

#[derive(Parser, Debug)]
pub struct SecureScanCli {
    #[command(flatten)]
    pub output_mode: OutputModeGroup,

    #[arg(long, requires = "cert")]
    pub tls: bool,

    #[arg(long)]
    pub cert: Option<PathBuf>,
}

#[derive(Args, Debug)]
#[group(required = false, multiple = false)] // Mutually exclusive!
pub struct OutputModeGroup {
    #[arg(long)]
    pub json: bool,

    #[arg(long)]
    pub quiet: bool,
}
```
Passing `--json --quiet` automatically fails with a clear `clap` error: `the argument '--json' cannot be used with '--quiet'`.

### 19.2 Compiler-Grade CLI Diagnostics With `miette`
When your CLI parses config files, DSLs, or YAML/TOML, **`miette`** renders Rust-compiler-style underlined source snippets with help text right in the terminal:
```rust,ignore
use miette::{Diagnostic, NamedSource, SourceSpan};
use thiserror::Error;

#[derive(Error, Diagnostic, Debug)]
#[error("invalid threshold in config")]
#[diagnostic(
    code(logscope::config::bad_threshold),
    help("threshold must be between 1 and 10000 ms")
)]
pub struct BadConfigDiagnostic {
    #[source_code]
    pub src: NamedSource<String>,
    #[label("this value is out of range")]
    pub span: SourceSpan,
}
```

---

## 20. Unix CLI Conventions: `"-"` Stdin/File Pattern, Atomic File Writes & Byte Progress Bars

### 20.1 Plain-English Explanation FIRST

Great Unix CLIs (`cat`, `jq`, `rg`, `bat`) seamlessly accept **either** a file path (`logscope scan app.log`) **or** piped stdin (`cat app.log | logscope scan -` or `cat app.log | logscope scan`).
Using a tiny helper returning `Box<dyn BufRead>`, your parser doesn't care whether bytes came from a file or stdin:

```rust,ignore
use std::fs::File;
use std::io::{self, BufRead, BufReader};
use std::path::Path;

pub fn open_input(path: Option<&Path>) -> io::Result<Box<dyn BufRead>> {
    match path {
        None => Ok(Box::new(BufReader::new(io::stdin().lock()))),
        Some(p) if p == Path::new("-") => Ok(Box::new(BufReader::new(io::stdin().lock()))),
        Some(p) => Ok(Box::new(BufReader::new(File::open(p)?))),
    }
}
```

### 20.2 Atomic File Writes (Never Corrupt Configs on Crash or `Ctrl+C`)
Never write directly to `~/.config/logscope/config.toml` with `fs::write`—if power drops or `Ctrl+C` hits mid-write, the user's config is truncated to 0 bytes!
Instead, write to a **temporary file in the same directory** and call `.persist(target)` (`rename(2)` syscall, which is **atomic** on POSIX and Windows!):
```rust,ignore
use std::io::Write;
use std::path::Path;
use tempfile::NamedTempFile;

pub fn atomic_write(target: &Path, contents: &[u8]) -> anyhow::Result<()> {
    let parent = target.parent().unwrap_or_else(|| Path::new("."));
    let mut tmp = NamedTempFile::new_in(parent)?; // MUST be on the same filesystem for atomic rename!
    tmp.write_all(contents)?;
    tmp.as_file().sync_all()?; // Flush OS page cache to disk
    tmp.persist(target)?;      // Atomic rename!
    Ok(())
}
```

### 20.3 `indicatif` Byte-Throughput Progress Bar (`{bytes}/{total_bytes}`, `{bytes_per_sec}`)
For file downloads, compression, or hashing, use `indicatif`'s built-in byte formatters:
```rust,ignore
use indicatif::{ProgressBar, ProgressStyle};

pub fn byte_progress_bar(total_bytes: u64) -> ProgressBar {
    let pb = ProgressBar::new(total_bytes);
    pb.set_style(
        ProgressStyle::with_template(
            "{spinner:.green} [{elapsed_precise}] [{wide_bar:.cyan/blue}] {bytes}/{total_bytes} ({bytes_per_sec}, {eta})",
        )
        .unwrap()
        .progress_chars("#>-"),
    );
    pb
}
```

---

## 21. `clap` v4 Attribute Cheat Sheet, Bonus RCA & Production Checklist

### 21.1 `clap` v4 Derive Attribute Reference

| Attribute | Meaning | Example |
|---|---|---|
| `#[arg(short, long)]` | Enables `-p` and `--port` | `#[arg(short, long)] port: u16` |
| `#[arg(short = 'j', long)]` | Explicit short letter `-j` | `threads: u16` |
| `#[arg(default_value_t = 8080)]` | Typed default value | `port: u16` |
| `#[arg(env = "API_KEY")]` | Fallback to environment variable | `api_key: String` |
| `#[arg(value_enum)]` | Restrict to `ValueEnum` variants | `format: OutputFormat` |
| `#[arg(action = ArgAction::Count)]` | Count occurrences (`-vvv` -> `3`) | `verbose: u8` |
| `#[arg(value_delimiter = ',')]` | Split `--ext log,txt` into `Vec<String>` | `ext: Vec<String>` |
| `#[arg(hide = true)]` | Hide internal/debug flag from `--help` | `internal_debug: bool` |
| `#[arg(global = true)]` | Available before AND after subcommands | `verbose: u8` |
| `#[command(subcommand)]` | Nested subcommand enum | `command: Commands` |

### 21.2 Bonus War Room RCA #8: `EnableMouseCapture` Broke Terminal Text Selection
- **Symptom**: Users couldn't highlight & copy log lines from the `ratatui` TUI with their mouse.
- **Root Cause**: `execute!(stdout, EnableMouseCapture)` intercepted all mouse drag events for `crossterm` instead of letting the terminal emulator handle text selection.
- **Fix**: Only enable `EnableMouseCapture` if your TUI explicitly implements clickable buttons/scrolling, and document `Shift + Drag` (or provide a `y` yank-to-clipboard keybinding via `arboard`).

### 21.3 CLI Production Readiness Checklist
1. **`Cli::command().debug_assert()`** in `cargo test` to catch flag collisions.
2. **Lock `stdin`/`stdout`** once (`io::stdout().lock()`) + `BufWriter` + explicit `.flush()?`.
3. **Handle `ErrorKind::BrokenPipe`** cleanly so piping to `head`/`grep` never panics.
4. **Check `std::io::IsTerminal`** before showing `indicatif` bars, ANSI colors (`NO_COLOR`), or `dialoguer` prompts.
5. **Use `TerminalGuard` (`Drop` + `panic::set_hook`)** for every `ratatui` TUI.
6. **Send `tracing` logs to `stderr`** (CLI) or a **log file** (TUI), never `stdout`.
7. **Split errors cleanly**: `thiserror` in `lib.rs`, `anyhow` + `.context()` in `main.rs`.

---

## 22. `ratatui` Stateful `List` Filtering & Live Cursor Text-Input Widget

### 22.1 Plain-English Explanation FIRST

In real TUIs (like `lazygit` or `fzf`), users type a search string and see a filtered `List` update live with a blinking cursor in the search box. `ratatui`'s `Frame::set_cursor_position` lets you place the real terminal cursor cleanly inside your input box:

```rust,ignore
use ratatui::{
    layout::{Constraint, Direction, Layout, Position},
    style::{Color, Modifier, Style},
    widgets::{Block, Borders, List, ListItem, ListState, Paragraph},
    Frame,
};

pub struct FilterableList {
    pub all_items: Vec<String>,
    pub query: String,
    pub cursor_pos: usize,
    pub state: ListState,
}

impl FilterableList {
    pub fn filtered(&self) -> Vec<&str> {
        let q = self.query.to_ascii_lowercase();
        self.all_items
            .iter()
            .filter(|item| item.to_ascii_lowercase().contains(&q))
            .map(String::as_str)
            .collect()
    }

    pub fn render(&mut self, frame: &mut Frame) {
        let chunks = Layout::default()
            .direction(Direction::Vertical)
            .constraints([Constraint::Length(3), Constraint::Min(5)])
            .split(frame.area());

        let input = Paragraph::new(self.query.as_str())
            .block(Block::default().borders(Borders::ALL).title(" Filter "));
        frame.render_widget(input, chunks[0]);

        // Place real terminal cursor inside the input box!
        frame.set_cursor_position(Position::new(
            chunks[0].x + self.cursor_pos as u16 + 1,
            chunks[0].y + 1,
        ));

        let items: Vec<ListItem> = self
            .filtered()
            .into_iter()
            .map(ListItem::new)
            .collect();

        let list = List::new(items)
            .block(Block::default().borders(Borders::ALL).title(" Results "))
            .highlight_style(Style::default().fg(Color::Black).bg(Color::Cyan).add_modifier(Modifier::BOLD))
            .highlight_symbol(">> ");

        frame.render_stateful_widget(list, chunks[1], &mut self.state);
    }
}
```

---

## 23. Scaling Large CLIs (`src/cmd/*.rs`) & `dialoguer::FuzzySelect`

### 23.1 Organizing a 20-Subcommand CLI Cleanly
When your CLI grows beyond 3 subcommands, avoid stuffing everything into `main.rs`. Give each subcommand its own module under `src/cmd/` with a `pub fn run(args: ...) -> anyhow::Result<()>` entrypoint:
```text
src/
├── main.rs        # Parses Cli, initializes tracing, dispatches to cmd::*
├── cli.rs         # Pure clap structs & enums
└── cmd/
    ├── mod.rs
    ├── scan.rs
    ├── init.rs
    └── doctor.rs  # Environment diagnostics (like `flutter doctor` / `brew doctor`)
```

### 23.2 `dialoguer::FuzzySelect` for Long Lists
When users pick from 50+ Kubernetes pods, Git branches, or AWS profiles, `Select` is slow to arrow through. Replace it with **`FuzzySelect`** so users can type-to-filter immediately:
```rust,ignore
use dialoguer::{theme::ColorfulTheme, FuzzySelect};

pub fn pick_environment(options: &[&str]) -> anyhow::Result<usize> {
    let idx = FuzzySelect::with_theme(&ColorfulTheme::default())
        .with_prompt("Type to filter target")
        .items(options)
        .default(0)
        .interact()?;
    Ok(idx)
}
```

### 23.3 Adding a `doctor` Subcommand (Self-Diagnostics)
Every production CLI benefits from a `mycli doctor` command that checks:
- Config file path & parse validity
- Required external binaries (`which::which("git")`)
- Terminal capabilities (`IsTerminal`, `NO_COLOR`, `TERM`)
- Binary version & target triple (`env!("CARGO_PKG_VERSION")`)

---

## 24. Responsive `ratatui` Layouts, `indicatif` Human Formatters & Complete `doctor` Command

### 24.1 Responsive `ratatui` Layouts (Handling Narrow Terminals Gracefully)
Users often resize tmux panes or split terminals down to 60 columns. Never hardcode fixed `Constraint::Length(50)` widths that panic or clip when `frame.area().width < 80`:

```rust,ignore
use ratatui::layout::{Constraint, Direction, Layout, Rect};

pub fn adaptive_split(area: Rect) -> [Rect; 2] {
    if area.width >= 100 {
        // Side-by-side on wide monitors
        let chunks = Layout::default()
            .direction(Direction::Horizontal)
            .constraints([Constraint::Percentage(40), Constraint::Percentage(60)])
            .split(area);
        [chunks[0], chunks[1]]
    } else {
        // Stacked vertically in narrow tmux panes
        let chunks = Layout::default()
            .direction(Direction::Vertical)
            .constraints([Constraint::Percentage(45), Constraint::Percentage(55)])
            .split(area);
        [chunks[0], chunks[1]]
    }
}
```

### 24.2 `indicatif` Human-Readable Formatters (`HumanBytes`, `HumanDuration`)
`indicatif` ships built-in `Display` wrappers so you never hand-roll KB/MB/GB formatting:
```rust,ignore
use indicatif::{HumanBytes, HumanDuration};
use std::time::Instant;

pub fn print_transfer_summary(bytes: u64, started: Instant) {
    println!(
        "Processed {} in {}",
        HumanBytes(bytes),
        HumanDuration(started.elapsed())
    );
}
```

### 24.3 Complete `src/cmd/doctor.rs` Self-Diagnostic Subcommand
```rust,ignore
use std::io::IsTerminal;

pub fn run_doctor() {
    println!("logscope v{} ({})", env!("CARGO_PKG_VERSION"), std::env::consts::OS);
    println!("  arch:          {}", std::env::consts::ARCH);
    println!("  stdout tty:    {}", std::io::stdout().is_terminal());
    println!("  stderr tty:    {}", std::io::stderr().is_terminal());
    println!("  NO_COLOR set:  {}", std::env::var_os("NO_COLOR").is_some());
    println!(
        "  RUST_LOG:      {}",
        std::env::var("RUST_LOG").unwrap_or_else(|_| "<unset>".into())
    );
    if let Ok(cpus) = std::thread::available_parallelism() {
        println!("  cpu threads:   {cpus}");
    }
}
```

### 24.4 Quick Comparison: When to Use Which Terminal Crate

| Need | Best Crate | Why |
|---|---|---|
| CLI flags, subcommands, `--help`, completions | **`clap` v4** + **`clap_complete`** | Industry standard, compile-time derive |
| Progress bars, spinners, ETA | **`indicatif`** | Lock-free atomic increments, throttled redraws |
| Interactive prompts, fuzzy select, passwords | **`dialoguer`** | Clean `ColorfulTheme`, TTY-friendly |
| Full-screen interactive dashboards | **`ratatui`** + **`crossterm`** | Flicker-free double-buffered diffing |
| Styled tables in `--format pretty` | **`comfy-table`** | Auto-wrapping Unicode/ASCII tables |
| Structured CLI/TUI logging | **`tracing`** + **`tracing-subscriber`** | Routes cleanly to `stderr` or file |
| Typed library errors vs CLI error chains | **`thiserror`** + **`anyhow`** | Cleanest Rust error architecture |

---

## 25. Plugin Subcommands (`external_subcommand`), Pagers & `owo-colors`

### 25.1 Git-Style External Plugin Subcommands in `clap` v4
Ever wondered how `git` or `cargo` automatically runs `git-foo` or `cargo-watch` when you type `git foo` or `cargo watch`?
`clap` v4 supports **`#[command(external_subcommand)]`** which captures unknown subcommands + their raw `OsString` arguments so you can dispatch them to external binaries in `$PATH`:

```rust,ignore
use clap::{Parser, Subcommand};
use std::ffi::OsString;
use std::process::Command;

#[derive(Parser, Debug)]
struct PluginCli {
    #[command(subcommand)]
    command: PluginCommand,
}

#[derive(Subcommand, Debug)]
enum PluginCommand {
    /// Built-in status command
    Status,
    /// Fallback: dispatch `mycli <plugin> [args...]` to `mycli-<plugin>`
    #[command(external_subcommand)]
    External(Vec<OsString>),
}

fn dispatch_plugin(cmd: PluginCommand) -> anyhow::Result<()> {
    match cmd {
        PluginCommand::Status => println!("ok"),
        PluginCommand::External(args) => {
            let sub = args[0].to_string_lossy();
            let bin = format!("mycli-{sub}");
            let status = Command::new(&bin).args(&args[1..]).status()?;
            if !status.success() {
                anyhow::bail!("plugin `{bin}` exited with {status}");
            }
        }
    }
    Ok(())
}
```

### 25.2 TTY-Aware ANSI Colors With `owo-colors`
```rust,ignore
use owo_colors::{OwoColorize, Stream};

pub fn print_status_badge(ok: bool, msg: &str) {
    if ok {
        println!(
            "{} {msg}",
            "[PASS]".if_supports_color(Stream::Stdout, |t| t.green().bold())
        );
    } else {
        eprintln!(
            "{} {msg}",
            "[FAIL]".if_supports_color(Stream::Stderr, |t| t.red().bold())
        );
    }
}
```
`if_supports_color` automatically disables ANSI escape codes when `NO_COLOR` is set or when `stdout`/`stderr` is redirected to a file or pipe!

### 25.3 Automatic Pager (`less -RFX`) for Long Outputs
When `--format pretty` outputs 5,000 lines to an interactive terminal, piping into `less -RFX` (`-R` preserves ANSI colors, `-F` exits immediately if output fits on one screen, `-X` keeps output on screen after exit) gives users a `git log`-style experience:
- Only spawn the pager when `std::io::stdout().is_terminal()` is `true` and `--no-pager` is not passed.
- Fall back gracefully to direct `stdout` if `less` is not installed (e.g., minimal Alpine containers or Windows).

---

## 26. Unit-Testing `ratatui` TUIs Without a Terminal (`TestBackend`)

### 26.1 Plain-English Explanation FIRST
How do you test a `ratatui` UI in `cargo test` inside headless GitHub Actions where there is no interactive terminal?
`ratatui` ships **`ratatui::backend::TestBackend`**—an in-memory virtual terminal grid! You render your widgets into `Terminal::new(TestBackend::new(80, 24))` and assert on the exact rendered text and cell colors!

```rust,ignore
#[cfg(test)]
mod tui_tests {
    use ratatui::{
        backend::TestBackend,
        widgets::{Block, Borders, Paragraph},
        Terminal,
    };

    #[test]
    fn renders_dashboard_header_cleanly() {
        let backend = TestBackend::new(40, 5);
        let mut terminal = Terminal::new(backend).unwrap();

        terminal
            .draw(|frame| {
                let widget = Paragraph::new("Status: HEALTHY")
                    .block(Block::default().borders(Borders::ALL).title(" LogScope "));
                frame.render_widget(widget, frame.area());
            })
            .unwrap();

        let buffer = terminal.backend().buffer();
        // Convert rendered buffer rows to string and assert exact UI output!
        let rendered: String = (0..buffer.area.height)
            .map(|y| {
                (0..buffer.area.width)
                    .map(|x| buffer[(x, y)].symbol())
                    .collect::<String>()
            })
            .collect::<Vec<_>>()
            .join("\n");

        assert!(rendered.contains("LogScope"));
        assert!(rendered.contains("Status: HEALTHY"));
    }
}
```
Notice how `TestBackend` runs in **microseconds**, requires **zero PTYs**, and catches layout clipping regressions automatically in CI!

### 26.2 Snapshot Testing With `insta`
For larger TUI screens, pair `TestBackend` with the **`insta`** crate (`insta::assert_snapshot!(rendered)`) so any visual regression in your dashboard shows a clean diff in `cargo insta review`.

---

## 27. `indicatif` Spinner Helper & Graceful `SIGTERM` Cleanup

### 27.1 Reusable `with_spinner` Helper for Blocking CLI Steps
When a CLI performs a network call or slow disk scan with an unknown total size, wrap it in a clean `with_spinner(msg, || ...)` helper that automatically clears the spinner even on `?` error returns:

```rust,ignore
use indicatif::{ProgressBar, ProgressStyle};
use std::time::Duration;

pub fn with_spinner<T, F>(message: &str, work: F) -> T
where
    F: FnOnce() -> T,
{
    let spinner = ProgressBar::new_spinner();
    spinner.set_style(
        ProgressStyle::with_template("{spinner:.cyan} {msg}")
            .unwrap()
            .tick_strings(&["⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏"]),
    );
    spinner.set_message(message.to_string());
    spinner.enable_steady_tick(Duration::from_millis(80));

    let result = work();
    spinner.finish_and_clear();
    result
}
```

### 27.2 Why `finish_and_clear()` Beats `finish()` for Sub-Steps
Calling `spinner.finish_and_clear()` removes the temporary spinner line so your final `stdout` JSON or pretty summary table remains crisp and copy-pasteable without leftover `⠋ Loading...` lines.

### 27.3 Handling `Ctrl+D` (EOF) & `Ctrl+C` in Interactive Prompts
When a user hits `Ctrl+C` or `Ctrl+D` inside a `dialoguer` prompt, `interact()` returns `Err(dialoguer::Error::IO(err))`. Check `err.kind() == std::io::ErrorKind::Interrupted` or `UnexpectedEof` so your CLI prints `"Cancelled by user"` and exits with code `130` instead of dumping a raw stack trace!

```rust,ignore
pub fn handle_prompt_err<T>(res: Result<T, dialoguer::Error>) -> anyhow::Result<Option<T>> {
    match res {
        Ok(val) => Ok(Some(val)),
        Err(dialoguer::Error::IO(e))
            if matches!(
                e.kind(),
                std::io::ErrorKind::Interrupted | std::io::ErrorKind::UnexpectedEof
            ) =>
        {
            Ok(None)
        }
        Err(e) => Err(e.into()),
    }
}
```

### 27.4 `clap` Environment Variable Precedence & Secret Redaction
When using `#[arg(long, env = "API_TOKEN", hide_env_values = true)]`, `clap` hides the actual secret value from `--help` output while still documenting `[env: API_TOKEN]`! Always enable `hide_env_values = true` on tokens, passwords, and DSNs so CI logs or screenshots of `--help` never leak credentials.

### 27.5 Shell Exit-Status Propagation From Subprocesses
If your CLI wraps a child process (`git`, `kubectl`), forward its exact non-zero exit code via `std::process::ExitCode::from(code as u8)` instead of always returning `1`, so parent shell scripts (`&&` / `$?`) can distinguish specific tool failures.

### 27.6 Windows & macOS Path Normalization Tip
When displaying `PathBuf` in cross-platform JSON or CLI tables, remember Windows uses `\` separators (`C:\logs\app.log`) while Unix uses `/`. Use `path.display()` for human output, and normalize with `dunce::canonicalize` on Windows to avoid `\\?\` UNC prefixes breaking downstream scripts!

### 27.7 `clap` `value_hint` for File & Directory Autocompletion
Add `#[arg(value_hint = clap::ValueHint::DirPath)]` or `ValueHint::FilePath` on `PathBuf` arguments so `clap_complete` generates native zsh/bash/fish path autocompletion!
