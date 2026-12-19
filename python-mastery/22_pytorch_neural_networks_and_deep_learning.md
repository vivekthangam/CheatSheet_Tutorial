| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 21: Scikit-Learn & Gradient Boosting](21_scikit_learn_and_gradient_boosting.md) | [➡️ Module 23: Computer Vision (OpenCV & Pillow)](23_computer_vision_opencv_and_pillow.md) |
| :--- | :--- | :--- |

# 🔥 Module 22: PyTorch, Neural Networks & Deep Learning

## Detailed Plain-English Explanation (Start Here!)

Before diving into code, here is what PyTorch and deep learning terms mean in plain English:

* **What is PyTorch?** PyTorch is Python's leading framework for building and training **neural networks** (the technology behind image recognition, speech, and modern LLMs). You write normal Python `if`/`for` logic, and PyTorch executes the math at high speed on your CPU or graphics card (GPU).
* **What is a `Tensor`?** A `Tensor` is simply a multi-dimensional grid of numbers (a 1D list, a 2D table, a 3D image, or a 4D batch of images) that can live either in your computer's regular RAM or directly inside your graphics card's memory (VRAM).
* **What is `Autograd`?** Training a neural network means nudging millions of weights slightly in the direction that reduces prediction errors. Calculating which way to nudge each weight by hand (calculus chain rule) is tedious and error-prone. **Autograd** automatically records every math operation you perform and computes all the nudges (gradients) for you when you call `.backward()`.
* **What is `CUDA`?** **CUDA** is NVIDIA's platform that lets PyTorch run thousands of math operations simultaneously on an NVIDIA GPU instead of one-by-one on a CPU—often making training 10x to 100x faster.
* **What is `AMP` (Automatic Mixed Precision)?** Normal numbers use 32 bits of precision (`float32`). **AMP** automatically runs most neural network math in 16-bit (`float16` or `bfloat16`) to cut memory usage in half and double speed on modern GPUs, while keeping critical steps in 32-bit so accuracy doesn't drop.
* **Need deeper plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a full breakdown of tensors, memory strides, and deep learning internals.

## For Java Developers

If you are coming from Java and have used **DJL (Deep Java Library)**, **ND4J/DL4J**, or **ONNX Runtime Java**, PyTorch will feel familiar in structure (`NDArray` $\to$ `torch.Tensor`, `AbstractBlock` $\to$ `nn.Module`, `try-with-resources` $\to$ automatic reference counting + CUDA caching allocator), while offering native eager execution and first-class CUDA kernels.

---

## 📑 Table of Contents

1. [PyTorch vs Java Deep Learning (DJL / DL4J)](#1-pytorch-vs-java-deep-learning-djl--dl4j)
2. [PyTorch `Tensor` & GPU/CUDA Architecture](#2-pytorch-tensor--gpucuda-architecture)
3. [Autograd: Dynamic Computational Graph (DAG)](#3-autograd-dynamic-computational-graph-dag)
4. [`nn.Module`, `Dataset` & `DataLoader`](#4-nnmodule-dataset--dataloader)
5. [Loss Functions, Optimizers (`AdamW`) & LR Schedulers](#5-loss-functions-optimizers-adamw--lr-schedulers)
6. [The Canonical Training & Evaluation Loop](#6-the-canonical-training--evaluation-loop)
7. [Convolutional Neural Networks (CNNs) & Residual Blocks](#7-convolutional-neural-networks-cnns--residual-blocks)
8. [Transformers & Scaled Dot-Product Attention](#8-transformers--scaled-dot-product-attention)
9. [Mixed Precision (AMP), `torch.compile`, Saving & ONNX Export](#9-mixed-precision-amp-torchcompile-saving--onnx-export)
10. [Final Real-Time Project: End-to-End Residual Classifier with AMP, CosineAnnealingLR, Early Stopping & ONNX Export](#10-final-real-time-project-end-to-end-residual-classifier-with-amp-cosineannealinglr-early-stopping--onnx-export)

---

## 1. PyTorch vs Java Deep Learning (DJL / DL4J)

In Java, **DJL (Deep Java Library)** wraps PyTorch's C++ `libtorch` engine via JNI, and **ND4J/DL4J** provides JVM tensor operations. However, **PyTorch** is the native research-to-production standard because its **Define-by-Run** eager execution lets you use standard Python `if`/`for` control flow, debug with `pdb`/IDE breakpoints, and leverage the latest CUDA kernels (`FlashAttention`, `torch.compile` / Triton) years before JVM bindings catch up.

| Concept | Java (DJL / DL4J) | Python (`torch`) | Key Difference |
| :--- | :--- | :--- | :--- |
| **Core Array** | `ai.djl.ndarray.NDArray` (`try-with-resources`) | `torch.Tensor` (ARC + GC) | PyTorch tensors use C++ reference counting + CUDA caching allocator |
| **Autograd** | `Engine.newGradientCollector()` | `tensor.requires_grad=True` + `.backward()` | Dynamic tape built on the fly during forward pass |
| **Model Base** | `AbstractBlock` | `torch.nn.Module` | Pythonic `__init__` + `forward()` with automatic parameter registration |
| **Data Pipeline** | `Dataset` + `DataLoader` | `torch.utils.data.Dataset` + `DataLoader` | Multiprocess workers (`num_workers`) + `pin_memory` DMA to GPU |
| **Deployment** | `Predictor` in Spring Boot | `torch.save(state_dict)` / `torch.onnx.export` | Train in Python, export `.onnx`, serve in Java or Triton/vLLM |

---

## 2. PyTorch `Tensor` & GPU/CUDA Architecture

### (a) Description & Input/Output (I/O) Shapes and Types

A `torch.Tensor` is a multi-dimensional homogeneous array residing on either **CPU RAM** or **GPU VRAM** (`cuda:0`), **Apple Silicon MPS** (`mps`), etc.

* **Standard Shape Conventions**:
  * **Tabular / MLP**: `(B, F)` — Batch size $\times$ Features (`torch.float32`).
  * **Images (CNN)**: `(B, C, H, W)` — **Channel-first** (Batch $\times$ Channels $\times$ Height $\times$ Width, `float32`). Note: OpenCV/Pillow use `(H, W, C)`!
  * **Sequences / NLP (Transformers)**: `(B, S)` for token IDs (`torch.int64` / `torch.long`) and `(B, S, D)` for embeddings (`float32` / `bfloat16`).
  * **Classification Targets**: `(B,)` of `torch.int64` (`CrossEntropyLoss` requires `long`, **not** `int32` or `float32`!).
* **Key Dtypes**: `torch.float32` (default), `torch.float16` / `torch.bfloat16` (mixed precision), `torch.int64` (indices/labels), `torch.bool` (attention masks).

### (b) How PyTorch Tensors Work Internally

Just like NumPy, a `torch.Tensor` separates **metadata** from **raw storage**:
1. **`Storage`**: A flat 1D contiguous block of memory on CPU or GPU.
2. **Metadata**: `shape`, `stride` (how many elements to jump in 1D storage to move +1 along each dimension), and `storage_offset`.
3. **Zero-Copy Views**: Operations like `.view()`, `.transpose()`, `.permute()`, and slicing (`x[:, 1::2]`) **do not copy memory**—they only return a new tensor header pointing to the same `Storage` with modified strides! Calling `.contiguous()` is only needed if a subsequent `.view()` requires contiguous memory (or use `.reshape()`, which copies only when necessary).
4. **CUDA Caching Allocator**: `cudaMalloc` is slow and synchronizes the GPU. PyTorch maintains an internal **CUDA Caching Allocator** that pre-allocates large VRAM blocks and hands them out in $O(1)$ without OS driver calls.

### (c) Performance & GPU/CPU Considerations

* **Device-Agnostic Code**: Always define `device = torch.device("cuda" if torch.cuda.is_available() else "cpu")` and move both model and batches with `.to(device, non_blocking=True)`.
* **Avoid CPU–GPU Synchronization**: Calling `loss.item()`, `tensor.numpy()`, or `print(tensor)` inside a training loop forces the CPU to stall until the GPU finishes all queued CUDA kernels. Log metrics every $N$ steps, not every batch!
* **TF32 on Ampere+ GPUs**: `torch.set_float32_matmul_precision("high")` enables TensorFloat-32 on RTX 30xx/40xx/A100/H100 GPUs for up to 3x faster `float32` matmuls.

### (d) Runnable Example: Tensor Shapes, Zero-Copy Views, Broadcasting & Device Transfer

```python
import torch

device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
print(f"Using device: {device}")

# 1. Creation & Dtypes
x = torch.randn(4, 3, 32, 32, dtype=torch.float32)  # (B, C, H, W) image batch
labels = torch.tensor([0, 2, 1, 3], dtype=torch.int64)  # Class indices

# 2. Zero-Copy Views & Strides
flat = x.view(4, -1)  # (4, 3072) - zero copy!
assert flat.data_ptr() == x.data_ptr(), "view() shares underlying storage!"

# Permute (B, C, H, W) -> (B, H, W, C) for visualization
hwc = x.permute(0, 2, 3, 1)
print(f"Original contiguous? {x.is_contiguous()} | Permuted contiguous? {hwc.is_contiguous()}")

# 3. Broadcasting (no memory duplication)
channel_mean = torch.tensor([0.485, 0.456, 0.406]).view(1, 3, 1, 1)  # (1, C, 1, 1)
normalized = x - channel_mean  # Broadcasts across B, H, W automatically

# 4. Safe Device Transfer
x_dev = normalized.to(device, non_blocking=True)
print(f"Tensor device: {x_dev.device}, shape: {x_dev.shape}")
```

---

## 3. Autograd: Dynamic Computational Graph (DAG)

### (a) Description & I/O

Autograd is PyTorch's reverse-mode automatic differentiation engine.
* Any tensor with `requires_grad=True` tracks all operations applied to it.
* Calling `loss.backward()` traverses the DAG backward from `loss` to leaf tensors (`is_leaf=True`, like model weights), accumulating gradients into `param.grad` via `+=`.
* **CRITICAL**: Gradients **accumulate** (`+=`) by default! You **must** call `optimizer.zero_grad(set_to_none=True)` before every backward pass (unless intentionally doing gradient accumulation across micro-batches).

### (b) How to Do It WITHOUT PyTorch (Manual NumPy Backprop) & Why We Need Autograd

Let's implement a 2-layer MLP ($y = \text{ReLU}(X W_1 + b_1) W_2 + b_2$) with MSE loss and **manual analytical backpropagation** in pure NumPy:

```python
import numpy as np

rng = np.random.default_rng(42)
X = rng.normal(size=(64, 10))
y = rng.normal(size=(64, 1))

# Weights
W1 = rng.normal(0, 0.1, size=(10, 32))
b1 = np.zeros((1, 32))
W2 = rng.normal(0, 0.1, size=(32, 1))
b2 = np.zeros((1, 1))

lr = 0.01
for step in range(5):
    # --- Forward Pass (must manually cache intermediate activations!) ---
    z1 = X @ W1 + b1               # (64, 32)
    h1 = np.maximum(0.0, z1)       # ReLU: (64, 32)
    y_pred = h1 @ W2 + b2          # (64, 1)
    loss = np.mean((y_pred - y) ** 2)

    # --- Backward Pass (manual chain rule) ---
    d_y_pred = 2.0 * (y_pred - y) / X.shape[0]     # dL / dy_pred
    d_W2 = h1.T @ d_y_pred                         # dL / dW2
    d_b2 = np.sum(d_y_pred, axis=0, keepdims=True) # dL / db2

    d_h1 = d_y_pred @ W2.T                         # dL / dh1
    d_z1 = d_h1 * (z1 > 0).astype(float)           # ReLU derivative
    d_W1 = X.T @ d_z1                              # dL / dW1
    d_b1 = np.sum(d_z1, axis=0, keepdims=True)     # dL / db1

    # --- SGD Update ---
    W1 -= lr * d_W1
    b1 -= lr * d_b1
    W2 -= lr * d_W2
    b2 -= lr * d_b2
    print(f"Manual NumPy Step {step} | Loss: {loss:.4f}")
```

**Why we need PyTorch Autograd:**
1. **No Manual Calculus**: Writing derivatives by hand for modern layers like `LayerNorm`, Multi-Head Attention, `Conv2d`, and Skip Connections is fragile and takes hundreds of lines of error-prone code.
2. **Automatic Memory Management**: Autograd automatically saves only the intermediate values needed for the backward pass, traces the exact chain of operations dynamically on every forward pass, and immediately frees GPU memory as soon as `.backward()` finishes.

See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a plain-English walkthrough of backpropagation and computational graphs.

### (c) How Autograd Works Internally

1. Every operation on a tensor with `requires_grad=True` creates a C++ `Node` (e.g., `AddBackward0`, `MmBackward0`, `ReluBackward0`) attached to `tensor.grad_fn`.
2. Leaf tensors (weights created by the user) have `grad_fn=None` and an `AccumulateGrad` sink node.
3. During `loss.backward()`, the C++ autograd engine performs a **topological reverse traversal** of the DAG, executing each `grad_fn` in parallel across threads/CUDA streams.
4. **Inference Mode**: Wrapping evaluation in `with torch.inference_mode():` (even faster than `torch.no_grad()`) disables graph construction and version tracking completely, cutting memory and overhead.

### (d) Runnable Example: Autograd DAG Inspection & `inference_mode()`

```python
import torch

w = torch.tensor([2.0, -3.0], requires_grad=True)
x = torch.tensor([4.0, 5.0])  # Leaf without grad

# Forward pass builds dynamic DAG
y = (w * x).sum() ** 2  # y = (2*4 + (-3)*5)^2 = (-7)^2 = 49
print("y.grad_fn:", y.grad_fn)  # PowBackward0
print("y.grad_fn.next_functions:", y.grad_fn.next_functions)

# Backward pass computes dy/dw = 2 * (w·x) * x = 2 * (-7) * [4, 5] = [-56, -70]
y.backward()
print("w.grad:", w.grad)

# Disable autograd during inference
with torch.inference_mode():
    pred = (w * x).sum()
    print("Inference requires_grad?", pred.requires_grad)  # False
```

---

## 4. `nn.Module`, `Dataset` & `DataLoader`

### (a) Description & I/O

* **`nn.Module`**: Base class for all layers and models (analogous to DJL `AbstractBlock`).
  * Assigning an `nn.Module` or `nn.Parameter` as an attribute in `__init__` automatically registers its weights in `model.parameters()` and `model.state_dict()`.
  * Assigning a non-trainable tensor (e.g., running mean, positional encoding) via `self.register_buffer("pe", tensor)` ensures `.to(device)` moves it to GPU and `state_dict()` saves it, without updating it during backprop.
* **`Dataset`**: Implements `__len__(self) -> int` and `__getitem__(self, idx: int) -> tuple[Tensor, Tensor]`.
* **`DataLoader`**: Wraps `Dataset` to yield mini-batches `(B, ...)` with shuffling, multiprocessing (`num_workers`), custom `collate_fn` (for variable-length padding), and `pin_memory=True` (page-locked host RAM for fast CPU $\to$ GPU DMA).

### (b) Runnable Example: Custom `nn.Module`, `Dataset`, `DataLoader` & `collate_fn`

```python
import torch
import torch.nn as nn
from torch.utils.data import DataLoader, Dataset

# 1. Custom Dataset
class TabularDataset(Dataset):
    def __init__(self, X: torch.Tensor, y: torch.Tensor):
        assert len(X) == len(y)
        self.X = X
        self.y = y

    def __len__(self) -> int:
        return len(self.X)

    def __getitem__(self, idx: int) -> tuple[torch.Tensor, torch.Tensor]:
        return self.X[idx], self.y[idx]


# 2. Custom nn.Module with Residual Block
class ResidualMLPBlock(nn.Module):
    def __init__(self, dim: int, dropout: float = 0.1):
        super().__init__()
        self.block = nn.Sequential(
            nn.Linear(dim, dim),
            nn.LayerNorm(dim),
            nn.GELU(),
            nn.Dropout(dropout),
            nn.Linear(dim, dim),
        )

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return x + self.block(x)  # Skip connection


class TabularResNet(nn.Module):
    def __init__(self, in_features: int, hidden_dim: int, num_classes: int):
        super().__init__()
        self.input_proj = nn.Linear(in_features, hidden_dim)
        self.res1 = ResidualMLPBlock(hidden_dim)
        self.res2 = ResidualMLPBlock(hidden_dim)
        self.head = nn.Linear(hidden_dim, num_classes)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        h = torch.relu(self.input_proj(x))
        h = self.res1(h)
        h = self.res2(h)
        return self.head(h)  # Raw logits! Do NOT apply Softmax before CrossEntropyLoss


# 3. DataLoader Usage
X_dummy = torch.randn(256, 16)
y_dummy = torch.randint(0, 3, (256,), dtype=torch.int64)
loader = DataLoader(TabularDataset(X_dummy, y_dummy), batch_size=32, shuffle=True, drop_last=False)

model = TabularResNet(in_features=16, hidden_dim=64, num_classes=3)
batch_x, batch_y = next(iter(loader))
logits = model(batch_x)
print(f"Batch X: {batch_x.shape} -> Logits: {logits.shape}")
print(f"Trainable parameters: {sum(p.numel() for p in model.parameters() if p.requires_grad):,}")
```

---

## 5. Loss Functions, Optimizers (`AdamW`) & LR Schedulers

### (a) Loss Functions Cheat Sheet

| Task | PyTorch Loss | Expected Input & Target Shapes/Dtypes | Critical Gotcha |
| :--- | :--- | :--- | :--- |
| **Regression** | `nn.MSELoss()` / `nn.HuberLoss()` | `pred`: `(B, 1)` `float32`, `target`: `(B, 1)` `float32` | Ensure `pred` and `target` have identical shapes (`(B,)` vs `(B, 1)` silently broadcasts!). |
| **Binary Clf** | `nn.BCEWithLogitsLoss()` | `logits`: `(B,)` `float32`, `target`: `(B,)` `float32` (`0.0`/`1.0`) | Expects **raw logits**, NOT `torch.sigmoid(logits)`! Combines Sigmoid+BCE via LogSumExp for numerical stability. |
| **Multi-Class Clf** | `nn.CrossEntropyLoss()` | `logits`: `(B, C)` `float32`, `target`: `(B,)` `int64` (`0..C-1`) | Expects **raw logits**, NOT `softmax`! Supports `label_smoothing=0.1` and `weight=` for class imbalance. |

### (b) Optimizers & Learning Rate Schedulers

* **`torch.optim.AdamW`**: The modern default optimizer for Transformers, CNNs, and MLPs. Unlike classic `Adam` (which couples L2 weight decay into adaptive momentum), `AdamW` **decouples weight decay**, applying $\theta \leftarrow \theta - \eta \lambda \theta$ directly.
* **Schedulers**:
  * `CosineAnnealingLR(optimizer, T_max=epochs)`: Smoothly decays LR along a cosine curve.
  * `OneCycleLR(optimizer, max_lr=1e-3, total_steps=...)`: Ramps LR up then anneals down ("super-convergence"); call `scheduler.step()` **per batch**, whereas `CosineAnnealingLR` is usually called **per epoch**.
* **Gradient Clipping**: `torch.nn.utils.clip_grad_norm_(model.parameters(), max_norm=1.0)` prevents exploding gradients in RNNs and deep Transformers.

---

## 6. The Canonical Training & Evaluation Loop

Every PyTorch training loop follows a strict 5-step rhythm per batch, and strictly separates `model.train()` from `model.eval()`:
* **`model.train()`**: Enables `Dropout` (randomly zeroes activations) and updates `BatchNorm` running mean/variance.
* **`model.eval()`**: Disables `Dropout` and freezes `BatchNorm` running statistics. **Always pair with `with torch.inference_mode():`!**

```python
import torch
import torch.nn as nn
from torch.utils.data import DataLoader, TensorDataset

torch.manual_seed(42)
device = torch.device("cuda" if torch.cuda.is_available() else "cpu")

# Synthetic binary classification data
X = torch.randn(600, 12)
y = ((X[:, 0] * 1.5 - X[:, 1] ** 2 + 0.5 * X[:, 2]) > 0).float()  # Shape: (600,)

train_loader = DataLoader(TensorDataset(X[:480], y[:480]), batch_size=32, shuffle=True)
val_loader = DataLoader(TensorDataset(X[480:], y[480:]), batch_size=64, shuffle=False)

model = nn.Sequential(
    nn.Linear(12, 64),
    nn.BatchNorm1d(64),
    nn.SiLU(),
    nn.Dropout(0.2),
    nn.Linear(64, 1),
).to(device)

criterion = nn.BCEWithLogitsLoss()
optimizer = torch.optim.AdamW(model.parameters(), lr=3e-3, weight_decay=1e-2)
scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=15)

for epoch in range(1, 16):
    # --- TRAIN PHASE ---
    model.train()
    train_loss = 0.0
    for bx, by in train_loader:
        bx, by = bx.to(device), by.to(device)
        optimizer.zero_grad(set_to_none=True)      # 1. Clear old gradients
        logits = model(bx).squeeze(-1)             # 2. Forward pass -> (B,)
        loss = criterion(logits, by)               # 3. Compute loss
        loss.backward()                            # 4. Backprop DAG
        nn.utils.clip_grad_norm_(model.parameters(), max_norm=1.0)
        optimizer.step()                           # 5. Update weights
        train_loss += loss.item() * bx.size(0)

    scheduler.step()

    # --- VALIDATION PHASE ---
    model.eval()
    val_loss, correct = 0.0, 0
    with torch.inference_mode():
        for bx, by in val_loader:
            bx, by = bx.to(device), by.to(device)
            logits = model(bx).squeeze(-1)
            val_loss += criterion(logits, by).item() * bx.size(0)
            preds = (torch.sigmoid(logits) >= 0.5).float()
            correct += int((preds == by).sum().item())

    if epoch in (1, 5, 10, 15):
        print(
            f"Epoch {epoch:2d} | Train Loss: {train_loss / 480:.4f} "
            f"| Val Loss: {val_loss / 120:.4f} | Val Acc: {correct / 120:.2%}"
        )
```

---

## 7. Convolutional Neural Networks (CNNs) & Residual Blocks

### (a) Description & I/O

* **`nn.Conv2d(in_channels, out_channels, kernel_size, stride=1, padding=1, bias=False)`**:
  * Input: `(B, C_in, H, W)`
  * Output: `(B, C_out, H_out, W_out)` where $H_{\text{out}} = \lfloor \frac{H + 2\cdot\text{padding} - \text{kernel\_size}}{\text{stride}} \rfloor + 1$.
  * Set `bias=False` when followed immediately by `nn.BatchNorm2d`, because BatchNorm's mean subtraction cancels any additive bias anyway!
* **`nn.AdaptiveAvgPool2d((1, 1))`**: Global Average Pooling—collapses any spatial resolution `(B, C, H, W)` to `(B, C, 1, 1)`, making the CNN resolution-agnostic before the final `nn.Linear` head.

### (b) Runnable Example: Mini-ResNet for `(B, 3, 32, 32)` Images

```python
import torch
import torch.nn as nn

class BasicResBlock(nn.Module):
    def __init__(self, in_c: int, out_c: int, stride: int = 1):
        super().__init__()
        self.conv1 = nn.Conv2d(in_c, out_c, kernel_size=3, stride=stride, padding=1, bias=False)
        self.bn1 = nn.BatchNorm2d(out_c)
        self.conv2 = nn.Conv2d(out_c, out_c, kernel_size=3, stride=1, padding=1, bias=False)
        self.bn2 = nn.BatchNorm2d(out_c)

        # Projection shortcut if spatial size or channel count changes
        self.shortcut = (
            nn.Sequential(
                nn.Conv2d(in_c, out_c, kernel_size=1, stride=stride, bias=False),
                nn.BatchNorm2d(out_c),
            )
            if (stride != 1 or in_c != out_c)
            else nn.Identity()
        )

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        out = torch.relu(self.bn1(self.conv1(x)))
        out = self.bn2(self.conv2(out))
        out = torch.relu(out + self.shortcut(x))
        return out


class MiniResNet(nn.Module):
    def __init__(self, num_classes: int = 10):
        super().__init__()
        self.stem = nn.Sequential(
            nn.Conv2d(3, 32, kernel_size=3, stride=1, padding=1, bias=False),
            nn.BatchNorm2d(32),
            nn.ReLU(inplace=True),
        )
        self.layer1 = BasicResBlock(32, 32, stride=1)
        self.layer2 = BasicResBlock(32, 64, stride=2)  # Downsamples 32x32 -> 16x16
        self.pool = nn.AdaptiveAvgPool2d((1, 1))
        self.fc = nn.Linear(64, num_classes)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        h = self.stem(x)
        h = self.layer1(h)
        h = self.layer2(h)
        h = self.pool(h).flatten(1)  # (B, 64, 1, 1) -> (B, 64)
        return self.fc(h)


dummy_imgs = torch.randn(8, 3, 32, 32)
cnn = MiniResNet(num_classes=10)
print("CNN Output Shape:", cnn(dummy_imgs).shape)  # (8, 10)
```

---

## 8. Transformers & Scaled Dot-Product Attention

### (a) Description & I/O

Transformers replace sequential recurrence with **Self-Attention**:
$$\text{Attention}(Q, K, V) = \text{softmax}\left(\frac{Q K^T}{\sqrt{d_k}}\right) V$$

* **Input**: Token IDs `(B, S)` `int64` $\to$ `nn.Embedding(vocab_size, d_model)` $\to$ `(B, S, d_model)` `float32`.
* **`F.scaled_dot_product_attention(q, k, v, is_causal=...)`**: PyTorch 2.0+ automatically dispatches to **FlashAttention-2** or **Memory-Efficient Attention** on CUDA GPUs, reducing attention memory from $O(S^2)$ to $O(S)$!
* **`nn.TransformerEncoderLayer(d_model, nhead, batch_first=True)`**: Always pass `batch_first=True` so tensors stay `(B, S, D)` instead of legacy `(S, B, D)`.

### (b) Runnable Example: Transformer Sequence Classifier

```python
import math
import torch
import torch.nn as nn

class SinusoidalPositionalEncoding(nn.Module):
    def __init__(self, d_model: int, max_len: int = 512):
        super().__init__()
        pe = torch.zeros(max_len, d_model)
        position = torch.arange(0, max_len, dtype=torch.float32).unsqueeze(1)
        div_term = torch.exp(torch.arange(0, d_model, 2).float() * (-math.log(10000.0) / d_model))
        pe[:, 0::2] = torch.sin(position * div_term)
        pe[:, 1::2] = torch.cos(position * div_term)
        self.register_buffer("pe", pe.unsqueeze(0))  # (1, max_len, d_model)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return x + self.pe[:, : x.size(1), :]


class TransformerClassifier(nn.Module):
    def __init__(self, vocab_size: int, d_model: int = 64, nhead: int = 4, num_layers: int = 2, num_classes: int = 2):
        super().__init__()
        self.embed = nn.Embedding(vocab_size, d_model, padding_idx=0)
        self.pos_enc = SinusoidalPositionalEncoding(d_model)
        enc_layer = nn.TransformerEncoderLayer(
            d_model=d_model, nhead=nhead, dim_feedforward=d_model * 4, dropout=0.1, batch_first=True, norm_first=True
        )
        self.encoder = nn.TransformerEncoder(enc_layer, num_layers=num_layers)
        self.head = nn.Linear(d_model, num_classes)

    def forward(self, token_ids: torch.Tensor) -> torch.Tensor:
        pad_mask = token_ids == 0  # True where padding exists: (B, S)
        x = self.pos_enc(self.embed(token_ids))
        h = self.encoder(x, src_key_padding_mask=pad_mask)
        # Masked mean pooling over non-pad tokens
        valid_mask = (~pad_mask).unsqueeze(-1).float()
        pooled = (h * valid_mask).sum(dim=1) / valid_mask.sum(dim=1).clamp(min=1e-6)
        return self.head(pooled)


tokens = torch.tensor([[12, 45, 7, 0, 0], [8, 19, 33, 41, 2]], dtype=torch.int64)
t_clf = TransformerClassifier(vocab_size=1000, num_classes=3)
print("Transformer Logits Shape:", t_clf(tokens).shape)  # (2, 3)
```

---

## 9. Mixed Precision (AMP), `torch.compile`, Saving & ONNX Export

### (a) Automatic Mixed Precision (`torch.amp`)

Modern GPUs (Tensor Cores) compute `float16` / `bfloat16` matrix multiplications **2x–4x faster** and use half the VRAM of `float32`.
* **`torch.amp.autocast(device_type=..., dtype=...)`**: Automatically runs MatMuls/Convs in `float16`/`bfloat16` while keeping numerically sensitive ops (`Softmax`, `LayerNorm`, `Loss`) in `float32`.
* **`torch.amp.GradScaler`**: Required for `float16` (not needed for `bfloat16` or CPU) to scale up small gradients so they don't underflow to zero in FP16 range.

### (b) `torch.compile`

`model = torch.compile(model)` (PyTorch 2.0+) uses TorchDynamo + Triton to fuse elementwise operations into single GPU kernels, often giving 20%–50% speedups with one line of code.

### (c) Saving (`state_dict`) & `torch.onnx.export`

* **Best Practice**: Save `model.state_dict()` (a Python `dict` of weight tensors), **not** `torch.save(model)` (which uses brittle `pickle` tied to exact file/class paths).
* **ONNX**: Export to `.onnx` so Java (`onnxruntime`), C++, or TensorRT can execute the model without Python.

```python
from pathlib import Path
import torch
import torch.nn as nn

model = nn.Sequential(nn.Linear(8, 32), nn.ReLU(), nn.Linear(32, 2))

# 1. Recommended Checkpoint Save/Load via state_dict
ckpt_path = Path("mlp_weights.pt")
torch.save({"model_state_dict": model.state_dict(), "epoch": 10}, ckpt_path)

ckpt = torch.load(ckpt_path, weights_only=True)  # Safe loading!
model.load_state_dict(ckpt["model_state_dict"])
ckpt_path.unlink(missing_ok=True)

# 2. ONNX Export
try:
    onnx_path = Path("mlp_model.onnx")
    dummy_input = torch.randn(1, 8)
    torch.onnx.export(
        model,
        dummy_input,
        str(onnx_path),
        input_names=["features"],
        output_names=["logits"],
        dynamic_axes={"features": {0: "batch_size"}, "logits": {0: "batch_size"}},
        opset_version=17,
    )
    print(f"Exported ONNX model ({onnx_path.stat().st_size} bytes)")
    onnx_path.unlink(missing_ok=True)
except Exception as exc:
    print(f"ONNX export skipped: {exc}")
```

---

## 10. Final Real-Time Project: End-to-End Residual Classifier with AMP, CosineAnnealingLR, Early Stopping & ONNX Export

This complete, runnable production training pipeline demonstrates:
1. Custom `Dataset` + `DataLoader` with train/val/test splits.
2. Residual Neural Network (`TabularResNet`) with `LayerNorm`, `GELU`, `Dropout`, and `AdamW`.
3. `torch.amp.autocast` + `GradScaler` mixed precision support (works seamlessly on both CPU and CUDA).
4. `CosineAnnealingLR` + **Early Stopping** + Best-Checkpoint `state_dict` restoration.
5. Hold-out test accuracy/F1 evaluation and **ONNX export** for cross-language deployment.

```python
"""
Production PyTorch Residual Classifier Pipeline
===============================================
Features: Dataset/DataLoader, Residual MLP, AdamW, CosineAnnealingLR,
AMP Mixed Precision, Early Stopping, Safe Checkpoint Restore & ONNX Export.
"""

from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

import numpy as np
import torch
import torch.nn as nn
from torch.utils.data import DataLoader, Dataset


# ---------------------------------------------------------------------------
# 1. Configuration
# ---------------------------------------------------------------------------
@dataclass(frozen=True)
class TrainConfig:
    n_samples: int = 2400
    n_features: int = 20
    num_classes: int = 3
    hidden_dim: int = 128
    batch_size: int = 64
    epochs: int = 35
    lr: float = 2e-3
    weight_decay: float = 1e-2
    patience: int = 7
    seed: int = 42


# ---------------------------------------------------------------------------
# 2. Synthetic Multi-Class Dataset & Standardization
# ---------------------------------------------------------------------------
class TabularTensorDataset(Dataset):
    def __init__(self, X: torch.Tensor, y: torch.Tensor):
        self.X = X
        self.y = y

    def __len__(self) -> int:
        return self.X.size(0)

    def __getitem__(self, idx: int) -> tuple[torch.Tensor, torch.Tensor]:
        return self.X[idx], self.y[idx]


def build_datasets(cfg: TrainConfig) -> tuple[DataLoader, DataLoader, DataLoader, torch.Tensor, torch.Tensor]:
    rng = np.random.default_rng(cfg.seed)
    X_np = rng.normal(0.0, 1.0, size=(cfg.n_samples, cfg.n_features)).astype(np.float32)

    # Non-linear 3-class decision boundary
    s0 = X_np[:, 0] ** 2 + X_np[:, 1] - 0.5 * X_np[:, 2]
    s1 = -X_np[:, 0] + np.sin(X_np[:, 3] * 2.0) + X_np[:, 4]
    s2 = 0.8 * X_np[:, 5] * X_np[:, 6] - X_np[:, 1]
    logits = np.stack([s0, s1, s2], axis=1) + rng.normal(0, 0.25, size=(cfg.n_samples, 3))
    y_np = np.argmax(logits, axis=1).astype(np.int64)

    n_train = int(0.70 * cfg.n_samples)
    n_val = int(0.15 * cfg.n_samples)

    X_tr, y_tr = torch.from_numpy(X_np[:n_train]), torch.from_numpy(y_np[:n_train])
    X_va, y_va = torch.from_numpy(X_np[n_train : n_train + n_val]), torch.from_numpy(y_np[n_train : n_train + n_val])
    X_te, y_te = torch.from_numpy(X_np[n_train + n_val :]), torch.from_numpy(y_np[n_train + n_val :])

    # Fit normalization stats ONLY on training split
    mean = X_tr.mean(dim=0, keepdim=True)
    std = X_tr.std(dim=0, keepdim=True).clamp(min=1e-6)
    X_tr = (X_tr - mean) / std
    X_va = (X_va - mean) / std
    X_te = (X_te - mean) / std

    train_loader = DataLoader(TabularTensorDataset(X_tr, y_tr), batch_size=cfg.batch_size, shuffle=True)
    val_loader = DataLoader(TabularTensorDataset(X_va, y_va), batch_size=cfg.batch_size, shuffle=False)
    test_loader = DataLoader(TabularTensorDataset(X_te, y_te), batch_size=cfg.batch_size, shuffle=False)
    return train_loader, val_loader, test_loader, mean, std


# ---------------------------------------------------------------------------
# 3. Residual Neural Network Architecture
# ---------------------------------------------------------------------------
class ResBlock(nn.Module):
    def __init__(self, dim: int, dropout: float = 0.15):
        super().__init__()
        self.net = nn.Sequential(
            nn.LayerNorm(dim),
            nn.Linear(dim, dim),
            nn.GELU(),
            nn.Dropout(dropout),
            nn.Linear(dim, dim),
            nn.Dropout(dropout),
        )

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return x + self.net(x)


class ProductionResNet(nn.Module):
    def __init__(self, in_features: int, hidden_dim: int, num_classes: int):
        super().__init__()
        self.stem = nn.Sequential(nn.Linear(in_features, hidden_dim), nn.GELU())
        self.blocks = nn.Sequential(ResBlock(hidden_dim), ResBlock(hidden_dim))
        self.norm = nn.LayerNorm(hidden_dim)
        self.head = nn.Linear(hidden_dim, num_classes)

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        h = self.stem(x)
        h = self.blocks(h)
        return self.head(self.norm(h))


# ---------------------------------------------------------------------------
# 4. Evaluation Helper
# ---------------------------------------------------------------------------
@torch.inference_mode()
def evaluate(model: nn.Module, loader: DataLoader, criterion: nn.Module, device: torch.device) -> tuple[float, float]:
    model.eval()
    total_loss, correct, total = 0.0, 0, 0
    for bx, by in loader:
        bx, by = bx.to(device, non_blocking=True), by.to(device, non_blocking=True)
        logits = model(bx)
        loss = criterion(logits, by)
        total_loss += loss.item() * bx.size(0)
        correct += int((logits.argmax(dim=1) == by).sum().item())
        total += bx.size(0)
    return total_loss / total, correct / total


# ---------------------------------------------------------------------------
# 5. Main Training, Early Stopping, Checkpoint & ONNX Export
# ---------------------------------------------------------------------------
def main() -> None:
    cfg = TrainConfig()
    torch.manual_seed(cfg.seed)
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    use_amp = device.type == "cuda"
    print(f"Training ProductionResNet on {device} (AMP={use_amp})")

    train_loader, val_loader, test_loader, _, _ = build_datasets(cfg)
    model = ProductionResNet(cfg.n_features, cfg.hidden_dim, cfg.num_classes).to(device)

    criterion = nn.CrossEntropyLoss(label_smoothing=0.05)
    optimizer = torch.optim.AdamW(model.parameters(), lr=cfg.lr, weight_decay=cfg.weight_decay)
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=cfg.epochs)
    scaler = torch.amp.GradScaler("cuda", enabled=use_amp)

    ckpt_path = Path("best_resnet_checkpoint.pt")
    best_val_loss = float("inf")
    patience_counter = 0

    for epoch in range(1, cfg.epochs + 1):
        model.train()
        train_loss, train_total = 0.0, 0

        for bx, by in train_loader:
            bx, by = bx.to(device, non_blocking=True), by.to(device, non_blocking=True)
            optimizer.zero_grad(set_to_none=True)

            with torch.amp.autocast(device_type=device.type, enabled=use_amp):
                logits = model(bx)
                loss = criterion(logits, by)

            scaler.scale(loss).backward()
            scaler.unscale_(optimizer)
            nn.utils.clip_grad_norm_(model.parameters(), max_norm=1.0)
            scaler.step(optimizer)
            scaler.update()

            train_loss += loss.item() * bx.size(0)
            train_total += bx.size(0)

        scheduler.step()
        val_loss, val_acc = evaluate(model, val_loader, criterion, device)

        if val_loss < best_val_loss:
            best_val_loss = val_loss
            patience_counter = 0
            torch.save({"model_state_dict": model.state_dict(), "epoch": epoch, "val_acc": val_acc}, ckpt_path)
        else:
            patience_counter += 1

        if epoch % 5 == 0 or epoch == 1:
            print(
                f"Epoch {epoch:2d}/{cfg.epochs} | Train Loss: {train_loss / train_total:.4f} "
                f"| Val Loss: {val_loss:.4f} | Val Acc: {val_acc:.2%}"
            )

        if patience_counter >= cfg.patience:
            print(f"Early stopping triggered at epoch {epoch}!")
            break

    # Restore best weights safely
    best_ckpt = torch.load(ckpt_path, weights_only=True, map_location=device)
    model.load_state_dict(best_ckpt["model_state_dict"])
    test_loss, test_acc = evaluate(model, test_loader, criterion, device)
    print(f"\nRestored Best Epoch {best_ckpt['epoch']} | Hold-Out Test Loss: {test_loss:.4f} | Test Acc: {test_acc:.2%}")

    # Export to ONNX for Java / C++ serving
    try:
        onnx_path = Path("production_resnet.onnx")
        model_cpu = model.to("cpu").eval()
        dummy = torch.randn(1, cfg.n_features)
        torch.onnx.export(
            model_cpu,
            dummy,
            str(onnx_path),
            input_names=["features"],
            output_names=["class_logits"],
            dynamic_axes={"features": {0: "batch_size"}, "class_logits": {0: "batch_size"}},
            opset_version=17,
        )
        print(f"ONNX export succeeded: {onnx_path} ({onnx_path.stat().st_size:,} bytes)")
        onnx_path.unlink(missing_ok=True)
    except Exception as exc:
        print(f"ONNX export skipped: {exc}")

    ckpt_path.unlink(missing_ok=True)


if __name__ == "__main__":
    main()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 21: Scikit-Learn & Gradient Boosting](21_scikit_learn_and_gradient_boosting.md) | [➡️ Module 23: Computer Vision (OpenCV & Pillow)](23_computer_vision_opencv_and_pillow.md) |
| :--- | :--- | :--- |


---

## 8. Deep Technical Internals: Tensor Memory, Autograd DAG, AMP, `torch.compile` & DDP

### 8.1 `torch.Tensor` Storage, Strides & the CUDA Caching Allocator

A `torch.Tensor` is a lightweight metadata header (`size`, `stride`, `storage_offset`, `dtype`, `device`) pointing to an underlying 1D contiguous buffer (`UntypedStorage`):

- **Zero-Copy Views:** `t.transpose(0, 1)`, `t[:, ::2]`, and `t.view(...)` do **not** copy data; they return a new `Tensor` header sharing the exact same `data_ptr()` with modified `stride()`.
- **Contiguity (`view()` vs. `reshape()`):** `view()` requires the tensor's strides to be compatible with row-major (C-order) memory layout (`t.is_contiguous() == True`). Calling `view()` on a transposed tensor raises `RuntimeError: view size is not compatible with input tensor's size and stride`. `reshape()` returns a view when contiguous, or silently allocates a contiguous copy when non-contiguous.
- **CUDA Caching Allocator (`CUDACachingAllocator`):** Calling raw `cudaMalloc` / `cudaFree` per tensor is globally synchronizing across GPU streams and catastrophically slow. PyTorch instead grabs large blocks from the driver once and manages a block pool in Python-process memory:
  - `torch.cuda.memory_allocated()`: Bytes actively held by live `Tensor` objects.
  - `torch.cuda.memory_reserved()`: Total bytes held by PyTorch's caching allocator (what `nvidia-smi` reports).
  - **`empty_cache()` Myth:** Calling `torch.cuda.empty_cache()` inside a training loop does **not** free leaked tensors (only unreferenced cached blocks), slows down training by forcing `cudaFree`/`cudaMalloc` round-trips, and only helps when sharing a GPU with *other OS processes*. To fix fragmentation OOMs, set `PYTORCH_CUDA_ALLOC_CONF=expandable_segments:True`.

### 8.2 Autograd Dynamic DAG, `grad_fn`, and `no_grad()` vs. `inference_mode()`

PyTorch builds a **Directed Acyclic Graph (DAG)** dynamically on every forward pass:
- Leaf tensors with `requires_grad=True` (e.g., `nn.Parameter`) have `grad_fn = None` and accumulate gradients into `.grad` via an `AccumulateGrad` node.
- Intermediate tensors created by operations hold `grad_fn` pointers (e.g., `<AddBackward0>`, `<MmBackward0>`), storing references to inputs needed for the chain rule (`saved_tensors`).
- **In-Place Version Counter:** Every tensor tracks a `_version` counter. Modifying a tensor in-place (`x.add_(1)` or `x[0] = 0`) after it was saved for backward increments `_version` and triggers `RuntimeError: one of the variables needed for gradient computation has been modified by an inplace operation`.

| Context Manager | Disables Autograd Graph | Disables Version Counter | Disables View Tracking | Use Case |
| :--- | :--- | :--- | :--- | :--- |
| Default | No | No | No | Training forward pass |
| `torch.no_grad()` | Yes | No | No | Validation / when tensors may later enter autograd |
| `torch.inference_mode()` | Yes | Yes | Yes | **Fastest** production serving (tensors cannot be used in autograd later) |

### 8.3 `DataLoader` Pipeline: `num_workers`, `pin_memory`, and `persistent_workers`

- **`pin_memory=True`:** Allocates DataLoader output batches in **page-locked (pinned) host RAM**, enabling the GPU's DMA engine to copy host-to-device asynchronously via `batch.to(device, non_blocking=True)` while the GPU computes the previous batch.
- **`num_workers > 0`:** Spawns worker subprocesses. Always set `persistent_workers=True` when `num_workers > 0` so workers are not torn down and re-forked at every epoch boundary.
- **CPU Oversubscription Trap:** Each worker inherits OpenMP/MKL threads unless controlled. If `num_workers=8` and `torch.get_num_threads()=16`, 128 threads fight for CPU cores. Set `OMP_NUM_THREADS=1` when using multi-worker DataLoaders.

### 8.4 Automatic Mixed Precision (AMP): FP16 vs. BF16 & `GradScaler`

| Format | Sign | Exponent Bits | Mantissa Bits | Dynamic Range | Needs `GradScaler`? | Hardware |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **FP32** | 1 | 8 | 23 | $\sim 10^{-38}$ to $10^{38}$ | No | All CPUs/GPUs |
| **FP16** | 1 | 5 | 10 | $\sim 6 \times 10^{-8}$ to $65,504$ | **Yes** (underflows small grads) | Turing / Volta+ |
| **BF16** | 1 | 8 | 7 | Same as FP32 ($\sim 10^{38}$) | **No** (same exponent as FP32) | Ampere (A100/RTX 30xx)+ |

**Critical `GradScaler` + Gradient Clipping Order:**
1. `scaler.scale(loss).backward()` (multiplies gradients by $S$, e.g., $2^{16}$, to prevent FP16 underflow).
2. `scaler.unscale_(optimizer)` (divides gradients by $S$ *before* clipping!).
3. `torch.nn.utils.clip_grad_norm_(model.parameters(), max_norm=1.0)`.
4. `scaler.step(optimizer)` (skips step if `inf`/`nan` detected) + `scaler.update()`.

### 8.5 `torch.compile()` Internals (TorchDynamo + AOTAutograd + Inductor)

`torch.compile(model)` accelerates models without rewriting them:
1. **TorchDynamo:** Hooks CPython's frame evaluation API (`PEP 523`) to trace Python bytecode into an FX Graph. Unsupported Python constructs (e.g., `print()`, `.item()`, data-dependent `if` branches) cause **graph breaks**, splitting one fast graph into multiple smaller ones.
2. **AOTAutograd:** Ahead-of-time captures both forward and backward graphs before execution.
3. **TorchInductor:** Compiles the FX Graph into fused **Triton** GPU kernels (or C++/OpenMP on CPU), eliminating intermediate global GPU memory reads/writes (the #1 bottleneck for elementwise ops like `LayerNorm`, `GELU`, `Dropout`).

### 8.6 `DistributedDataParallel` (DDP) & `ONNX` Export

- **DDP vs. `DataParallel`:** Never use single-process `nn.DataParallel` (GIL contention + unbalanced GPU 0 memory). `DistributedDataParallel` runs 1 process per GPU (`torchrun --nproc_per_node=N`), overlaps backward computation with **Ring-AllReduce** gradient bucket synchronization, and requires `sampler.set_epoch(epoch)` on `DistributedSampler` so each epoch shuffles differently.
- **ONNX Export:** `torch.onnx.export` traces a static execution path (or uses `dynamo=True` in PyTorch 2.x). Always pass `dynamic_axes={"input": {0: "batch_size"}}`, call `model.eval()` first (to freeze `BatchNorm`/`Dropout`), and verify numerical parity against `onnxruntime.InferenceSession` within `atol=1e-4`.

---

## 9. Complete API & Hyperparameter Reference Tables

### 9.1 Core PyTorch Training, AMP & Compilation API

| API / Flag | Purpose | Production Guidance |
| :--- | :--- | :--- |
| `torch.set_float32_matmul_precision("high")` | Enables TF32 on Ampere+ GPUs for FP32 matmuls | ~2-3x faster FP32 linear/conv layers with negligible precision loss |
| `torch.amp.autocast("cuda", dtype=torch.bfloat16)` | Runs eligible ops (Linear, Conv, MatMul) in BF16 | Prefer `bfloat16` over `float16` on Ampere+ (no `GradScaler` needed) |
| `torch.amp.GradScaler("cuda", enabled=...)` | Dynamic loss scaling for FP16 | Set `enabled=(dtype == torch.float16)` |
| `optimizer.zero_grad(set_to_none=True)` | Clears gradients by setting `.grad = None` | Saves memory bandwidth vs. zeroing tensors (`set_to_none=True` is default in 2.0+) |
| `torch.nn.utils.clip_grad_norm_(params, 1.0)` | Clips global L2 gradient norm | Prevents exploding gradients in Transformers/RNNs; call *after* `scaler.unscale_()` |
| `torch.compile(model, mode="reduce-overhead")` | Inductor + CUDA Graphs | Best for small/medium static-shape models; use `"default"` for dynamic shapes |
| `torch.load(path, weights_only=True, map_location=...)` | Safe deserialization without arbitrary `pickle` RCE | Always set `weights_only=True` in production |
| `DataLoader(..., pin_memory=True, persistent_workers=True)` | Fast async CPU->GPU batch pipeline | Pair with `batch.to(device, non_blocking=True)` |

### 9.2 Optimizers & Learning Rate Schedulers

| Component | Key Parameters | Typical Values / Notes |
| :--- | :--- | :--- |
| `torch.optim.AdamW` | `lr`, `betas=(0.9, 0.999)`, `weight_decay=0.01` | Decouples weight decay from adaptive moment; **exclude biases & LayerNorm** from `weight_decay` |
| `torch.optim.SGD` | `lr`, `momentum=0.9`, `nesterov=True`, `weight_decay=1e-4` | Still strong for CNNs/ResNets with cosine schedule |
| `CosineAnnealingLR` | `T_max`, `eta_min=1e-6` | Smooth decay to near-zero; pair with linear warmup (`LinearLR` + `SequentialLR`) |
| `OneCycleLR` | `max_lr`, `total_steps`, `pct_start=0.1` | Step **per batch** (not per epoch!); enables super-convergence |
| `ReduceLROnPlateau` | `mode="min"`, `factor=0.5`, `patience=3` | Step with validation loss (`scheduler.step(val_loss)`) |

---

## 10. Production War Room: 6 Real-World RCAs

### RCA 1: GPU Memory Leak Across Epochs (`loss` Tensor Stored in List)
- **Symptom:** Training ran smoothly for 3 epochs, then crashed with `CUDA out of memory` on epoch 4 despite fixed batch size.
- **Root Cause:** Code appended raw `loss` (`losses.append(loss)`) instead of `losses.append(loss.item())` to a logging list. Because `loss` holds a reference to the entire Autograd computation graph (`grad_fn` -> activations), Python's GC could never free any batch's activations.
- **Fix:** Changed to `total_loss += loss.detach().item()`.
- **Prevention:** Never store tensors with `requires_grad=True` or `grad_fn` in Python containers across steps.

### RCA 2: `model.eval()` Forgotten + `torch.no_grad()` Omitted in Serving
- **Symptom:** Production API latency spiked 3x and predictions were non-deterministic for identical inputs.
- **Root Cause:** `model.eval()` was never called (leaving `Dropout` active and `BatchNorm` updating running stats from single-item inference requests), and `torch.inference_mode()` was omitted (building Autograd graphs on every request).
- **Fix:** Wrapped serving endpoint in `model.eval()` at startup and `with torch.inference_mode():` per request.
- **Prevention:** Add an integration test asserting deterministic outputs across repeated calls and `y.grad_fn is None`.

### RCA 3: NaN Loss in Mixed Precision (Unscaled `clip_grad_norm_` + `float16`)
- **Symptom:** Switching to FP16 AMP caused weights to become `NaN` within 50 steps.
- **Root Cause:** `clip_grad_norm_` was called *before* `scaler.unscale_(optimizer)`, clipping gradients against the $65536\times$ scaled norm, and `Softmax` over masked `-1e9` attention logits overflowed FP16 max (`65504`).
- **Fix:** Called `scaler.unscale_(optimizer)` before `clip_grad_norm_`, used `-1e4` (or `torch.finfo(x.dtype).min`) for attention masks, or switched to `bfloat16`.
- **Prevention:** Use `torch.autograd.set_detect_anomaly(True)` in debug tests on 10-step smoke runs.

### RCA 4: `DataLoader` `num_workers=8` Slower Than `num_workers=0`
- **Symptom:** Increasing `num_workers` from `0` to `8` on a 16-core machine increased epoch time from 18s to 55s and spiked CPU load to 100%.
- **Root Cause:** Each of the 8 worker processes spawned 16 OpenMP/MKL threads (128 threads total) during NumPy/Pillow transforms, causing severe thread thrashing.
- **Fix:** Set `OMP_NUM_THREADS=1` and `MKL_NUM_THREADS=1` in worker env / `worker_init_fn` (`torch.set_num_threads(1)`), and enabled `persistent_workers=True`.
- **Prevention:** Profile DataLoader throughput (`items/sec`) with `num_workers` sweep `[0, 2, 4, 8]`.

### RCA 5: `DistributedDataParallel` Identical Batches on All GPUs
- **Symptom:** Scaling from 1 GPU to 4 GPUs with DDP trained 4x faster per step, but validation accuracy matched 1-GPU training with 1/4th the data.
- **Root Cause:** `DataLoader` used default `shuffle=True` without `DistributedSampler`, or `DistributedSampler` was used without calling `sampler.set_epoch(epoch)`—causing every rank or every epoch to see the exact same data order.
- **Fix:** Passed `DistributedSampler(dataset, shuffle=True)` (`shuffle=False` on `DataLoader`) and called `sampler.set_epoch(epoch)` at the top of every epoch loop.
- **Prevention:** Log `hash(batch_ids)` per rank on epoch 0 and epoch 1 in DDP smoke tests.

### RCA 6: `torch.compile()` Recompilation Storm on Variable Sequence Lengths
- **Symptom:** Enabling `torch.compile(model)` on an NLP classifier made the first 500 requests take 4 seconds each instead of 15 ms.
- **Root Cause:** Every incoming batch had a slightly different padded sequence length `L`, triggering TorchDynamo to recompile a brand-new Triton kernel for each `(B, L)` shape until hitting `cache_size_limit`.
- **Fix:** Padded sequences to power-of-2 / bucketed lengths (e.g., `64, 128, 256, 512`) or compiled with `dynamic=True`.
- **Prevention:** Monitor `torch._dynamo.utils.compile_times()` and `TORCH_LOGS="recompiles"` in staging.


---

## 11. 16 Technical Deep-Dive Scenarios (Heavily Commented Runnable Code)

```python
"""
Module 22 Deep-Dive Scenarios (1-16):
Self-contained, runnable PyTorch internals demonstrations covering Tensor strides,
Autograd DAGs, custom autograd.Function, AMP, hooks, AdamW weight-decay filtering,
KV/activation memory, DataLoader worker seeding, and ONNX parity verification.
"""
from __future__ import annotations

import os
import tempfile
from pathlib import Path
import torch
import torch.nn as nn
import torch.nn.functional as F
from torch.utils.data import DataLoader, TensorDataset


# ---------------------------------------------------------------------------
# Scenario 1: Tensor Storage, Strides, Zero-Copy Views & view() vs reshape()
# ---------------------------------------------------------------------------
def scenario_01_tensor_storage_and_strides() -> None:
    x = torch.arange(12, dtype=torch.float32).reshape(3, 4)
    xt = x.t()  # Zero-copy transpose: swaps shape and stride
    assert x.data_ptr() == xt.data_ptr()
    assert x.is_contiguous() and not xt.is_contiguous()

    # xt.view(12) would raise RuntimeError; reshape() copies only when non-contiguous
    flat = xt.reshape(12)
    print(f"[S01] x.stride={x.stride()} | xt.stride={xt.stride()} | same_ptr_view={x.data_ptr() == xt.data_ptr()} | flat.ptr==x.ptr? {flat.data_ptr() == x.data_ptr()}")


# ---------------------------------------------------------------------------
# Scenario 2: Inspecting Autograd DAG (grad_fn, next_functions, AccumulateGrad)
# ---------------------------------------------------------------------------
def scenario_02_autograd_dag_inspection() -> None:
    w = torch.tensor([[2.0, -1.0]], requires_grad=True)
    x = torch.tensor([[3.0], [4.0]])
    b = torch.tensor([1.0], requires_grad=True)

    y = w @ x + b  # AddBackward0 -> MmBackward0 + AccumulateGrad(b)
    loss = y.pow(2).sum()
    print(f"[S02] loss.grad_fn={type(loss.grad_fn).__name__} -> next={ [type(f[0]).__name__ for f in loss.grad_fn.next_functions] }")
    loss.backward()
    print(f"[S02] dL/dw={w.grad.tolist()}, dL/db={b.grad.tolist()}")


# ---------------------------------------------------------------------------
# Scenario 3: In-Place Modification Version Counter Trap & Safe Fix
# ---------------------------------------------------------------------------
def scenario_03_inplace_version_counter() -> None:
    x = torch.tensor([2.0, 3.0], requires_grad=True)
    y = x * 2.0
    z = y * y  # Saves y for backward; y._version is recorded
    try:
        y.add_(1.0)  # Increments y._version -> breaks backward!
        z.sum().backward()
    except RuntimeError as exc:
        print(f"[S03] Caught expected in-place error: {str(exc)[:72]}...")

    # Safe out-of-place pattern
    x2 = torch.tensor([2.0, 3.0], requires_grad=True)
    y2 = x2 * 2.0
    z2 = y2 * y2
    y2_next = y2 + 1.0  # New tensor; original y2 untouched
    (z2 + y2_next).sum().backward()
    print(f"[S03] Safe out-of-place grad={x2.grad.tolist()}")


# ---------------------------------------------------------------------------
# Scenario 4: Custom torch.autograd.Function (Straight-Through Estimator)
# ---------------------------------------------------------------------------
class StraightThroughSign(torch.autograd.Function):
    """Forward: sign(x) in {-1, +1}. Backward: identity gradient clamped to [-1, 1]."""

    @staticmethod
    def forward(ctx, x: torch.Tensor) -> torch.Tensor:
        ctx.save_for_backward(x)
        return torch.where(x >= 0, 1.0, -1.0)

    @staticmethod
    def backward(ctx, grad_output: torch.Tensor) -> torch.Tensor:
        (x,) = ctx.saved_tensors
        mask = (x.abs() <= 1.0).to(grad_output.dtype)
        return grad_output * mask


def scenario_04_custom_autograd_ste() -> None:
    x = torch.tensor([-1.5, -0.4, 0.3, 2.0], requires_grad=True)
    y = StraightThroughSign.apply(x)
    y.sum().backward()
    print(f"[S04] STE forward={y.tolist()} | backward grad={x.grad.tolist()}")


# ---------------------------------------------------------------------------
# Scenario 5: torch.no_grad() vs torch.inference_mode() Behavior
# ---------------------------------------------------------------------------
def scenario_05_no_grad_vs_inference_mode() -> None:
    layer = nn.Linear(4, 2)
    inp = torch.randn(2, 4)

    with torch.no_grad():
        out_ng = layer(inp)
    with torch.inference_mode():
        out_im = layer(inp)

    assert out_ng.grad_fn is None and out_im.grad_fn is None
    # inference_mode tensors cannot participate in autograd even after exiting context
    try:
        out_im.clone().requires_grad_(True)
    except RuntimeError as exc:
        print(f"[S05] inference_mode tensor guard: {str(exc)[:68]}...")


# ---------------------------------------------------------------------------
# Scenario 6: AMP Autocast + GradScaler + Unscale Before Gradient Clipping
# ---------------------------------------------------------------------------
def scenario_06_amp_and_grad_clipping() -> None:
    device = "cuda" if torch.cuda.is_available() else "cpu"
    dtype = torch.float16 if device == "cuda" else torch.bfloat16
    model = nn.Sequential(nn.Linear(16, 32), nn.GELU(), nn.Linear(32, 4)).to(device)
    opt = torch.optim.AdamW(model.parameters(), lr=1e-3)
    scaler = torch.amp.GradScaler(device, enabled=(device == "cuda" and dtype == torch.float16))

    x = torch.randn(8, 16, device=device)
    y = torch.randint(0, 4, (8,), device=device)

    opt.zero_grad(set_to_none=True)
    with torch.amp.autocast(device_type=device, dtype=dtype):
        logits = model(x)
        loss = F.cross_entropy(logits, y)

    scaler.scale(loss).backward()
    scaler.unscale_(opt)  # Mandatory before clip_grad_norm_!
    total_norm = torch.nn.utils.clip_grad_norm_(model.parameters(), max_norm=1.0)
    scaler.step(opt)
    scaler.update()
    print(f"[S06] AMP ({device}/{dtype}) loss={loss.item():.4f} | grad_norm={float(total_norm):.4f}")


# ---------------------------------------------------------------------------
# Scenario 7: AdamW Parameter Grouping (Exclude Bias & LayerNorm from Decay)
# ---------------------------------------------------------------------------
def scenario_07_adamw_param_groups() -> None:
    model = nn.Sequential(nn.Linear(16, 32), nn.LayerNorm(32), nn.ReLU(), nn.Linear(32, 2))
    decay, no_decay = [], []
    for name, param in model.named_parameters():
        if not param.requires_grad:
            continue
        if param.ndim < 2 or "bias" in name or "LayerNorm" in name:
            no_decay.append(param)
        else:
            decay.append(param)

    opt = torch.optim.AdamW([
        {"params": decay, "weight_decay": 0.05},
        {"params": no_decay, "weight_decay": 0.0},
    ], lr=3e-4)
    print(f"[S07] Decay tensors={len(decay)} (wd=0.05) | No-decay tensors={len(no_decay)} (wd=0.0)")


# ---------------------------------------------------------------------------
# Scenario 8: Gradient Accumulation Equivalence Check
# ---------------------------------------------------------------------------
def scenario_08_gradient_accumulation() -> None:
    torch.manual_seed(0)
    model_full = nn.Linear(8, 2, bias=False)
    model_acc = nn.Linear(8, 2, bias=False)
    model_acc.load_state_dict(model_full.state_dict())

    x = torch.randn(16, 8)
    y = torch.randint(0, 2, (16,))

    # Full batch of 16
    F.cross_entropy(model_full(x), y).backward()

    # 4 micro-batches of 4 with loss / 4
    accum_steps = 4
    for i in range(accum_steps):
        sl = slice(i * 4, (i + 1) * 4)
        loss = F.cross_entropy(model_acc(x[sl]), y[sl]) / accum_steps
        loss.backward()

    max_diff = (model_full.weight.grad - model_acc.weight.grad).abs().max().item()
    print(f"[S08] Full-batch vs 4x4 micro-batch grad max_diff={max_diff:.2e}")


# ---------------------------------------------------------------------------
# Scenario 9: Forward Hooks for Activation Norm & Dead-ReLU Telemetry
# ---------------------------------------------------------------------------
def scenario_09_forward_hooks_telemetry() -> None:
    model = nn.Sequential(nn.Linear(16, 32), nn.ReLU(), nn.Linear(32, 4))
    stats: dict[str, tuple[float, float]] = {}

    def make_hook(name: str):
        def _hook(_mod, _inp, out: torch.Tensor) -> None:
            dead_frac = (out == 0).float().mean().item()
            stats[name] = (out.norm().item(), dead_frac)
        return _hook

    handles = [m.register_forward_hook(make_hook(f"layer_{i}_{type(m).__name__}")) for i, m in enumerate(model)]
    _ = model(torch.randn(32, 16))
    for h in handles:
        h.remove()  # Always remove hooks to prevent memory leaks!
    print(f"[S09] Hook telemetry: { {k: (round(v[0], 2), round(v[1], 2)) for k, v in stats.items()} }")


# ---------------------------------------------------------------------------
# Scenario 10: SequentialLR (Linear Warmup + Cosine Annealing)
# ---------------------------------------------------------------------------
def scenario_10_warmup_cosine_scheduler() -> None:
    model = nn.Linear(4, 2)
    opt = torch.optim.AdamW(model.parameters(), lr=1e-3)
    warmup = torch.optim.lr_scheduler.LinearLR(opt, start_factor=0.1, total_iters=5)
    cosine = torch.optim.lr_scheduler.CosineAnnealingLR(opt, T_max=15, eta_min=1e-5)
    sched = torch.optim.lr_scheduler.SequentialLR(opt, schedulers=[warmup, cosine], milestones=[5])

    lrs = []
    for _ in range(20):
        lrs.append(round(opt.param_groups[0]["lr"], 6))
        opt.step()
        sched.step()
    print(f"[S10] LR schedule (steps 0, 4, 5, 19): {[lrs[0], lrs[4], lrs[5], lrs[19]]}")


# ---------------------------------------------------------------------------
# Scenario 11: Deterministic DataLoader Seeding & Worker Init Function
# ---------------------------------------------------------------------------
def scenario_11_deterministic_dataloader() -> None:
    import random
    import numpy as np

    def seed_worker(worker_id: int) -> None:
        worker_seed = torch.initial_seed() % (2 ** 32)
        np.random.seed(worker_seed)
        random.seed(worker_seed)
        torch.set_num_threads(1)  # Prevent OpenMP oversubscription

    ds = TensorDataset(torch.arange(20).unsqueeze(1).float(), torch.arange(20))
    g1 = torch.Generator().manual_seed(1234)
    g2 = torch.Generator().manual_seed(1234)

    dl1 = DataLoader(ds, batch_size=5, shuffle=True, generator=g1, worker_init_fn=seed_worker)
    dl2 = DataLoader(ds, batch_size=5, shuffle=True, generator=g2, worker_init_fn=seed_worker)
    b1 = [y.tolist() for _, y in dl1]
    b2 = [y.tolist() for _, y in dl2]
    assert b1 == b2
    print(f"[S11] Deterministic DataLoader epoch batches identical: {b1[0]}")


# ---------------------------------------------------------------------------
# Scenario 12: Packed Variable-Length Sequences (pack_padded_sequence)
# ---------------------------------------------------------------------------
def scenario_12_packed_rnn_sequences() -> None:
    rnn = nn.GRU(input_size=8, hidden_size=12, batch_first=True)
    # Batch of 3 sequences with true lengths [5, 3, 2] padded to 5
    padded = torch.randn(3, 5, 8)
    lengths = torch.tensor([5, 3, 2])
    packed = nn.utils.rnn.pack_padded_sequence(padded, lengths, batch_first=True, enforce_sorted=True)
    _, h_n = rnn(packed)
    print(f"[S12] Packed GRU final hidden shape={tuple(h_n.shape)} (no padding contamination)")


# ---------------------------------------------------------------------------
# Scenario 13: torch.compile() Graph-Break Detection & Fallback
# ---------------------------------------------------------------------------
def scenario_13_torch_compile_check() -> None:
    model = nn.Sequential(nn.Linear(16, 32), nn.SiLU(), nn.Linear(32, 4))
    x = torch.randn(4, 16)
    try:
        compiled = torch.compile(model, backend="eager")  # "inductor" on Linux/CUDA
        out = compiled(x)
        print(f"[S13] torch.compile eager-backend output shape={tuple(out.shape)}")
    except Exception as exc:
        print(f"[S13] torch.compile skipped in this env: {exc}")


# ---------------------------------------------------------------------------
# Scenario 14: Safe Checkpoint Save/Load (weights_only=True + RNG State)
# ---------------------------------------------------------------------------
def scenario_14_safe_checkpointing() -> None:
    model = nn.Linear(8, 2)
    opt = torch.optim.AdamW(model.parameters(), lr=1e-3)
    with tempfile.TemporaryDirectory() as tmp:
        ckpt_path = Path(tmp) / "ckpt.pt"
        torch.save({
            "epoch": 7,
            "model_state_dict": model.state_dict(),
            "optimizer_state_dict": opt.state_dict(),
        }, ckpt_path)

        # weights_only=True blocks arbitrary pickle code execution
        loaded = torch.load(ckpt_path, weights_only=True, map_location="cpu")
        model.load_state_dict(loaded["model_state_dict"])
        print(f"[S14] Safely loaded checkpoint epoch={loaded['epoch']} with weights_only=True")


# ---------------------------------------------------------------------------
# Scenario 15: ONNX Export + Numerical Parity Check with onnxruntime
# ---------------------------------------------------------------------------
def scenario_15_onnx_parity() -> None:
    model = nn.Sequential(nn.Linear(8, 16), nn.ReLU(), nn.Linear(16, 3)).eval()
    dummy = torch.randn(2, 8)
    with torch.inference_mode():
        pt_out = model(dummy).numpy()

    with tempfile.TemporaryDirectory() as tmp:
        onnx_path = Path(tmp) / "mlp.onnx"
        try:
            torch.onnx.export(
                model, dummy, str(onnx_path),
                input_names=["x"], output_names=["logits"],
                dynamic_axes={"x": {0: "batch"}, "logits": {0: "batch"}},
                opset_version=17,
            )
            import onnxruntime as ort
            sess = ort.InferenceSession(str(onnx_path), providers=["CPUExecutionProvider"])
            ort_out = sess.run(["logits"], {"x": dummy.numpy()})[0]
            max_diff = float(abs(pt_out - ort_out).max())
            print(f"[S15] ONNX parity verified | max_diff={max_diff:.2e}")
        except Exception as exc:
            print(f"[S15] ONNX runtime check skipped: {exc}")


# ---------------------------------------------------------------------------
# Scenario 16: TorchScript Export & Model Parameter / Memory Footprint Audit
# ---------------------------------------------------------------------------
def scenario_16_model_footprint_audit() -> None:
    model = nn.TransformerEncoderLayer(d_model=64, nhead=4, dim_feedforward=256, batch_first=True)
    total_params = sum(p.numel() for p in model.parameters())
    trainable_params = sum(p.numel() for p in model.parameters() if p.requires_grad)
    param_bytes = sum(p.numel() * p.element_size() for p in model.parameters())
    # AdamW stores param + grad + m (fp32) + v (fp32) ~ 4x param_bytes in FP32
    est_adamw_mb = (param_bytes * 4) / (1024 ** 2)
    print(f"[S16] Params={total_params:,} (trainable={trainable_params:,}) | Weights={param_bytes/1024:.1f} KB | Est. AdamW state={est_adamw_mb:.2f} MB")


if __name__ == "__main__":
    scenario_01_tensor_storage_and_strides()
    scenario_02_autograd_dag_inspection()
    scenario_03_inplace_version_counter()
    scenario_04_custom_autograd_ste()
    scenario_05_no_grad_vs_inference_mode()
    scenario_06_amp_and_grad_clipping()
    scenario_07_adamw_param_groups()
    scenario_08_gradient_accumulation()
    scenario_09_forward_hooks_telemetry()
    scenario_10_warmup_cosine_scheduler()
    scenario_11_deterministic_dataloader()
    scenario_12_packed_rnn_sequences()
    scenario_13_torch_compile_check()
    scenario_14_safe_checkpointing()
    scenario_15_onnx_parity()
    scenario_16_model_footprint_audit()
```


---

## 12. Advanced Performance Engineering: SDPA FlashAttention, Checkpointing, LoRA, Quantization & Profiling

### 12.1 `F.scaled_dot_product_attention` (SDPA) & FlashAttention Backends

PyTorch 2.0+ provides `torch.nn.functional.scaled_dot_product_attention(q, k, v, attn_mask=..., dropout_p=..., is_causal=...)`, which automatically dispatches to the fastest fused kernel on your hardware:
1. **FlashAttention-2 (`SDPBackend.FLASH_ATTENTION`):** Ampere/Ada/Hopper GPUs, FP16/BF16, head_dim $\le 256$; $O(N)$ memory, zero HBM attention matrix.
2. **Memory-Efficient Attention (`SDPBackend.EFFICIENT_ATTENTION`):** xFormers-style kernel supporting arbitrary `attn_mask` and older Turing GPUs.
3. **Math Fallback (`SDPBackend.MATH`):** Pure PyTorch unfused fallback when custom float masks or CPU execution are used.

Use `with torch.nn.attention.sdpa_kernel(SDPBackend.FLASH_ATTENTION):` in tests to assert that FlashAttention actually fired rather than silently falling back to $O(N^2)$ Math!

### 12.2 Activation (Gradient) Checkpointing (`torch.utils.checkpoint`)

During training, VRAM is dominated not by model weights, but by **saved intermediate activations** needed for the backward pass ($O(L \cdot B \cdot S \cdot d)$).
- **Trade-off:** `checkpoint(block, x, use_reentrant=False)` discards intermediate activations inside `block` during forward and **recomputes** them on-the-fly during backward, cutting activation memory by `3x–5x` at only ~25–33% extra compute.
- **Critical Rule:** Always pass `use_reentrant=False` in modern PyTorch; legacy `use_reentrant=True` breaks when inputs don't require grad or when using DDP `find_unused_parameters`.

### 12.3 LoRA (Low-Rank Adaptation) Internals

Fine-tuning all $d \times d$ weights of a large Transformer requires optimizer states ($12$–$16\times$ parameter count in bytes). **LoRA** freezes the pretrained weight $W_0 \in \mathbb{R}^{d_{\text{out}} \times d_{\text{in}}}$ and injects a trainable rank-$r$ decomposition ($r \ll d$):

$$h = W_0 x + \frac{\alpha}{r} B A x, \qquad A \in \mathbb{R}^{r \times d_{\text{in}}}, \; B \in \mathbb{R}^{d_{\text{out}} \times r}$$

- **Initialization:** $A \sim \mathcal{N}(0, \sigma^2)$ (or Kaiming uniform), $B = 0$ so that at step 0, $\Delta W = B A = 0$ (model starts identical to pretrained $W_0$).
- **Zero Inference Overhead:** After training, merge weights via $W_{\text{merged}} = W_0 + \frac{\alpha}{r} B A$ for zero extra latency!

### 12.4 Quantization: Dynamic INT8, Static PTQ & QAT

| Method | Weights | Activations | Calibration Needed? | Best Use Case |
| :--- | :--- | :--- | :--- | :--- |
| **Dynamic PTQ** (`quantize_dynamic`) | `int8` (pre-quantized) | `int8` (quantized dynamically at runtime) | No | CPU-bound Transformers / LSTMs (`nn.Linear`, `nn.LSTM`) |
| **Static PTQ** | `int8` | `int8` (fixed scale/zero-point) | Yes (100–500 batches) | CNNs / edge deployment (x86 VNNI, ARM NEON, TensorRT) |
| **QAT (Quantization-Aware Training)** | Fake-quantized `fp32` -> `int8` | Fake-quantized | Full training/fine-tuning | Tight accuracy budgets at INT8 / INT4 |

### 12.5 `torch.profiler` & DDP `torchrun` Production Launch

- **GPU Bottleneck Diagnosis:** Wrap 3–5 training steps in `torch.profiler.profile(activities=[ProfilerActivity.CPU, ProfilerActivity.CUDA], record_shapes=True)` and inspect `prof.key_averages().table(sort_by="cuda_time_total")`. If `aten::copy_` or `DataLoader` dominates CPU time while GPU utilization is `< 50%`, you are input/CPU-bound—not GPU-bound.
- **DDP Launch (`torchrun`):**
  ```bash
  torchrun --standalone --nproc_per_node=4 train_ddp.py
  ```
  Inside `train_ddp.py`, read `local_rank = int(os.environ["LOCAL_RANK"])`, call `torch.cuda.set_device(local_rank)`, initialize `dist.init_process_group("nccl")`, wrap `DDP(model, device_ids=[local_rank])`, and **only save checkpoints on `dist.get_rank() == 0`** followed by `dist.barrier()`.

### 12.6 Deep-Dive Scenarios (17–22): SDPA, Checkpointing, LoRA, INT8, Profiler & WeightedSampler

```python
"""
Module 22 Deep-Dive Scenarios (17-22):
SDPA FlashAttention equivalence, Activation Checkpointing, LoRA Linear layer
from scratch + weight merging, Dynamic INT8 Quantization benchmark,
torch.profiler operator breakdown, and WeightedRandomSampler for imbalanced batches.
"""
from __future__ import annotations

import time
import torch
import torch.nn as nn
import torch.nn.functional as F
from torch.utils.checkpoint import checkpoint
from torch.utils.data import DataLoader, TensorDataset, WeightedRandomSampler


# ---------------------------------------------------------------------------
# Scenario 17: F.scaled_dot_product_attention vs Manual Attention Parity
# ---------------------------------------------------------------------------
def scenario_17_sdpa_attention_parity() -> None:
    torch.manual_seed(42)
    B, H, S, D = 2, 4, 32, 16
    q = torch.randn(B, H, S, D)
    k = torch.randn(B, H, S, D)
    v = torch.randn(B, H, S, D)

    # Manual causal attention
    scale = D ** -0.5
    scores = (q @ k.transpose(-2, -1)) * scale
    causal_mask = torch.triu(torch.ones(S, S, dtype=torch.bool), diagonal=1)
    scores = scores.masked_fill(causal_mask, float("-inf"))
    manual_out = F.softmax(scores, dim=-1) @ v

    # Fused SDPA (dispatches to FlashAttention-2 on CUDA FP16/BF16)
    sdpa_out = F.scaled_dot_product_attention(q, k, v, is_causal=True)
    max_diff = (manual_out - sdpa_out).abs().max().item()
    print(f"[S17] SDPA vs Manual Causal Attention max_diff={max_diff:.2e}")


# ---------------------------------------------------------------------------
# Scenario 18: Activation Checkpointing (use_reentrant=False) Grad Equivalence
# ---------------------------------------------------------------------------
def scenario_18_activation_checkpointing() -> None:
    torch.manual_seed(7)
    block = nn.Sequential(nn.Linear(32, 64), nn.GELU(), nn.Linear(64, 32))
    x1 = torch.randn(8, 32, requires_grad=True)
    x2 = x1.detach().clone().requires_grad_(True)

    # Standard forward: saves all intermediate activations
    y1 = block(x1).sum()
    y1.backward()

    # Checkpointed forward: recomputes intermediates during backward
    y2 = checkpoint(block, x2, use_reentrant=False).sum()
    y2.backward()

    grad_diff = (x1.grad - x2.grad).abs().max().item()
    print(f"[S18] Activation Checkpointing grad max_diff={grad_diff:.2e}")


# ---------------------------------------------------------------------------
# Scenario 19: LoRA Linear Layer From Scratch + Zero-Overhead Weight Merge
# ---------------------------------------------------------------------------
class LoRALinear(nn.Module):
    """Wraps a frozen nn.Linear with trainable low-rank A and B matrices."""

    def __init__(self, base: nn.Linear, r: int = 4, alpha: float = 8.0) -> None:
        super().__init__()
        self.base = base
        for p in self.base.parameters():
            p.requires_grad = False  # Freeze pretrained weights

        self.scaling = alpha / r
        self.lora_A = nn.Parameter(torch.randn(r, base.in_features) * 0.02)
        self.lora_B = nn.Parameter(torch.zeros(base.out_features, r))

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        base_out = self.base(x)
        lora_out = (x @ self.lora_A.t() @ self.lora_B.t()) * self.scaling
        return base_out + lora_out

    def merge_to_linear(self) -> nn.Linear:
        """Merges W_0 + (alpha/r) * B @ A into a standard nn.Linear for zero latency."""
        merged = nn.Linear(self.base.in_features, self.base.out_features, bias=self.base.bias is not None)
        with torch.no_grad():
            delta = (self.lora_B @ self.lora_A) * self.scaling
            merged.weight.copy_(self.base.weight + delta)
            if self.base.bias is not None:
                merged.bias.copy_(self.base.bias)
        return merged


def scenario_19_lora_from_scratch() -> None:
    base = nn.Linear(64, 64)
    lora = LoRALinear(base, r=4, alpha=8.0)
    x = torch.randn(4, 64)
    # Simulate 1 gradient step so lora_B becomes non-zero
    loss = lora(x).pow(2).sum()
    loss.backward()
    with torch.no_grad():
        lora.lora_B -= 0.01 * lora.lora_B.grad

    out_lora = lora(x)
    merged = lora.merge_to_linear()
    out_merged = merged(x)
    trainable = sum(p.numel() for p in lora.parameters() if p.requires_grad)
    total = sum(p.numel() for p in base.parameters())
    print(f"[S19] LoRA trainable={trainable}/{total} ({trainable/total:.1%}) | merge max_diff={(out_lora - out_merged).abs().max().item():.2e}")


# ---------------------------------------------------------------------------
# Scenario 20: Dynamic INT8 Quantization (Size & CPU Latency Comparison)
# ---------------------------------------------------------------------------
def scenario_20_dynamic_int8_quantization() -> None:
    mlp = nn.Sequential(nn.Linear(256, 512), nn.ReLU(), nn.Linear(512, 256), nn.ReLU(), nn.Linear(256, 10)).eval()
    x = torch.randn(32, 256)

    q_mlp = torch.ao.quantization.quantize_dynamic(mlp, {nn.Linear}, dtype=torch.qint8)

    def bench(m: nn.Module) -> float:
        t0 = time.perf_counter()
        with torch.inference_mode():
            for _ in range(30):
                _ = m(x)
        return (time.perf_counter() - t0) * 1000 / 30

    fp32_ms = bench(mlp)
    int8_ms = bench(q_mlp)
    with torch.inference_mode():
        max_diff = (mlp(x) - q_mlp(x)).abs().max().item()
    print(f"[S20] Dynamic INT8 | FP32={fp32_ms:.2f} ms vs INT8={int8_ms:.2f} ms | output max_diff={max_diff:.3f}")


# ---------------------------------------------------------------------------
# Scenario 21: torch.profiler Operator-Level CPU/Memory Breakdown
# ---------------------------------------------------------------------------
def scenario_21_torch_profiler_summary() -> None:
    model = nn.Sequential(nn.Linear(64, 128), nn.GELU(), nn.Linear(128, 10))
    x = torch.randn(16, 64)

    with torch.profiler.profile(
        activities=[torch.profiler.ProfilerActivity.CPU],
        record_shapes=True,
        profile_memory=True,
    ) as prof:
        for _ in range(5):
            loss = model(x).sum()
            loss.backward()

    top_ops = prof.key_averages().table(sort_by="cpu_time_total", row_limit=4)
    first_line = top_ops.splitlines()[3] if len(top_ops.splitlines()) > 3 else "ok"
    print(f"[S21] Profiler captured {len(prof.key_averages())} op groups | top={first_line.strip()[:75]}")


# ---------------------------------------------------------------------------
# Scenario 22: WeightedRandomSampler for Severely Imbalanced Classification
# ---------------------------------------------------------------------------
def scenario_22_weighted_random_sampler() -> None:
    # 95% class 0, 5% class 1
    labels = torch.cat([torch.zeros(190, dtype=torch.long), torch.ones(10, dtype=torch.long)])
    features = torch.randn(200, 8)
    ds = TensorDataset(features, labels)

    class_counts = torch.bincount(labels)
    class_weights = 1.0 / class_counts.float()
    sample_weights = class_weights[labels]

    sampler = WeightedRandomSampler(weights=sample_weights, num_samples=len(ds), replacement=True)
    loader = DataLoader(ds, batch_size=40, sampler=sampler)
    pos_fracs = [float((y == 1).float().mean()) for _, y in loader]
    print(f"[S22] Raw pos_rate=5.0% -> WeightedRandomSampler batch pos_rates={[round(p, 2) for p in pos_fracs]}")


if __name__ == "__main__":
    scenario_17_sdpa_attention_parity()
    scenario_18_activation_checkpointing()
    scenario_19_lora_from_scratch()
    scenario_20_dynamic_int8_quantization()
    scenario_21_torch_profiler_summary()
    scenario_22_weighted_random_sampler()
```

### 12.7 Production Readiness Checklist (PyTorch Training & Serving)

- [ ] **Inference Hygiene:** `model.eval()` called once at startup; requests run inside `with torch.inference_mode():`.
- [ ] **Safe Checkpoints:** `torch.load(..., weights_only=True)` enforced everywhere; no raw `pickle` deserialization.
- [ ] **AMP Correctness:** `bfloat16` preferred on Ampere+; if `float16` is used, `scaler.unscale_(optimizer)` precedes `clip_grad_norm_()`.
- [ ] **DataLoader Throughput:** `num_workers > 0` paired with `pin_memory=True`, `persistent_workers=True`, `non_blocking=True`, and `OMP_NUM_THREADS=1`.
- [ ] **DDP Discipline:** `DistributedSampler.set_epoch(epoch)` called every epoch; checkpoint writes gated on `rank == 0`.
- [ ] **Memory Safety:** Zero `requires_grad=True` tensors stored in Python lists/logs across steps; activation checkpointing enabled for deep sequence models.


---

## 13. Weight Initialization, Contrastive Losses, EMA Weights, `torch.export` & Module Registration

### 13.1 Weight Initialization (Xavier/Glorot vs. Kaiming/He)

Deep networks suffer from vanishing or exploding activations if layer variances are not preserved across forward and backward passes:
- **Xavier / Glorot (`nn.init.xavier_uniform_`):** Scales weights by $\sqrt{\frac{6}{n_{\text{in}} + n_{\text{out}}}}$—optimal for symmetric linear/tanh/sigmoid activations.
- **Kaiming / He (`nn.init.kaiming_normal_(w, nonlinearity="relu")`):** Accounts for ReLU zeroing half the distribution, scaling variance by $\frac{2}{n_{\text{in}}}$.
- **Residual Scaling Trap:** In a residual network with $L$ blocks ($x_{l+1} = x_l + f(x_l)$), variance grows linearly with $L$. Scale the final projection of each residual block by $1/\sqrt{2L}$ (or zero-initialize residual norm weights) so deep 50+ layer networks train stably from step 0.

### 13.2 Complete PyTorch Loss Function Reference Table

| Loss Function | Input Expectation | Target Expectation | Production Notes |
| :--- | :--- | :--- | :--- |
| `nn.BCEWithLogitsLoss(pos_weight=...)` | Raw logits `(B, *)` | Float `0.0/1.0` `(B, *)` | Fuses Sigmoid + BCE via log-sum-exp; **never** apply `torch.sigmoid` first! |
| `nn.CrossEntropyLoss(label_smoothing=0.1)` | Raw logits `(B, C)` | `torch.long` class IDs `(B,)` | Fuses LogSoftmax + NLLLoss; supports `ignore_index=-100` for masked tokens |
| `nn.HuberLoss(delta=1.0)` | Predictions `(B, *)` | Float targets `(B, *)` | Quadratic near 0, linear for outliers—robust regression default |
| `nn.CosineEmbeddingLoss(margin=0.2)` | Two embeddings `(B, D)` | `+1` (similar) or `-1` | Metric learning / Siamese pairs |
| `F.kl_div(log_probs, target_probs, reduction="batchmean")` | `log_softmax` inputs! | Probabilities (or `log_target=True`) | Distillation loss; note `reduction="mean"` averages over elements, not batch! |

### 13.3 `nn.ModuleList` / `nn.ModuleDict` vs. Plain Python `list` / `dict`

Storing layers in a plain Python `self.layers = [nn.Linear(8, 8) for _ in range(4)]` is a classic PyTorch bug:
- `.parameters()` and `.state_dict()` **ignore** plain Python lists/dicts!
- `.to("cuda")` leaves those weights on **CPU**, causing `Expected all tensors to be on the same device` crashes.
Always wrap dynamic collections in `nn.ModuleList(...)`, `nn.ModuleDict(...)`, `nn.ParameterList(...)`, or `nn.ParameterDict(...)`.

### 13.4 Deep-Dive Scenarios (23–28): Init Variance, InfoNCE, EMA, `torch.export` & ModuleList

```python
"""
Module 22 Deep-Dive Scenarios (23-28):
Kaiming vs Naive Init across 20 ReLU layers, InfoNCE Contrastive Loss,
Exponential Moving Average (EMA) weights, torch.export() ATen IR capture,
nn.ModuleList vs Python list registration check, and Cosine Classifier.
"""
from __future__ import annotations

import copy
import torch
import torch.nn as nn
import torch.nn.functional as F


# ---------------------------------------------------------------------------
# Scenario 23: Kaiming Init Preserves Activation Variance Across 20 ReLU Layers
# ---------------------------------------------------------------------------
def scenario_23_kaiming_variance_preservation() -> None:
    torch.manual_seed(42)
    x = torch.randn(64, 128)

    def run_deep(init_mode: str) -> float:
        layers = []
        for _ in range(20):
            lin = nn.Linear(128, 128, bias=False)
            if init_mode == "naive_small":
                nn.init.normal_(lin.weight, std=0.05)
            elif init_mode == "kaiming":
                nn.init.kaiming_normal_(lin.weight, nonlinearity="relu")
            layers.extend([lin, nn.ReLU()])
        net = nn.Sequential(*layers)
        with torch.inference_mode():
            return float(net(x).std())

    print(f"[S23] 20-layer ReLU output std | naive_small={run_deep('naive_small'):.2e} (vanished!) vs kaiming={run_deep('kaiming'):.3f}")


# ---------------------------------------------------------------------------
# Scenario 24: InfoNCE / CLIP-Style Contrastive Loss From Scratch
# ---------------------------------------------------------------------------
def scenario_24_infonce_contrastive_loss() -> None:
    torch.manual_seed(7)
    B, D = 8, 32
    # Normalized image and text embeddings where diagonal pairs (i, i) match
    img_emb = F.normalize(torch.randn(B, D), dim=-1)
    txt_emb = F.normalize(img_emb + 0.1 * torch.randn(B, D), dim=-1)
    temperature = 0.07

    logits = (img_emb @ txt_emb.t()) / temperature
    targets = torch.arange(B)
    loss_i2t = F.cross_entropy(logits, targets)
    loss_t2i = F.cross_entropy(logits.t(), targets)
    loss = 0.5 * (loss_i2t + loss_t2i)
    print(f"[S24] Symmetric InfoNCE Contrastive Loss={loss.item():.4f} (random baseline={torch.log(torch.tensor(float(B))).item():.4f})")


# ---------------------------------------------------------------------------
# Scenario 25: Exponential Moving Average (EMA) Model Weights for Stability
# ---------------------------------------------------------------------------
class ModelEMA:
    """Maintains a shadow copy of model weights updated via decay * ema + (1 - decay) * w."""

    def __init__(self, model: nn.Module, decay: float = 0.995) -> None:
        self.ema = copy.deepcopy(model).eval()
        for p in self.ema.parameters():
            p.requires_grad_(False)
        self.decay = decay

    @torch.no_grad()
    def update(self, model: nn.Module) -> None:
        for ema_p, cur_p in zip(self.ema.parameters(), model.parameters()):
            ema_p.mul_(self.decay).add_(cur_p, alpha=1.0 - self.decay)


def scenario_25_model_ema() -> None:
    model = nn.Linear(8, 2)
    ema = ModelEMA(model, decay=0.9)
    with torch.no_grad():
        model.weight.add_(1.0)  # Simulate noisy gradient step
    ema.update(model)
    diff = (model.weight - ema.ema.weight).abs().mean().item()
    print(f"[S25] EMA shadow weights smoothly lag noisy step | mean_diff={diff:.4f}")


# ---------------------------------------------------------------------------
# Scenario 26: torch.export() Sound Graph Capture (PyTorch 2.x Deployment IR)
# ---------------------------------------------------------------------------
def scenario_26_torch_export_ir() -> None:
    model = nn.Sequential(nn.Linear(8, 16), nn.SiLU(), nn.Linear(16, 4)).eval()
    example_inputs = (torch.randn(2, 8),)
    try:
        ep = torch.export.export(model, example_inputs)
        n_nodes = len(list(ep.graph.nodes))
        print(f"[S26] torch.export succeeded | ATen FX graph nodes={n_nodes}")
    except Exception as exc:
        print(f"[S26] torch.export skipped: {exc}")


# ---------------------------------------------------------------------------
# Scenario 27: nn.ModuleList vs Python List Parameter Registration Trap
# ---------------------------------------------------------------------------
def scenario_27_modulelist_registration_trap() -> None:
    class BrokenNet(nn.Module):
        def __init__(self) -> None:
            super().__init__()
            self.layers = [nn.Linear(4, 4), nn.Linear(4, 4)]  # Invisible to PyTorch!

    class FixedNet(nn.Module):
        def __init__(self) -> None:
            super().__init__()
            self.layers = nn.ModuleList([nn.Linear(4, 4), nn.Linear(4, 4)])

    b, f = BrokenNet(), FixedNet()
    print(f"[S27] BrokenNet params={sum(p.numel() for p in b.parameters())} (BUG!) | FixedNet params={sum(p.numel() for p in f.parameters())}")


# ---------------------------------------------------------------------------
# Scenario 28: Cosine-Similarity Classifier Head (Temperature-Scaled)
# ---------------------------------------------------------------------------
def scenario_28_cosine_classifier_head() -> None:
    features = F.normalize(torch.randn(4, 16), dim=-1)
    prototypes = F.normalize(torch.randn(5, 16), dim=-1)  # 5 class centroids
    scale = 16.0  # Learnable temperature inverse
    logits = scale * (features @ prototypes.t())
    probs = F.softmax(logits, dim=-1)
    print(f"[S28] Cosine classifier probs shape={tuple(probs.shape)} | row_sum={probs[0].sum().item():.4f}")


if __name__ == "__main__":
    scenario_23_kaiming_variance_preservation()
    scenario_24_infonce_contrastive_loss()
    scenario_25_model_ema()
    scenario_26_torch_export_ir()
    scenario_27_modulelist_registration_trap()
    scenario_28_cosine_classifier_head()
```


---

## 14. Rotary Position Embeddings (RoPE), Dynamic Padding `collate_fn`, Parametrization & Precision Audits

### 14.1 Rotary Position Embeddings (RoPE) Internals

Modern LLMs (Llama, Mistral, Qwen, Gemma) replace learned/sinusoidal additive position embeddings with **RoPE**, which rotates pairs of dimensions $(x_{2i}, x_{2i+1})$ in Query ($Q$) and Key ($K$) vectors by angle $m \theta_i$ where $m$ is token position and $\theta_i = 10000^{-2i/d}$:

$$\begin{bmatrix} x'_{2i} \\ x'_{2i+1} \end{bmatrix} = \begin{bmatrix} \cos(m\theta_i) & -\sin(m\theta_i) \\ \sin(m\theta_i) & \cos(m\theta_i) \end{bmatrix} \begin{bmatrix} x_{2i} \\ x_{2i+1} \end{bmatrix}$$

Because $R_m^T R_n = R_{n-m}$, the dot product $q_m^T k_n$ depends **strictly on relative distance $(n - m)$**—giving natural length extrapolation without adding positional bias matrices to attention scores!

### 14.2 Dynamic Padding `collate_fn` vs. Fixed Max-Length Padding

Padding every batch to `max_len=512` wastes up to 80% of Transformer FLOPs when median sequence length is 64. Passing a custom `collate_fn` to `DataLoader` pads each batch only to `max(len(x) for x in batch)` (ideally rounded up to a multiple of `8` or `16` for Tensor Core alignment!).

### 14.3 `torch.nn.utils.parametrize` (Spectral Norm & Orthogonal Constraints)

Modern PyTorch replaces legacy `spectral_norm` hooks with `torch.nn.utils.parametrize.register_parametrization(layer, "weight", SpectralNorm())`—cleanly composing weight constraints without mutating `forward()`.

### 14.4 Deep-Dive Scenarios (29–32): RoPE, Dynamic `collate_fn`, Parametrization & Precision Audit

```python
"""
Module 22 Deep-Dive Scenarios (29-32):
Rotary Position Embeddings (RoPE) relative-distance property check,
Dynamic-Padding DataLoader collate_fn, Spectral Normalization via
torch.nn.utils.parametrize, and FP32 vs BF16 vs FP16 Precision Audit.
"""
from __future__ import annotations

import torch
import torch.nn as nn
import torch.nn.functional as F
from torch.nn.utils.parametrize import register_parametrization
from torch.utils.data import DataLoader


# ---------------------------------------------------------------------------
# Scenario 29: Rotary Position Embeddings (RoPE) & Relative-Offset Invariance
# ---------------------------------------------------------------------------
def apply_rope(x: torch.Tensor, positions: torch.Tensor, base: float = 10000.0) -> torch.Tensor:
    """Applies 1D RoPE to x of shape (B, S, D) where D is even."""
    d = x.shape[-1]
    inv_freq = 1.0 / (base ** (torch.arange(0, d, 2, dtype=torch.float32) / d))
    angles = positions.unsqueeze(-1).float() * inv_freq  # (S, D/2)
    cos = angles.cos().unsqueeze(0)
    sin = angles.sin().unsqueeze(0)
    x_even, x_odd = x[..., 0::2], x[..., 1::2]
    out_even = x_even * cos - x_odd * sin
    out_odd = x_even * sin + x_odd * cos
    return torch.stack([out_even, out_odd], dim=-1).flatten(-2)


def scenario_29_rope_relative_invariance() -> None:
    torch.manual_seed(42)
    q = torch.randn(1, 1, 16)
    k = torch.randn(1, 1, 16)

    # Dot product at (pos_q=5, pos_k=2) vs shifted (pos_q=50, pos_k=47) -> same delta=3!
    dot_a = (apply_rope(q, torch.tensor([5])) * apply_rope(k, torch.tensor([2]))).sum()
    dot_b = (apply_rope(q, torch.tensor([50])) * apply_rope(k, torch.tensor([47]))).sum()
    print(f"[S29] RoPE relative-offset invariance | diff={(dot_a - dot_b).abs().item():.2e}")


# ---------------------------------------------------------------------------
# Scenario 30: Dynamic-Padding collate_fn Aligned to Tensor Core Multiple-of-8
# ---------------------------------------------------------------------------
def scenario_30_dynamic_padding_collate() -> None:
    samples = [
        (torch.tensor([1, 2, 3]), 0),
        (torch.tensor([4, 5, 6, 7, 8, 9]), 1),
        (torch.tensor([10, 11]), 0),
        (torch.tensor([12, 13, 14, 15, 16]), 1),
    ]

    def dynamic_pad_collate(batch: list[tuple[torch.Tensor, int]]):
        seqs, labels = zip(*batch)
        max_len = max(len(s) for s in seqs)
        # Align to multiple of 8 for Tensor Core efficiency
        aligned_len = ((max_len + 7) // 8) * 8
        padded = torch.zeros(len(seqs), aligned_len, dtype=torch.long)
        attn_mask = torch.zeros(len(seqs), aligned_len, dtype=torch.bool)
        for i, s in enumerate(seqs):
            padded[i, :len(s)] = s
            attn_mask[i, :len(s)] = True
        return padded, attn_mask, torch.tensor(labels)

    loader = DataLoader(samples, batch_size=2, shuffle=False, collate_fn=dynamic_pad_collate)
    for b_idx, (x_pad, mask, y) in enumerate(loader):
        print(f"[S30] Batch {b_idx} padded shape={tuple(x_pad.shape)}, valid_tokens={int(mask.sum())}, labels={y.tolist()}")


# ---------------------------------------------------------------------------
# Scenario 31: Spectral Norm Parametrization (1-Lipschitz Linear Layer)
# ---------------------------------------------------------------------------
class SpectralNormalize(nn.Module):
    """Normalizes weight matrix by its largest singular value (spectral norm <= 1)."""

    def forward(self, W: torch.Tensor) -> torch.Tensor:
        sigma = torch.linalg.matrix_norm(W, ord=2)
        return W / sigma.clamp(min=1e-12)


def scenario_31_spectral_parametrization() -> None:
    layer = nn.Linear(16, 16, bias=False)
    register_parametrization(layer, "weight", SpectralNormalize())
    sigma_eff = torch.linalg.matrix_norm(layer.weight, ord=2).item()
    print(f"[S31] Parametrized Linear spectral norm={sigma_eff:.6f} (guaranteed 1.0)")


# ---------------------------------------------------------------------------
# Scenario 32: FP32 vs BF16 vs FP16 Dynamic Range & Precision Audit
# ---------------------------------------------------------------------------
def scenario_32_dtype_precision_audit() -> None:
    x = torch.tensor([1e-5, 1.0, 1000.0, 65504.0, 1e5], dtype=torch.float32)
    x_fp16 = x.to(torch.float16)
    x_bf16 = x.to(torch.bfloat16)
    print(f"[S32] FP32 : {x.tolist()}")
    print(f"[S32] FP16 : {x_fp16.tolist()} (1e5 overflows to inf!)")
    print(f"[S32] BF16 : {x_bf16.tolist()} (preserves 1e5 range!)")


if __name__ == "__main__":
    scenario_29_rope_relative_invariance()
    scenario_30_dynamic_padding_collate()
    scenario_31_spectral_parametrization()
    scenario_32_dtype_precision_audit()
```


---

## 15. KV-Cache Autoregressive Attention, `gather`/`scatter_add_` & LR Range Finder

### 15.1 KV-Cache Step-by-Step Mechanics in Transformer Decoding

During autoregressive text generation:
1. **Prefill Step ($t=0$):** Pass the prompt `(B, S_prompt, D)`, compute $K_{\text{prompt}}, V_{\text{prompt}} \in \mathbb{R}^{B \times H \times S_{\text{prompt}} \times d}$, and store them in the KV cache.
2. **Decode Step ($t > 0$):** Pass **only the single newest token** `(B, 1, D)`, compute $q_t, k_t, v_t \in \mathbb{R}^{B \times H \times 1 \times d}$, concatenate `K = torch.cat([K_cache, k_t], dim=2)` and `V = torch.cat([V_cache, v_t], dim=2)`, and compute `softmax(q_t @ K^T / sqrt(d)) @ V`. This reduces per-step attention compute from $O(S^2)$ to $O(S)$!

### 15.2 Vectorized Indexing (`torch.gather` & `scatter_add_`)

Avoid Python `for` loops over batch/index tensors (which serialize GPU kernels):
- `torch.gather(logits, dim=1, index=target_ids.unsqueeze(1))`: Extracts the predicted logit of the true class or chosen token in one parallel kernel.
- `out.scatter_add_(dim=0, index=edge_dst, src=messages)`: Aggregates variable-degree graph messages (GNNs, sparse embeddings) without loops.

### 15.3 Deep-Dive Scenarios (33–35): KV-Cache Decode Equivalence, `gather`/`scatter_add_`, LR Finder

```python
"""
Module 22 Deep-Dive Scenarios (33-35):
Step-by-step KV-Cache Causal Attention Equivalence, Vectorized gather/scatter_add_,
and Exponential Learning-Rate Range Finder Sweep.
"""
from __future__ import annotations

import math
import torch
import torch.nn as nn
import torch.nn.functional as F


# ---------------------------------------------------------------------------
# Scenario 33: KV-Cache Autoregressive Attention Equivalence Check
# ---------------------------------------------------------------------------
def scenario_33_kv_cache_equivalence() -> None:
    torch.manual_seed(42)
    B, H, S, D = 1, 2, 6, 8
    q_all = torch.randn(B, H, S, D)
    k_all = torch.randn(B, H, S, D)
    v_all = torch.randn(B, H, S, D)

    # Full-sequence causal attention at final position S-1
    full_out = F.scaled_dot_product_attention(q_all, k_all, v_all, is_causal=True)[:, :, -1:, :]

    # Incremental KV-cache decode: prefill [:S-1], then decode final token [S-1:S]
    k_cache, v_cache = k_all[:, :, :-1, :], v_all[:, :, :-1, :]
    q_step = q_all[:, :, -1:, :]
    k_step = torch.cat([k_cache, k_all[:, :, -1:, :]], dim=2)
    v_step = torch.cat([v_cache, v_all[:, :, -1:, :]], dim=2)
    # Single query token attends to all cached keys (no causal mask needed)
    step_out = F.scaled_dot_product_attention(q_step, k_step, v_step, is_causal=False)

    max_diff = (full_out - step_out).abs().max().item()
    print(f"[S33] KV-cache incremental decode vs full causal attention max_diff={max_diff:.2e}")


# ---------------------------------------------------------------------------
# Scenario 34: Vectorized torch.gather & scatter_add_ (Zero Python Loops)
# ---------------------------------------------------------------------------
def scenario_34_gather_and_scatter_add() -> None:
    logits = torch.tensor([[1.2, 3.4, -0.5], [0.1, -1.2, 2.8]])
    targets = torch.tensor([1, 2])
    picked = torch.gather(logits, dim=1, index=targets.unsqueeze(1)).squeeze(1)

    # Aggregate 4 messages into 3 destination nodes
    dst = torch.tensor([0, 2, 0, 1])
    msgs = torch.ones(4, 3)
    agg = torch.zeros(3, 3).scatter_add_(0, dst.unsqueeze(1).expand_as(msgs), msgs)
    print(f"[S34] gathered={picked.tolist()} | scatter_add node counts={agg[:, 0].tolist()}")


# ---------------------------------------------------------------------------
# Scenario 35: Learning-Rate Range Finder (Smith 2017 Exponential Sweep)
# ---------------------------------------------------------------------------
def scenario_35_lr_range_finder() -> None:
    torch.manual_seed(7)
    model = nn.Sequential(nn.Linear(16, 32), nn.ReLU(), nn.Linear(32, 4))
    opt = torch.optim.SGD(model.parameters(), lr=1e-5)
    x = torch.randn(32, 16)
    y = torch.randint(0, 4, (32,))

    lr_mult = (1.0 / 1e-5) ** (1.0 / 15)
    best_lr, min_loss = 1e-5, float("inf")
    for step in range(16):
        opt.zero_grad()
        loss = F.cross_entropy(model(x), y)
        if loss.item() < min_loss:
            min_loss = loss.item()
            best_lr = opt.param_groups[0]["lr"]
        loss.backward()
        opt.step()
        for pg in opt.param_groups:
            pg["lr"] *= lr_mult
    print(f"[S35] LR Finder sweep | min_loss={min_loss:.4f} at lr={best_lr:.2e}")


if __name__ == "__main__":
    scenario_33_kv_cache_equivalence()
    scenario_34_gather_and_scatter_add()
    scenario_35_lr_range_finder()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 21: Scikit-Learn & Gradient Boosting](21_scikit_learn_and_gradient_boosting.md) | [➡️ Module 23: Computer Vision (OpenCV & Pillow)](23_computer_vision_opencv_and_pillow.md) |
| :--- | :--- | :--- |


---

## 16. Weight Tying, Value vs. Norm Gradient Clipping & Accurate GPU Timing

### 16.1 Weight Tying & `clip_grad_norm_` vs. `clip_grad_value_`

- **Embedding–LM-Head Weight Tying:** Sharing `lm_head.weight = tok_emb.weight` cuts vocabulary parameter memory in half (`vocab_size * d_model`, often 200M+ params) and improves generalization. Remember that `state_dict()` still stores both keys unless you use `safetensors` or `save_model` aware of shared tensors.
- **`clip_grad_norm_` vs. `clip_grad_value_`:** `clip_grad_norm_` rescales the *entire* gradient vector uniformly, preserving its direction; `clip_grad_value_` clamps individual coordinates independently, distorting gradient direction (use `clip_grad_norm_` by default).

### 16.2 Accurate GPU Timing (`torch.cuda.Event`)

Never benchmark CUDA kernels with `time.perf_counter()` alone—CUDA kernel launches are **asynchronous**, so `perf_counter()` only measures Python dispatch overhead (~10 µs) unless you call `torch.cuda.synchronize()` or use `torch.cuda.Event(enable_timing=True)`.

### 16.3 Deep-Dive Scenarios (36–37): Weight Tying & Warmup Benchmarking

```python
"""
Module 22 Deep-Dive Scenarios (36-37):
Transformer Embedding/LM-Head Weight Tying and Warmup-Synchronized Benchmarking.
"""
from __future__ import annotations

import time
import torch
import torch.nn as nn


# ---------------------------------------------------------------------------
# Scenario 36: Embedding & LM-Head Weight Tying Verification
# ---------------------------------------------------------------------------
def scenario_36_weight_tying() -> None:
    emb = nn.Embedding(1000, 64)
    lm_head = nn.Linear(64, 1000, bias=False)
    lm_head.weight = emb.weight  # Shared storage pointer!
    assert lm_head.weight.data_ptr() == emb.weight.data_ptr()

    x = torch.tensor([[1, 5, 9]])
    loss = lm_head(emb(x)).sum()
    loss.backward()
    print(f"[S36] Weight-tied grad accumulated | same_ptr={lm_head.weight.data_ptr() == emb.weight.data_ptr()}")


# ---------------------------------------------------------------------------
# Scenario 37: Warmup + Synchronized Latency Benchmark (P50 / P95)
# ---------------------------------------------------------------------------
def scenario_37_latency_percentiles() -> None:
    model = nn.Sequential(nn.Linear(64, 128), nn.GELU(), nn.Linear(128, 10)).eval()
    x = torch.randn(16, 64)

    # Warmup JIT/caches
    with torch.inference_mode():
        for _ in range(10):
            _ = model(x)

        latencies_ms = []
        for _ in range(50):
            t0 = time.perf_counter()
            _ = model(x)
            latencies_ms.append((time.perf_counter() - t0) * 1000.0)

    latencies_ms.sort()
    p50, p95 = latencies_ms[25], latencies_ms[int(0.95 * len(latencies_ms))]
    print(f"[S37] Inference latency | P50={p50:.3f} ms | P95={p95:.3f} ms")


if __name__ == "__main__":
    scenario_36_weight_tying()
    scenario_37_latency_percentiles()
```


---

## 17. Production Serving Wrapper (Warmup, Shape Validation & `inference_mode`)

### 17.1 Production PyTorch Serving Checklist

| Step | Why It Matters |
| :--- | :--- |
| **`model.eval()` at startup** | Freezes `BatchNorm` running stats and disables `Dropout` |
| **Warmup 5–10 dummy batches** | Triggers lazy cuDNN/Inductor/CUDA kernel compilation before live traffic |
| **`with torch.inference_mode():`** | Disables Autograd + version/view tracking for lowest CPU/GPU overhead |
| **Explicit shape/dtype guard** | Rejects malformed payloads with HTTP 400 instead of cryptic CUDA errors |

### 17.2 Deep-Dive Scenario (38): Production TorchPredictor Serving Wrapper

```python
"""
Module 22 Deep-Dive Scenario (38):
Production TorchPredictor with startup warmup, shape validation, and inference_mode.
"""
from __future__ import annotations

import torch
import torch.nn as nn


class TorchPredictor:
    def __init__(self, model: nn.Module, expected_features: int, device: str = "cpu") -> None:
        self.device = torch.device(device)
        self.expected_features = expected_features
        self.model = model.to(self.device).eval()
        # Warmup pass at startup
        with torch.inference_mode():
            _ = self.model(torch.zeros(1, expected_features, device=self.device))

    def predict_probs(self, batch: torch.Tensor) -> torch.Tensor:
        if batch.ndim != 2 or batch.shape[1] != self.expected_features:
            raise ValueError(f"Expected (B, {self.expected_features}), got {tuple(batch.shape)}")
        with torch.inference_mode():
            logits = self.model(batch.to(self.device, dtype=torch.float32))
            return torch.softmax(logits, dim=-1).cpu()


def scenario_38_production_predictor() -> None:
    net = nn.Sequential(nn.Linear(8, 16), nn.ReLU(), nn.Linear(16, 3))
    predictor = TorchPredictor(net, expected_features=8)
    probs = predictor.predict_probs(torch.randn(4, 8))
    print(f"[S38] TorchPredictor probs shape={tuple(probs.shape)} | row0_sum={probs[0].sum().item():.4f}")


if __name__ == "__main__":
    scenario_38_production_predictor()
```


---

## 18. PyTorch Debugging & Reproducibility Quick-Reference

| Flag / Tool | Effect | When to Use |
| :--- | :--- | :--- |
| `torch.use_deterministic_algorithms(True)` | Raises on non-deterministic CUDA kernels | Reproducible regression tests (`CUBLAS_WORKSPACE_CONFIG=:4096:8`) |
| `torch.autograd.set_detect_anomaly(True)` | Prints exact forward op causing `NaN` grad | Debug-only (2–5x slower); never leave on in production |
| `PYTORCH_CUDA_ALLOC_CONF=expandable_segments:True` | Reduces CUDA caching allocator fragmentation | Long variable-sequence-length training runs |
| `torch.set_float32_matmul_precision("high")` | Enables TF32 on Ampere+ GPUs | Default speedup for FP32 linear/attention layers |
