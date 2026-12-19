| [⬅️ Module 31: APScheduler Background Scheduling](31_apscheduler_background_scheduling.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [🏠 Back to Home](../README.md) |
| :--- | :---: | ---: |

# 🍲 Module 32: HTML Parsing (`beautifulsoup4`) & Exact Decimal Arithmetic (`decimal.Decimal`)

## Detailed Plain-English Explanation (Start Here!)

This module covers two everyday tools you need whenever you scrape web data or handle money in Python:

* **HTML DOM Parsing (`beautifulsoup4`)**: Raw HTML from websites is often messy—missing closing tags, weird character encodings, and deeply nested `<div>`s. **DOM parsing** turns that raw text into a structured tree of elements (tags, attributes, and text) so you can extract prices, links, or tables cleanly using familiar CSS selectors like `div.card > span.price` instead of fragile regular expressions.
  * Pairing `BeautifulSoup` with **`lxml`** gives you a fast C-based parser, and **`SoupStrainer`** lets you tell Python to *only* build tree nodes for the parts of the page you care about, saving memory on huge pages.
* **Exact Decimal Arithmetic (`decimal.Decimal`) vs. IEEE-754 `float`**: Standard `float` numbers in Python (and `double` in Java/JS) use binary (base-2) floating point. Because numbers like `0.1` and `0.2` cannot be represented cleanly in base-2, `0.1 + 0.2` evaluates to `0.30000000000000004`! That tiny rounding error causes real bugs in invoices, taxes, and bank ledgers.
  * **`decimal.Decimal`** stores numbers in **exact base-10** (just like humans write money: `Decimal("19.99")`), supports exact rounding rules like banker's rounding (`ROUND_HALF_EVEN`), and ensures `Decimal("0.1") + Decimal("0.2") == Decimal("0.3")` is always `True`.

> See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for more plain-English explanations of Python internals.

---

## For Java Developers

If you are transitioning from **Jsoup** (`Jsoup.parse`, `doc.select(...)`) and **`java.math.BigDecimal`** (`MathContext`, `RoundingMode.HALF_EVEN`, `setScale`), Python's **`beautifulsoup4`** (`lxml`, CSS selectors, `SoupStrainer`) and standard-library **`decimal.Decimal`** follow nearly identical mental models.
Every library in this module includes: **(a) Description & I/O Signatures**, **(b) Java Equivalent Comparison**, **(c) Pure Python / Without-Library Approach & Why the Library Exists**, **(d) Internal Architecture**, **(e) Performance & Features Comparison**, **(f) Heavily Commented Runnable Examples**, and a **Complete Final Real-Time Project**.

---

## 📑 Table of Contents

1. [Big-Picture Java-to-Python Parsing & Financial Math Map](#1-big-picture-java-to-python-parsing--financial-math-map)
2. [`beautifulsoup4`: HTML Tree Navigation, CSS Selectors, `SoupStrainer` & Parsers](#2-beautifulsoup4-html-tree-navigation-css-selectors-soupstrainer--parsers)
3. [`decimal.Decimal`: Exact Base-10 Arithmetic, `Context`, Rounding & `quantize`](#3-decimaldecimal-exact-base-10-arithmetic-context-rounding--quantize)
4. [Final Real-Time Project: E-Commerce Price Scraper & Exact Multi-Currency Ledger](#4-final-real-time-project-e-commerce-price-scraper--exact-multi-currency-ledger)

---

## 1. Big-Picture Java-to-Python Parsing & Financial Math Map

| Capability | Java Ecosystem | Python Ecosystem | Golden Rule |
| :--- | :--- | :--- | :--- |
| **HTML Parsing** | `Jsoup.parse(html)` | `BeautifulSoup(html, "lxml")` | Use `"lxml"` for speed; `"html.parser"` for zero C deps |
| **CSS Selectors** | `doc.select("div.card > a")` / `selectFirst(...)` | `soup.select("div.card > a")` / `soup.select_one(...)` | Backed by `soupsieve` (supports `:has()`, `:nth-of-type()`, etc.) |
| **Tag & Attr Search** | `doc.getElementsByClass(...)` | `soup.find_all("div", class_="card")` / `soup.find(...)` | Use `class_` (with trailing underscore) since `class` is a keyword |
| **Partial Parsing** | Custom SAX/TagNode filter | `SoupStrainer("article", class_="product")` | Skips building DOM nodes for irrelevant HTML sections |
| **Exact Money Math** | `new BigDecimal("19.99")` | `Decimal("19.99")` | **ALWAYS** pass strings (`"19.99"`), **NEVER** floats (`19.99`)! |
| **Precision & Traps** | `new MathContext(28, RoundingMode.HALF_EVEN)` | `decimal.localcontext()` | Thread/async-task local context via `contextvars` |
| **Scale & Rounding** | `amount.setScale(2, RoundingMode.HALF_EVEN)` | `amount.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)` | Use `ROUND_HALF_EVEN` (banker's rounding) for accounting |

---

## 2. `beautifulsoup4`: HTML Tree Navigation, CSS Selectors, `SoupStrainer` & Parsers

### (a) Description & Input/Output (I/O)

`beautifulsoup4` (`from bs4 import BeautifulSoup, SoupStrainer`) parses real-world, often malformed HTML/XML into a navigable Pythonic DOM tree (`Tag`, `NavigableString`, `Comment`).

| API | Input | Output | Purpose |
| :--- | :--- | :--- | :--- |
| `BeautifulSoup(markup, features="lxml", parse_only=None)` | `str \| bytes`, parser name, optional `SoupStrainer` | `BeautifulSoup` (root `Tag`) | Parses HTML into a queryable DOM tree |
| `soup.select(css_selector)` | `str` | `bs4.ResultSet[Tag]` (`list[Tag]`) | Matches all elements using CSS3/CSS4 selectors |
| `soup.select_one(css_selector)` | `str` | `Tag \| None` | Returns first matching element or `None` |
| `soup.find_all(name, attrs, string=..., limit=...)` | Tag name, dict/kwargs, regex, callable | `ResultSet[Tag]` | Flexible Pythonic tag search |
| `soup.find(name, attrs, ...)` | Same as `find_all` | `Tag \| None` | Equivalent to `find_all(..., limit=1)[0]` |
| `tag.get_text(separator=" ", strip=True)` | `str`, `bool` | `str` | Extracts normalized visible text from subtree |
| `tag.get("href", default="")` | `str`, optional default | `str \| list[str] \| None` | Safe attribute lookup (unlike `tag["href"]` which raises `KeyError`) |
| `SoupStrainer(name=..., attrs=...)` | Filter criteria | `SoupStrainer` | Parses **only** matching subtrees into memory |

### (b) Java Equivalent Comparison

- **`BeautifulSoup(html, "lxml")`** $\leftrightarrow$ `Jsoup.parse(html)`.
- **`soup.select("ul.items > li")`** $\leftrightarrow$ `doc.select("ul.items > li")`.
- **`soup.select_one("span.price")`** $\leftrightarrow$ `doc.selectFirst("span.price")`.
- **`tag.get_text(strip=True)`** $\leftrightarrow$ `element.text().trim()`.
- **`tag.get("data-id")`** $\leftrightarrow$ `element.attr("data-id")`.

### (c) How to Do It WITHOUT `beautifulsoup4` & Why We Need It

Without `beautifulsoup4`, you only have Python's stdlib `html.parser.HTMLParser` (an event-driven SAX-like push parser) or regular expressions:

```python
# WITHOUT beautifulsoup4: Verbose HTMLParser state machine (no CSS selectors, no DOM tree)
from html.parser import HTMLParser

class PriceParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.in_price = False
        self.prices = []

    def handle_starttag(self, tag, attrs):
        if tag == "span" and ("class", "price") in attrs:
            self.in_price = True

    def handle_data(self, data):
        if self.in_price:
            self.prices.append(data.strip())

    def handle_endtag(self, tag):
        if tag == "span":
            self.in_price = False
```

**Why we need `beautifulsoup4`:**
1. **Broken HTML Tolerance**: Real web pages frequently have unclosed `<div>` tags, mismatched `<b><i>` nesting, and stray HTML entities. `bs4` automatically repairs and normalizes them into a clean, navigable tree.
2. **Rich CSS Selectors (`soupsieve`)**: Instead of writing 50 lines of `HTMLParser` state flags, you can write expressive queries like `soup.select("article.card:has(span.in-stock) a[href^='/p/']")` in a single line.
3. **Encoding Detection (`UnicodeDammit`)**: Automatically detects and converts legacy encodings (`Windows-1252`, `ISO-8859-1`, and `UTF-8` byte streams) so scraped text doesn't turn into garbled symbols. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).)*

### (d) How `beautifulsoup4` Works Internally

1. **Pluggable TreeBuilder**: `BeautifulSoup` does **not** tokenize HTML itself; it delegates tokenization to a `TreeBuilder` (`lxml` C/libxml2, stdlib `html.parser`, or `html5lib`), which emits start/end/data events to construct `Tag` and `NavigableString` nodes linked via `.parent`, `.contents`, `.next_sibling`, and `.previous_sibling`.
2. **`SoupStrainer` Optimization**: During tokenization, the `TreeBuilder` checks each opening tag against `SoupStrainer`. Non-matching subtrees are discarded before allocating Python `Tag` objects — cutting memory and parse time dramatically on 5+ MB HTML pages.
3. **`soupsieve` Engine**: `select()` and `select_one()` compile CSS selector strings into AST matchers and walk the `bs4` tree.

### (e) Parser Performance & Features Comparison

| Parser | Call | Speed | Lenient on Broken HTML? | Dependencies |
| :--- | :--- | :--- | :--- | :--- |
| **`lxml`** | `BeautifulSoup(html, "lxml")` | **Fastest** (C `libxml2`) | Very good | `pip install lxml` |
| **`html.parser`** | `BeautifulSoup(html, "html.parser")` | Medium (pure Python + C) | Good | Stdlib (built-in) |
| **`html5lib`** | `BeautifulSoup(html, "html5lib")` | Slowest | **Best** (exact browser HTML5 spec) | `pip install html5lib` |

### (f) Heavily Commented Runnable Examples

```python
from bs4 import BeautifulSoup, SoupStrainer

RAW_HTML = """
<html>
  <head><title>Storefront</title></head>
  <body>
    <nav><a href="/home">Home</a><a href="/cart">Cart</a></nav>
    <main id="catalog">
      <article class="product" data-sku="SKU-101">
        <h2>Mechanical Keyboard</h2>
        <span class="price" data-currency="USD">$129.99</span>
        <span class="badge in-stock">In Stock</span>
      </article>
      <article class="product" data-sku="SKU-202">
        <h2>USB-C Hub</h2>
        <span class="price" data-currency="EUR">€49.50</span>
        <span class="badge out-of-stock">Out of Stock</span>
      </article>
    </main>
  </body>
</html>
"""

# 1. SoupStrainer: parse ONLY <article class="product"> nodes, skipping <head> and <nav>
only_products = SoupStrainer("article", class_="product")
soup = BeautifulSoup(RAW_HTML, "lxml", parse_only=only_products)

# 2. CSS Selectors (select / select_one)
in_stock_cards = soup.select("article.product:has(span.in-stock)")
for card in in_stock_cards:
    sku = card.get("data-sku")
    title = card.select_one("h2").get_text(strip=True)
    price_el = card.select_one("span.price")
    print(f"In-stock -> {sku} | {title} | {price_el.get_text(strip=True)} ({price_el.get('data-currency')})")

# 3. find_all with attribute filtering
all_prices = soup.find_all("span", class_="price")
print("All price tags found:", [p.get_text(strip=True) for p in all_prices])
```

---

## 3. `decimal.Decimal`: Exact Base-10 Arithmetic, `Context`, Rounding & `quantize`

### (a) Description & Input/Output (I/O)

Python's stdlib `decimal` module implements **IBM's General Decimal Arithmetic Specification** (base-10 floating point), eliminating binary IEEE-754 representation errors (like `0.1 + 0.2 == 0.30000000000000004`).

| API | Input | Output | Purpose |
| :--- | :--- | :--- | :--- |
| `Decimal("19.99")` | `str \| int \| tuple` | `Decimal` | Exact base-10 number (**never** pass a `float`!) |
| `amount.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)` | Exponent template + mode | `Decimal` | Rounds to exact decimal places (e.g., 2dp for USD/EUR, 0dp for JPY) |
| `decimal.getcontext()` | None | `Context` | Returns current thread/async-task `Decimal` context (default `prec=28`) |
| `with decimal.localcontext() as ctx:` | Optional `Context` | Context manager | Scopes precision/rounding/traps safely without mutating global state |

### (b) Java Equivalent Comparison

- **`Decimal("19.99")`** $\leftrightarrow$ `new BigDecimal("19.99")` (and just like `new BigDecimal(0.1)` in Java is a bug, `Decimal(0.1)` in Python captures the imprecise binary float `0.10000000000000000555...`!).
- **`amount.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)`** $\leftrightarrow$ `amount.setScale(2, RoundingMode.HALF_EVEN)`.
- **`localcontext()`** $\leftrightarrow$ Passing an explicit `MathContext` to `BigDecimal` operations.

### (c) How to Do It WITHOUT `decimal.Decimal` & Why We Need It

Without `Decimal`, teams often store money as **integer minor units** (cents: `1999` for `$19.99`). While `int` works for simple addition/subtraction, it breaks down as soon as you multiply by FX rates (`1.08475`), tax rates (`0.0825`), or compound interest — forcing you to invent ad-hoc integer scaling and rounding logic everywhere.

**Why we need `decimal.Decimal`:**
1. **Exact Base-10 Representation**: Binary `float` values introduce tiny representation errors (`0.1 + 0.2 == 0.30000000000000004`). `Decimal` stores exact base-10 digits so `Decimal("0.1") + Decimal("0.2") == Decimal("0.3")` is always `True`.
2. **Explicit Rounding Policies**: Financial rules require predictable rounding. `Decimal` supports `ROUND_HALF_EVEN` (banker's rounding, which avoids systematic upward bias), `ROUND_HALF_UP` (standard retail/tax rounding), `ROUND_CEILING`, `ROUND_FLOOR`, and `ROUND_DOWN`.
3. **Configurable Traps**: You can configure your `Decimal` context to immediately raise `InvalidOperation`, `DivisionByZero`, or `Overflow` instead of silently letting `NaN` or `Infinity` corrupt downstream accounting totals. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).)*

### (d) How `decimal.Decimal` Works Internally

1. **C Accelerator (`_decimal`)**: Since Python 3.3, `decimal` is backed by **libmpdec** in C, storing numbers as `(sign, coefficient, exponent)` in base $10^9$ (on 64-bit platforms).
2. **Context Isolation**: `getcontext()` / `localcontext()` uses `contextvars` in modern Python, meaning each `asyncio` `Task` and OS thread has its own isolated `Decimal` context.

### (e) Performance & Features Comparison

| Type | Base | `0.1 + 0.2 == 0.3` | Speed | Memory | Best For |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `float` | Base-2 (IEEE 754) | `False` | Fastest (CPU FPU) | 24 bytes | Scientific/ML approximations |
| `int` (cents) | Base-10 integer | N/A | Very fast | 28 bytes | Simple integer-only counters |
| **`decimal.Decimal`** | **Base-10** (`libmpdec` C) | **`True`** | Fast (~2–5x slower than `float`) | ~104 bytes | **Money, FX, invoices, tax, accounting** |

### (f) Heavily Commented Runnable Examples

```python
from decimal import Decimal, InvalidOperation, ROUND_HALF_EVEN, ROUND_HALF_UP, localcontext

# 1. Float vs Decimal pitfall
print("Float 0.1 + 0.2:", 0.1 + 0.2)  # 0.30000000000000004
print("Decimal('0.1') + Decimal('0.2'):", Decimal("0.1") + Decimal("0.2"))  # 0.3
print("BAD Decimal(0.1):", Decimal(0.1))  # 0.1000000000000000055511151231257827021181583404541015625

# 2. Rounding modes: ROUND_HALF_EVEN (banker's) vs ROUND_HALF_UP (retail)
val_even = Decimal("2.345")
val_odd = Decimal("2.355")
print("HALF_EVEN 2.345 ->", val_even.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN))  # 2.34 (even)
print("HALF_EVEN 2.355 ->", val_odd.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN))   # 2.36 (even)
print("HALF_UP   2.345 ->", val_even.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP))    # 2.35

# 3. Scoped localcontext with traps
with localcontext() as ctx:
    ctx.prec = 10
    ctx.traps[InvalidOperation] = True
    subtotal = Decimal("19.99") * Decimal("3")
    tax = (subtotal * Decimal("0.0825")).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    print(f"Subtotal={subtotal}, Tax={tax}, Total={subtotal + tax}")
```

---

## 4. Final Real-Time Project: E-Commerce Price Scraper & Exact Multi-Currency Ledger

### Architecture Overview

This end-to-end pipeline combines **`beautifulsoup4`** (`SoupStrainer` + `lxml` + CSS selectors) with **`decimal.Decimal`** (`localcontext`, `ROUND_HALF_EVEN`, currency-specific `quantize` scales):
1. **Streams & Parses** only `` `<article class="sku-card">` `` blocks from messy storefront HTML using `SoupStrainer` + `BeautifulSoup`.
2. **Extracts & Normalizes** SKU, title, quantity, currency (`USD`, `EUR`, `JPY`), and raw price strings safely.
3. **Computes** exact FX conversion to `USD`, applies tiered tax rates with `ROUND_HALF_EVEN`, and produces an auditable ledger with **zero floating-point penny drift**.

### Complete Runnable Implementation

```python
from __future__ import annotations

import re
from dataclasses import dataclass
from decimal import Decimal, ROUND_HALF_EVEN, localcontext
from bs4 import BeautifulSoup, SoupStrainer

STORE_HTML = """
<!doctype html>
<html>
  <body>
    <header><div class="promo">Ignore this banner $999.99</div></header>
    <section id="inventory">
      <article class="sku-card" data-sku="LAP-01" data-qty="2">
        <h3 class="title">Pro Workstation 16"</h3>
        <span class="price" data-ccy="USD">$1,899.50</span>
        <span class="status">active</span>
      </article>
      <article class="sku-card" data-sku="MON-02" data-qty="3">
        <h3 class="title">4K Studio Display</h3>
        <span class="price" data-ccy="EUR">€649.95</span>
        <span class="status">active</span>
      </article>
      <article class="sku-card" data-sku="KBD-03" data-qty="5">
        <h3 class="title">Topre Realforce Keyboard</h3>
        <span class="price" data-ccy="JPY">¥34,800</span>
        <span class="status">active</span>
      </article>
      <article class="sku-card" data-sku="OLD-99" data-qty="1">
        <h3 class="title">Discontinued Cable</h3>
        <span class="price" data-ccy="USD">$9.99</span>
        <span class="status">discontinued</span>
      </article>
    </section>
  </body>
</html>
"""

# Exact FX rates to USD (as strings, never floats!)
FX_TO_USD: dict[str, Decimal] = {
    "USD": Decimal("1.0000"),
    "EUR": Decimal("1.0875"),
    "JPY": Decimal("0.0067"),
}

# Currency minor-unit scales (JPY has 0 decimal places, USD/EUR have 2)
CCY_SCALE: dict[str, Decimal] = {
    "USD": Decimal("0.01"),
    "EUR": Decimal("0.01"),
    "JPY": Decimal("1"),
}


@dataclass(frozen=True, slots=True)
class LedgerLine:
    sku: str
    title: str
    qty: int
    currency: str
    unit_price_orig: Decimal
    unit_price_usd: Decimal
    line_subtotal_usd: Decimal
    line_tax_usd: Decimal
    line_total_usd: Decimal


def clean_price_text(raw: str) -> Decimal:
    """Strips currency symbols and thousands separators, returning exact Decimal."""
    cleaned = re.sub(r"[^\d.]", "", raw)
    return Decimal(cleaned)


def scrape_active_catalog(html: str) -> list[tuple[str, str, int, str, Decimal]]:
    """Uses SoupStrainer + CSS selectors to extract only active sku-card items."""
    strainer = SoupStrainer("article", class_="sku-card")
    soup = BeautifulSoup(html, "lxml", parse_only=strainer)

    items: list[tuple[str, str, int, str, Decimal]] = []
    # CSS selector filters out discontinued items in one pass
    for card in soup.select("article.sku-card:has(span.status)"):
        status = card.select_one("span.status").get_text(strip=True).lower()
        if status != "active":
            continue

        sku = str(card.get("data-sku", "UNKNOWN"))
        qty = int(card.get("data-qty", 1))
        title = card.select_one("h3.title").get_text(strip=True)
        price_el = card.select_one("span.price")
        ccy = str(price_el.get("data-ccy", "USD")).upper()
        unit_price = clean_price_text(price_el.get_text(strip=True)).quantize(CCY_SCALE[ccy])
        items.append((sku, title, qty, ccy, unit_price))

    return items


def build_exact_ledger(
    items: list[tuple[str, str, int, str, Decimal]],
    tax_rate: Decimal = Decimal("0.0825"),
) -> tuple[list[LedgerLine], Decimal]:
    """Computes exact USD totals using localcontext + ROUND_HALF_EVEN."""
    usd_cent = CCY_SCALE["USD"]
    lines: list[LedgerLine] = []
    grand_total = Decimal("0.00")

    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN

        for sku, title, qty, ccy, unit_orig in items:
            fx_rate = FX_TO_USD[ccy]
            unit_usd = (unit_orig * fx_rate).quantize(usd_cent)
            subtotal_usd = (unit_usd * qty).quantize(usd_cent)
            tax_usd = (subtotal_usd * tax_rate).quantize(usd_cent)
            total_usd = subtotal_usd + tax_usd
            grand_total += total_usd

            lines.append(
                LedgerLine(
                    sku=sku,
                    title=title,
                    qty=qty,
                    currency=ccy,
                    unit_price_orig=unit_orig,
                    unit_price_usd=unit_usd,
                    line_subtotal_usd=subtotal_usd,
                    line_tax_usd=tax_usd,
                    line_total_usd=total_usd,
                )
            )

    return lines, grand_total


if __name__ == "__main__":
    catalog = scrape_active_catalog(STORE_HTML)
    ledger, grand_total = build_exact_ledger(catalog)

    print(f"{'SKU':<8} {'Title':<26} {'Qty':>3} {'Orig':>12} {'USD Sub':>10} {'Tax':>8} {'Total USD':>11}")
    print("-" * 84)
    for row in ledger:
        orig_str = f"{row.currency} {row.unit_price_orig}"
        print(
            f"{row.sku:<8} {row.title:<26} {row.qty:>3} {orig_str:>12} "
            f"${row.line_subtotal_usd:>9} ${row.line_tax_usd:>7} ${row.line_total_usd:>10}"
        )
    print("-" * 84)
    print(f"{'GRAND TOTAL (USD, exact ROUND_HALF_EVEN):':<72} ${grand_total:>10}")
```

---

| [⬅️ Module 31: APScheduler Background Scheduling](31_apscheduler_background_scheduling.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [🏠 Back to Home](../README.md) |
| :--- | :---: | ---: |


---

## Deep-Dive Technical Internals, Reference Tables & Production War Room

> [!NOTE]
> The sections below extend Module 32 with `beautifulsoup4` parse-tree memory internals, parser engine comparison (`lxml` vs `html.parser` vs `html5lib`), `decimal.Decimal` IEEE-754 vs base-10 3-tuple internals, complete reference tables, **6 Production War Room RCAs**, and **16 heavily commented runnable scenarios**.

---

### 1. Under the Hood: `beautifulsoup4` Parse Trees & `decimal.Decimal` Arithmetic

#### 1.1 `beautifulsoup4` `Tag` / `NavigableString` Memory vs Parser Engines
When `BeautifulSoup(html, parser)` parses a document, it constructs a doubly-linked Python object tree (`parent`, `next_sibling`, `previous_sibling`, `contents`, `attrs` dict) where **every** HTML element is a `bs4.element.Tag` instance and **every** text node is a `NavigableString` (a `str` subclass with parent/sibling pointers).
- **Memory amplification**: A 5 MB raw HTML file typically expands to **50–120 MB** of Python objects in RAM because every `Tag` carries `__dict__`, `attrs`, and 6+ pointer references!
- **Parser Engine Comparison**:

| Parser | Invocation | Underlying Engine | Speed | Memory | Broken-HTML Tolerance | Best For |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`lxml`** | `BeautifulSoup(html, "lxml")` | C `libxml2` via Cython | **Fastest** (5–15x faster than `html.parser`) | Lowest C parse overhead | High (fixes unclosed tags cleanly) | **Production scraping** (requires `pip install lxml`). |
| **`html.parser`** | `BeautifulSoup(html, "html.parser")` | Python stdlib `HTMLParser` | Medium | Medium | Medium (can mis-nest severely malformed HTML) | Zero-dependency scripts & moderate HTML. |
| **`html5lib`** | `BeautifulSoup(html, "html5lib")` | Pure Python WHATWG HTML5 spec | **Slowest** (5–20x slower than `lxml`) | Highest | **Browser-identical** (exact Chrome/Firefox tree) | Adversarial / horribly broken legacy HTML. |
| **`lxml-xml`** | `BeautifulSoup(xml, "xml")` | C `libxml2` XML mode | Fastest | Lowest | Strict XML (case-sensitive tags) | Sitemaps, RSS/Atom feeds, SOAP/XML invoices. |

#### 1.2 `SoupStrainer` Partial Parsing (5x–10x Speed & Memory Win)
If you only need `<table id="pricing">` or `<a href="...">` from a 10 MB product page:
- Pass `parse_only=SoupStrainer("table", id="pricing")` to `BeautifulSoup(html, "lxml", parse_only=...)`.
- `bs4` instructs the underlying parser to **discard** all unrelated `Tag` and `NavigableString` allocations during tree construction, cutting RAM and parse time by 80–90%!

#### 1.3 Encoding Detection (`chardet` / `charset_normalizer` / `UnicodeDammit`)
- Never pass `resp.text` blindly to `BeautifulSoup` when scraping legacy sites without `Content-Type: ...; charset=utf-8` headers (`requests` defaults to `ISO-8859-1` for `text/*` per RFC 2616, causing **mojibake** like `â‚¬` instead of `€`!).
- Always pass **raw `resp.content` (`bytes`)** to `BeautifulSoup(resp.content, "lxml")` (or specify `from_encoding="utf-8"` / `"windows-1252"`). `bs4`'s `UnicodeDammit` inspects BOM, `<meta charset="...">`, and `charset_normalizer`/`chardet` statistical heuristics automatically.

#### 1.4 Why IEEE-754 `float` Fails Finance: `0.1 + 0.2 != 0.3`
IEEE-754 binary64 `float` represents numbers in **base 2**: $m \times 2^e$.
- Just as $1/3 = 0.3333\dots$ repeats infinitely in base 10, **$1/10 = 0.1$ repeats infinitely in base 2**:
  - `0.1` in binary64 = `0.0001100110011001100110011001100110011001100110011001101...` = `0.1000000000000000055511151231257827021181583404541015625`
  - `0.2` in binary64 = `0.200000000000000011102230246251565404236316680908203125`
  - `0.1 + 0.2` = `0.3000000000000000444089209850062616169452667236328125` (`!= 0.3`)!
- Over millions of ledger entries, these tiny binary rounding errors accumulate into **unreconciled penny/dollar drift** that fails financial audits.

#### 1.5 `decimal.Decimal` 3-Tuple Representation & `cdecimal` Speed
Python's `decimal` module (backed by the C `_decimal` / `libmpdec` library since Python 3.3) stores every number in **exact base 10** as a 3-tuple `DecimalTuple(sign, digits, exponent)`:
- `Decimal("-12.34").as_tuple()` -> `DecimalTuple(sign=1, digits=(1, 2, 3, 4), exponent=-2)` meaning $-1 \times 1234 \times 10^{-2}$.
- **Never construct from `float`!** `Decimal(0.1)` captures the *already-corrupted* binary64 value `Decimal('0.1000000000000000055511151231257827021181583404541015625')`. Always construct from **`str`** (`Decimal("0.1")`) or **`int`** (`Decimal(10) / Decimal(100)`).

#### 1.6 `ROUND_HALF_EVEN` (Banker's Rounding) vs `ROUND_HALF_UP` & `localcontext()`
- **`ROUND_HALF_UP`**: Ties (`.5`) always round away from zero (`2.5 -> 3`, `3.5 -> 4`). Introduces a **systematic upward bias** across large transaction volumes.
- **`ROUND_HALF_EVEN`** (Banker's Rounding, Python's default): Ties (`.5`) round to the **nearest even** digit (`2.5 -> 2`, `3.5 -> 4`). Half of ties round up and half round down, making cumulative rounding bias **statistically zero**.
- **`localcontext()` Isolation**:
  - `decimal.getcontext()` is **thread-local and async-task-safe** (via `contextvars` in modern Python), **but** mutating `getcontext().prec = 6` globally leaks to every other function in that thread/task!
  - Always use `with decimal.localcontext() as ctx:` so precision and rounding overrides are strictly scoped and automatically restored on exit.
- **Signals & Traps (`InvalidOperation`, `DivisionByZero`, `FloatOperation`)**:
  - Enable `ctx.traps[decimal.FloatOperation] = True` in test suites/financial services to **crash immediately** if any developer accidentally mixes a `float` with a `Decimal` (e.g., `Decimal("10.00") * 1.08`)!

---

### 2. Complete Reference Tables

#### 2.1 `decimal` Rounding Modes
| Mode Constant | Rule for `2.5` | Rule for `3.5` | Rule for `-2.5` | Financial Use Case |
| :--- | :--- | :--- | :--- | :--- |
| **`ROUND_HALF_EVEN`** | `2` | `4` | `-2` | **Default**; GAAP/IFRS ledgers, tax aggregation (zero bias). |
| **`ROUND_HALF_UP`** | `3` | `4` | `-3` | Retail POS / customer-facing receipts where "0.5 rounds up" is expected. |
| **`ROUND_HALF_DOWN`** | `2` | `3` | `-2` | Rare; conservative payout rounding. |
| **`ROUND_DOWN`** (Truncate) | `2` | `3` | `-2` | Fee/commission truncation toward zero. |
| **`ROUND_FLOOR`** | `2` | `3` | `-3` | Round toward $-\infty$. |
| **`ROUND_CEILING`** | `3` | `4` | `-2` | Round toward $+\infty$ (e.g., minimum billable unit). |

#### 2.2 `beautifulsoup4` Navigation & Extraction Methods
| Method / Attribute | Returns | Speed / Behavior | Common Gotcha |
| :--- | :--- | :--- | :--- |
| `soup.select("div.card > span.price")` | `list[Tag]` | CSS selector via `soupsieve` | Returns `[]` if missing; supports `:nth-of-type`, `[data-sku]`, `:not(...)`. |
| `soup.select_one(...)` | `Tag \| None` | Stops at **first** match | Always guard `if el is not None:` before `.get_text()`. |
| `soup.find_all("tr", class_="row")` | `ResultSet` | Python filter traversal | Use `class_="..."` (not `class=`, which is a Python keyword). |
| `el.get_text(" ", strip=True)` | `str` | Joins child text nodes with `" "` | Without `" "` separator, `<span>$10</span><span>USD</span>` becomes `"$10USD"`. |
| `el.string` | `NavigableString \| None` | Only if **single** text child | Returns `None` if tag contains any nested child tag or comment! |
| `el.decompose()` | `None` | Destroys tag & frees memory | Use to strip `<script>`, `<style>`, `<svg>` before text extraction. |

---

### 3. Production War Room: 6 Real-World RCAs

#### War Room RCA #1: `Decimal(float_price)` Silently Injected Sub-Cent Drift into Stripe Invoices
- **Symptom**: Reconciliation job flagged \$0.01 discrepancies on ~3% of multi-item B2B invoices.
- **Root Cause**: A scraper extracted `price = float("19.99")` and then passed it to `Decimal(price)` instead of `Decimal(raw_text)`. `Decimal(19.99)` evaluated to `Decimal('19.989999999999998436805981327779591083526611328125')`, which combined with tax rounding drifted by 1 cent.
- **Fix**: Never convert scraped price strings to `float`. Parse directly with `Decimal(cleaned_str)` and enable `ctx.traps[decimal.FloatOperation] = True` in CI/tests.

#### War Room RCA #2: `BeautifulSoup(resp.text)` Produced Mojibake (`â‚¬49.99`) on European Vendor Pages
- **Symptom**: Price parser crashed with `InvalidOperation` on `â‚¬49.99` from a German supplier's HTML page.
- **Root Cause**: The supplier's HTTP response omitted `charset=utf-8` in `Content-Type: text/html`, though the HTML had `<meta charset="utf-8">`. `requests` fell back to `ISO-8859-1` when decoding `resp.text`, corrupting UTF-8 `€` (`\xe2\x82\xac`) into `â‚¬`.
- **Fix**: Pass raw `resp.content` (`bytes`) directly to `BeautifulSoup(resp.content, "lxml")` so `UnicodeDammit` reads `<meta charset="utf-8">` and decodes bytes accurately.

#### War Room RCA #3: Scraping 50 MB HTML Catalogs OOM-Killed Worker Pods
- **Symptom**: A price-monitoring worker with a 512 MB RAM limit crashed with `ExitCode 137 (OOMKilled)` on a single 45 MB HTML page.
- **Root Cause**: `BeautifulSoup(huge_html, "html.parser")` materialized ~600,000 Python `Tag` and `NavigableString` objects in memory (~650 MB).
- **Fix**: Switch to `lxml` + `SoupStrainer("div", class_="product-card")` so only matching subtrees are instantiated, and call `soup.decompose()` immediately after extracting DTOs.

#### War Room RCA #4: Global `getcontext().prec = 4` Corrupted Downstream Crypto/FX Calculations
- **Symptom**: FX rate calculations in an unrelated endpoint suddenly rounded to 4 significant digits, causing massive pricing errors.
- **Root Cause**: A developer wrote `decimal.getcontext().prec = 4` inside a utility function instead of using `with decimal.localcontext() as ctx:`.
- **Fix**: Ban bare `getcontext()` mutations in code review; always use `with localcontext() as ctx:`.

#### War Room RCA #5: `el.string` Returned `None` After Vendor Added `<sup>.99</sup>` Tag
- **Symptom**: Scraper started returning `None` for all prices on a vendor site overnight.
- **Root Cause**: Vendor changed `<span class="price">$19.99</span>` to `<span class="price">$19<sup>.99</sup></span>`. `BeautifulSoup`'s `.string` property returns `None` whenever a `Tag` has more than one child node!
- **Fix**: Replace `.string` with `.get_text("", strip=True)` (or `"".join(el.stripped_strings)`).

#### War Room RCA #6: `lxml` vs `html.parser` Diverged on Unclosed `<td>` Tags
- **Symptom**: Scraper extracted misaligned columns in CI (`html.parser`) vs production (`lxml`).
- **Root Cause**: Target HTML had unclosed `<td>` tags inside `<tr>`. `html.parser` nested subsequent `<td>`s inside the previous `<td>`, whereas `lxml` (`libxml2`) closed them as siblings.
- **Fix**: Explicitly pin `"lxml"` in both production and tests (never omit the parser argument `BeautifulSoup(html)`!).


---

### 4. 16 Technical Deep-Dive Scenarios (Heavily Commented Runnable Code)

#### Scenario 1: `Decimal` 3-Tuple Internals & Proving Why `Decimal(float)` Is Fatal
Inspects `as_tuple()` on exact string-constructed vs corrupted float-constructed `Decimal` values.

```python
from decimal import Decimal


def inspect_decimal_internals() -> None:
    exact = Decimal("0.1") + Decimal("0.2")
    corrupted = Decimal(0.1) + Decimal(0.2)

    print("Exact 0.1 + 0.2     :", exact, "tuple=", exact.as_tuple())
    print("From float 0.1 + 0.2:", corrupted)
    assert exact == Decimal("0.3")
    assert corrupted != Decimal("0.3")

    neg = Decimal("-123.450")
    t = neg.as_tuple()
    # sign=1 means negative; exponent=-3 preserves trailing zero precision!
    print(f"-123.450 -> sign={t.sign}, digits={t.digits}, exponent={t.exponent}")


if __name__ == "__main__":
    inspect_decimal_internals()
```

#### Scenario 2: `FloatOperation` Trap — Catching Accidental `float` Mixing at Runtime
Enables `decimal.FloatOperation` trap inside `localcontext()` so any accidental `Decimal(0.1)` or `Decimal("10") * 1.05` raises `FloatOperation` immediately.

```python
from decimal import Decimal, FloatOperation, localcontext


def strict_financial_calculation() -> None:
    with localcontext() as ctx:
        ctx.traps[FloatOperation] = True
        price = Decimal("19.99")
        tax = (price * Decimal("0.0825")).quantize(Decimal("0.01"))
        print("Strict tax:", tax)

        try:
            _ = price * 1.0825  # Accidental float!
        except FloatOperation as exc:
            print("Caught FloatOperation trap as expected:", type(exc).__name__)


if __name__ == "__main__":
    strict_financial_calculation()
```

#### Scenario 3: `ROUND_HALF_EVEN` (Banker's Rounding) vs `ROUND_HALF_UP` Drift Simulation
Simulates 10,000 half-cent ties to prove `ROUND_HALF_UP` introduces systematic upward bias while `ROUND_HALF_EVEN` yields zero bias.

```python
from decimal import Decimal, ROUND_HALF_EVEN, ROUND_HALF_UP, localcontext


def simulate_rounding_bias() -> None:
    # 10,000 values ending in .005: $1.005, $1.015, $1.025, ...
    amounts = [Decimal("1.005") + Decimal("0.01") * i for i in range(1000)]
    exact_sum = sum(amounts, Decimal("0"))
    cent = Decimal("0.01")

    with localcontext() as ctx:
        ctx.rounding = ROUND_HALF_EVEN
        even_sum = sum((a.quantize(cent) for a in amounts), Decimal("0"))

        ctx.rounding = ROUND_HALF_UP
        up_sum = sum((a.quantize(cent) for a in amounts), Decimal("0"))

    print(f"Exact sum          : {exact_sum}")
    print(f"ROUND_HALF_EVEN sum: {even_sum} (drift={even_sum - exact_sum})")
    print(f"ROUND_HALF_UP sum  : {up_sum} (drift={up_sum - exact_sum})")


if __name__ == "__main__":
    simulate_rounding_bias()
```

#### Scenario 4: `localcontext()` Isolation Across `asyncio` Tasks
Verifies that mutating `localcontext().prec` inside one `asyncio` coroutine does not leak into concurrent coroutines.

```python
import asyncio
from decimal import Decimal, localcontext


async def high_prec_task() -> Decimal:
    with localcontext() as ctx:
        ctx.prec = 40
        await asyncio.sleep(0.02)
        return Decimal(1) / Decimal(3)


async def low_prec_task() -> Decimal:
    with localcontext() as ctx:
        ctx.prec = 4
        await asyncio.sleep(0.01)
        return Decimal(1) / Decimal(3)


async def demo_async_localcontext() -> None:
    r_high, r_low = await asyncio.gather(high_prec_task(), low_prec_task())
    print("40-digit:", r_high)
    print("4-digit :", r_low)


if __name__ == "__main__":
    asyncio.run(demo_async_localcontext())
```

#### Scenario 5: Penny-Exact Proportional Allocation (Largest Remainder / Hamilton Method)
Splits a \$100.00 invoice across 3 equal shares (`$33.33`, `$33.33`, `$33.34`) so the parts **always** sum to the exact total without losing a cent!

```python
from decimal import Decimal, ROUND_DOWN


def allocate_exact(total: Decimal, weights: list[Decimal], quantum: Decimal = Decimal("0.01")) -> list[Decimal]:
    weight_sum = sum(weights, Decimal("0"))
    raw_shares = [(total * w) / weight_sum for w in weights]
    floored = [s.quantize(quantum, rounding=ROUND_DOWN) for s in raw_shares]
    remainder = total - sum(floored, Decimal("0"))

    # Distribute leftover pennies to shares with the largest fractional remainders
    pennies = int((remainder / quantum).to_integral_value())
    order = sorted(range(len(weights)), key=lambda i: raw_shares[i] - floored[i], reverse=True)
    for idx in order[:pennies]:
        floored[idx] += quantum

    assert sum(floored, Decimal("0")) == total
    return floored


if __name__ == "__main__":
    shares = allocate_exact(Decimal("100.00"), [Decimal("1"), Decimal("1"), Decimal("1")])
    print("Exact 3-way split of $100.00:", [str(s) for s in shares], "sum=", sum(shares))
```

#### Scenario 6: Handling `InvalidOperation` & `DivisionByZero` Gracefully in Scraped Price Normalization
Normalizes messy international price strings (`"$1,299.50"`, `"€ 49,95"`, `"N/A"`) into `Decimal` without crashing on `"N/A"`.

```python
from decimal import Decimal, InvalidOperation
import re


def parse_scraped_price(raw: str) -> Decimal | None:
    cleaned = re.sub(r"[^\d,.\-]", "", raw.strip())
    if not cleaned:
        return None
    # Handle European decimal comma (e.g., "49,95" or "1.299,50")
    if "," in cleaned and "." in cleaned:
        if cleaned.rfind(",") > cleaned.rfind("."):
            cleaned = cleaned.replace(".", "").replace(",", ".")
        else:
            cleaned = cleaned.replace(",", "")
    elif "," in cleaned:
        parts = cleaned.split(",")
        cleaned = cleaned.replace(",", ".") if len(parts[-1]) == 2 else cleaned.replace(",", "")

    try:
        return Decimal(cleaned)
    except InvalidOperation:
        return None


if __name__ == "__main__":
    for sample in ["$1,299.50", "€ 49,95", "1.299,00 EUR", "Out of Stock"]:
        print(f"{sample!r:18} -> {parse_scraped_price(sample)!r}")
```

#### Scenario 7: `SoupStrainer` Partial Parsing Benchmark vs Full-Tree Parsing
Demonstrates how `SoupStrainer` skips 95% of an HTML document so only target `<tr class="invoice-row">` elements are allocated.

```python
from bs4 import BeautifulSoup, SoupStrainer
import time


def demo_soup_strainer() -> None:
    noise = "".join(f"<div class='nav-{i}'><span>menu {i}</span></div>" for i in range(2000))
    target = "<table id='ledger'><tr class='invoice-row'><td>INV-101</td><td>$42.50</td></tr></table>"
    html = f"<html><body>{noise}{target}{noise}</body></html>"

    t0 = time.perf_counter()
    full_soup = BeautifulSoup(html, "html.parser")
    full_rows = full_soup.select("tr.invoice-row")
    t_full = (time.perf_counter() - t0) * 1000

    t1 = time.perf_counter()
    only_rows = SoupStrainer("tr", class_="invoice-row")
    partial_soup = BeautifulSoup(html, "html.parser", parse_only=only_rows)
    part_rows = partial_soup.find_all("tr")
    t_part = (time.perf_counter() - t1) * 1000

    print(f"Full parse: {t_full:.2f}ms ({len(full_rows)} row) | SoupStrainer: {t_part:.2f}ms ({len(part_rows)} row)")


if __name__ == "__main__":
    demo_soup_strainer()
```

#### Scenario 8: Fixing Mojibake by Passing Raw `bytes` + `UnicodeDammit`
Shows how passing raw UTF-8 `bytes` with `<meta charset="utf-8">` avoids `ISO-8859-1` corruption of `€` and `£`.

```python
from bs4 import BeautifulSoup


def demo_encoding_from_bytes() -> None:
    raw_bytes = b'<html><head><meta charset="utf-8"></head><body><span>\xe2\x82\xac49.99</span></body></html>'
    # Wrong: decoding UTF-8 bytes as latin-1 first creates mojibake!
    bad_soup = BeautifulSoup(raw_bytes.decode("latin-1"), "html.parser")
    # Right: pass raw bytes so BeautifulSoup inspects <meta charset>
    good_soup = BeautifulSoup(raw_bytes, "html.parser")

    print("Bad (latin-1 str):", bad_soup.select_one("span").get_text())
    print("Good (raw bytes) :", good_soup.select_one("span").get_text())


if __name__ == "__main__":
    demo_encoding_from_bytes()
```

#### Scenario 9: Stripping `<script>`, `<style>`, and `<svg>` Noise with `.decompose()`
Cleans noisy HTML before extracting article text or LLM RAG chunks.

```python
from bs4 import BeautifulSoup


def extract_clean_text(html: str) -> str:
    soup = BeautifulSoup(html, "html.parser")
    for junk in soup(["script", "style", "svg", "noscript"]):
        junk.decompose()
    return soup.get_text(" ", strip=True)


if __name__ == "__main__":
    dirty = """
    <article>
      <h1>Quarterly Report</h1>
      <script>window.__DATA__ = {secret: 1};</script>
      <style>.hidden { display: none; }</style>
      <p>Revenue grew <strong>18.4%</strong> YoY.</p>
    </article>
    """
    print("Clean text:", extract_clean_text(dirty))
```

#### Scenario 10: Extracting HTML Tables with `colspan` / `rowspan` Normalization
Safely extracts structured financial tables even when header or data cells omit/span columns.

```python
from bs4 import BeautifulSoup


def parse_html_table(html: str) -> list[dict[str, str]]:
    soup = BeautifulSoup(html, "html.parser")
    table = soup.select_one("table")
    if not table:
        return []
    headers = [th.get_text(" ", strip=True) for th in table.select("thead th")]
    rows: list[dict[str, str]] = []
    for tr in table.select("tbody tr"):
        cells = [td.get_text(" ", strip=True) for td in tr.select("td")]
        if len(cells) == len(headers):
            rows.append(dict(zip(headers, cells)))
    return rows


if __name__ == "__main__":
    tbl_html = """
    <table>
      <thead><tr><th>Ticker</th><th>Price</th><th>Change</th></tr></thead>
      <tbody>
        <tr><td>ACME</td><td>$142.10</td><td>+1.25%</td></tr>
        <tr><td>GLOB</td><td>$88.05</td><td>-0.40%</td></tr>
      </tbody>
    </table>
    """
    print("Parsed table:", parse_html_table(tbl_html))
```

#### Scenario 11: Avoiding `.string` Pitfall on Nested Inline Tags (`$19<sup>.99</sup>`)
Demonstrates why `.get_text("", strip=True)` succeeds where `.string` returns `None`.

```python
from bs4 import BeautifulSoup


def demo_string_vs_get_text() -> None:
    html = '<span class="price">$19<sup>.99</sup></span>'
    soup = BeautifulSoup(html, "html.parser")
    el = soup.select_one("span.price")
    assert el is not None
    print("el.string (BROKEN):", repr(el.string))
    print("el.get_text('')   :", repr(el.get_text("", strip=True)))


if __name__ == "__main__":
    demo_string_vs_get_text()
```

#### Scenario 12: Multi-Currency FX Conversion with Exact `quantize()` & Audit Precision
Maintains 28-digit intermediate precision during FX cross-rate multiplication and quantizes only at settlement currency boundaries (JPY = `1`, USD/EUR = `0.01`, KWD = `0.001`).

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext

CURRENCY_QUANTA = {
    "USD": Decimal("0.01"),
    "EUR": Decimal("0.01"),
    "JPY": Decimal("1"),
    "KWD": Decimal("0.001"),
}


def convert_fx(amount: Decimal, rate: Decimal, target_ccy: str) -> Decimal:
    quantum = CURRENCY_QUANTA[target_ccy]
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN
        return (amount * rate).quantize(quantum)


if __name__ == "__main__":
    print("100.00 USD -> JPY:", convert_fx(Decimal("100.00"), Decimal("154.375"), "JPY"))
    print("100.00 USD -> KWD:", convert_fx(Decimal("100.00"), Decimal("0.30745"), "KWD"))
```

#### Scenario 13: Validating `Decimal` Column Scale & Precision Before Database Insert
Guards against `NumericValueOutOfRange` in PostgreSQL `NUMERIC(12, 2)` columns before executing SQL.

```python
from decimal import Decimal


def validate_numeric_column(val: Decimal, precision: int = 12, scale: int = 2) -> Decimal:
    if not val.is_finite():
        raise ValueError(f"Non-finite Decimal rejected: {val}")
    quantized = val.quantize(Decimal(10) ** -scale)
    t = quantized.as_tuple()
    if len(t.digits) > precision:
        raise ValueError(f"Decimal {quantized} exceeds NUMERIC({precision}, {scale})")
    return quantized


if __name__ == "__main__":
    print("Valid:", validate_numeric_column(Decimal("9999999999.99")))
    try:
        validate_numeric_column(Decimal("NaN"))
    except ValueError as e:
        print("Rejected NaN:", e)
```

#### Scenario 14: Compound Interest & Amortization with `Decimal` (Zero Drift Over 360 Months)
Computes monthly mortgage payment using exact `Decimal` exponentiation and tracks remaining principal.

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext


def monthly_payment(principal: Decimal, annual_rate: Decimal, months: int) -> Decimal:
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN
        r = annual_rate / Decimal("12")
        factor = (Decimal("1") + r) ** months
        pmt = principal * (r * factor) / (factor - Decimal("1"))
        return pmt.quantize(Decimal("0.01"))


if __name__ == "__main__":
    print("30yr $400k @ 6.5% monthly:", monthly_payment(Decimal("400000.00"), Decimal("0.065"), 360))
```

#### Scenario 15: Extracting JSON-LD (`<script type="application/ld+json">`) via `BeautifulSoup`
Prefers structured Schema.org JSON-LD embedded in HTML over brittle CSS class scraping when available.

```python
import json
from decimal import Decimal
from bs4 import BeautifulSoup


def extract_json_ld_price(html: str) -> tuple[str, Decimal] | None:
    soup = BeautifulSoup(html, "html.parser")
    for script in soup.select('script[type="application/ld+json"]'):
        data = json.loads(script.get_text())
        if data.get("@type") == "Product":
            ccy = data["offers"]["priceCurrency"]
            # Always stringify price before Decimal() in case JSON parsed a float!
            price = Decimal(str(data["offers"]["price"]))
            return ccy, price
    return None


if __name__ == "__main__":
    page = '<script type="application/ld+json">{"@type":"Product","offers":{"priceCurrency":"USD","price":199.95}}</script>'
    print("JSON-LD Offer:", extract_json_ld_price(page))
```

#### Scenario 16: Absolute URL Resolution (`urllib.parse.urljoin`) & Link Filtering
Safely resolves relative `href`s (`../catalog/item?id=5`, `//cdn.example.com/a`) against the base page URL while skipping `javascript:` and `#fragment` links.

```python
from urllib.parse import urljoin, urlparse
from bs4 import BeautifulSoup


def extract_http_links(html: str, base_url: str) -> list[str]:
    soup = BeautifulSoup(html, "html.parser")
    urls: list[str] = []
    for a in soup.select("a[href]"):
        href = str(a["href"]).strip()
        if not href or href.startswith(("#", "javascript:", "mailto:")):
            continue
        abs_url = urljoin(base_url, href)
        if urlparse(abs_url).scheme in {"http", "https"}:
            urls.append(abs_url)
    return urls


if __name__ == "__main__":
    sample = '<a href="/pricing">Pricing</a><a href="javascript:void(0)">Skip</a><a href="../docs">Docs</a>'
    print("Resolved URLs:", extract_http_links(sample, "https://app.example.com/v2/home"))
```


---

### 5. Additional Production War Room RCAs (#7–#10)

#### War Room RCA #7: `Decimal("NaN")` / `Decimal("Infinity")` Passed JSON Validation & Crashed PostgreSQL
- **Symptom**: A pricing API endpoint accepted `{"price": "NaN"}` or `{"price": "Infinity"}` via Pydantic `Decimal`, then failed with `psycopg2.DataError: cannot convert NaN to numeric` on DB insert.
- **Root Cause**: `decimal.Decimal("NaN")` and `Decimal("Infinity")` are valid `Decimal` instances in Python (`isinstance(x, Decimal)` is `True`!), and `NaN != NaN` breaks equality checks.
- **Fix**: Explicitly validate `if not val.is_finite(): raise ValueError(...)` at API boundaries and enable `InvalidOperation` traps where appropriate.

#### War Room RCA #8: `soup.select_one()` AttributeError (`'NoneType' object has no attribute 'get_text'`)
- **Symptom**: An A/B test on an e-commerce site hid the `.discount-badge` element for 10% of requests, crashing the entire scraping batch.
- **Root Cause**: Code chained `soup.select_one(".discount-badge").get_text(strip=True)` without checking for `None`.
- **Fix**: Always use a safe helper `def text_or_none(el: Tag | None) -> str | None: return el.get_text(" ", strip=True) if el else None`.

#### War Room RCA #9: `Decimal.quantize()` Raised `InvalidOperation` When `ctx.prec` Was Too Small
- **Symptom**: Quantizing a \$1.2 billion ledger total (`Decimal("1234567890.123")`) to `Decimal("0.01")` crashed with `decimal.InvalidOperation: [<class 'decimal.InvalidOperation'>]`.
- **Root Cause**: A developer had set `ctx.prec = 8` for display formatting. In `decimal`, `quantize()` requires the result's total significant digits (`12` digits for `1234567890.12`) to fit inside `ctx.prec`!
- **Fix**: Keep `ctx.prec = 28` (default) or `38` for all financial calculations; `quantize(Decimal("0.01"))` controls decimal scale, while `ctx.prec` must exceed the maximum integer + fractional digits.

#### War Room RCA #10: `BeautifulSoup` `NavigableString` Memory Pinning Kept Entire 20 MB DOM Alive
- **Symptom**: Caching scraped product titles in an LRU cache caused worker RAM to balloon to 2 GB after 100 pages.
- **Root Cause**: `el.string` returns a `NavigableString`, which holds a `.parent` reference back to the entire `BeautifulSoup` parse tree! Storing `NavigableString` objects in a cache pins the whole DOM in memory so GC cannot free it.
- **Fix**: Always convert extracted text with `str(...)` (`.get_text()` already returns a plain `str`, whereas `.string` and `el["href"]` can return `NavigableString`!).

---

### 6. Advanced Deep-Dive Scenarios (Scenarios 17–30)

#### Scenario 17: Exposing the `NavigableString` DOM-Pinning Memory Trap (and `str()` Fix)
Proves that `el.string` keeps a live `.parent` reference to the entire `BeautifulSoup` tree whereas `str(el.string)` / `el.get_text()` does not.

```python
from bs4 import BeautifulSoup, NavigableString


def demo_navigable_string_leak() -> None:
    soup = BeautifulSoup("<html><body><div class='big'><p>Title</p></div></body></html>", "html.parser")
    p_tag = soup.select_one("p")
    assert p_tag is not None
    nav_str = p_tag.string
    assert isinstance(nav_str, NavigableString)

    # NavigableString pins its parent <p> -> <div> -> <body> -> <html>!
    print("NavigableString.parent is <p>:", nav_str.parent.name)

    plain_str = p_tag.get_text(strip=True)
    print("Plain str type:", type(plain_str), "has parent attr:", hasattr(plain_str, "parent"))


if __name__ == "__main__":
    demo_navigable_string_leak()
```

#### Scenario 18: Safe `Optional[Tag]` Extraction Helpers for Resilient Scrapers
Eliminates `AttributeError: 'NoneType' object has no attribute 'get_text'` across changing vendor HTML layouts.

```python
from bs4 import BeautifulSoup, Tag


def text_or_default(parent: Tag | BeautifulSoup, selector: str, default: str = "") -> str:
    el = parent.select_one(selector)
    return el.get_text(" ", strip=True) if el is not None else default


def attr_or_none(parent: Tag | BeautifulSoup, selector: str, attr: str) -> str | None:
    el = parent.select_one(selector)
    if el is None or not el.has_attr(attr):
        return None
    val = el[attr]
    return " ".join(val) if isinstance(val, list) else str(val)


if __name__ == "__main__":
    soup = BeautifulSoup('<div class="card"><a href="/p/1" class="btn primary">Buy</a></div>', "html.parser")
    print("Title:", repr(text_or_default(soup, ".missing", "N/A")))
    print("Href :", repr(attr_or_none(soup, "a", "href")))
```

#### Scenario 19: `Decimal` `normalize()` & `as_integer_ratio()` for Exact Fraction/Display Formatting
Strips trailing zeros safely for API display (`Decimal("12.5000").normalize()` -> `Decimal("12.5")`) while handling scientific notation on multiples of 10 (`Decimal("100").normalize()` -> `1E+2`).

```python
from decimal import Decimal


def format_clean_decimal(val: Decimal) -> str:
    # Avoid scientific notation like '1E+2' when normalizing integers
    norm = val.normalize()
    return format(norm, "f") if norm == norm.to_integral_value() else str(norm)


if __name__ == "__main__":
    for d in [Decimal("100.00"), Decimal("12.5000"), Decimal("0.0010")]:
        print(f"{str(d):10} -> {format_clean_decimal(d)} (ratio={d.as_integer_ratio()})")
```

#### Scenario 20: `Decimal.quantize()` `InvalidOperation` Prevention with High `ctx.prec`
Demonstrates why `ctx.prec` must be large enough to hold all integer + fractional digits during `quantize()`.

```python
from decimal import Decimal, InvalidOperation, localcontext


def demo_quantize_prec_trap() -> None:
    big = Decimal("1234567890.1234")
    with localcontext() as ctx:
        ctx.prec = 8  # Too small for 12 total digits!
        try:
            _ = big.quantize(Decimal("0.01"))
        except InvalidOperation:
            print("prec=8 failed quantize() on 12-digit number!")

    with localcontext() as ctx:
        ctx.prec = 28
        print("prec=28 succeeded:", big.quantize(Decimal("0.01")))


if __name__ == "__main__":
    demo_quantize_prec_trap()
```

#### Scenario 21: Parsing HTML `<meta>` OpenGraph & Canonical Tags
Extracts SEO/product metadata (`og:title`, `og:price:amount`, `canonical`) cleanly from `<head>`.

```python
from bs4 import BeautifulSoup


def extract_opengraph(html: str) -> dict[str, str]:
    soup = BeautifulSoup(html, "html.parser")
    meta: dict[str, str] = {}
    for tag in soup.select("head meta[property][content]"):
        prop = str(tag["property"])
        if prop.startswith(("og:", "product:")):
            meta[prop] = str(tag["content"]).strip()
    canonical = soup.select_one('head link[rel="canonical"][href]')
    if canonical:
        meta["canonical"] = str(canonical["href"]).strip()
    return meta


if __name__ == "__main__":
    head_html = """
    <html><head>
      <meta property="og:title" content="Mechanical Keyboard" />
      <meta property="product:price:amount" content="149.99" />
      <link rel="canonical" href="https://shop.example.com/kb-1" />
    </head></html>
    """
    print("OpenGraph:", extract_opengraph(head_html))
```

#### Scenario 22: Splitting Tax-Inclusive Gross Prices into Net + VAT (`Decimal` Reverse Tax)
Computes exact Net and Tax from a tax-inclusive retail price (`$120.00` including 20% VAT -> Net `$100.00`, Tax `$20.00`) so `Net + Tax == Gross` always holds.

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext


def split_tax_inclusive(gross: Decimal, tax_rate: Decimal) -> tuple[Decimal, Decimal]:
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN
        net = (gross / (Decimal("1") + tax_rate)).quantize(Decimal("0.01"))
        tax = gross - net  # Guarantees net + tax == gross to the exact penny!
        return net, tax


if __name__ == "__main__":
    net, vat = split_tax_inclusive(Decimal("119.99"), Decimal("0.20"))
    print(f"Gross=$119.99 @ 20% VAT -> Net=${net}, VAT=${vat}, Check=${net + vat}")
```

#### Scenario 23: `soupsieve` Advanced CSS Selectors (`:not()`, `:has()`, `[data-*]`)
Uses modern CSS4 selectors built into `beautifulsoup4` (`soupsieve`) to filter out out-of-stock or sponsored cards in one expression.

```python
from bs4 import BeautifulSoup


def demo_css4_selectors() -> None:
    html = """
    <ul class="products">
      <li data-sku="A1" class="item sponsored"><span>Ad Item</span></li>
      <li data-sku="A2" class="item"><span>Real Item 1</span><span class="badge">In Stock</span></li>
      <li data-sku="A3" class="item"><span>Real Item 2</span></li>
    </ul>
    """
    soup = BeautifulSoup(html, "html.parser")
    # Select non-sponsored items that contain a .badge element
    active = soup.select("li.item:not(.sponsored):has(span.badge)")
    print("Filtered SKUs:", [el["data-sku"] for el in active])


if __name__ == "__main__":
    demo_css4_selectors()
```

#### Scenario 24: `Decimal` Division-by-Zero & Zero-Margin Guard in Financial Ratios
Safely computes gross margin `(revenue - cost) / revenue` without crashing on `$0.00` revenue rows.

```python
from decimal import Decimal, DivisionByZero, localcontext


def compute_gross_margin_pct(revenue: Decimal, cost: Decimal) -> Decimal | None:
    if revenue <= Decimal("0"):
        return None
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.traps[DivisionByZero] = True
        margin = ((revenue - cost) / revenue) * Decimal("100")
        return margin.quantize(Decimal("0.01"))


if __name__ == "__main__":
    print("Margin ($150 rev, $90 cost):", compute_gross_margin_pct(Decimal("150"), Decimal("90")), "%")
    print("Margin ($0 rev)            :", compute_gross_margin_pct(Decimal("0"), Decimal("10")))
```

#### Scenario 25: Streaming Sitemap XML Parsing with `SoupStrainer`
Extracts `<loc>` URLs from XML sitemaps without loading unrelated `<lastmod>` / `<priority>` tags.

```python
from bs4 import BeautifulSoup, SoupStrainer


def extract_sitemap_urls(xml_bytes: bytes) -> list[str]:
    only_locs = SoupStrainer("loc")
    soup = BeautifulSoup(xml_bytes, "html.parser", parse_only=only_locs)
    return [loc.get_text(strip=True) for loc in soup.find_all("loc")]


if __name__ == "__main__":
    sitemap = b"""<?xml version="1.0" encoding="UTF-8"?>
    <urlset><url><loc>https://example.com/a</loc><priority>0.8</priority></url>
    <url><loc>https://example.com/b</loc><priority>0.5</priority></url></urlset>"""
    print("Sitemap URLs:", extract_sitemap_urls(sitemap))
```

#### Scenario 26: Deterministic `Decimal` JSON Serialization (No Float Precision Loss)
Serializes `Decimal` values as strings (or `json.loads(..., parse_float=Decimal)`) across microservice boundaries without ever touching `float`.

```python
from decimal import Decimal
import json


class DecimalEncoder(json.JSONEncoder):
    def default(self, obj):
        if isinstance(obj, Decimal):
            return str(obj)
        return super().default(obj)


def demo_decimal_json_roundtrip() -> None:
    payload = {"invoice_id": "inv_1", "amount": Decimal("19.99"), "tax": Decimal("1.65")}
    wire = json.dumps(payload, cls=DecimalEncoder)
    # Parse back with parse_float=Decimal if upstream ever sends JSON numbers
    restored = json.loads('{"amount": 19.99, "tax": 1.65}', parse_float=Decimal)
    print("Encoded:", wire)
    print("Restored types:", {k: (type(v).__name__, v) for k, v in restored.items()})


if __name__ == "__main__":
    demo_decimal_json_roundtrip()
```

#### Scenario 27: Handling `<br>` Line Breaks Inside Scraped Addresses (`get_text("\n")`)
Preserves logical line breaks when scraping multi-line shipping addresses or descriptions formatted with `<br/>`.

```python
from bs4 import BeautifulSoup


def extract_multiline_address(html: str) -> list[str]:
    soup = BeautifulSoup(html, "html.parser")
    for br in soup.select("br"):
        br.replace_with("\n")
    raw = soup.get_text()
    return [line.strip() for line in raw.splitlines() if line.strip()]


if __name__ == "__main__":
    addr_html = "<address>Acme Corp<br/>123 Market St<br/>San Francisco, CA 94105</address>"
    print("Address lines:", extract_multiline_address(addr_html))
```

#### Scenario 28: Weighted Average Cost Basis (WAC) Ledger with `Decimal`
Tracks inventory/crypto cost basis across buys and partial sells without floating-point drift.

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext


class CostBasisTracker:
    def __init__(self) -> None:
        self.qty = Decimal("0")
        self.total_cost = Decimal("0.00")

    def buy(self, units: Decimal, unit_price: Decimal) -> None:
        self.qty += units
        self.total_cost += (units * unit_price).quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)

    def sell(self, units: Decimal) -> Decimal:
        if units > self.qty:
            raise ValueError("Insufficient inventory")
        with localcontext() as ctx:
            ctx.prec = 28
            avg_cost = self.total_cost / self.qty
            cogs = (units * avg_cost).quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)
            self.qty -= units
            self.total_cost -= cogs
            return cogs


if __name__ == "__main__":
    t = CostBasisTracker()
    t.buy(Decimal("10"), Decimal("10.00"))
    t.buy(Decimal("5"), Decimal("13.00"))
    print("COGS for selling 6 units:", t.sell(Decimal("6")), "| Remaining cost:", t.total_cost)
```

#### Scenario 29: Releasing Parse Tree Memory Immediately (`soup.decompose()`) in Batch Crawlers
Demonstrates deterministic memory cleanup in long-running scraping loops.

```python
from bs4 import BeautifulSoup


def process_page_and_release(html: str) -> str:
    soup = BeautifulSoup(html, "html.parser")
    try:
        h1 = soup.select_one("h1")
        return str(h1.get_text(strip=True)) if h1 else ""
    finally:
        # Breaks circular parent/sibling references immediately
        soup.decompose()


if __name__ == "__main__":
    print("Extracted:", process_page_and_release("<html><body><h1>Catalog</h1></body></html>"))
```

#### Scenario 30: End-to-End Currency-Safe Scraper Pipeline (Bytes -> `SoupStrainer` -> `Decimal` Ledger)
Combines raw `bytes` decoding, `SoupStrainer`, `FloatOperation` trap, and `ROUND_HALF_EVEN` aggregation into a single production template.

```python
from decimal import Decimal, FloatOperation, ROUND_HALF_EVEN, localcontext
from bs4 import BeautifulSoup, SoupStrainer


def run_hardened_scrape_pipeline(raw_html: bytes) -> Decimal:
    strainer = SoupStrainer("tr", class_="line-item")
    soup = BeautifulSoup(raw_html, "html.parser", parse_only=strainer)
    try:
        with localcontext() as ctx:
            ctx.prec = 28
            ctx.rounding = ROUND_HALF_EVEN
            ctx.traps[FloatOperation] = True

            total = Decimal("0.00")
            for row in soup.find_all("tr"):
                qty_el = row.select_one(".qty")
                price_el = row.select_one(".price")
                if not qty_el or not price_el:
                    continue
                qty = Decimal(qty_el.get_text(strip=True))
                price = Decimal(price_el.get_text(strip=True).lstrip("$€£"))
                total += (qty * price).quantize(Decimal("0.01"))
            return total
    finally:
        soup.decompose()


if __name__ == "__main__":
    doc = b"<html><body><table><tr class='line-item'><td class='qty'>3</td><td class='price'>$19.99</td></tr></table></body></html>"
    print("Hardened pipeline total: $", run_hardened_scrape_pipeline(doc))
```

---

### 7. Senior Engineering Code-Review Checklist (`beautifulsoup4` & `Decimal`)
- [ ] **Raw `bytes` to BeautifulSoup**: Pass `resp.content` (not `resp.text`) so `UnicodeDammit` prevents mojibake.
- [ ] **Explicit parser**: Always pass `"lxml"` (or `"html.parser"`), never omit the parser argument.
- [ ] **No `NavigableString` retention**: Extract with `.get_text(" ", strip=True)` or `str(...)`, and call `soup.decompose()` on large pages.
- [ ] **Never `Decimal(float)`**: Always construct `Decimal` from `str` or `int`; enable `ctx.traps[FloatOperation] = True` in tests.
- [ ] **Use `localcontext()`**: Never mutate global `decimal.getcontext()`; validate `val.is_finite()` before DB inserts.


---

### 8. Performance Benchmarks, Edge-Case Matrix & Additional Scenarios (31–44)

#### 8.1 Financial & Scraping Edge-Case Reference Matrix
| Domain | Edge Case | Wrong Approach | Production-Safe Approach |
| :--- | :--- | :--- | :--- |
| **Decimal** | JSON float `"price": 19.99` | `Decimal(data["price"])` | `Decimal(str(data["price"]))` or `json.loads(..., parse_float=Decimal)` |
| **Decimal** | Comparing `Decimal("10.0")` vs `Decimal("10.00")` | `str(a) == str(b)` | `a == b` (`True`) or `a.quantize(CENT) == b.quantize(CENT)` |
| **Decimal** | `NaN` / `Infinity` from external CSV | Store directly in DB | Reject with `if not d.is_finite(): raise ValueError(...)` |
| **bs4** | Multiple spaces/newlines in `<td>` | `.text.strip()` (leaves inner `\n`) | `" ".join(td.get_text(" ", strip=True).split())` |
| **bs4** | Class attribute `el["class"]` | `el["class"].startswith("btn")` | `el["class"]` is a `list[str]`! Use `"btn" in el.get("class", [])` |
| **bs4** | Self-closing `<br>` / `<img>` in `html.parser` | Assuming `lxml` behavior | Pin `"lxml"` consistently in prod & tests |

#### Scenario 31: Normalizing Whitespace & Non-Breaking Spaces (`\xa0`) in Scraped HTML
Replaces `&nbsp;` (`\xa0`) and collapsed newlines inside `<td>` cells cleanly.

```python
from bs4 import BeautifulSoup


def clean_cell_text(html: str) -> str:
    soup = BeautifulSoup(html, "html.parser")
    raw = soup.get_text(" ", strip=True).replace("\xa0", " ")
    return " ".join(raw.split())


if __name__ == "__main__":
    messy = "<td>  Total:\xa0\xa0\n  $1,240.00  </td>"
    print("Normalized:", repr(clean_cell_text(messy)))
```

#### Scenario 32: `el["class"]` List Behavior vs Single-String Attributes in `bs4`
Demonstrates that multi-valued HTML attributes (`class`, `rel`) return `list[str]` in `beautifulsoup4`, whereas `id` and `href` return `str`.

```python
from bs4 import BeautifulSoup


def demo_attr_types() -> None:
    soup = BeautifulSoup('<a id="cta" class="btn btn-primary" href="/go">Go</a>', "html.parser")
    a = soup.select_one("a")
    assert a is not None
    print("a['id']   :", type(a["id"]).__name__, repr(a["id"]))
    print("a['class']:", type(a["class"]).__name__, repr(a["class"]))
    assert "btn-primary" in a.get("class", [])


if __name__ == "__main__":
    demo_attr_types()
```

#### Scenario 33: `Decimal.compare()` & Sorting Mixed-Scale Decimals
Shows why `Decimal` natively sorts and compares values with different exponents (`10.0 == 10.000`) accurately.

```python
from decimal import Decimal


def demo_decimal_sorting() -> None:
    prices = [Decimal("19.9"), Decimal("19.900"), Decimal("2.50"), Decimal("100")]
    print("Sorted:", [str(p) for p in sorted(prices)])
    assert Decimal("19.9") == Decimal("19.900")


if __name__ == "__main__":
    demo_decimal_sorting()
```

#### Scenario 34: Prorating Subscription Upgrades to the Second with `Decimal`
Calculates exact prorated credit for mid-cycle SaaS plan upgrades without losing pennies.

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext


def prorate_upgrade(
    old_monthly: Decimal, new_monthly: Decimal, seconds_remaining: int, seconds_in_month: int
) -> Decimal:
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN
        ratio = Decimal(seconds_remaining) / Decimal(seconds_in_month)
        delta = (new_monthly - old_monthly) * ratio
        return delta.quantize(Decimal("0.01"))


if __name__ == "__main__":
    charge = prorate_upgrade(Decimal("29.00"), Decimal("99.00"), 15 * 86400, 30 * 86400)
    print("Mid-month upgrade prorated charge: $", charge)
```

#### Scenario 35: Extracting Pagination Links (`rel="next"`) for Polite Web Crawlers
Finds the next-page URL from `<link rel="next">` or `<a rel="next">` while enforcing same-origin domain checks.

```python
from urllib.parse import urljoin, urlparse
from bs4 import BeautifulSoup


def find_next_page(html: str, current_url: str) -> str | None:
    soup = BeautifulSoup(html, "html.parser")
    nxt = soup.select_one('link[rel="next"][href], a[rel="next"][href]')
    if not nxt:
        return None
    resolved = urljoin(current_url, str(nxt["href"]))
    if urlparse(resolved).netloc != urlparse(current_url).netloc:
        return None  # Reject off-site redirects
    return resolved


if __name__ == "__main__":
    page = '<a rel="next" href="/catalog?page=3">Next</a>'
    print("Next page:", find_next_page(page, "https://shop.example.com/catalog?page=2"))
```

#### Scenario 36: `Decimal` `ROUND_CEILING` for Billable Usage Tiers (e.g., API Compute Minutes)
Rounds fractional compute minutes *up* to the next whole billing unit (`1.01 -> 2`) using `ROUND_CEILING`.

```python
from decimal import Decimal, ROUND_CEILING


def billable_minutes(used_seconds: int) -> Decimal:
    mins = Decimal(used_seconds) / Decimal(60)
    return mins.quantize(Decimal("1"), rounding=ROUND_CEILING)


if __name__ == "__main__":
    for secs in [60, 61, 119, 120]:
        print(f"{secs:3}s -> {billable_minutes(secs)} billable min")
```

#### Scenario 37: Parsing Nested Definition Lists (`<dl><dt><dd>`) into Key-Value Specs
Extracts product technical specifications from `<dt>` / `<dd>` pairs cleanly.

```python
from bs4 import BeautifulSoup


def parse_dl_specs(html: str) -> dict[str, str]:
    soup = BeautifulSoup(html, "html.parser")
    specs: dict[str, str] = {}
    for dt in soup.select("dl dt"):
        dd = dt.find_next_sibling("dd")
        if dd is not None:
            specs[dt.get_text(" ", strip=True)] = dd.get_text(" ", strip=True)
    return specs


if __name__ == "__main__":
    dl = "<dl><dt>Weight</dt><dd>1.2 kg</dd><dt>Voltage</dt><dd>110-240V</dd></dl>"
    print("Specs:", parse_dl_specs(dl))
```

#### Scenario 38: `Decimal` `fma()` (Fused Multiply-Add) & `sqrt()` High-Precision Financial Volatility
Computes annualized portfolio volatility ($\sigma \sqrt{252}$) with 28-digit `Decimal` precision.

```python
from decimal import Decimal, localcontext


def annualized_volatility(daily_std: Decimal, trading_days: int = 252) -> Decimal:
    with localcontext() as ctx:
        ctx.prec = 28
        return (daily_std * Decimal(trading_days).sqrt()).quantize(Decimal("0.0001"))


if __name__ == "__main__":
    print("Annualized vol:", annualized_volatility(Decimal("0.0125")))
```

#### Scenario 39: Stripping HTML Comments (`bs4.Comment`) Before Text Extraction
Removes `<!-- internal debug note -->` nodes that could otherwise leak into scraped text if inspected via `.contents`.

```python
from bs4 import BeautifulSoup, Comment


def strip_comments(html: str) -> str:
    soup = BeautifulSoup(html, "html.parser")
    for comment in soup.find_all(string=lambda text: isinstance(text, Comment)):
        comment.extract()
    return soup.get_text(" ", strip=True)


if __name__ == "__main__":
    print("No comments:", strip_comments("<div>Hello<!-- secret --> World</div>"))
```

#### Scenario 40: Currency Formatting with Grouping Separators (`f"${amount:,.2f}"`)
Formats exact `Decimal` ledger totals for human-readable invoices without converting to `float`.

```python
from decimal import Decimal


def format_usd(amount: Decimal) -> str:
    q = amount.quantize(Decimal("0.01"))
    return f"-${abs(q):,.2f}" if q < 0 else f"${q:,.2f}"


if __name__ == "__main__":
    print(format_usd(Decimal("1234567.89")))
    print(format_usd(Decimal("-42.5")))
```

#### Scenario 41: Detecting Dynamic JS-Only Shells (Empty Body / `<noscript>` Warning)
Detects when an HTTP scrape hit a client-side React/Next.js SPA shell so the pipeline can route it to Playwright/headless browser instead of returning empty data.

```python
from bs4 import BeautifulSoup


def is_js_only_shell(html: str) -> bool:
    soup = BeautifulSoup(html, "html.parser")
    body = soup.body
    if not body:
        return True
    visible = body.get_text(" ", strip=True)
    return len(visible) < 40 and bool(soup.select("script[src]"))


if __name__ == "__main__":
    spa = '<html><body><div id="root"></div><script src="/bundle.js"></script></body></html>'
    print("Needs headless browser:", is_js_only_shell(spa))
```

#### Scenario 42: `Decimal` `Inexact` Signal Detection for Auditing Truncation
Uses `localcontext()` flags (`ctx.flags[Inexact]`) to detect whether an arithmetic operation lost any precision.

```python
from decimal import Decimal, Inexact, localcontext


def check_exactness(a: Decimal, b: Decimal) -> tuple[Decimal, bool]:
    with localcontext() as ctx:
        ctx.clear_flags()
        res = a / b
        was_inexact = bool(ctx.flags[Inexact])
        return res, was_inexact


if __name__ == "__main__":
    print("1 / 4 :", check_exactness(Decimal(1), Decimal(4)))
    print("1 / 3 :", check_exactness(Decimal(1), Decimal(3)))
```

#### Scenario 43: Safe HTML Sanitization Allowlist (Removing `onclick`, `<iframe>`, `<script>`)
Strips dangerous tags and `on*` event-handler attributes when ingesting untrusted HTML snippets.

```python
from bs4 import BeautifulSoup


ALLOWED_TAGS = {"p", "b", "i", "strong", "em", "ul", "li", "a"}


def sanitize_html_fragment(html: str) -> str:
    soup = BeautifulSoup(html, "html.parser")
    for tag in list(soup.find_all(True)):
        if tag.name not in ALLOWED_TAGS:
            tag.decompose()
            continue
        # Remove all event handlers (onclick, onerror, etc.)
        tag.attrs = {k: v for k, v in tag.attrs.items() if not k.lower().startswith("on") and k in {"href", "title"}}
    return str(soup)


if __name__ == "__main__":
    xss = '<p onclick="alert(1)">Safe <b>text</b><script>evil()</script></p>'
    print("Sanitized:", sanitize_html_fragment(xss))
```

#### Scenario 44: Double-Entry Ledger Balance Assertion (`sum(debits) == sum(credits)`)
Verifies zero-sum accounting invariant across multi-line `Decimal` journal entries before committing to the database.

```python
from dataclasses import dataclass
from decimal import Decimal


@dataclass(frozen=True)
class JournalLine:
    account: str
    debit: Decimal
    credit: Decimal


def validate_balanced_entry(lines: list[JournalLine]) -> None:
    total_dr = sum((l.debit for l in lines), Decimal("0.00"))
    total_cr = sum((l.credit for l in lines), Decimal("0.00"))
    if total_dr != total_cr:
        raise ValueError(f"Unbalanced journal entry: debits={total_dr} != credits={total_cr}")


if __name__ == "__main__":
    entry = [
        JournalLine("cash", Decimal("100.00"), Decimal("0.00")),
        JournalLine("revenue", Decimal("0.00"), Decimal("83.33")),
        JournalLine("tax_payable", Decimal("0.00"), Decimal("16.67")),
    ]
    validate_balanced_entry(entry)
    print("Double-entry journal balanced to the exact penny!")
```


---

### 9. Staff-Level Interview & Architecture Q&A + Scenarios (45–52)

1. **Why shouldn't you use `Decimal` for scientific computing / ML matrices, and why shouldn't you use `float` for money?**
   `float` uses hardware IEEE-754 FPU instructions (1–3 CPU cycles) and is ideal for physics, ML, and graphics where tiny relative errors ($10^{-16}$) are acceptable. `Decimal` uses software base-10 arithmetic (`libmpdec`), which is ~5–20x slower than `float` but guarantees **exact** base-10 representation for `0.10`, `0.01`, and regulatory rounding (`ROUND_HALF_EVEN`), which `float` can never represent exactly.
2. **What is the difference between `Decimal.quantize(Decimal("0.01"))` and `round(d, 2)`?**
   `Decimal.quantize()` respects the active `localcontext()` rounding mode (`ROUND_HALF_EVEN`, `ROUND_HALF_UP`, etc.) and raises `InvalidOperation` if `ctx.prec` is too small, making precision loss explicit. Always prefer `.quantize(Decimal("0.01"))` in financial code.
3. **Why does `BeautifulSoup(html, "lxml")` outperform `html.parser` and `html5lib`?**
   `lxml` delegates tokenization and tree building to compiled C `libxml2`, whereas `html.parser` and `html5lib` run in pure Python. On 1–5 MB pages, `lxml` is typically 5–15x faster.
4. **How do you prevent `BeautifulSoup` from corrupting HTML entities or non-UTF-8 pages?**
   Pass raw `resp.content` (`bytes`) rather than `resp.text` (`str`), so `UnicodeDammit` inspects `<meta charset=...>` and byte-order marks accurately.

#### Scenario 45: `Decimal` `to_eng_string()` vs `format(..., "f")` for Ledger Export
Demonstrates formatting `Decimal` without scientific notation (`1E+4` -> `10000`) when exporting CSV/SQL.

```python
from decimal import Decimal


def to_plain_str(val: Decimal) -> str:
    return format(val, "f")


if __name__ == "__main__":
    d = Decimal("1E+4")
    print("str(d):", str(d), "| plain:", to_plain_str(d))
```

#### Scenario 46: Extracting Structured Breadcrumbs (`<nav aria-label="breadcrumb">`)
Extracts hierarchical category paths from e-commerce breadcrumb navigation.

```python
from bs4 import BeautifulSoup


def extract_breadcrumbs(html: str) -> list[str]:
    soup = BeautifulSoup(html, "html.parser")
    return [el.get_text(" ", strip=True) for el in soup.select('nav[aria-label="breadcrumb"] li')]


if __name__ == "__main__":
    nav = '<nav aria-label="breadcrumb"><ol><li>Home</li><li>Electronics</li><li>Keyboards</li></ol></nav>'
    print("Breadcrumbs:", extract_breadcrumbs(nav))
```

#### Scenario 47: `Decimal` Running Balance Reconciliation Check
Verifies a sequence of deposits and withdrawals against a closing statement balance to the exact penny.

```python
from decimal import Decimal


def reconcile_statement(opening: Decimal, txns: list[Decimal], expected_closing: Decimal) -> bool:
    running = opening
    for t in txns:
        running += t
    return running == expected_closing


if __name__ == "__main__":
    ok = reconcile_statement(Decimal("100.00"), [Decimal("19.99"), Decimal("-0.10"), Decimal("0.11")], Decimal("120.00"))
    print("Statement reconciled:", ok)
```

#### Scenario 48: Extracting `data-*` JSON Attributes Embedded in HTML Components
Parses JSON payloads stored in `data-props="..."` attributes (common in server-rendered React/Vue/Shopify templates).

```python
import json
from decimal import Decimal
from bs4 import BeautifulSoup


def extract_data_props(html: str) -> dict:
    soup = BeautifulSoup(html, "html.parser")
    el = soup.select_one("[data-product]")
    if not el:
        return {}
    return json.loads(str(el["data-product"]), parse_float=Decimal)


if __name__ == "__main__":
    tag = '<div data-product=\'{"sku":"KB-1","price":149.99}\'></div>'
    print("Parsed data-product:", extract_data_props(tag))
```

#### Scenario 49: `Decimal` Tax Bracket Tiered Calculation (Progressive Rates)
Computes progressive tax across brackets using exact `Decimal` boundaries without off-by-one-cent overlaps.

```python
from decimal import Decimal, ROUND_HALF_EVEN


BRACKETS = [
    (Decimal("10000.00"), Decimal("0.10")),
    (Decimal("40000.00"), Decimal("0.20")),
    (None, Decimal("0.30")),
]


def compute_progressive_tax(income: Decimal) -> Decimal:
    remaining = income
    prev_cap = Decimal("0.00")
    tax = Decimal("0.00")
    for cap, rate in BRACKETS:
        if remaining <= 0:
            break
        slice_amt = remaining if cap is None else min(remaining, cap - prev_cap)
        tax += (slice_amt * rate).quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)
        remaining -= slice_amt
        if cap is not None:
            prev_cap = cap
    return tax


if __name__ == "__main__":
    print("Tax on $55,000:", compute_progressive_tax(Decimal("55000.00")))
```

#### Scenario 50: Handling Empty / Missing `<tbody>` in Scraped HTML Tables
Gracefully handles tables where `<tr>` rows sit directly under `<table>` without an explicit `<tbody>` wrapper.

```python
from bs4 import BeautifulSoup


def extract_all_rows(html: str) -> list[list[str]]:
    soup = BeautifulSoup(html, "html.parser")
    rows = []
    for tr in soup.select("table tr"):
        cells = [c.get_text(" ", strip=True) for c in tr.select("th, td")]
        if cells:
            rows.append(cells)
    return rows


if __name__ == "__main__":
    t = "<table><tr><th>Item</th><th>Qty</th></tr><tr><td>Widget</td><td>4</td></tr></table>"
    print("Rows:", extract_all_rows(t))
```

#### Scenario 51: `Decimal` Sub-Cent Crypto / Micro-Billing Precision (`0.00000001`)
Aggregates sub-cent API token usage charges at 8-decimal precision and quantizes only at monthly invoice generation.

```python
from decimal import Decimal, ROUND_HALF_EVEN


def aggregate_micro_usage(calls: int, price_per_call: Decimal) -> Decimal:
    raw_total = Decimal(calls) * price_per_call
    return raw_total.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)


if __name__ == "__main__":
    print("12,345 calls @ $0.00015:", aggregate_micro_usage(12345, Decimal("0.00015")))
```

#### Scenario 52: Deduplicating Scraped Records by Canonical SKU + Normalized Price
Combines `BeautifulSoup` extraction with `Decimal` normalization into a deduplicated dictionary keyed by SKU.

```python
from decimal import Decimal
from bs4 import BeautifulSoup


def dedupe_catalog(html: str) -> dict[str, Decimal]:
    soup = BeautifulSoup(html, "html.parser")
    catalog: dict[str, Decimal] = {}
    for card in soup.select(".sku-card[data-sku]"):
        sku = str(card["data-sku"]).strip()
        price_el = card.select_one(".price")
        if price_el:
            catalog[sku] = Decimal(price_el.get_text(strip=True).lstrip("$"))
    return catalog


if __name__ == "__main__":
    doc = '<div class="sku-card" data-sku="S1"><span class="price">$10.00</span></div>'
    print("Catalog:", dedupe_catalog(doc))
```


#### Scenario 53: `Decimal` Discount Waterfall (Percentage + Fixed Coupon + Tax Ordering)
Applies percentage discount, fixed dollar coupon (floored at `$0.00`), and sales tax in deterministic order with `ROUND_HALF_EVEN`.

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext


def checkout_waterfall(
    subtotal: Decimal, pct_off: Decimal, coupon_usd: Decimal, tax_rate: Decimal
) -> dict[str, Decimal]:
    cent = Decimal("0.01")
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN
        pct_disc = (subtotal * pct_off).quantize(cent)
        after_pct = subtotal - pct_disc
        taxable = max(Decimal("0.00"), after_pct - coupon_usd)
        tax = (taxable * tax_rate).quantize(cent)
        return {"subtotal": subtotal, "taxable": taxable, "tax": tax, "total": taxable + tax}


if __name__ == "__main__":
    print(checkout_waterfall(Decimal("120.00"), Decimal("0.15"), Decimal("10.00"), Decimal("0.0825")))
```

#### Scenario 54: Extracting `<select><option>` Form Choices & Default Selected Value
Scrapes dropdown options and identifies the `selected` default option cleanly.

```python
from bs4 import BeautifulSoup


def parse_select_options(html: str, select_name: str) -> tuple[list[tuple[str, str]], str | None]:
    soup = BeautifulSoup(html, "html.parser")
    sel = soup.select_one(f'select[name="{select_name}"]')
    if not sel:
        return [], None
    options: list[tuple[str, str]] = []
    default_val: str | None = None
    for opt in sel.select("option"):
        val = str(opt.get("value", opt.get_text(strip=True)))
        label = opt.get_text(" ", strip=True)
        options.append((val, label))
        if opt.has_attr("selected"):
            default_val = val
    return options, default_val


if __name__ == "__main__":
    form = '<select name="ccy"><option value="USD" selected>US Dollar</option><option value="EUR">Euro</option></select>'
    print("Dropdown:", parse_select_options(form, "ccy"))
```

#### Scenario 55: `Decimal` `samequantum()` Check for Enforcing Fixed Currency Scale
Verifies that all incoming monetary `Decimal` values already have exact 2-decimal scale (`0.01`) before ledger insertion.

```python
from decimal import Decimal


def assert_cent_scale(val: Decimal) -> Decimal:
    cent = Decimal("0.01")
    if not val.same_quantum(cent):
        raise ValueError(f"Expected 2-decimal scale, got {val!r}")
    return val


if __name__ == "__main__":
    print("Valid:", assert_cent_scale(Decimal("42.00")))
    try:
        assert_cent_scale(Decimal("42.0"))
    except ValueError as e:
        print("Rejected wrong scale:", e)
```

#### Scenario 56: Scraping `<time datetime="...">` ISO-8601 Timestamps Safely
Extracts machine-readable ISO-8601 `datetime` attributes from `<time>` elements rather than brittle human-readable relative strings (`"2 hours ago"`).

```python
from datetime import datetime
from bs4 import BeautifulSoup


def extract_iso_timestamps(html: str) -> list[datetime]:
    soup = BeautifulSoup(html, "html.parser")
    out: list[datetime] = []
    for t in soup.select("time[datetime]"):
        out.append(datetime.fromisoformat(str(t["datetime"]).replace("Z", "+00:00")))
    return out


if __name__ == "__main__":
    doc = '<article><time datetime="2026-06-15T14:30:00Z">2 hours ago</time></article>'
    print("Parsed ISO timestamps:", extract_iso_timestamps(doc))
```

#### Scenario 57: `Decimal` `fma` / Dot-Product Portfolio Valuation
Computes exact portfolio market value $\sum (\text{shares}_i \times \text{price}_i)$ across holdings without float drift.

```python
from decimal import Decimal, ROUND_HALF_EVEN, localcontext


def portfolio_nav(holdings: list[tuple[Decimal, Decimal]]) -> Decimal:
    with localcontext() as ctx:
        ctx.prec = 28
        ctx.rounding = ROUND_HALF_EVEN
        total = sum((shares * price for shares, price in holdings), Decimal("0"))
        return total.quantize(Decimal("0.01"))


if __name__ == "__main__":
    pos = [(Decimal("12.5"), Decimal("184.23")), (Decimal("3.25"), Decimal("412.10"))]
    print("Portfolio NAV: $", portfolio_nav(pos))
```


#### Scenario 58: `BeautifulSoup` `find_all(..., limit=N)` Early-Exit Optimization
Stops DOM traversal as soon as the first `N` matching elements are found, saving CPU on huge catalog pages.

```python
from bs4 import BeautifulSoup


def top_n_headlines(html: str, n: int = 3) -> list[str]:
    soup = BeautifulSoup(html, "html.parser")
    return [h.get_text(" ", strip=True) for h in soup.find_all("h2", limit=n)]


if __name__ == "__main__":
    page = "".join(f"<h2>Headline {i}</h2>" for i in range(1, 20))
    print("Top 3:", top_n_headlines(page, n=3))
```

#### Scenario 59: `Decimal` `ROUND_HALF_UP` vs `ROUND_HALF_EVEN` Retail Receipt Comparison
Compares customer-facing retail receipt tax (`ROUND_HALF_UP`) against internal GAAP accounting (`ROUND_HALF_EVEN`).

```python
from decimal import Decimal, ROUND_HALF_EVEN, ROUND_HALF_UP


def compare_receipt_tax(amount: Decimal, rate: Decimal) -> tuple[Decimal, Decimal]:
    raw_tax = amount * rate
    retail_tax = raw_tax.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    gaap_tax = raw_tax.quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)
    return retail_tax, gaap_tax


if __name__ == "__main__":
    r, g = compare_receipt_tax(Decimal("10.50"), Decimal("0.05"))  # 0.525
    print(f"Raw=0.525 -> Retail(HALF_UP)=${r}, GAAP(HALF_EVEN)=${g}")
```

#### Scenario 60: Extracting Structured `srcset` Image URLs & Selecting Highest-Resolution Asset
Parses responsive `<img srcset="... 400w, ... 1200w">` attributes to pick the highest-width product image URL.

```python
from bs4 import BeautifulSoup


def best_srcset_url(html: str) -> str | None:
    soup = BeautifulSoup(html, "html.parser")
    img = soup.select_one("img[srcset]")
    if not img:
        return None
    candidates: list[tuple[int, str]] = []
    for part in str(img["srcset"]).split(","):
        tokens = part.strip().split()
        if len(tokens) == 2 and tokens[1].endswith("w"):
            candidates.append((int(tokens[1][:-1]), tokens[0]))
    return max(candidates, default=(0, None))[1]


if __name__ == "__main__":
    tag = '<img srcset="https://cdn/img-400.jpg 400w, https://cdn/img-1200.jpg 1200w" />'
    print("Best image:", best_srcset_url(tag))
```


#### Scenario 61: `Decimal` Currency Basis-Point (`bps`) Fee Calculation (`1 bps = 0.0001`)
Computes payment-processing interchange fees expressed in basis points (`290 bps = 2.90%`) plus fixed per-transaction cents (`$0.30`).

```python
from decimal import Decimal, ROUND_HALF_EVEN


def stripe_style_fee(gross_usd: Decimal, bps: int = 290, fixed_usd: Decimal = Decimal("0.30")) -> Decimal:
    rate = Decimal(bps) / Decimal("10000")
    variable_fee = (gross_usd * rate).quantize(Decimal("0.01"), rounding=ROUND_HALF_EVEN)
    return variable_fee + fixed_usd


if __name__ == "__main__":
    print("Fee on $100.00 (290 bps + $0.30): $", stripe_style_fee(Decimal("100.00")))
```

#### Scenario 62: Detecting & Stripping Zero-Width Characters (`\u200b`, `\ufeff`) in Scraped Prices
Removes invisible zero-width spaces and BOMs that anti-scraping templates inject inside price digits (`"$19\u200b.99"`) before `Decimal(...)` parsing.

```python
from decimal import Decimal
import re


_ZERO_WIDTH_RE = re.compile(r"[\u200b\u200c\u200d\ufeff]")


def parse_anti_scrape_price(raw_text: str) -> Decimal:
    cleaned = _ZERO_WIDTH_RE.sub("", raw_text).strip().lstrip("$€£")
    return Decimal(cleaned)


if __name__ == "__main__":
    obfuscated = "$19\u200b.\ufeff99"
    print("Cleaned Decimal:", parse_anti_scrape_price(obfuscated))
```


#### Scenario 63: Extracting `aria-label` Accessibility Attributes When Visual Text Is Icon-Only
Extracts meaningful text from icon-only buttons (`<button aria-label="Add to Cart"><svg>...</svg></button>`) where `.get_text()` is empty.

```python
from bs4 import BeautifulSoup


def extract_accessible_labels(html: str) -> list[str]:
    soup = BeautifulSoup(html, "html.parser")
    return [str(btn["aria-label"]).strip() for btn in soup.select("button[aria-label]")]


if __name__ == "__main__":
    btn_html = '<button aria-label="Add to Cart"><svg></svg></button><button aria-label="Save"></button>'
    print("Accessible labels:", extract_accessible_labels(btn_html))
```
