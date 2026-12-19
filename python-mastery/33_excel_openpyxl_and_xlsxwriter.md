| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 32: Previous](32_previous_module.md) | [Module 34: SQLite3 & SQLModel ➡️](34_sqlite3_and_sqlmodel.md) |
| :--- | :---: | ---: |

# 📊 Module 33: Excel Automation — `openpyxl` & `XlsxWriter`

### Detailed Plain-English Explanation

**What they are & what problem they solve:**
Most business reports, financial models, and data exports are expected as real Microsoft Excel files (`.xlsx`), not plain `.csv` text files. A `.csv` file can only hold raw comma-separated text—it cannot store multiple tabs, fonts, colors, column widths, Excel formulas (`=SUM(...)`), or charts. **`openpyxl`** and **`XlsxWriter`** are Python libraries that let your code create and work with real `.xlsx` spreadsheets programmatically, without needing Microsoft Excel installed on the machine.

* **`openpyxl`** is an all-purpose Excel tool: it can **read** existing `.xlsx` files, **edit** them (such as updating a single cell or adding a new tab), and **create** new ones from scratch, complete with styling, formulas, and charts.
* **`XlsxWriter`** is a specialized **write-only** tool: it cannot open or modify an existing Excel file, but it is built for maximum speed and low memory usage when generating brand-new `.xlsx` reports from scratch.

**Key Technical Terms Defined:**
* **OOXML (Office Open XML):** The official file format behind `.xlsx` files. Even though an `.xlsx` file looks like a single document, it is actually a compressed `.zip` archive containing several structured `.xml` files (one for workbook metadata, one for shared text strings, one for styles, and one for each worksheet tab).
* **DOM (Document Object Model) Mode (Default):** When a library loads or builds an entire spreadsheet in your computer's RAM as a tree of Python objects so you can jump to any cell (`B5`, then `A1`) in any order. This is flexible for editing, but very large spreadsheets (e.g., 500,000 rows) can exhaust memory.
* **Streaming Mode (`read_only=True`, `write_only=True`, `constant_memory`):** A memory-saving technique where rows are processed one at a time in a single forward pass—either reading row-by-row from disk without loading the whole file into RAM (`read_only`), or writing each finished row straight to disk and discarding it from memory (`write_only` / `constant_memory`).

### For Java Developers

> **For Java Developers**: Think of **`openpyxl`** as **Apache POI (`XSSFWorkbook` + `SXSSFWorkbook`)** for full read/write/edit/styling/charting of `.xlsx` files, and **`XlsxWriter`** as a **high-speed write-only streaming engine** (closer to **Alibaba EasyExcel / FastExcel** or `SXSSFWorkbook` tuned purely for single-pass XML generation).

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Libraries (Raw CSV & Manual OOXML ZIP/XML) vs With Libraries](#2-without-libraries-raw-csv--manual-ooxml-zipxml-vs-with-libraries)
3. [`openpyxl` Deep Dive: Read, Write, Edit, Formulas, Styles, Conditional Formatting & Charts](#3-openpyxl-deep-dive)
4. [`openpyxl` Streaming Internals: `read_only=True` & `write_only=True`](#4-openpyxl-streaming-internals)
5. [`XlsxWriter` Deep Dive: Ultra-Fast Write-Only Generation & `constant_memory`](#5-xlsxwriter-deep-dive)
6. [OOXML Internals & Performance / Memory Benchmarks](#6-ooxml-internals--performance--memory-benchmarks)
7. [Final Real-Time Project: Automated Executive Financial & ML Metrics Workbook Generator](#7-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

### Library Overview & Input/Output (I/O) Signatures

| Library | Role | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`openpyxl`** | Full-featured `.xlsx` / `.xlsm` **read, edit, and write** library | File paths (`str`/`Path`), binary streams (`BytesIO`), Python primitives (`int`, `float`, `str`, `datetime`), `Style`/`Chart`/`Rule` objects | Modified or newly generated `.xlsx`/`.xlsm` workbooks, cell values/formulas, `Workbook` DOM |
| **`XlsxWriter`** | High-speed **write-only** `.xlsx` generator (no reading/editing) | File path or `BytesIO`, `Workbook(options)`, `write()` / `write_row()` primitives, `Format` / `Chart` objects | Optimized `.xlsx` file or byte stream written in a single forward pass |

### Java $\leftrightarrow$ Python Excel Ecosystem Translation Table

| Java (Apache POI / EasyExcel) | Python (`openpyxl` / `XlsxWriter`) | Notes |
| :--- | :--- | :--- |
| `new XSSFWorkbook(fis)` | `openpyxl.load_workbook("file.xlsx")` | Loads entire workbook XML DOM into memory |
| `new SXSSFWorkbook(100)` | `openpyxl.Workbook(write_only=True)` or `xlsxwriter.Workbook(..., {'constant_memory': True})` | Streams rows to disk instead of keeping all `Cell` objects in RAM |
| `StreamingReader.builder()` / EasyExcel | `openpyxl.load_workbook("file.xlsx", read_only=True, data_only=True)` | SAX/iterparse forward-only reader; minimal RAM |
| `workbook.createSheet("Summary")` | `wb.create_sheet("Summary")` / `wb.add_worksheet("Summary")` | Creates worksheet tab |
| `sheet.getRow(r).getCell(c)` | `ws.cell(row=r, column=c)` (1-based in `openpyxl`) / `ws.write(r, c, val)` (0-based in `XlsxWriter`) | **Critical difference**: `openpyxl` is **1-indexed** (`A1` = `(1, 1)`), `XlsxWriter` is **0-indexed** (`A1` = `(0, 0)`) |
| `CellStyle` + `Font` + `DataFormat` | `openpyxl.styles` (`Font`, `PatternFill`, `Border`, `Alignment`) / `wb.add_format({...})` | `XlsxWriter` formats are immutable dicts registered once at workbook level |
| `FormulaEvaluator` | Excel / LibreOffice recalculates on open (`data_only=True` reads cached value) | Neither `openpyxl` nor `XlsxWriter` executes Excel formulas at save time |

---

## 2. Without Libraries (Raw CSV & Manual OOXML ZIP/XML) vs With Libraries

### Without Libraries: Why CSV and Raw `zipfile` + `xml.etree.ElementTree` Break Down

An `.xlsx` file is just a **ZIP archive** containing XML files following the **ECMA-376 OpenXML (OOXML)** specification. Without `openpyxl` or `XlsxWriter`, you either:
1. **Dump a `.csv`**: Loses formulas, multi-sheet tabs, number formats (`$#,##0.00`), column widths, freeze panes, conditional formatting, and charts.
2. **Build the `.xlsx` ZIP manually**: Requires generating `[Content_Types].xml`, `_rels/.rels`, `xl/workbook.xml`, `xl/_rels/workbook.xml.rels`, `xl/styles.xml`, `xl/sharedStrings.xml`, and `xl/worksheets/sheet1.xml` with exact XML namespaces and escaping.

```python
import io
import zipfile
from xml.sax.saxutils import escape


def write_minimal_xlsx_without_libraries(output_path: str, rows: list[list[str]]) -> None:
    """Manually constructs a bare-bones valid .xlsx ZIP archive using only stdlib."""
    content_types = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">'
        '<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>'
        '<Default Extension="xml" ContentType="application/xml"/>'
        '<Override PartName="/xl/workbook.xml" '
        'ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>'
        '<Override PartName="/xl/worksheets/sheet1.xml" '
        'ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>'
        "</Types>"
    )
    rels = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
        '<Relationship Id="rId1" '
        'Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" '
        'Target="xl/workbook.xml"/>'
        "</Relationships>"
    )
    workbook_xml = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" '
        'xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">'
        '<sheets><sheet name="Sheet1" sheetId="1" r:id="rId1"/></sheets>'
        "</workbook>"
    )
    wb_rels = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
        '<Relationship Id="rId1" '
        'Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" '
        'Target="worksheets/sheet1.xml"/>'
        "</Relationships>"
    )

    sheet_rows = []
    for r_idx, row in enumerate(rows, start=1):
        cells = []
        for c_idx, val in enumerate(row, start=1):
            col_letter = chr(64 + c_idx)  # Breaks after column Z without base-26 logic!
            cells.append(f'<c r="{col_letter}{r_idx}" t="inlineStr"><is><t>{escape(str(val))}</t></is></c>')
        sheet_rows.append(f'<row r="{r_idx}">{"".join(cells)}</row>')

    sheet_xml = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">'
        f'<sheetData>{"".join(sheet_rows)}</sheetData>'
        "</worksheet>"
    )

    with zipfile.ZipFile(output_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
        zf.writestr("[Content_Types].xml", content_types)
        zf.writestr("_rels/.rels", rels)
        zf.writestr("xl/workbook.xml", workbook_xml)
        zf.writestr("xl/_rels/workbook.xml.rels", wb_rels)
        zf.writestr("xl/worksheets/sheet1.xml", sheet_xml)
```

### With Libraries (`openpyxl` / `XlsxWriter`)

```python
import xlsxwriter

with xlsxwriter.Workbook("clean_report.xlsx") as wb:
    ws = wb.add_worksheet("Summary")
    bold_currency = wb.add_format({"bold": True, "num_format": "$#,##0.00"})
    ws.write_row(0, 0, ["Quarter", "Revenue"])
    ws.write_row(1, 0, ["Q1", 125000.50])
    ws.write(1, 1, 125000.50, bold_currency)
```

> **Takeaway**: Hand-rolling OOXML breaks immediately on base-26 column indexing (`AA`, `XFD`), shared string deduplication, style index tables (`cellXfs`), date serial numbers (1900 leap-year bug compatibility), and chart relationship XML.

---

## 3. `openpyxl` Deep Dive

Install:
```bash
pip install openpyxl
```

### 3.1 Reading & Editing Existing Workbooks (`data_only` Pitfall)

When reading an existing workbook in `openpyxl`, there is one **critical rule** every engineer must know:
- `load_workbook("book.xlsx", data_only=False)` (default): Returns **formula strings** like `"=SUM(B2:B10)"`. If you edit and save, formulas are preserved.
- `load_workbook("book.xlsx", data_only=True)`: Returns the **last cached value** computed by Excel. **WARNING**: If you save a workbook opened with `data_only=True`, all formulas are permanently overwritten with static values (or `None` if never opened in Excel)!

```python
from pathlib import Path
from openpyxl import load_workbook

def inspect_and_patch_workbook(path: Path) -> None:
    # Open in default mode (data_only=False) to preserve formulas when saving
    wb = load_workbook(path)
    ws = wb["Financials"]

    # 1-based indexing: row 2, column 3 is C2
    print("Formula in C2:", ws["C2"].value)

    # Patch a value safely without destroying formulas elsewhere
    ws["B2"] = 185_000.00
    ws["B2"].number_format = "$#,##0.00"

    wb.save(path.with_name(f"patched_{path.name}"))
    wb.close()
```

### 3.2 Writing, Formulas, Styling, Conditional Formatting & Charts

```python
from openpyxl import Workbook
from openpyxl.styles import Font, PatternFill, Alignment, Border, Side
from openpyxl.formatting.rule import ColorScaleRule, CellIsRule
from openpyxl.chart import BarChart, Reference
from openpyxl.utils import get_column_letter


def build_styled_openpyxl_report(filename: str) -> None:
    wb = Workbook()
    ws = wb.active
    ws.title = "Regional Sales"

    # Freeze top header row and enable auto-filter
    ws.freeze_panes = "A2"
    ws.auto_filter.ref = "A1:D5"

    headers = ["Region", "Target", "Actual", "Variance"]
    ws.append(headers)

    # Style definitions (immutable-style usage recommended; reuse instances!)
    header_font = Font(name="Calibri", size=11, bold=True, color="FFFFFF")
    header_fill = PatternFill(fill_type="solid", start_color="1F4E78", end_color="1F4E78")
    thin_border = Border(
        left=Side(style="thin", color="D9D9D9"),
        right=Side(style="thin", color="D9D9D9"),
        top=Side(style="thin", color="D9D9D9"),
        bottom=Side(style="thin", color="D9D9D9"),
    )

    for col_idx in range(1, len(headers) + 1):
        cell = ws.cell(row=1, column=col_idx)
        cell.font = header_font
        cell.fill = header_fill
        cell.alignment = Alignment(horizontal="center", vertical="center")
        cell.border = thin_border

    rows = [
        ("North America", 500_000, 542_000),
        ("EMEA", 400_000, 385_000),
        ("APAC", 350_000, 410_000),
        ("LATAM", 150_000, 148_500),
    ]

    for row_idx, (region, target, actual) in enumerate(rows, start=2):
        ws.cell(row=row_idx, column=1, value=region).border = thin_border

        c_target = ws.cell(row=row_idx, column=2, value=target)
        c_target.number_format = "$#,##0"
        c_target.border = thin_border

        c_actual = ws.cell(row=row_idx, column=3, value=actual)
        c_actual.number_format = "$#,##0"
        c_actual.border = thin_border

        # Dynamic Excel formula for Variance
        c_var = ws.cell(row=row_idx, column=4, value=f"=C{row_idx}-B{row_idx}")
        c_var.number_format = "+$#,##0;-$#,##0;$0"
        c_var.border = thin_border

    # Summary Row with SUM formulas
    ws.cell(row=6, column=1, value="Total").font = Font(bold=True)
    for col_idx in (2, 3, 4):
        col_letter = get_column_letter(col_idx)
        total_cell = ws.cell(row=6, column=col_idx, value=f"=SUM({col_letter}2:{col_letter}5)")
        total_cell.font = Font(bold=True)
        total_cell.number_format = "$#,##0"

    # Conditional Formatting: Green for positive variance, Red for negative
    green_fill = PatternFill(start_color="C6EFCE", end_color="C6EFCE", fill_type="solid")
    red_fill = PatternFill(start_color="FFC7CE", end_color="FFC7CE", fill_type="solid")
    ws.conditional_formatting.add(
        "D2:D5",
        CellIsRule(operator="greaterThanOrEqual", formula=["0"], fill=green_fill),
    )
    ws.conditional_formatting.add(
        "D2:D5",
        CellIsRule(operator="lessThan", formula=["0"], fill=red_fill),
    )

    # Color scale on Actual column
    ws.conditional_formatting.add(
        "C2:C5",
        ColorScaleRule(
            start_type="min", start_color="F8696B",
            mid_type="percentile", mid_value=50, mid_color="FFEB84",
            end_type="max", end_color="63BE7B",
        ),
    )

    # Embedded Bar Chart
    chart = BarChart()
    chart.type = "col"
    chart.style = 10
    chart.title = "Target vs Actual Revenue by Region"
    chart.y_axis.title = "USD"
    data = Reference(ws, min_col=2, min_row=1, max_col=3, max_row=5)
    cats = Reference(ws, min_col=1, min_row=2, max_row=5)
    chart.add_data(data, titles_from_data=True)
    chart.set_categories(cats)
    chart.width = 16
    chart.height = 10
    ws.add_chart(chart, "F2")

    # Auto-fit column widths
    for col in ws.columns:
        max_len = max((len(str(c.value or "")) for c in col), default=10)
        ws.column_dimensions[get_column_letter(col[0].column)].width = max(max_len + 4, 12)

    wb.save(filename)
```

---

## 4. `openpyxl` Streaming Internals: `read_only=True` & `write_only=True`

Standard `openpyxl` builds a Python `Cell` object for every cell in memory (~1.5–2 KB per cell). A 500,000-row x 20-column sheet = **10 million `Cell` objects** $\rightarrow$ **~15 GB RAM** and OOM crash!

### 4.1 `read_only=True` (SAX / `iterparse` Streaming)
- Uses `xml.etree.ElementTree.iterparse` (or `lxml` if installed) to stream `<row>` elements one at a time.
- Returns `ReadOnlyCell` namedtuples/lightweight objects instead of mutable `Cell` DOM nodes.
- Memory stays flat (~20–40 MB) regardless of file size.
- **Must call `wb.close()`** explicitly to release the underlying ZIP file handle.

```python
from openpyxl import load_workbook

def stream_large_xlsx(path: str) -> float:
    """Streams a 1M-row workbook in constant memory."""
    wb = load_workbook(filename=path, read_only=True, data_only=True)
    try:
        ws = wb.active
        total = 0.0
        # values_only=True skips creating ReadOnlyCell wrappers entirely (fastest!)
        for row in ws.iter_rows(min_row=2, values_only=True):
            if row[2] is not None:
                total += float(row[2])
        return total
    finally:
        wb.close()
```

### 4.2 `write_only=True` (Streaming XML Writer)
- Bypasses the in-memory `Cell` grid entirely.
- You **cannot** access `ws["A1"]` randomly; you must append whole rows sequentially via `ws.append(row)`.
- To apply styles in `write_only=True`, wrap values in `openpyxl.cell.WriteOnlyCell(ws, value=...)`.

```python
from openpyxl import Workbook
from openpyxl.cell import WriteOnlyCell
from openpyxl.styles import Font

def stream_write_large_xlsx(path: str, num_rows: int = 100_000) -> None:
    wb = Workbook(write_only=True)
    ws = wb.create_sheet("StreamedData")

    bold = Font(bold=True)
    header_cells = []
    for h in ["ID", "Metric", "Score"]:
        cell = WriteOnlyCell(ws, value=h)
        cell.font = bold
        header_cells.append(cell)
    ws.append(header_cells)

    for i in range(1, num_rows + 1):
        ws.append([i, f"sample_{i}", (i % 100) / 100.0])

    wb.save(path)
```

---

## 5. `XlsxWriter` Deep Dive

Install:
```bash
pip install XlsxWriter
```

### Why `XlsxWriter`?
- **Write-only by design**: Cannot read or modify existing `.xlsx` files.
- **2x–4x faster** than `openpyxl` (even faster than `openpyxl(write_only=True)`) and supports **rich formatting, charts, sparklines, data validation, and conditional formatting even in `constant_memory` mode** (whereas `openpyxl(write_only=True)` has limited support for post-hoc sheet mutations).
- **0-indexed coordinates**: `ws.write(0, 0, "Header")` writes to `A1`.

### `constant_memory` Mode Internals
When `Workbook(path, {"constant_memory": True})` is enabled:
- Rows are flushed to a temporary file on disk as soon as you move to a **new row index** (`row + 1`).
- **Rule**: You must write strictly in **row-major order** (row 0, then row 1, then row 2...). Writing back to row 0 after writing row 1 is silently ignored in `constant_memory` mode!
- Also use `{"strings_to_urls": False}` if writing massive text datasets containing URLs (avoids regex scanning every string).

```python
import xlsxwriter


def generate_fast_xlsxwriter_report(path: str, num_rows: int = 100_000) -> None:
    options = {
        "constant_memory": True,
        "strings_to_urls": False,
        "default_date_format": "yyyy-mm-dd",
    }
    with xlsxwriter.Workbook(path, options) as wb:
        ws = wb.add_worksheet("Transactions")
        ws.freeze_panes(1, 0)

        # Formats are registered once in workbook styles table
        fmt_header = wb.add_format({
            "bold": True, "bg_color": "#1F4E78", "font_color": "#FFFFFF",
            "align": "center", "border": 1,
        })
        fmt_currency = wb.add_format({"num_format": "$#,##0.00"})
        fmt_pct = wb.add_format({"num_format": "0.00%"})

        headers = ["Txn_ID", "Segment", "Amount", "Margin"]
        ws.write_row(0, 0, headers, fmt_header)

        # Set column widths (0-indexed: col 0 to 3)
        ws.set_column(0, 0, 12)
        ws.set_column(1, 1, 18)
        ws.set_column(2, 3, 15)

        for r in range(1, num_rows + 1):
            ws.write_number(r, 0, r)
            ws.write_string(r, 1, "Enterprise" if r % 2 == 0 else "SMB")
            ws.write_number(r, 2, 1250.75 + (r % 500), fmt_currency)
            ws.write_number(r, 3, 0.245, fmt_pct)
```

---

## 6. OOXML Internals & Performance / Memory Benchmarks

### Inside an `.xlsx` Archive
```text
report.xlsx (ZIP container)
├── [Content_Types].xml          # MIME types for every XML part
├── _rels/.rels                  # Root relationship -> xl/workbook.xml
└── xl/
    ├── workbook.xml             # Sheet names, IDs, definedNames
    ├── styles.xml               # Fonts, fills, borders, numberFormats, cellXfs
    ├── sharedStrings.xml        # Deduplicated string pool (t="s" index lookup)
    ├── _rels/workbook.xml.rels  # Maps rId1..rIdN -> worksheets/charts
    ├── charts/chart1.xml        # Chart XML definitions
    └── worksheets/
        └── sheet1.xml           # <sheetData><row><c r="A1" s="1" t="s"><v>0</v></c></row></sheetData>
```

### Benchmark Comparison (100,000 Rows x 10 Columns = 1,000,000 Cells)

| Mode / Library | Peak RAM | Write Time (approx.) | Read/Edit Existing? | Full Styling + Charts? |
| :--- | :--- | :--- | :--- | :--- |
| **`openpyxl` (Standard DOM)** | ~900 MB – 1.4 GB | ~18 – 28 s | Yes | Yes |
| **`openpyxl` (`write_only=True`)** | ~35 – 60 MB | ~7 – 12 s | No (write-only) | Partial (inline styles only) |
| **`XlsxWriter` (Default)** | ~350 – 500 MB | ~4 – 7 s | No (write-only) | Yes |
| **`XlsxWriter` (`constant_memory=True`)** | **~15 – 30 MB** | **~3.5 – 6 s** | No (write-only) | Yes (row-major order) |
| **Java Apache POI `SXSSFWorkbook(100)`** | ~80 – 150 MB (JVM) | ~2.5 – 5 s | No (write-only) | Yes |

> **Rule of Thumb**:
> - Need to **read or modify** an existing `.xlsx` template? Use **`openpyxl`**.
> - Generating a **new report from scratch** (especially >20k rows or complex formatting)? Use **`XlsxWriter`** with `constant_memory=True`.

---

## 7. Final Real-Time Project

### Automated Executive Financial & ML Metrics Workbook Generator

This self-contained script uses **`XlsxWriter`** to generate a multi-tab executive workbook containing:
1. **`Executive_Summary`**: KPI cards, dynamic `SUM`/`AVERAGE`/`INDEX-MATCH` formulas, conditional formatting, and an embedded Line + Column combo chart.
2. **`ML_Model_Metrics`**: Model evaluation ledger (Precision, Recall, F1, AUC-ROC, Latency p95) with data bars and threshold highlighting.
3. **`Raw_Predictions_Stream`**: 25,000 streamed prediction rows demonstrating low-memory performance.

Save as `exec_workbook_generator.py` and run: `python exec_workbook_generator.py`

```python
"""Automated Executive Financial & ML Metrics Excel Workbook Generator.

Run:
    pip install XlsxWriter
    python exec_workbook_generator.py
"""

from __future__ import annotations

from dataclasses import dataclass
from datetime import date, timedelta
from pathlib import Path
import random
import time
import xlsxwriter


@dataclass(frozen=True)
class MonthlyFinancials:
    month: date
    revenue: float
    cogs: float
    opex: float
    ml_attributed_lift: float


@dataclass(frozen=True)
class ModelEvalMetric:
    model_name: str
    version: str
    precision: float
    recall: float
    f1_score: float
    auc_roc: float
    p95_latency_ms: float


def generate_executive_workbook(output_path: Path, stream_rows: int = 25_000) -> None:
    """Generates a multi-sheet executive workbook using XlsxWriter."""
    start = time.perf_counter()

    # Sample data
    base_date = date(2026, 1, 1)
    financials = [
        MonthlyFinancials(
            month=base_date + timedelta(days=30 * i),
            revenue=420_000 + i * 28_500 + random.randint(-8000, 12000),
            cogs=145_000 + i * 8_200,
            opex=110_000 + i * 3_500,
            ml_attributed_lift=32_000 + i * 6_400,
        )
        for i in range(6)
    ]

    ml_metrics = [
        ModelEvalMetric("ChurnXGBoost", "v2.4.1", 0.912, 0.884, 0.898, 0.946, 14.2),
        ModelEvalMetric("FraudLightGBM", "v3.1.0", 0.954, 0.901, 0.927, 0.978, 8.7),
        ModelEvalMetric("UpsellCatBoost", "v1.8.3", 0.845, 0.812, 0.828, 0.889, 19.5),
        ModelEvalMetric("RiskNeuralNet", "v1.2.0", 0.889, 0.875, 0.882, 0.931, 42.8),
    ]

    # Note: constant_memory=False here because Executive_Summary places charts & side tables;
    # for pure 100k+ row data tabs, you can use a dedicated constant_memory=True workbook.
    with xlsxwriter.Workbook(str(output_path), {"strings_to_urls": False}) as wb:
        # ------------------------------------------------------------------
        # Shared Workbook Formats
        # ------------------------------------------------------------------
        fmt_title = wb.add_format({
            "bold": True, "font_size": 16, "font_color": "#1F4E78",
        })
        fmt_header = wb.add_format({
            "bold": True, "bg_color": "#1F4E78", "font_color": "#FFFFFF",
            "align": "center", "valign": "vcenter", "border": 1,
        })
        fmt_date = wb.add_format({"num_format": "yyyy-mm", "align": "center", "border": 1})
        fmt_currency = wb.add_format({"num_format": "$#,##0", "border": 1})
        fmt_pct = wb.add_format({"num_format": "0.0%", "border": 1})
        fmt_dec = wb.add_format({"num_format": "0.000", "border": 1})
        fmt_ms = wb.add_format({"num_format": '0.0" ms"', "border": 1})
        fmt_total_lbl = wb.add_format({"bold": True, "bg_color": "#D9E1F2", "border": 1})
        fmt_total_curr = wb.add_format({
            "bold": True, "bg_color": "#D9E1F2", "num_format": "$#,##0", "border": 1,
        })
        fmt_total_pct = wb.add_format({
            "bold": True, "bg_color": "#D9E1F2", "num_format": "0.0%", "border": 1,
        })

        # ------------------------------------------------------------------
        # Sheet 1: Executive_Summary
        # ------------------------------------------------------------------
        ws_exec = wb.add_worksheet("Executive_Summary")
        ws_exec.hide_gridlines(2)
        ws_exec.freeze_panes(4, 0)

        ws_exec.write(0, 0, "Executive Financial & ML Attribution Summary (H1 2026)", fmt_title)

        headers = [
            "Month", "Revenue", "COGS", "OpEx",
            "EBITDA", "EBITDA Margin", "ML Lift ($)", "ML Share (%)",
        ]
        ws_exec.set_row(3, 24)
        ws_exec.write_row(3, 0, headers, fmt_header)

        for idx, item in enumerate(financials, start=4):
            excel_row = idx + 1  # 1-based for Excel formulas
            ws_exec.write_datetime(idx, 0, item.month, fmt_date)
            ws_exec.write_number(idx, 1, item.revenue, fmt_currency)
            ws_exec.write_number(idx, 2, item.cogs, fmt_currency)
            ws_exec.write_number(idx, 3, item.opex, fmt_currency)
            ws_exec.write_formula(idx, 4, f"=B{excel_row}-C{excel_row}-D{excel_row}", fmt_currency)
            ws_exec.write_formula(idx, 5, f"=E{excel_row}/B{excel_row}", fmt_pct)
            ws_exec.write_number(idx, 6, item.ml_attributed_lift, fmt_currency)
            ws_exec.write_formula(idx, 7, f"=G{excel_row}/B{excel_row}", fmt_pct)

        total_row_idx = 4 + len(financials)
        end_excel_row = total_row_idx
        ws_exec.write(total_row_idx, 0, "H1 Total", fmt_total_lbl)
        for col_idx, col_ltr in [(1, "B"), (2, "C"), (3, "D"), (4, "E"), (6, "G")]:
            ws_exec.write_formula(
                total_row_idx, col_idx,
                f"=SUM({col_ltr}5:{col_ltr}{end_excel_row})",
                fmt_total_curr,
            )
        ws_exec.write_formula(
            total_row_idx, 5,
            f"=E{total_row_idx + 1}/B{total_row_idx + 1}",
            fmt_total_pct,
        )
        ws_exec.write_formula(
            total_row_idx, 7,
            f"=G{total_row_idx + 1}/B{total_row_idx + 1}",
            fmt_total_pct,
        )

        ws_exec.set_column(0, 0, 12)
        ws_exec.set_column(1, 7, 15)

        # Conditional formatting on EBITDA Margin
        ws_exec.conditional_formatting(
            f"F5:F{end_excel_row}",
            {"type": "3_color_scale"},
        )

        # Embedded Chart: Revenue vs EBITDA
        chart = wb.add_chart({"type": "column"})
        chart.add_series({
            "name": "Revenue",
            "categories": f"=Executive_Summary!$A$5:$A${end_excel_row}",
            "values": f"=Executive_Summary!$B$5:$B${end_excel_row}",
            "fill": {"color": "#2F5597"},
        })
        chart.add_series({
            "name": "EBITDA",
            "categories": f"=Executive_Summary!$A$5:$A${end_excel_row}",
            "values": f"=Executive_Summary!$E$5:$E${end_excel_row}",
            "fill": {"color": "#548235"},
        })
        chart.set_title({"name": "Monthly Revenue vs EBITDA"})
        chart.set_y_axis({"num_format": "$#,##0", "major_gridlines": {"visible": True}})
        chart.set_size({"width": 640, "height": 340})
        ws_exec.insert_chart("A13", chart)

        # ------------------------------------------------------------------
        # Sheet 2: ML_Model_Metrics
        # ------------------------------------------------------------------
        ws_ml = wb.add_worksheet("ML_Model_Metrics")
        ws_ml.freeze_panes(1, 0)
        ml_headers = ["Model", "Version", "Precision", "Recall", "F1 Score", "AUC-ROC", "p95 Latency"]
        ws_ml.write_row(0, 0, ml_headers, fmt_header)

        for r, m in enumerate(ml_metrics, start=1):
            ws_ml.write_string(r, 0, m.model_name)
            ws_ml.write_string(r, 1, m.version)
            ws_ml.write_number(r, 2, m.precision, fmt_dec)
            ws_ml.write_number(r, 3, m.recall, fmt_dec)
            ws_ml.write_number(r, 4, m.f1_score, fmt_dec)
            ws_ml.write_number(r, 5, m.auc_roc, fmt_dec)
            ws_ml.write_number(r, 6, m.p95_latency_ms, fmt_ms)

        ws_ml.set_column(0, 1, 18)
        ws_ml.set_column(2, 6, 14)

        # Highlight high-latency models (> 25 ms) in red
        fmt_alert = wb.add_format({"bg_color": "#FFC7CE", "font_color": "#9C0006"})
        ws_ml.conditional_formatting(
            f"G2:G{len(ml_metrics) + 1}",
            {"type": "cell", "criteria": ">", "value": 25, "format": fmt_alert},
        )
        # Data bars on AUC-ROC
        ws_ml.conditional_formatting(
            f"F2:F{len(ml_metrics) + 1}",
            {"type": "data_bar", "bar_color": "#4472C4"},
        )

        # ------------------------------------------------------------------
        # Sheet 3: Raw_Predictions_Stream
        # ------------------------------------------------------------------
        ws_raw = wb.add_worksheet("Raw_Predictions_Stream")
        ws_raw.write_row(0, 0, ["Prediction_ID", "Model", "Score", "Latency_ms"], fmt_header)
        ws_raw.set_column(0, 3, 16)

        model_names = [m.model_name for m in ml_metrics]
        for i in range(1, stream_rows + 1):
            ws_raw.write_number(i, 0, i)
            ws_raw.write_string(i, 1, model_names[i % len(model_names)])
            ws_raw.write_number(i, 2, round(random.uniform(0.05, 0.99), 4), fmt_dec)
            ws_raw.write_number(i, 3, round(random.uniform(4.0, 35.0), 1), fmt_ms)

    elapsed = time.perf_counter() - start
    print(f"Generated {output_path} ({stream_rows:,} streamed rows) in {elapsed:.2f}s")


if __name__ == "__main__":
    generate_executive_workbook(Path("executive_financial_ml_report.xlsx"))
```

---

## Deep Technical Internals: OOXML, Memory Amplification & Streaming XML

### 1. Inside the `.xlsx` OOXML ZIP Archive

An `.xlsx` file is not a monolithic binary blob—it is a standard **PKZIP archive** conforming to ECMA-376 (Office Open XML). Every workbook is a directory tree of XML documents and `.rels` relationship manifests:

```text
report.xlsx (PKZIP archive)
├── [Content_Types].xml          # MIME type registry for every part in the archive
├── _rels/.rels                  # Root relationships -> points to xl/workbook.xml
├── docProps/
│   ├── core.xml                 # Author, created/modified timestamps, title
│   └── app.xml                  # Application version, sheet count, security flags
└── xl/
    ├── workbook.xml             # Sheet names, sheetIds, definedNames, calcPr
    ├── _rels/workbook.xml.rels  # Maps rId1 -> worksheets/sheet1.xml, styles.xml, sharedStrings.xml
    ├── styles.xml               # Deduplicated fonts, fills, borders, numFmts, cellXfs
    ├── sharedStrings.xml        # Global string-interning table (SST) for all string cells
    ├── calcChain.xml            # Dependency-ordered formula evaluation chain
    ├── worksheets/
    │   ├── sheet1.xml           # Grid data: <sheetData><row r="1"><c r="A1" t="s" s="1"><v>0</v></c>...
    │   └── _rels/sheet1.xml.rels# Links sheet1 to drawings/drawing1.xml, comments, tables
    ├── drawings/
    │   └── drawing1.xml         # Anchor coordinates + chart references
    └── charts/
        └── chart1.xml           # Series definitions, axes, titles
```

Understanding this layout explains almost every performance and compatibility quirk in Python Excel libraries:

1. **String Interning (`xl/sharedStrings.xml`)**:
   By default, Excel stores unique strings once in `sharedStrings.xml` and writes an integer index into `<c t="s"><v>42</v></c>` in `sheet1.xml`.
   - **Pros**: Massive disk savings when columns repeat categories (`"US-EAST"`, `"COMPLETED"`).
   - **Cons**: In `openpyxl` default mode, building the global string table requires keeping every unique string in RAM. In `XlsxWriter`, `constant_memory=True` switches strings to **inline strings** (`<c t="inlineStr"><is><t>...</t></is></c>`) so rows can be flushed immediately to disk without waiting to finalize a global SST.

2. **Style Deduplication (`xl/styles.xml`)**:
   Cells do not store `"bold=True, color=#FF0000"`. They store a single integer index `s="14"` pointing into `<cellXfs>` inside `styles.xml`. Excel has a hard limit of **65,430** unique cell format combinations (`XF` records) per workbook. Creating a new `Font()`/`PatternFill()` inside a 100,000-row loop in `openpyxl` (without caching) bloats `styles.xml` and corrupts the workbook in Excel.

3. **Formula Caching (`<f>` vs `<v>`)**:
   A formula cell in `sheet1.xml` contains **two** elements:
   ```xml
   <c r="C2" s="3">
     <f>SUM(A2:B2)</f>
     <v>150.25</v>
   </c>
   ```
   Neither `openpyxl` nor `XlsxWriter` includes an Excel calculation engine. When Python writes `=SUM(A2:B2)`, `<v>` is omitted (empty). Excel calculates `<v>` only when a human opens and saves the file in desktop Excel (or LibreOffice Calc). Consequently, reading a Python-generated file back with `openpyxl.load_workbook(..., data_only=True)` returns `None` for every formula cell unless Excel/LibreOffice evaluated and saved it first!

---

### 2. Memory Amplification: `openpyxl` DOM vs `read_only` vs `XlsxWriter` `constant_memory`

| Engine / Mode | Internal Representation | Peak RAM for 500k rows × 20 cols (10M cells) | Relative Speed | Supports Reading? | Supports Styling / Charts? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `openpyxl` (default) | Full Python object graph (`Cell`, `StyleProxy`, `Coordinate` per cell) | **~3.5 – 6.0 GB** (10×–20× XML size) | 1× (slowest) | Yes (random access) | Full |
| `openpyxl` (`read_only=True`) | `xml.etree.ElementTree.iterparse` streaming generator | **~15 – 40 MB** (constant) | ~4×–6× faster | Yes (forward-only) | Read-only (styles if `data_only=False`) |
| `openpyxl` (`write_only=True`) | `lxml` incremental XML writer + `WriteOnlyCell` | **~25 – 60 MB** (constant) | ~3×–5× faster | No | Partial (via `WriteOnlyCell`, charts supported) |
| `XlsxWriter` (default) | In-memory row/cell buffers before ZIP assembly | **~1.2 – 2.0 GB** | ~5×–8× faster | No | Full |
| `XlsxWriter` (`constant_memory=True`) | Streams each row to temp file on disk as XML; inline strings | **~10 – 25 MB** (constant) | ~6×–10× faster | No | Full (formats must be pre-registered; no out-of-order row writes) |

#### Why `openpyxl` Default Mode Amplifies Memory 10×–20×
Every `Cell` object in standard `openpyxl` allocates:
- Python object header + `__slots__` / `__dict__` overhead (~150–300 bytes)
- `StyleArray` / `StyleProxy` references
- Coordinate string or `(row, col)` tuple
- Value object (`int`, `float`, `str`, `datetime`)

For 10,000,000 cells, `10M × 350 bytes ≈ 3.5 GB` before Python's garbage collector even runs.

---

### 3. Complete API & Configuration Reference Tables

#### `openpyxl.load_workbook()` Parameters
| Parameter | Type | Default | Technical Behavior & Production Guidance |
| :--- | :--- | :--- | :--- |
| `filename` | `str \| Path \| IO[bytes]` | Required | File path or binary stream. In `read_only=True`, keep the file/stream open until iteration finishes. |
| `read_only` | `bool` | `False` | Uses streaming XML parser (`iterparse`). Cells are `ReadOnlyCell` (immutable). Must call `wb.close()` explicitly. |
| `keep_vba` | `bool` | `False` | Preserves `vbaProject.bin` macros in `.xlsm` files. Cannot be combined with `read_only=True`. |
| `data_only` | `bool` | `False` | Reads cached `<v>` values instead of `<f>` formula strings. Returns `None` if workbook was never evaluated by Excel. |
| `keep_links` | `bool` | `True` | Preserves cached external workbook link values. Set `False` to strip broken external `[1]Sheet1!A1` links. |
| `rich_text` | `bool` | `False` | Returns `CellRichText` objects for cells with mixed inline formatting (bold + normal in one cell). |

#### `xlsxwriter.Workbook(filename, options)` Options Dictionary
| Option Key | Type | Default | Technical Behavior & Production Guidance |
| :--- | :--- | :--- | :--- |
| `constant_memory` | `bool` | `False` | Flushes each completed row to temp XML on disk. **Rule**: Once you write row `N`, you cannot write to row `< N`. |
| `tmpdir` | `str` | OS temp | Directory for temporary XML files in `constant_memory` mode. Point to fast NVMe/RAM-backed storage in containers. |
| `strings_to_numbers` | `bool` | `False` | Auto-converts numeric strings (`"123.45"`) passed to `write()` into Excel numbers. Keep `False` for ZIP codes / IDs with leading zeros! |
| `strings_to_urls` | `bool` | `True` | Auto-converts `http://`, `https://`, `mailto:` strings into hyperlinks. Set `False` if exporting >65,530 URLs (Excel's hyperlink limit!). |
| `formulas_to_errors` | `bool` | `False` | Converts `#DIV/0!`, `#N/A` strings into formula errors. |
| `nan_inf_to_errors` | `bool` | `False` | Converts Python `float('nan')` and `float('inf')` into Excel `#NUM!` instead of raising `TypeError`. **Always enable for ML/scientific exports.** |
| `default_date_format` | `str` | `None` | Automatic `num_format` applied when writing `datetime.date` / `datetime.datetime` without an explicit format. |
| `in_memory` | `bool` | `False` | Builds the ZIP archive in `io.BytesIO` without touching disk. Mutually exclusive with `constant_memory=True`. |
| `use_zip64` | `bool` | `False` | Required if the resulting `.xlsx` exceeds 4 GB or contains >65,535 ZIP entries. |

#### Excel Number Format Codes (Quick Reference)
| Format String | Input Value | Rendered Output | Use Case |
| :--- | :--- | :--- | :--- |
| `#,##0` | `1234567.8` | `1,234,568` | Integer counts, headcount |
| `$#,##0.00;($#,##0.00);"-"` | `-450.5` | `($450.50)` | Accounting (red/parens for negatives, dash for zero) |
| `0.00%` | `0.1425` | `14.25%` | Conversion rates, margins, model recall |
| `yyyy-mm-dd hh:mm:ss` | `datetime(2025, 3, 1, 14, 5)` | `2025-03-01 14:05:00` | ISO-8601 audit timestamps |
| `0.00" ms"` | `18.432` | `18.43 ms` | Latency metrics (remains numeric for `AVERAGE()`!) |
| `@` | `"00421"` | `00421` | Text format; preserves leading zeros in ZIPs/SKUs |

---

## Production War Room RCAs (Real-World Incidents)

### RCA 1: Container OOMKilled (`Exit Code 137`) Exporting 250,000-Row Financial Ledger
- **Symptom**: A Kubernetes FastAPI worker with a 1 GB memory limit crashed with `OOMKilled` every month-end when exporting a 250,000-row × 25-column ledger to `.xlsx`.
- **Root Cause**: The endpoint used `openpyxl.Workbook()` in default DOM mode and created a fresh `Font(...)` and `NamedStyle` inside the row loop. 6.25M `Cell` objects + duplicated style proxies consumed >2.4 GB RSS.
- **Fix**: Switched to `xlsxwriter.Workbook(out, {"constant_memory": True, "nan_inf_to_errors": True})` with pre-allocated `Format` objects outside the loop (or `openpyxl.Workbook(write_only=True)` with `WriteOnlyCell`).
- **Verification**: Peak RSS dropped from 2.4 GB to **28 MB**; export runtime dropped from 74 seconds to **4.1 seconds**.

### RCA 2: Formula Cells Read Back as `None` in Downstream Audit Pipeline
- **Symptom**: An automated reconciliation job generated an `.xlsx` using `XlsxWriter` with `=SUM(B2:B500)` totals, then immediately passed the file to a validator using `openpyxl.load_workbook(path, data_only=True)`. Every total came back as `None`.
- **Root Cause**: `XlsxWriter` writes `<f>SUM(B2:B500)</f>` without a cached `<v>` value. `data_only=True` reads only `<v>`, which does not exist until Excel or LibreOffice recalculates and saves the workbook.
- **Fix**: Either (a) compute totals in Python and write the value using `write_formula(row, col, "=SUM(...)", fmt, value=py_total)` (XlsxWriter's 5th `value` parameter populates `<v>`!), or (b) run `soffice --headless --convert-to xlsx` in a sandboxed step before `data_only=True` ingestion.
- **Verification**: Validator read exact cached totals without launching desktop Excel.

### RCA 3: Corrupt Workbook Warning ("Excel found unreadable content") on Hyperlink Export
- **Symptom**: Exporting a 90,000-row URL audit log with `XlsxWriter` produced a file that triggered Excel's repair dialog, stripping all hyperlinks.
- **Root Cause**: Excel's OOXML specification limits a single worksheet to **65,530** hyperlinks. `XlsxWriter` has `strings_to_urls=True` by default, so writing 90,000 `https://...` strings exceeded the worksheet hyperlink table limit.
- **Fix**: Passed `{"strings_to_urls": False}` to `xlsxwriter.Workbook(...)` and explicitly wrote clickable `write_url()` only for the top 1,000 priority rows (or split across sheets).
- **Verification**: Workbook opened cleanly in Excel 365 and LibreOffice with zero repair warnings.

### RCA 4: `TypeError: NAN/INF not supported in write_number()` in ML Experiment Report
- **Symptom**: Nightly ML evaluation job crashed mid-export when one experimental model produced `float('nan')` for division-by-zero F1 score.
- **Root Cause**: IEEE 754 `NaN` and `Inf` are invalid in OOXML `<v>` numeric elements; `XlsxWriter` raises `TypeError` by default.
- **Fix**: Enabled `{"nan_inf_to_errors": True}` in `Workbook` options, or explicitly sanitized `math.isfinite(val)` before `write_number()`.
- **Verification**: Export completed cleanly, rendering `#NUM!` in the affected cell and preserving all other metrics.

### RCA 5: Broken `read_only=True` `max_row` Returning `None` or `1`
- **Symptom**: A data ingestion script using `openpyxl.load_workbook(path, read_only=True)` checked `ws.max_row` to allocate a progress bar and got `1` (or `None`) for a 120,000-row file exported by a third-party ERP.
- **Root Cause**: `read_only=True` reads `ws.max_row` from the `<dimension ref="A1:Z120000"/>` XML tag. Many third-party exporters omit `<dimension>` or write `<dimension ref="A1"/>`.
- **Fix**: Called `ws.reset_dimensions()` before iterating, or avoided relying on `ws.max_row` in `read_only` mode by streaming `ws.iter_rows(values_only=True)` directly.
- **Verification**: All 120,000 rows were ingested reliably regardless of missing `<dimension>` metadata.

### RCA 6: Leading Zeros Stripped from ZIP Codes & Employee IDs
- **Symptom**: `"00421"` (Boston ZIP) became `421` when opened in Excel or written via `write()`.
- **Root Cause**: `strings_to_numbers=True` was enabled, or CSV-style `write()` coerced numeric-looking strings.
- **Fix**: Always use `ws.write_string(r, c, zip_code, fmt_text)` where `fmt_text = wb.add_format({"num_format": "@"})`.
- **Verification**: `"00421"` remained a string `<c t="s">` / `<c t="inlineStr">` with text format `@`.


---

## 16 Technical Deep-Dive Scenarios (Runnable Reference Code)

### Scenario 1: Inspecting the Raw OOXML ZIP Archive (`xl/worksheets/sheet1.xml`, `sharedStrings.xml`, `styles.xml`)

Understanding what Python actually writes inside the `.xlsx` ZIP container makes debugging style/formula issues trivial.

```python
import io
import zipfile
import xml.etree.ElementTree as ET
import xlsxwriter


def inspect_ooxml_parts() -> None:
    # Build a small workbook in memory
    buf = io.BytesIO()
    wb = xlsxwriter.Workbook(buf, {"in_memory": True})
    ws = wb.add_worksheet("Ledger")

    bold = wb.add_format({"bold": True, "num_format": "$#,##0.00"})
    ws.write_string(0, 0, "Account", bold)
    ws.write_string(0, 1, "Balance", bold)
    ws.write_string(1, 0, "Cash")
    ws.write_number(1, 1, 12500.50, bold)
    ws.write_formula(2, 1, "=SUM(B2:B2)", bold, 12500.50)  # Note: cached value 12500.50
    wb.close()

    buf.seek(0)
    with zipfile.ZipFile(buf, "r") as zf:
        print("Archive members:")
        for info in zf.infolist():
            print(f"  {info.filename:<35} {info.file_size:>8} bytes")

        # Parse sheet1.xml to inspect <c>, <f>, and <v> elements
        sheet_xml = zf.read("xl/worksheets/sheet1.xml")
        root = ET.fromstring(sheet_xml)
        ns = {"s": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
        print("\nCells in xl/worksheets/sheet1.xml:")
        for cell in root.findall(".//s:c", ns):
            ref = cell.attrib.get("r")
            ctype = cell.attrib.get("t", "n")  # 's' = shared string, 'n' = numeric/formula
            style_idx = cell.attrib.get("s", "0")
            f_node = cell.find("s:f", ns)
            v_node = cell.find("s:v", ns)
            print(
                f"  {ref}: type={ctype}, style_idx={style_idx}, "
                f"formula={f_node.text if f_node is not None else None}, "
                f"value={v_node.text if v_node is not None else None}"
            )


if __name__ == "__main__":
    inspect_ooxml_parts()
```

---

### Scenario 2: Constant-Memory `openpyxl` `read_only=True` Streaming Ingestion

Never load a 100 MB `.xlsx` into `openpyxl` default DOM mode. Use `read_only=True` with `reset_dimensions()` and explicit `wb.close()`.

```python
import time
from pathlib import Path
import openpyxl


def stream_large_workbook(path: Path) -> dict[str, float]:
    """Stream-aggregates a large workbook in constant ~25 MB RAM."""
    t0 = time.perf_counter()
    # read_only=True uses xml.etree.ElementTree.iterparse; data_only=True reads cached <v>
    wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    total_rows = 0
    revenue_sum = 0.0

    try:
        ws = wb.active
        # Defensive: some ERP exporters write a stale <dimension ref="A1"/>
        ws.reset_dimensions()

        row_iter = ws.iter_rows(values_only=True)
        headers = next(row_iter, None)
        if not headers:
            return {"rows": 0, "revenue_sum": 0.0, "elapsed_s": 0.0}

        for row in row_iter:
            total_rows += 1
            # Assume column 2 is numeric revenue
            val = row[2] if len(row) > 2 else None
            if isinstance(val, (int, float)):
                revenue_sum += float(val)
    finally:
        # CRITICAL: read_only=True holds an open ZipFile handle until close()
        wb.close()

    return {
        "rows": total_rows,
        "revenue_sum": revenue_sum,
        "elapsed_s": round(time.perf_counter() - t0, 3),
    }
```

---

### Scenario 3: `openpyxl` `write_only=True` with `WriteOnlyCell` (Styled Streaming Writer)

When you must use `openpyxl` (e.g., to stay on one dependency) for large exports, `write_only=True` + `WriteOnlyCell` avoids the 10×–20× DOM bloat while still supporting fonts, fills, and number formats.

```python
from pathlib import Path
import openpyxl
from openpyxl.cell import WriteOnlyCell
from openpyxl.styles import Font, PatternFill, Alignment


def export_styled_write_only(path: Path, row_count: int = 100_000) -> None:
    wb = openpyxl.Workbook(write_only=True)
    ws = wb.create_sheet("Transactions")

    # Pre-create immutable style objects ONCE outside the loop!
    header_font = Font(name="Calibri", size=11, bold=True, color="FFFFFF")
    header_fill = PatternFill(fill_type="solid", start_color="1F4E78", end_color="1F4E78")
    currency_fmt = "$#,##0.00"
    alert_fill = PatternFill(fill_type="solid", start_color="FFC7CE", end_color="FFC7CE")

    # Set column widths BEFORE appending rows
    ws.column_dimensions["A"].width = 14
    ws.column_dimensions["B"].width = 22
    ws.column_dimensions["C"].width = 16

    headers = []
    for title in ("Tx_ID", "Merchant", "Amount"):
        cell = WriteOnlyCell(ws, value=title)
        cell.font = header_font
        cell.fill = header_fill
        cell.alignment = Alignment(horizontal="center")
        headers.append(cell)
    ws.append(headers)

    for i in range(1, row_count + 1):
        amount = (i % 500) * 1.75 - 50.0
        c_amt = WriteOnlyCell(ws, value=amount)
        c_amt.number_format = currency_fmt
        if amount < 0:
            c_amt.fill = alert_fill
        # Plain primitives can be mixed with WriteOnlyCell in the same row
        ws.append([f"TX-{i:07d}", f"Merchant_{i % 40}", c_amt])

    wb.save(path)
```

---

### Scenario 4: `openpyxl` Style Caching to Avoid the 65,430 `cellXfs` Limit

In standard `openpyxl` mode, mutating `cell.font = Font(...)` per cell creates duplicate style entries. Cache styles by a tuple key.

```python
from functools import lru_cache
from openpyxl.styles import Font, PatternFill


@lru_cache(maxsize=256)
def get_cached_font(bold: bool = False, color: str = "000000", size: int = 11) -> Font:
    return Font(name="Calibri", size=size, bold=bold, color=color)


@lru_cache(maxsize=256)
def get_cached_fill(hex_color: str) -> PatternFill:
    return PatternFill(fill_type="solid", start_color=hex_color, end_color=hex_color)
```

---

### Scenario 5: Pivot-Ready Structured Excel Tables (`ws.add_table()`) in `XlsxWriter`

Excel Tables (`ListObject`) give users auto-filters, banded rows, structured formula references (`Table1[Amount]`), and automatic range expansion when feeding PivotTables.

```python
from pathlib import Path
import xlsxwriter


def create_pivot_ready_table(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Sales_Data")

    fmt_curr = wb.add_format({"num_format": "$#,##0.00"})
    fmt_date = wb.add_format({"num_format": "yyyy-mm-dd"})

    rows = [
        ["2025-01-05", "North", "Enterprise", 12, 48000.00],
        ["2025-01-08", "West", "SMB", 45, 18900.00],
        ["2025-01-12", "North", "Enterprise", 8, 32000.00],
        ["2025-01-19", "EMEA", "Mid-Market", 20, 27500.00],
    ]

    # add_table automatically writes headers, styles, filters, and a Total Row!
    ws.add_table(
        0, 0, len(rows), 4,
        {
            "name": "tbl_Sales",
            "style": "Table Style Medium 9",
            "total_row": True,
            "data": rows,
            "columns": [
                {"header": "Order_Date", "total_string": "Total", "format": fmt_date},
                {"header": "Region"},
                {"header": "Segment"},
                {"header": "Seats", "total_function": "sum"},
                {"header": "Revenue", "total_function": "sum", "format": fmt_curr},
            ],
        },
    )
    ws.set_column(0, 4, 16)
    wb.close()
```

---

### Scenario 6: Data Validation Dropdowns (List & Cross-Sheet Reference)

Prevent bad human input in Excel templates using `data_validation` with both inline lists and dynamic sheet ranges.

```python
from pathlib import Path
import xlsxwriter


def create_validated_template(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws_input = wb.add_worksheet("Budget_Input")
    ws_ref = wb.add_worksheet("Lookup_Lists")
    ws_ref.hide()  # Hide reference sheet from casual editors

    departments = ["Engineering", "Data Science", "Platform", "Security", "Finance"]
    for idx, dept in enumerate(departments):
        ws_ref.write_string(idx, 0, dept)

    ws_input.write_row(0, 0, ["Department", "Quarter", "Requested_USD"])
    ws_input.set_column(0, 2, 20)

    # Cross-sheet dropdown for Department (A2:A100)
    ws_input.data_validation(
        "A2:A100",
        {
            "validate": "list",
            "source": f"=Lookup_Lists!$A$1:$A${len(departments)}",
            "input_title": "Select Department",
            "input_message": "Choose an approved cost center.",
            "error_title": "Invalid Department",
            "error_message": "Please select a value from the dropdown.",
        },
    )

    # Inline dropdown for Quarter (B2:B100)
    ws_input.data_validation(
        "B2:B100",
        {"validate": "list", "source": ["Q1", "Q2", "Q3", "Q4"]},
    )

    # Numeric range validation for Budget (C2:C100)
    ws_input.data_validation(
        "C2:C100",
        {
            "validate": "decimal",
            "criteria": "between",
            "minimum": 0,
            "maximum": 5_000_000,
        },
    )
    wb.close()
```

---

### Scenario 7: Advanced Conditional Formatting (3-Color Scales, Icon Sets, Formula Rules)

```python
from pathlib import Path
import xlsxwriter


def create_heatmap_report(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("SLA_Heatmap")

    ws.write_row(0, 0, ["Service", "p99_ms", "Error_Rate", "Status"])
    services = [
        ("auth-api", 12.4, 0.001, "OK"),
        ("billing-worker", 84.2, 0.025, "WARN"),
        ("search-index", 142.0, 0.061, "CRIT"),
        ("edge-proxy", 6.1, 0.0002, "OK"),
    ]
    fmt_pct = wb.add_format({"num_format": "0.00%"})
    for r, (name, lat, err, status) in enumerate(services, start=1):
        ws.write_string(r, 0, name)
        ws.write_number(r, 1, lat)
        ws.write_number(r, 2, err, fmt_pct)
        ws.write_string(r, 3, status)

    # 3-Color Scale on p99 latency (green -> yellow -> red)
    ws.conditional_formatting(
        "B2:B5",
        {
            "type": "3_color_scale",
            "min_color": "#63BE7B",
            "mid_color": "#FFEB84",
            "max_color": "#F8696B",
        },
    )

    # Traffic-light icon set on Error_Rate
    ws.conditional_formatting(
        "C2:C5",
        {"type": "icon_set", "icon_style": "3_traffic_lights", "reverse_icons": True},
    )

    # Row-level formula highlight when Status == "CRIT"
    fmt_crit = wb.add_format({"bg_color": "#FFC7CE", "bold": True})
    ws.conditional_formatting(
        "A2:D5",
        {"type": "formula", "criteria": '=$D2="CRIT"', "format": fmt_crit},
    )
    wb.close()
```

---

### Scenario 8: Rich Text Cells (Mixed Inline Bold, Color & Subscript in One Cell)

```python
from pathlib import Path
import xlsxwriter


def write_rich_text_notes(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Summary")
    ws.set_column(0, 0, 65)

    bold_blue = wb.add_format({"bold": True, "color": "#1F4E78"})
    red_alert = wb.add_format({"bold": True, "color": "#C00000"})
    italic_gray = wb.add_format({"italic": True, "color": "#595959"})

    # Alternating format, string pairs; trailing format applies to whole cell
    ws.write_rich_string(
        "A1",
        bold_blue, "KPI Alert: ",
        "Checkout conversion dropped by ",
        red_alert, "-3.4% ",
        italic_gray, "(vs. 7-day rolling baseline).",
    )
    wb.close()
```

---

### Scenario 9: Auto-Fitting Column Widths Safely in Python

Excel does not store an "auto-fit" flag in OOXML; the application calculates widths at open time. You can approximate column widths accurately in Python by tracking max character length + padding.

```python
from typing import Any
import xlsxwriter


class AutoFitSheet:
    """Thin wrapper around XlsxWriter worksheet that tracks max column widths."""

    def __init__(self, ws: xlsxwriter.worksheet.Worksheet, padding: int = 3, max_width: int = 60) -> None:
        self.ws = ws
        self.padding = padding
        self.max_width = max_width
        self._widths: dict[int, int] = {}

    def write(self, row: int, col: int, value: Any, fmt: Any = None) -> None:
        self.ws.write(row, col, value, fmt)
        text_len = len(str(value)) if value is not None else 0
        self._widths[col] = max(self._widths.get(col, 8), min(text_len + self.padding, self.max_width))

    def apply_column_widths(self) -> None:
        for col, width in self._widths.items():
            self.ws.set_column(col, col, width)
```

---

### Scenario 10: Streaming `.xlsx` Directly to HTTP Response (`FastAPI` + `BytesIO`)

Avoid writing temp files to container disk for small-to-medium exports by building the workbook in `io.BytesIO` with `in_memory=True`.

```python
import io
import xlsxwriter


def build_xlsx_bytes(records: list[dict[str, object]]) -> bytes:
    buf = io.BytesIO()
    # in_memory=True keeps the ZIP archive entirely in RAM
    wb = xlsxwriter.Workbook(buf, {"in_memory": True, "nan_inf_to_errors": True})
    ws = wb.add_worksheet("Export")

    if records:
        headers = list(records[0].keys())
        fmt_hdr = wb.add_format({"bold": True, "bg_color": "#D9E1F2"})
        ws.write_row(0, 0, headers, fmt_hdr)
        for r_idx, rec in enumerate(records, start=1):
            ws.write_row(r_idx, 0, [rec.get(h) for h in headers])

    wb.close()
    buf.seek(0)
    return buf.getvalue()
```

---

### Scenario 11: Writing Formulas with Pre-Computed Cached `<v>` Values

Solve the `data_only=True` `None` problem permanently by supplying the 5th argument (`value`) to `write_formula()`.

```python
from pathlib import Path
import openpyxl
import xlsxwriter


def write_and_verify_cached_formula(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Totals")
    values = [100, 250, 150]
    for r, v in enumerate(values):
        ws.write_number(r, 0, v)

    # Supplying Python-computed sum as the 5th arg populates <v>500</v> in sheet1.xml
    ws.write_formula(3, 0, "=SUM(A1:A3)", None, sum(values))
    wb.close()

    # Now openpyxl data_only=True reads 500 instead of None!
    ro_wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    print("Cached formula value:", ro_wb["Totals"]["A4"].value)
    ro_wb.close()
```

---

### Scenario 12: Worksheet Protection with Selectively Unlocked Input Cells

Lock formula and header cells while allowing analysts to edit only designated input cells.

```python
from pathlib import Path
import xlsxwriter


def create_protected_model(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Pricing_Model")

    # By default, all Excel formats have locked=True
    fmt_locked_formula = wb.add_format({"locked": True, "bg_color": "#F2F2F2", "num_format": "$#,##0.00"})
    fmt_unlocked_input = wb.add_format({"locked": False, "bg_color": "#FFF2CC", "num_format": "$#,##0.00"})

    ws.write_string("A1", "Unit_Cost (Editable)")
    ws.write_number("B1", 42.50, fmt_unlocked_input)

    ws.write_string("A2", "Markup_25pct (Locked)")
    ws.write_formula("B2", "=B1*1.25", fmt_locked_formula, 53.125)

    # Enable protection (all locked=True cells become read-only)
    ws.protect("audit-lock-2025", {"select_unlocked_cells": True, "select_locked_cells": True})
    ws.set_column(0, 1, 24)
    wb.close()
```

---

### Scenario 13: Secondary-Axis Combo Chart (Column Revenue + Line Margin %)

```python
from pathlib import Path
import xlsxwriter


def create_combo_chart(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Margins")
    fmt_curr = wb.add_format({"num_format": "$#,##0"})
    fmt_pct = wb.add_format({"num_format": "0.0%"})

    ws.write_row(0, 0, ["Quarter", "Revenue", "Margin_Pct"])
    data = [("Q1", 120_000, 0.21), ("Q2", 145_000, 0.24), ("Q3", 160_000, 0.22), ("Q4", 210_000, 0.28)]
    for r, (q, rev, m) in enumerate(data, start=1):
        ws.write_string(r, 0, q)
        ws.write_number(r, 1, rev, fmt_curr)
        ws.write_number(r, 2, m, fmt_pct)

    col_chart = wb.add_chart({"type": "column"})
    col_chart.add_series({
        "name": "Revenue",
        "categories": "=Margins!$A$2:$A$5",
        "values": "=Margins!$B$2:$B$5",
    })

    line_chart = wb.add_chart({"type": "line"})
    line_chart.add_series({
        "name": "Margin %",
        "categories": "=Margins!$A$2:$A$5",
        "values": "=Margins!$C$2:$C$5",
        "y2_axis": True,
        "marker": {"type": "circle", "size": 6},
    })

    col_chart.combine(line_chart)
    col_chart.set_y_axis({"name": "Revenue ($)"})
    col_chart.set_y2_axis({"name": "Gross Margin (%)"})
    ws.insert_chart("E2", col_chart)
    wb.close()
```

---

### Scenario 14: Sparklines for Compact Row-Level Trends

```python
from pathlib import Path
import xlsxwriter


def add_kpi_sparklines(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Weekly_Trend")
    ws.write_row(0, 0, ["Metric", "W1", "W2", "W3", "W4", "Trend"])

    rows = [
        ["DAU", 1200, 1350, 1490, 1620],
        ["Errors", 45, 32, 28, 19],
    ]
    for r, row in enumerate(rows, start=1):
        ws.write_row(r, 0, row)
        ws.add_sparkline(
            r, 5,
            {
                "range": f"Weekly_Trend!B{r + 1}:E{r + 1}",
                "type": "line",
                "markers": True,
                "high_point": True,
                "low_point": True,
            },
        )
    wb.close()
```

---

### Scenario 15: Dynamic Named Ranges & Cross-Sheet `XLOOKUP` / `INDEX-MATCH`

```python
from pathlib import Path
import xlsxwriter


def create_named_range_lookup(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws_rates = wb.add_worksheet("FX_Rates")
    ws_calc = wb.add_worksheet("Invoice_Calc")

    rates = [("USD", 1.0), ("EUR", 1.08), ("GBP", 1.27), ("JPY", 0.0067)]
    ws_rates.write_row(0, 0, ["Currency", "USD_Rate"])
    for r, (ccy, rate) in enumerate(rates, start=1):
        ws_rates.write_string(r, 0, ccy)
        ws_rates.write_number(r, 1, rate)

    wb.define_name("FX_Codes", "=FX_Rates!$A$2:$A$5")
    wb.define_name("FX_Multipliers", "=FX_Rates!$B$2:$B$5")

    ws_calc.write_row(0, 0, ["Currency", "Local_Amount", "USD_Equivalent"])
    ws_calc.write_string(1, 0, "EUR")
    ws_calc.write_number(1, 1, 5000)
    # Portable INDEX/MATCH works in all Excel versions (unlike newer XLOOKUP)
    ws_calc.write_formula(1, 2, "=B2*INDEX(FX_Multipliers,MATCH(A2,FX_Codes,0))")
    wb.close()
```

---

### Scenario 16: Safe Timezone-Aware `datetime` Normalization for Excel

Excel's serial date format has **no timezone concept**. Passing a timezone-aware `datetime` (`tzinfo is not None`) to `openpyxl` or `XlsxWriter` raises `TypeError` or `ValueError`. Always convert to UTC (or target business timezone) and strip `tzinfo`.

```python
from datetime import datetime, timezone
from zoneinfo import ZoneInfo


def to_excel_naive_datetime(dt: datetime, target_tz: str = "America/New_York") -> datetime:
    """Converts aware datetimes to target timezone and strips tzinfo for Excel."""
    if dt.tzinfo is None:
        return dt
    return dt.astimezone(ZoneInfo(target_tz)).replace(tzinfo=None)


if __name__ == "__main__":
    utc_now = datetime.now(timezone.utc)
    excel_dt = to_excel_naive_datetime(utc_now)
    print("Excel-safe naive datetime:", excel_dt, "tzinfo:", excel_dt.tzinfo)
```


---

## Deep Dive: Excel Date Serial System, Formula Injection Defense & Print Engineering

### 1. The Excel 1900 Leap-Year Bug & Serial Date Internals

Excel does not have a native `DATE` XML type. Instead, dates and times are stored as **IEEE 754 floating-point numbers** formatted with a date `num_format`:
- **Integer part**: Days elapsed since `1899-12-31` (day `1` = `1900-01-01`).
- **Fractional part**: Fraction of a 24-hour day (`0.5` = `12:00:00`, `0.25` = `06:00:00`).
- **The 1900 Leap-Year Bug**: For backward compatibility with Lotus 1-2-3, Excel treats **1900 as a leap year**, assigning serial `60` to the non-existent date `1900-02-29`. Any date on or after `1900-03-01` (serial `>= 61`) is shifted by +1 relative to true proleptic Gregorian day counts.
- **1904 Epoch**: Legacy Mac Excel workbooks sometimes set `<workbookPr date1904="1"/>`, shifting all serial dates by **1,462 days** (`1904-01-01` = serial `0`). Always check `wb.epoch` in `openpyxl`!

```python
from datetime import datetime, timedelta


def excel_serial_to_datetime(serial: float, date1904: bool = False) -> datetime:
    """Converts an Excel numeric date serial to a Python datetime."""
    if date1904:
        return datetime(1904, 1, 1) + timedelta(days=serial)
    # Account for Lotus 1-2-3 1900-02-29 phantom leap day (serial 60)
    if serial >= 60:
        serial -= 1
    return datetime(1899, 12, 31) + timedelta(days=serial)


def datetime_to_excel_serial(dt: datetime, date1904: bool = False) -> float:
    """Converts a naive Python datetime to an Excel numeric date serial."""
    if date1904:
        delta = dt - datetime(1904, 1, 1)
        return delta.total_seconds() / 86400.0
    delta = dt - datetime(1899, 12, 31)
    serial = delta.total_seconds() / 86400.0
    return serial + 1.0 if serial >= 60.0 else serial


if __name__ == "__main__":
    sample = datetime(2025, 6, 15, 14, 30, 0)
    s = datetime_to_excel_serial(sample)
    print(f"{sample.isoformat()} -> serial {s:.6f} -> {excel_serial_to_datetime(s)}")
```

---

### 2. Print & Page Setup Reference for Board-Ready PDF Exports

When executives print `.xlsx` reports or convert them to PDF via Excel/LibreOffice, unconfigured sheets split awkwardly across 6 pages. Configure print geometry explicitly:

| Method | Recommended Production Setting | Purpose |
| :--- | :--- | :--- |
| `ws.set_landscape()` | Landscape for >6 columns | Prevents horizontal page splits |
| `ws.set_paper(1)` | `1` = US Letter, `9` = A4 | Ensures consistent pagination across locales |
| `ws.fit_to_pages(1, 0)` | `1` page wide, `0` (auto) pages tall | Shrinks columns to fit 1 page width; flows rows naturally |
| `ws.repeat_rows(0)` | Repeat header row 1 on every printed page | Keeps column headers visible on multi-page PDFs |
| `ws.set_margins(0.5, 0.5, 0.75, 0.75)` | Narrow left/right margins (inches) | Maximizes usable table width |
| `ws.set_footer("&CPage &P of &N&RConfidential")` | Centered page counter + right classification | Audit-ready pagination footer |
| `ws.hide_gridlines(2)` | Hide on-screen & printed gridlines (use borders) | Clean publication-grade look |

---

### Scenario 17: End-to-End Streaming ETL (`openpyxl read_only` -> Transform -> `XlsxWriter constant_memory`)

A production pattern for transforming a 500k-row `.xlsx` into an enriched `.xlsx` in constant < 50 MB RAM.

```python
from pathlib import Path
import openpyxl
import xlsxwriter


def stream_etl_workbook(src_path: Path, dst_path: Path) -> int:
    """Reads src_path with openpyxl read_only=True and writes dst_path with XlsxWriter constant_memory."""
    wb_in = openpyxl.load_workbook(src_path, read_only=True, data_only=True)
    wb_out = xlsxwriter.Workbook(
        dst_path,
        {"constant_memory": True, "nan_inf_to_errors": True},
    )

    fmt_hdr = wb_out.add_format({"bold": True, "bg_color": "#1F4E78", "font_color": "#FFFFFF"})
    fmt_curr = wb_out.add_format({"num_format": "$#,##0.00"})
    fmt_pct = wb_out.add_format({"num_format": "0.00%"})

    ws_out = wb_out.add_worksheet("Enriched_Orders")
    ws_out.freeze_panes(1, 0)
    ws_out.write_row(0, 0, ["Order_ID", "Gross_USD", "Tax_USD", "Net_USD", "Tax_Rate"], fmt_hdr)

    processed = 0
    try:
        ws_in = wb_in.active
        ws_in.reset_dimensions()
        rows = ws_in.iter_rows(values_only=True)
        next(rows, None)  # Skip source header

        for out_row_idx, row in enumerate(rows, start=1):
            if not row or row[0] is None:
                continue
            order_id = str(row[0])
            gross = float(row[1] or 0.0)
            tax = float(row[2] or 0.0)
            net = gross - tax
            tax_rate = (tax / gross) if gross > 0 else 0.0

            ws_out.write_string(out_row_idx, 0, order_id)
            ws_out.write_number(out_row_idx, 1, gross, fmt_curr)
            ws_out.write_number(out_row_idx, 2, tax, fmt_curr)
            ws_out.write_number(out_row_idx, 3, net, fmt_curr)
            ws_out.write_number(out_row_idx, 4, tax_rate, fmt_pct)
            processed += 1
    finally:
        wb_in.close()
        wb_out.close()

    return processed
```

---

### Scenario 18: Resolving Merged Cells Safely During `openpyxl` Ingestion

In human-authored Excel sheets, category headers are often merged vertically (`A2:A5 = "North America"`). Standard iteration yields `None` for `A3`, `A4`, `A5`. Pre-index `ws.merged_cells.ranges` to propagate the top-left value.

```python
from pathlib import Path
from typing import Any
import openpyxl


def read_sheet_with_unmerged_values(path: Path, sheet_name: str) -> list[list[Any]]:
    """Loads a sheet and forward-fills merged cell ranges with their anchor value."""
    # Note: merged_cells requires default mode (not read_only=True)
    wb = openpyxl.load_workbook(path, data_only=True)
    try:
        ws = wb[sheet_name]
        merged_lookup: dict[tuple[int, int], Any] = {}
        for rng in ws.merged_cells.ranges:
            anchor_val = ws.cell(rng.min_row, rng.min_col).value
            for r in range(rng.min_row, rng.max_row + 1):
                for c in range(rng.min_col, rng.max_col + 1):
                    merged_lookup[(r, c)] = anchor_val

        grid: list[list[Any]] = []
        for r_idx in range(1, ws.max_row + 1):
            row_vals: list[Any] = []
            for c_idx in range(1, ws.max_column + 1):
                val = merged_lookup.get((r_idx, c_idx), ws.cell(r_idx, c_idx).value)
                row_vals.append(val)
            grid.append(row_vals)
        return grid
    finally:
        wb.close()
```

---

### Scenario 19: Embedding High-DPI Matplotlib Figures & Logos (`insert_image`)

When embedding PNGs into Excel, set `x_scale`/`y_scale` to compensate for high-DPI rendering (e.g., 300 DPI Matplotlib plot scaled to 0.35 so it appears crisp on Retina/4K displays) and `object_position: 1` so it moves/sizes with cells.

```python
from pathlib import Path
import xlsxwriter


def embed_crisp_chart_image(xlsx_path: Path, png_path: Path) -> None:
    wb = xlsxwriter.Workbook(xlsx_path)
    ws = wb.add_worksheet("Visual_Brief")
    ws.write_string("A1", "Model Calibration Curve (300 DPI)")

    ws.insert_image(
        "A3",
        str(png_path),
        {
            "x_scale": 0.35,
            "y_scale": 0.35,
            "x_offset": 4,
            "y_offset": 4,
            "object_position": 1,  # 1 = Move and size with cells
            "description": "Calibration curve generated by evaluation pipeline",
        },
    )
    wb.close()
```

---

### Scenario 20: Print-Ready Executive Report Layout (Headers, Footers, Fit-to-Page)

```python
from pathlib import Path
import xlsxwriter


def create_print_ready_statement(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("PnL_Statement")

    # Page & Print Configuration
    ws.set_landscape()
    ws.set_paper(1)  # US Letter
    ws.fit_to_pages(1, 0)  # Fit all columns on 1 page wide; auto pages tall
    ws.set_margins(left=0.5, right=0.5, top=0.75, bottom=0.75)
    ws.repeat_rows(0)  # Repeat row 1 on every printed page
    ws.hide_gridlines(2)  # Clean border-only print output
    ws.set_header("&LAcme Corp — Q1 P&L&RGenerated: &D")
    ws.set_footer("&LInternal Use Only&CPage &P of &N&RConfidential")

    fmt_hdr = wb.add_format({"bold": True, "bottom": 2, "bg_color": "#D9E1F2"})
    fmt_cell = wb.add_format({"border": 1, "border_color": "#D9D9D9", "num_format": "$#,##0"})

    ws.write_row(0, 0, ["Line Item", "Jan", "Feb", "Mar", "Q1 Total"], fmt_hdr)
    for r in range(1, 60):
        ws.write_string(r, 0, f"Cost Center {r:02d}", fmt_cell)
        ws.write_number(r, 1, 1000 * r, fmt_cell)
        ws.write_number(r, 2, 1100 * r, fmt_cell)
        ws.write_number(r, 3, 1200 * r, fmt_cell)
        ws.write_formula(r, 4, f"=SUM(B{r + 1}:D{r + 1})", fmt_cell, 3300 * r)

    ws.set_column(0, 0, 24)
    ws.set_column(1, 4, 14)
    wb.close()
```

---

### Scenario 21: Defending Against Spreadsheet Formula Injection (DDE / CSV-in-Excel)

User-supplied strings starting with `=`, `+`, `-`, `@`, `\t`, or `\r` can execute arbitrary formulas or DDE commands if written with `ws.write()` (which might interpret `=` as a formula) or opened in legacy Excel. Always sanitize untrusted strings AND use `ws.write_string()`.

```python
import xlsxwriter

DANGEROUS_PREFIXES = ("=", "+", "-", "@", "\t", "\r")


def sanitize_excel_text(value: str) -> str:
    """Neutralizes potential formula/DDE injection payloads in untrusted text."""
    if value and value[0] in DANGEROUS_PREFIXES:
        return "'" + value
    return value


def write_untrusted_comments(ws: xlsxwriter.worksheet.Worksheet, comments: list[str]) -> None:
    for r, raw in enumerate(comments, start=1):
        # write_string forces <c t="s"> / <c t="inlineStr"> rather than <f>
        ws.write_string(r, 0, sanitize_excel_text(raw))
```

---

### Scenario 22: Automated OOXML Integrity & Schema Smoke Test (`unittest`)

Verify generated `.xlsx` artifacts in CI without needing Excel installed: check ZIP integrity, sheet existence, cached formula `<v>` presence, and non-empty data rows.

```python
import tempfile
import unittest
import zipfile
from pathlib import Path
import openpyxl
import xlsxwriter


class TestExcelArtifactIntegrity(unittest.TestCase):
    def test_generated_workbook_structure_and_cached_formulas(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "ci_report.xlsx"
            wb = xlsxwriter.Workbook(out, {"constant_memory": True, "nan_inf_to_errors": True})
            ws = wb.add_worksheet("Metrics")
            ws.write_row(0, 0, ["Item", "Value"])
            ws.write_row(1, 0, ["A", 10])
            ws.write_row(2, 0, ["B", 20])
            ws.write_formula(3, 1, "=SUM(B2:B3)", None, 30)
            wb.close()

            # 1. Verify valid PKZIP container
            self.assertTrue(zipfile.is_zipfile(out))
            with zipfile.ZipFile(out, "r") as zf:
                self.assertIsNone(zf.testzip())
                self.assertIn("xl/worksheets/sheet1.xml", zf.namelist())

            # 2. Verify data & cached formula via openpyxl read_only + data_only
            ro = openpyxl.load_workbook(out, read_only=True, data_only=True)
            try:
                self.assertIn("Metrics", ro.sheetnames)
                rows = list(ro["Metrics"].iter_rows(values_only=True))
                self.assertEqual(rows[0], ("Item", "Value"))
                self.assertEqual(rows[3][1], 30)
            finally:
                ro.close()


if __name__ == "__main__":
    unittest.main()
```

---

### Scenario 23: `sharedStrings.xml` vs `inlineStr` Disk & Memory Tradeoff Benchmark

```python
import tempfile
import time
import zipfile
from pathlib import Path
import xlsxwriter


def compare_string_modes(rows: int = 50_000) -> None:
    with tempfile.TemporaryDirectory() as tmp:
        for constant_mem in (False, True):
            out = Path(tmp) / f"cm_{constant_mem}.xlsx"
            t0 = time.perf_counter()
            wb = xlsxwriter.Workbook(out, {"constant_memory": constant_mem})
            ws = wb.add_worksheet("Data")
            for r in range(rows):
                ws.write_string(r, 0, f"CATEGORY_{r % 10}")
                ws.write_string(r, 1, f"REGION_{r % 5}")
                ws.write_number(r, 2, r * 1.5)
            wb.close()
            elapsed = time.perf_counter() - t0
            size_kb = out.stat().st_size / 1024.0
            with zipfile.ZipFile(out) as zf:
                has_sst = "xl/sharedStrings.xml" in zf.namelist()
            print(
                f"constant_memory={str(constant_mem):<5} | "
                f"time={elapsed:.3f}s | size={size_kb:.1f} KB | sharedStrings.xml={has_sst}"
            )


if __name__ == "__main__":
    compare_string_modes()
```

---

### Scenario 24: Multi-Sheet Hyperlinked Table of Contents (Internal Sheet Navigation)

```python
from pathlib import Path
import xlsxwriter


def create_navigable_workbook(path: Path, regions: list[str]) -> None:
    wb = xlsxwriter.Workbook(path)
    ws_toc = wb.add_worksheet("00_Index")
    fmt_link = wb.add_format({"color": "#0563C1", "underline": True})
    fmt_hdr = wb.add_format({"bold": True, "bg_color": "#D9E1F2"})

    ws_toc.write_row(0, 0, ["Region", "Sheet Link"], fmt_hdr)
    ws_toc.set_column(0, 1, 24)

    for idx, region in enumerate(regions, start=1):
        sheet_name = f"Region_{region}"[:31]  # Excel sheet names max 31 chars
        ws_reg = wb.add_worksheet(sheet_name)
        ws_reg.write_url("A1", "internal:'00_Index'!A1", fmt_link, string="<- Back to Index")
        ws_reg.write_string("A3", f"Detailed Metrics for {region}")

        ws_toc.write_string(idx, 0, region)
        ws_toc.write_url(idx, 1, f"internal:'{sheet_name}'!A1", fmt_link, string=f"Open {sheet_name}")

    wb.close()
```

---

### Scenario 25: Handling Dynamic Array Formulas (`FILTER`, `UNIQUE`, `SORT`) in Modern Excel

Modern Excel 365 prefixes dynamic array formulas with `_xlfn.` in OOXML. `XlsxWriter` provides `write_dynamic_array_formula()` to write the required metadata (`xl/metadata.xml`) so Excel does not wrap the formula in legacy `@` implicit intersection.

```python
from pathlib import Path
import xlsxwriter


def write_dynamic_array_summary(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Dynamic_Arrays")

    ws.write_row(0, 0, ["Dept", "Spend"])
    rows = [("Eng", 1200), ("Sales", 800), ("Eng", 1500), ("Ops", 400)]
    for r, (d, s) in enumerate(rows, start=1):
        ws.write_string(r, 0, d)
        ws.write_number(r, 1, s)

    ws.write_string("D1", "Unique_Depts")
    # Dynamic array formula spills vertically starting at D2
    ws.write_dynamic_array_formula("D2:D2", "=SORT(UNIQUE(A2:A5))")
    wb.close()
```


---

## Decision Matrix & Migration Playbook: `openpyxl` vs `XlsxWriter`

| Requirement | Recommended Library & Mode | Why |
| :--- | :--- | :--- |
| Modify an existing `.xlsx` template (keep macros/charts) | `openpyxl` (default mode, `keep_vba=True` for `.xlsm`) | `XlsxWriter` is write-only; it cannot read or modify existing files. |
| Read 500,000+ rows in a container with 512 MB RAM | `openpyxl(..., read_only=True, data_only=True)` | Constant ~25 MB RAM via `iterparse` XML streaming. |
| Generate 500,000+ row styled report from scratch | `xlsxwriter(..., {"constant_memory": True})` | Fastest throughput (~6×–10× faster than `openpyxl`), ~20 MB RAM, full chart/table/conditional-format support. |
| Stream `.xlsx` directly over HTTP without temp disk | `xlsxwriter(BytesIO(), {"in_memory": True})` (small/med) or `NamedTemporaryFile` + `FileResponse` (large) | `in_memory=True` avoids disk I/O; for >50 MB files, `constant_memory=True` to temp file + `FileResponse` prevents worker OOM. |
| Pivot-ready tables, sparklines, dynamic arrays | `XlsxWriter` | Native `add_table()`, `add_sparkline()`, `write_dynamic_array_formula()`. |

---

### Scenario 26: Collapsible Row & Column Outline Grouping (`set_row` / `set_column` `level`)

Create financial statements with expandable `+` / `-` detail rows under summary headers.

```python
from pathlib import Path
import xlsxwriter


def create_grouped_hierarchy(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Hierarchy")
    ws.outline_settings(visible=True, symbols_below=False, symbols_right=False)

    fmt_group = wb.add_format({"bold": True, "bg_color": "#E9EDF4"})
    fmt_curr = wb.add_format({"num_format": "$#,##0"})

    ws.write_row(0, 0, ["Cost Center", "Q1 Spend"])
    ws.write_string(1, 0, "Engineering (Total)", fmt_group)
    ws.write_formula(1, 1, "=SUM(B3:B4)", fmt_group, 95_000)

    # Level 1 detail rows, collapsed by default (hidden=True)
    ws.set_row(2, None, None, {"level": 1, "hidden": True})
    ws.write_string(2, 0, "  Cloud Infrastructure")
    ws.write_number(2, 1, 60_000, fmt_curr)

    ws.set_row(3, None, None, {"level": 1, "hidden": True})
    ws.write_string(3, 0, "  CI/CD Runners")
    ws.write_number(3, 1, 35_000, fmt_curr)

    ws.set_column(0, 1, 24)
    wb.close()
```

---

### Scenario 27: Audit Trail Cell Comments (`write_comment`)

Attach non-intrusive hover notes to anomaly cells without cluttering the data grid.

```python
from pathlib import Path
import xlsxwriter


def attach_audit_comments(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Variance_Audit")
    ws.write_row(0, 0, ["Account", "Variance_USD"])
    ws.write_string(1, 0, "Marketing_Paid")
    ws.write_number(1, 1, 42_500)

    ws.write_comment(
        "B2",
        "Flagged by automated reconciliation:\n+38% vs forecast.\nReviewer: @finops-bot",
        {"author": "AuditBot", "width": 220, "height": 80, "visible": False},
    )
    wb.close()
```

---

### Scenario 28: Dual-Pass `openpyxl` Inspection (Formulas + Cached Values Side-by-Side)

When auditing a human-submitted Excel model, you often need **both** the formula string (`=SUM(B2:B10)`) and the cached value (`1450.0`) for each cell.

```python
from pathlib import Path
import openpyxl


def audit_formulas_and_cached_values(path: Path, sheet_name: str) -> list[dict[str, object]]:
    """Reads both formulas (data_only=False) and cached values (data_only=True) in streaming mode."""
    wb_f = openpyxl.load_workbook(path, read_only=True, data_only=False)
    wb_v = openpyxl.load_workbook(path, read_only=True, data_only=True)
    findings: list[dict[str, object]] = []

    try:
        ws_f = wb_f[sheet_name]
        ws_v = wb_v[sheet_name]
        for r_idx, (row_f, row_v) in enumerate(
            zip(ws_f.iter_rows(values_only=True), ws_v.iter_rows(values_only=True)),
            start=1,
        ):
            for c_idx, (f_val, v_val) in enumerate(zip(row_f, row_v), start=1):
                if isinstance(f_val, str) and f_val.startswith("="):
                    findings.append({
                        "row": r_idx,
                        "col": c_idx,
                        "formula": f_val,
                        "cached_value": v_val,
                    })
    finally:
        wb_f.close()
        wb_v.close()

    return findings
```

---

### Scenario 29: Extracting & Resolving Workbook Defined Names (`wb.defined_names`)

```python
from pathlib import Path
import openpyxl


def list_defined_names(path: Path) -> dict[str, list[tuple[str, str]]]:
    """Lists all named ranges and their (sheet_name, cell_range) destinations."""
    wb = openpyxl.load_workbook(path, read_only=True)
    result: dict[str, list[tuple[str, str]]] = {}
    try:
        for name, defn in wb.defined_names.items():
            # destinations yields (sheet_title, coord_range)
            result[name] = list(defn.destinations)
    finally:
        wb.close()
    return result
```

---

### Scenario 30: Production-Safe Temp-File Streaming Wrapper for Large HTTP Exports

For exports > 50 MB, `in_memory=True` can spike worker RAM. Stream to a `tempfile.NamedTemporaryFile` using `constant_memory=True`, yield chunks, and clean up reliably.

```python
import os
import tempfile
from collections.abc import Iterator
import xlsxwriter


def stream_large_xlsx_chunks(row_count: int = 200_000, chunk_size: int = 65_536) -> Iterator[bytes]:
    """Generates a large .xlsx using constant_memory=True and yields binary chunks."""
    fd, tmp_path = tempfile.mkstemp(suffix=".xlsx")
    os.close(fd)
    try:
        wb = xlsxwriter.Workbook(tmp_path, {"constant_memory": True, "nan_inf_to_errors": True})
        ws = wb.add_worksheet("Large_Export")
        ws.write_row(0, 0, ["ID", "Score"])
        for i in range(1, row_count + 1):
            ws.write_number(i, 0, i)
            ws.write_number(i, 1, (i * 0.1234) % 100.0)
        wb.close()

        with open(tmp_path, "rb") as f:
            while chunk := f.read(chunk_size):
                yield chunk
    finally:
        if os.path.exists(tmp_path):
            os.remove(tmp_path)
```


---

### Scenario 31: `openpyxl` `iter_cols()` vs `iter_rows()` Performance & Memory Notes

In `read_only=True` mode, `openpyxl` **does not support `iter_cols()`** because XML rows are stored sequentially (`<row r="1">`, `<row r="2">`), not by column. Always iterate row-by-row with `ws.iter_rows(values_only=True)` and transpose or extract column indices in Python.

```python
from pathlib import Path
import openpyxl


def extract_specific_columns_streaming(path: Path, col_indices: tuple[int, ...]) -> list[tuple]:
    """Extracts only needed column indices in read_only=True mode."""
    wb = openpyxl.load_workbook(path, read_only=True, data_only=True)
    extracted: list[tuple] = []
    try:
        ws = wb.active
        ws.reset_dimensions()
        for row in ws.iter_rows(values_only=True):
            extracted.append(tuple(row[i] if i < len(row) else None for i in col_indices))
    finally:
        wb.close()
    return extracted
```

---

### Scenario 32: `XlsxWriter` `autofilter()` + Pre-Filtered Default Views

Apply an `autofilter` range and pre-filter a column so the workbook opens focused on `"FAILED"` or `"ALERT"` rows while preserving all data.

```python
from pathlib import Path
import xlsxwriter


def create_prefiltered_audit_sheet(path: Path) -> None:
    wb = xlsxwriter.Workbook(path)
    ws = wb.add_worksheet("Audit_Log")
    ws.write_row(0, 0, ["Job_ID", "Region", "Status"])

    rows = [
        ("J-101", "us-east-1", "OK"),
        ("J-102", "eu-west-1", "FAILED"),
        ("J-103", "us-west-2", "OK"),
        ("J-104", "ap-south-1", "FAILED"),
    ]
    for r, row in enumerate(rows, start=1):
        ws.write_row(r, 0, row)

    ws.autofilter(0, 0, len(rows), 2)
    ws.filter_column(2, "Status == FAILED")
    # Hide rows that do not match the filter criteria
    for r, (_, _, status) in enumerate(rows, start=1):
        if status != "FAILED":
            ws.set_row(r, options={"hidden": True})
    wb.close()
```

---

### Scenario 33: Production Excel Engineering Pre-Flight Checklist

| Check | Target | Why |
| :--- | :--- | :--- |
| Large Read Mode | `read_only=True` + `wb.close()` | Constant ~25 MB RAM; avoids 10×–20× DOM amplification |
| Large Write Mode | `XlsxWriter({"constant_memory": True})` | Streams XML to temp file; ~20 MB RAM |
| NaN / Inf Safety | `{"nan_inf_to_errors": True}` | Prevents `TypeError` on IEEE 754 `NaN`/`Inf` |
| URL Limit | `{"strings_to_urls": False}` if >65k URLs | Prevents corrupt workbook repair dialog |
| Cached Formulas | Pass `value=` to `write_formula()` | Ensures `data_only=True` readers don't get `None` |
| Leading Zeros | `write_string(..., fmt_text)` (`@`) | Preserves ZIP codes, SKUs, and IDs |
| Formula Injection | Prefix `=`, `+`, `-`, `@` with `'` | Neutralizes DDE/formula injection in untrusted text |
