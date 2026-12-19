| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |

# 🎭 Module 20: Browser Automation, E2E Testing & Scraping — `BeautifulSoup4`, `Selenium 4` & `Playwright`

### Detailed Plain-English Explanation

**What it is & what problem it solves:**
When you need to test a web application end-to-end or extract data from websites, a simple HTTP request only downloads the initial HTML. If the page is a modern Single-Page Application (SPA) built with React, Vue, or Angular, the real content is rendered dynamically by JavaScript inside a browser.

This module covers three tools for HTML parsing and browser automation:
- **`BeautifulSoup4`**: A fast HTML/XML parser for extracting data from static, server-rendered HTML without launching a browser.
- **`Selenium 4`**: The long-standing standard for driving real web browsers programmatically via the W3C WebDriver protocol.
- **`Playwright`**: A modern, high-speed browser automation framework (with native `asyncio` support) that controls Chromium, Firefox, and WebKit directly, featuring automatic waiting, isolated browser contexts, and network interception.

**Key Technical Terms Defined:**
- **DOM (Document Object Model):** The live tree structure of HTML elements that the browser builds in memory and updates with JavaScript.
- **Headless Browser:** A real browser (like Chrome or Firefox) running without a visible graphical window—ideal for automated tests and servers.
- **W3C WebDriver:** The standardized HTTP-based protocol used by Selenium to send commands (click, type, navigate) to a browser driver process (like `chromedriver`).
- **CDP (Chrome DevTools Protocol):** A fast, bidirectional WebSocket protocol built into Chromium browsers that Playwright uses to inspect the DOM, intercept network traffic, and execute actions with minimal latency.
- **Auto-Waiting & Locators:** *Locators* (like `get_by_role("button", name="Submit")`) describe how to find an element on the page. *Auto-waiting* means Playwright automatically waits for the element to appear, become visible, and stop moving before clicking—eliminating flaky `sleep()` calls.
- **`BrowserContext`:** A lightweight, isolated incognito-like session inside a single browser instance with its own cookies and local storage, created in milliseconds for parallel tests.
- **Network Interception (`page.route`):** Intercepting outgoing browser requests to mock API responses, block heavy images/ads, or capture background JSON XHR/Fetch calls directly.

### For Java Developers

> **For Java Developers**: Think of `BeautifulSoup4` as **Jsoup**, `Selenium 4 (Python)` as **Selenium WebDriver Java**, and `Playwright (Python)` as **Playwright Java / Selenide** — except Playwright's Python async API integrates natively with `asyncio` and `pytest`.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Browser Automation (`urllib` + `BeautifulSoup4`) & When Static Scraping Fails](#2-without-browser-automation-urllib--beautifulsoup4)
3. [`Selenium 4`: W3C WebDriver Architecture, `WebDriverWait` & BiDi/CDP](#3-selenium-4-w3c-webdriver-architecture-webdriverwait--cdpb)
4. [`Playwright` (Sync & Async): CDP WebSocket Internals, `BrowserContext` & Auto-Waiting](#4-playwright-sync--async-internals-browsercontext--auto-waiting)
5. [Playwright Network Interception (`page.route`), Asset Blocking & XHR Capture](#5-playwright-network-interception-asset-blocking--xhr-capture)
6. [Performance & Features Comparison](#6-performance--features-comparison)
7. [Final Real-Time Project: Async Playwright SPA Scraper & Network-Mocked E2E Suite](#7-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

### Library Overview & Input/Output (I/O) Signatures

| Library | Engine | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`BeautifulSoup4`** | HTML/XML parser (`lxml` / `html.parser`) | Raw HTML `str` / `bytes`, CSS selectors (`.select()`), tag filters (`.find_all()`) | `Tag` / `NavigableString` DOM tree nodes |
| **`Selenium 4`** | W3C WebDriver HTTP protocol + `chromedriver` | `WebDriver` commands (`get`, `find_element(By.CSS_SELECTOR, ...)`), `WebDriverWait` | `WebElement` (`.text`, `.click()`, `.get_attribute()`), screenshots |
| **`Playwright`** | Direct **WebSocket $\leftrightarrow$ CDP** (Chromium) / patched Firefox & WebKit | `Page`, `Locator` (`get_by_role`, `get_by_test_id`), `page.route()` | Auto-waited DOM actions, intercepted `Request`/`Response` JSON, `trace.zip` |

### Java $\leftrightarrow$ Python Browser Automation Translation Table

| Java Ecosystem | Python Ecosystem | Notes |
| :--- | :--- | :--- |
| **Jsoup** (`Jsoup.parse(html).select("div.price")`) | **`BeautifulSoup4`** (`BeautifulSoup(html, "lxml").select("div.price")`) | Static HTML only; no JS execution |
| `new ChromeDriver()` + `WebDriverWait(driver, Duration.ofSeconds(10))` | `webdriver.Chrome()` + `WebDriverWait(driver, 10)` | Selenium 4.6+ auto-downloads drivers via Selenium Manager |
| `Playwright.create()` + `browser.newContext()` | `async_playwright()` + `await browser.new_context()` | Isolated cookies/storage in <10ms |
| `page.getByRole(AriaRole.BUTTON, ...)` | `page.get_by_role("button", name="Submit")` | Resilient user-facing locators (preferred over brittle XPath!) |
| `page.route("**/api/**", route -> ...)` | `await page.route("**/api/**", handler)` | Mock backends, block images/ads, or capture XHR JSON |

---

## 2. Without Browser Automation (`urllib` + `BeautifulSoup4`)

If a website serves **server-rendered HTML** (like Wikipedia, Hacker News, or a Django template), launching a 300MB Chromium browser is massive overkill. `httpx` + `BeautifulSoup4` (with `lxml`) is 50x–100x faster.

### (a) Pure HTML Parsing Example (`html.parser` / `BeautifulSoup4`)

```python
from bs4 import BeautifulSoup

SAMPLE_STATIC_HTML = """
<html>
  <body>
    <ul id="catalog">
      <li class="product" data-sku="A100"><span class="name">Mechanical Keyboard</span><span class="price">$129.00</span></li>
      <li class="product" data-sku="B200"><span class="name">USB-C Dock</span><span class="price">$79.50</span></li>
    </ul>
  </body>
</html>
"""


def parse_static_catalog(html: str) -> list[dict]:
    soup = BeautifulSoup(html, "html.parser")  # Use "lxml" in prod for C-speed parsing
    items = []
    for li in soup.select("ul#catalog > li.product"):
        items.append(
            {
                "sku": li["data-sku"],
                "name": li.select_one("span.name").get_text(strip=True),
                "price": li.select_one("span.price").get_text(strip=True),
            }
        )
    return items


if __name__ == "__main__":
    print(parse_static_catalog(SAMPLE_STATIC_HTML))
```

### (b) Why Static HTML Parsing Fails on Modern Web Apps

1. **Client-Side JS Hydration (SPAs)**: React, Next.js, Angular, and Vue apps often return `<div id="root"></div>` in the initial HTML and populate the DOM asynchronously via `fetch()`/`XHR`. `BeautifulSoup` sees an empty `<div>`.
2. **Dynamic Interaction**: Infinite scroll, pagination buttons, shadow DOM (`#shadow-root`), and multi-step OAuth login flows require a real browser engine.
3. **Anti-Bot / TLS Fingerprinting**: Many modern sites inspect browser JS APIs, canvas/WebGL, and HTTP/2 TLS fingerprints.

---

## 3. `Selenium 4`: W3C WebDriver Architecture, `WebDriverWait` & CDP

### How Selenium 4 Works Internally

```text
Your Python Script
   |  HTTP POST /session/{id}/element (W3C WebDriver JSON over HTTP!)
   v
chromedriver.exe / geckodriver (Separate OS Process)
   |  CDP (Chrome DevTools Protocol) WebSocket
   v
Chrome Browser
```

Because **every** Selenium command (`find_element`, `.click()`, `.text`) is a separate **HTTP request/response** to `chromedriver`, Selenium has higher latency per action and is prone to **race conditions** (`StaleElementReferenceException`, `ElementClickInterceptedException`) unless you explicitly wrap interactions in `WebDriverWait`.

### Production Selenium 4 Pattern (Explicit Waits + Headless Options)

```python
from selenium import webdriver
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


def scrape_with_selenium(url: str) -> str:
    opts = Options()
    opts.add_argument("--headless=new")  # Chrome 109+ true headless mode
    opts.add_argument("--no-sandbox")
    opts.add_argument("--disable-dev-shm-usage")  # Critical in Docker (/dev/shm is 64MB!)

    # Selenium 4.6+ Selenium Manager auto-resolves chromedriver if not on PATH
    driver = webdriver.Chrome(options=opts)
    try:
        driver.get(url)
        # NEVER use time.sleep(5)! Always use explicit WebDriverWait:
        wait = WebDriverWait(driver, timeout=10.0, poll_frequency=0.25)
        heading = wait.until(EC.visibility_of_element_located((By.CSS_SELECTOR, "h1")))
        return heading.text
    finally:
        driver.quit()
```

---

## 4. `Playwright` (Sync & Async): CDP WebSocket Internals, `BrowserContext` & Auto-Waiting

### How Playwright Works Internally

```text
Your Python Process (sync_playwright or async_playwright)
   |  JSON-RPC over stdin/stdout pipe
   v
Playwright Driver (Bundled Node.js binary)
   |  Persistent Bidirectional WebSocket (CDP / Custom Protocol)
   v
Chromium / Firefox / WebKit
```

**Why Playwright is dramatically faster and less flaky than Selenium**:
1. **Single Persistent WebSocket**: No per-command HTTP overhead; browser events (console logs, network responses, DOM mutations) stream to Python in real time.
2. **`BrowserContext` Isolation**: Instead of launching 10 Chrome processes for 10 parallel tests/users, launch **1 `Browser`** and create 10 **`BrowserContext`s** (each has isolated cookies, cache, and `localStorage` in ~5ms!).
3. **Built-in Auto-Waiting**: Calling `await page.get_by_role("button", name="Checkout").click()` automatically waits until the element is **attached to DOM**, **visible**, **stable** (finished CSS animations), **unobscured** (no modal overlay), and **enabled**.
4. **User-Facing Locators**: `get_by_role()`, `get_by_label()`, `get_by_test_id()` survive CSS class refactors (`btn-primary` $\to$ `btn-v2`).

---

## 5. Playwright Network Interception (`page.route`), Asset Blocking & XHR Capture

Two superpowers of Playwright in production:
1. **3x–5x Faster Scraping via Resource Blocking**: Abort `image`, `font`, `media`, and `stylesheet` requests so the browser only executes HTML + JS!
2. **Intercepting the Underlying JSON API**: Instead of scraping rendered DOM `<div>`s, listen to the SPA's own `fetch("/api/products")` response via `page.expect_response(...)` and parse clean JSON!

```python
async def block_heavy_assets(route) -> None:
    if route.request.resource_type in {"image", "media", "font", "stylesheet"}:
        await route.abort()
    else:
        await route.continue_()
```

---

## 6. Performance & Features Comparison

| Feature / Metric | `httpx` + `BeautifulSoup4` | `Selenium 4` | `Playwright` (Sync / Async) |
| :--- | :--- | :--- | :--- |
| **Executes JavaScript (SPAs)** | No | **Yes** | **Yes** |
| **Wire Protocol** | HTTP/1.1 & HTTP/2 | W3C WebDriver (HTTP per cmd) | **Persistent WebSocket (CDP)** |
| **Auto-Waiting on Actions** | N/A | No (manual `WebDriverWait`) | **Yes (Built-in actionability checks)** |
| **Multi-Tab / Session Isolation** | Separate `Client` cookies | Separate browser windows | **`BrowserContext` (<10ms, isolated)** |
| **Native Network Mocking / Blocking** | N/A | Limited (BiDi/CDP) | **First-class (`page.route()`)** |
| **Native `asyncio` Support** | **Yes (`httpx.AsyncClient`)** | No (blocking) | **Yes (`playwright.async_api`)** |
| **Time-Travel Trace Viewer** | N/A | No | **Yes (`trace.zip` + DOM snapshots)** |
| **Speed (100 Pages)** | **~0.5s (Fastest)** | ~45–90s | **~10–25s (with asset blocking)** |

---

## 7. Final Real-Time Project: Async Playwright SPA Scraper & Network-Mocked E2E Suite

### Project Goal
Build a self-contained, runnable **Async Playwright E2E + Network-Intercepting SPA Scraper** that:
1. Launches headless Chromium via `async_playwright()` and creates an isolated `BrowserContext`.
2. Uses **`page.route("**/*", ...)`** to:
   - **Block heavy assets** (`image`, `font`, `stylesheet`) to accelerate page loads.
   - **Serve a local dynamic SPA** (`https://spa.local/dashboard`) and **mock its backend XHR API** (`https://spa.local/api/inventory`) — making the entire script 100% deterministic and runnable offline!
3. Demonstrates **Playwright Auto-Waiting** (`get_by_role`, `get_by_test_id`) on a button that appears after an async JS `fetch()` + `setTimeout`.
4. **Captures the XHR JSON payload** directly via `page.expect_response(...)` AND extracts rendered DOM rows, validating both with **Pydantic v2**.

```python
"""
Async Playwright SPA Scraper & Network-Mocked E2E Suite
Requires: pip install playwright pydantic && playwright install chromium
Run: python 20_project_playwright_spa.py
"""

import asyncio
import json
from decimal import Decimal
from playwright.async_api import Route, async_playwright
from pydantic import BaseModel, Field


# ==============================================================================
# 1. PYDANTIC SCHEMA FOR EXTRACTED DATA
# ==============================================================================
class InventoryRow(BaseModel):
    sku: str
    name: str
    price: Decimal = Field(gt=0)
    in_stock: bool


# ==============================================================================
# 2. SELF-CONTAINED DYNAMIC SPA HTML (SIMULATES REACT/NEXT.JS HYDRATION)
# ==============================================================================
SPA_HTML = """
<!doctype html>
<html>
  <head><title>Warehouse Portal</title></head>
  <body>
    <h1>Live Inventory</h1>
    <button id="load-btn" role="button">Load Inventory</button>
    <div id="status">Idle</div>
    <table id="grid" style="display:none">
      <tbody id="grid-body"></tbody>
    </table>
    <script>
      document.getElementById("load-btn").addEventListener("click", async () => {
        document.getElementById("status").textContent = "Loading...";
        const resp = await fetch("https://spa.local/api/inventory");
        const items = await resp.json();
        // Simulate 150ms client-side rendering delay
        setTimeout(() => {
          const tbody = document.getElementById("grid-body");
          tbody.innerHTML = items.map(i =>
            `<tr data-testid="row-${i.sku}">
               <td class="sku">${i.sku}</td>
               <td class="name">${i.name}</td>
               <td class="price">${i.price}</td>
               <td class="stock">${i.in_stock ? "YES" : "NO"}</td>
             </tr>`
          ).join("");
          document.getElementById("grid").style.display = "table";
          document.getElementById("status").textContent = "Loaded";
        }, 150);
      });
    </script>
  </body>
</html>
"""

MOCK_API_JSON = [
    {"sku": "SRV-01", "name": "Rack Server 2U", "price": "2499.00", "in_stock": True},
    {"sku": "NIC-10G", "name": "10GbE SFP+ Card", "price": "189.50", "in_stock": False},
]


# ==============================================================================
# 3. NETWORK INTERCEPTION ROUTER
# ==============================================================================
async def handle_route(route: Route) -> None:
    url = route.request.url
    if route.request.resource_type in {"image", "font", "stylesheet", "media"}:
        # Abort heavy assets to speed up scraping
        await route.abort()
    elif url == "https://spa.local/dashboard":
        await route.fulfill(status=200, content_type="text/html", body=SPA_HTML)
    elif url == "https://spa.local/api/inventory":
        await route.fulfill(
            status=200,
            content_type="application/json",
            body=json.dumps(MOCK_API_JSON),
        )
    else:
        await route.continue_()


# ==============================================================================
# 4. ASYNC PLAYWRIGHT SCRAPER + E2E ASSERTIONS
# ==============================================================================
async def run_playwright_pipeline() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        # Isolated BrowserContext (separate cookies/storage in <10ms)
        context = await browser.new_context(viewport={"width": 1280, "height": 720})
        page = await context.new_page()

        # Register network interceptor
        await page.route("**/*", handle_route)

        await page.goto("https://spa.local/dashboard", wait_until="domcontentloaded")

        # Capture the background XHR JSON response while clicking the button!
        async with page.expect_response("https://spa.local/api/inventory") as resp_info:
            await page.get_by_role("button", name="Load Inventory").click()

        xhr_resp = await resp_info.value
        api_payload = await xhr_resp.json()
        print("1. Intercepted XHR JSON:", api_payload)

        # Auto-wait for the dynamically rendered table row (no time.sleep needed!)
        await page.get_by_test_id("row-SRV-01").wait_for(state="visible")
        status_text = await page.locator("#status").inner_text()
        assert status_text == "Loaded"

        # Extract rendered DOM rows & validate with Pydantic v2
        dom_rows: list[InventoryRow] = []
        row_locators = page.locator("#grid-body tr")
        for idx in range(await row_locators.count()):
            row = row_locators.nth(idx)
            dom_rows.append(
                InventoryRow(
                    sku=await row.locator(".sku").inner_text(),
                    name=await row.locator(".name").inner_text(),
                    price=Decimal(await row.locator(".price").inner_text()),
                    in_stock=(await row.locator(".stock").inner_text()) == "YES",
                )
            )

        print("2. Validated DOM Records:")
        for item in dom_rows:
            print("  ", item.model_dump())

        await context.close()
        await browser.close()


if __name__ == "__main__":
    asyncio.run(run_playwright_pipeline())
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |


---

## Part II: Deep Technical Internals, Reference Tables & Production Engineering

### 5. Protocol Internals: W3C WebDriver vs Playwright CDP/BiDi

#### 5.1 W3C WebDriver HTTP JSON Wire Protocol (Selenium 4)
Selenium communicates with browser drivers (`chromedriver`, `geckodriver`) over **stateless HTTP/1.1 REST calls** (`http://localhost:9515/session/{sessionId}/...`):
1. Every command (`findElement`, `click`, `getText`) is a separate HTTP `POST`/`GET` round-trip.
2. **StaleElementReferenceException**: `findElement` returns an opaque element UUID (`element-6066-11e4-a52e-4f735466cecf`). If the SPA re-renders that DOM node before the next HTTP `click` arrives, the UUID is invalidated and Selenium throws `StaleElementReferenceException`.
3. **Polling Overhead**: `WebDriverWait` polls the driver over HTTP every `500ms` (`poll_frequency=0.5`) because HTTP cannot push DOM mutation events from the browser to Python.

#### 5.2 Playwright Bidirectional WebSocket (CDP / BiDi)
Playwright launches a Node.js driver subprocess speaking **a single persistent WebSocket** to the browser's Chrome DevTools Protocol (CDP) or WebDriver BiDi:
- **Zero Polling**: The browser pushes `DOM.documentUpdated`, `Network.requestWillBeSent`, and `Runtime.consoleAPICalled` events asynchronously over the socket.
- **Locator Re-evaluation**: A Playwright `Locator` (`page.get_by_role("button", name="Save")`) is a **lazy selector recipe**, not a cached DOM handle—it re-queries the DOM atomically inside the browser right before acting, eliminating `StaleElementReferenceException`.

#### 5.3 Playwright Isolation Hierarchy: `Browser` -> `BrowserContext` -> `Page`
- **`Browser`**: Heavyweight OS process (~100–250 MB RAM). Launch **once** per worker/test suite.
- **`BrowserContext`**: Lightweight incognito profile created in **< 10 ms** (~5 MB overhead). Has completely isolated cookies, `localStorage`, `sessionStorage`, IndexedDB, permissions, and proxy/viewport settings. Never share a `BrowserContext` across concurrent scraping jobs or tenants!
- **`Page`**: A single tab containing a tree of `Frame` objects (`page.main_frame` + `<iframe>`s).

#### 5.4 Playwright Actionability Auto-Waiting Checks
Before executing `locator.click()`, Playwright runs an in-browser `requestAnimationFrame` loop verifying **all 5 checks**:
1. **Attached**: Element exists in the DOM.
2. **Visible**: Non-empty bounding box (`width > 0 && height > 0`) and `visibility !== "hidden"`.
3. **Stable**: Bounding box is identical across **two consecutive animation frames** (waits for CSS slide-in animations to finish!).
4. **Receives Events**: Hit-test (`document.elementFromPoint(x, y)`) hits the target element or its descendant—not a loading spinner overlay or cookie banner!
5. **Enabled**: Not `disabled` and not `aria-disabled="true"`.

#### 5.5 Anti-Bot & Stealth Tradeoffs
Modern WAFs (Cloudflare, Akamai, DataDome) inspect:
- **Network Layer**: TLS JA3/JA4 fingerprint, HTTP/2 `SETTINGS` frame order (headless Chromium vs `curl` vs `requests`).
- **JS/DOM Layer**: `navigator.webdriver === true`, missing `chrome.runtime`, WebGL renderer strings (`SwiftShader`), and headless User-Agent mismatches.
- **Behavioral Layer**: Instantaneous 0ms mouse teleports, zero scroll jitter.
- **Engineering Reality**: Always prefer **official APIs, RSS/feeds, or partner webhooks** when available, respect `robots.txt` and rate limits, and use browser automation only where authorized (E2E testing, internal portals, or permitted data extraction).

#### 5.6 Selenium Grid & Playwright Trace Viewer
- **Selenium Grid 4**: Distributed architecture with **Router -> Distributor -> SessionMap -> EventBus -> Nodes** (Docker containers running Chrome/Firefox).
- **Playwright Trace Viewer**: `await context.tracing.start(screenshots=True, snapshots=True, sources=True)` records a ZIP containing DOM snapshots (not just PNGs!), network waterfall, console logs, and Python source lines—essential for debugging flaky CI failures without reproducing locally.

---

### 6. Complete API & Configuration Reference Tables

#### 6.1 Playwright `Browser`, `Context` & `Page` Configuration Reference

| API / Option | Default | Production / CI Recommendation | Purpose / Pitfall |
| :--- | :--- | :--- | :--- |
| `chromium.launch(headless=True)` | `headless=True` | `True` in CI; `args=["--disable-dev-shm-usage"]` in Docker | Docker's default 64 MB `/dev/shm` crashes Chromium on large pages without `--disable-dev-shm-usage`. |
| `browser.new_context(viewport=...)` | `1280x720` | Explicit `viewport`, `timezone_id`, `locale` | Ensures deterministic layout & date formatting across dev macOS and Linux CI. |
| `context.set_default_timeout(ms)` | `30000` (30s) | `10000` (10s) for fast failure | 30s default hides broken selectors behind slow CI timeouts. |
| `page.goto(url, wait_until=...)` | `"load"` | `"domcontentloaded"` + explicit `locator.wait_for()` | `"networkidle"` is **discouraged** for SPAs with analytics/websockets (hangs indefinitely). |
| `page.route("**/*", handler)` | Disabled | Abort `image`/`font`/`media` for scraping | Cuts bandwidth by 70–90% and speeds up page loads 3–5x. |
| `context.tracing.start(...)` | Off | `screenshots=True, snapshots=True` on retry/failure | Captures full time-travel DOM + network trace ZIP. |

#### 6.2 Playwright Locator Priority (Resilience Hierarchy)

| Priority | Locator API | Resilience | Example |
| :--- | :--- | :--- | :--- |
| 1 (Best) | `get_by_role()` | Highest (accessibility tree) | `page.get_by_role("button", name="Submit Order")` |
| 2 | `get_by_test_id()` | High (explicit contract) | `page.get_by_test_id("checkout-total")` |
| 3 | `get_by_label()` / `get_by_placeholder()` | High (form semantics) | `page.get_by_label("Email Address")` |
| 4 | `get_by_text()` | Medium (breaks on copy edits) | `page.get_by_text("Out of Stock")` |
| 5 (Last Resort) | `locator("css=...")` / `xpath=...` | Low (breaks on CSS refactors) | `page.locator("table#grid > tbody > tr")` |

#### 6.3 Selenium 4 vs Playwright Feature & Protocol Comparison

| Feature | Selenium 4 (W3C WebDriver) | Playwright (CDP / BiDi) |
| :--- | :--- | :--- |
| **Transport** | HTTP/1.1 JSON REST per command | Persistent WebSocket (multiplexed) |
| **Auto-Waiting** | Manual `WebDriverWait(driver, 10).until(EC...)` | Built-in 5-point actionability checks on every action |
| **Network Mocking** | Limited (Selenium BiDi / external proxy) | Native `page.route()`, `route_from_har()`, `expect_response()` |
| **Multi-Tab / Isolation** | Shared browser profile (slow new window) | `BrowserContext` (< 10ms incognito isolation) |
| **Shadow DOM** | Manual `element.shadow_root` traversal | Pierces open Shadow DOM automatically |
| **Legacy Browser Support** | IE11, Safari, older Edge, mobile Appium | Chromium, Firefox, WebKit (modern engines) |

---

### 7. Edge-Case Labs: Browser Automation Traps

#### Lab 7.1: `wait_until="networkidle"` Hang on SPAs
Pages with WebSockets, SSE streams, or polling analytics (`setInterval(..., 2000)`) **never** reach 500ms of zero network connections. `page.goto(url, wait_until="networkidle")` will hang until the 30s timeout! Always use `wait_until="domcontentloaded"` + `await expect(locator).to_be_visible()`.

#### Lab 7.2: Docker `/dev/shm` Crash (`TargetClosedError: Page crashed`)
Docker containers default to a 64 MB `/dev/shm` tmpfs mount. Chromium renders tabs in `/dev/shm`, crashing with `SIGBUS` on complex pages. Fix by passing `args=["--disable-dev-shm-usage"]` or `docker run --shm-size=2gb`.

#### Lab 7.3: `<iframe>` & Cross-Origin Frame Isolation
`page.locator("#submit")` **only** searches `main_frame`. Elements inside an `<iframe>` require `page.frame_locator("iframe#payment").locator("#submit")`. In Selenium, you must `driver.switch_to.frame(...)` and remember `driver.switch_to.default_content()`.

#### Lab 7.4: Strict Mode Violations in Playwright
Playwright locators run in **strict mode** by default: if `page.get_by_role("button", name="Delete").click()` matches **2** buttons, Playwright throws `Error: strict mode violation` instead of silently clicking the wrong one. Scope with `.filter(has_text=...)` or `.first` explicitly.

---

### 8. Production War Room: 6 Post-Mortem RCAs

#### RCA-1: Zombie Chromium Processes Consumed All Node RAM
- **Symptom**: Scraping workers hit 100% RAM and OOM-killed every 4 hours.
- **Root Cause**: Exceptions inside `page.goto()` skipped `await browser.close()`, leaving orphaned `chrome` child processes alive.
- **Fix**: Wrapped lifecycle in `async with async_playwright()` + `try/finally: await context.close()` and added `tini` as PID 1 in Docker to reap zombies.

#### RCA-2: `/dev/shm` Exhaustion in Kubernetes Pods
- **Symptom**: Random `TargetClosedError: Target page, context or browser has been closed` on PDF generation jobs.
- **Root Cause**: Kubernetes pod had default 64 MB `/dev/shm` while rendering 50-page HTML-to-PDF reports.
- **Fix**: Mounted an `emptyDir: { medium: Memory, sizeLimit: 1Gi }` at `/dev/shm` and added `--disable-dev-shm-usage`.

#### RCA-3: Cross-Tenant Cookie Bleed in Shared `BrowserContext`
- **Symptom**: Automated test #14 saw User #13's authenticated dashboard.
- **Root Cause**: Test runner reused a single `BrowserContext` across tests to save 50ms, leaking `localStorage` JWTs and session cookies.
- **Fix**: Created a fresh `browser.new_context()` per test/tenant (< 10ms overhead) and shared only the parent `Browser` process.

#### RCA-4: Flaky CI Clicks Intercepted by Toast Notification
- **Symptom**: `TimeoutError: locator.click: Timeout 10000ms exceeded — <div class="toast"> intercepts pointer events`.
- **Root Cause**: A fixed `time.sleep(0.5)` in an older Selenium script was migrated; the toast banner covered the Save button during fade-out.
- **Fix**: Removed `sleep()`, asserted the toast disappeared (`await toast.wait_for(state="hidden")`), and let Playwright's hit-test actionability click cleanly.

#### RCA-5: `StaleElementReferenceException` in React Virtualized Table (Selenium)
- **Symptom**: 15% of Selenium table scrapes crashed mid-loop.
- **Root Cause**: React virtual scrolling unmounted and remounted `<tr>` elements between `find_elements` and `.text`.
- **Fix**: Migrated scraper to Playwright `Locator` + `page.expect_response()` to read the underlying JSON API directly instead of scraping virtualized DOM nodes.

#### RCA-6: `networkidle` Timeout After Marketing Added Intercom Chat Widget
- **Symptom**: All E2E checkout tests suddenly timed out at 30s on `page.goto("/checkout", wait_until="networkidle")`.
- **Root Cause**: Intercom opened a persistent WebSocket + long-polling heartbeat every 400ms, preventing `networkidle` from ever firing.
- **Fix**: Switched to `wait_until="domcontentloaded"` + `await page.get_by_role("button", name="Pay Now").wait_for()`, and aborted third-party analytics domains in `page.route()`.

---

### 9. Deep-Dive Technical Scenarios (Scenarios 1–7)

#### Scenario 1: W3C WebDriver HTTP Wire Protocol vs Playwright WebSocket Event Stream
Models the architectural difference: stateless HTTP command-response polling vs multiplexed bidirectional WebSocket event streaming.

```python
from __future__ import annotations

import asyncio
import json


class WebDriverHTTPClientSim:
    """Models Selenium's stateless HTTP JSON Wire Protocol (1 RTT per call + polling)."""

    def __init__(self) -> None:
        self.http_round_trips = 0

    def find_element(self, css: str) -> str:
        self.http_round_trips += 1
        return "elem-uuid-8f3a"

    def is_displayed(self, elem_uuid: str) -> bool:
        self.http_round_trips += 1
        return self.http_round_trips >= 4  # Simulates element appearing on 3rd poll

    def wait_and_click(self, css: str) -> int:
        elem = self.find_element(css)
        while not self.is_displayed(elem):
            pass
        self.http_round_trips += 1  # POST /click
        return self.http_round_trips


class PlaywrightWebSocketSim:
    """Models Playwright's persistent WebSocket: browser pushes DOM readiness events."""

    def __init__(self) -> None:
        self.ws_frames_sent = 0
        self.events: asyncio.Queue[str] = asyncio.Queue()

    async def browser_emit_dom_ready(self) -> None:
        await asyncio.sleep(0.01)
        await self.events.put(json.dumps({"method": "DOM.nodeVisible", "selector": "#save"}))

    async def locator_click(self, selector: str) -> int:
        self.ws_frames_sent += 1  # Single click command with built-in server-side wait
        event = json.loads(await self.events.get())
        assert event["selector"] == selector
        return self.ws_frames_sent


async def demo_protocols() -> None:
    wd = WebDriverHTTPClientSim()
    http_rtts = wd.wait_and_click("#save")

    pw = PlaywrightWebSocketSim()
    await asyncio.gather(pw.browser_emit_dom_ready(), pw.locator_click("#save"))
    print(f"Scenario 1 -> WebDriver HTTP RTTs={http_rtts}, Playwright WS frames={pw.ws_frames_sent}")


if __name__ == "__main__":
    asyncio.run(demo_protocols())
```

#### Scenario 2: Playwright `BrowserContext` Cookie & `localStorage` Isolation
Demonstrates two isolated `BrowserContext` sessions against a mocked in-memory route without leaking auth cookies between tenants.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Route, async_playwright


async def demo_context_isolation() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)

        async def route_app(route: Route) -> None:
            await route.fulfill(
                status=200,
                content_type="text/html",
                body="<html><body><div id='out'></div></body></html>",
            )

        ctx_a = await browser.new_context()
        ctx_b = await browser.new_context()
        page_a = await ctx_a.new_page()
        page_b = await ctx_b.new_page()
        await page_a.route("https://app.local/*", route_app)
        await page_b.route("https://app.local/*", route_app)

        await page_a.goto("https://app.local/home")
        await page_b.goto("https://app.local/home")

        # Write tenant-A token into localStorage of ctx_a
        await page_a.evaluate("localStorage.setItem('tenant', 'ACME')")
        val_a = await page_a.evaluate("localStorage.getItem('tenant')")
        val_b = await page_b.evaluate("localStorage.getItem('tenant')")

        assert val_a == "ACME" and val_b is None
        print(f"Scenario 2 -> ctx_a={val_a!r}, ctx_b={val_b!r} (100% isolated)")

        await ctx_a.close()
        await ctx_b.close()
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_context_isolation())
```

#### Scenario 3: Actionability Auto-Waiting vs Overlapping Modal / Disabled Button
Demonstrates Playwright's hit-test and enabled checks: clicking a button that is initially `disabled` and covered by a spinner overlay until JS unlocks it after 150ms.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Route, async_playwright


HTML_ACTIONABILITY = """
<html><body>
  <div id="overlay" style="position:fixed;inset:0;background:rgba(0,0,0,0.2);">Loading...</div>
  <button id="pay" disabled onclick="document.getElementById('msg').innerText='PAID'">Pay Now</button>
  <p id="msg">IDLE</p>
  <script>
    setTimeout(() => {
      document.getElementById('overlay').remove();
      document.getElementById('pay').disabled = false;
    }, 150);
  </script>
</body></html>
"""


async def demo_actionability() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.route(
            "https://checkout.local/",
            lambda r: r.fulfill(status=200, content_type="text/html", body=HTML_ACTIONABILITY),
        )
        await page.goto("https://checkout.local/")
        # Playwright automatically waits for overlay removal AND disabled=false!
        await page.get_by_role("button", name="Pay Now").click()
        msg = await page.locator("#msg").inner_text()
        assert msg == "PAID"
        print("Scenario 3 -> Actionability auto-wait succeeded, status=", msg)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_actionability())
```

#### Scenario 4: `page.route()` Request Header Injection + Response Body Modification
Shows how to intercept an API response, inject a custom header on the outgoing request, and patch the JSON payload before the SPA renders it.

```python
from __future__ import annotations

import asyncio
import json
from playwright.async_api import Route, async_playwright


HTML_ROUTE = """
<html><body>
  <pre id="out"></pre>
  <script>
    fetch('https://api.local/profile')
      .then(r => r.json())
      .then(d => { document.getElementById('out').innerText = JSON.stringify(d); });
  </script>
</body></html>
"""


async def demo_route_modify() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        seen_headers: dict[str, str] = {}

        async def handle(route: Route) -> None:
            if route.request.url == "https://api.local/app":
                await route.fulfill(status=200, content_type="text/html", body=HTML_ROUTE)
            elif route.request.url == "https://api.local/profile":
                headers = {**route.request.headers, "x-trace-id": "trace-999"}
                seen_headers.update(headers)
                await route.fulfill(
                    status=200,
                    content_type="application/json",
                    body=json.dumps({"user": "ada", "role": "admin"}),
                )
            else:
                await route.abort()

        await page.route("**/*", handle)
        await page.goto("https://api.local/app")
        await page.locator("#out").filter(has_text="ada").wait_for()
        rendered = await page.locator("#out").inner_text()
        print("Scenario 4 -> rendered=", rendered, "trace_header=", seen_headers.get("x-trace-id"))
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_route_modify())
```

#### Scenario 5: Shadow DOM Piercing & `frame_locator` (`<iframe>`) Handling
Demonstrates Playwright's automatic open Shadow DOM piercing and isolated `iframe` targeting.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


HTML_SHADOW_IFRAME = """
<html><body>
  <div id="host"></div>
  <iframe id="card-frame" srcdoc="<button id='frame-btn' onclick='this.innerText=\"DONE\"'>Confirm</button>"></iframe>
  <script>
    const shadow = document.getElementById('host').attachShadow({mode: 'open'});
    shadow.innerHTML = '<span class="secret-badge">VERIFIED</span>';
  </script>
</body></html>
"""


async def demo_shadow_and_iframe() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(HTML_SHADOW_IFRAME)

        # Playwright pierces open Shadow DOM automatically without shadowRoot JS!
        badge = await page.locator(".secret-badge").inner_text()
        # Cross-boundary iframe interaction via frame_locator
        btn = page.frame_locator("#card-frame").locator("#frame-btn")
        await btn.click()
        btn_text = await btn.inner_text()

        print(f"Scenario 5 -> shadow={badge}, iframe_btn={btn_text}")
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_shadow_and_iframe())
```

#### Scenario 6: Playwright Trace Viewer Recording (`tracing.start` / `stop`)
Shows how to capture a full time-travel trace ZIP (DOM snapshots + screenshots + sources) into a temporary directory.

```python
from __future__ import annotations

import asyncio
import tempfile
from pathlib import Path
from playwright.async_api import async_playwright


async def demo_tracing() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        trace_path = Path(tmp) / "failure_trace.zip"
        async with async_playwright() as pw:
            browser = await pw.chromium.launch(headless=True)
            context = await browser.new_context()
            await context.tracing.start(screenshots=True, snapshots=True, sources=True)
            page = await context.new_page()
            await page.set_content("<h1>Traceable Page</h1><button>Click</button>")
            await page.get_by_role("button", name="Click").click()
            await context.tracing.stop(path=str(trace_path))
            await browser.close()

        assert trace_path.exists() and trace_path.stat().st_size > 0
        print(f"Scenario 6 -> Trace ZIP saved ({trace_path.stat().st_size} bytes)")


if __name__ == "__main__":
    asyncio.run(demo_tracing())
```

#### Scenario 7: Bounded Concurrent Scraping Worker Pool (`asyncio.Semaphore` + Per-Job `BrowserContext`)
Demonstrates how to scrape `N` pages concurrently using a single `Browser`, a `Semaphore` to cap RAM, and fresh `BrowserContext`s per job.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Browser, async_playwright


async def scrape_one(browser: Browser, sem: asyncio.Semaphore, item_id: int) -> dict[str, str]:
    async with sem:
        context = await browser.new_context()
        try:
            page = await context.new_page()
            await page.set_content(f"<article><h2>Item-{item_id}</h2></article>")
            title = await page.locator("h2").inner_text()
            return {"id": str(item_id), "title": title}
        finally:
            await context.close()


async def demo_bounded_pool() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        sem = asyncio.Semaphore(3)  # Cap concurrent tabs/contexts at 3
        results = await asyncio.gather(*(scrape_one(browser, sem, i) for i in range(6)))
        print("Scenario 7 ->", results)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_bounded_pool())
```


#### Scenario 8: Intercepting & Recording HAR-Style Network Waterfall via `page.on("request")` / `page.on("response")`
Demonstrates how to attach event listeners to capture status codes, resource types, and timing for every network call triggered by a page.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Request, Response, Route, async_playwright


async def demo_network_waterfall() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        waterfall: list[dict[str, object]] = []

        async def handle(route: Route) -> None:
            if route.request.url.endswith("/page"):
                await route.fulfill(
                    status=200,
                    content_type="text/html",
                    body="<script>fetch('https://wf.local/api/data')</script><h1>OK</h1>",
                )
            else:
                await route.fulfill(status=200, content_type="application/json", body='{"ok":true}')

        page.on("response", lambda r: waterfall.append({"url": r.url, "status": r.status}))
        await page.route("**/*", handle)
        await page.goto("https://wf.local/page")
        await page.wait_for_timeout(50)
        print("Scenario 8 (waterfall) ->", waterfall)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_network_waterfall())
```

#### Scenario 9: Persistent `storage_state` Auth Reuse Across `BrowserContext`s
Shows how to log in **once**, export cookies + `localStorage` via `context.storage_state()`, and hydrate subsequent contexts in milliseconds without repeating the login flow.

```python
from __future__ import annotations

import asyncio
import tempfile
from pathlib import Path
from playwright.async_api import Route, async_playwright


async def demo_storage_state() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        state_file = Path(tmp) / "auth_state.json"
        async with async_playwright() as pw:
            browser = await pw.chromium.launch(headless=True)

            async def route_fn(route: Route) -> None:
                await route.fulfill(status=200, content_type="text/html", body="<h1>Dashboard</h1>")

            # Context 1: Authenticate and save storage_state
            ctx1 = await browser.new_context()
            p1 = await ctx1.new_page()
            await p1.route("https://auth.local/*", route_fn)
            await p1.goto("https://auth.local/login")
            await p1.evaluate("localStorage.setItem('jwt', 'eyJhbGciOiJIUzI1NiJ9')")
            await ctx1.storage_state(path=str(state_file))
            await ctx1.close()

            # Context 2: Hydrate storage_state directly!
            ctx2 = await browser.new_context(storage_state=str(state_file))
            p2 = await ctx2.new_page()
            await p2.route("https://auth.local/*", route_fn)
            await p2.goto("https://auth.local/dashboard")
            token = await p2.evaluate("localStorage.getItem('jwt')")
            assert token == "eyJhbGciOiJIUzI1NiJ9"
            print("Scenario 9 -> Hydrated JWT in new context:", token)
            await ctx2.close()
            await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_storage_state())
```

#### Scenario 10: Handling File Downloads (`page.expect_download`) Without Fragile `sleep()`
Demonstrates deterministic download capture using `async with page.expect_download()` and saving to a controlled path.

```python
from __future__ import annotations

import asyncio
import tempfile
from pathlib import Path
from playwright.async_api import Route, async_playwright


async def demo_download() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        async with async_playwright() as pw:
            browser = await pw.chromium.launch(headless=True)
            page = await browser.new_page()

            async def handle(route: Route) -> None:
                if route.request.url.endswith("/export.csv"):
                    await route.fulfill(
                        status=200,
                        headers={"Content-Disposition": 'attachment; filename="report.csv"'},
                        content_type="text/csv",
                        body="sku,qty\nSRV-01,12\n",
                    )
                else:
                    await route.fulfill(
                        status=200,
                        content_type="text/html",
                        body='<a href="https://dl.local/export.csv" download="report.csv">Download</a>',
                    )

            await page.route("**/*", handle)
            await page.goto("https://dl.local/")
            async with page.expect_download() as dl_info:
                await page.get_by_role("link", name="Download").click()
            download = await dl_info.value
            dest = Path(tmp) / download.suggested_filename
            await download.save_as(str(dest))
            print("Scenario 10 -> Downloaded:", dest.name, dest.read_text().strip())
            await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_download())
```

#### Scenario 11: Multi-Tab / Popup Window Capture (`context.expect_page`)
Demonstrates capturing a newly opened `target="_blank"` tab deterministically using `context.expect_page()`.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Route, async_playwright


async def demo_popup_tab() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        context = await browser.new_context()
        page = await context.new_page()

        async def handle(route: Route) -> None:
            if route.request.url.endswith("/popup"):
                await route.fulfill(status=200, content_type="text/html", body="<h2>Popup Content</h2>")
            else:
                await route.fulfill(
                    status=200,
                    content_type="text/html",
                    body='<a href="https://tab.local/popup" target="_blank">Open Tab</a>',
                )

        await context.route("**/*", handle)
        await page.goto("https://tab.local/")

        async with context.expect_page() as new_page_info:
            await page.get_by_role("link", name="Open Tab").click()
        popup = await new_page_info.value
        await popup.wait_for_load_state("domcontentloaded")
        print("Scenario 11 -> Popup heading:", await popup.locator("h2").inner_text())
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_popup_tab())
```

#### Scenario 12: Infinite Scroll Pagination with Deduplication & Stability Guard
Models scraping a cursor/infinite-scroll feed safely: scrolling until `document.body.scrollHeight` stops growing and deduplicating by `data-id`.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


HTML_SCROLL = """
<html><body>
  <ul id="feed">
    <li data-id="1">Post 1</li>
    <li data-id="2">Post 2</li>
  </ul>
  <button id="more" onclick="
    const ul = document.getElementById('feed');
    if (ul.children.length < 4) {
      ul.insertAdjacentHTML('beforeend', '<li data-id=3>Post 3</li><li data-id=4>Post 4</li>');
    }
  ">Load More</button>
</body></html>
"""


async def demo_infinite_scroll() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(HTML_SCROLL)

        seen: dict[str, str] = {}
        while True:
            items = page.locator("#feed li")
            prev_count = len(seen)
            for i in range(await items.count()):
                el = items.nth(i)
                item_id = await el.get_attribute("data-id")
                if item_id and item_id not in seen:
                    seen[item_id] = await el.inner_text()
            if len(seen) == prev_count and prev_count > 0:
                break
            await page.locator("#more").click()

        print("Scenario 12 (deduped feed) ->", seen)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_infinite_scroll())
```

#### Scenario 13: Resilience — Retryable Navigation + Circuit Breaker for Flaky Targets
Wraps `page.goto()` with exponential backoff for transient `502`/`TimeoutError` while failing fast on `404` or `403`.

```python
from __future__ import annotations

import asyncio


async def resilient_fetch(attempt_fn, max_retries: int = 3) -> str:
    for attempt in range(max_retries):
        try:
            status, body = await attempt_fn()
            if status in (403, 404):
                raise PermissionError(f"Non-retryable HTTP {status}")
            if status >= 500:
                raise TimeoutError(f"Transient HTTP {status}")
            return body
        except (TimeoutError, ConnectionError) as exc:
            if attempt == max_retries - 1:
                raise
            await asyncio.sleep(0.01 * (2**attempt))
    raise RuntimeError("Unreachable")


async def demo_resilient_nav() -> None:
    calls = 0

    async def flaky_target() -> tuple[int, str]:
        nonlocal calls
        calls += 1
        return (503, "") if calls < 3 else (200, "<html>OK</html>")

    result = await resilient_fetch(flaky_target)
    print(f"Scenario 13 -> succeeded on attempt {calls}: {result}")


if __name__ == "__main__":
    asyncio.run(demo_resilient_nav())
```

#### Scenario 14: Console Error & Uncaught `pageerror` Gate in E2E CI Tests
Fails an E2E test automatically if the frontend logs any `console.error` or throws an uncaught JS `ReferenceError`/`TypeError`.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_console_gate() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        js_errors: list[str] = []

        page.on("pageerror", lambda exc: js_errors.append(f"pageerror:{exc}"))
        page.on("console", lambda msg: js_errors.append(f"console.{msg.type}:{msg.text}") if msg.type == "error" else None)

        await page.set_content("<script>console.error('Missing API key'); setTimeout(() => { nonExistentFn(); }, 10);</script>")
        await page.wait_for_timeout(50)
        print("Scenario 14 (captured frontend errors) ->", js_errors)
        assert len(js_errors) >= 1
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_console_gate())
```

#### Scenario 15: Deterministic Clock & Geolocation/Locale Emulation (`page.clock` / `new_context`)
Shows how to freeze time and set timezone/locale in a `BrowserContext` so date-formatting and countdown tests never flake across CI timezones.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_locale_tz() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        ctx = await browser.new_context(locale="de-DE", timezone_id="Europe/Berlin")
        page = await ctx.new_page()
        await page.set_content("<div id='tz'></div><script>document.getElementById('tz').innerText = Intl.DateTimeFormat().resolvedOptions().timeZone;</script>")
        tz = await page.locator("#tz").inner_text()
        assert tz == "Europe/Berlin"
        print("Scenario 15 -> Emulated timezone:", tz)
        await ctx.close()
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_locale_tz())
```

#### Scenario 16: Selenium Grid 4 Session Lifecycle & `StaleElementReferenceException` Recovery Simulator
Models Selenium Grid 4's Router -> Distributor -> Node allocation and the explicit re-query retry pattern required to survive DOM re-renders.

```python
from __future__ import annotations

from dataclasses import dataclass


class StaleElementReferenceException(Exception):
    pass


@dataclass
class SeleniumGridNode:
    node_id: str
    browser: str
    slots_free: int


def click_with_stale_retry(find_fn, click_fn, attempts: int = 3) -> str:
    for i in range(attempts):
        elem = find_fn()
        try:
            return click_fn(elem)
        except StaleElementReferenceException:
            if i == attempts - 1:
                raise
    raise RuntimeError("Unreachable")


if __name__ == "__main__":
    dom_version = 0

    def find_btn() -> tuple[str, int]:
        return ("#submit", dom_version)

    def click_btn(elem: tuple[str, int]) -> str:
        nonlocal dom_version
        if elem[1] == 0:
            dom_version = 1  # Simulate React re-rendering DOM node mid-flight!
            raise StaleElementReferenceException("Element no longer attached to DOM")
        return f"Clicked {elem[0]} at dom_v{elem[1]}"

    print("Scenario 16 ->", click_with_stale_retry(find_btn, click_btn))
```

---

### 10. Architecture & Production Diagnostic Playbook

```mermaid
 flowchart LR
    TestRunner["Pytest / Scraper Worker"] -->|"1 Persistent WebSocket (CDP/BiDi)"| Browser["Chromium Process (~150MB)"]
    Browser -->|"Context 1 (<10ms)"| P1["Page 1 (storage_state + route)"]
    Browser -->|"Context 2 (<10ms)"| P2["Page 2 (isolated cookies)"]
    P1 -->|"page.route('**/*')"| Filter["Abort images/fonts/ads"]
    P1 -->|"On Failure"| Trace["Trace Viewer ZIP (DOM + Network)"]
```

#### Production Browser Automation Checklist
1. **Container Hygiene**: Run with `--disable-dev-shm-usage` (or 1–2 GB `/dev/shm`), `tini` as PID 1 to reap zombie Chrome processes, and `try/finally: await context.close()`.
2. **Wait Discipline**: Zero `time.sleep()`. Never use `wait_until="networkidle"` on SPAs; use `domcontentloaded` + Playwright auto-waiting `Locator`s (`get_by_role`, `get_by_test_id`).
3. **Network Optimization**: Abort `image`, `font`, `stylesheet`, and third-party analytics in `page.route()` for scraping; intercept XHR JSON directly via `page.expect_response()`.
4. **CI Debugging**: Record `context.tracing.start(screenshots=True, snapshots=True, sources=True)` on retries and attach `pageerror`/`console.error` listeners.

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |


---

## Part III: Extended Production Labs, Scenarios 17–24 & Troubleshooting Matrix

### 11. Extended Technical Scenarios (Scenarios 17–24)

#### Scenario 17: Blocking Third-Party Analytics & Trackers in `page.route()` (Speed & Determinism)
Demonstrates blocking noisy third-party domains (Google Analytics, Segment, ads) so E2E tests and scrapers load 3–5x faster and never hang on external CDN timeouts.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Route, async_playwright

BLOCKED_HOSTS = ("googletagmanager.com", "doubleclick.net", "segment.io")


async def demo_block_trackers() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        aborted: list[str] = []

        async def handle(route: Route) -> None:
            url = route.request.url
            if any(host in url for host in BLOCKED_HOSTS):
                aborted.append(url)
                await route.abort("blockedbyclient")
            elif url == "https://shop.local/":
                await route.fulfill(
                    status=200,
                    content_type="text/html",
                    body="<script src='https://www.googletagmanager.com/gtag.js'></script><h1>Shop</h1>",
                )
            else:
                await route.abort()

        await page.route("**/*", handle)
        await page.goto("https://shop.local/")
        print("Scenario 17 -> title=", await page.locator("h1").inner_text(), "aborted=", aborted)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_block_trackers())
```

#### Scenario 18: Handling Native Browser `dialog` (`alert`, `confirm`, `prompt`)
Shows why Playwright auto-dismisses dialogs by default unless you register `page.on("dialog", ...)` before triggering the click.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Dialog, async_playwright


async def demo_dialog() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        seen_msg = ""

        async def on_dialog(dialog: Dialog) -> None:
            nonlocal seen_msg
            seen_msg = dialog.message
            await dialog.accept("CONFIRMED")

        page.on("dialog", on_dialog)
        await page.set_content(
            "<button onclick=\"document.title = prompt('Enter code:')\">Ask</button>"
        )
        await page.get_by_role("button", name="Ask").click()
        print("Scenario 18 -> prompt=", seen_msg, "title=", await page.title())
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_dialog())
```

#### Scenario 19: File Upload Automation (`set_input_files`) Without OS File Picker
Demonstrates uploading an in-memory CSV buffer directly into `<input type="file">` without touching native OS dialogs.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_file_upload() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(
            """
            <input id="csv" type="file" onchange="document.getElementById('fn').innerText = this.files[0].name" />
            <span id="fn"></span>
            """
        )
        await page.locator("#csv").set_input_files(
            files=[{"name": "batch.csv", "mimeType": "text/csv", "buffer": b"id,val\n1,ok\n"}]
        )
        print("Scenario 19 -> uploaded filename:", await page.locator("#fn").inner_text())
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_file_upload())
```

#### Scenario 20: Visual Regression Screenshot Diffing (`page.screenshot` + Pixel Hash)
Shows how to capture deterministic element-level screenshots (masking dynamic timestamps) for visual regression checks.

```python
from __future__ import annotations

import asyncio
import hashlib
from playwright.async_api import async_playwright


async def demo_visual_snapshot() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page(viewport={"width": 800, "height": 400})
        await page.set_content(
            "<div id='card' style='padding:16px;background:#1e293b;color:#fff'>Price: $99 <span class='ts'>12:00</span></div>"
        )
        # Mask volatile timestamp element so screenshot hash stays deterministic!
        png_bytes = await page.locator("#card").screenshot(mask=[page.locator(".ts")])
        digest = hashlib.sha256(png_bytes).hexdigest()[:16]
        print(f"Scenario 20 -> masked screenshot size={len(png_bytes)}B sha256={digest}")
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_visual_snapshot())
```

#### Scenario 21: `expect_request` + `route.fetch()` Response Patching Pattern
Demonstrates modifying a live JSON payload *in flight* (ideal for testing edge-case UI states like empty lists or 500 banners without changing backend code).

```python
from __future__ import annotations

import asyncio
import json
from playwright.async_api import Route, async_playwright


async def demo_patch_response() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()

        async def handle(route: Route) -> None:
            if route.request.url.endswith("/items"):
                # Patch server payload to simulate empty state
                await route.fulfill(status=200, content_type="application/json", body=json.dumps({"items": []}))
            else:
                await route.fulfill(
                    status=200,
                    content_type="text/html",
                    body="<div id='empty'></div><script>fetch('https://ui.local/items').then(r=>r.json()).then(d=>{if(!d.items.length)document.getElementById('empty').innerText='No items found';})</script>",
                )

        await page.route("**/*", handle)
        await page.goto("https://ui.local/")
        await page.locator("#empty").filter(has_text="No items found").wait_for()
        print("Scenario 21 ->", await page.locator("#empty").inner_text())
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_patch_response())
```

#### Scenario 22: WebSocket Frame Inspection (`page.on("websocket")`)
Shows how to observe real-time WebSocket frames (`framesent`, `framereceived`) inside Playwright for chat/ticker/streaming UIs.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import WebSocket, async_playwright


async def demo_ws_inspection() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        ws_events: list[str] = []
        page.on("websocket", lambda ws: ws_events.append(f"opened:{ws.url}"))
        await page.set_content("<script>try { new WebSocket('ws://localhost:1'); } catch(e) {}</script>")
        await page.wait_for_timeout(30)
        print("Scenario 22 -> observed ws events:", ws_events)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_ws_inspection())
```

#### Scenario 23: Strict Mode Disambiguation (`.filter(has_text=...)` & `.nth()`)
Demonstrates how Playwright's strict mode prevents clicking the wrong button when multiple matching elements exist, and how to scope cleanly.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Error as PlaywrightError, async_playwright


async def demo_strict_mode() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(
            """
            <div class="row"><span>Alpha</span><button onclick="this.innerText='Removed'">Delete</button></div>
            <div class="row"><span>Beta</span><button onclick="this.innerText='Removed'">Delete</button></div>
            """
        )
        try:
            await page.get_by_role("button", name="Delete").click()
        except PlaywrightError as exc:
            print("Scenario 23 (strict mode caught ambiguity) ->", str(exc).splitlines()[0])

        # Scope to the specific row containing "Beta"
        beta_btn = page.locator(".row").filter(has_text="Beta").get_by_role("button", name="Delete")
        await beta_btn.click()
        print("Scenario 23 (scoped click) ->", await beta_btn.inner_text())
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_strict_mode())
```

#### Scenario 24: Memory-Bounded Browser Recycling After $N$ Contexts
Models recycling the heavyweight `Browser` process every `N` jobs to prevent Chromium's V8/Skia heap from drifting over multi-day scraping runs.

```python
from __future__ import annotations


class BrowserPoolManager:
    def __init__(self, recycle_every: int = 100) -> None:
        self.recycle_every = recycle_every
        self.jobs_on_current_browser = 0
        self.browser_generation = 1

    def acquire_context_slot(self) -> int:
        if self.jobs_on_current_browser >= self.recycle_every:
            self.browser_generation += 1
            self.jobs_on_current_browser = 0
        self.jobs_on_current_browser += 1
        return self.browser_generation


if __name__ == "__main__":
    mgr = BrowserPoolManager(recycle_every=3)
    gens = [mgr.acquire_context_slot() for _ in range(7)]
    print("Scenario 24 (browser generations across 7 jobs) ->", gens)
```

---

### 12. Diagnostic & Troubleshooting Matrix (Playwright & Selenium)

| Symptom | Likely Root Cause | Fast Verification | Permanent Fix |
| :--- | :--- | :--- | :--- |
| `TargetClosedError: Page crashed` in Docker | 64 MB `/dev/shm` exhausted by Chromium | `df -h /dev/shm` | Pass `args=["--disable-dev-shm-usage"]` or mount 1–2 GB `/dev/shm` |
| `TimeoutError` on `page.goto(..., wait_until="networkidle")` | SPA has WebSockets / polling analytics | Inspect Network tab for open streams | Use `wait_until="domcontentloaded"` + `locator.wait_for()` |
| `strict mode violation: resolved to 2 elements` | Ambiguous `get_by_role` / CSS selector | Read error's matched-element list | Scope with `.filter(has_text=...)` or `get_by_test_id()` |
| `intercepts pointer events` on `.click()` | Toast, modal, or sticky header overlaps target | Open Trace Viewer screenshot at action | Wait for overlay `state="hidden"` before clicking |
| `StaleElementReferenceException` (Selenium) | React/Vue re-rendered DOM after `find_element` | Check dynamic list/table re-renders | Re-query inside retry loop or switch to Playwright `Locator` |
| Cross-test auth leakage | Shared `BrowserContext` across tests | Check `cookies` / `localStorage` isolation | Create fresh `browser.new_context()` per test/job |


---

## Part IV: Production Architecture Deep-Dives & Quick-Reference Cheat Sheets

### 13. Extended Scenarios (Scenarios 25–30): Accessibility Auditing, PDF Export, Cookie Jar Hygiene & E2E Page Objects

#### Scenario 25: Page Object Model (POM) for Maintainable E2E Test Suites
Demonstrates encapsulating Playwright `Locator`s and business actions inside a typed Page Object so selector changes only touch one class.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Page, async_playwright


class CheckoutPage:
    def __init__(self, page: Page) -> None:
        self.page = page
        self.coupon_input = page.get_by_label("Promo Code")
        self.apply_btn = page.get_by_role("button", name="Apply")
        self.total_label = page.get_by_test_id("order-total")

    async def apply_coupon(self, code: str) -> str:
        await self.coupon_input.fill(code)
        await self.apply_btn.click()
        return await self.total_label.inner_text()


async def demo_pom() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(
            """
            <label for="c">Promo Code</label><input id="c" />
            <button onclick="document.querySelector('[data-testid=order-total]').innerText='$80.00'">Apply</button>
            <span data-testid="order-total">$100.00</span>
            """
        )
        checkout = CheckoutPage(page)
        new_total = await checkout.apply_coupon("SAVE20")
        assert new_total == "$80.00"
        print("Scenario 25 (POM) -> updated total:", new_total)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_pom())
```

#### Scenario 26: Headless Chromium `page.pdf()` Deterministic Report Rendering
Shows how to render an HTML invoice into a print-ready PDF buffer in headless Chromium (`emulate_media(media="print")`).

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_pdf_generation() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content("<h1>Invoice #2026-01</h1><p>Total: $1,250.00</p>")
        await page.emulate_media(media="print")
        pdf_bytes = await page.pdf(format="A4", print_background=True)
        assert pdf_bytes.startswith(b"%PDF-")
        print(f"Scenario 26 -> Generated valid PDF ({len(pdf_bytes)} bytes)")
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_pdf_generation())
```

#### Scenario 27: Accessibility Tree & ARIA Role Verification Gate
Verifies that interactive controls expose proper accessible names and roles (`aria_snapshot` / `get_by_role`) in CI.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_a11y_check() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(
            "<nav aria-label='Main'><button>Dashboard</button><button aria-disabled='true'>Billing</button></nav>"
        )
        nav = page.get_by_role("navigation", name="Main")
        dash = nav.get_by_role("button", name="Dashboard")
        billing = nav.get_by_role("button", name="Billing")
        assert await dash.is_enabled() is True
        assert await billing.is_disabled() is True
        print("Scenario 27 -> ARIA navigation & disabled state verified.")
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_a11y_check())
```

#### Scenario 28: Cookie Injection & `httpOnly` Session Verification (`context.add_cookies`)
Demonstrates pre-seeding authenticated `httpOnly` cookies into a `BrowserContext` before navigating, bypassing login forms in scraping/E2E pipelines.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import Route, async_playwright


async def demo_cookie_injection() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        context = await browser.new_context()
        await context.add_cookies(
            [{"name": "sid", "value": "tok-xyz", "domain": "portal.local", "path": "/", "httpOnly": True}]
        )
        page = await context.new_page()
        seen_cookie = ""

        async def handle(route: Route) -> None:
            nonlocal seen_cookie
            seen_cookie = route.request.headers.get("cookie", "")
            await route.fulfill(status=200, content_type="text/html", body="<h1>Authed</h1>")

        await page.route("https://portal.local/*", handle)
        await page.goto("https://portal.local/home")
        assert "sid=tok-xyz" in seen_cookie
        print("Scenario 28 -> Server received injected httpOnly cookie:", seen_cookie)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_cookie_injection())
```

#### Scenario 29: Evaluating Safe Read-Only DOM Extraction via `page.evaluate()` (1 Round-Trip vs 100)
Shows why extracting a 500-row table in a **single** `page.evaluate()` JS call is 20x faster than looping `await row.inner_text()` 500 times over IPC/WebSocket.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_bulk_evaluate() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        rows_html = "".join(f"<tr><td>SKU-{i}</td><td>{i * 10}</td></tr>" for i in range(50))
        await page.set_content(f"<table><tbody>{rows_html}</tbody></table>")

        # Single IPC round-trip extracts all 50 rows cleanly!
        extracted = await page.evaluate(
            """() => Array.from(document.querySelectorAll('tbody tr')).map(tr => ({
                sku: tr.children[0].textContent,
                qty: Number(tr.children[1].textContent)
            }))"""
        )
        print(f"Scenario 29 -> Extracted {len(extracted)} rows in 1 round-trip, sample={extracted[:2]}")
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_bulk_evaluate())
```

#### Scenario 30: Ethical Rate-Limited Crawler Polite Scheduler (`robots.txt` + Per-Host Delay)
Models polite per-domain crawl spacing so automated scrapers never overwhelm target servers.

```python
from __future__ import annotations

import time
from urllib.parse import urlparse


class PoliteDomainScheduler:
    def __init__(self, min_delay_sec: float = 1.0) -> None:
        self.min_delay_sec = min_delay_sec
        self._last_hit: dict[str, float] = {}

    def next_wait_sec(self, url: str, now: float | None = None) -> float:
        host = urlparse(url).netloc
        t = now if now is not None else time.monotonic()
        last = self._last_hit.get(host)
        if last is None:
            self._last_hit[host] = t
            return 0.0
        wait = max(0.0, self.min_delay_sec - (t - last))
        self._last_hit[host] = t + wait
        return round(wait, 3)


if __name__ == "__main__":
    sched = PoliteDomainScheduler(min_delay_sec=2.0)
    print("Scenario 30 -> hit1:", sched.next_wait_sec("https://example.com/a", 100.0))
    print("Scenario 30 -> hit2 (0.5s later):", sched.next_wait_sec("https://example.com/b", 100.5))
```

---

### 14. Playwright & Selenium Quick-Reference Cheat Sheet

| Goal | Recommended Pattern | Anti-Pattern to Avoid |
| :--- | :--- | :--- |
| Wait for SPA render | `await page.get_by_role(...).wait_for()` | `time.sleep(5)` or `wait_until="networkidle"` |
| Scrape API-backed SPA | `page.expect_response(...)` / `page.route()` | Parsing virtualized DOM nodes |
| Extract large HTML tables | Single `page.evaluate(...)` | 1,000 sequential `await locator.inner_text()` calls |
| Isolate concurrent jobs | 1 `Browser`, fresh `browser.new_context()` per job | Sharing one `BrowserContext` across jobs |
| Debug flaky CI failures | `context.tracing.start(screenshots=True, snapshots=True)` | Guessing from text-only stack traces |
| Run Chromium in Docker | `--disable-dev-shm-usage` + `tini` PID 1 | Default 64 MB `/dev/shm` |

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |


---

## Part V: Senior Engineering Review, Performance Budgets & Advanced Scenarios

### 15. Browser Automation Performance & Memory Budgets (Reference)

| Operation | Typical Cost | Optimization Lever |
| :--- | :--- | :--- |
| `chromium.launch()` (new OS process) | ~400–800 ms, ~150 MB RAM | Launch **once** per worker; recycle every ~100 jobs |
| `browser.new_context()` (incognito profile) | ~5–10 ms, ~5 MB RAM | Always create fresh context per test/job |
| Full page load with images/fonts/ads | ~2,000–5,000 ms | Abort `image`, `font`, `media`, trackers via `page.route()` |
| `page.expect_response()` XHR JSON capture | ~1 ms parsing overhead | Prefer API JSON interception over DOM scraping |
| Bulk `page.evaluate()` table extraction | ~2–5 ms (1 IPC RTT) | Replaces 500 sequential `await locator.inner_text()` calls |

### 16. Senior Code-Review Checklist & Architecture Q&A

1. **Why does Playwright eliminate `StaleElementReferenceException`?**
   Selenium's `findElement` returns a cached DOM node UUID that breaks if React/Vue re-renders. Playwright `Locator`s are lazy selector recipes re-evaluated atomically inside the browser right before each action.
2. **What are Playwright's 5 actionability checks before `.click()`?**
   Attached in DOM, Visible (non-zero bounding box), Stable (unchanged across 2 `requestAnimationFrame` ticks), Receives Events (`elementFromPoint` hit-test not blocked by overlays), and Enabled (not `disabled` or `aria-disabled="true"`).
3. **Why is `wait_until="networkidle"` discouraged for modern SPAs?**
   Pages with WebSockets, SSE, or analytics polling never achieve 500ms of zero open connections, causing `goto()` to hang until the 30s timeout. Use `wait_until="domcontentloaded"` + explicit `locator.wait_for()`.
4. **Why do headless Chromium containers crash with `TargetClosedError: Page crashed` in Docker?**
   Docker defaults `/dev/shm` to 64 MB, which Chromium's renderer exhausts on complex pages. Fix with `args=["--disable-dev-shm-usage"]` or mounting 1–2 GB `/dev/shm`.
5. **When should you use `BrowserContext` vs launching a new `Browser`?**
   Always share 1 `Browser` process and spin up a fresh `BrowserContext` (< 10ms) per user/test/scrape job for isolated cookies, `localStorage`, and cache without paying the 500ms/150MB browser launch cost.
6. **How do you debug a flaky E2E test that only fails in headless CI?**
   Enable `await context.tracing.start(screenshots=True, snapshots=True, sources=True)` on retry/failure and inspect the resulting ZIP in Playwright Trace Viewer (`playwright show-trace trace.zip`).

### 17. Scenario 31: `expect_response` GraphQL Operation Matcher
Shows how to intercept a specific GraphQL operation (`operationName == "GetPricing"`) on a shared `/graphql` endpoint without matching unrelated queries.

```python
from __future__ import annotations

import asyncio
import json
from playwright.async_api import Response, Route, async_playwright


async def demo_graphql_matcher() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()

        async def handle(route: Route) -> None:
            if route.request.url.endswith("/graphql"):
                body = route.request.post_data_json or {}
                op = body.get("operationName")
                data = {"plan": "Pro", "usd": 49} if op == "GetPricing" else {"ok": True}
                await route.fulfill(status=200, content_type="application/json", body=json.dumps({"data": data}))
            else:
                await route.fulfill(
                    status=200,
                    content_type="text/html",
                    body="""
                    <button onclick="
                      fetch('https://gql.local/graphql', {method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({operationName:'GetUser'})});
                      fetch('https://gql.local/graphql', {method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({operationName:'GetPricing'})});
                    ">Load</button>
                    """,
                )

        await page.route("**/*", handle)
        await page.goto("https://gql.local/")

        def is_pricing(resp: Response) -> bool:
            return resp.url.endswith("/graphql") and (resp.request.post_data_json or {}).get("operationName") == "GetPricing"

        async with page.expect_response(is_pricing) as resp_info:
            await page.get_by_role("button", name="Load").click()
        payload = await (await resp_info.value).json()
        print("Scenario 31 (GraphQL GetPricing) ->", payload)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_graphql_matcher())
```

### 18. Scenario 32: Handling `target="_blank"` & `window.open()` Popups with Timeout Guard
Demonstrates safely closing unexpected popups or capturing expected ones with a bounded timeout so workers never leak zombie tabs.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_popup_cleanup() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        context = await browser.new_context()
        page = await context.new_page()
        closed_urls: list[str] = []

        # Auto-close any unexpected ad/tracker popups
        context.on("page", lambda p: asyncio.create_task(_close_if_ad(p, closed_urls)))
        await page.set_content("<script>window.open('about:blank', '_blank')</script><h1>Main</h1>")
        await page.wait_for_timeout(50)
        print("Scenario 32 -> open pages:", len(context.pages), "closed:", closed_urls)
        await browser.close()


async def _close_if_ad(popup, log: list[str]) -> None:
    log.append(popup.url)
    await popup.close()


if __name__ == "__main__":
    asyncio.run(demo_popup_cleanup())
```

### 19. Scenario 33: Deterministic Wait for CSS Animation / Stability Check
Demonstrates Playwright's 2-frame bounding-box stability check: clicking a button that slides across the viewport via CSS transition waits until motion stops.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_css_stability() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page()
        await page.set_content(
            """
            <style>#btn { position: relative; left: 0px; transition: left 120ms linear; }</style>
            <button id="btn" onclick="this.innerText='StableClick'">Slide</button>
            <script>setTimeout(() => { document.getElementById('btn').style.left = '120px'; }, 10);</script>
            """
        )
        await page.wait_for_timeout(20)
        btn = page.locator("#btn")
        await btn.click()
        print("Scenario 33 ->", await btn.inner_text())
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_css_stability())
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |


---

## Part VI: Operational CLI & Deployment Runbook (Playwright & Selenium)

| Task | Command | Production Note |
| :--- | :--- | :--- |
| Install Chromium + OS deps | `playwright install chromium --with-deps` | Installs `libnss3`, `libgbm1`, fonts in Linux CI |
| Open Trace Viewer | `playwright show-trace trace.zip` | Inspects DOM snapshots, network waterfall, console |
| Record tests interactively | `playwright codegen https://example.com` | Generates `get_by_role` / `get_by_test_id` selectors |
| Run pytest in parallel | `pytest -n auto --browser chromium` | Uses `pytest-xdist` + `pytest-playwright` |
| Docker run with safe SHM | `docker run --shm-size=2g --init my-scraper` | `--init` runs `tini` to reap zombie Chrome processes |
| Selenium Grid 4 standalone | `docker run -p 4444:4444 selenium/standalone-chrome` | Exposes W3C WebDriver + VNC live view on `:7900` |

### 20. Scenario 34: Capturing Full-Page vs Viewport-Only Screenshots & Bounding Boxes
Demonstrates inspecting an element's layout bounding box (`x`, `y`, `width`, `height`) to verify responsive layout rules without visual guesswork.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_bounding_box() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        page = await browser.new_page(viewport={"width": 1024, "height": 768})
        await page.set_content("<div id='box' style='width:200px;height:80px;margin:20px'>Card</div>")
        box = await page.locator("#box").bounding_box()
        assert box is not None and box["width"] == 200 and box["height"] == 80
        print("Scenario 34 (bounding_box) ->", box)
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_bounding_box())
```

### 21. Scenario 35: `pytest-playwright` Fixture Pattern (Session `Browser`, Function `BrowserContext`)
Models the gold-standard test fixture hierarchy: 1 `Browser` per worker process, 1 isolated `BrowserContext` per test function, and automatic trace capture on failure.

```python
from __future__ import annotations

import asyncio
from dataclasses import dataclass


@dataclass
class TestOutcome:
    test_name: str
    passed: bool
    trace_saved: bool


async def run_test_with_trace_on_fail(test_name: str, should_fail: bool) -> TestOutcome:
    tracing_active = True
    try:
        if should_fail:
            raise AssertionError("Expected $100, got $99")
        return TestOutcome(test_name, passed=True, trace_saved=False)
    except AssertionError:
        # Save trace ZIP only when test fails (keeps CI artifacts small!)
        return TestOutcome(test_name, passed=False, trace_saved=tracing_active)


if __name__ == "__main__":
    print("Scenario 35 ->", asyncio.run(run_test_with_trace_on_fail("test_checkout", should_fail=True)))
```

### 22. Scenario 36: Detecting & Handling Rate-Limit (`HTTP 429` + `Retry-After`) in Scrapers
Shows how `page.on("response")` detects `429 Too Many Requests` and respects `Retry-After` backoff headers politely.

```python
from __future__ import annotations


def parse_retry_after(headers: dict[str, str], default_sec: float = 5.0) -> float:
    raw = headers.get("retry-after") or headers.get("Retry-After")
    if raw is None:
        return default_sec
    try:
        return max(0.0, float(raw))
    except ValueError:
        return default_sec


if __name__ == "__main__":
    print("Scenario 36 ->", parse_retry_after({"Retry-After": "12"}), "sec")
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |


---

## Part VII: Edge-Case Self-Test Drills & Final Verification (Module 20)

### 23. Rapid-Fire Edge-Case Drills

1. **You call `page.goto("https://app.example.com", wait_until="networkidle")` on a React dashboard with a live WebSocket ticker. What happens?**
   `networkidle` waits for 500ms with 0 open connections, which never happens on a WebSocket/polling app—`goto()` hangs until the 30s timeout. Use `wait_until="domcontentloaded"` + `locator.wait_for()`.
2. **Your Playwright scraper works locally on macOS but crashes in Docker with `TargetClosedError: Page crashed`. Why?**
   Docker's default `/dev/shm` is 64 MB, which Chromium exhausts. Pass `args=["--disable-dev-shm-usage"]` or mount a larger `/dev/shm`.
3. **Why does `page.locator("#submit")` fail to find a button rendered inside `<iframe id="pay">`?**
   `page.locator()` only queries the main frame. Cross-frame elements require `page.frame_locator("#pay").locator("#submit")`.
4. **Why should you share 1 `Browser` and create a new `BrowserContext` per job instead of sharing 1 `BrowserContext`?**
   `BrowserContext` takes < 10ms and isolates cookies, `localStorage`, and cache completely, preventing cross-tenant/cross-test data leaks without paying the ~500ms/150MB `Browser` launch cost.
5. **What does Playwright's `strict mode violation` error mean, and why is it a feature?**
   It means your locator matched > 1 DOM element. Instead of silently clicking the first match (which hides bugs), Playwright fails loudly so you scope with `.filter(has_text=...)` or `get_by_test_id()`.

### 24. Scenario 37: Playwright Context Resource Budget & Concurrency Calculator
Estimates peak Chromium RAM usage and safe `asyncio.Semaphore` concurrency for a container with a fixed memory limit.

```python
from __future__ import annotations


def max_safe_contexts(container_ram_mb: int, base_browser_mb: int = 200, per_context_mb: int = 45) -> int:
    usable = max(0, int(container_ram_mb * 0.8) - base_browser_mb)
    return max(1, usable // per_context_mb)


if __name__ == "__main__":
    print("Scenario 37 (2 GB container) -> max concurrent BrowserContexts:", max_safe_contexts(2048))
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 19: Task Queues](19_task_queues_celery_dramatiq_rq.md) | [Module 21: Scikit-Learn & Boosting ➡️](21_scikit_learn_and_gradient_boosting.md) |
| :--- | :---: | ---: |


### 25. Scenario 38: Headless User-Agent, Viewport & Locale Fingerprinting Audit
Shows how to configure consistent, realistic `BrowserContext` metadata (`user_agent`, `viewport`, `locale`, `timezone_id`) for deterministic rendering across local dev and Linux CI.

```python
from __future__ import annotations

import asyncio
from playwright.async_api import async_playwright


async def demo_context_fingerprint() -> None:
    async with async_playwright() as pw:
        browser = await pw.chromium.launch(headless=True)
        ctx = await browser.new_context(
            viewport={"width": 1440, "height": 900},
            locale="en-US",
            timezone_id="America/New_York",
        )
        page = await ctx.new_page()
        info = await page.evaluate(
            "() => ({w: window.innerWidth, h: window.innerHeight, lang: navigator.language})"
        )
        print("Scenario 38 ->", info)
        await ctx.close()
        await browser.close()


if __name__ == "__main__":
    asyncio.run(demo_context_fingerprint())
```

### 26. Quick Pre-Deploy Checklist (Browser Automation)
- Single `Browser` per worker, fresh `BrowserContext` per job/test (`try/finally: await context.close()`).
- Docker containers launched with `--init` (`tini`) and `--disable-dev-shm-usage` (or 1–2 GB `/dev/shm`).
- Zero `time.sleep()` and zero `wait_until="networkidle"` on SPAs; use `domcontentloaded` + `Locator` auto-wait.
- `page.route()` aborts heavy/noisy assets (`image`, `font`, `media`, third-party trackers) during scraping.
- `context.tracing.start(screenshots=True, snapshots=True, sources=True)` enabled on CI retries.
