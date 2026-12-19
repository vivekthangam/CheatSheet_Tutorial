| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 12: Polars High-Performance](12_polars_high_performance_dataframes.md) | [➡️ Module 14: Pydantic v2 Validation](14_pydantic_v2_validation_and_settings.md) |
| :--- | :--- | :--- |

# 📈 Module 13: Data Visualization (`matplotlib`, `seaborn`, `plotly`)

## Detailed Plain-English Explanation (Start Here!)

Before comparing these libraries to Java charting tools, here is how Python's three-layer visualization stack works in plain everyday language:

- **Matplotlib (`Figure` / `Axes` OO API)**: The foundational engine that draws static charts (PNG, SVG, PDF). Beginners often call global functions like `plt.plot(...)`, which get confusing in multi-chart layouts. Production code uses the **Object-Oriented (OO) API** (`fig, ax = plt.subplots()`):
  - **`Figure` (`fig`)**: Think of this as the entire blank sheet of paper or window.
  - **`Axes` (`ax`)**: Think of this as an individual chart box drawn on that paper (with its own X-axis, Y-axis, title, and plotted lines). A single `Figure` can hold a grid of multiple `Axes`.
- **Seaborn**: Built on top of Matplotlib, **Seaborn** is a shortcut for statistical charts. Instead of manually grouping data and calculating averages or confidence intervals yourself, you hand Seaborn a Pandas `DataFrame` and tell it which column goes on `x`, `y`, and `hue` (color), and it draws publication-ready distributions, regression lines, or heatmaps in one line.
- **Plotly**: Generates **interactive** browser charts (HTML + JavaScript) where users can hover over points to see tooltips, zoom, pan, and toggle legend items—and for huge datasets (500,000+ points), it can use **WebGL** (your browser's GPU) so charts stay smooth.

> 📖 **Need a refresher on any technical term?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

---

## For Java Developers

> **Target Audience:** Java Engineers familiar with JFreeChart (`ChartFactory`, `XYPlot`), XChart, or JavaFX Charts.
> **Core Shift:** Master the three-tier Python visualization stack: **Matplotlib** (low-level publication-grade OO canvas), **Seaborn** (statistical grammar over tidy DataFrames), and **Plotly** (interactive WebGL/HTML browser dashboards).

---

## 📚 Table of Contents

1. [Matplotlib (`matplotlib`): Object-Oriented `Figure`/`Axes`, Subplots, Heatmaps & 3D](#-1-matplotlib-matplotlib-object-oriented-figureaxes-subplots-heatmaps--3d)
   - [(a) Description & Input/Output (I/O) Signatures](#a-description--inputoutput-io-signatures)
   - [(b) Java Equivalent Comparison](#b-java-equivalent-comparison)
   - [(c) How to Do It WITHOUT Matplotlib (Pure Python SVG) & Why We Need It](#c-how-to-do-it-without-matplotlib-pure-python-svg--why-we-need-it)
   - [(d) How Matplotlib Works Internally (Backend, Artist Hierarchy, Transforms)](#d-how-matplotlib-works-internally-backend-artist-hierarchy-transforms)
   - [(e) Performance Benchmarks & Tradeoffs](#e-performance-benchmarks--tradeoffs)
   - [(f) Heavily Commented Runnable Examples](#f-heavily-commented-runnable-examples)
2. [Seaborn (`seaborn`): Statistical Data Visualization](#-2-seaborn-seaborn-statistical-data-visualization)
   - [(a) Description & Input/Output (I/O) Signatures](#a-description--inputoutput-io-signatures-1)
   - [(b) Java Equivalent Comparison](#b-java-equivalent-comparison-1)
   - [(c) How to Do It WITHOUT Seaborn (Pure Python / Raw Matplotlib) & Why We Need It](#c-how-to-do-it-without-seaborn-pure-python--raw-matplotlib--why-we-need-it)
   - [(d) How Seaborn Works Internally](#d-how-seaborn-works-internally)
   - [(e) Performance Benchmarks & Tradeoffs](#e-performance-benchmarks--tradeoffs-1)
   - [(f) Heavily Commented Runnable Examples](#f-heavily-commented-runnable-examples-1)
3. [Plotly (`plotly`): Interactive Web & HTML Visualizations](#-3-plotly-plotly-interactive-web--html-visualizations)
   - [(a) Description & Input/Output (I/O) Signatures](#a-description--inputoutput-io-signatures-2)
   - [(b) Java Equivalent Comparison](#b-java-equivalent-comparison-2)
   - [(c) How to Do It WITHOUT Plotly (Pure Python HTML/Canvas) & Why We Need It](#c-how-to-do-it-without-plotly-pure-python-htmlcanvas--why-we-need-it)
   - [(d) How Plotly Works Internally (JSON Schema, `plotly.js`, WebGL `Scattergl`)](#d-how-plotly-works-internally-json-schema-plotlyjs-webgl-scattergl)
   - [(e) Performance Benchmarks & Tradeoffs](#e-performance-benchmarks--tradeoffs-2)
   - [(f) Heavily Commented Runnable Examples](#f-heavily-commented-runnable-examples-2)
4. [Final Real-Time Project: Multi-Engine Financial & ML Diagnostic Reporting Suite](#-4-final-real-time-project-multi-engine-financial--ml-diagnostic-reporting-suite)

---

## 📦 Installation

```bash
pip install matplotlib seaborn plotly numpy pandas
# Or using uv:
uv pip install matplotlib seaborn plotly numpy pandas
```

---

## 🎨 1. Matplotlib (`matplotlib`): Object-Oriented `Figure`/`Axes`, Subplots, Heatmaps & 3D

### (a) Description & Input/Output (I/O) Signatures

**Matplotlib** is Python's foundational 2D/3D plotting engine. While beginners often use the stateful `plt.plot(...)` scripting interface, **production engineering code always uses the Object-Oriented (OO) API**: `fig, ax = plt.subplots(...)`.

| API / Method | Primary Input Types | Output Type | Purpose |
| :--- | :--- | :--- | :--- |
| `plt.subplots(nrows, ncols, figsize=...)` | `int, int, tuple[float, float]` | `tuple[Figure, Axes \| ndarray]` | Creates figure canvas & grid of `Axes` |
| `fig.subplot_mosaic(mosaic)` | `list[list[str]] \| str` | `tuple[Figure, dict[str, Axes]]` | Asymmetric named dashboard layouts |
| `ax.plot(x, y, ...)` | `1D array_like, 1D array_like` | `list[Line2D]` | Line / marker plot |
| `ax.scatter(x, y, c=..., s=...)` | `array_like, array_like` | `PathCollection` | Scatter plot with color & size encoding |
| `ax.hist(x, bins=..., density=...)` | `1D array_like, int \| str` | `tuple[n, bins, BarContainer]` | Histogram / empirical density |
| `ax.imshow(X, cmap=...)` | `2D ndarray` | `AxesImage` | Matrix / heatmap / image rendering |
| `fig.add_subplot(..., projection="3d")` | `int, str` | `Axes3D` | 3D surface, wireframe & scatter plots |
| `fig.savefig(path, dpi=300)` | `str \| Path \| IO[bytes]` | `None` | Renders to PNG (Agg), SVG, or PDF |

---

### (b) Java Equivalent Comparison

Matplotlib's Object-Oriented `Figure` -> `Axes` -> `Artist` model maps directly to **JFreeChart** (`JFreeChart` -> `XYPlot` -> `XYItemRenderer`):

| Concept | Java (`JFreeChart` / `XChart`) | Python (`matplotlib` OO API) |
| :--- | :--- | :--- |
| **Top-Level Container** | `JFreeChart chart = new JFreeChart(...)` | `fig = plt.figure(figsize=(10, 6))` |
| **Plot Area** | `XYPlot plot = chart.getXYPlot()` | `ax` (`matplotlib.axes.Axes`) |
| **Data Series** | `XYSeriesCollection` + `XYLineAndShapeRenderer` | `ax.plot(x, y, label=...)` |
| **Axis Formatting** | `NumberAxis.setNumberFormatOverride(...)` | `ax.yaxis.set_major_formatter(FuncFormatter(...))` |
| **Export Image** | `ChartUtils.saveChartAsPNG(file, chart, 800, 600)` | `fig.savefig("out.png", dpi=300)` |

---

### (c) How to Do It WITHOUT Matplotlib (Pure Python SVG) & Why We Need It

You *can* draw a line chart in pure Python by generating raw `<svg>` XML strings:

```python
def pure_python_svg_line_chart(
    xs: list[float], ys: list[float], width: int = 400, height: int = 200
) -> str:
    min_x, max_x = min(xs), max(xs)
    min_y, max_y = min(ys), max(ys)
    pad = 20

    def map_pt(x: float, y: float) -> tuple[float, float]:
        px = pad + (x - min_x) / (max_x - min_x) * (width - 2 * pad)
        py = height - pad - (y - min_y) / (max_y - min_y) * (height - 2 * pad)
        return px, py

    pts = " ".join(f"{px:.1f},{py:.1f}" for px, py in (map_pt(x, y) for x, y in zip(xs, ys)))
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}">'
        f'<polyline fill="none" stroke="#1f77b4" stroke-width="2" points="{pts}"/>'
        f"</svg>"
    )

svg_markup = pure_python_svg_line_chart([0, 1, 2, 3], [10, 25, 18, 35])
print("Raw SVG length:", len(svg_markup))
```

#### Why We Need Matplotlib
1. **Tick Placement & Formatting:** Automatically choosing clean, human-readable axis tick intervals (e.g., `[0, 20, 40, 60]` or `Jan`, `Apr`, `Jul`), logarithmic scales, and date formatters is surprisingly complex to code by hand.
2. **Layout & Typography:** Handling multi-panel `GridSpec` alignment, colorbars, legends, LaTeX math notation (`r"$\sigma^2$"`), and automatically preventing axis labels from overlapping (`layout="constrained"`).
3. **Multi-Backend Output:** One Python codebase exports crisp 300-DPI PNG images (via the C++ **Agg** rasterizer), scalable vector **PDF/SVG** files for reports, or interactive **Qt/Tk** desktop windows.

---

### (d) How Matplotlib Works Internally (Backend, Artist Hierarchy, Transforms)

Matplotlib is cleanly divided into **three architectural layers**:
1. **Backend Layer**: Handles actual drawing onto pixels or vector streams (`Agg` for C++ raster PNGs, `PDF`/`SVG` for vector output, `QtAgg`/`TkAgg` for desktop GUIs). In headless servers/CI, always set `matplotlib.use("Agg")` before importing `pyplot` (or rely on non-interactive `Agg` when saving files).
2. **Artist Layer (Object Hierarchy)**: Everything visible is an `Artist`:
   - `Figure` (top-level canvas, owns `Axes` and `Text` titles)
   - `Axes` (the actual plot area with `XAxis`, `YAxis`, `Spines`, and data artists)
   - Data Artists: `Line2D`, `PathCollection` (scatter), `Rectangle` (bars), `AxesImage` (heatmaps).
3. **Transforms Pipeline**: Maps coordinates across 4 spaces:
   - `ax.transData` (your data units, e.g., `$150.00` on `2026-01-05`)
   - `ax.transAxes` (`(0, 0)` bottom-left to `(1, 1)` top-right of the plot box)
   - `fig.transFigure` (`(0, 0)` to `(1, 1)` of the entire figure)
   - Display pixels.

---

### (e) Performance Benchmarks & Tradeoffs

- **Vector SVG/PDF with > 50,000 points**: Writing 100k `<circle>` elements into an SVG makes the file huge (> 10 MB) and freezes browsers. **Fix:** Pass `rasterized=True` to `ax.scatter(..., rasterized=True)` so only the scatter layer is rasterized inside the vector PDF/SVG while axes & text stay crisp vectors!
- **Thousands of separate `ax.plot()` calls**: Slow because each creates a separate `Line2D` artist. **Fix:** Use `matplotlib.collections.LineCollection` or `PolyCollection` to draw 10,000 segments in one C++ call.

---

### (f) Heavily Commented Runnable Examples

#### Example 1: OO API (`Figure`/`Axes`), Custom Formatters, Annotations & `subplot_mosaic`

```python
import tempfile
from pathlib import Path
import numpy as np
import matplotlib
matplotlib.use("Agg")  # Headless backend for scripts/servers
import matplotlib.pyplot as plt
from matplotlib.ticker import FuncFormatter

rng = np.random.default_rng(42)
days = np.arange(1, 61)
revenue = 50_000 + np.cumsum(rng.normal(800, 2500, size=60))

# Asymmetric dashboard layout using subplot_mosaic
fig, axes = plt.subplot_mosaic(
    [["trend", "trend"], ["hist", "scatter"]],
    figsize=(11, 7),
    layout="constrained",
)

# Panel 1: Trend Line with Dollar Formatter & Peak Annotation
ax_tr = axes["trend"]
ax_tr.plot(days, revenue, color="#2563eb", linewidth=2.2, label="Daily Cumulative Revenue")
ax_tr.fill_between(days, revenue.min(), revenue, color="#2563eb", alpha=0.10)
ax_tr.yaxis.set_major_formatter(FuncFormatter(lambda val, _: f"${val/1000:,.0f}k"))
ax_tr.set_title("60-Day Revenue Trajectory", fontweight="bold")
ax_tr.set_xlabel("Day")
ax_tr.grid(True, linestyle="--", alpha=0.4)
ax_tr.spines[["top", "right"]].set_visible(False)

peak_idx = int(np.argmax(revenue))
ax_tr.annotate(
    f"Peak: ${revenue[peak_idx]:,.0f}",
    xy=(days[peak_idx], revenue[peak_idx]),
    xytext=(days[peak_idx] - 12, revenue[peak_idx] * 0.92),
    arrowprops={"arrowstyle": "->", "color": "#dc2626"},
    fontweight="bold",
)
ax_tr.legend(loc="upper left")

# Panel 2: Histogram of Daily Changes
daily_diff = np.diff(revenue)
axes["hist"].hist(daily_diff, bins=15, color="#10b981", edgecolor="white", alpha=0.85)
axes["hist"].axvline(daily_diff.mean(), color="#111827", linestyle="--", label="Mean")
axes["hist"].set_title("Daily Delta Distribution")
axes["hist"].legend()

# Panel 3: Scatter with Colorbar
x_scat = rng.normal(0, 1, 150)
y_scat = 1.5 * x_scat + rng.normal(0, 0.8, 150)
sc = axes["scatter"].scatter(x_scat, y_scat, c=y_scat, cmap="viridis", s=35, alpha=0.8)
fig.colorbar(sc, ax=axes["scatter"], label="Y Value")
axes["scatter"].set_title("Feature Correlation")

with tempfile.TemporaryDirectory() as tmp:
    out_file = Path(tmp) / "dashboard.png"
    fig.savefig(out_file, dpi=150)
    print(f"Saved Matplotlib mosaic to {out_file.name} ({out_file.stat().st_size // 1024} KB)")
plt.close(fig)
```

#### Example 2: Annotated Heatmap & 3D Surface Plot

```python
import tempfile
from pathlib import Path
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

# 1. Annotated Confusion / Correlation Matrix Heatmap
matrix = np.array([
    [1.00, 0.72, -0.35],
    [0.72, 1.00, -0.18],
    [-0.35, -0.18, 1.00],
])
labels = ["Latency", "CPU%", "CacheHit"]

fig = plt.figure(figsize=(11, 4.5), layout="constrained")
ax1 = fig.add_subplot(1, 2, 1)
im = ax1.imshow(matrix, cmap="coolwarm", vmin=-1.0, vmax=1.0)
ax1.set_xticks(range(3), labels=labels)
ax1.set_yticks(range(3), labels=labels)
for i in range(3):
    for j in range(3):
        ax1.text(j, i, f"{matrix[i, j]:.2f}", ha="center", va="center", color="black", fontweight="bold")
fig.colorbar(im, ax=ax1, shrink=0.8)
ax1.set_title("System Metric Correlation")

# 2. 3D Surface Plot (Loss Landscape / Volatility Surface)
ax2 = fig.add_subplot(1, 2, 2, projection="3d")
X = np.linspace(-3, 3, 60)
Y = np.linspace(-3, 3, 60)
XX, YY = np.meshgrid(X, Y)
ZZ = np.sin(np.sqrt(XX ** 2 + YY ** 2))

surf = ax2.plot_surface(XX, YY, ZZ, cmap="plasma", edgecolor="none", alpha=0.9)
ax2.view_init(elev=30, azim=45)
ax2.set_title("3D Objective Surface")
fig.colorbar(surf, ax=ax2, shrink=0.6)

with tempfile.TemporaryDirectory() as tmp:
    out = Path(tmp) / "heatmap_3d.png"
    fig.savefig(out, dpi=150)
    print(f"Saved heatmap + 3D surface ({out.stat().st_size // 1024} KB)")
plt.close(fig)
```

---
## 📊 2. Seaborn (`seaborn`): Statistical Data Visualization

### (a) Description & Input/Output (I/O) Signatures

**Seaborn** is a high-level statistical visualization library built **on top of Matplotlib**. It accepts **tidy (long-form) Pandas/Polars DataFrames** and maps columns directly to visual semantics (`x`, `y`, `hue`, `style`, `size`, `col`, `row`), automatically computing **KDEs, bootstrap confidence intervals, and linear regressions**.

| API / Function | Scope | Primary Inputs | Output Type |
| :--- | :--- | :--- | :--- |
| `sns.histplot(data, x, hue=...)` | Axes-level | `DataFrame, str, ...` | `matplotlib.axes.Axes` |
| `sns.boxplot` / `sns.violinplot` | Axes-level | `DataFrame, x, y, hue` | `matplotlib.axes.Axes` |
| `sns.lineplot(data, x, y, hue=...)` | Axes-level | `DataFrame, str, str` | `Axes` (with 95% bootstrap CI band!) |
| `sns.heatmap(corr_df, annot=True, mask=...)` | Axes-level | `2D DataFrame / ndarray` | `matplotlib.axes.Axes` |
| `sns.displot` / `sns.catplot` / `sns.relplot` | **Figure-level** | `DataFrame, col=..., row=...` | `sns.FacetGrid` |
| `sns.pairplot(df, hue=...)` | **Figure-level** | `DataFrame` | `sns.PairGrid` |

> **Crucial Rule:** **Axes-level** functions (`histplot`, `boxplot`, `heatmap`) accept `ax=ax` and compose inside Matplotlib `subplots()`. **Figure-level** functions (`displot`, `relplot`, `catplot`, `pairplot`) create and own their own `FacetGrid` figure — do NOT pass `ax=` to them!

---

### (b) Java Equivalent Comparison

Java's **JFreeChart** (`StatisticalBarRenderer`, `BoxAndWhiskerRenderer`) requires manual calculation of quartiles, whiskers, KDE curves, and confidence intervals before constructing a `DefaultStatisticalCategoryDataset`. Seaborn computes all statistical estimators automatically from a `DataFrame` in 1 line.

---

### (c) How to Do It WITHOUT Seaborn (Pure Python / Raw Matplotlib) & Why We Need It

To draw a grouped bar/line plot with 95% bootstrap confidence intervals in raw Matplotlib without Seaborn, you must manually group the data, run 1,000 bootstrap resamples per group, compute percentiles, and call `ax.plot` + `ax.fill_between`:

```python
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

# Without Seaborn: manual group + 1000-sample bootstrap CI in pure NumPy + Matplotlib
rng = np.random.default_rng(1)
x_vals = np.array([1, 2, 3, 4])
fig, ax = plt.subplots()
for group_name, shift in [("Control", 0.0), ("Treatment", 1.5)]:
    means, lows, highs = [], [], []
    for x in x_vals:
        samples = rng.normal(loc=x + shift, scale=1.2, size=40)
        boot = rng.choice(samples, size=(1000, len(samples)), replace=True).mean(axis=1)
        means.append(samples.mean())
        lows.append(np.percentile(boot, 2.5))
        highs.append(np.percentile(boot, 97.5))
    ax.plot(x_vals, means, label=group_name)
    ax.fill_between(x_vals, lows, highs, alpha=0.2)
ax.legend()
plt.close(fig)
```

#### Why We Need Seaborn
Seaborn eliminates hundreds of lines of statistical boilerplate (`hue`, `col`/`row` faceting, automatic colorblind-safe palettes, KDE bandwidth selection via `scipy`, and bootstrap CIs) while remaining 100% customizable via the underlying Matplotlib `Figure`/`Axes`.

---

### (d) How Seaborn Works Internally

1. **Semantic Mapping**: Parses `data=df` and maps column names (`x`, `y`, `hue`, `style`, `size`) to internal long-form vectors.
2. **Statistical Estimation**: Runs estimators (`mean`, `median`, `bootstrap` CI, `scipy.stats.gaussian_kde`, or OLS regression) before drawing.
3. **Matplotlib Delegation**: Emits standard Matplotlib `Line2D`, `PolyCollection`, and `PathCollection` artists onto `ax` (or builds a `FacetGrid` of `Axes`).

---

### (e) Performance Benchmarks & Tradeoffs

- **Bootstrap CI Bottleneck**: On `N > 100,000` rows, `sns.lineplot(..., n_boot=1000)` can take several seconds computing 1,000 resamples per x-tick. **Fix:** Pass `errorbar="sd"` or `errorbar=None` for large datasets.
- **`pairplot` $O(K^2)$ scaling**: Avoid `sns.pairplot` on > 8 columns; select key features first.

---

### (f) Heavily Commented Runnable Examples

```python
import tempfile
from pathlib import Path
import numpy as np
import pandas as pd
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import seaborn as sns

sns.set_theme(style="whitegrid", palette="deep")
rng = np.random.default_rng(7)

# Tidy long-form DataFrame
df = pd.DataFrame({
    "latency_ms": np.concatenate([
        rng.gamma(shape=3.0, scale=10.0, size=200),
        rng.gamma(shape=2.2, scale=8.0, size=200),
    ]),
    "throughput_rps": np.concatenate([
        rng.normal(450, 50, size=200),
        rng.normal(620, 60, size=200),
    ]),
    "engine": ["Legacy_JVM"] * 200 + ["Rust_Native"] * 200,
    "region": rng.choice(["US", "EU"], size=400),
})

# Combine Seaborn Axes-level plots inside a Matplotlib Figure
fig, axes = plt.subplots(1, 3, figsize=(15, 4.5), layout="constrained")

# 1. Histogram + KDE overlay
sns.histplot(data=df, x="latency_ms", hue="engine", kde=True, stat="density", common_norm=False, ax=axes[0])
axes[0].set_title("Latency Distribution (KDE)")

# 2. Split Violin + Boxplot
sns.violinplot(data=df, x="region", y="latency_ms", hue="engine", split=True, inner="quart", ax=axes[1])
axes[1].set_title("Latency by Region & Engine")

# 3. Masked Correlation Heatmap
corr = df[["latency_ms", "throughput_rps"]].corr()
mask = np.triu(np.ones_like(corr, dtype=bool), k=1)
sns.heatmap(corr, mask=mask, annot=True, fmt=".2f", cmap="RdBu_r", vmin=-1, vmax=1, ax=axes[2])
axes[2].set_title("Metric Correlation")

with tempfile.TemporaryDirectory() as tmp:
    out = Path(tmp) / "seaborn_stats.png"
    fig.savefig(out, dpi=150)
    print(f"Saved Seaborn statistical panel ({out.stat().st_size // 1024} KB)")
plt.close(fig)
```

---

## 🌐 3. Plotly (`plotly`): Interactive Web & HTML Visualizations

### (a) Description & Input/Output (I/O) Signatures

**Plotly** generates **interactive, browser-rendered charts** (hover tooltips, zoom, pan, range sliders, PNG export) that serialize cleanly to standalone `.html` files or JSON payloads for FastAPI/React/Dash apps. It offers two APIs:
- `plotly.express` (`px`): High-level 1-liner API (like Seaborn for interactive charts).
- `plotly.graph_objects` (`go`): Low-level OO builder for multi-axis dashboards, candlesticks, and WebGL (`Scattergl`).

| API / Method | Primary Input Types | Output Type | Purpose |
| :--- | :--- | :--- | :--- |
| `px.scatter(df, x, y, color, hover_data)` | `DataFrame \| Polars DF` | `go.Figure` | Interactive scatter with rich hover tooltips |
| `go.Figure(data=[go.Candlestick(...)])` | `list[Trace]` | `go.Figure` | Financial OHLC / custom trace composition |
| `plotly.subplots.make_subplots(...)` | `rows, cols, specs` | `go.Figure` | Multi-panel interactive dashboards |
| `fig.write_html(path, include_plotlyjs="cdn")` | `str \| Path` | `None` | Standalone interactive HTML report |
| `fig.to_html(full_html=False)` | `bool` | `str` | HTML `<div>` snippet for FastAPI/Jinja2 |

---

### (b) Java Equivalent Comparison

In Java, interactive web charts typically require a Spring Boot controller returning JSON to a frontend **Chart.js / D3.js / ECharts** component. Plotly lets Python backend/data engineers build and export the entire interactive `plotly.js` visualization directly in Python without writing JavaScript.

---

### (c) How to Do It WITHOUT Plotly (Pure Python HTML/Canvas) & Why We Need It

Without Plotly, generating an interactive chart with hover tooltips requires manually templating HTML + `<svg>` + vanilla JavaScript event listeners:

```python
# Pure Python interactive HTML without Plotly (manual JS + SVG)
html = """<!DOCTYPE html>
<html><body>
<svg width="300" height="150" style="border:1px solid #ccc">
  <circle cx="60" cy="90" r="6" fill="blue" onmouseenter="alert('Point (1, 20)')"/>
  <circle cx="180" cy="40" r="6" fill="blue" onmouseenter="alert('Point (2, 80)')"/>
</svg>
</body></html>"""
```

#### Why We Need Plotly
Hand-coding pan/zoom, responsive resizing, logarithmic axes, 3D WebGL rotation, and synchronized cross-subplot hover tooltips in raw JS takes weeks. Plotly compiles a declarative Python `Figure` dictionary into `plotly.js` (D3 + WebGL) in milliseconds.

---

### (d) How Plotly Works Internally (JSON Schema, `plotly.js`, WebGL `Scattergl`)

1. **Declarative JSON Tree**: A `go.Figure` is fundamentally a validated Python dict with two keys: `data` (list of traces) and `layout` (axes, titles, templates).
2. **`plotly.js` Rendering**: When opened in a browser, `plotly.js` renders standard traces as SVG DOM nodes, and **`Scattergl` / `Heatmapgl` / `Surface`** traces using **WebGL (GPU shaders)** via `stack.gl`.

---

### (e) Performance Benchmarks & Tradeoffs

- **`go.Scatter` (SVG) vs `go.Scattergl` (WebGL)**: SVG DOM slows down above ~5,000–10,000 points. Switching to `go.Scattergl` renders **500,000+ points at 60 FPS** in the browser.
- **HTML File Size**: `include_plotlyjs=True` embeds ~3.5 MB of JS into every HTML file (works 100% offline). `include_plotlyjs="cdn"` produces a tiny **~15 KB** HTML file (requires internet).

---

### (f) Heavily Commented Runnable Examples

```python
import tempfile
from pathlib import Path
import numpy as np
import pandas as pd
import plotly.express as px
import plotly.graph_objects as go
from plotly.subplots import make_subplots

rng = np.random.default_rng(12)

# 1. Plotly Express: Interactive Scatter with Hover Metadata
df = pd.DataFrame({
    "cpu_pct": rng.uniform(10, 95, 200),
    "latency_ms": rng.uniform(15, 250, 200),
    "service": rng.choice(["auth", "billing", "search"], 200),
    "pod_id": [f"pod-{i:03d}" for i in range(200)],
})
fig_px = px.scatter(
    df,
    x="cpu_pct",
    y="latency_ms",
    color="service",
    hover_data=["pod_id"],
    title="Microservice CPU vs Latency (Interactive)",
    template="plotly_white",
)

# 2. Plotly Graph Objects: High-Density WebGL Scattergl (100,000 points!)
n_big = 100_000
fig_gl = go.Figure(
    data=go.Scattergl(
        x=rng.normal(0, 1, n_big),
        y=rng.normal(0, 1, n_big),
        mode="markers",
        marker={"size": 3, "opacity": 0.4, "color": "#2563eb"},
        name="100k WebGL Points",
    )
)
fig_gl.update_layout(title="100,000-Point WebGL Scattergl", template="plotly_white")

with tempfile.TemporaryDirectory() as tmp:
    out_html = Path(tmp) / "interactive_report.html"
    fig_px.write_html(out_html, include_plotlyjs="cdn")
    print(f"Saved Plotly CDN HTML ({out_html.stat().st_size / 1024:.1f} KB)")
```

---
---

## 🛠️ 3.5 Advanced Visualization Patterns, Custom Themes & Production Pitfalls

### 1. Matplotlib Dual Y-Axes (`twinx`), Custom `rcParams` Context & `FuncAnimation`
In observability and finance, you often overlay two metrics with different scales (e.g., **Request Throughput (RPS)** vs **P99 Latency (ms)**) and apply temporary publication themes using `plt.rc_context(...)` without mutating global state:

```python
import tempfile
from pathlib import Path
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.animation import FuncAnimation

hours = np.arange(0, 24)
rps = 400 + 350 * np.sin((hours - 6) * np.pi / 12) ** 2
p99_ms = 25 + 0.08 * rps + np.random.default_rng(3).normal(0, 4, size=24)

# Temporary theme via rc_context (does not leak to other charts!)
with plt.rc_context({"axes.spines.top": False, "font.size": 10}):
    fig, ax1 = plt.subplots(figsize=(9, 4.2), layout="constrained")
    ax1.bar(hours, rps, color="#93c5fd", alpha=0.7, label="Throughput (RPS)")
    ax1.set_xlabel("Hour of Day (UTC)")
    ax1.set_ylabel("Requests / sec", color="#1d4ed8")
    ax1.tick_params(axis="y", labelcolor="#1d4ed8")

    # Secondary Y-axis sharing the same X-axis
    ax2 = ax1.twinx()
    ax2.plot(hours, p99_ms, color="#dc2626", marker="o", lw=2, label="P99 Latency (ms)")
    ax2.set_ylabel("P99 Latency (ms)", color="#dc2626")
    ax2.tick_params(axis="y", labelcolor="#dc2626")

    ax1.set_title("Service Load vs Tail Latency (Dual Y-Axis)")
    with tempfile.TemporaryDirectory() as tmp:
        out = Path(tmp) / "dual_axis.png"
        fig.savefig(out, dpi=150)
        print(f"Saved dual-axis chart ({out.stat().st_size // 1024} KB)")
    plt.close(fig)

# Lightweight FuncAnimation pattern (e.g., training loss convergence GIF/MP4)
fig_anim, ax_anim = plt.subplots(figsize=(5, 3))
x_anim = np.linspace(0, 2 * np.pi, 100)
(line,) = ax_anim.plot(x_anim, np.sin(x_anim))

def update_frame(frame: int):
    line.set_ydata(np.sin(x_anim + frame * 0.2))
    return (line,)

anim = FuncAnimation(fig_anim, update_frame, frames=10, interval=50, blit=True)
plt.close(fig_anim)
```

### 2. Seaborn `FacetGrid` & Modern `seaborn.objects` Declarative API
When comparing distributions across multiple categories (`col="region"`, `row="tier"`), `sns.relplot` / `sns.catplot` build `FacetGrid`s automatically. Seaborn also offers `seaborn.objects` (a modern Grammar-of-Graphics API inspired by R's `ggplot2`):

```python
import tempfile
from pathlib import Path
import numpy as np
import pandas as pd
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import seaborn as sns
import seaborn.objects as so

rng = np.random.default_rng(42)
df = pd.DataFrame({
    "batch_size": np.tile([16, 32, 64, 128], 30),
    "throughput": rng.normal(500, 40, 120) + np.tile([0, 120, 210, 260], 30),
    "precision": rng.choice(["FP32", "FP16"], size=120),
    "gpu": rng.choice(["A100", "L4"], size=120),
})

# 1. Figure-level FacetGrid via catplot
g = sns.catplot(
    data=df,
    x="batch_size",
    y="throughput",
    hue="precision",
    col="gpu",
    kind="point",
    errorbar="sd",
    height=4,
    aspect=1.1,
)
g.set_axis_labels("Batch Size", "Samples / sec")

# 2. Modern seaborn.objects (Grammar of Graphics)
plot_obj = (
    so.Plot(df, x="batch_size", y="throughput", color="precision")
    .facet(col="gpu")
    .add(so.Dots(alpha=0.5))
    .add(so.Line(), so.Agg("mean"))
    .label(title="Declarative seaborn.objects Benchmark")
)
with tempfile.TemporaryDirectory() as tmp:
    g.savefig(Path(tmp) / "facet.png", dpi=150)
    plot_obj.save(Path(tmp) / "so_plot.png", dpi=150)
    print("Saved FacetGrid and seaborn.objects plots successfully.")
plt.close("all")
```

### 3. Plotly Hierarchical Charts (`Treemap` / `Sunburst`) & FastAPI HTML Embedding
In web backends (Spring Boot / FastAPI), you can return an interactive Plotly chart directly as an `HTMLResponse` using `fig.to_html(full_html=True, include_plotlyjs="cdn")`:

```python
import pandas as pd
import plotly.express as px

cloud_spend = pd.DataFrame({
    "team": ["ML", "ML", "Data", "Data", "Web"],
    "service": ["GPU_Train", "VectorDB", "Spark", "S3", "API_Pods"],
    "cost_usd": [18_500, 4_200, 9_800, 3_100, 6_400],
})

fig_tree = px.treemap(
    cloud_spend,
    path=[px.Constant("Total Cloud Spend"), "team", "service"],
    values="cost_usd",
    color="cost_usd",
    color_continuous_scale="Blues",
    title="Monthly Cloud Cost Breakdown (Interactive Treemap)",
)

# Ready to return from a FastAPI endpoint: return HTMLResponse(content=html_str)
html_str = fig_tree.to_html(full_html=True, include_plotlyjs="cdn")
print("Generated FastAPI-ready Plotly HTML length:", len(html_str))
```

### 4. Custom Colormaps (`ListedColormap`/`BoundaryNorm`), Grouped Bars & Radar/Polar Charts
When visualizing discrete SLA tiers (`OK`, `WARN`, `CRITICAL`) or multi-dimensional model metrics, Matplotlib's `BoundaryNorm` and `polar` projection give you exact visual control:

```python
import tempfile
from pathlib import Path
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import BoundaryNorm, ListedColormap

fig = plt.figure(figsize=(11, 4.5), layout="constrained")

# 1. Discrete SLA Heatmap using ListedColormap + BoundaryNorm
ax1 = fig.add_subplot(1, 2, 1)
latency_grid = np.array([[12, 45, 110], [8, 72, 230], [15, 30, 85]])
cmap = ListedColormap(["#10b981", "#f59e0b", "#ef4444"])  # Green, Amber, Red
norm = BoundaryNorm([0, 50, 100, 500], cmap.N)
im = ax1.imshow(latency_grid, cmap=cmap, norm=norm)
ax1.set_title("Discrete SLA Latency Heatmap (ms)")
cbar = fig.colorbar(im, ax=ax1, ticks=[25, 75, 300])
cbar.ax.set_yticklabels(["OK (<50)", "WARN (50-100)", "CRIT (>100)"])

# 2. Polar / Radar Chart for Model Comparison
ax2 = fig.add_subplot(1, 2, 2, projection="polar")
metrics = ["Accuracy", "Precision", "Recall", "F1", "Speed"]
angles = np.linspace(0, 2 * np.pi, len(metrics), endpoint=False).tolist()
angles += angles[:1]  # Close the polygon

xgb_scores = [0.91, 0.89, 0.93, 0.91, 0.88] + [0.91]
nn_scores = [0.94, 0.92, 0.90, 0.91, 0.65] + [0.94]

ax2.plot(angles, xgb_scores, "o-", lw=2, label="XGBoost", color="#2563eb")
ax2.fill(angles, xgb_scores, alpha=0.15, color="#2563eb")
ax2.plot(angles, nn_scores, "s-", lw=2, label="Neural Net", color="#dc2626")
ax2.fill(angles, nn_scores, alpha=0.15, color="#dc2626")
ax2.set_xticks(angles[:-1], metrics)
ax2.set_ylim(0.5, 1.0)
ax2.set_title("Model Tradeoff Radar", pad=15)
ax2.legend(loc="upper right", bbox_to_anchor=(1.3, 1.1))

with tempfile.TemporaryDirectory() as tmp:
    out = Path(tmp) / "discrete_radar.png"
    fig.savefig(out, dpi=150)
    print(f"Saved discrete heatmap + radar chart ({out.stat().st_size // 1024} KB)")
plt.close(fig)
```

### 5. Complete Java (`JFreeChart` / `XChart`) $\to$ Python Visualization Reference

| Capability | Java (`JFreeChart` / `XChart`) | Python (`matplotlib` / `seaborn` / `plotly`) |
| :--- | :--- | :--- |
| **Line / Scatter Plot** | `ChartFactory.createXYLineChart(...)` | `ax.plot(x, y)` / `ax.scatter(x, y)` |
| **Histogram** | `ChartFactory.createHistogram(...)` | `ax.hist(x, bins=30)` or `sns.histplot(df, x="col")` |
| **Box / Violin Plot** | `BoxAndWhiskerRenderer` | `sns.boxplot(df, x=..., y=...)` / `sns.violinplot(...)` |
| **Correlation Heatmap** | Custom `XYBlockRenderer` + `PaintScale` | `sns.heatmap(df.corr(), annot=True, cmap="RdBu_r")` |
| **3D Surface** | External Jzy3d / JavaFX 3D | `ax = fig.add_subplot(projection="3d"); ax.plot_surface(...)` |
| **Interactive Web HTML** | Spring Boot JSON + Chart.js/D3.js | `fig = px.scatter(...); fig.write_html("out.html")` |
| **Save PNG / SVG** | `ChartUtils.saveChartAsPNG(...)` | `fig.savefig("out.png", dpi=300)` / `"out.svg"` |

### 6. Top 10 Visualization Production Pitfalls

| # | Pitfall | Why It Happens | Production Fix |
| :--- | :--- | :--- | :--- |
| 1 | **Memory Leak in Loops/APIs** | Matplotlib caches every `Figure` in global state until closed | Always call `plt.close(fig)` after `fig.savefig(...)` |
| 2 | **GUI Backend Crash in Docker/CI** | Default `TkAgg`/`QtAgg` fails when no X11/display exists | Call `matplotlib.use("Agg")` before importing `pyplot` |
| 3 | **Passing `ax=` to `sns.displot`/`pairplot`** | Figure-level Seaborn functions own their own `FacetGrid` | Use `sns.histplot(..., ax=ax)` for subplot composition |
| 4 | **Clipped Titles & Overlapping Labels** | Fixed figure margins clip long tick labels | Pass `layout="constrained"` to `plt.subplots()` |
| 5 | **50 MB SVG Files on Large Scatters** | 100k SVG `<circle>` elements freeze browsers | Pass `rasterized=True` in Matplotlib or use `go.Scattergl` in Plotly |
| 6 | **Rainbow (`jet`) Colormaps** | Non-uniform perceptual brightness & fails colorblindness | Use `viridis`, `cividis`, `plasma`, or `RdBu_r` (diverging) |
| 7 | **Mixing `plt.plot` & OO `ax.plot`** | Stateful `pyplot` mutates whichever axis was active last | Always use `fig, ax = plt.subplots()` and methods on `ax` |
| 8 | **3.5 MB Plotly HTML Bloat** | `include_plotlyjs=True` embeds full JS bundle per chart | Use `include_plotlyjs="cdn"` (unless strict air-gapped offline) |
| 9 | **Slow `sns.lineplot` on 100k Rows** | Default 1,000-sample bootstrap CI runs slowly on huge data | Pass `errorbar="sd"` or `errorbar=None` |
| 10 | **Truncated Y-Axis on Bar Charts** | Non-zero baseline exaggerates tiny bar differences | Keep bar charts starting at `0`; use line/dot plots for narrow ranges |

---

## 🚀 4. Final Real-Time Project: Multi-Engine Financial & ML Diagnostic Reporting Suite

### Project Overview & Architecture
In quantitative research and ML engineering, teams generate **both** static publication-ready artifacts (PNG/PDF for Slack/emails/LaTeX papers) **and** interactive HTML dashboards (for deep-dive exploratory inspection). This project builds a unified reporting suite that:
1. **Generates Synthetic Market OHLC + Strategy Residual Data** (180 trading days across 3 market regimes: `Bull`, `Sideways`, `Volatile`).
2. **Matplotlib Engine**: Renders a 4-panel `subplot_mosaic` Strategy Tearsheet (Cumulative Equity Curve + Drawdown Shading, Return Histogram, Rolling Sharpe, and a 3D Volatility Smile Surface) saved to `tearsheet_matplotlib.png`.
3. **Seaborn Engine**: Renders a statistical regime diagnostic report (Violin/Box distribution by regime + Regression Residual Plot + Correlation Heatmap) saved to `regime_stats_seaborn.png`.
4. **Plotly Engine**: Renders an interactive 2-row HTML dashboard (OHLC Candlestick + Volume + 20-Day SMA + Drawdown Area) with range-selector buttons (`1M`, `3M`, `All`) saved to `interactive_dashboard_plotly.html`.

```mermaid
flowchart LR
    classDef src fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef eng fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef out fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    SRC["Synthetic OHLC + Strategy Returns (180 Days)"]:::src --> M["Matplotlib OO (subplot_mosaic + 3D Surface)"]:::eng --> MO["tearsheet_matplotlib.png"]:::out
    SRC --> S["Seaborn (Violin + Regplot + Heatmap)"]:::eng --> SO["regime_stats_seaborn.png"]:::out
    SRC --> P["Plotly (Candlestick + Range Slider + HTML)"]:::eng --> PO["interactive_dashboard_plotly.html"]:::out
```

### Complete Runnable Implementation

```python
"""
Multi-Engine Financial & ML Diagnostic Reporting Suite
------------------------------------------------------
Generates:
  1. tearsheet_matplotlib.png (OO subplot_mosaic + 3D implied vol surface)
  2. regime_stats_seaborn.png (Statistical violin, regplot, correlation heatmap)
  3. interactive_dashboard_plotly.html (Candlestick + SMA + Drawdown + Range buttons)
"""

from __future__ import annotations

import tempfile
from pathlib import Path
import numpy as np
import pandas as pd
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.ticker import FuncFormatter
import seaborn as sns
import plotly.graph_objects as go
from plotly.subplots import make_subplots


def generate_strategy_dataset(n_days: int = 180, seed: int = 2026) -> pd.DataFrame:
    """Simulate realistic OHLC prices, strategy returns, benchmark returns & market regimes."""
    rng = np.random.default_rng(seed)
    dates = pd.bdate_range("2026-01-02", periods=n_days)

    regimes = np.array(["Bull"] * 70 + ["Volatile"] * 50 + ["Sideways"] * (n_days - 120))
    daily_mu = np.where(regimes == "Bull", 0.0012, np.where(regimes == "Volatile", -0.0004, 0.0002))
    daily_sig = np.where(regimes == "Bull", 0.009, np.where(regimes == "Volatile", 0.022, 0.008))

    bench_ret = rng.normal(daily_mu, daily_sig)
    # Strategy has positive alpha + lower beta in volatile regimes
    strat_ret = 0.65 * bench_ret + rng.normal(0.0006, 0.006, size=n_days)

    close = 100.0 * np.exp(np.cumsum(bench_ret))
    open_p = np.roll(close, 1)
    open_p[0] = 100.0
    spread = np.abs(rng.normal(0.8, 0.4, size=n_days))
    high = np.maximum(open_p, close) + spread
    low = np.minimum(open_p, close) - spread
    volume = rng.integers(1_200_000, 4_500_000, size=n_days)

    df = pd.DataFrame({
        "date": dates,
        "regime": regimes,
        "open": open_p.round(2),
        "high": high.round(2),
        "low": low.round(2),
        "close": close.round(2),
        "volume": volume,
        "bench_ret": bench_ret,
        "strat_ret": strat_ret,
    })
    df["strat_equity"] = 100_000.0 * (1.0 + df["strat_ret"]).cumprod()
    df["bench_equity"] = 100_000.0 * (1.0 + df["bench_ret"]).cumprod()
    df["peak_equity"] = df["strat_equity"].cummax()
    df["drawdown_pct"] = (df["strat_equity"] / df["peak_equity"] - 1.0) * 100.0
    df["sma_20"] = df["close"].rolling(20).mean()
    return df


def render_matplotlib_tearsheet(df: pd.DataFrame, out_path: Path) -> None:
    """Build a 4-panel Matplotlib OO tearsheet including a 3D volatility surface."""
    fig = plt.figure(figsize=(14, 9), layout="constrained")
    gs = fig.add_gridspec(2, 2)

    # Panel 1: Equity Curve vs Benchmark
    ax_eq = fig.add_subplot(gs[0, 0])
    ax_eq.plot(df["date"], df["strat_equity"], color="#2563eb", lw=2.2, label="Alpha Strategy")
    ax_eq.plot(df["date"], df["bench_equity"], color="#6b7280", lw=1.5, ls="--", label="Benchmark")
    ax_eq.yaxis.set_major_formatter(FuncFormatter(lambda x, _: f"${x/1000:,.0f}k"))
    ax_eq.set_title("Cumulative Equity ($100k Initial)", fontweight="bold")
    ax_eq.legend(loc="upper left")
    ax_eq.grid(True, alpha=0.3)
    ax_eq.spines[["top", "right"]].set_visible(False)

    # Panel 2: Underwater Drawdown Curve
    ax_dd = fig.add_subplot(gs[0, 1])
    ax_dd.fill_between(df["date"], df["drawdown_pct"], 0, color="#ef4444", alpha=0.35)
    ax_dd.plot(df["date"], df["drawdown_pct"], color="#b91c1c", lw=1.2)
    ax_dd.set_title("Strategy Drawdown (%)", fontweight="bold")
    ax_dd.set_ylabel("Drawdown %")
    ax_dd.grid(True, alpha=0.3)
    ax_dd.spines[["top", "right"]].set_visible(False)

    # Panel 3: Return Distribution Histogram
    ax_hist = fig.add_subplot(gs[1, 0])
    ax_hist.hist(df["strat_ret"] * 100, bins=25, color="#10b981", edgecolor="white", alpha=0.85)
    ax_hist.axvline(df["strat_ret"].mean() * 100, color="#111827", ls="--", label="Mean Daily Return")
    ax_hist.set_title("Daily Return Distribution (%)", fontweight="bold")
    ax_hist.set_xlabel("Daily Return (%)")
    ax_hist.legend()

    # Panel 4: 3D Implied Volatility Smile Surface
    ax_3d = fig.add_subplot(gs[1, 1], projection="3d")
    strikes = np.linspace(0.8, 1.2, 30)  # Moneyness K/S
    maturities = np.linspace(0.1, 2.0, 30)  # Years
    KK, TT = np.meshgrid(strikes, maturities)
    IV = 0.18 + 0.35 * (KK - 1.0) ** 2 + 0.04 * np.sqrt(TT)
    surf = ax_3d.plot_surface(KK, TT, IV * 100, cmap="viridis", edgecolor="none", alpha=0.9)
    ax_3d.set_title("3D Implied Volatility Surface (%)", fontweight="bold")
    ax_3d.set_xlabel("Moneyness (K/S)")
    ax_3d.set_ylabel("Maturity (Yr)")
    ax_3d.view_init(elev=25, azim=-50)
    fig.colorbar(surf, ax=ax_3d, shrink=0.55)

    fig.suptitle("Quantitative Strategy Tearsheet (Matplotlib OO)", fontsize=14, fontweight="bold")
    fig.savefig(out_path, dpi=150)
    plt.close(fig)


def render_seaborn_regime_report(df: pd.DataFrame, out_path: Path) -> None:
    """Render statistical regime comparisons and regression diagnostics with Seaborn."""
    sns.set_theme(style="whitegrid")
    fig, axes = plt.subplots(1, 3, figsize=(15, 4.8), layout="constrained")

    # 1. Return distribution by Market Regime
    sns.violinplot(
        data=df,
        x="regime",
        y=df["strat_ret"] * 100,
        hue="regime",
        legend=False,
        palette="Set2",
        inner="box",
        ax=axes[0],
    )
    axes[0].set_title("Strategy Return (%) by Regime", fontweight="bold")
    axes[0].set_ylabel("Daily Return (%)")

    # 2. Beta Regression Fit (Strategy vs Benchmark)
    sns.regplot(
        x=df["bench_ret"] * 100,
        y=df["strat_ret"] * 100,
        scatter_kws={"alpha": 0.5, "s": 25, "color": "#2563eb"},
        line_kws={"color": "#dc2626", "lw": 2},
        ax=axes[1],
    )
    axes[1].set_title("Strategy Beta vs Benchmark (%)", fontweight="bold")
    axes[1].set_xlabel("Benchmark Return (%)")
    axes[1].set_ylabel("Strategy Return (%)")

    # 3. Correlation Heatmap
    corr = df[["close", "volume", "bench_ret", "strat_ret", "drawdown_pct"]].corr()
    sns.heatmap(corr, annot=True, fmt=".2f", cmap="coolwarm", vmin=-1, vmax=1, ax=axes[2])
    axes[2].set_title("Feature Correlation Matrix", fontweight="bold")

    fig.savefig(out_path, dpi=150)
    plt.close(fig)


def render_plotly_interactive_dashboard(df: pd.DataFrame, out_path: Path) -> None:
    """Build an interactive 2-row HTML dashboard with Candlestick, SMA & Drawdown."""
    fig = make_subplots(
        rows=2,
        cols=1,
        shared_xaxes=True,
        vertical_spacing=0.08,
        row_heights=[0.7, 0.3],
        subplot_titles=("Market OHLC & 20-Day SMA", "Strategy Drawdown (%)"),
    )

    fig.add_trace(
        go.Candlestick(
            x=df["date"],
            open=df["open"],
            high=df["high"],
            low=df["low"],
            close=df["close"],
            name="OHLC",
        ),
        row=1,
        col=1,
    )
    fig.add_trace(
        go.Scatter(
            x=df["date"],
            y=df["sma_20"],
            mode="lines",
            line={"color": "#2563eb", "width": 2},
            name="20-Day SMA",
        ),
        row=1,
        col=1,
    )
    fig.add_trace(
        go.Scatter(
            x=df["date"],
            y=df["drawdown_pct"],
            fill="tozeroy",
            mode="lines",
            line={"color": "#dc2626", "width": 1.5},
            name="Drawdown %",
        ),
        row=2,
        col=1,
    )

    fig.update_layout(
        title="Interactive Strategy & Market Dashboard (Plotly)",
        template="plotly_white",
        height=720,
        xaxis_rangeslider_visible=False,
        xaxis={
            "rangeselector": {
                "buttons": [
                    {"count": 1, "label": "1M", "step": "month", "stepmode": "backward"},
                    {"count": 3, "label": "3M", "step": "month", "stepmode": "backward"},
                    {"step": "all", "label": "All"},
                ]
            }
        },
    )
    fig.write_html(out_path, include_plotlyjs="cdn")


def main() -> None:
    print("=" * 72)
    print("MULTI-ENGINE FINANCIAL & ML DIAGNOSTIC REPORTING SUITE")
    print("=" * 72)

    df = generate_strategy_dataset(n_days=180, seed=2026)
    with tempfile.TemporaryDirectory() as tmp:
        out_dir = Path(tmp)
        mpl_path = out_dir / "tearsheet_matplotlib.png"
        sns_path = out_dir / "regime_stats_seaborn.png"
        ply_path = out_dir / "interactive_dashboard_plotly.html"

        render_matplotlib_tearsheet(df, mpl_path)
        render_seaborn_regime_report(df, sns_path)
        render_plotly_interactive_dashboard(df, ply_path)

        print(f"1. Matplotlib Tearsheet : {mpl_path.name} ({mpl_path.stat().st_size / 1024:.1f} KB)")
        print(f"2. Seaborn Regime Report: {sns_path.name} ({sns_path.stat().st_size / 1024:.1f} KB)")
        print(f"3. Plotly Interactive   : {ply_path.name} ({ply_path.stat().st_size / 1024:.1f} KB)")


if __name__ == "__main__":
    main()
```

### Key Takeaways for Java Engineers
- **Use Matplotlib OO (`fig, ax = plt.subplots(...)`)** for reproducible static PNG/SVG/PDF reports, **Seaborn** for fast statistical distributions & heatmaps on tidy DataFrames, and **Plotly (`Scattergl` / `write_html`)** when users need browser interactivity.
- **Always call `plt.close(fig)`** after `fig.savefig(...)` in backend services/loops — otherwise Matplotlib retains every figure in memory until your Python process OOMs!

---

## 🔬 4. Low-Level Internals: Rendering Pipeline, Backends & Memory Architecture

Understanding how Matplotlib, Seaborn, and Plotly turn Python arrays into pixels or interactive DOM trees prevents the three most common production failures: **OOM crashes in worker services**, **blurry or clipped exports**, and **browser tab freezes on >100k points**.

### 4.1 Matplotlib's Three-Layer Architecture (`Backend` → `Artist` → `Scripting`)

Matplotlib separates *what* to draw from *where* to draw it:

1. **Scripting Layer (`matplotlib.pyplot`)**: Stateful MATLAB-style wrapper that maintains a global figure manager (`matplotlib._pylab_helpers.Gcf`). Every call to `plt.figure()` or `plt.subplots()` registers the figure in `Gcf.figs` (an ordered dict holding strong references).
2. **Artist Layer (`matplotlib.artist.Artist`)**: Every visible element is an `Artist` (`Figure`, `Axes`, `Line2D`, `Patch`, `Text`, `Axis`, `Tick`). `Figure.draw(renderer)` recursively walks the Artist tree in `zorder` and issues primitive draw calls (`draw_path`, `draw_text`, `draw_image`) to the active `Renderer`.
3. **Backend Layer (`FigureCanvasBase` + `RendererBase`)**:
   - **Raster (`Agg` — Anti-Grain Geometry)**: Pure C++ 2D sub-pixel rasterizer (`_backend_agg.pyd`/`.so`). Converts vector paths into an RGBA `uint8` pixel buffer in RAM (`width_px * height_px * 4` bytes), then encodes PNG via `libpng`/Pillow.
   - **Vector (`SVG`, `PDF`, `PS`)**: Emits XML `<path d="...">` elements or PDF vector streams directly without rasterizing, unless an Artist sets `rasterized=True` (critical for scatter plots with 500k points inside a PDF report!).

### 4.2 DPI, `figsize`, and Exact Pixel Math

A common misconception is that `dpi` changes font size or layout proportions. In Matplotlib:
- `figsize=(W_in, H_in)` sets physical inches.
- `dpi` sets pixels per inch (`px = inches * dpi`).
- Fonts are specified in **points** (1 pt = 1/72 inch), so a 12 pt title is always 12/72 = 1/6 inch tall regardless of `dpi` — higher `dpi` simply renders that 12 pt glyph with more pixels!
- **Memory footprint of the Agg RGBA buffer**:
  $$\text{Buffer Bytes} = (W_{\text{in}} \times \text{dpi}) \times (H_{\text{in}} \times \text{dpi}) \times 4\text{ bytes}$$
  A `figsize=(20, 12)` chart at `dpi=600` allocates $(12000 \times 7200 \times 4) \approx 345.6\text{ MB}$ for a single frame buffer before PNG compression.

### 4.3 The Coordinate Transform Pipeline (`transData` → `transAxes` → `transFigure`)

Matplotlib chains affine/non-linear `Transform` objects to map data values into display pixels:

| Transform | Domain (`0..1` or Data) | Target | Typical Use Case |
| :--- | :--- | :--- | :--- |
| `ax.transData` | `(x_data, y_data)` | Display pixels | Plotting lines, markers, data annotations |
| `ax.transAxes` | `(0, 0)` bottom-left to `(1, 1)` top-right of `Axes` | Display pixels | Watermarks, corner KPI boxes (`ax.text(0.02, 0.95, ...)`) |
| `fig.transFigure` | `(0, 0)` to `(1, 1)` of entire `Figure` | Display pixels | Multi-panel figure headers & footnotes |
| `ax.get_xaxis_transform()` | `x` in data, `y` in `[0, 1]` Axes | Display pixels | Full-height vertical event markers (`axvline` labels) |
| `blended_transform_factory` | Custom X + Y transforms | Display pixels | Horizontal threshold labels pinned to right edge |

### 4.4 Why `plt.figure()` Leaks Memory (and `Figure()` vs `plt.subplots()`)

When you call `fig, ax = plt.subplots()` in a FastAPI/Celery worker:
1. `pyplot` stores `fig` in `matplotlib._pylab_helpers.Gcf.figs[num]`.
2. Even after `fig` goes out of scope in your Python function, `Gcf.figs` still holds a strong reference!
3. Worse, `matplotlib.pyplot` is **not thread-safe** because `Gcf` mutates global state (`_activeQue`) without locks.
4. **Production Fix**: Either always wrap `plt.close(fig)` in a `try...finally` block, OR bypass `pyplot` completely by instantiating `matplotlib.figure.Figure` directly with `FigureCanvasAgg(fig)` — zero global state, zero `Gcf` leak, and safe for concurrent threads (each thread owns its `Figure` instance).

### 4.5 Plotly JSON Scene Graph & WebGL (`Scattergl`) Buffer Architecture

Every Plotly figure is a declarative JSON tree (`fig.to_dict()`) with two top-level keys:
- `data`: List of trace objects (`type: "scatter"`, `"scattergl"`, `"bar"`, `"heatmap"`).
- `layout`: Axes, annotations, shapes, templates, and margins.

When rendered in a browser:
- **SVG traces (`go.Scatter`, `go.Bar`)**: Plotly.js creates an actual `<path>` or `<circle>` DOM node per data point. Above ~15,000 points, DOM layout/paint latency spikes and hover hit-testing lags.
- **WebGL traces (`go.Scattergl`, `go.Heatmapgl`)**: Plotly.js packs `x` and `y` arrays into contiguous `Float32Array` typed buffers and uploads them to GPU vertex buffer objects (VBOs). Hover hit-testing uses a spatial quadtree/R-tree in JS. Note that `Float32` has ~7 decimal digits of precision — Unix timestamps in nanoseconds (`1.7e18`) lose precision in `Scattergl` unless converted to ISO strings or relative seconds!
- **Static Export (`fig.write_image(...)`)**: Uses **Kaleido** (an embedded headless Chromium/V8 binary) to execute Plotly.js and capture PNG/SVG/PDF. Spawning Kaleido per request is slow (~800ms); reuse a single long-lived Kaleido scope in batch jobs.

---

## 🚨 5. Production War Room: 5 Real-World Visualization RCAs

### Incident 1: Celery Worker OOMKilled Every 4 Hours Generating PDF/PNG Reports
- **Symptom**: Reporting workers start at 180 MB RSS, climb linearly by ~12 MB per report, and get `SIGKILL`ed (`OOMKilled`, exit code 137) by Kubernetes after ~300 reports.
- **Root Cause**: The report generator called `fig, axes = plt.subplots(2, 2, figsize=(14, 10), dpi=200)` inside a loop and returned `BytesIO` without calling `plt.close(fig)`. `matplotlib._pylab_helpers.Gcf.figs` retained every `Figure`, `Axes`, `Agg` buffer, and NumPy array forever.
- **Forensics**: `len(matplotlib._pylab_helpers.Gcf.get_all_fig_managers())` grew monotonically; `tracemalloc` showed 94% of retained blocks inside `matplotlib.backends.backend_agg`.
- **Permanent Fix**: Replace `plt.subplots()` with `Figure()` + `FigureCanvasAgg(fig)` (no global registry), or enforce a context manager that calls `plt.close(fig)` in `finally`.

### Incident 2: Multi-Threaded FastAPI Endpoint Corrupted Charts Between Concurrent Users
- **Symptom**: Under load, User A's PNG response occasionally contained User B's title or overlaid lines from another request.
- **Root Cause**: An endpoint ran synchronous Matplotlib code using `plt.plot(...)` and `plt.title(...)` (implicit global `pyplot` state machine) inside FastAPI's `anyio` worker threadpool. Two threads mutated `plt.gca()` concurrently.
- **Forensics**: Reproducible with 10 concurrent `httpx` requests; `plt.gcf().number` collided across threads.
- **Permanent Fix**: Never call stateful `plt.*` functions in web backends. Use `fig = Figure(...)`, `canvas = FigureCanvasAgg(fig)`, `ax = fig.add_subplot(111)`, and `fig.savefig(buf, format="png")`.

### Incident 3: 45-Second PDF Generation & 85 MB File Size for 1M-Point Scatter Plot
- **Symptom**: Exporting a model-residual scatter plot with 1,000,000 points to PDF took 45 seconds and produced an 85 MB PDF that crashed Adobe Reader.
- **Root Cause**: Vector PDF backend wrote 1,000,000 individual PDF circle path operators into the uncompressed/compressed stream.
- **Forensics**: `pdfinfo` / stream inspection showed 1M+ `m ... l ... f` vector commands.
- **Permanent Fix**: Pass `rasterized=True` on the dense `ax.scatter(..., rasterized=True)` artist while keeping axes, labels, and text vector-crisp, and export at `dpi=300`. PDF size dropped from 85 MB to 420 KB and render time fell to 1.1 seconds.

### Incident 4: Plotly `Scattergl` Collapsed All Points onto Vertical Stripes (Float32 Precision Loss)
- **Symptom**: Plotting high-frequency tick timestamps as Unix epoch nanoseconds (`int64`, e.g., `1776543210123456789`) in `go.Scattergl` caused hundreds of distinct timestamps to snap to identical X coordinates.
- **Root Cause**: `Scattergl` uploads coordinates to WebGL as IEEE-754 `float32` (24-bit mantissa ≈ 7.2 decimal digits). Numbers around `1.7e18` have a ULP (unit in the last place) of `~1e11` ns (100 seconds!).
- **Forensics**: Inspecting `fig.data[0].x` showed `int64` epoch nanoseconds passed directly to `Scattergl`.
- **Permanent Fix**: Convert timestamps to ISO-8601 strings (`pd.to_datetime(...).dt.strftime(...)`) or relative seconds since session start (`(ts - ts[0]).dt.total_seconds()`).

### Incident 5: Clipped Axis Labels & Overlapping Subplots in Automated Email PNGs
- **Symptom**: Automated Slack/email PNG charts had Y-axis labels cut off on the left and rotated X-tick dates overlapping the subplot below.
- **Root Cause**: Default `fig.savefig(path)` uses fixed subplot margins (`left=0.125, bottom=0.11`) regardless of label text width, and `plt.tight_layout()` was omitted or failed on external legends.
- **Forensics**: Visual inspection + `ax.get_tightbbox(renderer)` extending outside `fig.bbox`.
- **Permanent Fix**: Initialize figures with `layout="constrained"` (`Figure(figsize=(...), layout="constrained")`) and save with `bbox_inches="tight", pad_inches=0.15`.

---

## 🛠️ 6. 15+ Technical Deep-Dive Scenarios (Heavily Commented Code)

Every scenario below is self-contained and demonstrates a specific production pattern or edge case across Matplotlib, Seaborn, and Plotly.

### Scenario 1: Thread-Safe, Leak-Free `FigureCanvasAgg` (Zero `pyplot` Global State)

```python
from io import BytesIO
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def render_chart_threadsafe(x: np.ndarray, y: np.ndarray, title: str) -> bytes:
    """Render a PNG purely via OO Figure + FigureCanvasAgg.

    Safe in multi-threaded FastAPI/Gunicorn workers because it never touches
    matplotlib.pyplot's global Gcf figure registry.
    """
    # 1. Instantiate Figure directly (no plt.figure / plt.subplots)
    fig = Figure(figsize=(8, 4.5), dpi=150, layout="constrained")
    # 2. Attach an Agg raster canvas explicitly
    FigureCanvasAgg(fig)

    ax = fig.add_subplot(1, 1, 1)
    ax.plot(x, y, color="#1d4ed8", linewidth=1.8, label="Signal")
    ax.set_title(title, fontsize=12, fontweight="bold")
    ax.grid(True, linestyle="--", alpha=0.35)
    ax.legend(loc="upper left", frameon=False)

    buf = BytesIO()
    fig.savefig(buf, format="png", bbox_inches="tight", pad_inches=0.1)
    # No plt.close() needed: fig is only referenced locally and GC'd on return
    return buf.getvalue()
```

### Scenario 2: Hybrid Vector-PDF with Rasterized Dense Scatter (`rasterized=True`)

```python
from pathlib import Path
import numpy as np
from matplotlib.backends.backend_pdf import FigureCanvasPdf
from matplotlib.figure import Figure


def export_hybrid_pdf(out_path: Path, n_points: int = 250_000) -> None:
    """Keep axes, gridlines, and typography as crisp vectors while rasterizing
    the 250k-point scatter layer at 300 DPI so the PDF stays tiny and fast.
    """
    rng = np.random.default_rng(42)
    x = rng.normal(0, 1, n_points)
    y = 0.65 * x + rng.normal(0, 0.7, n_points)

    fig = Figure(figsize=(7, 5), dpi=300, layout="constrained")
    FigureCanvasPdf(fig)
    ax = fig.add_subplot(1, 1, 1)

    # rasterized=True turns ONLY this collection into an embedded 300-DPI bitmap
    ax.scatter(x, y, s=2, alpha=0.15, color="#0f766e", rasterized=True, edgecolors="none")

    # Regression line + text remain 100% vector paths
    slope, intercept = np.polyfit(x, y, 1)
    xs = np.array([-4.0, 4.0])
    ax.plot(xs, slope * xs + intercept, color="#dc2626", linewidth=2.0, label=f"Fit: y={slope:.2f}x")
    ax.set_title("250k Residuals (Hybrid Vector Text + Raster Scatter)")
    ax.legend(frameon=False)

    fig.savefig(out_path, format="pdf", dpi=300)
```

### Scenario 3: Custom Coordinate Transforms & Blended Annotations

```python
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure
from matplotlib.transforms import blended_transform_factory


def plot_with_blended_thresholds(values: np.ndarray, threshold: float) -> Figure:
    """Pin threshold labels to the right edge of the Axes (x in Axes coords 0..1)
    while tracking the exact data Y-value (y in Data coords).
    """
    fig = Figure(figsize=(8, 4), dpi=120, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)

    ax.plot(values, color="#334155", linewidth=1.4)
    ax.axhline(threshold, color="#b91c1c", linestyle="--", linewidth=1.2)

    # x uses ax.transAxes (0=left, 1=right), y uses ax.transData (exact threshold)
    blended = blended_transform_factory(ax.transAxes, ax.transData)
    ax.text(
        0.99,
        threshold,
        f" SLA Limit = {threshold:.1f}ms ",
        transform=blended,
        ha="right",
        va="bottom",
        fontsize=9,
        color="#b91c1c",
        bbox={"boxstyle": "round,pad=0.2", "facecolor": "#fef2f2", "edgecolor": "#fecaca"},
    )
    return fig
```

### Scenario 4: Asymmetric `GridSpec` Dashboard with Shared Axes & External Legend

```python
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure
from matplotlib.gridspec import GridSpec


def build_gridspec_report(series: np.ndarray) -> Figure:
    """Create a 2-row, 2-column asymmetric layout:
    - Top row spans both columns (wide time series)
    - Bottom-left: histogram; Bottom-right: autocorrelation bars
    """
    fig = Figure(figsize=(10, 6), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    gs = GridSpec(2, 2, figure=fig, height_ratios=[1.4, 1.0], width_ratios=[1.2, 1.0])

    ax_ts = fig.add_subplot(gs[0, :])
    ax_hist = fig.add_subplot(gs[1, 0])
    ax_acf = fig.add_subplot(gs[1, 1])

    ax_ts.plot(series, color="#2563eb", lw=1.2, label="Latency (ms)")
    ax_ts.set_title("End-to-End Request Latency")
    # External legend placed cleanly above the plot without clipping
    ax_ts.legend(loc="lower right", bbox_to_anchor=(1.0, 1.02), ncol=2, frameon=False)

    ax_hist.hist(series, bins=30, color="#0d9488", edgecolor="white", alpha=0.85)
    ax_hist.set_title("Distribution")

    lags = np.arange(1, 15)
    acf_vals = [np.corrcoef(series[:-k], series[k:])[0, 1] for k in lags]
    ax_acf.bar(lags, acf_vals, color="#6366f1")
    ax_acf.axhline(0, color="black", lw=0.8)
    ax_acf.set_title("Lag Autocorrelation")
    return fig
```

### Scenario 5: Dual Y-Axis (`twinx`) with Synchronized Zero & Distinct Spine Colors

```python
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_dual_axis_kpi(months: list[str], revenue_k: np.ndarray, churn_pct: np.ndarray) -> Figure:
    """Render Revenue bars (left axis) and Churn % line (right axis) with
    color-matched spines and ticks so readers never confuse the two scales.
    """
    fig = Figure(figsize=(8.5, 4.2), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax_left = fig.add_subplot(1, 1, 1)
    ax_right = ax_left.twinx()

    c_rev, c_churn = "#1d4ed8", "#dc2626"
    bars = ax_left.bar(months, revenue_k, color=c_rev, alpha=0.28, label="Revenue ($K)")
    line = ax_right.plot(months, churn_pct, color=c_churn, marker="o", lw=2.0, label="Churn (%)")

    ax_left.set_ylabel("Revenue ($K)", color=c_rev, fontweight="bold")
    ax_right.set_ylabel("Monthly Churn (%)", color=c_churn, fontweight="bold")
    ax_left.tick_params(axis="y", colors=c_rev)
    ax_right.tick_params(axis="y", colors=c_churn)
    ax_right.spines["right"].set_color(c_churn)
    ax_right.spines["left"].set_color(c_rev)

    # Combine legends from both Axes into a single unified legend
    handles = [bars, line[0]]
    labels = [h.get_label() for h in handles]
    ax_left.legend(handles, labels, loc="upper left", frameon=False)
    ax_left.set_title("Revenue vs. Churn Rate")
    return fig
```

### Scenario 6: Publication-Ready Financial Date Formatting (`ConciseDateFormatter`)

```python
import matplotlib.dates as mdates
import numpy as np
import pandas as pd
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_concise_dates(n_days: int = 240) -> Figure:
    """Use AutoDateLocator + ConciseDateFormatter so X-axis ticks automatically
    show 'Jan', 'Feb', '2026' without overlapping 45-degree rotated labels.
    """
    dates = pd.date_range("2026-01-01", periods=n_days, freq="D")
    nav = 100.0 * np.cumprod(1.0 + np.random.default_rng(7).normal(0.0004, 0.01, n_days))

    fig = Figure(figsize=(9, 4), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)

    ax.plot(dates, nav, color="#0f172a", lw=1.6)
    locator = mdates.AutoDateLocator(minticks=5, maxticks=10)
    formatter = mdates.ConciseDateFormatter(locator)
    ax.xaxis.set_major_locator(locator)
    ax.xaxis.set_major_formatter(formatter)
    ax.set_ylabel("Portfolio NAV ($)")
    ax.set_title("ConciseDateFormatter Auto-Scaling")
    ax.grid(True, alpha=0.3)
    return fig
```

### Scenario 7: High-Speed Real-Time Telemetry via `canvas.copy_from_bbox` + Blitting

```python
import numpy as np
import matplotlib.pyplot as plt


def simulate_blitted_oscilloscope(frames: int = 30) -> float:
    """Demonstrate Matplotlib blitting: background + axes + ticks are rasterized
    ONCE; subsequent frames only re-draw the animated Line2D artist.
    Returns total elapsed seconds for rendering `frames` updates.
    """
    import time

    plt.ioff()  # Headless-safe offscreen mode
    fig, ax = plt.subplots(figsize=(6, 3), dpi=100)
    x = np.linspace(0, 4 * np.pi, 1000)
    (line,) = ax.plot(x, np.sin(x), animated=True, color="#16a34a", lw=1.5)
    ax.set_ylim(-1.2, 1.2)

    fig.canvas.draw()
    background = fig.canvas.copy_from_bbox(ax.bbox)

    t0 = time.perf_counter()
    for i in range(frames):
        fig.canvas.restore_region(background)
        line.set_ydata(np.sin(x + i * 0.15))
        ax.draw_artist(line)
        fig.canvas.blit(ax.bbox)
    elapsed = time.perf_counter() - t0
    plt.close(fig)
    return elapsed
```

### Scenario 8: Log-Scale Colorbar (`LogNorm`) & Diverging `TwoSlopeNorm` Heatmaps

```python
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.colors import LogNorm, TwoSlopeNorm
from matplotlib.figure import Figure


def plot_normalized_heatmaps() -> Figure:
    """Compare LogNorm (for skewed positive data like latency/traffic) and
    TwoSlopeNorm (for asymmetric signed deltas centered strictly at 0.0).
    """
    rng = np.random.default_rng(99)
    traffic = np.exp(rng.normal(2.0, 1.5, size=(12, 12)))  # Skewed > 0
    pnl_delta = rng.uniform(-15.0, 45.0, size=(12, 12))     # Asymmetric around 0

    fig = Figure(figsize=(10, 4.2), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax1, ax2 = fig.subplots(1, 2)

    im1 = ax1.imshow(traffic, norm=LogNorm(vmin=1.0, vmax=traffic.max()), cmap="viridis")
    fig.colorbar(im1, ax=ax1, label="Requests/sec (Log)")
    ax1.set_title("LogNorm: Skewed Positive Traffic")

    # Center white strictly at 0.0 even though min=-15 and max=+45
    im2 = ax2.imshow(pnl_delta, norm=TwoSlopeNorm(vmin=-15.0, vcenter=0.0, vmax=45.0), cmap="RdBu")
    fig.colorbar(im2, ax=ax2, label="PnL Delta ($M)")
    ax2.set_title("TwoSlopeNorm: Zero-Centered PnL")
    return fig
```

### Scenario 9: Seaborn `FacetGrid` with Custom Reference Lines & Per-Facet Means

```python
import numpy as np
import pandas as pd
import seaborn as sns


def build_seaborn_facet_diagnostics() -> sns.FacetGrid:
    """Use FacetGrid.map_dataframe to inject per-facet mean lines and shaded
    confidence bands across multiple service regions.
    """
    rng = np.random.default_rng(123)
    df = pd.DataFrame(
        {
            "region": np.repeat(["us-east", "eu-west", "ap-south"], 120),
            "tier": np.tile(np.repeat(["free", "pro"], 60), 3),
            "latency_ms": np.concatenate(
                [rng.gamma(3.0, 12.0, 120), rng.gamma(3.5, 14.0, 120), rng.gamma(4.0, 16.0, 120)]
            ),
        }
    )

    g = sns.FacetGrid(df, col="region", row="tier", margin_titles=True, height=2.6, aspect=1.3)
    g.map_dataframe(sns.histplot, x="latency_ms", kde=True, stat="density", color="#2563eb", alpha=0.45)

    # Custom function executed per facet to draw that facet's exact P95 vertical line
    def add_p95_line(data: pd.DataFrame, **kwargs) -> None:
        import matplotlib.pyplot as plt

        p95 = float(np.percentile(data["latency_ms"], 95))
        ax = plt.gca()
        ax.axvline(p95, color="#dc2626", linestyle="--", lw=1.4)
        ax.text(p95 * 1.03, ax.get_ylim()[1] * 0.85, f"P95={p95:.0f}ms", color="#dc2626", fontsize=8)

    g.map_dataframe(add_p95_line)
    g.set_axis_labels("Latency (ms)", "Density")
    return g
```

### Scenario 10: Seaborn Clustered Correlation Heatmap (`clustermap`) with Masked Triangle

```python
import numpy as np
import pandas as pd
import seaborn as sns
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_upper_triangle_corr(n_features: int = 8) -> Figure:
    """Compute a correlation matrix and mask the redundant upper triangle + diagonal
    so readers only inspect unique feature pairs.
    """
    rng = np.random.default_rng(5)
    df = pd.DataFrame(rng.normal(size=(200, n_features)), columns=[f"F{i}" for i in range(n_features)])
    corr = df.corr()
    mask = np.triu(np.ones_like(corr, dtype=bool))

    fig = Figure(figsize=(7, 5.5), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)

    sns.heatmap(
        corr,
        mask=mask,
        annot=True,
        fmt=".2f",
        cmap="coolwarm",
        vmin=-1,
        vmax=1,
        center=0,
        square=True,
        linewidths=0.5,
        cbar_kws={"shrink": 0.8},
        ax=ax,
    )
    ax.set_title("Lower-Triangle Feature Correlation Matrix")
    return fig
```

### Scenario 11: Seaborn Violin + Strip Overlay for Small-Sample Distribution Honesty

```python
import numpy as np
import pandas as pd
import seaborn as sns
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_violin_with_raw_points() -> Figure:
    """Combine violinplot (smoothed KDE) with stripplot (raw observations) so
    bimodal clusters or small sample sizes are never hidden by boxplots.
    """
    rng = np.random.default_rng(77)
    df = pd.DataFrame(
        {
            "model": np.repeat(["XGBoost", "LightGBM", "CatBoost"], 40),
            "f1_score": np.concatenate(
                [
                    rng.normal(0.86, 0.03, 40),
                    np.concatenate([rng.normal(0.80, 0.015, 20), rng.normal(0.91, 0.015, 20)]),  # Bimodal!
                    rng.normal(0.88, 0.02, 40),
                ]
            ),
        }
    )

    fig = Figure(figsize=(7.5, 4.5), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)

    sns.violinplot(data=df, x="model", y="f1_score", inner=None, color="#e2e8f0", ax=ax)
    sns.stripplot(data=df, x="model", y="f1_score", color="#0f172a", size=4, alpha=0.7, jitter=True, ax=ax)
    ax.set_title("Model F1 Distribution (Bimodal LightGBM Exposed)")
    return fig
```

### Scenario 12: Plotly `Scattergl` for 500,000 Points with Safe Float32 Relative Time

```python
import numpy as np
import plotly.graph_objects as go


def build_high_density_webgl_scatter(n_points: int = 500_000) -> go.Figure:
    """Render 500k points smoothly using GPU WebGL (go.Scattergl).
    Uses relative float seconds instead of int64 nanosecond epochs to avoid
    Float32 precision quantization in WebGL vertex buffers.
    """
    rng = np.random.default_rng(2026)
    t_sec = np.linspace(0.0, 3600.0, n_points, dtype=np.float32)
    signal = np.sin(t_sec * 0.02) + rng.normal(0, 0.15, n_points).astype(np.float32)

    fig = go.Figure(
        data=go.Scattergl(
            x=t_sec,
            y=signal,
            mode="markers",
            marker={"size": 2.5, "opacity": 0.4, "color": signal, "colorscale": "Viridis"},
            hovertemplate="t=%{x:.2f}s<br>val=%{y:.3f}<extra></extra>",
        )
    )
    fig.update_layout(
        title="500k-Point WebGL Telemetry (Scattergl)",
        xaxis_title="Elapsed Seconds",
        yaxis_title="Amplitude",
        template="plotly_white",
    )
    return fig
```

### Scenario 13: Plotly Interactive Dropdowns (`updatemenus`) & Log/Linear Toggle

```python
import numpy as np
import plotly.graph_objects as go


def build_interactive_scale_toggle() -> go.Figure:
    """Embed client-side JavaScript controls (no Python server / Dash needed)
    that let users switch between Linear and Log Y-axis inside a static HTML file.
    """
    x = np.arange(1, 50)
    fig = go.Figure()
    fig.add_trace(go.Scatter(x=x, y=np.exp(x * 0.15), mode="lines+markers", name="Exponential Growth"))

    fig.update_layout(
        title="Static HTML with Client-Side Scale Toggle",
        updatemenus=[
            {
                "type": "buttons",
                "direction": "right",
                "x": 0.0,
                "y": 1.15,
                "buttons": [
                    {"label": "Linear", "method": "relayout", "args": [{"yaxis.type": "linear"}]},
                    {"label": "Log", "method": "relayout", "args": [{"yaxis.type": "log"}]},
                ],
            }
        ],
    )
    return fig
```

### Scenario 14: Plotly `Sunburst` / `Treemap` Hierarchical Cost Attribution

```python
import plotly.express as px
import plotly.graph_objects as go


def build_cloud_cost_treemap() -> go.Figure:
    """Visualize hierarchical cloud spend (Org -> Team -> Service) with
    interactive drill-down built into a standalone HTML export.
    """
    data = {
        "org": ["Platform", "Platform", "Platform", "ML", "ML", "Data"],
        "team": ["Core", "Core", "Edge", "Training", "Inference", "ETL"],
        "service": ["EKS", "RDS", "CloudFront", "GPU-Cluster", "Triton", "Snowflake"],
        "monthly_usd": [18500, 9200, 3100, 42000, 14800, 21000],
    }
    fig = px.treemap(
        data,
        path=[px.Constant("All Cloud Spend"), "org", "team", "service"],
        values="monthly_usd",
        color="monthly_usd",
        color_continuous_scale="Blues",
        title="Monthly Cloud Cost Attribution ($ USD)",
    )
    fig.update_traces(textinfo="label+value+percent parent")
    return fig
```

### Scenario 15: Global `rcParams` Context Manager (`mpl.rc_context`) for Brand Themes

```python
import matplotlib as mpl
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


CORPORATE_THEME = {
    "axes.spines.top": False,
    "axes.spines.right": False,
    "axes.grid": True,
    "grid.alpha": 0.25,
    "grid.linestyle": ":",
    "font.size": 10,
    "axes.titlesize": 12,
    "axes.titleweight": "bold",
    "savefig.dpi": 200,
}


def render_themed_chart(x: list[int], y: list[float]) -> Figure:
    """Apply CORPORATE_THEME temporarily via mpl.rc_context without polluting
    global rcParams for other callers in the same process.
    """
    with mpl.rc_context(rc=CORPORATE_THEME):
        fig = Figure(figsize=(7, 3.8), layout="constrained")
        FigureCanvasAgg(fig)
        ax = fig.add_subplot(1, 1, 1)
        ax.plot(x, y, color="#0284c7", lw=2.0)
        ax.set_title("Scoped Corporate Theme")
        return fig
```

### Scenario 16: Deterministic Headless CI Snapshot Testing (Image Size & Pixel Diff Guard)

```python
from io import BytesIO
import hashlib
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def render_and_hash_chart() -> tuple[int, str]:
    """Produce a deterministic PNG in CI by fixing Figure DPI, metadata,
    and random seed, then returning byte length + SHA-256 digest.
    """
    rng = np.random.default_rng(0)
    fig = Figure(figsize=(5, 3), dpi=100)
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)
    ax.plot(rng.normal(size=50))

    buf = BytesIO()
    # metadata={"Software": None} strips variable version strings if needed
    fig.savefig(buf, format="png", metadata={"Software": "deterministic-ci"})
    raw = buf.getvalue()
    return len(raw), hashlib.sha256(raw).hexdigest()
```

---

## 📊 7. Complete Visualization Reference Tables

### 7.1 Backend & Export Format Decision Matrix

| Backend / Format | Output Type | Typical Size (10k pts) | Supports `rasterized=True` | Interactive Hover | Best Production Use Case |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `Agg` (`.png`) | Raster RGBA | 80–250 KB | N/A (all raster) | No | Slack bots, email digests, web thumbnails |
| `SVG` (`.svg`) | Vector XML | 350 KB – 2 MB | Yes | Minimal CSS | Crisp docs, web embeds with infinite zoom |
| `PDF` (`.pdf`) | Vector + Fonts | 40 KB – 1 MB | Yes (critical >50k pts) | No | Executive tearsheets, LaTeX/academic papers |
| Plotly SVG (`go.Scatter`) | HTML + DOM | 150 KB – 3 MB | N/A | Full JS | Dashboards < 15,000 points |
| Plotly WebGL (`go.Scattergl`) | HTML + GPU VBO | 500 KB – 8 MB | N/A | Full JS (Quadtree) | High-density telemetry (50k – 1M+ points) |

### 7.2 Memory & Performance Pitfalls Checklist

| Pitfall | Symptom | Fix |
| :--- | :--- | :--- |
| Unclosed `plt.subplots()` in loop | Linear RSS climb → OOMKilled | Use `Figure()` + `FigureCanvasAgg(fig)` or `plt.close(fig)` |
| `plt.*` calls in multi-threaded API | Cross-request chart corruption | Never use `pyplot`; instantiate `Figure()` per request |
| Dense scatter in `PDF`/`SVG` | 50+ MB files, 30s render | Pass `rasterized=True` to `ax.scatter(...)` |
| `int64` epoch ns in `Scattergl` | Points snap to vertical stripes | Convert to ISO strings or relative `float32` seconds |
| Default margins on long labels | Cut-off titles/tick labels | `Figure(..., layout="constrained")` + `bbox_inches="tight"` |

---

## ⚙️ 8. Advanced Internals: Seaborn `objects` API, PathCollections & Kaleido Pools

### 8.1 `PathCollection` vs `Line2D`: Why `ax.scatter` is 10x Slower Than `ax.plot`

In Matplotlib, `ax.plot(x, y, "o")` creates a single `Line2D` artist where every marker shares one size and one color, allowing the `Agg` C++ backend to stamp a single cached marker glyph repeatedly. By contrast, `ax.scatter(x, y, s=sizes, c=colors)` creates a `PathCollection` that transforms and strokes each marker individually with per-point RGBA arrays and affine matrices.
- **Rule of Thumb**: If all markers have uniform size and color, use `ax.plot(x, y, linestyle="none", marker="o", markersize=3)` instead of `ax.scatter(x, y, s=9)` — it is typically 5–15x faster on 100k+ points.

### 8.2 Seaborn's Modern `seaborn.objects` (Grammar of Graphics) Interface

Seaborn 0.12+ introduced `seaborn.objects` (`so.Plot`), modeled after Wilkinson's *Grammar of Graphics* (like `ggplot2`). Unlike legacy `sns.lineplot` / `sns.histplot`, `so.Plot` separates data mapping, statistical transformation (`so.Est()`, `so.Hist()`, `so.KDE()`), and geometric marks (`so.Line()`, `so.Bars()`, `so.Band()`) into composable immutable objects, and can target a Matplotlib `Figure` directly via `.on(fig)`.

### 8.3 Plotly Static Image Export (`Kaleido`) Architecture

When calling `fig.write_image("chart.png")` or `fig.to_image(format="png")`:
1. `plotly.py` serializes the figure to JSON (`pio.to_json`).
2. It sends that JSON over stdin pipe to a long-lived `kaleido` subprocess (which embeds headless Chromium + Plotly.js).
3. Chromium renders the SVG/WebGL canvas and returns base64-encoded PNG/PDF/SVG bytes over stdout.
4. **Gotcha**: Never spawn a new subprocess or recreate `KaleidoScope` per request; keep the module-level `kaleido` scope warm, and note that `Scattergl` in headless environments requires `--disable-gpu` / SwiftShader software WebGL (slower than SVG for <10k points).

---

## 🛠️ 9. Additional Deep-Dive Scenarios (17–22)

### Scenario 17: Fast Uniform Markers via `Line2D` vs `PathCollection` (`scatter`)

```python
import time
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def benchmark_markers(n_points: int = 100_000) -> dict[str, float]:
    """Compare uniform marker rendering speed: Line2D ('o') vs PathCollection (scatter)."""
    rng = np.random.default_rng(1)
    x = rng.normal(size=n_points)
    y = rng.normal(size=n_points)
    timings: dict[str, float] = {}

    for name, use_scatter in [("line2d_markers", False), ("path_collection_scatter", True)]:
        fig = Figure(figsize=(6, 4), dpi=100)
        canvas = FigureCanvasAgg(fig)
        ax = fig.add_subplot(1, 1, 1)
        t0 = time.perf_counter()
        if use_scatter:
            ax.scatter(x, y, s=4, color="#2563eb", alpha=0.3)
        else:
            ax.plot(x, y, linestyle="none", marker="o", markersize=2, color="#2563eb", alpha=0.3)
        canvas.draw()
        timings[name] = round(time.perf_counter() - t0, 4)
    return timings
```

### Scenario 18: Inset Zoom Axes (`ax.inset_axes` + `indicate_inset_zoom`)

```python
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_with_zoom_inset() -> Figure:
    """Highlight a tiny anomaly window inside a full time series using an inset
    magnifier box connected by callout lines.
    """
    x = np.linspace(0, 10, 2000)
    y = np.sin(x) + 0.03 * np.sin(80 * x)

    fig = Figure(figsize=(8, 4.5), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)
    ax.plot(x, y, color="#1e293b", lw=1.0)
    ax.set_title("Signal with High-Frequency Anomaly Inset")

    # Place inset in upper-right corner (x0, y0, width, height in Axes fraction)
    axins = ax.inset_axes([0.62, 0.55, 0.35, 0.38])
    axins.plot(x, y, color="#dc2626", lw=1.2)
    axins.set_xlim(4.0, 4.5)
    axins.set_ylim(-1.05, -0.70)
    axins.grid(True, alpha=0.3)

    # Automatically draw rectangle + connector lines from main Axes to inset
    ax.indicate_inset_zoom(axins, edgecolor="#dc2626", linewidth=1.2)
    return fig
```

### Scenario 19: Matplotlib `BrokenBarHCollection` / `broken_barh` Gantt Timeline

```python
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_distributed_trace_gantt() -> Figure:
    """Render a microservice request waterfall / Gantt chart using ax.broken_barh."""
    spans = [
        ("API Gateway", [(0, 120)], "#3b82f6"),
        ("Auth Service", [(5, 25)], "#10b981"),
        ("Redis Cache", [(32, 8), (85, 6)], "#f59e0b"),
        ("Postgres Query", [(42, 40)], "#ef4444"),
        ("Serializer", [(93, 22)], "#8b5cf6"),
    ]

    fig = Figure(figsize=(8.5, 3.6), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)

    for idx, (service, intervals, color) in enumerate(spans):
        ax.broken_barh(intervals, (idx - 0.35, 0.7), facecolors=color, edgecolor="white")

    ax.set_yticks(range(len(spans)))
    ax.set_yticklabels([s[0] for s in spans])
    ax.invert_yaxis()  # Top-down trace order
    ax.set_xlabel("Elapsed Time (ms)")
    ax.set_title("Distributed Request Trace Waterfall")
    ax.grid(True, axis="x", linestyle="--", alpha=0.4)
    return fig
```

### Scenario 20: Seaborn Composable `seaborn.objects` Pipeline Bound to OO `Figure`

```python
import numpy as np
import pandas as pd
import seaborn.objects as so
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def build_grammar_of_graphics_plot() -> Figure:
    """Use seaborn.objects (so.Plot) to compute group means + 95% error bars
    declaratively and render onto an isolated Matplotlib Figure.
    """
    rng = np.random.default_rng(11)
    df = pd.DataFrame(
        {
            "step": np.tile(np.arange(1, 11), 30),
            "loss": np.exp(-0.25 * np.tile(np.arange(1, 11), 30)) + rng.normal(0, 0.06, 300),
            "optimizer": np.repeat(["AdamW", "SGD", "Lion"], 100),
        }
    )

    fig = Figure(figsize=(8, 4.5), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)

    (
        so.Plot(df, x="step", y="loss", color="optimizer")
        .add(so.Line(linewidth=2), so.Agg("mean"))
        .add(so.Band(alpha=0.2), so.Est("mean", errorbar=("ci", 95)))
        .label(x="Epoch", y="Validation Loss", title="Optimizer Convergence (95% CI)")
        .on(fig)
        .plot()
    )
    return fig
```

### Scenario 21: Plotly Candlestick + Volume Bar Subplot with Unified Crosshair Hover

```python
import numpy as np
import pandas as pd
import plotly.graph_objects as go
from plotly.subplots import make_subplots


def build_ohlcv_unified_hover() -> go.Figure:
    """Build a classic financial OHLC + Volume chart with unified vertical
    crosshair hovermode ('x unified') and weekend gap removal.
    """
    dates = pd.bdate_range("2026-01-02", periods=60)
    rng = np.random.default_rng(55)
    close = 150.0 + np.cumsum(rng.normal(0.1, 1.8, len(dates)))
    open_p = np.roll(close, 1)
    open_p[0] = 150.0
    high = np.maximum(open_p, close) + rng.uniform(0.2, 1.5, len(dates))
    low = np.minimum(open_p, close) - rng.uniform(0.2, 1.5, len(dates))
    vol = rng.integers(500_000, 2_500_000, len(dates))

    fig = make_subplots(rows=2, cols=1, shared_xaxes=True, row_heights=[0.72, 0.28], vertical_spacing=0.04)
    fig.add_trace(go.Candlestick(x=dates, open=open_p, high=high, low=low, close=close, name="OHLC"), row=1, col=1)
    colors = ["#16a34a" if c >= o else "#dc2626" for o, c in zip(open_p, close)]
    fig.add_trace(go.Bar(x=dates, y=vol, marker_color=colors, name="Volume"), row=2, col=1)

    fig.update_layout(
        title="OHLCV with Unified Crosshair & No Weekend Gaps",
        hovermode="x unified",
        xaxis_rangeslider_visible=False,
        template="plotly_white",
    )
    # Hide Sat/Sun empty gaps on business-day charts
    fig.update_xaxes(rangebreaks=[{"bounds": ["sat", "mon"]}])
    return fig
```

### Scenario 22: Memory-Safe Batch Report Generator with Explicit GC & RSS Telemetry

```python
from io import BytesIO
import gc
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def generate_batch_charts(count: int = 50) -> list[int]:
    """Generate `count` charts in a loop without leaking a single Figure in Gcf.
    Returns byte sizes of each rendered PNG.
    """
    sizes: list[int] = []
    rng = np.random.default_rng(0)

    for i in range(count):
        fig = Figure(figsize=(6, 3.5), dpi=120, layout="constrained")
        FigureCanvasAgg(fig)
        ax = fig.add_subplot(1, 1, 1)
        ax.plot(rng.normal(size=500), color="#0284c7", lw=1.0)
        ax.set_title(f"Batch Report #{i + 1}")

        buf = BytesIO()
        fig.savefig(buf, format="png")
        sizes.append(buf.tell())
        fig.clear()  # Break internal Artist circular references immediately

    gc.collect()
    return sizes
```

---

### 7.3 Quick Reference: Matplotlib Artist & Seaborn/Plotly APIs

| Need | Matplotlib OO Call | Seaborn Call | Plotly Call |
| :--- | :--- | :--- | :--- |
| Line + CI Band | `ax.plot()` + `ax.fill_between()` | `sns.lineplot(..., errorbar="sd")` | `go.Scatter(fill="tonexty")` |
| Distribution + KDE | `ax.hist(density=True)` | `sns.histplot(..., kde=True)` | `ff.create_distplot` / `px.histogram` |
| 2D Density / Matrix | `ax.imshow()` / `ax.pcolormesh()` | `sns.heatmap(..., annot=True)` | `go.Heatmap()` / `px.imshow()` |
| Small Multiples | `fig.subplots(nrows, ncols)` | `sns.FacetGrid` / `sns.relplot` | `make_subplots()` / `px.*(facet_col=...)` |
| High-Volume Scatter | `ax.plot(..., marker="o", ls="")` | N/A (slow >50k) | `go.Scattergl()` (WebGL GPU) |
| Thread-Safe Export | `Figure()` + `FigureCanvasAgg` | `.figure` from `FacetGrid` + `close` | `fig.to_html()` / `kaleido` |

---

## 🌐 10. 3D Surfaces, Animations & Production `rcParams` Tuning

### 10.1 Matplotlib 3D (`mplot3d`) Painter's Algorithm Limitation

Matplotlib's `projection="3d"` (`mpl_toolkits.mplot3d`) is **not** a hardware Z-buffer GPU engine; it projects 3D polygons into 2D and sorts them by average Z-depth (Painter's Algorithm). Consequently, intersecting 3D surfaces can render with Z-order artifacts.
- **When to use `mplot3d`**: Static, non-intersecting 3D surfaces (`ax.plot_surface`), wireframes, or 3D scatter plots for PDF reports.
- **When to use Plotly `go.Surface` / `go.Scatter3d`**: Whenever users need smooth 60fps orbit rotation, hardware WebGL depth-buffering, or interactive slice inspection.

### 10.2 `FuncAnimation` vs Manual Blitting

`matplotlib.animation.FuncAnimation` invokes a user callback `update(frame)` on a timer and optionally caches `Artist` patches when `blit=True`.
- **Rule**: `update(frame)` must return an iterable of *every* modified Artist when `blit=True`, and you should call `line.set_data(...)` rather than `ax.clear()` + `ax.plot(...)` inside the animation loop (rebuilding `Axes` every frame drops FPS from 60 to 3).

### 10.3 Production `rcParams` Tuning Table

| `rcParams` Key | Default | Production Recommendation | Why |
| :--- | :--- | :--- | :--- |
| `figure.max_open_warning` | `20` | `10` in dev, `0` if using `Figure()` | Catches forgotten `plt.close(fig)` early in tests |
| `path.simplify` | `True` | `True` | Ramer-Douglas-Peucker simplification reduces PDF/SVG size |
| `path.simplify_threshold` | `0.111` | `0.25` (dense time series) | Collapses sub-pixel collinear vertices without visual loss |
| `agg.path.chunksize` | `0` | `10000` | Prevents `OverflowError: Exceeded cell block limit` on >500k-pt lines |
| `savefig.dpi` | `'figure'` | `150` (web) / `300` (print) | Balances sharpness vs PNG/RGBA memory |
| `font.family` | `['sans-serif']` | `['DejaVu Sans', 'Arial']` | Guarantees glyph availability inside minimal Docker images |

### Scenario 23: `agg.path.chunksize` Guard for 1,000,000-Point Line Plots

```python
import matplotlib as mpl
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_million_point_line() -> Figure:
    """Prevent Agg 'Exceeded cell block limit' crash on 1M-point lines by
    enabling path chunking and sub-pixel path simplification.
    """
    rng = np.random.default_rng(42)
    y = np.cumsum(rng.normal(0, 0.1, 1_000_000))

    with mpl.rc_context({"agg.path.chunksize": 10_000, "path.simplify": True, "path.simplify_threshold": 0.2}):
        fig = Figure(figsize=(9, 4), dpi=130, layout="constrained")
        FigureCanvasAgg(fig)
        ax = fig.add_subplot(1, 1, 1)
        ax.plot(y, color="#0f766e", linewidth=0.6)
        ax.set_title("1,000,000-Point Random Walk (Chunked Agg)")
        return fig
```

### Scenario 24: 3D Loss Landscape Surface (`plot_surface` + Contour Projection)

```python
import numpy as np
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def plot_3d_loss_landscape() -> Figure:
    """Render a 3D optimization surface with a 2D contour projection on the floor."""
    x = np.linspace(-3.0, 3.0, 80)
    y = np.linspace(-3.0, 3.0, 80)
    X, Y = np.meshgrid(x, y)
    Z = (1 - X) ** 2 + 10 * (Y - X**2) ** 2  # Scaled Rosenbrock

    fig = Figure(figsize=(8, 5.5), dpi=130, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1, projection="3d")

    surf = ax.plot_surface(X, Y, np.log1p(Z), cmap="plasma", alpha=0.85, edgecolor="none")
    ax.contourf(X, Y, np.log1p(Z), zdir="z", offset=0.0, cmap="plasma", alpha=0.4)
    ax.set_zlim(0, 8)
    ax.set_xlabel("Weight W1")
    ax.set_ylabel("Weight W2")
    ax.set_zlabel("log(1 + Loss)")
    ax.set_title("Rosenbrock Loss Surface + Floor Contours")
    fig.colorbar(surf, ax=ax, shrink=0.6, pad=0.1)
    return fig
```

### Scenario 25: Plotly Interactive 3D Surface with Camera Presets

```python
import numpy as np
import plotly.graph_objects as go


def build_plotly_3d_surface() -> go.Figure:
    """Hardware-accelerated WebGL 3D surface with Z-buffer depth sorting."""
    grid = np.linspace(-2.5, 2.5, 60)
    X, Y = np.meshgrid(grid, grid)
    Z = np.sin(X**2 + Y**2) * np.exp(-0.2 * (X**2 + Y**2))

    fig = go.Figure(data=[go.Surface(z=Z, x=X, y=Y, colorscale="Viridis")])
    fig.update_layout(
        title="Interactive WebGL 3D Surface",
        scene={
            "xaxis_title": "X",
            "yaxis_title": "Y",
            "zaxis_title": "Amplitude",
            "camera": {"eye": {"x": 1.5, "y": 1.5, "z": 1.1}},
        },
        template="plotly_dark",
    )
    return fig
```

### Scenario 26: Exporting Multi-Page PDF Report with `PdfPages` (Zero Temp Files)

```python
from io import BytesIO
import numpy as np
from matplotlib.backends.backend_pdf import PdfPages
from matplotlib.figure import Figure


def build_multipage_pdf_report(n_pages: int = 3) -> bytes:
    """Assemble a multi-page PDF report directly into an in-memory BytesIO buffer."""
    buf = BytesIO()
    rng = np.random.default_rng(7)

    with PdfPages(buf) as pdf:
        for page in range(1, n_pages + 1):
            fig = Figure(figsize=(8.27, 5.5), dpi=150, layout="constrained")
            ax = fig.add_subplot(1, 1, 1)
            ax.plot(np.cumsum(rng.normal(0, 1, 200)), color="#1d4ed8", lw=1.5)
            ax.set_title(f"Quarterly Risk Tearsheet — Page {page}/{n_pages}")
            ax.grid(True, alpha=0.3)
            pdf.savefig(fig)
            fig.clear()

        # Attach PDF metadata
        info = pdf.infodict()
        info["Title"] = "Automated Risk Report"
        info["Author"] = "Quant Platform"

    return buf.getvalue()
```

### Scenario 27: Seaborn `PairGrid` with Custom Upper/Lower/Diagonal Renderers

```python
import numpy as np
import pandas as pd
import seaborn as sns


def build_asymmetric_pairgrid() -> sns.PairGrid:
    """Use PairGrid to show KDE contours on the lower triangle, scatter + regression
    on the upper triangle, and histograms on the diagonal.
    """
    rng = np.random.default_rng(19)
    df = pd.DataFrame(
        {
            "alpha": rng.normal(0, 1, 150),
            "beta": rng.normal(0, 1, 150),
            "gamma": rng.normal(0, 1, 150),
            "regime": np.repeat(["Bull", "Bear", "Sideways"], 50),
        }
    )
    df["beta"] = 0.7 * df["alpha"] + 0.5 * df["beta"]

    g = sns.PairGrid(df, hue="regime", diag_sharey=False, height=2.2)
    g.map_upper(sns.scatterplot, s=18, alpha=0.65)
    g.map_lower(sns.kdeplot, levels=4, warn_singular=False)
    g.map_diag(sns.histplot, kde=True, element="step", alpha=0.35)
    g.add_legend(title="Market Regime")
    return g
```

### Scenario 28: Matplotlib `FuncAnimation` with Safe `init_func` + `blit=True`

```python
from io import BytesIO
import numpy as np
from matplotlib.animation import FuncAnimation, PillowWriter
from matplotlib.backends.backend_agg import FigureCanvasAgg
from matplotlib.figure import Figure


def render_animated_gif(n_frames: int = 20) -> bytes:
    """Build an animated wave GIF without global pyplot state."""
    fig = Figure(figsize=(5, 3), dpi=100, layout="constrained")
    FigureCanvasAgg(fig)
    ax = fig.add_subplot(1, 1, 1)
    x = np.linspace(0, 2 * np.pi, 200)
    (line,) = ax.plot(x, np.sin(x), color="#2563eb", lw=2.0)
    ax.set_ylim(-1.3, 1.3)
    ax.set_title("Animated Phase Shift")

    def init():
        line.set_ydata(np.sin(x))
        return (line,)

    def update(frame: int):
        line.set_ydata(np.sin(x + 2 * np.pi * frame / n_frames))
        return (line,)

    anim = FuncAnimation(fig, update, frames=n_frames, init_func=init, blit=True, interval=50)
    buf = BytesIO()
    anim.save(buf, writer=PillowWriter(fps=20))
    return buf.getvalue()
```

### 10.4 Print & Screen DPI Sizing Reference Table

| Target Medium | Recommended `figsize` (in) | Recommended `dpi` | Resulting Pixel Dimensions | Typical PNG Size |
| :--- | :--- | :--- | :--- | :--- |
| Slack / Email Inline | `(8.0, 4.5)` | `150` | `1200 x 675` px | ~90 KB |
| Web Dashboard Card | `(6.5, 4.0)` | `144` (Retina) | `936 x 576` px | ~70 KB |
| Executive Slide (16:9) | `(13.33, 7.5)` | `150` | `2000 x 1125` px | ~180 KB |
| Print / LaTeX Double-Col | `(7.0, 4.5)` | `300` | `2100 x 1350` px | ~260 KB |
| Poster / High-Res Print | `(12.0, 8.0)` | `300` | `3600 x 2400` px | ~650 KB |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 12: Polars High-Performance](12_polars_high_performance_dataframes.md) | [➡️ Module 14: Pydantic v2 Validation](14_pydantic_v2_validation_and_settings.md) |
| :--- | :--- | :--- |
