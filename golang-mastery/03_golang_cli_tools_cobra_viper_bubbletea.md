| [🏠 Roadmap](00_README_golang_roadmap.md) | [🐹 Module 01: Basics & Stdlib](01_golang_basics_to_advanced_and_stdlib.md) | [🌐 Module 02: Web & gRPC](02_golang_web_frameworks_gin_echo_fiber_chi_grpc.md) | [🧪 Module 04: Testing & Prod](04_golang_testing_profiling_and_production.md) |
| :--- | :--- | :--- | :--- |

# 🖥️ Module 03: Golang CLI Tools & Interactive TUIs (`os.Args`, `flag`, `Cobra`, `Viper`, `Bubble Tea`, `Lip Gloss`)

[![Go](https://img.shields.io/badge/Go-1.23%2B-00ADD8?style=for-the-badge&logo=go&logoColor=white)](https://go.dev/)
[![Cobra](https://img.shields.io/badge/CLI-Cobra%20%2B%20Viper-blueviolet?style=for-the-badge)](https://cobra.dev/)
[![BubbleTea](https://img.shields.io/badge/TUI-Bubble%20Tea%20%2B%20Lip%20Gloss-ff69b4?style=for-the-badge)](https://github.com/charmbracelet/bubbletea)

> **Module Goal:** Learn why Go is the #1 language for DevOps CLIs (`kubectl`, `docker`, `terraform`, `gh`, `helm`, `hugo`), master raw `os.Args`/`flag` vs `Cobra` + `Viper`, build Elm-architecture interactive Terminal UIs with `Bubble Tea` & `Lip Gloss`, and ship a complete **DevOps & Cloud Deployment CLI + Interactive TUI (`cloudctl`)**.

---

## 📑 Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers](#2-for-java-developers)
3. [Without Library: `os.Args` & `flag` (Stdlib Subcommands)](#3-without-library-osargs--flag-stdlib-subcommands)
4. [`Cobra` Deep Dive: Subcommands, Persistent Flags, `RunE` & Shell Completions](#4-cobra-deep-dive-subcommands-persistent-flags-rune--shell-completions)
5. [`Viper` Deep Dive: Config Files, Env Vars & Flag Precedence](#5-viper-deep-dive-config-files-env-vars--flag-precedence)
6. [`Bubble Tea` & `Lip Gloss`: Elm-Architecture Interactive TUIs](#6-bubble-tea--lip-gloss-elm-architecture-interactive-tuis)
7. [War Room RCAs (6 Production Postmortems)](#7-war-room-rcas-6-production-postmortems)
8. [Real-Time Production Project: `cloudctl` DevOps & Cloud Deployment CLI + Interactive TUI](#8-real-time-production-project-cloudctl-devops--cloud-deployment-cli--interactive-tui)

---

## 1. Detailed Plain-English Explanation (Start Here!)

Have you ever wondered why `kubectl`, `docker`, `terraform`, `helm`, `hugo`, and GitHub's `gh` CLI are all written in Go?

1. **Zero-Dependency Single Binary:** If you distribute a Python or Node CLI, users have to install the right Python/Node version and `pip`/`npm` packages. With Go, you compile one static binary (`cloudctl` or `cloudctl.exe`) for macOS, Linux, and Windows. Users download it and run it immediately.
2. **Instant Startup (~5 ms):** A CLI tool runs for a fraction of a second. Java's JVM takes 300–1,000 ms just to boot up; Go starts instantaneously.
3. **The 4 Layers of a Modern Go CLI:**
   - **`os.Args` & `flag` (Stdlib):** Reading raw command-line words (`cloudctl deploy --env=prod`) without installing any third-party packages.
   - **`Cobra` (Command Tree):** Organizes complex tools into nested subcommands (`cloudctl cluster create --region us-east-1`), generates `--help` docs, validates arguments, and auto-generates `bash`/`zsh`/`fish`/`powershell` tab-completion.
   - **`Viper` (Configuration Precedence):** Merges settings from **CLI flags > Environment variables > YAML/JSON/TOML config files > Built-in defaults** so automation scripts and human operators both work seamlessly.
   - **`Bubble Tea` + `Lip Gloss` (Interactive TUI):** Turns your terminal into a rich, keyboard-driven dashboard with spinners, progress bars, tables, and colors using the clean **Elm Architecture** (`Model` $\to$ `Update` $\to$ `View`).

---

## 2. For Java Developers

If you come from **Picocli, JLine, Spring Shell, or Apache Commons CLI**, Go's CLI ecosystem will feel remarkably clean and fast:

| Java / JVM CLI Concept | Go Equivalent | Key Difference |
| :--- | :--- | :--- |
| **Main class `String[] args`** | `os.Args` (`os.Args[0]` is binary path!) | In Java, `args[0]` is the first argument; in Go, `os.Args[0]` is the program name! |
| **Apache Commons CLI / `args4j`** | Stdlib `flag` (`flag.String`, `flag.NewFlagSet`) | Built-in, zero dependencies; uses single-dash `-port=8080` or `--port=8080`. |
| **Picocli (`@Command`, `@Option`)** | **`Cobra` (`*cobra.Command`)** | No reflection or annotation processors; commands are plain Go structs & functions. |
| **Spring `@Value` / MicroProfile Config** | **`Viper`** | Explicit precedence chain (`BindPFlags` + `AutomaticEnv` + `ReadInConfig`). |
| **JLine / Lanterna** | **`Bubble Tea` + `Bubbles` + `Lip Gloss`** | Functional Elm Architecture (immutable-style state updates + message passing) instead of imperative screen mutations. |
| **Fat JAR / GraalVM Native Image** | `GOOS=linux GOARCH=amd64 go build` | Native cross-compilation built into the standard toolchain—no GraalVM config files needed! |

> **Biggest Java Trap in Go CLIs:**
> 1. **`os.Args[0]` is the executable name**, not the first argument! Always slice `os.Args[1:]` when reading user arguments.
> 2. **Stdlib `flag.Parse()` stops at the first non-flag positional argument!** Calling `mycli deploy --env prod` with stdlib `flag` will **not** parse `--env prod` because `deploy` came first! Use `flag.NewFlagSet` per subcommand or use `Cobra`.
> 3. **Never write TUI/prompt output to `os.Stdout` if your CLI also supports `--output json`!** Write structured data (`--output json`) to `os.Stdout` and progress spinners/logs/errors to `os.Stderr` so users can pipe `cloudctl get pods -o json | jq .`.

---

## 3. Without Library: `os.Args` & `flag` (Stdlib Subcommands)

For small internal utilities or build scripts, you don't need Cobra at all. Using `flag.NewFlagSet`, you can build a clean multi-subcommand CLI with zero external dependencies.

```go
package main

import (
	"errors"
	"flag"
	"fmt"
	"os"
	"time"
)

func main() {
	if err := run(os.Args[1:]); err != nil {
		fmt.Fprintf(os.Stderr, "error: %v\n", err)
		os.Exit(1)
	}
}

func run(args []string) error {
	if len(args) == 0 {
		printUsage()
		return errors.New("subcommand required (deploy | status)")
	}

	subcmd := args[0]
	subArgs := args[1:]

	switch subcmd {
	case "deploy":
		return runDeploy(subArgs)
	case "status":
		return runStatus(subArgs)
	case "-h", "--help", "help":
		printUsage()
		return nil
	default:
		printUsage()
		return fmt.Errorf("unknown subcommand %q", subcmd)
	}
}

func printUsage() {
	fmt.Fprintln(os.Stderr, "Usage: miniops <subcommand> [flags]")
	fmt.Fprintln(os.Stderr, "Subcommands:")
	fmt.Fprintln(os.Stderr, "  deploy   Deploy a service artifact")
	fmt.Fprintln(os.Stderr, "  status   Check deployment status")
}

func runDeploy(args []string) error {
	fs := flag.NewFlagSet("deploy", flag.ContinueOnError)
	env := fs.String("env", "staging", "Target environment (staging|prod)")
	replicas := fs.Int("replicas", 2, "Number of replicas")
	timeout := fs.Duration("timeout", 30*time.Second, "Rollout timeout")
	dryRun := fs.Bool("dry-run", false, "Print plan without applying")

	if err := fs.Parse(args); err != nil {
		return err
	}
	if fs.NArg() < 1 {
		return errors.New("deploy requires <service-name> positional argument")
	}
	serviceName := fs.Arg(0)

	fmt.Printf("Deploying %s -> env=%s replicas=%d timeout=%s dryRun=%v\n",
		serviceName, *env, *replicas, *timeout, *dryRun)
	return nil
}

func runStatus(args []string) error {
	fs := flag.NewFlagSet("status", flag.ContinueOnError)
	format := fs.String("format", "text", "Output format (text|json)")
	if err := fs.Parse(args); err != nil {
		return err
	}
	fmt.Printf("Status (format=%s): ALL_HEALTHY\n", *format)
	return nil
}
```

---

## 4. `Cobra` Deep Dive: Subcommands, Persistent Flags, `RunE` & Shell Completions

`Cobra` (`github.com/spf13/cobra`) powers `kubectl`, `helm`, `docker`, `gh`, and `hugo`.

### 4.1 Core Cobra Concepts

| Feature | Method / Field | Behavior |
| :--- | :--- | :--- |
| **`RunE` vs `Run`** | `RunE: func(cmd *cobra.Command, args []string) error` | **Always prefer `RunE`** over `Run` so errors bubble up cleanly to `main()` with proper exit codes! |
| **Persistent Flags** | `rootCmd.PersistentFlags().StringVar(...)` | Inherited by `rootCmd` AND all child/grandchild subcommands (e.g., `--config`, `--verbose`, `--output`). |
| **Local Flags** | `deployCmd.Flags().IntVar(...)` | Available ONLY on `deployCmd`. |
| **Required Flags** | `cmd.MarkFlagRequired("env")` | Fails fast before `RunE` if omitted. |
| **Arg Validators** | `Args: cobra.ExactArgs(1)` / `cobra.MinimumNArgs(1)` | Built-in positional argument count checks. |
| **Lifecycle Hooks** | `PersistentPreRunE` / `PreRunE` / `PostRunE` | Load config/auth in `PersistentPreRunE` before any subcommand executes. |
| **Shell Completions** | `ValidArgsFunction` + `RegisterFlagCompletionFunc` | Dynamic tab-completion for `bash`, `zsh`, `fish`, `powershell`! |

### 4.2 Cobra Command Tree + Dynamic Completions Example

```go
package cmd

import (
	"fmt"
	"os"

	"github.com/spf13/cobra"
)

type RootOptions struct {
	ConfigFile string
	Output     string
	Verbose    bool
}

func NewRootCmd() *cobra.Command {
	opts := &RootOptions{}

	rootCmd := &cobra.Command{
		Use:          "cloudctl",
		Short:        "Production cloud deployment CLI",
		SilenceUsage: true, // Don't dump 50 lines of usage on a runtime network error!
		PersistentPreRunE: func(cmd *cobra.Command, args []string) error {
			if opts.Output != "text" && opts.Output != "json" {
				return fmt.Errorf("invalid --output %q (must be text or json)", opts.Output)
			}
			return nil
		},
	}

	rootCmd.PersistentFlags().StringVarP(&opts.ConfigFile, "config", "c", "", "config file path")
	rootCmd.PersistentFlags().StringVarP(&opts.Output, "output", "o", "text", "output format (text|json)")
	rootCmd.PersistentFlags().BoolVarP(&opts.Verbose, "verbose", "v", false, "enable debug logs")

	// Register dynamic flag completion for --output
	_ = rootCmd.RegisterFlagCompletionFunc("output", func(cmd *cobra.Command, args []string, toComplete string) ([]string, cobra.ShellCompDirective) {
		return []string{"text", "json"}, cobra.ShellCompDirectiveNoFileComp
	})

	rootCmd.AddCommand(newDeployCmd(opts))
	return rootCmd
}

func newDeployCmd(rootOpts *RootOptions) *cobra.Command {
	var env string
	var replicas int

	cmd := &cobra.Command{
		Use:   "deploy <service>",
		Short: "Deploy a microservice to target environment",
		Args:  cobra.ExactArgs(1),
		// Dynamic positional argument tab-completion!
		ValidArgsFunction: func(cmd *cobra.Command, args []string, toComplete string) ([]string, cobra.ShellCompDirective) {
			if len(args) != 0 {
				return nil, cobra.ShellCompDirectiveNoFileComp
			}
			return []string{"api-gateway", "order-svc", "auth-svc", "billing-worker"}, cobra.ShellCompDirectiveNoFileComp
		},
		RunE: func(cmd *cobra.Command, args []string) error {
			service := args[0]
			fmt.Fprintf(os.Stdout, "deploying %s to %s (replicas=%d, verbose=%v)\n",
				service, env, replicas, rootOpts.Verbose)
			return nil
		},
	}

	cmd.Flags().StringVarP(&env, "env", "e", "staging", "target environment")
	cmd.Flags().IntVarP(&replicas, "replicas", "r", 2, "desired replica count")
	_ = cmd.MarkFlagRequired("env")
	return cmd
}
```

---

## 5. `Viper` Deep Dive: Config Files, Env Vars & Flag Precedence

`Viper` (`github.com/spf13/viper`) solves the #1 configuration headache in CLI tools: **precedence**.

### 5.1 Viper's Strict Precedence Order (Highest $\to$ Lowest)

```
1. Explicit v.Set(...) call in code        (Highest priority)
2. CLI Flag (--env prod)                   (Bound via v.BindPFlags)
3. Environment Variable (CLOUDCTL_ENV=...) (AutomaticEnv + EnvPrefix)
4. Config File (~/.cloudctl.yaml / .json)  (ReadInConfig)
5. Key/Value Store (etcd / Consul)
6. Default Value (v.SetDefault)            (Lowest priority)
```

### 5.2 Clean Viper + Cobra Integration (Avoiding Global `viper` State)

Using `v := viper.New()` instead of the package-level global `viper` makes your CLI unit-testable in parallel!

```go
package config

import (
	"errors"
	"fmt"
	"strings"
	"time"

	"github.com/spf13/pflag"
	"github.com/spf13/viper"
)

type AppConfig struct {
	Environment string        `mapstructure:"env"`
	Region      string        `mapstructure:"region"`
	Replicas    int           `mapstructure:"replicas"`
	Timeout     time.Duration `mapstructure:"timeout"`
	RegistryURL string        `mapstructure:"registry_url"`
}

func Load(cfgFile string, flags *pflag.FlagSet) (*AppConfig, error) {
	v := viper.New()

	// 1. Defaults
	v.SetDefault("env", "staging")
	v.SetDefault("region", "us-east-1")
	v.SetDefault("replicas", 2)
	v.SetDefault("timeout", 30*time.Second)
	v.SetDefault("registry_url", "ghcr.io/example")

	// 2. Config file (YAML, JSON, TOML)
	if cfgFile != "" {
		v.SetConfigFile(cfgFile)
	} else {
		v.SetConfigName("cloudctl")
		v.SetConfigType("yaml")
		v.AddConfigPath(".")
		v.AddConfigPath("$HOME/.config/cloudctl")
	}

	if err := v.ReadInConfig(); err != nil {
		var notFound viper.ConfigFileNotFoundError
		// Missing default config file is fine; explicit --config missing is an error!
		if !errors.As(err, &notFound) || cfgFile != "" {
			return nil, fmt.Errorf("read config: %w", err)
		}
	}

	// 3. Environment variables: CLOUDCTL_REGISTRY_URL overrides registry_url / --registry-url
	v.SetEnvPrefix("CLOUDCTL")
	v.SetEnvKeyReplacer(strings.NewReplacer("-", "_", ".", "_"))
	v.AutomaticEnv()

	// 4. Bind Cobra CLI flags (overrides env & config file when explicitly passed!)
	if flags != nil {
		if err := v.BindPFlags(flags); err != nil {
			return nil, fmt.Errorf("bind flags: %w", err)
		}
	}

	var cfg AppConfig
	if err := v.Unmarshal(&cfg); err != nil {
		return nil, fmt.Errorf("unmarshal config: %w", err)
	}
	return &cfg, nil
}
```

---

## 6. `Bubble Tea` & `Lip Gloss`: Elm-Architecture Interactive TUIs

`Bubble Tea` (`github.com/charmbracelet/bubbletea`) is the gold standard for Go Terminal User Interfaces (used by GitHub CLI extensions, Charm, Soft Serve, and modern DevOps dashboards).

### 6.1 The Elm Architecture Loop

```mermaid
 flowchart LR
    Runtime["Bubble Tea Runtime"] -->|"tea.Msg (KeyMsg, TickMsg, DeployResultMsg)"| Update["Update(msg)"]
    Update -->|"returns"| ModelCmd["Model, Cmd"]
    ModelCmd -->|"tea.Cmd (async I/O func returning tea.Msg)"| Runtime
    ModelCmd --> View["View()"]
    View -->|"renders string to TTY"| TTY(["Terminal UI (TTY)"])

    classDef runtime fill:#1e293b,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef logic fill:#1e293b,stroke:#38bdf8,stroke-width:2px,color:#f8fafc
    classDef state fill:#1e293b,stroke:#8b5cf6,stroke-width:2px,color:#f8fafc
    classDef view fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#f8fafc
    class Runtime runtime
    class Update,View logic
    class ModelCmd state
    class TTY view
```

Every `tea.Model` implements exactly **3 methods**:
1. `Init() tea.Cmd` — Returns an initial async command (e.g., start a spinner tick or fetch cluster status).
2. `Update(msg tea.Msg) (tea.Model, tea.Cmd)` — Pure state transition: handles keyboard/mouse/timer/network messages and returns the updated model + optional next `Cmd`.
3. `View() string` — Renders the current `Model` state as a styled string (never do I/O or `fmt.Println` inside `View()`!).

### 6.2 `Lip Gloss` Styling & `Bubble Tea` Interactive Component Example

```go
package tui

import (
	"fmt"
	"strings"
	"time"

	"github.com/charmbracelet/bubbles/spinner"
	tea "github.com/charmbracelet/bubbletea"
	"github.com/charmbracelet/lipgloss"
)

var (
	titleStyle = lipgloss.NewStyle().
			Bold(true).
			Foreground(lipgloss.Color("#FAFAFA")).
			Background(lipgloss.Color("#7D56F4")).
			Padding(0, 1)

	selectedStyle = lipgloss.NewStyle().
			Bold(true).
			Foreground(lipgloss.Color("#04B575"))

	dimStyle = lipgloss.NewStyle().
			Foreground(lipgloss.Color("#626262"))
)

type deployDoneMsg struct{ err error }

type SelectorModel struct {
	services  []string
	cursor    int
	deploying bool
	done      bool
	spinner   spinner.Model
}

func NewSelectorModel(services []string) SelectorModel {
	sp := spinner.New()
	sp.Spinner = spinner.Dot
	sp.Style = lipgloss.NewStyle().Foreground(lipgloss.Color("#FF69B4"))
	return SelectorModel{services: services, spinner: sp}
}

func (m SelectorModel) Init() tea.Cmd {
	return m.spinner.Tick
}

func simulateDeployCmd(service string) tea.Cmd {
	return func() tea.Msg {
		time.Sleep(1200 * time.Millisecond) // Runs in background goroutine managed by Bubble Tea!
		return deployDoneMsg{err: nil}
	}
}

func (m SelectorModel) Update(msg tea.Msg) (tea.Model, tea.Cmd) {
	switch msg := msg.(type) {
	case tea.KeyMsg:
		switch msg.String() {
		case "ctrl+c", "q":
			return m, tea.Quit
		case "up", "k":
			if !m.deploying && m.cursor > 0 {
				m.cursor--
			}
		case "down", "j":
			if !m.deploying && m.cursor < len(m.services)-1 {
				m.cursor++
			}
		case "enter":
			if !m.deploying {
				m.deploying = true
				return m, tea.Batch(m.spinner.Tick, simulateDeployCmd(m.services[m.cursor]))
			}
		}
	case deployDoneMsg:
		m.deploying = false
		m.done = true
		return m, tea.Quit
	case spinner.TickMsg:
		var cmd tea.Cmd
		m.spinner, cmd = m.spinner.Update(msg)
		return m, cmd
	}
	return m, nil
}

func (m SelectorModel) View() string {
	var b strings.Builder
	b.WriteString(titleStyle.Render("CLOUDCTL DEPLOYMENT SELECTOR"))
	b.WriteString("\n\n")

	if m.deploying {
		b.WriteString(fmt.Sprintf("%s Deploying %s...\n", m.spinner.View(), m.services[m.cursor]))
		return b.String()
	}

	for i, svc := range m.services {
		if i == m.cursor {
			b.WriteString(selectedStyle.Render("> " + svc) + "\n")
		} else {
			b.WriteString("  " + svc + "\n")
		}
	}
	b.WriteString("\n" + dimStyle.Render("↑/↓ navigate • enter deploy • q quit") + "\n")
	return b.String()
}
```

---

## 7. War Room RCAs (6 Production Postmortems)

### RCA-1: CI Pipeline Hung Forever Because Interactive TUI Ran in Non-TTY Mode
- **Symptom:** A GitHub Actions job calling `cloudctl deploy` hung for 6 hours until the workflow timed out.
- **Root Cause:** `cloudctl deploy` unconditionally started `tea.NewProgram(model).Run()`, which blocks waiting for TTY raw-mode stdin—even when `stdin`/`stdout` are non-interactive CI pipes!
- **Fix:** Always detect TTY before launching Bubble Tea (`term.IsTerminal(int(os.Stdout.Fd()))` from `golang.org/x/term`), and provide `--non-interactive` / `--yes` flags for CI/CD.

### RCA-2: `Viper` Silently Ignored Environment Variables with Hyphens
- **Symptom:** Setting `CLOUDCTL_DRY_RUN=true` in Docker had zero effect; `--dry-run` remained `false`.
- **Root Cause:** The Cobra flag was named `dry-run` (with a hyphen), and `Viper` looked for `CLOUDCTL_DRY-RUN` (invalid shell identifier in bash!) instead of `CLOUDCTL_DRY_RUN`.
- **Fix:** Always register `v.SetEnvKeyReplacer(strings.NewReplacer("-", "_", ".", "_"))` before `v.AutomaticEnv()`.

### RCA-3: Cobra `BindPFlags` Overwrote Config File Values with Flag Defaults
- **Symptom:** Every setting in `~/.cloudctl.yaml` was ignored and replaced by Cobra's default values when flags weren't even passed on the CLI.
- **Root Cause:** Calling `v.BindPFlags(cmd.Flags())` across multiple subcommands that define the **same flag name** (e.g., `--timeout` on both `deploy` and `rollback`) binds `Viper`'s single key `"timeout"` to whichever subcommand bound *last* (whose `Flag.Changed` is `false`, so Viper reads its default!).
- **Fix:** Only bind flags inside `PreRunE` / `RunE` of the **executing** command, or scope Viper keys per command (`deploy.timeout`).

### RCA-4: `cloudctl get services -o json | jq .` Failed with Parse Error
- **Symptom:** Piping CLI JSON output into `jq` failed with `parse error: Invalid numeric literal`.
- **Root Cause:** Startup banner and spinner frames (`"Loading cluster..."`) were printed via `fmt.Println(...)` to **`os.Stdout`** instead of **`os.Stderr`**, corrupting the JSON stream.
- **Fix:** Strictly separate streams: `cmd.OutOrStdout()` (`os.Stdout`) is ONLY for machine/requested output; `cmd.ErrOrStderr()` (`os.Stderr`) is for logs, warnings, and Bubble Tea UI when piping.

### RCA-5: `Bubble Tea` UI Froze When `Update()` Performed Synchronous HTTP Calls
- **Symptom:** Pressing `Enter` in the TUI froze keyboard input, spinners, and `Ctrl+C` for 8 seconds.
- **Root Cause:** `Update(msg)` called `http.Get(...)` directly on the Bubble Tea event loop goroutine instead of returning a `tea.Cmd` closure.
- **Fix:** Never block inside `Update()` or `View()`. Wrap all network/disk/subprocess I/O inside a `tea.Cmd` (`func() tea.Msg { ... }`) so Bubble Tea runs it asynchronously in a background goroutine.

### RCA-6: Sensitive API Token Leaked in `cloudctl --help` / `pprof` / Config Dump
- **Symptom:** Running `cloudctl config view` printed the user's `CLOUDCTL_API_TOKEN` in plaintext during a screen-share.
- **Root Cause:** `AppConfig` struct was marshaled directly to YAML/JSON without masking secret fields.
- **Fix:** Implement a custom `SecretString` type whose `MarshalJSON()` / `String()` / `GoString()` methods return `"[REDACTED]"`, or use `json:"-"` on secret fields.

---

## 8. Real-Time Production Project: `cloudctl` DevOps & Cloud Deployment CLI + Interactive TUI

Let's build `cloudctl`—a complete, production-structured DevOps CLI & Interactive TUI combining:
- **`Cobra`**: `deploy`, `status`, `config`, `version`, and `completion` subcommands + `RunE` + `ValidArgsFunction`.
- **`Viper`**: `CLOUDCTL_*` env vars + `~/.cloudctl.yaml` + flag precedence.
- **`Bubble Tea` + `Lip Gloss` + `Bubbles`**: Interactive deployment dashboard with live service table, multi-step progress bar, spinner, and log viewport—plus automatic non-TTY JSON fallback for CI/CD!

### 8.1 Project Layout

```text
cloudctl/
├── go.mod
├── main.go
├── cmd/
│   ├── root.go
│   ├── deploy.go
│   ├── status.go
│   └── version.go
└── internal/
    ├── config/
    │   └── config.go
    ├── deployer/
    │   └── engine.go
    └── tui/
        └── dashboard.go
```

### 8.2 `go.mod`

```go
module github.com/example/cloudctl

go 1.23.0

require (
	github.com/charmbracelet/bubbles v0.20.0
	github.com/charmbracelet/bubbletea v1.2.4
	github.com/charmbracelet/lipgloss v1.0.0
	github.com/spf13/cobra v1.8.1
	github.com/spf13/pflag v1.0.5
	github.com/spf13/viper v1.19.0
	golang.org/x/term v0.26.0
)
```

### 8.3 `main.go` — Clean Exit Code Handling

```go
package main

import (
	"fmt"
	"os"

	"github.com/example/cloudctl/cmd"
)

func main() {
	if err := cmd.NewRootCmd().Execute(); err != nil {
		fmt.Fprintf(os.Stderr, "cloudctl: %v\n", err)
		os.Exit(1)
	}
}
```

### 8.4 `internal/config/config.go` — Secret-Safe Viper Loader

```go
package config

import (
	"errors"
	"fmt"
	"strings"
	"time"

	"github.com/spf13/pflag"
	"github.com/spf13/viper"
)

type Secret string

func (s Secret) String() string {
	if s == "" {
		return ""
	}
	return "[REDACTED]"
}

type Config struct {
	Environment    string        `mapstructure:"env"`
	Region         string        `mapstructure:"region"`
	Replicas       int           `mapstructure:"replicas"`
	Timeout        time.Duration `mapstructure:"timeout"`
	DryRun         bool          `mapstructure:"dry_run"`
	NonInteractive bool          `mapstructure:"non_interactive"`
	Output         string        `mapstructure:"output"`
	APIToken       Secret        `mapstructure:"api_token"`
}

func Load(cfgPath string, flags *pflag.FlagSet) (*Config, error) {
	v := viper.New()
	v.SetDefault("env", "staging")
	v.SetDefault("region", "us-east-1")
	v.SetDefault("replicas", 2)
	v.SetDefault("timeout", 30*time.Second)
	v.SetDefault("dry_run", false)
	v.SetDefault("non_interactive", false)
	v.SetDefault("output", "text")

	if cfgPath != "" {
		v.SetConfigFile(cfgPath)
	} else {
		v.SetConfigName("cloudctl")
		v.SetConfigType("yaml")
		v.AddConfigPath(".")
		v.AddConfigPath("$HOME/.config/cloudctl")
	}

	if err := v.ReadInConfig(); err != nil {
		var notFound viper.ConfigFileNotFoundError
		if !errors.As(err, &notFound) || cfgPath != "" {
			return nil, fmt.Errorf("load config: %w", err)
		}
	}

	v.SetEnvPrefix("CLOUDCTL")
	v.SetEnvKeyReplacer(strings.NewReplacer("-", "_", ".", "_"))
	v.AutomaticEnv()

	if flags != nil {
		if err := v.BindPFlags(flags); err != nil {
			return nil, fmt.Errorf("bind flags: %w", err)
		}
	}

	var cfg Config
	if err := v.Unmarshal(&cfg); err != nil {
		return nil, fmt.Errorf("unmarshal config: %w", err)
	}
	return &cfg, nil
}
```

### 8.5 `internal/deployer/engine.go` — Simulated Cloud Rollout Engine

```go
package deployer

import (
	"context"
	"fmt"
	"time"
)

type ServiceState struct {
	Name      string `json:"name"`
	Env       string `json:"env"`
	Region    string `json:"region"`
	Replicas  int    `json:"replicas"`
	Version   string `json:"version"`
	Health    string `json:"health"`
	LatencyMs int64  `json:"latency_ms"`
}

type StepEvent struct {
	Step    int
	Total   int
	Message string
	Done    bool
	Err     error
}

// ListServices simulates querying a Kubernetes / ECS control plane.
func ListServices(ctx context.Context, env, region string) ([]ServiceState, error) {
	select {
	case <-ctx.Done():
		return nil, ctx.Err()
	case <-time.After(150 * time.Millisecond):
	}
	return []ServiceState{
		{Name: "api-gateway", Env: env, Region: region, Replicas: 4, Version: "v2.14.0", Health: "HEALTHY", LatencyMs: 12},
		{Name: "order-svc", Env: env, Region: region, Replicas: 6, Version: "v1.9.3", Health: "HEALTHY", LatencyMs: 18},
		{Name: "auth-svc", Env: env, Region: region, Replicas: 3, Version: "v3.1.0", Health: "DEGRADED", LatencyMs: 84},
		{Name: "billing-worker", Env: env, Region: region, Replicas: 2, Version: "v1.4.1", Health: "HEALTHY", LatencyMs: 9},
	}, nil
}

// Rollout executes a multi-step deployment, streaming progress events over a channel.
func Rollout(ctx context.Context, service, env, region string, replicas int, dryRun bool) <-chan StepEvent {
	ch := make(chan StepEvent, 8)
	steps := []string{
		fmt.Sprintf("Validating manifest for %s (%s/%s)", service, env, region),
		"Pulling signed container digest from ghcr.io",
		fmt.Sprintf("Scaling deployment to %d replicas (dryRun=%v)", replicas, dryRun),
		"Waiting for readiness probes (/readyz)",
		"Shifting 100% ingress traffic & verifying SLOs",
	}

	go func() {
		defer close(ch)
		for i, msg := range steps {
			select {
			case <-ctx.Done():
				ch <- StepEvent{Step: i + 1, Total: len(steps), Err: ctx.Err(), Done: true}
				return
			case <-time.After(450 * time.Millisecond):
				ch <- StepEvent{
					Step:    i + 1,
					Total:   len(steps),
					Message: msg,
					Done:    i == len(steps)-1,
				}
			}
		}
	}()
	return ch
}
```

### 8.6 `internal/tui/dashboard.go` — Full `Bubble Tea` + `Lip Gloss` + `Bubbles` Dashboard

```go
package tui

import (
	"context"
	"fmt"
	"strings"

	"github.com/charmbracelet/bubbles/progress"
	"github.com/charmbracelet/bubbles/spinner"
	tea "github.com/charmbracelet/bubbletea"
	"github.com/charmbracelet/lipgloss"
	"github.com/example/cloudctl/internal/deployer"
)

var (
	headerBox = lipgloss.NewStyle().
			Bold(true).
			Foreground(lipgloss.Color("#FFFFFF")).
			Background(lipgloss.Color("#5A4FCF")).
			Padding(0, 2)

	badgeOK = lipgloss.NewStyle().
		Bold(true).
		Foreground(lipgloss.Color("#04B575"))

	badgeWarn = lipgloss.NewStyle().
			Bold(true).
			Foreground(lipgloss.Color("#FFAA00"))

	panelBorder = lipgloss.NewStyle().
			Border(lipgloss.RoundedBorder()).
			BorderForeground(lipgloss.Color("#5A4FCF")).
			Padding(1, 2)

	helpFooter = lipgloss.NewStyle().
			Foreground(lipgloss.Color("#7A7A7A"))
)

type stepMsg deployer.StepEvent

type DeployModel struct {
	ctx      context.Context
	service  string
	env      string
	region   string
	replicas int
	dryRun   bool

	spinner  spinner.Model
	progress progress.Model
	eventsCh <-chan deployer.StepEvent
	logs     []string
	percent  float64
	finished bool
	err      error
}

func NewDeployModel(ctx context.Context, service, env, region string, replicas int, dryRun bool) DeployModel {
	sp := spinner.New()
	sp.Spinner = spinner.MiniDot
	sp.Style = lipgloss.NewStyle().Foreground(lipgloss.Color("#FF69B4"))

	pr := progress.New(progress.WithDefaultGradient())

	ch := deployer.Rollout(ctx, service, env, region, replicas, dryRun)
	return DeployModel{
		ctx:      ctx,
		service:  service,
		env:      env,
		region:   region,
		replicas: replicas,
		dryRun:   dryRun,
		spinner:  sp,
		progress: pr,
		eventsCh: ch,
	}
}

func waitForStep(ch <-chan deployer.StepEvent) tea.Cmd {
	return func() tea.Msg {
		ev, ok := <-ch
		if !ok {
			return stepMsg{Done: true}
		}
		return stepMsg(ev)
	}
}

func (m DeployModel) Init() tea.Cmd {
	return tea.Batch(m.spinner.Tick, waitForStep(m.eventsCh))
}

func (m DeployModel) Update(msg tea.Msg) (tea.Model, tea.Cmd) {
	switch msg := msg.(type) {
	case tea.KeyMsg:
		switch msg.String() {
		case "ctrl+c", "q":
			return m, tea.Quit
		}
	case tea.WindowSizeMsg:
		m.progress.Width = min(msg.Width-8, 64)
	case spinner.TickMsg:
		var cmd tea.Cmd
		m.spinner, cmd = m.spinner.Update(msg)
		return m, cmd
	case progress.FrameMsg:
		pm, cmd := m.progress.Update(msg)
		m.progress = pm.(progress.Model)
		return m, cmd
	case stepMsg:
		if msg.Err != nil {
			m.err = msg.Err
			m.finished = true
			return m, tea.Quit
		}
		if msg.Message != "" {
			m.logs = append(m.logs, fmt.Sprintf("[%d/%d] %s", msg.Step, msg.Total, msg.Message))
		}
		if msg.Total > 0 {
			m.percent = float64(msg.Step) / float64(msg.Total)
		}
		if msg.Done {
			m.finished = true
			return m, tea.Batch(m.progress.SetPercent(1.0), tea.Quit)
		}
		return m, tea.Batch(m.progress.SetPercent(m.percent), waitForStep(m.eventsCh))
	}
	return m, nil
}

func (m DeployModel) View() string {
	var b strings.Builder
	b.WriteString(headerBox.Render(fmt.Sprintf("CLOUDCTL DEPLOY :: %s (%s / %s)", m.service, m.env, m.region)))
	b.WriteString("\n\n")

	var body strings.Builder
	if !m.finished {
		body.WriteString(fmt.Sprintf("%s Rolling out %d replicas...\n\n", m.spinner.View(), m.replicas))
	} else if m.err != nil {
		body.WriteString(badgeWarn.Render(fmt.Sprintf("✖ Deployment failed: %v\n\n", m.err)))
	} else {
		body.WriteString(badgeOK.Render("✔ Rollout complete!\n\n"))
	}

	body.WriteString(m.progress.View() + "\n\n")
	for _, line := range m.logs {
		body.WriteString("  • " + line + "\n")
	}

	b.WriteString(panelBorder.Render(body.String()))
	b.WriteString("\n" + helpFooter.Render("Press q or Ctrl+C to abort") + "\n")
	return b.String()
}

func (m DeployModel) Err() error { return m.err }
```

### 8.7 `cmd/root.go`, `cmd/deploy.go`, `cmd/status.go`, `cmd/version.go`

```go
// cmd/root.go
package cmd

import "github.com/spf13/cobra"

// Build-time metadata injected via -ldflags
var (
	Version   = "dev"
	Commit    = "none"
	BuildDate = "unknown"
)

func NewRootCmd() *cobra.Command {
	rootCmd := &cobra.Command{
		Use:          "cloudctl",
		Short:        "DevOps & Cloud Deployment CLI + Interactive TUI",
		SilenceUsage: true,
	}

	rootCmd.PersistentFlags().StringP("config", "c", "", "path to cloudctl.yaml")
	rootCmd.PersistentFlags().StringP("env", "e", "staging", "target environment (staging|prod)")
	rootCmd.PersistentFlags().String("region", "us-east-1", "cloud region")
	rootCmd.PersistentFlags().Bool("non-interactive", false, "disable TUI for CI/CD")
	rootCmd.PersistentFlags().StringP("output", "o", "text", "output format (text|json)")

	rootCmd.AddCommand(newDeployCmd(), newStatusCmd(), newVersionCmd())
	return rootCmd
}
```

```go
// cmd/deploy.go
package cmd

import (
	"encoding/json"
	"fmt"
	"os"

	tea "github.com/charmbracelet/bubbletea"
	"github.com/example/cloudctl/internal/config"
	"github.com/example/cloudctl/internal/deployer"
	"github.com/example/cloudctl/internal/tui"
	"github.com/spf13/cobra"
	"golang.org/x/term"
)

func newDeployCmd() *cobra.Command {
	cmd := &cobra.Command{
		Use:   "deploy <service>",
		Short: "Deploy a service with interactive TUI or CI/CD streaming",
		Args:  cobra.ExactArgs(1),
		ValidArgsFunction: func(cmd *cobra.Command, args []string, toComplete string) ([]string, cobra.ShellCompDirective) {
			if len(args) > 0 {
				return nil, cobra.ShellCompDirectiveNoFileComp
			}
			return []string{"api-gateway", "order-svc", "auth-svc", "billing-worker"}, cobra.ShellCompDirectiveNoFileComp
		},
		RunE: func(cmd *cobra.Command, args []string) error {
			cfgPath, _ := cmd.Flags().GetString("config")
			cfg, err := config.Load(cfgPath, cmd.Flags())
			if err != nil {
				return err
			}
			service := args[0]

			isTTY := term.IsTerminal(int(os.Stdout.Fd()))
			if !cfg.NonInteractive && isTTY && cfg.Output != "json" {
				model := tui.NewDeployModel(cmd.Context(), service, cfg.Environment, cfg.Region, cfg.Replicas, cfg.DryRun)
				finalModel, err := tea.NewProgram(model).Run()
				if err != nil {
					return err
				}
				return finalModel.(tui.DeployModel).Err()
			}

			// Non-interactive CI/CD mode
			ch := deployer.Rollout(cmd.Context(), service, cfg.Environment, cfg.Region, cfg.Replicas, cfg.DryRun)
			for ev := range ch {
				if ev.Err != nil {
					return ev.Err
				}
				if cfg.Output == "json" {
					_ = json.NewEncoder(os.Stdout).Encode(ev)
				} else if ev.Message != "" {
					fmt.Fprintf(os.Stderr, "[%d/%d] %s\n", ev.Step, ev.Total, ev.Message)
				}
			}
			return nil
		},
	}

	cmd.Flags().IntP("replicas", "r", 2, "desired replica count")
	cmd.Flags().Bool("dry-run", false, "simulate rollout without applying")
	return cmd
}
```

```go
// cmd/status.go
package cmd

import (
	"encoding/json"
	"fmt"
	"os"
	"text/tabwriter"

	"github.com/example/cloudctl/internal/config"
	"github.com/example/cloudctl/internal/deployer"
	"github.com/spf13/cobra"
)

func newStatusCmd() *cobra.Command {
	return &cobra.Command{
		Use:   "status",
		Short: "Inspect live service health across environments",
		RunE: func(cmd *cobra.Command, args []string) error {
			cfgPath, _ := cmd.Flags().GetString("config")
			cfg, err := config.Load(cfgPath, cmd.Flags())
			if err != nil {
				return err
			}
			svcs, err := deployer.ListServices(cmd.Context(), cfg.Environment, cfg.Region)
			if err != nil {
				return err
			}

			if cfg.Output == "json" {
				return json.NewEncoder(os.Stdout).Encode(svcs)
			}

			tw := tabwriter.NewWriter(os.Stdout, 0, 4, 2, ' ', 0)
			fmt.Fprintln(tw, "SERVICE\tENV\tREPLICAS\tVERSION\tHEALTH\tLATENCY")
			for _, s := range svcs {
				fmt.Fprintf(tw, "%s\t%s\t%d\t%s\t%s\t%dms\n",
					s.Name, s.Env, s.Replicas, s.Version, s.Health, s.LatencyMs)
			}
			return tw.Flush()
		},
	}
}
```

```go
// cmd/version.go
package cmd

import (
	"fmt"
	"runtime"

	"github.com/spf13/cobra"
)

func newVersionCmd() *cobra.Command {
	return &cobra.Command{
		Use:   "version",
		Short: "Print build version, commit, and Go runtime info",
		Run: func(cmd *cobra.Command, args []string) {
			fmt.Printf("cloudctl %s (commit=%s, built=%s, go=%s)\n",
				Version, Commit, BuildDate, runtime.Version())
		},
	}
}
```

### 8.8 Building with Version Injection (`-ldflags`)

```powershell
go build -ldflags="-s -w -X github.com/example/cloudctl/cmd.Version=1.4.0 -X github.com/example/cloudctl/cmd.Commit=abc1234 -X github.com/example/cloudctl/cmd.BuildDate=2026-01-15" -o cloudctl.exe .
```

---

## 9. Interactive `Bubble Tea` Components Deep Dive (`table`, `textinput`, `viewport`, `Lip Gloss` Layout)

Real DevOps TUIs (like `k9s`, `lazydocker`, or `gh dash`) combine multiple `bubbles` components into a responsive multi-pane layout using `lipgloss.JoinHorizontal` and `lipgloss.JoinVertical`.

### 9.1 Interactive Service Table + Log Viewport + Filter Input

```go
package tui

import (
	"fmt"
	"strings"

	"github.com/charmbracelet/bubbles/table"
	"github.com/charmbracelet/bubbles/textinput"
	"github.com/charmbracelet/bubbles/viewport"
	tea "github.com/charmbracelet/bubbletea"
	"github.com/charmbracelet/lipgloss"
	"github.com/example/cloudctl/internal/deployer"
)

type focusPane int

const (
	paneTable focusPane = iota
	paneFilter
	paneLogs
)

type ClusterExplorerModel struct {
	focus    focusPane
	services []deployer.ServiceState
	table    table.Model
	filter   textinput.Model
	logs     viewport.Model
	width    int
	height   int
}

func NewClusterExplorer(services []deployer.ServiceState) ClusterExplorerModel {
	cols := []table.Column{
		{Title: "SERVICE", Width: 18},
		{Title: "ENV", Width: 10},
		{Title: "REPLICAS", Width: 10},
		{Title: "VERSION", Width: 10},
		{Title: "HEALTH", Width: 10},
	}

	t := table.New(
		table.WithColumns(cols),
		table.WithRows(toRows(services, "")),
		table.WithFocused(true),
		table.WithHeight(8),
	)

	s := table.DefaultStyles()
	s.Header = s.Header.
		BorderStyle(lipgloss.NormalBorder()).
		BorderForeground(lipgloss.Color("240")).
		BorderBottom(true).
		Bold(true)
	s.Selected = s.Selected.
		Foreground(lipgloss.Color("229")).
		Background(lipgloss.Color("57")).
		Bold(true)
	t.SetStyles(s)

	ti := textinput.New()
	ti.Placeholder = "Filter services (press / to focus)..."
	ti.CharLimit = 40
	ti.Width = 40

	vp := viewport.New(60, 8)
	vp.SetContent("Select a service and press Enter to inspect recent pod logs.\n")

	return ClusterExplorerModel{
		focus:    paneTable,
		services: services,
		table:    t,
		filter:   ti,
		logs:     vp,
	}
}

func toRows(svcs []deployer.ServiceState, query string) []table.Row {
	var rows []table.Row
	q := strings.ToLower(strings.TrimSpace(query))
	for _, s := range svcs {
		if q != "" && !strings.Contains(strings.ToLower(s.Name), q) {
			continue
		}
		rows = append(rows, table.Row{
			s.Name,
			s.Env,
			fmt.Sprintf("%d", s.Replicas),
			s.Version,
			s.Health,
		})
	}
	return rows
}

func (m ClusterExplorerModel) Init() tea.Cmd { return nil }

func (m ClusterExplorerModel) Update(msg tea.Msg) (tea.Model, tea.Cmd) {
	var cmds []tea.Cmd

	switch msg := msg.(type) {
	case tea.WindowSizeMsg:
		m.width = msg.Width
		m.height = msg.Height
		m.logs.Width = max(40, msg.Width-4)
	case tea.KeyMsg:
		switch msg.String() {
		case "ctrl+c", "q":
			if m.focus != paneFilter {
				return m, tea.Quit
			}
		case "/":
			m.focus = paneFilter
			m.table.Blur()
			m.filter.Focus()
			return m, textinput.Blink
		case "esc":
			m.focus = paneTable
			m.filter.Blur()
			m.table.Focus()
			return m, nil
		case "tab":
			if m.focus == paneTable {
				m.focus = paneLogs
				m.table.Blur()
			} else {
				m.focus = paneTable
				m.table.Focus()
			}
			return m, nil
		case "enter":
			if m.focus == paneTable {
				if row := m.table.SelectedRow(); len(row) > 0 {
					m.logs.SetContent(fmt.Sprintf(
						"[%s] 2026-01-15T10:00:01Z INFO pod-0 ready\n[%s] 2026-01-15T10:00:05Z INFO health=%s\n",
						row[0], row[0], row[4],
					))
				}
			} else if m.focus == paneFilter {
				m.focus = paneTable
				m.filter.Blur()
				m.table.Focus()
			}
		}
	}

	switch m.focus {
	case paneTable:
		var cmd tea.Cmd
		m.table, cmd = m.table.Update(msg)
		cmds = append(cmds, cmd)
	case paneFilter:
		var cmd tea.Cmd
		m.filter, cmd = m.filter.Update(msg)
		m.table.SetRows(toRows(m.services, m.filter.Value()))
		cmds = append(cmds, cmd)
	case paneLogs:
		var cmd tea.Cmd
		m.logs, cmd = m.logs.Update(msg)
		cmds = append(cmds, cmd)
	}

	return m, tea.Batch(cmds...)
}

func (m ClusterExplorerModel) View() string {
	tableBorder := lipgloss.NewStyle().Border(lipgloss.RoundedBorder()).Padding(0, 1)
	logBorder := lipgloss.NewStyle().Border(lipgloss.RoundedBorder()).Padding(0, 1)

	if m.focus == paneTable {
		tableBorder = tableBorder.BorderForeground(lipgloss.Color("#04B575"))
	} else if m.focus == paneLogs {
		logBorder = logBorder.BorderForeground(lipgloss.Color("#04B575"))
	}

	topBar := lipgloss.JoinHorizontal(lipgloss.Center,
		headerBox.Render("CLUSTER EXPLORER"),
		"  ",
		m.filter.View(),
	)

	return lipgloss.JoinVertical(lipgloss.Left,
		topBar,
		"",
		tableBorder.Render(m.table.View()),
		logBorder.Render(m.logs.View()),
		helpFooter.Render("↑/↓ select • / filter • enter logs • tab switch pane • q quit"),
	)
}
```

### 9.2 `Lip Gloss` Adaptive Colors (Light & Dark Terminals)

Never hardcode `#FFFFFF` or `#000000` without testing light terminals! `lipgloss.AdaptiveColor` automatically switches based on the user's terminal background:

```go
var adaptiveLabel = lipgloss.NewStyle().
	Foreground(lipgloss.AdaptiveColor{Light: "#1A1A1A", Dark: "#EAEAEA"}).
	Background(lipgloss.AdaptiveColor{Light: "#E2E8F0", Dark: "#2D3748"}).
	Padding(0, 1)
```

### 9.3 Handling `AltScreen` & Mouse Support

- `tea.NewProgram(m, tea.WithAltScreen())` switches to the terminal's alternate screen buffer (like `vim` or `htop`), restoring the user's previous scrollback cleanly on exit.
- `tea.WithMouseCellMotion()` enables scroll-wheel support in `bubbles/viewport`.
- **Important:** When `tea.WithAltScreen()` is active, `fmt.Println` after `Run()` won't show inside the alt buffer—print any final summary *after* `p.Run()` returns!

---

## 10. Testing CLIs & TUIs (`Cobra` + `Viper` + `Bubble Tea`)

### 10.1 Unit Testing Cobra Commands Without `os.Exit` or Global State

Never call `os.Exit(1)` inside `cmd/*.go`—return `error` from `RunE` and only call `os.Exit(1)` in `main.go`. That lets your tests capture `stdout`/`stderr` using `cmd.SetOut(&out)` and `cmd.SetErr(&errBuf)`.

```go
package cmd_test

import (
	"bytes"
	"encoding/json"
	"strings"
	"testing"

	"github.com/example/cloudctl/cmd"
	"github.com/example/cloudctl/internal/deployer"
)

func TestStatusCommandJSON(t *testing.T) {
	// t.Setenv safely overrides env vars for this test and restores automatically
	t.Setenv("CLOUDCTL_ENV", "prod")
	t.Setenv("CLOUDCTL_REGION", "eu-west-1")

	root := cmd.NewRootCmd()
	var stdout, stderr bytes.Buffer
	root.SetOut(&stdout)
	root.SetErr(&stderr)
	root.SetArgs([]string{"status", "--output", "json"})

	if err := root.Execute(); err != nil {
		t.Fatalf("execute failed: %v (stderr=%s)", err, stderr.String())
	}

	var svcs []deployer.ServiceState
	if err := json.Unmarshal(stdout.Bytes(), &svcs); err != nil {
		t.Fatalf("invalid JSON output: %v\nraw=%s", err, stdout.String())
	}
	if len(svcs) == 0 || svcs[0].Env != "prod" {
		t.Fatalf("expected env=prod from CLOUDCTL_ENV, got %+v", svcs)
	}
}

func TestDeployMissingServiceArg(t *testing.T) {
	root := cmd.NewRootCmd()
	var stderr bytes.Buffer
	root.SetErr(&stderr)
	root.SetArgs([]string{"deploy"})

	err := root.Execute()
	if err == nil || !strings.Contains(err.Error(), "accepts 1 arg") {
		t.Fatalf("expected ExactArgs(1) error, got: %v", err)
	}
}
```

### 10.2 Testing `Bubble Tea` Models Purely (`Update` + `View`)

Because `Bubble Tea` follows the Elm Architecture, you can test keyboard navigation, filtering, and state transitions **without spawning a real terminal**!

```go
package tui_test

import (
	"strings"
	"testing"

	tea "github.com/charmbracelet/bubbletea"
	"github.com/example/cloudctl/internal/deployer"
	"github.com/example/cloudctl/internal/tui"
)

func TestClusterExplorerFilterAndSelect(t *testing.T) {
	svcs := []deployer.ServiceState{
		{Name: "api-gateway", Env: "prod", Replicas: 4, Version: "v2.0", Health: "HEALTHY"},
		{Name: "billing-worker", Env: "prod", Replicas: 2, Version: "v1.1", Health: "HEALTHY"},
	}

	var m tea.Model = tui.NewClusterExplorer(svcs)

	// Press '/' to focus filter input
	m, _ = m.Update(tea.KeyMsg{Type: tea.KeyRunes, Runes: []rune{'/'}})
	for _, r := range "billing" {
		m, _ = m.Update(tea.KeyMsg{Type: tea.KeyRunes, Runes: []rune{r}})
	}
	// Press Enter to confirm filter and return focus to table
	m, _ = m.Update(tea.KeyMsg{Type: tea.KeyEnter})
	// Press Enter on selected row to load logs
	m, _ = m.Update(tea.KeyMsg{Type: tea.KeyEnter})

	view := m.View()
	if !strings.Contains(view, "billing-worker") {
		t.Fatalf("expected filtered view to contain billing-worker, got:\n%s", view)
	}
}
```

### 10.3 End-to-End Subprocess CLI Testing (`os/exec` + Golden Files)

For testing real exit codes, `os.Stdin` pipes, and `os.Stdout` vs `os.Stderr` separation, build the binary once in `TestMain` and invoke it via `exec.Command`:

```go
package e2e_test

import (
	"os"
	"os/exec"
	"path/filepath"
	"testing"
)

var binPath string

func TestMain(m *testing.M) {
	tmp, err := os.MkdirTemp("", "cloudctl-e2e-*")
	if err != nil {
		panic(err)
	}
	defer os.RemoveAll(tmp)

	binPath = filepath.Join(tmp, "cloudctl")
	if out, err := exec.Command("go", "build", "-o", binPath, "..").CombinedOutput(); err != nil {
		panic(string(out))
	}
	os.Exit(m.Run())
}

func TestVersionSubprocess(t *testing.T) {
	out, err := exec.Command(binPath, "version").CombinedOutput()
	if err != nil {
		t.Fatalf("version failed: %v\n%s", err, out)
	}
	if len(out) == 0 {
		t.Fatal("expected non-empty version output")
	}
}
```

---

## 11. Shell Completions, Cross-Compilation & `GoReleaser` Distribution

### 11.1 Built-In Shell Completions (`bash`, `zsh`, `fish`, `powershell`)

`Cobra` automatically adds a `completion` subcommand to your CLI! Users can enable tab-completion in one line:

```bash
# Bash
source <(cloudctl completion bash)

# Zsh
cloudctl completion zsh > "${fpath[1]}/_cloudctl"

# Fish
cloudctl completion fish | source
```
```powershell
# PowerShell
cloudctl completion powershell | Out-String | Invoke-Expression
```

### 11.2 Zero-Setup Cross-Compilation (`GOOS` & `GOARCH`)

From any Windows, macOS, or Linux machine, Go cross-compiles native binaries with `CGO_ENABLED=0`:

```powershell
# Linux amd64 static binary (stripped with -s -w)
$env:CGO_ENABLED="0"; $env:GOOS="linux"; $env:GOARCH="amd64"
go build -ldflags="-s -w" -o dist/cloudctl-linux-amd64 .

# macOS Apple Silicon (arm64)
$env:CGO_ENABLED="0"; $env:GOOS="darwin"; $env:GOARCH="arm64"
go build -ldflags="-s -w" -o dist/cloudctl-darwin-arm64 .

# Windows amd64
$env:CGO_ENABLED="0"; $env:GOOS="windows"; $env:GOARCH="amd64"
go build -ldflags="-s -w" -o dist/cloudctl-windows-amd64.exe .
```

### 11.3 Automated Releases with `.goreleaser.yaml`

`GoReleaser` turns a `git tag v1.4.0` into GitHub Releases, SHA-256 checksums, Homebrew formulas, Scoop manifests, and Docker images:

```yaml
version: 2
builds:
  - env:
      - CGO_ENABLED=0
    goos:
      - linux
      - darwin
      - windows
    goarch:
      - amd64
      - arm64
    ldflags:
      - -s -w
      - -X github.com/example/cloudctl/cmd.Version={{.Version}}
      - -X github.com/example/cloudctl/cmd.Commit={{.ShortCommit}}
      - -X github.com/example/cloudctl/cmd.BuildDate={{.Date}}
archives:
  - format: tar.gz
    format_overrides:
      - goos: windows
        format: zip
checksum:
  name_template: "checksums.txt"
```

### 11.4 CLI & TUI Design Checklist

| Practice | Why It Matters |
| :--- | :--- |
| Respect `NO_COLOR=1` & `TERM=dumb` | Accessibility & clean CI logs (`lipgloss` respects `NO_COLOR` automatically!) |
| Separate `stdout` (data) from `stderr` (logs/spinners) | Enables `cloudctl status -o json \| jq` pipelines |
| Detect TTY before launching `Bubble Tea` | Prevents CI/CD pipelines from hanging on raw-mode stdin |
| Set `SilenceUsage: true` on `cobra.Command` | Stops Cobra from dumping help text on network/auth errors |
| Use `RunE` everywhere, `os.Exit` only in `main.go` | Keeps every subcommand unit-testable |
| Pass `cmd.Context()` into all API/DB calls | Propagates `SIGINT`/`SIGTERM` cancellation cleanly |

---

## 12. Advanced CLI Patterns: Signal Handling, Subprocess Wrappers, Config Watchers & Forms

### 12.1 Graceful `SIGINT` / `SIGTERM` Cancellation in Cobra

Always bind `signal.NotifyContext` at the top of `main.go` and pass `ctx` into `rootCmd.ExecuteContext(ctx)`. Every `RunE` handler can then read `cmd.Context()`!

```go
package main

import (
	"context"
	"errors"
	"fmt"
	"os"
	"os/signal"
	"syscall"

	"github.com/example/cloudctl/cmd"
)

func runMain() int {
	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	if err := cmd.NewRootCmd().ExecuteContext(ctx); err != nil {
		if errors.Is(err, context.Canceled) {
			fmt.Fprintln(os.Stderr, "\noperation cancelled by user")
			return 130 // Standard POSIX exit code for SIGINT (128 + 2)
		}
		fmt.Fprintf(os.Stderr, "cloudctl: %v\n", err)
		return 1
	}
	return 0
}
```

### 12.2 Running External Tools Safely (`os/exec.CommandContext`)

DevOps CLIs frequently orchestrate `git`, `docker`, `kubectl`, or `terraform`. Never use shell string concatenation (`sh -c "kubectl apply -f " + userPath`)—always pass arguments as a Go slice to prevent command injection!

```go
package runner

import (
	"bytes"
	"context"
	"fmt"
	"os/exec"
	"strings"
)

type ExecResult struct {
	Stdout string
	Stderr string
}

// RunTool executes a binary safely without invoking a shell, bounded by ctx.
func RunTool(ctx context.Context, bin string, args ...string) (ExecResult, error) {
	cmd := exec.CommandContext(ctx, bin, args...)

	var stdout, stderr bytes.Buffer
	cmd.Stdout = &stdout
	cmd.Stderr = &stderr

	if err := cmd.Run(); err != nil {
		return ExecResult{
			Stdout: stdout.String(),
			Stderr: stderr.String(),
		}, fmt.Errorf("%s %s failed: %w (stderr: %s)", bin, strings.Join(args, " "), err, strings.TrimSpace(stderr.String()))
	}
	return ExecResult{
		Stdout: stdout.String(),
		Stderr: stderr.String(),
	}, nil
}
```

### 12.3 Live Config Reloading with `Viper.WatchConfig()`

For long-running CLI daemon modes (`cloudctl watch`), `Viper` uses `fsnotify` to reload YAML/JSON files on disk automatically:

```go
package config

import (
	"log/slog"
	"sync/atomic"

	"github.com/fsnotify/fsnotify"
	"github.com/spf13/viper"
)

func WatchLiveConfig(v *viper.Viper, logger *slog.Logger) *atomic.Pointer[Config] {
	var current atomic.Pointer[Config]
	var initial Config
	_ = v.Unmarshal(&initial)
	current.Store(&initial)

	v.OnConfigChange(func(e fsnotify.Event) {
		var next Config
		if err := v.Unmarshal(&next); err != nil {
			logger.Error("config reload failed", "file", e.Name, "err", err)
			return
		}
		current.Store(&next)
		logger.Info("config reloaded", "file", e.Name, "env", next.Environment, "replicas", next.Replicas)
	})
	v.WatchConfig()
	return &current
}
```

### 12.4 Interactive Confirmation & Multi-Field Forms (`charmbracelet/huh`)

Before destructive operations (`cloudctl destroy --env prod`), prompt for confirmation unless `--yes` is passed:

```go
package prompt

import (
	"bufio"
	"fmt"
	"io"
	"strings"
)

// ConfirmAction provides a zero-dependency Y/N prompt for destructive commands.
func ConfirmAction(r io.Reader, w io.Writer, question string) (bool, error) {
	fmt.Fprintf(w, "%s [y/N]: ", question)
	scanner := bufio.NewScanner(r)
	if !scanner.Scan() {
		return false, scanner.Err()
	}
	ans := strings.ToLower(strings.TrimSpace(scanner.Text()))
	return ans == "y" || ans == "yes", nil
}
```

---

## 13. Wiring the `explore` TUI Subcommand & Complete CLI Cheat Sheet

### 13.1 `cmd/explore.go` — Launching the Full-Screen Cluster Explorer

```go
package cmd

import (
	"errors"
	"os"

	tea "github.com/charmbracelet/bubbletea"
	"github.com/example/cloudctl/internal/config"
	"github.com/example/cloudctl/internal/deployer"
	"github.com/example/cloudctl/internal/tui"
	"github.com/spf13/cobra"
	"golang.org/x/term"
)

func newExploreCmd() *cobra.Command {
	return &cobra.Command{
		Use:   "explore",
		Short: "Open interactive full-screen cluster & log explorer",
		RunE: func(cmd *cobra.Command, args []string) error {
			if !term.IsTerminal(int(os.Stdout.Fd())) {
				return errors.New("explore requires an interactive TTY; use 'cloudctl status -o json' in CI")
			}

			cfgPath, _ := cmd.Flags().GetString("config")
			cfg, err := config.Load(cfgPath, cmd.Flags())
			if err != nil {
				return err
			}

			svcs, err := deployer.ListServices(cmd.Context(), cfg.Environment, cfg.Region)
			if err != nil {
				return err
			}

			model := tui.NewClusterExplorer(svcs)
			prog := tea.NewProgram(model, tea.WithAltScreen(), tea.WithMouseCellMotion())
			_, err = prog.Run()
			return err
		},
	}
}
```

### 13.2 Standard Flag & Exit-Code Conventions (POSIX / 12-Factor CLI)

| Exit Code | Meaning | When to Return |
| :--- | :--- | :--- |
| `0` | Success | Command completed cleanly |
| `1` | General runtime error | Network failure, API 500, invalid state |
| `2` | Usage / invalid flags | Bad flag syntax, missing required arg |
| `130` | Interrupted (`SIGINT`) | User pressed `Ctrl+C` |

### 13.3 Library Selection Cheat Sheet

| Use Case | Recommended Stack | Why |
| :--- | :--- | :--- |
| **Simple build/internal script (1–2 flags)** | Stdlib `os.Args` + `flag.NewFlagSet` | Zero dependencies, compiles in < 0.5s |
| **Multi-subcommand DevOps CLI** | `Cobra` + `Viper` | Industry standard (`kubectl`/`docker`), completions, config precedence |
| **Rich interactive terminal dashboard / wizard** | `Bubble Tea` + `Bubbles` + `Lip Gloss` | Clean Elm Architecture, testable `Update`/`View`, responsive layouts |
| **Cross-platform binary release** | `GoReleaser` + `CGO_ENABLED=0` + `-ldflags="-s -w"` | Automated Linux/macOS/Windows binaries + checksums + Homebrew |

---

## 14. Advanced CLI & TUI Recipes: Custom `pflag.Value`, Multi-Screen Wizards & YAML Diffs

### 14.1 Custom `pflag.Value` Types for Strict CLI Flag Validation

Instead of validating enum strings or comma-separated `host:port` pairs inside every `RunE`, implement `pflag.Value` (`String()`, `Set(string) error`, `Type() string`) so Cobra/Viper rejects invalid values **during flag parsing**!

```go
package flags

import (
	"fmt"
	"strings"
)

// EnvFlag is a strongly-typed pflag.Value restricting --env to dev, staging, or prod.
type EnvFlag string

const (
	EnvDev     EnvFlag = "dev"
	EnvStaging EnvFlag = "staging"
	EnvProd    EnvFlag = "prod"
)

func (e *EnvFlag) String() string { return string(*e) }

func (e *EnvFlag) Set(v string) error {
	switch strings.ToLower(strings.TrimSpace(v)) {
	case "dev", "staging", "prod":
		*e = EnvFlag(strings.ToLower(strings.TrimSpace(v)))
		return nil
	default:
		return fmt.Errorf("invalid env %q: must be one of dev, staging, prod", v)
	}
}

func (e *EnvFlag) Type() string { return "env(dev|staging|prod)" }
```

### 14.2 Multi-Screen `Bubble Tea` State Machine (Wizard $\to$ Confirm $\to$ Execute)

In larger TUIs, compose child models inside a root `AppModel` that switches between screens (`screenSelect`, `screenConfirm`, `screenDeploy`):

```go
package tui

import (
	"fmt"
	"strings"

	tea "github.com/charmbracelet/bubbletea"
	"github.com/charmbracelet/lipgloss"
)

type wizardStep int

const (
	stepPickEnv wizardStep = iota
	stepPickReplicas
	stepConfirm
	stepDone
)

type WizardModel struct {
	step     wizardStep
	envs     []string
	envIdx   int
	replicas int
	aborted  bool
}

func NewWizardModel() WizardModel {
	return WizardModel{
		step:     stepPickEnv,
		envs:     []string{"dev", "staging", "prod"},
		replicas: 2,
	}
}

func (m WizardModel) Init() tea.Cmd { return nil }

func (m WizardModel) Update(msg tea.Msg) (tea.Model, tea.Cmd) {
	key, ok := msg.(tea.KeyMsg)
	if !ok {
		return m, nil
	}

	switch key.String() {
	case "ctrl+c", "q":
		m.aborted = true
		return m, tea.Quit
	}

	switch m.step {
	case stepPickEnv:
		switch key.String() {
		case "up", "k":
			if m.envIdx > 0 {
				m.envIdx--
			}
		case "down", "j":
			if m.envIdx < len(m.envs)-1 {
				m.envIdx++
			}
		case "enter":
			m.step = stepPickReplicas
		}
	case stepPickReplicas:
		switch key.String() {
		case "+", "up", "k":
			if m.replicas < 20 {
				m.replicas++
			}
		case "-", "down", "j":
			if m.replicas > 1 {
				m.replicas--
			}
		case "enter":
			m.step = stepConfirm
		case "esc":
			m.step = stepPickEnv
		}
	case stepConfirm:
		switch key.String() {
		case "y", "enter":
			m.step = stepDone
			return m, tea.Quit
		case "n", "esc":
			m.aborted = true
			return m, tea.Quit
		}
	}
	return m, nil
}

func (m WizardModel) View() string {
	box := lipgloss.NewStyle().Border(lipgloss.RoundedBorder()).Padding(1, 2)
	var b strings.Builder

	switch m.step {
	case stepPickEnv:
		b.WriteString("Step 1/3: Select Target Environment\n\n")
		for i, e := range m.envs {
			if i == m.envIdx {
				b.WriteString(selectedStyle.Render("> "+e) + "\n")
			} else {
				b.WriteString("  " + e + "\n")
			}
		}
		b.WriteString("\n" + helpFooter.Render("↑/↓ choose • enter next • q quit"))
	case stepPickReplicas:
		b.WriteString("Step 2/3: Choose Replica Count\n\n")
		b.WriteString(fmt.Sprintf("  Replicas: %s\n\n", selectedStyle.Render(fmt.Sprintf("%d", m.replicas))))
		b.WriteString(helpFooter.Render("+/- adjust • enter next • esc back"))
	case stepConfirm:
		b.WriteString("Step 3/3: Confirm Deployment Plan\n\n")
		b.WriteString(fmt.Sprintf("  Environment : %s\n", m.envs[m.envIdx]))
		b.WriteString(fmt.Sprintf("  Replicas    : %d\n\n", m.replicas))
		b.WriteString(helpFooter.Render("y/enter confirm • n/esc cancel"))
	case stepDone:
		b.WriteString(badgeOK.Render("✔ Plan confirmed!"))
	}
	return box.Render(b.String()) + "\n"
}
```

### 14.3 Colored Unified Diff Output for `--dry-run` Plans

DevOps CLIs shine when `--dry-run` prints a clear color-coded diff (`-` red, `+` green) before mutating cloud infrastructure:

```go
package diff

import (
	"fmt"
	"io"

	"github.com/charmbracelet/lipgloss"
)

var (
	addStyle = lipgloss.NewStyle().Foreground(lipgloss.Color("#04B575"))
	delStyle = lipgloss.NewStyle().Foreground(lipgloss.Color("#FF4C4C"))
)

type Change struct {
	Field string
	Old   string
	New   string
}

func RenderPlanDiff(w io.Writer, service string, changes []Change) {
	fmt.Fprintf(w, "Dry-run plan for %s:\n", service)
	for _, c := range changes {
		if c.Old == c.New {
			fmt.Fprintf(w, "  %s: %s (unchanged)\n", c.Field, c.New)
			continue
		}
		fmt.Fprintln(w, delStyle.Render(fmt.Sprintf("- %s: %s", c.Field, c.Old)))
		fmt.Fprintln(w, addStyle.Render(fmt.Sprintf("+ %s: %s", c.Field, c.New)))
	}
}
```

### 14.4 Reading Stdin Pipes (`kubectl`-style `-f -`)

Supporting `-f -` to read manifests from `os.Stdin` makes your CLI composable with Unix pipes (`cat manifest.yaml | cloudctl apply -f -`):

```go
package iohelper

import (
	"io"
	"os"
)

func ReadFileOrStdin(path string) ([]byte, error) {
	if path == "-" {
		return io.ReadAll(io.LimitReader(os.Stdin, 10<<20)) // 10 MB cap
	}
	return os.ReadFile(path)
}
```

### 14.5 Quick-Reference: Debugging `Bubble Tea` Apps

Because `Bubble Tea` owns the terminal (`stdout`), `fmt.Println("debug:", x)` will corrupt the TUI screen! Instead:
1. Call `f, err := tea.LogToFile("debug.log", "debug")` at startup and `defer f.Close()`.
2. Write debug lines with `log.Println(...)` and tail them in a second terminal (`tail -f debug.log` or `Get-Content debug.log -Wait`).

### 14.6 `cloudctl config init` — Generating Default Configs Safely

A great CLI helps new users bootstrap `~/.config/cloudctl/cloudctl.yaml` on first run without overwriting existing files unless `--force` is passed:

```go
package cmd

import (
	"errors"
	"fmt"
	"os"
	"path/filepath"

	"github.com/spf13/cobra"
)

const defaultConfigTemplate = `# cloudctl configuration
env: staging
region: us-east-1
replicas: 2
timeout: 30s
dry_run: false
output: text
`

func newConfigInitCmd() *cobra.Command {
	var force bool

	cmd := &cobra.Command{
		Use:   "init",
		Short: "Create a starter ~/.config/cloudctl/cloudctl.yaml file",
		RunE: func(cmd *cobra.Command, args []string) error {
			home, err := os.UserHomeDir()
			if err != nil {
				return fmt.Errorf("resolve home dir: %w", err)
			}
			dir := filepath.Join(home, ".config", "cloudctl")
			if err := os.MkdirAll(dir, 0o700); err != nil {
				return fmt.Errorf("create config dir: %w", err)
			}

			target := filepath.Join(dir, "cloudctl.yaml")
			if !force {
				if _, err := os.Stat(target); err == nil {
					return fmt.Errorf("config already exists at %s (pass --force to overwrite)", target)
				} else if !errors.Is(err, os.ErrNotExist) {
					return err
				}
			}

			// 0o600 ensures only the current user can read/write potential tokens
			if err := os.WriteFile(target, []byte(defaultConfigTemplate), 0o600); err != nil {
				return fmt.Errorf("write config: %w", err)
			}
			fmt.Fprintf(cmd.OutOrStdout(), "Created %s\n", target)
			return nil
		},
	}

	cmd.Flags().BoolVar(&force, "force", false, "overwrite existing config file")
	return cmd
}
```

### 14.7 Organizing Large CLIs with `GroupID` & Auto-Generating Markdown Docs

When your CLI grows past 10+ subcommands, Cobra's `AddGroup` groups `--help` output into clean categories, and `cobra/doc` generates Markdown & Man pages automatically:

```go
package cmd

import (
	"github.com/spf13/cobra"
	"github.com/spf13/cobra/doc"
)

func configureHelpGroups(root *cobra.Command) {
	root.AddGroup(
		&cobra.Group{ID: "deploy", Title: "Deployment Commands:"},
		&cobra.Group{ID: "inspect", Title: "Observability & Inspection:"},
		&cobra.Group{ID: "admin", Title: "Configuration & Setup:"},
	)
	// Assign GroupID: "deploy" / "inspect" / "admin" on each child command!
}

// GenerateDocs writes Markdown reference pages for every subcommand into ./docs/cli/.
func GenerateDocs(root *cobra.Command, outDir string) error {
	return doc.GenMarkdownTree(root, outDir)
}
```

### 14.8 Sample `cloudctl` CLI & TUI Session Output

```powershell
# 1. Initialize user config
$ cloudctl config init
Created C:\Users\vikki\.config\cloudctl\cloudctl.yaml

# 2. Check live service health as JSON (pipe-friendly!)
$ cloudctl status --env prod --output json
[
  {"name":"api-gateway","env":"prod","region":"us-east-1","replicas":4,"version":"v2.14.0","health":"HEALTHY","latency_ms":12},
  {"name":"order-svc","env":"prod","region":"us-east-1","replicas":6,"version":"v1.9.3","health":"HEALTHY","latency_ms":18}
]

# 3. Run interactive deployment TUI
$ cloudctl deploy order-svc --env prod --replicas 6
  CLOUDCTL DEPLOY :: order-svc (prod / us-east-1)

  ╭──────────────────────────────────────────────────────╮
  │ ✔ Rollout complete!                                  │
  │                                                      │
  │ ████████████████████████████████████████████  100%   │
  │                                                      │
  │   • [1/5] Validating manifest for order-svc          │
  │   • [2/5] Pulling signed container digest            │
  │   • [3/5] Scaling deployment to 6 replicas           │
  │   • [4/5] Waiting for readiness probes (/readyz)     │
  │   • [5/5] Shifting 100% ingress traffic              │
  ╰──────────────────────────────────────────────────────╯
```
