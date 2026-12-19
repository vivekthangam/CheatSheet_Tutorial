| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 35: ASGI Servers](35_asgi_servers_uvicorn_and_hypercorn.md) | [🏠 Back to Roadmap ➡️](00_README_learning_roadmap.md) |
| :--- | :---: | ---: |

# 🧠 Module 36: TensorFlow 2 & Keras + Engineering Tooling (`argparse`, `unittest`, `black`, `coverage.py`)

### Detailed Plain-English Explanation

**What they are & what problem they solve:**
Building a production machine learning project requires more than just math—you need a framework to train neural networks efficiently, plus standard engineering tools to run your script from the command line, test your code, keep formatting consistent, and verify that your tests actually exercise your code. This module pairs **TensorFlow 2 / Keras** (for deep learning) with four essential Python engineering tools (**`argparse`**, **`unittest`**, **`black`**, and **`coverage.py`**).

**Key Technical Terms Defined:**
* **TensorFlow 2 & Keras:** **TensorFlow** is an open-source deep learning engine that runs fast matrix math on CPUs, GPUs, and TPUs, and automatically computes gradients (how much each weight should change to reduce error). **Keras** is TensorFlow's high-level, user-friendly API for stacking neural network layers (`Dense`, `Conv2D`, etc.) and running training loops with minimal boilerplate.
* **Eager Execution vs. Graph Mode (`@tf.function` / XLA):** In **Eager Execution** (TensorFlow 2's default), operations run immediately line by line like normal Python, making debugging easy. In **Graph Mode** (enabled with `@tf.function`), TensorFlow traces your Python function once and compiles it into an optimized static computation graph (and optionally fuses operations via **XLA**, the Accelerated Linear Algebra compiler) so training and inference run much faster.
* **`tf.GradientTape`:** TensorFlow's automatic differentiation recorder. Any math performed inside a `with tf.GradientTape() as tape:` block is recorded so TensorFlow can automatically calculate gradients (backpropagation) for custom training loops.
* **TFLite (TensorFlow Lite):** A lightweight format (`.tflite`) and runtime for shrinking and converting trained TensorFlow models so they run fast with low memory on mobile phones, edge devices, and embedded hardware.
* **`argparse` (stdlib):** Python's built-in command-line argument parser. It lets your scripts accept flags like `--epochs 10` or `--lr 0.001`, automatically validates types, and generates `--help` documentation.
* **`unittest` (stdlib):** Python's built-in automated testing framework. You write test classes and assertions (`assertEqual`, `assertAlmostEqual`) and use `unittest.mock` to replace slow or external dependencies with fake objects during tests.
* **`black`:** An opinionated, zero-configuration code formatter. Running `black .` automatically reformats your Python files to a single consistent style so teams never argue about spacing or line breaks.
* **`coverage.py`:** A code coverage measurement tool that tracks which lines and conditional branches of your code actually ran during your test suite, highlighting untested edge cases.

### For Java Developers

> **For Java Developers**: Think of **TensorFlow 2 / Keras** as **PyTorch + DL4J / ONNX Runtime** (with **eager execution** via `tf.GradientTape` and **graph compilation** via `@tf.function` / XLA), **`argparse`** as **Picocli / Apache Commons CLI**, **`unittest`** as **JUnit 5 + Mockito**, **`black`** as **Spotless / `google-java-format`**, and **`coverage.py`** as **JaCoCo**.

---

## 📋 Table of Contents
1. [Big-Picture Java-to-Python Mental Model](#1-big-picture-java-to-python-mental-model)
2. [Without Libraries vs With TensorFlow / Tooling](#2-without-libraries-vs-with-libraries)
3. [TensorFlow 2 & Keras Deep Dive: `tf.Tensor`, `GradientTape`, Models, `tf.data`, Callbacks & TFLite](#3-tensorflow-2--keras-deep-dive)
4. [Stdlib CLI & Testing: `argparse` & `unittest` (`mock`, `subTest`)](#4-stdlib-cli--testing-argparse--unittest)
5. [Code Formatting & Coverage: `black` & `coverage.py`](#5-code-formatting--coverage-black--coveragepy)
6. [Internals & Performance Comparison](#6-internals--performance-comparison)
7. [Final Real-Time Project: TensorFlow Classifier with `argparse` CLI, `unittest` & `coverage.py` Suite](#7-final-real-time-project)

---

## 1. Big-Picture Java-to-Python Mental Model

### Library Overview & Input/Output (I/O) Signatures

| Library | Role | Core Inputs | Core Outputs |
| :--- | :--- | :--- | :--- |
| **`tensorflow` / `keras`** | Deep learning framework + high-level neural network API | `tf.Tensor` / NumPy arrays, `tf.data.Dataset`, Keras `Layer`/`Model` graphs | Trained weights, predictions, `SavedModel` directories, `.tflite` flatbuffers |
| **`argparse`** (stdlib) | Declarative CLI argument & subcommand parser | `sys.argv[1:]`, `ArgumentParser` definitions | `argparse.Namespace` with typed, validated values + auto `--help` |
| **`unittest`** (stdlib) | xUnit-style test runner + `unittest.mock` | `unittest.TestCase` subclasses, `patch` decorators | Test pass/fail report, assertion diffs |
| **`black`** | Uncompromising, deterministic Python code formatter | `.py` source files, `pyproject.toml` (`line-length`) | Reformatted `.py` files (or `--check` exit code) |
| **`coverage.py`** | Statement & branch code coverage analyzer | Python execution via `CTracer` / `sys.monitoring` | `.coverage` SQLite DB, terminal/HTML/XML JaCoCo-style reports |

### Ecosystem Translation Table (PyTorch / DL4J / Java Tooling)

| Java / PyTorch Ecosystem | Python / TensorFlow Ecosystem | Notes |
| :--- | :--- | :--- |
| `torch.Tensor` / DL4J `INDArray` | `tf.Tensor` (immutable!) | Unlike PyTorch tensors, `tf.Tensor` is **immutable**; mutable state uses `tf.Variable` |
| `loss.backward()` (PyTorch) | `with tf.GradientTape() as tape: ...` | Explicit tape records forward ops for automatic differentiation |
| `torch.utils.data.DataLoader` | `tf.data.Dataset` (`.batch().prefetch(tf.data.AUTOTUNE)`) | C++ multi-threaded input pipeline |
| `torch.jit.script` / `torch.compile` | `@tf.function(jit_compile=True)` | AutoGraph traces Python into a static XLA computation graph |
| **Picocli** (`@Command`, `@Option`) | `argparse.ArgumentParser` + `add_subparsers()` | Zero third-party dependencies |
| **JUnit 5 + Mockito** | `unittest.TestCase` + `unittest.mock.patch` | Built into stdlib |
| **Spotless / `google-java-format`** | `black .` | Zero-debate formatting |
| **JaCoCo** | `coverage run -m unittest` + `coverage report --branch` | Supports line + branch coverage |

---

## 2. Without Libraries vs With Libraries

- **Without TensorFlow/Keras**: Computing backpropagation on a 3-layer MLP with raw NumPy requires manually deriving chain-rule Jacobians for every layer, softmax cross-entropy gradients, Adam momentum/RMSProp state, and batch shuffling.
- **Without `argparse`**: Parsing `sys.argv` with `if "--epochs" in sys.argv:` breaks on `--epochs=10`, `-e 10`, missing values, and produces no `--help` usage screen.
- **Without `coverage.py`**: You have no visibility into untested `except` branches or dead code paths.

---

## 3. TensorFlow 2 & Keras Deep Dive

Install:
```bash
pip install tensorflow
```

### 3.1 `tf.Tensor`, `tf.Variable` & `tf.GradientTape`

```python
import tensorflow as tf

# tf.Tensor is immutable; tf.Variable holds mutable trainable weights
w = tf.Variable(2.0, dtype=tf.float32)
x = tf.constant(3.0, dtype=tf.float32)

with tf.GradientTape() as tape:
    y = (w * x - 10.0) ** 2  # Loss = (2*3 - 10)^2 = 16

# d(y)/d(w) = 2 * (w*x - 10) * x = 2 * (-4) * 3 = -24.0
grad_w = tape.gradient(y, w)
print("Gradient dL/dw:", float(grad_w))
```

### 3.2 Three Keras Model APIs: Sequential, Functional & Subclassing

1. **Sequential API**: Linear stack of layers (fastest to prototype).
2. **Functional API**: DAGs with multiple inputs/outputs or skip connections (ResNet-style).
3. **Model Subclassing**: Full imperative control in `call(self, inputs, training=False)` (like PyTorch `nn.Module`).

```python
import tensorflow as tf
from tensorflow import keras
from tensorflow.keras import layers

# 1. Sequential
seq_model = keras.Sequential([
    layers.Input(shape=(16,)),
    layers.Dense(64, activation="relu"),
    layers.Dropout(0.2),
    layers.Dense(3, activation="softmax"),
])

# 2. Functional (Skip connection)
inp = keras.Input(shape=(16,))
h = layers.Dense(16, activation="relu")(inp)
out = layers.Dense(3, activation="softmax")(layers.Add()([inp, h]))
func_model = keras.Model(inputs=inp, outputs=out)

# 3. Subclassing
class ResidualBlockModel(keras.Model):
    def __init__(self, num_classes: int = 3) -> None:
        super().__init__()
        self.dense1 = layers.Dense(32, activation="relu")
        self.norm = layers.BatchNormalization()
        self.head = layers.Dense(num_classes, activation="softmax")

    def call(self, inputs: tf.Tensor, training: bool = False) -> tf.Tensor:
        x = self.dense1(inputs)
        x = self.norm(x, training=training)
        return self.head(x)
```

### 3.3 High-Performance `tf.data.Dataset`, Callbacks & `SavedModel` / `TFLite`

```python
import numpy as np
import tensorflow as tf
from tensorflow import keras

# Build high-throughput input pipeline
X = np.random.randn(2000, 16).astype("float32")
y = np.random.randint(0, 3, size=(2000,))

ds = (
    tf.data.Dataset.from_tensor_slices((X, y))
    .cache()
    .shuffle(buffer_size=1024)
    .batch(64)
    .prefetch(tf.data.AUTOTUNE)  # Overlaps CPU preprocessing with GPU/CPU training
)

callbacks = [
    keras.callbacks.EarlyStopping(monitor="loss", patience=3, restore_best_weights=True),
    keras.callbacks.ModelCheckpoint("best_model.keras", save_best_only=True, monitor="loss"),
]

# Export to SavedModel (for TF Serving) and quantized TFLite (for Edge/Mobile)
# model.export("saved_model_dir")
# converter = tf.lite.TFLiteConverter.from_saved_model("saved_model_dir")
# converter.optimizations = [tf.lite.Optimize.DEFAULT]
# tflite_bytes = converter.convert()
```

---

## 4. Stdlib CLI & Testing: `argparse` & `unittest`

### 4.1 `argparse` (Subparsers, Types & Mutually Exclusive Groups)

```python
import argparse
from pathlib import Path


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="mlctl",
        description="Train and evaluate TensorFlow models.",
    )
    subparsers = parser.add_subparsers(dest="command", required=True)

    train_p = subparsers.add_parser("train", help="Train a classifier")
    train_p.add_argument("--epochs", type=int, default=10, help="Training epochs")
    train_p.add_argument("--lr", type=float, default=1e-3, help="Learning rate")
    train_p.add_argument("--output-dir", type=Path, default=Path("artifacts"))

    mode_group = train_p.add_mutually_exclusive_group()
    mode_group.add_argument("--cpu-only", action="store_true", help="Disable GPU")
    mode_group.add_argument("--mixed-precision", action="store_true", help="Enable FP16")

    return parser
```

### 4.2 `unittest` (`TestCase`, `subTest`, `unittest.mock.patch`)

```python
import unittest
from unittest.mock import patch


def fetch_threshold_from_env() -> float:
    import os
    return float(os.environ.get("MODEL_THRESHOLD", "0.5"))


class TestThreshold(unittest.TestCase):
    def test_environment_override(self) -> None:
        cases = [("0.75", 0.75), ("0.9", 0.9)]
        for raw, expected in cases:
            with self.subTest(raw=raw):
                with patch.dict("os.environ", {"MODEL_THRESHOLD": raw}):
                    self.assertAlmostEqual(fetch_threshold_from_env(), expected)
```

---

## 5. Code Formatting & Coverage: `black` & `coverage.py`

Install:
```bash
pip install black coverage
```

### `black` Configuration (`pyproject.toml`)
`black` parses your code into an AST, reformats it deterministically, and **verifies AST equivalence** before writing.
```toml
[tool.black]
line-length = 100
target-version = ["py311", "py312"]
```
CI check (fails build if unformatted):
```bash
black --check --diff .
```

### `coverage.py` Internals & Workflow
- Uses a C extension (`CTracer`) or Python 3.12+ **PEP 669 `sys.monitoring`** (low overhead) to record executed lines and branches.
```bash
# Run unittest with branch coverage enabled
coverage run --branch -m unittest discover -s tests

# Print terminal summary and fail if coverage < 85%
coverage report -m --fail-under=85

# Generate HTML & Cobertura XML (for GitHub/GitLab/Jenkins)
coverage html
coverage xml
```

---

## 6. Internals & Performance Comparison

- **Eager vs `@tf.function` Graph**: Eager mode dispatches every op through Python (~20–50 µs overhead per op). `@tf.function` traces Python once via **AutoGraph** into a C++ `tf.Graph` and optionally compiles fused kernels via **XLA** (`jit_compile=True`), giving **5x–20x speedup** on tight training loops.
- **`coverage.py` Overhead**: Pure-Python `sys.settrace` slows execution by ~3x–5x; `coverage.py`'s CTracer reduces this to ~1.3x–1.8x, and PEP 669 `sys.monitoring` (Python 3.12+) brings it down to ~1.05x–1.2x.

---

## 7. Final Real-Time Project

### TensorFlow Tabular Classifier with `argparse` CLI, `unittest` & `coverage.py` Suite

Save the main module as `tf_cli_classifier.py` and the test suite as `test_tf_cli_classifier.py`.

Run:
```bash
pip install tensorflow black coverage
python tf_cli_classifier.py train --epochs 5 --batch-size 32 --export-dir ./model_out
coverage run --branch -m unittest test_tf_cli_classifier.py
coverage report -m
```

```python
"""tf_cli_classifier.py — TensorFlow 2 Tabular Classifier with argparse CLI & TFLite Export."""

from __future__ import annotations

import argparse
from dataclasses import dataclass
from pathlib import Path
import numpy as np
import tensorflow as tf
from tensorflow import keras
from tensorflow.keras import layers


@dataclass(frozen=True)
class TrainConfig:
    epochs: int
    batch_size: int
    learning_rate: float
    export_dir: Path
    seed: int = 42


def generate_synthetic_tabular_data(
    num_samples: int = 1200,
    num_features: int = 10,
    seed: int = 42,
) -> tuple[np.ndarray, np.ndarray]:
    """Generates a reproducible 3-class tabular dataset."""
    rng = np.random.default_rng(seed)
    X = rng.normal(size=(num_samples, num_features)).astype("float32")
    logits = X[:, 0] * 1.5 - X[:, 1] * 1.2 + X[:, 2] * 0.8
    y = np.digitize(logits, bins=[-0.6, 0.6]).astype("int32")
    return X, y


def build_classifier(num_features: int = 10, num_classes: int = 3, lr: float = 1e-3) -> keras.Model:
    """Builds and compiles a Keras MLP classifier."""
    model = keras.Sequential([
        layers.Input(shape=(num_features,)),
        layers.Dense(32, activation="relu"),
        layers.Dense(16, activation="relu"),
        layers.Dense(num_classes, activation="softmax"),
    ])
    model.compile(
        optimizer=keras.optimizers.Adam(learning_rate=lr),
        loss="sparse_categorical_crossentropy",
        metrics=["accuracy"],
    )
    return model


def train_and_export(cfg: TrainConfig) -> dict[str, float]:
    """Trains the model, exports SavedModel + quantized TFLite, and returns final metrics."""
    tf.keras.utils.set_random_seed(cfg.seed)
    X, y = generate_synthetic_tabular_data(seed=cfg.seed)
    split = int(0.8 * len(X))

    train_ds = (
        tf.data.Dataset.from_tensor_slices((X[:split], y[:split]))
        .shuffle(512)
        .batch(cfg.batch_size)
        .prefetch(tf.data.AUTOTUNE)
    )
    val_ds = tf.data.Dataset.from_tensor_slices((X[split:], y[split:])).batch(cfg.batch_size)

    model = build_classifier(num_features=X.shape[1], lr=cfg.learning_rate)
    history = model.fit(
        train_ds,
        validation_data=val_ds,
        epochs=cfg.epochs,
        callbacks=[keras.callbacks.EarlyStopping(monitor="val_loss", patience=2)],
        verbose=0,
    )

    cfg.export_dir.mkdir(parents=True, exist_ok=True)
    saved_model_path = cfg.export_dir / "saved_model"
    model.export(str(saved_model_path))

    # Convert to TFLite for lightweight inference
    converter = tf.lite.TFLiteConverter.from_saved_model(str(saved_model_path))
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    tflite_model = converter.convert()
    (cfg.export_dir / "model.tflite").write_bytes(tflite_model)

    return {
        "final_loss": float(history.history["loss"][-1]),
        "final_val_accuracy": float(history.history["val_accuracy"][-1]),
        "tflite_bytes": float(len(tflite_model)),
    }


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="TensorFlow Tabular Classifier CLI")
    sub = parser.add_subparsers(dest="command", required=True)

    train_p = sub.add_parser("train", help="Train and export model")
    train_p.add_argument("--epochs", type=int, default=5)
    train_p.add_argument("--batch-size", type=int, default=32)
    train_p.add_argument("--lr", type=float, default=1e-3)
    train_p.add_argument("--export-dir", type=Path, default=Path("model_out"))
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    if args.command == "train":
        cfg = TrainConfig(
            epochs=args.epochs,
            batch_size=args.batch_size,
            learning_rate=args.lr,
            export_dir=args.export_dir,
        )
        metrics = train_and_export(cfg)
        print(f"Training complete: {metrics}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
```

Companion `unittest` suite (`test_tf_cli_classifier.py`):

```python
"""test_tf_cli_classifier.py — Unit & Integration Tests for tf_cli_classifier."""

import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import tf_cli_classifier as clf


class TestClassifierCLI(unittest.TestCase):
    def test_parse_args_train(self) -> None:
        ns = clf.parse_args(["train", "--epochs", "3", "--batch-size", "16", "--lr", "0.01"])
        self.assertEqual(ns.command, "train")
        self.assertEqual(ns.epochs, 3)
        self.assertEqual(ns.batch_size, 16)
        self.assertAlmostEqual(ns.lr, 0.01)

    def test_synthetic_data_shapes(self) -> None:
        X, y = clf.generate_synthetic_tabular_data(num_samples=100, num_features=10)
        self.assertEqual(X.shape, (100, 10))
        self.assertEqual(y.shape, (100,))
        self.assertTrue(set(y.tolist()).issubset({0, 1, 2}))

    def test_train_and_export_end_to_end(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            export_dir = Path(tmp) / "out"
            cfg = clf.TrainConfig(epochs=2, batch_size=32, learning_rate=1e-3, export_dir=export_dir)
            metrics = clf.train_and_export(cfg)
            self.assertGreater(metrics["tflite_bytes"], 0)
            self.assertTrue((export_dir / "model.tflite").exists())
            self.assertTrue((export_dir / "saved_model" / "saved_model.pb").exists())

    def test_main_dispatch_mocked(self) -> None:
        with patch.object(clf, "train_and_export", return_value={"final_loss": 0.1}) as mock_train:
            exit_code = clf.main(["train", "--epochs", "1"])
            self.assertEqual(exit_code, 0)
            mock_train.assert_called_once()
```


---

## Deep Technical Internals: TF2 Graph Tracing, `tf.data`, `SavedModel`/TFLite & Python Tooling

### 1. Eager `EagerTensor` vs `@tf.function` AutoGraph & XLA Fusion

TensorFlow 2 executes imperatively by default (`EagerTensor`), dispatching each op immediately to C++/CUDA. While great for debugging, Python dispatch overhead (~10–50 µs per op) bottlenecks tight training loops.

```mermaid
 flowchart LR
    classDef py fill:#1e293b,stroke:#6366f1,stroke-width:2px,color:#f8fafc
    classDef graph fill:#0f172a,stroke:#f59e0b,stroke-width:2px,color:#fef3c7
    classDef gpu fill:#0f172a,stroke:#10b981,stroke-width:2px,color:#ecfdf5

    PY["Python def step(x, y)"]:::py -->|"1. AutoGraph (gast AST rewrite: if/for/while -> tf.cond / tf.while_loop)"| AST["Transformed Python AST"]:::graph
    AST -->|"2. Symbolic Tracing (once per unique dtype, shape, Python-arg signature)"| FG["FuncGraph -> ConcreteFunction (cached in FunctionCache)"]:::graph
    FG -->|"3. Grappler + XLA (jit_compile=True)"| XLA["Fused CUDA/CPU Kernel (eliminates intermediate HBM/VRAM round-trips)"]:::gpu
```

- **Polymorphic Retracing Trap**: If you pass a Python `int` (`step(x, 1)`, `step(x, 2)`) or varying tensor shapes without `input_signature`, TF treats each distinct Python value as a new trace key—rebuilding the entire `FuncGraph` and leaking memory on every call!
- **XLA (`jit_compile=True`)**: Fuses elementwise ops (e.g., `LayerNorm -> GELU -> Add`) into a **single** GPU kernel, keeping intermediate values in GPU registers/shared memory instead of writing to global VRAM.

---

### 2. `tf.GradientTape` Internals & the `persistent=True` Memory Trap

`tf.GradientTape` records forward-pass operations on watched `tf.Variable`s (and explicitly `tape.watch(tensor)` tensors) into a lightweight tape structure:
- **Default (`persistent=False`)**: The tape is **freed immediately** as soon as `tape.gradient(...)` returns. Calling `tape.gradient()` twice raises `RuntimeError`.
- **`persistent=True`**: Keeps all intermediate activation tensors alive in GPU VRAM until the `tape` object is garbage-collected (`del tape`). Forgetting `del tape` inside a loop or keeping a reference causes rapid GPU OOM.
- **`tape.stop_recording()`**: Temporarily pauses recording inside the `with tf.GradientTape()` block (e.g., for metric logging or target-network updates in RL) to save memory.

---

### 3. `tf.data.Dataset` CPU/GPU Pipeline Overlap

Without `prefetch(tf.data.AUTOTUNE)`, the CPU prepares Batch $N$ while the GPU sits **idle**, then the GPU trains on Batch $N$ while the CPU sits **idle**:

```text
Naive (Serial):     [CPU Prep B1][GPU Train B1][CPU Prep B2][GPU Train B2]
AUTOTUNE Overlap:   [CPU Prep B1][CPU Prep B2][CPU Prep B3]
                                 [GPU Train B1][GPU Train B2][GPU Train B3]
```

Key ordering rules:
1. **`cache()` BEFORE `shuffle()`**: Caching *after* `shuffle()` freezes the epoch 1 order forever!
2. **`interleave(..., num_parallel_calls=tf.data.AUTOTUNE)`**: Overlaps disk/GCS reads across multiple TFRecord/Parquet shards.
3. **`map(..., num_parallel_calls=tf.data.AUTOTUNE, deterministic=False)`**: Parallelizes preprocessing across CPU cores and avoids head-of-line blocking when one sample takes longer to decode.

---

### 4. `SavedModel` Protobuf vs `TFLite` FlatBuffer & INT8 Quantization

| Format | Serialization | Runtime Footprint | Typical Use Case |
| :--- | :--- | :--- | :--- |
| **`SavedModel`** | `saved_model.pb` (Protobuf) + `variables/` checkpoint | ~200 MB – 2 GB (full TF C++ runtime) | Server-side TF Serving, Vertex AI, retraining |
| **`TFLite` (FP32)** | `.tflite` (**FlatBuffer**, zero-copy `mmap`) | ~1–5 MB runtime | Mobile, edge, embedded Linux |
| **`TFLite` (INT8 PTQ)** | Full-integer weights & activations (`scale`, `zero_point`) | **4× smaller** model, **2×–4× faster** on ARM/EdgeTPU | Microcontrollers, on-device vision/audio |

---

### 5. Stdlib & Quality Tooling Internals (`argparse`, `unittest`, `black`, `coverage.py`)

| Tool | Core Mechanism | Critical Production Detail |
| :--- | :--- | :--- |
| **`argparse`** | Recursive `ArgumentParser` + `subparsers` + `Action` subclasses | Avoid `argparse.FileType('w')`: it opens/truncates files *during parsing* and never closes them cleanly if validation fails later! Use `type=Path` + explicit `with open(...)`. |
| **`unittest`** | `TestLoader` -> `TestSuite` -> `TextTestRunner` | Use `self.addCleanup(...)` instead of `tearDown()` for per-resource cleanup (runs LIFO even if `setUp()` raises halfway); use `self.subTest()` for parameterized loops. |
| **`black`** | `blib2to3` CST parser + deterministic line-breaker (88 chars) + `assert_equivalent` AST check | Trailing comma inside a multi-line signature/list (`[a, b,]`) forces Black's "magic trailing comma" multi-line expansion. |
| **`coverage.py`** | `sys.settrace()` (<=3.11) or `sys.monitoring` (3.12+ PEP 669) | `sys.monitoring` cuts coverage overhead from ~2×–3× down to ~1.05×–1.2×. Branch coverage (`--cov-branch`) instruments bytecode jump arcs, catching untested `else` paths. |

---

### 6. Complete API & Configuration Reference Tables

#### TensorFlow / Keras Performance & Export Knobs
| API / Flag | Purpose | Production Setting |
| :--- | :--- | :--- |
| `@tf.function(input_signature=...)` | Locks tensor shapes/dtypes to prevent retracing | Specify `[tf.TensorSpec([None, D], tf.float32)]` for variable batch sizes |
| `@tf.function(jit_compile=True)` | Enables XLA kernel fusion | Use on compute-dense custom training steps & losses |
| `tf.data.Options().experimental_deterministic = False` | Allows out-of-order `map`/`interleave` | Faster throughput when strict sample order isn't required |
| `tf.lite.Optimize.DEFAULT` | Enables post-training quantization | Combine with `representative_dataset` + `TFLITE_BUILTINS_INT8` |

#### `coverage.py` & `black` Configuration (`pyproject.toml`)
| Setting | Tool | Effect |
| :--- | :--- | :--- |
| `[tool.black] line-length = 88` | `black` | Balances 2-pane side-by-side diffs with readable vertical density |
| `[tool.coverage.run] branch = true` | `coverage.py` | Tracks bytecode jump arcs (both `True` and `False` branches) |
| `[tool.coverage.run] concurrency = ["thread", "multiprocessing"]` | `coverage.py` | Captures coverage inside worker threads/subprocesses |
| `[tool.coverage.report] fail_under = 85` | `coverage.py` | Fails CI build if total coverage drops below 85% |

---

## Production War Room RCAs (Real-World Incidents)

### RCA 1: `@tf.function` Retracing Storm OOMKilled Training Job After 400 Steps
- **Symptom**: A custom TF2 training script slowed from 120 steps/s to 2 steps/s and crashed with `OOM` after 400 iterations.
- **Root Cause**: The training loop called `@tf.function def train_step(x, y, step_num)` passing a Python `int` (`step_num=epoch * 1000 + i`). TensorFlow traced and cached a brand-new `FuncGraph` on *every single step*.
- **Fix**: Wrapped scalar step counters in `tf.constant(step_num, dtype=tf.int64)` (or `tf.Variable`) and locked `input_signature` on `@tf.function`.
- **Verification**: `train_step.experimental_get_tracing_count()` stayed at `1` across 10,000 steps; memory remained flat.

### RCA 2: GPU Utilization Stuck at 12% Due to `tf.data` Pipeline Misordering
- **Symptom**: An A100 GPU sat idle 88% of the time during image classification training.
- **Root Cause**: The pipeline called `.map(augment).batch(64)` **without** `num_parallel_calls=AUTOTUNE` or `.prefetch(AUTOTUNE)`, and placed `.cache()` *after* `.shuffle()`, causing disk re-reads and serial CPU/GPU execution.
- **Fix**: Reordered to `.cache() -> .shuffle(10_000) -> .map(augment, num_parallel_calls=AUTOTUNE) -> .batch(64) -> .prefetch(AUTOTUNE)`.
- **Verification**: GPU utilization jumped from 12% to **94%**, cutting epoch time from 18 min to 2.3 min.

### RCA 3: `tf.GradientTape(persistent=True)` VRAM Leak in GAN / Multi-Loss Training
- **Symptom**: VRAM usage grew by +180 MB per epoch until `CUDA_ERROR_OUT_OF_MEMORY` on epoch 14.
- **Root Cause**: A GAN training step used `with tf.GradientTape(persistent=True) as tape:` to compute generator and discriminator gradients, then stored `tape` indirectly via a closure/callback without calling `del tape`.
- **Fix**: Explicitly called `del tape` immediately after extracting both gradients (or used two separate non-persistent tapes).
- **Verification**: Peak VRAM stayed constant at 4.1 GB across 100 epochs.

### RCA 4: `argparse.FileType('w')` Truncated Production Output File on Invalid Flag
- **Symptom**: Running `cli.py --output prod.json --invalid-flag` wiped `prod.json` to 0 bytes before exiting with code 2!
- **Root Cause**: `argparse.FileType('w')` opens and truncates `--output` *immediately* while parsing arguments, before other required flags or subcommands are validated.
- **Fix**: Replaced `type=argparse.FileType("w")` with `type=Path` and opened the file inside `main()` only after all arguments and preconditions were validated.
- **Verification**: Invalid CLI invocations left existing files untouched.

### RCA 5: `unittest.mock.patch` Failed to Intercept Imported Function
- **Symptom**: `@patch("my_module.requests.get")` or `@patch("other_mod.fetch_data")` still hit the real network in unit tests!
- **Root Cause**: `service.py` used `from other_mod import fetch_data`. Patching `other_mod.fetch_data` did not update the local binding `service.fetch_data`!
- **Fix**: Applied the golden rule of `mock.patch`: **patch where the object is looked up (`service.fetch_data`), not where it is defined (`other_mod.fetch_data`)**.
- **Verification**: Tests ran offline in 12 ms with zero real HTTP calls.

### RCA 6: `coverage.py` Missed Untested Error-Handling `else:` Branch (`100%` Line Coverage Illusion)
- **Symptom**: A module reported 100% line coverage in CI, yet crashed in production when an `if cond:` check evaluated to `False` and skipped initializing a variable.
- **Root Cause**: Line coverage only checks whether each line executed at least once—an `if cond:` without an `else:` shows 100% line coverage even if `cond` was *never* `False`.
- **Fix**: Enabled `branch = true` in `[tool.coverage.run]` (`pytest --cov --cov-branch`) and added a test covering the `False` branch.
- **Verification**: Missing branch was flagged immediately by `coverage report --show-missing` (`12->15`).


---

## 18 Technical Deep-Dive Scenarios (Runnable Reference Code)

### Scenario 1: `@tf.function` AutoGraph Tracing Count & `input_signature` Guard

```python
import tensorflow as tf


@tf.function(input_signature=[tf.TensorSpec(shape=[None, 4], dtype=tf.float32)])
def guarded_linear(x: tf.Tensor) -> tf.Tensor:
    # AutoGraph converts Python `if` on Tensor to tf.cond()
    if tf.reduce_mean(x) > 0.0:
        return x * 2.0
    return x * 0.5


if __name__ == "__main__":
    # Different batch sizes (2 and 8) reuse the SAME ConcreteFunction (shape=[None, 4])
    _ = guarded_linear(tf.ones((2, 4)))
    _ = guarded_linear(tf.ones((8, 4)))
    print("Tracing count (expected 1):", guarded_linear.experimental_get_tracing_count())
```

---

### Scenario 2: XLA JIT Compilation (`jit_compile=True`) & AutoGraph Inspection

Inspect the AutoGraph-generated Python code (`tf.autograph.to_code`) and fuse elementwise ops with XLA.

```python
import tensorflow as tf


@tf.function(jit_compile=True)
def fused_gelu_residual(x: tf.Tensor, residual: tf.Tensor) -> tf.Tensor:
    # XLA fuses erf + mul + add into a single kernel, avoiding intermediate VRAM writes
    cdf = 0.5 * (1.0 + tf.math.erf(x / tf.sqrt(2.0)))
    return (x * cdf) + residual


if __name__ == "__main__":
    a = tf.random.normal((64, 128))
    b = tf.random.normal((64, 128))
    out = fused_gelu_residual(a, b)
    print("XLA fused output shape:", out.shape)
```

---

### Scenario 3: `tf.GradientTape` Higher-Order Gradients & `stop_recording()`

```python
import tensorflow as tf


def demo_gradient_tape_patterns() -> None:
    x = tf.Variable(3.0)

    # Second-order derivative (d^2/dx^2 of x^3 = 6x = 18.0)
    with tf.GradientTape() as outer:
        with tf.GradientTape() as inner:
            y = x ** 3
        dy_dx = inner.gradient(y, x)  # 3x^2 = 27.0
        with outer.stop_recording():
            # Operations here are NOT recorded on `outer` tape (saves memory)
            _ = tf.print("First derivative:", dy_dx)
    d2y_dx2 = outer.gradient(dy_dx, x)
    print("Second derivative:", float(d2y_dx2))


if __name__ == "__main__":
    demo_gradient_tape_patterns()
```

---

### Scenario 4: `tf.data.Dataset` High-Throughput Pipeline (`cache` -> `shuffle` -> `map` -> `prefetch`)

```python
import tensorflow as tf


def build_optimized_dataset(num_samples: int = 1000, batch_size: int = 32) -> tf.data.Dataset:
    features = tf.random.normal((num_samples, 16))
    labels = tf.random.uniform((num_samples,), maxval=3, dtype=tf.int32)

    ds = tf.data.Dataset.from_tensor_slices((features, labels))
    # 1. Cache BEFORE shuffle so every epoch gets a fresh shuffle order
    ds = ds.cache()
    ds = ds.shuffle(buffer_size=min(num_samples, 1024), reshuffle_each_iteration=True)
    # 2. Parallelize CPU preprocessing across all cores
    ds = ds.map(
        lambda x, y: (tf.nn.l2_normalize(x, axis=-1), y),
        num_parallel_calls=tf.data.AUTOTUNE,
        deterministic=False,
    )
    ds = ds.batch(batch_size, drop_remainder=True)
    # 3. Overlap CPU batch preparation with GPU/accelerator step execution
    return ds.prefetch(tf.data.AUTOTUNE)
```

---

### Scenario 5: Parallel File Shard Reading with `tf.data.Dataset.interleave`

When training on 100+ sharded files, `interleave` reads multiple files concurrently instead of exhausting one file at a time.

```python
import tensorflow as tf


def build_interleaved_text_pipeline(file_glob: str) -> tf.data.Dataset:
    files = tf.data.Dataset.list_files(file_glob, shuffle=True)
    ds = files.interleave(
        lambda path: tf.data.TextLineDataset(path).skip(1),
        cycle_length=4,
        block_length=16,
        num_parallel_calls=tf.data.AUTOTUNE,
        deterministic=False,
    )
    return ds.batch(64).prefetch(tf.data.AUTOTUNE)
```

---

### Scenario 6: Custom `keras.Model` `train_step` with Mixed-Precision / Gradient Clipping

```python
import tensorflow as tf
from tensorflow import keras


class ClippedClassifier(keras.Model):
    def __init__(self, num_classes: int = 3) -> None:
        super().__init__()
        self.net = keras.Sequential([
            keras.layers.Dense(64, activation="relu"),
            keras.layers.Dense(num_classes),
        ])

    def call(self, inputs: tf.Tensor, training: bool = False) -> tf.Tensor:
        return self.net(inputs, training=training)

    def train_step(self, data: tuple[tf.Tensor, tf.Tensor]) -> dict[str, tf.Tensor]:
        x, y = data
        with tf.GradientTape() as tape:
            logits = self(x, training=True)
            loss = self.compute_loss(x, y, logits)
        grads = tape.gradient(loss, self.trainable_variables)
        # Global norm clipping prevents exploding gradients in deep nets
        clipped_grads, _ = tf.clip_by_global_norm(grads, clip_norm=1.0)
        self.optimizer.apply_gradients(zip(clipped_grads, self.trainable_variables))
        for metric in self.metrics:
            if metric.name == "loss":
                metric.update_state(loss)
            else:
                metric.update_state(y, logits)
        return {m.name: m.result() for m in self.metrics}
```

---

### Scenario 7: `TFLite` Full-Integer (INT8) Post-Training Quantization + Inference Verification

INT8 quantization shrinks model size by ~4× and unlocks integer-only DSP/EdgeTPU/ARM NEON acceleration.

```python
import numpy as np
import tensorflow as tf
from tensorflow import keras


def export_and_run_int8_tflite() -> None:
    model = keras.Sequential([
        keras.layers.Input(shape=(8,)),
        keras.layers.Dense(16, activation="relu"),
        keras.layers.Dense(2),
    ])

    def representative_data_gen():
        for _ in range(50):
            yield [np.random.randn(1, 8).astype(np.float32)]

    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    converter.representative_dataset = representative_data_gen
    converter.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS_INT8]
    converter.inference_input_type = tf.int8
    converter.inference_output_type = tf.int8

    tflite_bytes = converter.convert()
    print(f"INT8 TFLite size: {len(tflite_bytes):,} bytes")

    # Run inference via FlatBuffer Interpreter
    interp = tf.lite.Interpreter(model_content=tflite_bytes)
    interp.allocate_tensors()
    in_det = interp.get_input_details()[0]
    out_det = interp.get_output_details()[0]

    # Quantize float input -> int8 using scale & zero_point
    scale, zp = in_det["quantization"]
    sample_f32 = np.ones((1, 8), dtype=np.float32)
    sample_i8 = np.clip(np.round(sample_f32 / scale + zp), -128, 127).astype(np.int8)

    interp.set_tensor(in_det["index"], sample_i8)
    interp.invoke()
    raw_out = interp.get_tensor(out_det["index"])
    print("Quantized output int8:", raw_out)


if __name__ == "__main__":
    export_and_run_int8_tflite()
```

---

### Scenario 8: Custom `keras.callbacks.Callback` for Early Stopping + Learning Rate Logging

```python
from tensorflow import keras


class LatencyBudgetCallback(keras.callbacks.Callback):
    """Stops training gracefully if wall-clock budget is exceeded."""

    def __init__(self, max_epochs_without_improve: int = 3) -> None:
        super().__init__()
        self.best_loss = float("inf")
        self.wait = 0
        self.patience = max_epochs_without_improve

    def on_epoch_end(self, epoch: int, logs: dict | None = None) -> None:
        loss = (logs or {}).get("loss", float("inf"))
        if loss < self.best_loss - 1e-4:
            self.best_loss = loss
            self.wait = 0
        else:
            self.wait += 1
            if self.wait >= self.patience:
                self.model.stop_training = True
```

---

### Scenario 9: `argparse` Custom `Action` (Key=Value Pair Parser) & `@args_file` Support

```python
import argparse
from pathlib import Path


class KeyValueAction(argparse.Action):
    """Parses repeated --param key=value flags into a single dict."""

    def __call__(self, parser, namespace, values, option_string=None) -> None:
        store = getattr(namespace, self.dest, None) or {}
        if "=" not in values:
            parser.error(f"{option_string} expects KEY=VALUE, got {values!r}")
        key, val = values.split("=", 1)
        store[key] = val
        setattr(namespace, self.dest, store)


def build_advanced_parser() -> argparse.ArgumentParser:
    # fromfile_prefix_chars='@' lets users pass `@flags.txt` for long CI invocations
    parser = argparse.ArgumentParser(prog="mlctl", fromfile_prefix_chars="@")
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--quiet", action="store_true")
    group.add_argument("--verbose", "-v", action="count", default=0)

    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--param", action=KeyValueAction, default={}, help="Hyperparameter KEY=VAL")
    return parser


if __name__ == "__main__":
    ns = build_advanced_parser().parse_args(["--out", "m.tflite", "--param", "lr=0.001", "--param", "wd=0.01", "-vv"])
    print(ns)
```

---

### Scenario 10: `unittest` `addCleanup()` vs `tearDown()` & `subTest()` Granular Loops

If `setUp()` allocates 2 resources and fails on the 2nd, `tearDown()` **never runs**—leaking the 1st resource! `self.addCleanup()` runs in LIFO order even when `setUp()` fails halfway.

```python
import tempfile
import unittest
from pathlib import Path


class TestCleanupAndSubTests(unittest.TestCase):
    def setUp(self) -> None:
        tmp = tempfile.TemporaryDirectory()
        # Guaranteed to run even if subsequent setUp lines raise!
        self.addCleanup(tmp.cleanup)
        self.work_dir = Path(tmp.name)

    def test_batch_sizes_with_subtest(self) -> None:
        for batch_size in (1, 16, 64, 128):
            with self.subTest(batch_size=batch_size):
                self.assertGreater(batch_size, 0)
                self.assertEqual(batch_size & (batch_size - 1) if batch_size > 1 else 0, 0)
```

---

### Scenario 11: `unittest` `TestLoader` Discovery & Custom `TestSuite` Grouping

```python
import unittest


def run_filtered_suite(start_dir: str = ".", pattern: str = "test_*.py") -> unittest.TestResult:
    loader = unittest.TestLoader()
    suite = loader.discover(start_dir=start_dir, pattern=pattern)
    runner = unittest.TextTestRunner(verbosity=2, failfast=False)
    return runner.run(suite)
```

---

### Scenario 12: `unittest.mock.patch` Target-Location Rule & `autospec=True`

Always pass `autospec=True` to `patch()` so misspelled mock method calls (`mock_fn.assret_called_once()`) or wrong argument counts raise `AttributeError`/`TypeError` instead of silently passing!

```python
import unittest
from unittest.mock import patch


def compute_score(x: int) -> int:
    return x * 2


def pipeline(x: int) -> int:
    return compute_score(x) + 1


class TestAutospecMocking(unittest.TestCase):
    def test_pipeline_with_autospec(self) -> None:
        with patch(__name__ + ".compute_score", autospec=True, return_value=10) as mocked:
            self.assertEqual(pipeline(5), 11)
            mocked.assert_called_once_with(5)
```

---

### Scenario 13: `black` AST Equivalence Verification (`black.assert_equivalent`)

How does `black` guarantee it never changes program semantics? It parses both the original source and formatted source with `ast.parse()` and verifies structural AST equality (ignoring line numbers, parens, and quotes).

```python
import ast


def verify_ast_equivalence(src_before: str, src_after: str) -> bool:
    """Checks that formatting did not alter Python AST semantics."""
    dump_before = ast.dump(ast.parse(src_before), include_attributes=False)
    dump_after = ast.dump(ast.parse(src_after), include_attributes=False)
    return dump_before == dump_after


if __name__ == "__main__":
    raw = "x=[1,2,3]; y={'a':1,'b':2}"
    formatted = "x = [1, 2, 3]\ny = {'a': 1, 'b': 2}\n"
    print("AST equivalent:", verify_ast_equivalence(raw, formatted))
```

---

### Scenario 14: Programmatic `coverage.py` Branch Coverage API (`sys.monitoring` on 3.12+)

```python
import sys

try:
    import coverage
except ImportError:
    coverage = None


def measure_branch_coverage(fn) -> None:
    if coverage is None:
        print("coverage package not installed")
        return
    # On Python 3.12+, coverage.py automatically uses PEP 669 sys.monitoring when available
    cov = coverage.Coverage(branch=True)
    cov.start()
    try:
        fn(10)
    finally:
        cov.stop()
        cov.save()
    print(f"Python {sys.version_info.major}.{sys.version_info.minor} branch coverage report:")
    cov.report(show_missing=True)


if __name__ == "__main__":
    def _sample(n: int) -> str:
        if n > 0:
            return "pos"
        return "non-pos"  # Intentionally uncovered branch!

    measure_branch_coverage(_sample)
```

---

### Scenario 15: `SavedModel` Serving Signature (`@tf.function` with Explicit `signatures=`)

Exporting a `SavedModel` with a custom `@tf.function` serving signature lets TF Serving / Vertex AI accept raw JSON/dict inputs and perform preprocessing inside the graph (eliminating training-serving skew).

```python
import tempfile
from pathlib import Path
import tensorflow as tf
from tensorflow import keras


def export_with_serving_signature() -> None:
    model = keras.Sequential([keras.layers.Input(shape=(4,)), keras.layers.Dense(2)])

    @tf.function(input_signature=[tf.TensorSpec(shape=[None, 4], dtype=tf.float32, name="features")])
    def serve_fn(features: tf.Tensor) -> dict[str, tf.Tensor]:
        logits = model(features, training=False)
        return {"probabilities": tf.nn.softmax(logits, axis=-1)}

    with tempfile.TemporaryDirectory() as tmp:
        export_path = Path(tmp) / "saved_model"
        tf.saved_model.save(model, str(export_path), signatures={"serving_default": serve_fn})
        loaded = tf.saved_model.load(str(export_path))
        out = loaded.signatures["serving_default"](features=tf.ones((2, 4)))
        print("SavedModel serving output:", out["probabilities"].shape)


if __name__ == "__main__":
    export_with_serving_signature()
```

---

### Scenario 16: `tf.keras.mixed_precision` (`float16` / `bfloat16`) Training Policy

On NVIDIA Tensor Core GPUs (T4, A100, H100) and TPUs, `mixed_float16` / `mixed_bfloat16` doubles matmul throughput and halves activation VRAM while keeping the final `softmax` / `loss` in `float32` for numerical stability.

```python
from tensorflow import keras


def build_mixed_precision_model() -> keras.Model:
    # Use "mixed_bfloat16" on Ampere+ / TPU; "mixed_float16" on Volta/Turing
    policy = keras.mixed_precision.Policy("mixed_float16")
    keras.mixed_precision.set_global_policy(policy)

    inputs = keras.Input(shape=(32,))
    x = keras.layers.Dense(128, activation="relu")(inputs)
    # Cast final logits to float32 for numerically stable cross-entropy
    outputs = keras.layers.Dense(3, dtype="float32")(x)
    return keras.Model(inputs, outputs)
```

---

### Scenario 17: Deterministic Reproducibility (`tf.keras.utils.set_random_seed`)

```python
import tensorflow as tf
from tensorflow import keras


def enable_determinism(seed: int = 42) -> None:
    keras.utils.set_random_seed(seed)
    # Enforces deterministic GPU ops (slight speed cost, essential for audit/regression tests)
    tf.config.experimental.enable_op_determinism()
```

---

### Scenario 18: `argparse` Subcommand Dispatch Table (`set_defaults(func=...)`)

Avoid giant `if args.command == ...: elif ...:` chains by binding each subparser's handler via `set_defaults(func=...)`.

```python
import argparse
from collections.abc import Callable


def _cmd_train(args: argparse.Namespace) -> int:
    print(f"Training for {args.epochs} epochs")
    return 0


def _cmd_eval(args: argparse.Namespace) -> int:
    print(f"Evaluating checkpoint {args.ckpt}")
    return 0


def dispatch_cli(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="ml-runner")
    sub = parser.add_subparsers(dest="command", required=True)

    p_train = sub.add_parser("train")
    p_train.add_argument("--epochs", type=int, default=5)
    p_train.set_defaults(func=_cmd_train)

    p_eval = sub.add_parser("eval")
    p_eval.add_argument("--ckpt", required=True)
    p_eval.set_defaults(func=_cmd_eval)

    args = parser.parse_args(argv)
    handler: Callable[[argparse.Namespace], int] = args.func
    return handler(args)


if __name__ == "__main__":
    raise SystemExit(dispatch_cli(["train", "--epochs", "3"]))
```


---

## Deep Dive: Distributed Training, Custom Layers, `TFRecord`, Async `unittest` & CI Gates

### Scenario 19: `tf.distribute.MirroredStrategy` Multi-GPU Data Parallelism

```python
import tensorflow as tf
from tensorflow import keras


def build_distributed_model() -> keras.Model:
    # Automatically detects all visible GPUs on the host; falls back to CPU/1-device if none
    strategy = tf.distribute.MirroredStrategy()
    print(f"Active replicas: {strategy.num_replicas_in_sync}")

    # Variables and optimizer MUST be created inside strategy.scope()
    with strategy.scope():
        model = keras.Sequential([
            keras.layers.Input(shape=(16,)),
            keras.layers.Dense(64, activation="relu"),
            keras.layers.Dense(3),
        ])
        model.compile(
            optimizer=keras.optimizers.Adam(1e-3),
            loss=keras.losses.SparseCategoricalCrossentropy(from_logits=True),
            metrics=["accuracy"],
        )
    return model
```

---

### Scenario 20: Custom `keras.layers.Layer` (`build()` + `get_config()` Serialization)

If you create weights in `__init__()` instead of `build(input_shape)`, you hardcode input dimensions. And if you omit `get_config()`, `model.save()` / `keras.models.load_model()` will fail!

```python
import tensorflow as tf
from tensorflow import keras


@keras.utils.register_keras_serializable(package="Custom")
class ResidualScale(keras.layers.Layer):
    """Learnable per-channel residual scaling layer (LayerScale)."""

    def __init__(self, init_value: float = 1e-4, **kwargs) -> None:
        super().__init__(**kwargs)
        self.init_value = init_value

    def build(self, input_shape: tf.TensorShape) -> None:
        self.gamma = self.add_weight(
            name="gamma",
            shape=(int(input_shape[-1]),),
            initializer=keras.initializers.Constant(self.init_value),
            trainable=True,
        )

    def call(self, inputs: tf.Tensor) -> tf.Tensor:
        return inputs * self.gamma

    def get_config(self) -> dict:
        cfg = super().get_config()
        cfg.update({"init_value": self.init_value})
        return cfg
```

---

### Scenario 21: Inspecting AutoGraph Transformed Code (`tf.autograph.to_code`) & `ConcreteFunction` Ops

```python
import tensorflow as tf


@tf.function
def dynamic_branch(x: tf.Tensor) -> tf.Tensor:
    total = tf.constant(0.0)
    for i in tf.range(3):
        if x[i] > 0.0:
            total += x[i]
    return total


if __name__ == "__main__":
    print("AutoGraph rewritten Python:")
    print(tf.autograph.to_code(dynamic_branch.python_function))
    cf = dynamic_branch.get_concrete_function(tf.TensorSpec([3], tf.float32))
    print("ConcreteFunction graph ops:", len(cf.graph.get_operations()))
```

---

### Scenario 22: `TFRecord` + `tf.train.Example` Binary Serialization for Large Datasets

Parsing millions of tiny JSON/CSV rows on every epoch bottlenecks CPU. Pack records into sequential `TFRecord` shards with `tf.train.Example` protobufs.

```python
import tempfile
from pathlib import Path
import tensorflow as tf


def write_and_read_tfrecord() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "train.tfrecord"

        # 1. Write TFRecord
        with tf.io.TFRecordWriter(str(path)) as writer:
            for idx in range(5):
                example = tf.train.Example(
                    features=tf.train.Features(
                        feature={
                            "id": tf.train.Feature(int64_list=tf.train.Int64List(value=[idx])),
                            "score": tf.train.Feature(float_list=tf.train.FloatList(value=[idx * 0.25])),
                        }
                    )
                )
                writer.write(example.SerializeToString())

        # 2. Parse TFRecord in tf.data
        feature_spec = {
            "id": tf.io.FixedLenFeature([], tf.int64),
            "score": tf.io.FixedLenFeature([], tf.float32),
        }
        ds = tf.data.TFRecordDataset([str(path)]).map(
            lambda raw: tf.io.parse_single_example(raw, feature_spec),
            num_parallel_calls=tf.data.AUTOTUNE,
        )
        for item in ds.take(2):
            print("Parsed TFRecord:", int(item["id"]), float(item["score"]))


if __name__ == "__main__":
    write_and_read_tfrecord()
```

---

### Scenario 23: In-Graph Preprocessing (`Normalization` + `StringLookup`) to Eliminate Training-Serving Skew

```python
import numpy as np
import tensorflow as tf
from tensorflow import keras


def build_skew_free_model() -> keras.Model:
    num_in = keras.Input(shape=(2,), dtype=tf.float32, name="num")
    cat_in = keras.Input(shape=(1,), dtype=tf.string, name="region")

    norm = keras.layers.Normalization(axis=-1)
    norm.adapt(np.array([[10.0, 200.0], [20.0, 400.0]], dtype=np.float32))

    lookup = keras.layers.StringLookup(vocabulary=["US", "EU", "APAC"], output_mode="one_hot")

    x = keras.layers.Concatenate()([norm(num_in), lookup(cat_in)])
    out = keras.layers.Dense(1)(x)
    return keras.Model({"num": num_in, "region": cat_in}, out)
```

---

### Scenario 24: `tf.custom_gradient` for Straight-Through Estimators (Quantization-Aware Training)

```python
import tensorflow as tf


@tf.custom_gradient
def round_ste(x: tf.Tensor):
    """Forward pass rounds to nearest integer; backward pass passes gradient straight through (identity)."""
    y = tf.round(x)

    def grad(upstream: tf.Tensor) -> tf.Tensor:
        return upstream

    return y, grad


if __name__ == "__main__":
    v = tf.Variable(2.7)
    with tf.GradientTape() as tape:
        z = round_ste(v) * 3.0
    print("Forward rounded*3:", float(z), "| STE grad:", float(tape.gradient(z, v)))
```

---

### Scenario 25: `unittest.IsolatedAsyncioTestCase` for Testing Async Coroutines

```python
import asyncio
import unittest


async def fetch_async_metric(x: int) -> int:
    await asyncio.sleep(0.01)
    return x * 10


class TestAsyncCoroutines(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self) -> None:
        self.base = 4

    async def test_fetch_async_metric(self) -> None:
        res = await fetch_async_metric(self.base)
        self.assertEqual(res, 40)
```

---

### Scenario 26: `unittest.mock.PropertyMock` & Sequential `side_effect` Retries

```python
import unittest
from unittest.mock import MagicMock, PropertyMock, patch


class ServiceClient:
    @property
    def is_healthy(self) -> bool:
        return False

    def call_api(self) -> str:
        return "ok"


class TestMockPatterns(unittest.TestCase):
    def test_property_mock_and_retry_side_effect(self) -> None:
        with patch.object(ServiceClient, "is_healthy", new_callable=PropertyMock) as mock_prop:
            mock_prop.return_value = True
            client = ServiceClient()
            self.assertTrue(client.is_healthy)

        mock_fn = MagicMock(side_effect=[TimeoutError("1"), TimeoutError("2"), "success"])
        for _ in range(2):
            with self.assertRaises(TimeoutError):
                mock_fn()
        self.assertEqual(mock_fn(), "success")
```

---

### Scenario 27: `argparse` `parse_known_args()` for Wrapper CLIs & Env Var Fallbacks

```python
import argparse
import os


def parse_wrapper_cli(argv: list[str] | None = None) -> tuple[argparse.Namespace, list[str]]:
    parser = argparse.ArgumentParser(
        prog="ci-wrapper",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="Example:\n  ci-wrapper --env prod -- -k test_smoke -v",
    )
    parser.add_argument(
        "--env",
        default=os.environ.get("APP_ENV", "staging"),
        choices=["dev", "staging", "prod"],
        help="Target environment (defaults to $APP_ENV or staging)",
    )
    # Forward unrecognized flags cleanly to downstream pytest / uvicorn
    return parser.parse_known_args(argv)


if __name__ == "__main__":
    known, passthrough = parse_wrapper_cli(["--env", "prod", "-k", "test_smoke", "--tb=short"])
    print("Known:", known, "| Passthrough:", passthrough)
```


---

## Deep Dive: CI/CD Quality Gates, Fault-Tolerant Training & TFLite Quantization Matrix

### Scenario 28: `black` Magic Trailing Comma & Programmatic Formatting (`black.format_str`)

`black` follows one simple rule for collections and function signatures: if you leave a trailing comma after the last item on a multi-line structure, `black` **preserves** the multi-line layout even if it would fit on one line under 88 characters.

```python
try:
    import black
except ImportError:
    black = None


def demo_black_magic_trailing_comma() -> None:
    if black is None:
        print("black not installed")
        return

    src_without_comma = "items = [\n    'a',\n    'b'\n]\n"
    src_with_comma = "items = [\n    'a',\n    'b',\n]\n"

    mode = black.Mode(line_length=88)
    print("Without trailing comma ->", repr(black.format_str(src_without_comma, mode=mode)))
    print("With trailing comma    ->", repr(black.format_str(src_with_comma, mode=mode)))


if __name__ == "__main__":
    demo_black_magic_trailing_comma()
```

---

### Scenario 29: `coverage.py` Branch Exclusions (`# pragma: no cover`), XML/HTML Reports & CI Gates

Exclude defensive `if TYPE_CHECKING:` or `if __name__ == "__main__":` blocks globally in `pyproject.toml` so they do not artificially drag down branch coverage.

```python
# Example of clean pragma usage in library code:
from typing import TYPE_CHECKING

if TYPE_CHECKING:  # Excluded via pyproject.toml exclude_also
    import pandas as pd


def safe_divide(a: float, b: float) -> float:
    if b == 0.0:
        raise ValueError("Division by zero")
    return a / b
```

---

### Scenario 30: `TFLite` FP32 vs Dynamic-Range vs Float16 vs INT8 Size Comparison

```python
import numpy as np
import tensorflow as tf
from tensorflow import keras


def compare_tflite_quantization_modes() -> None:
    model = keras.Sequential([
        keras.layers.Input(shape=(32,)),
        keras.layers.Dense(128, activation="relu"),
        keras.layers.Dense(64, activation="relu"),
        keras.layers.Dense(4),
    ])

    def _rep_ds():
        for _ in range(30):
            yield [np.random.randn(1, 32).astype(np.float32)]

    # 1. Baseline FP32
    conv_fp32 = tf.lite.TFLiteConverter.from_keras_model(model)
    b_fp32 = conv_fp32.convert()

    # 2. Dynamic Range (INT8 weights, FP32 activations)
    conv_dyn = tf.lite.TFLiteConverter.from_keras_model(model)
    conv_dyn.optimizations = [tf.lite.Optimize.DEFAULT]
    b_dyn = conv_dyn.convert()

    # 3. Float16
    conv_f16 = tf.lite.TFLiteConverter.from_keras_model(model)
    conv_f16.optimizations = [tf.lite.Optimize.DEFAULT]
    conv_f16.target_spec.supported_types = [tf.float16]
    b_f16 = conv_f16.convert()

    # 4. Full Integer INT8
    conv_i8 = tf.lite.TFLiteConverter.from_keras_model(model)
    conv_i8.optimizations = [tf.lite.Optimize.DEFAULT]
    conv_i8.representative_dataset = _rep_ds
    conv_i8.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS_INT8]
    conv_i8.inference_input_type = tf.int8
    conv_i8.inference_output_type = tf.int8
    b_i8 = conv_i8.convert()

    print(f"FP32: {len(b_fp32):,}B | Dyn: {len(b_dyn):,}B | FP16: {len(b_f16):,}B | INT8: {len(b_i8):,}B")


if __name__ == "__main__":
    compare_tflite_quantization_modes()
```

---

### Scenario 31: `tf.profiler.experimental` Trace Capture Around Bottleneck Steps

Capture host CPU + GPU kernel timelines for TensorBoard without profiling the entire 10-hour training run.

```python
import tempfile
import tensorflow as tf


def profile_training_window(step_fn, steps: int = 10) -> None:
    with tempfile.TemporaryDirectory() as logdir:
        for step in range(steps):
            if step == 3:
                tf.profiler.experimental.start(logdir)
            with tf.profiler.experimental.Trace("train", step_num=step, _r=1):
                step_fn()
            if step == 6:
                tf.profiler.experimental.stop()
```

---

### Scenario 32: Fault-Tolerant Spot-Instance Training (`BackupAndRestore` + `ModelCheckpoint`)

When training on preemptible/spot GPUs, `keras.callbacks.BackupAndRestore` saves the exact epoch + optimizer state so a restarted worker resumes mid-run automatically.

```python
from pathlib import Path
from tensorflow import keras


def build_resilient_callbacks(ckpt_dir: Path) -> list[keras.callbacks.Callback]:
    return [
        keras.callbacks.BackupAndRestore(backup_dir=str(ckpt_dir / "backup")),
        keras.callbacks.ModelCheckpoint(
            filepath=str(ckpt_dir / "best_model.keras"),
            monitor="val_loss",
            save_best_only=True,
        ),
        keras.callbacks.EarlyStopping(monitor="val_loss", patience=5, restore_best_weights=True),
    ]
```

---

### Scenario 33: `unittest` `skipIf`, `expectedFailure` & Custom JSON `TestResult`

```python
import os
import unittest


class TestEnvironmentMarkers(unittest.TestCase):
    @unittest.skipIf(os.environ.get("CI") == "true", "Requires local GPU hardware")
    def test_gpu_only_kernel(self) -> None:
        self.assertTrue(True)

    @unittest.expectedFailure
    def test_known_upstream_bug(self) -> None:
        self.assertEqual(1, 2)
```

---

### Scenario 34: Complete `pyproject.toml` (`black` + `coverage.py` + `pytest`) CI Gate

```toml
[tool.black]
line-length = 88
target-version = ["py311", "py312"]
include = '\.pyi?$'

[tool.coverage.run]
branch = true
source = ["src"]
concurrency = ["thread", "multiprocessing"]
omit = ["*/tests/*", "*/__init__.py"]

[tool.coverage.report]
show_missing = true
fail_under = 85
exclude_also = [
    "pragma: no cover",
    "if TYPE_CHECKING:",
    "if __name__ == .__main__.:",
    "raise NotImplementedError",
]
```

```bash
# CI Verification Gate (fail fast on formatting or <85% branch coverage)
black --check --diff src tests
coverage run -m unittest discover -s tests -p "test_*.py"
coverage report --fail-under=85
coverage xml -o coverage.xml
```

---

### Scenario 35: Production TensorFlow 2 & Stdlib Tooling Pre-Flight Checklist

| Area | Check | Target |
| :--- | :--- | :--- |
| `@tf.function` | `experimental_get_tracing_count()` | `== 1` (or small fixed count) across all epochs; lock `input_signature` |
| `tf.GradientTape` | `persistent=True` cleanup | Always `del tape` immediately after computing gradients |
| `tf.data` | Pipeline order | `cache()` -> `shuffle()` -> `map(AUTOTUNE)` -> `batch()` -> `prefetch(AUTOTUNE)` |
| `TFLite` | Quantization | Verify INT8 accuracy against FP32 baseline on held-out validation set |
| `argparse` | File handling | Use `type=Path`, never `argparse.FileType('w')` |
| `unittest` | Cleanup & Mocking | Use `addCleanup()`, `subTest()`, and `patch(..., autospec=True)` |
| `black` | CI formatting | `black --check --diff` before merge |
| `coverage.py` | Branch coverage | `branch = true`, `fail_under >= 85`, `sys.monitoring` on Python 3.12+ |


---

## Additional Deep-Dive Scenarios (36–46): `SavedModel` Assets, `tf.TensorArray`, `argparse` & `unittest` Mastery

### Scenario 36: Bundling Lookup Files Inside `SavedModel` with `tf.saved_model.Asset`

If your model depends on an external vocabulary or label-map file, wrapping its path in `tf.saved_model.Asset` copies the file into `saved_model/assets/` automatically so the exported model is 100% self-contained.

```python
import tempfile
from pathlib import Path
import tensorflow as tf


class AssetBackedModule(tf.Module):
    def __init__(self, vocab_path: Path) -> None:
        super().__init__()
        self.vocab_asset = tf.saved_model.Asset(str(vocab_path))
        self.table = tf.lookup.StaticHashTable(
            tf.lookup.TextFileInitializer(
                self.vocab_asset,
                key_dtype=tf.string,
                key_index=tf.lookup.TextFileIndex.WHOLE_LINE,
                value_dtype=tf.int64,
                value_index=tf.lookup.TextFileIndex.LINE_NUMBER,
            ),
            default_value=-1,
        )

    @tf.function(input_signature=[tf.TensorSpec(shape=[None], dtype=tf.string)])
    def lookup(self, keys: tf.Tensor) -> tf.Tensor:
        return self.table.lookup(keys)


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        vocab = Path(tmp) / "labels.txt"
        vocab.write_text("cat\ndog\nbird\n", encoding="utf-8")
        mod = AssetBackedModule(vocab)
        export_dir = Path(tmp) / "exported"
        tf.saved_model.save(mod, str(export_dir))
        loaded = tf.saved_model.load(str(export_dir))
        print("Asset lookup:", loaded.lookup(tf.constant(["dog", "unknown"])).numpy())
```

---

### Scenario 37: Dynamic Graph Loops with `tf.TensorArray` (Avoiding Python List Accumulation in `@tf.function`)

Appending tensors to a Python `list` inside a `@tf.function` `tf.range` loop fails or unrolls the entire graph. Use `tf.TensorArray` for $O(1)$ graph size dynamic-length sequences.

```python
import tensorflow as tf


@tf.function
def cumulative_step_outputs(steps: tf.Tensor) -> tf.Tensor:
    ta = tf.TensorArray(dtype=tf.float32, size=steps)
    for i in tf.range(steps):
        ta = ta.write(i, tf.cast(i * i, tf.float32))
    return ta.stack()


if __name__ == "__main__":
    print("TensorArray output:", cumulative_step_outputs(tf.constant(5)).numpy())
```

---

### Scenario 38: `keras.callbacks.LearningRateScheduler` & Cosine Decay Warmup

```python
import math
from tensorflow import keras


def cosine_warmup_schedule(epoch: int, lr: float, warmup_epochs: int = 3, total_epochs: int = 20) -> float:
    base_lr = 1e-3
    if epoch < warmup_epochs:
        return base_lr * float(epoch + 1) / float(warmup_epochs)
    progress = float(epoch - warmup_epochs) / float(max(1, total_epochs - warmup_epochs))
    return 0.5 * base_lr * (1.0 + math.cos(math.pi * progress))
```

---

### Scenario 39: `tf.debugging.enable_check_numerics()` for Catching `NaN` / `Inf` at Exact Op Origin

When a loss turns `NaN` at epoch 4, enable `enable_check_numerics()` in a 1-step reproducer to abort at the exact TensorFlow op that first produced `NaN` or `Inf`.

```python
import tensorflow as tf


def run_with_numeric_guard() -> None:
    tf.debugging.enable_check_numerics()
    try:
        x = tf.constant([1.0, 0.0])
        _ = tf.math.log(x)  # Produces -inf on index 1 -> caught immediately!
    except tf.errors.InvalidArgumentError as exc:
        print("Caught numeric instability:", exc.message.splitlines()[0])
    finally:
        tf.debugging.disable_check_numerics()
```

---

### Scenario 40: `argparse` Mutually Exclusive Groups + Custom Validator Type Functions

Instead of validating ranges after `parse_args()`, pass a custom `type=` callable that raises `argparse.ArgumentTypeError` for crisp CLI error messages.

```python
import argparse


def positive_int(raw: str) -> int:
    try:
        val = int(raw)
    except ValueError as exc:
        raise argparse.ArgumentTypeError(f"{raw!r} is not an integer") from exc
    if val <= 0:
        raise argparse.ArgumentTypeError(f"{val} must be > 0")
    return val


def unit_interval_float(raw: str) -> float:
    val = float(raw)
    if not (0.0 <= val <= 1.0):
        raise argparse.ArgumentTypeError(f"{val} must be in [0.0, 1.0]")
    return val


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--epochs", type=positive_int, default=10)
    p.add_argument("--dropout", type=unit_interval_float, default=0.2)
    print(p.parse_args(["--epochs", "5", "--dropout", "0.25"]))
```

---

### Scenario 41: `unittest.mock.call` & `assert_has_calls` Ordering Verification

```python
import unittest
from unittest.mock import MagicMock, call


class TestOrderedCalls(unittest.TestCase):
    def test_lifecycle_call_order(self) -> None:
        lifecycle = MagicMock()
        lifecycle.connect("db")
        lifecycle.migrate()
        lifecycle.close()

        lifecycle.assert_has_calls([
            call.connect("db"),
            call.migrate(),
            call.close(),
        ], any_order=False)
```

---

### Scenario 42: `unittest` `TestCase.enterContext()` (Python 3.11+) for Clean Context-Manager Fixtures

Python 3.11 added `self.enterContext(cm)` and `self.enterClassContext(cm)`—replacing boilerplate `cm.__enter__()` + `self.addCleanup(cm.__exit__, ...)` in `setUp()`.

```python
import tempfile
import unittest
from pathlib import Path


class TestEnterContext(unittest.TestCase):
    def setUp(self) -> None:
        # Automatically calls __exit__ after test finishes, even on failure
        tmp_path = self.enterContext(tempfile.TemporaryDirectory())
        self.tmp_dir = Path(tmp_path)

    def test_temp_dir_exists(self) -> None:
        self.assertTrue(self.tmp_dir.is_dir())
```

---

### Scenario 43: `coverage.py` Combining Parallel Multi-Process Coverage (`.coverage.*`)

When tests spawn subprocesses (e.g., testing `argparse` CLIs via `subprocess.run`), each child writes its own `.coverage.<hostname>.<pid>` file when `parallel = true`. Combine them before reporting:

```bash
# Run tests with parallel coverage enabled
coverage run --parallel-mode -m unittest discover -s tests
coverage run --parallel-mode -m my_cli_app --help
# Merge all .coverage.* shards into one .coverage file
coverage combine
coverage report --branch --show-missing --fail-under=85
```

---

### Scenario 44: `black` + `pre-commit` Hook Configuration (`.pre-commit-config.yaml`)

```yaml
repos:
  - repo: https://github.com/psf/black
    rev: 24.10.0
    hooks:
      - id: black
        language_version: python3.12
        args: ["--line-length=88"]
```

---

### Scenario 45: End-to-End `tf.data` + `@tf.function` + `TFLite` Smoke Test (`unittest`)

```python
import tempfile
import unittest
from pathlib import Path
import numpy as np
import tensorflow as tf
from tensorflow import keras


class TestTFEndToEndExport(unittest.TestCase):
    def test_keras_to_tflite_roundtrip(self) -> None:
        model = keras.Sequential([
            keras.layers.Input(shape=(4,)),
            keras.layers.Dense(8, activation="relu"),
            keras.layers.Dense(2),
        ])
        x = np.random.randn(16, 4).astype(np.float32)
        y = np.random.randint(0, 2, size=(16,))
        model.compile(
            optimizer="adam",
            loss=keras.losses.SparseCategoricalCrossentropy(from_logits=True),
        )
        model.fit(x, y, epochs=1, batch_size=8, verbose=0)

        converter = tf.lite.TFLiteConverter.from_keras_model(model)
        tflite_bytes = converter.convert()
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "m.tflite"
            out.write_bytes(tflite_bytes)
            self.assertGreater(out.stat().st_size, 0)
```


---

### Scenario 46: `keras.losses.Loss` & `keras.metrics.Metric` Stateful Subclassing

For distributed (`tf.distribute.Strategy`) training, custom metrics must accumulate state in `add_weight()` variables (`update_state()` -> `result()` -> `reset_state()`), never in Python floats!

```python
import tensorflow as tf
from tensorflow import keras


@keras.utils.register_keras_serializable(package="Custom")
class F1BinaryMetric(keras.metrics.Metric):
    """Distributed-safe stateful F1 score metric."""

    def __init__(self, threshold: float = 0.5, name: str = "f1_score", **kwargs) -> None:
        super().__init__(name=name, **kwargs)
        self.threshold = threshold
        self.tp = self.add_weight(name="tp", initializer="zeros")
        self.fp = self.add_weight(name="fp", initializer="zeros")
        self.fn = self.add_weight(name="fn", initializer="zeros")

    def update_state(self, y_true: tf.Tensor, y_pred: tf.Tensor, sample_weight=None) -> None:
        y_t = tf.cast(y_true, tf.bool)
        y_p = tf.cast(y_pred >= self.threshold, tf.bool)
        self.tp.assign_add(tf.reduce_sum(tf.cast(y_t & y_p, tf.float32)))
        self.fp.assign_add(tf.reduce_sum(tf.cast((~y_t) & y_p, tf.float32)))
        self.fn.assign_add(tf.reduce_sum(tf.cast(y_t & (~y_p), tf.float32)))

    def result(self) -> tf.Tensor:
        denom = (2.0 * self.tp) + self.fp + self.fn
        return tf.math.divide_no_nan(2.0 * self.tp, denom)

    def reset_state(self) -> None:
        for var in (self.tp, self.fp, self.fn):
            var.assign(0.0)
```

---

### Scenario 47: `tf.data.Dataset.from_generator` with `output_signature` for Streaming Python Iterators

When your training data comes from an external API, SQLite cursor, or decompression stream that does not fit in RAM, wrap it in `from_generator` with an explicit `output_signature`.

```python
from collections.abc import Iterator
import numpy as np
import tensorflow as tf


def stream_batches_from_python(n_samples: int = 100) -> tf.data.Dataset:
    def _gen() -> Iterator[tuple[np.ndarray, int]]:
        for i in range(n_samples):
            yield np.full((4,), float(i), dtype=np.float32), i % 2

    return tf.data.Dataset.from_generator(
        _gen,
        output_signature=(
            tf.TensorSpec(shape=(4,), dtype=tf.float32),
            tf.TensorSpec(shape=(), dtype=tf.int32),
        ),
    ).batch(16).prefetch(tf.data.AUTOTUNE)
```

---

### Scenario 48: `unittest` `assertLogs` & `assertNoLogs` (Python 3.10+) for Verifying Structured Logging

```python
import logging
import unittest


logger = logging.getLogger("ml.pipeline")


def process_record(val: float) -> None:
    if val < 0:
        logger.warning("Negative input detected: %s", val)


class TestLoggingAssertions(unittest.TestCase):
    def test_warning_emitted_on_negative(self) -> None:
        with self.assertLogs("ml.pipeline", level="WARNING") as cm:
            process_record(-3.5)
        self.assertIn("Negative input detected", cm.output[0])

    def test_no_warning_on_positive(self) -> None:
        with self.assertNoLogs("ml.pipeline", level="WARNING"):
            process_record(1.0)
```

---

### Scenario 49: `coverage.py` Dynamic Contexts (`dynamic_context = test_function`)

Enable `dynamic_context = "test_function"` in `pyproject.toml` so `coverage html` annotates every covered line with the exact `unittest` / `pytest` test function that exercised it—invaluable for auditing dead or weakly tested code paths.

```toml
[tool.coverage.run]
branch = true
dynamic_context = "test_function"

[tool.coverage.html]
show_contexts = true
```

---

### Scenario 50: `argparse` BooleanOptionalAction (`--cache` / `--no-cache`, Python 3.9+)

Instead of manually pairing `--cache` and `--no-cache` flags, use `argparse.BooleanOptionalAction` so both `--feature` and `--no-feature` work automatically in `--help` and `parse_args()`.

```python
import argparse


def parse_boolean_flag(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--xla", action=argparse.BooleanOptionalAction, default=True)
    return parser.parse_args(argv)


if __name__ == "__main__":
    print("Default:", parse_boolean_flag([]))
    print("Disabled:", parse_boolean_flag(["--no-xla"]))
```


---

### Scenario 51: `tf.data.Dataset.reduce()` & `tf.data.experimental.cardinality()` Diagnostics

Verify whether a `tf.data.Dataset` has a statically known size (`INFINITE`, `UNKNOWN`, or exact integer) before passing it to `model.fit(..., steps_per_epoch=...)`.

```python
import tensorflow as tf


def inspect_dataset_cardinality(ds: tf.data.Dataset) -> str:
    card = tf.data.experimental.cardinality(ds).numpy()
    if card == tf.data.INFINITE_CARDINALITY:
        return "INFINITE (must pass steps_per_epoch to model.fit)"
    if card == tf.data.UNKNOWN_CARDINALITY:
        return "UNKNOWN (e.g. generator or filter)"
    return f"FINITE ({card} batches)"
```

---

### Scenario 52: `unittest` `mock.patch.dict` for Isolated Environment Variable Testing

Never mutate `os.environ` directly in tests—an assertion failure will leak modified env vars into subsequent tests. Use `patch.dict(os.environ, ..., clear=False)` to restore automatically.

```python
import os
import unittest
from unittest.mock import patch


def get_model_bucket() -> str:
    return os.environ.get("MODEL_BUCKET", "s3://default-bucket")


class TestEnvIsolation(unittest.TestCase):
    def test_custom_bucket_override(self) -> None:
        with patch.dict(os.environ, {"MODEL_BUCKET": "s3://staging-models"}):
            self.assertEqual(get_model_bucket(), "s3://staging-models")
        self.assertEqual(get_model_bucket(), "s3://default-bucket")
```

---

### Scenario 53: `keras.Model.save(..., save_format="keras")` (`.keras` v3 Zip Format) vs Legacy `.h5`

In Keras 3 / TF 2.16+, `.keras` is a self-contained ZIP archive containing `config.json`, `metadata.json`, and `model.weights.h5`—avoiding legacy HDF5 custom-object serialization bugs.

```python
import tempfile
from pathlib import Path
from tensorflow import keras


def save_and_reload_keras_v3() -> None:
    model = keras.Sequential([keras.layers.Input(shape=(4,)), keras.layers.Dense(2)])
    with tempfile.TemporaryDirectory() as tmp:
        ckpt = Path(tmp) / "model.keras"
        model.save(ckpt)
        reloaded = keras.models.load_model(ckpt)
        print("Reloaded Keras v3 layers:", len(reloaded.layers))
```


---

### Scenario 54: `tf.keras.utils.Sequence` / `PyDataset` vs `tf.data.Dataset`

For Keras 3 (`tf.keras.utils.PyDataset`) or legacy `Sequence` generators that rely on third-party Python libraries (`PIL`, `albumentations`, `pydicom`) not easily expressed as TF ops, `PyDataset(workers=4, use_multiprocessing=True)` parallelizes CPU preprocessing while keeping `model.fit()` clean—though `tf.data.Dataset` remains faster when all ops are native TF/C++.

```python
import numpy as np
from tensorflow import keras


class TabularPyDataset(keras.utils.PyDataset):
    def __init__(self, x: np.ndarray, y: np.ndarray, batch_size: int = 32, **kwargs) -> None:
        super().__init__(**kwargs)
        self.x = x
        self.y = y
        self.batch_size = batch_size

    def __len__(self) -> int:
        return int(np.ceil(len(self.x) / self.batch_size))

    def __getitem__(self, idx: int) -> tuple[np.ndarray, np.ndarray]:
        start = idx * self.batch_size
        end = start + self.batch_size
        return self.x[start:end], self.y[start:end]
```
