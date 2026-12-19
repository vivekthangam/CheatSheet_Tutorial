| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 22: PyTorch & Deep Learning](22_pytorch_neural_networks_and_deep_learning.md) | [➡️ Module 24: GenAI, Transformers, Embeddings & RAG](24_genai_transformers_embeddings_and_rag.md) |
| :--- | :--- | :--- |

# 👁️ Module 23: Computer Vision with Pillow (`PIL`) & OpenCV (`cv2`)

## Detailed Plain-English Explanation (Start Here!)

Here is what image processing and computer vision tools do in plain everyday language:

* **What are Pillow (`PIL`) and OpenCV (`cv2`)?** Both libraries let Python read, edit, and analyze images—just like Photoshop or camera filters, but automated in code. **Pillow** is best for everyday tasks like opening JPEGs/PNGs, resizing thumbnails, fixing rotated phone photos, and drawing text. **OpenCV** is a high-speed C++ computer vision engine for real-time video, object detection, edge detection, and feeding images into AI models.
* **Why does `BGR vs RGB` matter?** An image is just a 3D grid of pixel numbers: `(Height, Width, 3)` where the 3 channels are Red, Green, and Blue. Most tools (Pillow, web browsers, PyTorch, Matplotlib) store them in **RGB** order (Red first). OpenCV famously stores them backwards in **BGR** order (Blue first)! If you open an image in OpenCV and forget to convert `BGR -> RGB`, people's faces will look blue (like Smurfs).
* **What is Canny Edge Detection?** **Canny** is a classic algorithm that finds the sharp outlines of objects in a photo by blurring out tiny noise, measuring where brightness jumps sharply, and tracing thin, clean 1-pixel edges.
* **What are Contours?** Once you have a black-and-white mask or edge map, **contours** are the closed boundary curves tracing each separate shape or object—letting you count items, measure their area, or draw bounding boxes around them.
* **Need deeper plain-English definitions?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for a full breakdown of image arrays, color channels, and NumPy internals.

## For Java Developers

If you are coming from Java and have used `java.awt.image.BufferedImage`, `javax.imageio.ImageIO`, Java2D `Graphics2D`, or **OpenCV Java / JavaCV** (`org.opencv.core.Mat`), Python eliminates manual `Mat.release()` off-heap cleanup—OpenCV Python operates directly on garbage-collected NumPy `ndarray`s.

---

## 📑 Table of Contents

1. [The Computer Vision Ecosystem: Java vs Python](#1-the-computer-vision-ecosystem-java-vs-python)
2. [Pillow (`PIL`): Pythonic Image Manipulation & NumPy Interop](#2-pillow-pil-pythonic-image-manipulation--numpy-interop)
3. [OpenCV (`cv2`): Color Spaces, Resizing & Filtering](#3-opencv-cv2-color-spaces-resizing--filtering)
4. [Edge Detection, Thresholding, Morphology & Contours](#4-edge-detection-thresholding-morphology--contours)
5. [Video Streams: `cv2.VideoCapture` & `cv2.VideoWriter`](#5-video-streams-cv2videocapture--cv2videowriter)
6. [Deep Neural Network Inference with `cv2.dnn` (ONNX / YOLO)](#6-deep-neural-network-inference-with-cv2dnn-onnx--yolo)
7. [Final Real-Time Project: Automated Document & PCB Defect Inspection Pipeline](#7-final-real-time-project-automated-document--pcb-defect-inspection-pipeline)

---

## 1. The Computer Vision Ecosystem: Java vs Python

In Java, image processing typically involves `BufferedImage` (`TYPE_INT_ARGB`, `TYPE_3BYTE_BGR`), `ImageIO`, or JNI wrappers like **OpenCV Java** / **JavaCV (Bytedeco)** where you must manually manage native `Mat.release()` calls to prevent off-heap memory leaks. In Python, **Pillow (`PIL`)** handles web/document/EXIF image manipulation cleanly, while **OpenCV (`cv2`)** exposes C++ SIMD/CUDA-accelerated computer vision directly as **standard NumPy `ndarray`s**.

| Feature | Java Ecosystem | Python Ecosystem | Key Difference |
| :--- | :--- | :--- | :--- |
| **Image I/O & Thumbnails** | `ImageIO` + `BufferedImage` + `Graphics2D` | `PIL.Image` (`Pillow`) | Pillow has built-in EXIF auto-rotation, ICC profiles, WebP/AVIF, `ImageOps` |
| **CV Algorithms** | `org.opencv.core.Mat` (JNI) | `cv2` (`opencv-python`) | OpenCV Python operates directly on `np.ndarray` `(H, W, C)` `uint8`—no manual `Mat.release()`! |
| **Color Channel Order** | `TYPE_3BYTE_BGR` / `TYPE_INT_ARGB` | Pillow = **RGB**, OpenCV = **BGR** | Always convert `BGR <-> RGB` when passing images between `cv2` and `PIL`/`matplotlib`/`PyTorch`! |
| **DNN Inference** | ONNX Runtime Java / DJL | `cv2.dnn` / `onnxruntime` / `PyTorch` | `cv2.dnn.blobFromImage` handles resize + mean subtraction + swapRB + NCHW in C++ |

---

## 2. Pillow (`PIL`): Pythonic Image Manipulation & NumPy Interop

### (a) Description & Input/Output (I/O) Shapes and Types

* **Core Object**: `PIL.Image.Image`
* **Dimension Convention**: **`(width, height)`** in Pillow methods (e.g., `img.size -> (W, H)`, `img.resize((W, H))`), which is the **reverse** of NumPy/OpenCV `(H, W, C)`!
* **Modes**:
  * `"RGB"`: 3 channels `(H, W, 3)` `uint8`
  * `"RGBA"`: 4 channels with Alpha transparency `(H, W, 4)` `uint8`
  * `"L"`: 8-bit grayscale `(H, W)` `uint8`
* **NumPy Interop**: `arr = np.asarray(pil_img)` creates a `(H, W, C)` `uint8` array, and `Image.fromarray(arr)` converts back.

### (b) Java Equivalent Comparison

In Java:
```java
BufferedImage img = ImageIO.read(new File("photo.jpg"));
int w = img.getWidth(), h = img.getHeight();
BufferedImage resized = new BufferedImage(224, 224, BufferedImage.TYPE_INT_RGB);
Graphics2D g = resized.createGraphics();
g.drawImage(img, 0, 0, 224, 224, null);
g.dispose();
```
In Pillow, `ImageOps.exif_transpose(img)` also fixes smartphone EXIF orientation tags automatically—something `ImageIO.read()` silently ignores, causing rotated uploads!

### (c) How to Do It WITHOUT Pillow (Pure NumPy/Stdlib) & Why We Need It

Without Pillow or OpenCV, reading/writing JPEG/PNG compressed bitstreams requires implementing Huffman coding, DCT, and DEFLATE/zlib chunk parsing. Even for raw uncompressed PPM images, manual resizing requires writing bilinear interpolation loops in NumPy:

```python
import numpy as np

# Manual Nearest-Neighbor Resize in pure NumPy (without Pillow/OpenCV)
img = np.arange(4 * 4 * 3, dtype=np.uint8).reshape(4, 4, 3)  # (H=4, W=4, C=3)
target_h, target_w = 8, 8
row_idx = (np.arange(target_h) * (4 / target_h)).astype(int)
col_idx = (np.arange(target_w) * (4 / target_w)).astype(int)
resized_manual = img[row_idx[:, None], col_idx[None, :]]
print("Manual resized shape:", resized_manual.shape)  # (8, 8, 3)
```

**Why we need Pillow:**
1. **30+ Image Formats Out of the Box**: Decodes and encodes JPEG, PNG, WebP, TIFF, GIF, and PDF using battle-tested C libraries (`libjpeg-turbo`, `zlib`, `libwebp`)—no manual compression code needed.
2. **Crisp Resizing**: Provides high-quality `Resampling.LANCZOS` and `BICUBIC` filters that shrink or enlarge photos smoothly without jagged pixelated edges.
3. **Real-World Photo Hygiene**: Safely handles smartphone EXIF rotation metadata (so portrait photos don't appear sideways), color profiles, and `ImageDraw`/`ImageFont` text rendering.

See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for more on image arrays and pixel representations.

### (d) How Pillow Works Internally & Performance Considerations

* Pillow wraps C codecs (`_imaging.c`), releasing the GIL during decoding/encoding/resizing.
* **Lazy Decoding**: `Image.open(path)` only reads the image header (dimensions & mode) in $O(1)$ without decoding pixels until `.load()`, `.resize()`, or `np.asarray()` is called.
* **Memory Tip**: Use `img.thumbnail((max_w, max_h))` (in-place, preserves aspect ratio) instead of `img.resize()` when generating thumbnails.

### (e) Heavily Commented Runnable Example: Pillow Pipeline & NumPy Interop

```python
from io import BytesIO
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter, ImageOps

# 1. Create a synthetic RGB image in memory (300x200: W=300, H=200)
img = Image.new("RGB", size=(300, 200), color=(30, 60, 110))
draw = ImageDraw.Draw(img)
draw.rectangle([20, 20, 280, 180], outline=(255, 200, 0), width=4)
draw.ellipse([100, 50, 200, 150], fill=(220, 70, 70))

# 2. Always apply EXIF transpose on user-uploaded photos!
img = ImageOps.exif_transpose(img)

# 3. High-quality Lanczos resize & Contrast Enhancement
resized = img.resize((224, 224), resample=Image.Resampling.LANCZOS)
enhanced = ImageEnhance.Contrast(resized).enhance(1.25)
sharpened = enhanced.filter(ImageFilter.SHARPEN)

# 4. Zero-copy-style conversion to NumPy (H, W, C) RGB uint8
np_rgb = np.asarray(sharpened)
print(f"PIL Size (W, H): {sharpened.size} | NumPy Shape (H, W, C): {np_rgb.shape}, dtype={np_rgb.dtype}")

# 5. Save to in-memory WebP buffer (common for FastAPI / S3 uploads)
buf = BytesIO()
sharpened.save(buf, format="WEBP", quality=85)
print(f"Encoded WebP size: {len(buf.getvalue()):,} bytes")
```

---

## 3. OpenCV (`cv2`): Color Spaces, Resizing & Filtering

### (a) Description & Input/Output (I/O) Shapes and Types

* **Core Representation**: `cv2` does **not** have a separate Python image class; every image is a standard **`numpy.ndarray`**!
  * Color image: `(H, W, 3)` `np.uint8` (`0..255`) in **BGR** channel order (**not RGB**!).
  * Grayscale image: `(H, W)` `np.uint8`.
  * Float image (for DNNs): `(H, W, 3)` `np.float32` (`0.0..1.0`).
* **Coordinate Convention**:
  * NumPy indexing is `img[y, x]` (`row, col`).
  * OpenCV geometry functions (`cv2.resize`, `cv2.rectangle`, `cv2.circle`) take `(x, y)` = `(width, height)`!

### (b) How to Do It WITHOUT OpenCV (Manual 2D Convolution in NumPy) & Why We Need It

Let's implement a 3x3 Gaussian-like box blur in pure NumPy using sliding-window slicing:

```python
import numpy as np

gray = np.random.randint(0, 256, size=(100, 100), dtype=np.uint8).astype(np.float32)
# Manual 3x3 mean filter via shifted array slices (no Python pixel loops!)
padded = np.pad(gray, pad_width=1, mode="reflect")
blurred_manual = (
    padded[:-2, :-2] + padded[:-2, 1:-1] + padded[:-2, 2:]
    + padded[1:-1, :-2] + padded[1:-1, 1:-1] + padded[1:-1, 2:]
    + padded[2:, :-2] + padded[2:, 1:-1] + padded[2:, 2:]
) / 9.0
print("Manual 3x3 blur shape:", blurred_manual.shape)
```

**Why we need OpenCV:**
1. **Hardware-Accelerated C++ Speed**: Functions like `cv2.GaussianBlur`, `cv2.cvtColor`, and `cv2.resize` use CPU vector instructions (AVX2/NEON) and multi-threading under the hood—running 10x–100x faster than writing pixel loops in Python or NumPy.
2. **Purpose-Built Resize Modes**: Gives you `cv2.INTER_AREA` for shrinking images without wavy/moiré patterns, and `cv2.INTER_LINEAR` / `cv2.INTER_CUBIC` for enlarging images cleanly.
3. **Smart Noise Removal**: `cv2.bilateralFilter` smooths out grainy noise while keeping sharp object edges crisp, and `cv2.medianBlur` removes "salt-and-pepper" speckle noise without blurring edges.

### (c) Runnable Example: Color Spaces (BGR $\to$ RGB / HSV / Gray) & Filtering

```python
import cv2
import numpy as np

# Create synthetic BGR image (H=240, W=320, C=3)
bgr = np.zeros((240, 320, 3), dtype=np.uint8)
cv2.rectangle(bgr, (40, 40), (140, 140), (0, 255, 0), thickness=-1)    # Green box (B=0, G=255, R=0)
cv2.circle(bgr, (230, 120), 50, (0, 0, 255), thickness=-1)            # Red circle (B=0, G=0, R=255)

# 1. Color Space Conversions
rgb = cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)
gray = cv2.cvtColor(bgr, cv2.COLOR_BGR2GRAY)
hsv = cv2.cvtColor(bgr, cv2.COLOR_BGR2HSV)  # Hue [0..179], Sat [0..255], Val [0..255]

# Color-based segmentation in HSV (isolate pure green: Hue ~ 60 in OpenCV)
green_mask = cv2.inRange(hsv, np.array([45, 100, 100]), np.array([75, 255, 255]))
print(f"Green mask pixels detected: {int(np.sum(green_mask > 0))}")

# 2. Resizing & Blurring
downscaled = cv2.resize(bgr, (160, 120), interpolation=cv2.INTER_AREA)
gauss_blur = cv2.GaussianBlur(bgr, ksize=(5, 5), sigmaX=1.2)
bilateral = cv2.bilateralFilter(bgr, d=7, sigmaColor=50, sigmaSpace=50)
print(f"Downscaled: {downscaled.shape}, Gray: {gray.shape}, RGB: {rgb.shape}")
```

---

## 4. Edge Detection, Thresholding, Morphology & Contours

### (a) How Canny Edge Detection & Suzuki85 Contours Work Internally

1. **`cv2.Canny(gray, threshold1, threshold2)`** executes a 4-stage C++ pipeline:
   * Gaussian noise reduction ($5 \times 5$).
   * Sobel gradient magnitude $G = \sqrt{G_x^2 + G_y^2}$ and angle $\theta$.
   * **Non-Maximum Suppression (NMS)**: Thins thick gradient ridges to 1-pixel wide edges.
   * **Hysteresis Thresholding**: Edges $> \text{threshold2}$ are strong; edges between $\text{threshold1}$ and $\text{threshold2}$ are kept **only** if connected to a strong edge.
2. **Thresholding**:
   * **Otsu's Method** (`cv2.THRESH_BINARY + cv2.THRESH_OTSU`): Automatically computes the optimal global threshold minimizing intra-class variance for bimodal histograms.
   * **Adaptive Thresholding** (`cv2.adaptiveThreshold`): Computes a local threshold per pixel neighborhood—essential for documents photographed under uneven lighting/shadows!
3. **Morphological Operations**: `cv2.erode`, `cv2.dilate`, `MORPH_OPEN` (erosion $\to$ dilation: removes small white speckles), `MORPH_CLOSE` (dilation $\to$ erosion: fills small black holes inside objects).
4. **Contours (`cv2.findContours`)**: Uses the **Suzuki85** border-following algorithm on binary `(H, W)` masks to extract polygon boundaries (`[(N, 1, 2)]`), bounding boxes (`cv2.boundingRect`), and areas (`cv2.contourArea`).

### (b) Runnable Example: Canny, Adaptive Thresholding, Morphology & Contours

```python
import cv2
import numpy as np

# 1. Create synthetic grayscale scene with uneven lighting + 2 objects
h, w = 250, 350
gradient_bg = np.tile(np.linspace(180, 240, w, dtype=np.uint8), (h, 1))
cv2.rectangle(gradient_bg, (40, 50), (130, 160), 40, thickness=-1)   # Dark rectangle
cv2.circle(gradient_bg, (240, 130), 45, 35, thickness=-1)            # Dark circle

# 2. Canny Edge Detection
edges = cv2.Canny(gradient_bg, threshold1=50, threshold2=150)

# 3. Adaptive Thresholding (INV so dark objects become white foreground=255)
binary = cv2.adaptiveThreshold(
    gradient_bg, 255, cv2.ADAPTIVE_THRESH_GAUSSIAN_C, cv2.THRESH_BINARY_INV, blockSize=31, C=10
)

# 4. Morphological Close to fill any interior gaps
kernel = cv2.getStructuringElement(cv2.MORPH_RECT, (5, 5))
cleaned = cv2.morphologyEx(binary, cv2.MORPH_CLOSE, kernel)

# 5. Extract Contours & Bounding Boxes
contours, _ = cv2.findContours(cleaned, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
print(f"Detected {len(contours)} objects:")
for i, cnt in enumerate(contours):
    area = cv2.contourArea(cnt)
    if area < 100:  # Filter tiny noise
        continue
    x, y, bw, bh = cv2.boundingRect(cnt)
    perimeter = cv2.arcLength(cnt, closed=True)
    print(f"  Object {i}: bbox=({x}, {y}, {bw}, {bh}), area={area:.1f}, perimeter={perimeter:.1f}")
```

---

## 5. Video Streams: `cv2.VideoCapture` & `cv2.VideoWriter`

### (a) Description & Performance Considerations

* **`cv2.VideoCapture(source)`**: Reads frames from a local file (`"video.mp4"`), webcam (`0`), or RTSP IP camera stream (`"rtsp://..."`).
* **`cv2.VideoWriter(path, fourcc, fps, (W, H))`**: Encodes frames to MP4/AVI.
* **Critical Production Rule**: Always wrap `VideoCapture` and `VideoWriter` in `try ... finally: cap.release()` (or a Python context manager) so OS file descriptors and camera locks are never leaked. For RTSP streams, decode in a dedicated background thread so the queue doesn't lag behind real time.

```python
from pathlib import Path
import cv2
import numpy as np

video_path = Path("synthetic_demo.mp4")
w, h, fps = 320, 240, 15
fourcc = cv2.VideoWriter_fourcc(*"mp4v")

# 1. Write a 15-frame synthetic video
writer = cv2.VideoWriter(str(video_path), fourcc, fps, (w, h))
try:
    for i in range(15):
        frame = np.zeros((h, w, 3), dtype=np.uint8)
        cv2.circle(frame, (30 + i * 18, 120), 20, (0, 220, 255), -1)
        writer.write(frame)
finally:
    writer.release()

# 2. Read & process frames back
cap = cv2.VideoCapture(str(video_path))
frame_count = 0
try:
    while cap.isOpened():
        ok, frame = cap.read()
        if not ok:
            break
        frame_count += 1
finally:
    cap.release()

print(f"Processed {frame_count} video frames successfully.")
video_path.unlink(missing_ok=True)
```

---

## 6. Deep Neural Network Inference with `cv2.dnn` (ONNX / YOLO)

### (a) Description & I/O

OpenCV's `cv2.dnn` module runs pre-trained **ONNX**, **TensorFlow**, and **PyTorch-exported** vision models (ResNet, MobileNet, YOLOv8) in pure C++ **without requiring PyTorch or TensorFlow at inference time!**

* **`cv2.dnn.blobFromImage(image, scalefactor=1/255.0, size=(640, 640), mean=(0,0,0), swapRB=True, crop=False)`**:
  * Input: `(H, W, 3)` `uint8` BGR image.
  * Output: **`(1, 3, H_out, W_out)` `float32` NCHW tensor** (swaps BGR $\to$ RGB if `swapRB=True`, scales pixels, and transposes `HWC -> NCHW` in one C++ call!).
* **Backends**:
  * Default: `cv2.dnn.DNN_BACKEND_OPENCV` + `cv2.dnn.DNN_TARGET_CPU`
  * GPU: `net.setPreferableBackend(cv2.dnn.DNN_BACKEND_CUDA)` + `cv2.dnn.DNN_TARGET_CUDA_FP16`

```python
import cv2
import numpy as np

# Simulate a 480x640 BGR camera frame
bgr_frame = np.random.randint(0, 256, size=(480, 640, 3), dtype=np.uint8)

# Convert BGR HWC uint8 -> RGB NCHW float32 normalized to [0, 1] for ResNet/YOLO ONNX
blob = cv2.dnn.blobFromImage(
    bgr_frame,
    scalefactor=1.0 / 255.0,
    size=(224, 224),
    mean=(0.0, 0.0, 0.0),
    swapRB=True,
    crop=False,
)
print(f"DNN Blob shape: {blob.shape}, dtype: {blob.dtype}, range: [{blob.min():.3f}, {blob.max():.3f}]")

# Usage with an ONNX file:
# net = cv2.dnn.readNetFromONNX("yolov8n.onnx")
# net.setInput(blob)
# outputs = net.forward()
```

---

## 7. Final Real-Time Project: Automated Document & PCB Defect Inspection Pipeline

This complete, self-contained Computer Vision pipeline simulates an industrial **Printed Circuit Board (PCB) / Document Inspection** system:
1. Generates a high-resolution synthetic PCB board image with copper traces, IC chips, and simulated solder defects.
2. Uses **OpenCV** (`cvtColor`, `GaussianBlur`, `adaptiveThreshold`, `morphologyEx`, `findContours`) to detect components and isolate defects by area/aspect-ratio filtering.
3. Annotates bounding boxes & inspection labels onto the image.
4. Prepares a normalized `(1, 3, 224, 224)` **DNN-ready blob** for downstream defect classification.
5. Uses **Pillow (`PIL`)** to generate a crisp WebP thumbnail and apply a semi-transparent `"INSPECTED"` watermark.

```python
"""
Automated Document & PCB Defect Inspection Pipeline
===================================================
Combines OpenCV (cv2) + Pillow (PIL) + cv2.dnn blob preprocessing.
"""

from __future__ import annotations

from dataclasses import dataclass
from io import BytesIO
import cv2
import numpy as np
from PIL import Image, ImageDraw


@dataclass(frozen=True)
class InspectionFinding:
    finding_id: int
    bbox: tuple[int, int, int, int]  # (x, y, w, h)
    area: float
    classification: str  # "COMPONENT" or "DEFECT_ALERT"


def generate_synthetic_pcb(width: int = 640, height: int = 480) -> np.ndarray:
    """Generates a realistic BGR PCB image with ICs, pads, and small solder defects."""
    rng = np.random.default_rng(42)
    # Dark green solder-mask background (BGR)
    pcb = np.full((height, width, 3), fill_value=(35, 95, 25), dtype=np.uint8)
    # Add subtle sensor noise
    noise = rng.integers(-6, 7, size=pcb.shape, dtype=np.int16)
    pcb = np.clip(pcb.astype(np.int16) + noise, 0, 255).astype(np.uint8)

    # Draw bright copper IC components
    cv2.rectangle(pcb, (80, 70), (220, 190), (200, 210, 215), thickness=-1)
    cv2.rectangle(pcb, (320, 90), (520, 230), (195, 205, 210), thickness=-1)
    cv2.circle(pcb, (160, 340), 45, (190, 200, 205), thickness=-1)

    # Inject 2 small bright solder-splash defects
    cv2.circle(pcb, (275, 310), 11, (225, 235, 240), thickness=-1)
    cv2.rectangle(pcb, (480, 350), (505, 372), (225, 235, 240), thickness=-1)
    return pcb


def inspect_pcb(bgr_img: np.ndarray) -> tuple[np.ndarray, list[InspectionFinding], np.ndarray]:
    """Runs CV inspection, annotates findings, and prepares a DNN inference blob."""
    gray = cv2.cvtColor(bgr_img, cv2.COLOR_BGR2GRAY)
    blurred = cv2.GaussianBlur(gray, (5, 5), sigmaX=1.0)

    # Otsu thresholding separates bright metallic pads/defects from dark PCB mask
    _, binary = cv2.threshold(blurred, 0, 255, cv2.THRESH_BINARY + cv2.THRESH_OTSU)

    # Morphological closing cleans micro-speckles inside metallic regions
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))
    cleaned = cv2.morphologyEx(binary, cv2.MORPH_CLOSE, kernel)

    contours, _ = cv2.findContours(cleaned, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)

    annotated = bgr_img.copy()
    findings: list[InspectionFinding] = []

    for idx, cnt in enumerate(contours, start=1):
        area = float(cv2.contourArea(cnt))
        if area < 150.0:
            continue
        x, y, w, h = cv2.boundingRect(cnt)

        # Heuristic: small isolated blobs (< 1500 px^2) are solder-splash defect alerts
        is_defect = area < 1500.0
        label = "DEFECT_ALERT" if is_defect else "COMPONENT"
        color = (0, 0, 255) if is_defect else (255, 200, 0)  # Red for defect, Cyan for OK

        cv2.rectangle(annotated, (x, y), (x + w, y + h), color, thickness=2)
        cv2.putText(annotated, f"{label} ({int(area)})", (x, max(y - 6, 15)), cv2.FONT_HERSHEY_SIMPLEX, 0.45, color, 1)

        findings.append(InspectionFinding(finding_id=idx, bbox=(x, y, w, h), area=area, classification=label))

    # Prepare NCHW float32 blob for optional downstream ONNX/ResNet classifier
    dnn_blob = cv2.dnn.blobFromImage(bgr_img, scalefactor=1.0 / 255.0, size=(224, 224), swapRB=True)
    return annotated, findings, dnn_blob


def export_watermarked_thumbnail(annotated_bgr: np.ndarray, thumb_size: tuple[int, int] = (320, 240)) -> bytes:
    """Converts OpenCV BGR -> Pillow RGB, watermarks, thumbnails, and encodes as WebP."""
    rgb = cv2.cvtColor(annotated_bgr, cv2.COLOR_BGR2RGB)
    pil_img = Image.fromarray(rgb).convert("RGBA")

    # Draw semi-transparent watermark overlay
    overlay = Image.new("RGBA", pil_img.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)
    draw.rectangle([10, 10, 185, 36], fill=(0, 0, 0, 140))
    draw.text((18, 16), "QA INSPECTED - PASS/FAIL", fill=(255, 255, 255, 230))

    composited = Image.alpha_composite(pil_img, overlay).convert("RGB")
    composited.thumbnail(thumb_size, resample=Image.Resampling.LANCZOS)

    out_buf = BytesIO()
    composited.save(out_buf, format="WEBP", quality=85)
    return out_buf.getvalue()


def main() -> None:
    pcb_bgr = generate_synthetic_pcb()
    annotated_bgr, findings, dnn_blob = inspect_pcb(pcb_bgr)
    webp_bytes = export_watermarked_thumbnail(annotated_bgr)

    print(f"Inspection Complete | Total Findings: {len(findings)}")
    for f in findings:
        print(f"  #{f.finding_id} | {f.classification:12s} | bbox={f.bbox} | area={f.area:.1f}")
    print(f"DNN Blob Ready: shape={dnn_blob.shape}, dtype={dnn_blob.dtype}")
    print(f"Watermarked WebP Thumbnail: {len(webp_bytes):,} bytes")


if __name__ == "__main__":
    main()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 22: PyTorch & Deep Learning](22_pytorch_neural_networks_and_deep_learning.md) | [➡️ Module 24: GenAI, Transformers, Embeddings & RAG](24_genai_transformers_embeddings_and_rag.md) |
| :--- | :--- | :--- |


---

## 8. Deep Technical Internals: Pillow, OpenCV `cv::Mat`, Kernels & Video Pipelines

### 8.1 Pillow (`PIL`) Lazy Decoding, EXIF Orientation Traps & ICC Profiles

1. **Lazy Decoding (`Image.open()`):**
   `Image.open(path_or_bytes)` only reads the file header (dimensions, format, mode, EXIF) and **does not decode pixel bytes** until `.load()`, `.getdata()`, `.resize()`, or `np.asarray(img)` is called.
   - **File-Descriptor Leak Trap:** If you do `img = Image.open(path)` without a `with` block and never call `.load()`, the file descriptor remains open until GC runs! Use `with Image.open(path) as img: img.load()` or `BytesIO` to close immediately.
   - **Decompression Bomb Guard:** Pillow enforces `Image.MAX_IMAGE_PIXELS` (~89M pixels) and raises `DecompressionBombError` on maliciously crafted 100k x 100k PNGs that expand to 30 GB of RAM. Never set `Image.MAX_IMAGE_PIXELS = None` on untrusted user uploads.
2. **EXIF Orientation Trap (`Orientation` Tag 274):**
   Smartphones store sensor pixels in landscape orientation and write an EXIF metadata tag (`Orientation = 6` for 90° CW, `3` for 180°, `8` for 270°).
   - `cv2.imread()` (in older builds or with `IMREAD_IGNORE_ORIENTATION`) or `img.resize()` without transposing ignores/strips EXIF tags, resulting in **sideways or upside-down images** entering OCR/face models!
   - **Fix:** Always call `img = ImageOps.exif_transpose(img)` immediately after `Image.open()` before converting to NumPy or resizing.
3. **ICC Color Profiles (sRGB vs. Display P3 / AdobeRGB / CMYK):**
   iPhone photos often embed a wide-gamut `Display P3` ICC profile, while print PDFs use `CMYK`. Converting directly with `.convert("RGB")` ignores the ICC profile and shifts skin tones/reds. Use `PIL.ImageCms.profileToProfile(img, src_profile, srgb_profile, outputMode="RGB")` to normalize to sRGB before ML inference.

### 8.2 OpenCV `cv::Mat` Memory Layout & Zero-Copy NumPy Sharing

In Python (`cv2`), every image is a `numpy.ndarray` backed by a C++ `cv::Mat` buffer:
- **BGR vs. RGB Channel Order:** OpenCV defaults to **BGR** (`[B, G, R]`) for historical Windows BMP/DirectShow compatibility, whereas Pillow, Matplotlib, and PyTorch/ONNX vision models expect **RGB**.
- **Strides & Non-Contiguous Slice Trap:** Slicing `rgb = bgr[:, :, ::-1]` creates a **negative-stride non-contiguous view** (`rgb.flags['C_CONTIGUOUS'] == False`). Passing a non-contiguous slice to C/C++ bindings (`cv2`, `ctypes`, `PyTorch` `torch.from_numpy`) either triggers a silent copy or raises `ValueError: At least one stride in the given array is negative`. Always use `cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)` or `np.ascontiguousarray(bgr[:, :, ::-1])`.
- **In-Place vs. Copy Semantics:** `cv2.rectangle(img, ...)` and `cv2.putText(img, ...)` mutate `img` **in-place** and return it. Always `.copy()` before annotating if downstream models need the clean image!

### 8.3 Mathematical Kernels: Gaussian, Sobel, Canny & Morphological Ops

1. **Gaussian Blur (`cv2.GaussianBlur`):**
   Convolves with a 2D separable kernel $G(x, y) = \frac{1}{2\pi\sigma^2} \exp\left(-\frac{x^2+y^2}{2\sigma^2}\right)$. Because it is separable ($G(x,y) = g(x) g(y)^T$), OpenCV computes two 1D passes in $O(k)$ instead of $O(k^2)$ per pixel.
2. **Sobel Edge Gradients (`cv2.Sobel`):**
   Approximates horizontal and vertical derivatives using smoothed $3\times 3$ kernels:

   $$G_x = \begin{bmatrix} -1 & 0 & 1 \\ -2 & 0 & 2 \\ -1 & 0 & 1 \end{bmatrix} * I, \qquad G_y = \begin{bmatrix} -1 & -2 & -1 \\ 0 & 0 & 0 \\ 1 & 2 & 1 \end{bmatrix} * I$$

   Gradient magnitude is $M = \sqrt{G_x^2 + G_y^2}$ and orientation is $\theta = \text{atan2}(G_y, G_x)$.
   - **Uint8 Overflow Trap:** `cv2.Sobel(gray, cv2.CV_8U, 1, 0)` clips negative gradients (white-to-black edges) to `0`! Always compute into `cv2.CV_64F` or `cv2.CV_16S`, then take `cv2.convertScaleAbs()`.
3. **Canny Edge Detector (`cv2.Canny`):**
   4-stage pipeline: (1) Gaussian noise reduction -> (2) Sobel magnitude & angle -> (3) **Non-Maximum Suppression (NMS)** thinning edges to 1-pixel width -> (4) **Hysteresis Thresholding** (`threshold1` low, `threshold2` high): pixels $> \text{high}$ are strong edges; pixels between $\text{low}$ and $\text{high}$ are kept *only* if 8-connected to a strong edge.
4. **Morphological Operations (`cv2.morphologyEx`):**
   Given structuring element $B$ (e.g., `cv2.getStructuringElement(cv2.MORPH_RECT, (5, 5))`):
   - **Erosion ($A \ominus B$):** Minimum filter; shrinks bright regions, removes isolated white speckle noise.
   - **Dilation ($A \oplus B$):** Maximum filter; expands bright regions, bridges broken strokes.
   - **Opening ($A \circ B = (A \ominus B) \oplus B$):** Erosion followed by dilation; removes small bright noise while preserving large object area.
   - **Closing ($A \bullet B = (A \oplus B) \ominus B$):** Dilation followed by erosion; fills small dark pinholes inside bright objects.
   - **Connected Components (`cv2.connectedComponentsWithStats`):** Labels all 4- or 8-connected foreground blobs in one pass, returning `(num_labels, labels, stats, centroids)` where `stats[i]` gives `[x, y, w, h, area]`.

### 8.4 Perspective Homography (`getPerspectiveTransform` & `warpPerspective`)

A 2D planar homography maps document/license-plate corners $(x, y)$ in camera space to canonical rectified coordinates $(x', y')$ via a $3\times 3$ projective matrix $H$ (8 degrees of freedom, requiring 4 non-collinear point pairs):

$$\begin{bmatrix} w x' \\ w y' \\ w \end{bmatrix} = H \begin{bmatrix} x \\ y \\ 1 \end{bmatrix}$$

- `H = cv2.getPerspectiveTransform(src_4pts, dst_4pts)` solves the exact $8\times 8$ linear system for 4 corners.
- `H, mask = cv2.findHomography(src_pts, dst_pts, cv2.RANSAC, 5.0)` uses **RANSAC** when matching $N > 4$ ORB/SIFT keypoints to reject outlier matches.
- `rectified = cv2.warpPerspective(img, H, (width, height), flags=cv2.INTER_CUBIC)` produces a flat, top-down crop ready for OCR.

### 8.5 `VideoCapture` Ring-Buffer Frame Drops & `cv2.dnn` Inference

- **RTSP / Webcam Ring-Buffer Lag:** `cv2.VideoCapture` buffers 2–5 decoded frames internally in FFmpeg/GStreamer. If your inference loop takes 100 ms per frame on a 30 FPS stream (33 ms/frame), `cap.read()` returns **increasingly stale frames** from seconds ago!
  - **Fix:** Set `cap.set(cv2.CAP_PROP_BUFFERSIZE, 1)` or run a dedicated producer thread that continuously calls `cap.grab()` and overwrites a single `latest_frame` slot.
- **OpenCV `cv2.dnn.blobFromImage`:** Performs resize, mean subtraction `(R_mean, G_mean, B_mean)`, scaling (`1/std` or `1/255`), BGR->RGB swap (`swapRB=True`), and HWC->NCHW transpose in a single C++ pass—ideal for zero-PyTorch-dependency ONNX serving via `cv2.dnn.readNetFromONNX()`.

---

## 9. Complete API & Hyperparameter Reference Tables

### 9.1 Pillow (`PIL.Image` / `ImageOps`) Reference

| Method / Parameter | Purpose | Production Guidance |
| :--- | :--- | :--- |
| `ImageOps.exif_transpose(img)` | Physically rotates image per EXIF Orientation tag | **Mandatory** before any resize/crop/NumPy conversion |
| `img.convert("RGB")` | Strips alpha / converts `L`, `RGBA`, `P`, `CMYK` -> 3-channel RGB | Always call before feeding into CV/DL models (prevents 4-channel crashes) |
| `img.thumbnail((w, h), Resampling.LANCZOS)` | In-place aspect-ratio-preserving downscale | Never upscales; `LANCZOS` gives sharpest downsampled thumbnails |
| `img.resize((w, h), Resampling.BILINEAR)` | Exact `(w, h)` resize (may stretch aspect ratio) | Use `ImageOps.pad(img, (w, h))` for letterbox padding without distortion |
| `img.save(buf, format="WEBP", quality=85, method=4)` | High-efficiency lossy/lossless web encoding | WebP is 25–35% smaller than JPEG at equivalent SSIM |
| `Image.MAX_IMAGE_PIXELS` | Decompression bomb pixel limit | Keep default (~89M px) for untrusted user uploads |

### 9.2 OpenCV (`cv2`) Core Functions & Interpolation / Threshold Flags

| Function / Flag | Key Parameters | Production Notes |
| :--- | :--- | :--- |
| `cv2.imread(path, flags)` | `IMREAD_COLOR`, `IMREAD_GRAYSCALE`, `IMREAD_UNCHANGED` | Returns `None` (no exception!) if path is missing or corrupt—always check `if img is None:` |
| `cv2.imdecode(np.frombuffer(b, np.uint8), ...)` | `IMREAD_COLOR` | Zero-disk-I/O decoding from HTTP/S3 bytes |
| `cv2.resize(img, (w, h), interpolation=...)` | `INTER_AREA` (shrink), `INTER_CUBIC`/`INTER_LINEAR` (grow) | Always use `INTER_AREA` when downscaling to prevent aliasing/moiré |
| `cv2.threshold(gray, 0, 255, THRESH_BINARY + THRESH_OTSU)` | `thresh=0`, `maxval=255` | Otsu automatically computes optimal global threshold for bimodal histograms |
| `cv2.adaptiveThreshold(gray, 255, ADAPTIVE_THRESH_GAUSSIAN_C, THRESH_BINARY, blockSize=21, C=10)` | Odd `blockSize`, offset `C` | Essential for unevenly lit documents/receipts where Otsu fails |
| `cv2.connectedComponentsWithStats(mask, connectivity=8)` | `4` or `8` | Returns `stats` (`[x, y, w, h, area]`); index `0` is always the background! |
| `cv2.dnn.blobFromImage(img, scalefactor, size, mean, swapRB=True, crop=False)` | `size=(w, h)` | Produces `(1, C, H, W)` `float32` NCHW tensor for ONNX/Caffe/TF |

---

## 10. Production War Room: 6 Real-World RCAs

### RCA 1: Silent 15% Accuracy Drop from BGR vs. RGB Channel Swap
- **Symptom:** An image classifier trained in PyTorch (`torchvision` / Pillow RGB) dropped from 94% validation accuracy to 79% when deployed in a FastAPI service using `cv2.imdecode()`.
- **Root Cause:** `cv2.imdecode()` returns BGR, while the model expected RGB. Blue and red channels were swapped in every production request without raising any shape or dtype error.
- **Fix:** Added `cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)` (or `swapRB=True` in `cv2.dnn.blobFromImage`).
- **Prevention:** Add a unit test passing a pure-red `(255, 0, 0)` synthetic image through the preprocessing pipeline and asserting channel 0 > channel 2.

### RCA 2: Mobile Document OCR Fails on 30% of Portrait Uploads (EXIF Orientation)
- **Symptom:** Receipt OCR worked on desktop scans but produced gibberish on iPhone portrait photos, even though the photos looked upright in macOS Preview.
- **Root Cause:** `cv2.resize` / `PIL.Image.convert("RGB")` ignored the JPEG EXIF `Orientation=6` tag, feeding sideways 90°-rotated pixels into the text detector.
- **Fix:** Inserted `img = ImageOps.exif_transpose(img)` immediately after `Image.open(BytesIO(raw_bytes))`.
- **Prevention:** Include rotated EXIF-tagged test fixtures (`Orientation` 3, 6, 8) in the OCR CI suite.

### RCA 3: `cv2.Sobel(..., cv2.CV_8U)` Erased Half of All Edges
- **Symptom:** An automated PCB trace detector missed all right-hand edges of copper pads.
- **Root Cause:** `cv2.Sobel(gray, cv2.CV_8U, 1, 0)` clamped negative derivatives (bright-to-dark transitions) to `0` because `uint8` cannot represent negative numbers.
- **Fix:** Computed `grad_x = cv2.Sobel(gray, cv2.CV_64F, 1, 0)` followed by `cv2.convertScaleAbs(grad_x)`.
- **Prevention:** Ban `cv2.CV_8U` as `ddepth` in Sobel/Laplacian linters.

### RCA 4: RTSP Camera Pipeline Processing 8-Second-Old Frames
- **Symptom:** A warehouse safety detector alerted 8 seconds after a person entered a restricted zone.
- **Root Cause:** `cv2.VideoCapture(rtsp_url)` buffered frames in FFmpeg's internal queue while YOLO inference ran at 8 FPS on a 30 FPS stream.
- **Fix:** Moved `cap.read()` into a dedicated daemon thread keeping only the newest frame (`queue.Queue(maxsize=1)` dropping old frames) and set `CAP_PROP_BUFFERSIZE=1`.
- **Prevention:** Stamp every captured frame with `time.monotonic()` and alert if `inference_time - capture_time > 500ms`.

### RCA 5: Pillow File Descriptor Exhaustion (`Too many open files`)
- **Symptom:** A batch thumbnailer crashed with `OSError: [Errno 24] Too many open files` after processing ~1,000 images.
- **Root Cause:** Code used `img = Image.open(path)` inside a helper that only inspected `img.size` without a `with` context manager or `.close()`, leaving OS file descriptors open until GC.
- **Fix:** Wrapped every `Image.open(path)` in `with Image.open(path) as img:`.
- **Prevention:** Run batch tests with `ulimit -n 256` in CI to catch leaked descriptors early.

### RCA 6: PNG Alpha Channel (`RGBA`) Crash in Normalization
- **Symptom:** Uploading transparent PNG product photos to a `/classify` endpoint raised `RuntimeError: The size of tensor a (4) must match the size of tensor b (3)`.
- **Root Cause:** PNGs with transparency decode as 4-channel `RGBA` (`H, W, 4`), whereas ImageNet normalization expected 3-channel `RGB`.
- **Fix:** Composite transparent PNGs onto a white background (`Image.alpha_composite(white_bg, img.convert("RGBA")).convert("RGB")`) before tensor conversion.
- **Prevention:** Test `/classify` against `L` (grayscale), `P` (palette), `RGBA`, and `CMYK` fixtures.


---

## 11. 16 Technical Deep-Dive Scenarios (Heavily Commented Runnable Code)

```python
"""
Module 23 Deep-Dive Scenarios (1-16):
Self-contained, runnable Computer Vision demonstrations using OpenCV, Pillow,
and NumPy on synthetic images (zero external files required).
"""
from __future__ import annotations

from io import BytesIO
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageOps


# ---------------------------------------------------------------------------
# Scenario 1: Pillow EXIF Orientation Trap & ImageOps.exif_transpose()
# ---------------------------------------------------------------------------
def scenario_01_exif_orientation_fix() -> None:
    # Create a tall portrait-labeled rectangle (120x60) and tag it Orientation=6 (90 deg CW)
    raw = Image.new("RGB", (120, 60), color=(30, 60, 180))
    draw = ImageDraw.Draw(raw)
    draw.rectangle([10, 10, 30, 50], fill=(255, 220, 0))

    exif = raw.getexif()
    exif[274] = 6  # 274 = Orientation tag (Rotate 90 CW)
    buf = BytesIO()
    raw.save(buf, format="JPEG", exif=exif.tobytes())
    buf.seek(0)

    with Image.open(buf) as loaded:
        before_size = loaded.size
        transposed = ImageOps.exif_transpose(loaded)
        after_size = transposed.size
    print(f"[S01] EXIF Orientation=6 | raw size={before_size} -> transposed size={after_size}")


# ---------------------------------------------------------------------------
# Scenario 2: Safe RGBA Transparency Compositing to RGB (No Black Halo)
# ---------------------------------------------------------------------------
def scenario_02_rgba_to_rgb_white_matte() -> None:
    rgba = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    draw = ImageDraw.Draw(rgba)
    draw.ellipse([12, 12, 52, 52], fill=(220, 40, 40, 180))  # Semi-transparent red circle

    # Naive .convert("RGB") drops alpha and leaves black/undefined RGB under transparent pixels
    white_bg = Image.new("RGBA", rgba.size, (255, 255, 255, 255))
    clean_rgb = Image.alpha_composite(white_bg, rgba).convert("RGB")
    arr = np.asarray(clean_rgb)
    # Corner pixel (0,0) must be pure white (255, 255, 255)
    print(f"[S02] Composited corner pixel={arr[0, 0].tolist()} | center pixel={arr[32, 32].tolist()}")


# ---------------------------------------------------------------------------
# Scenario 3: Zero-Copy OpenCV <-> NumPy Strides & Negative-Stride Trap
# ---------------------------------------------------------------------------
def scenario_03_cv_mat_strides_and_contiguity() -> None:
    bgr = np.zeros((100, 120, 3), dtype=np.uint8)
    bgr[:, :, 2] = 255  # Pure Red in BGR

    # Negative stride slice is non-contiguous!
    bad_rgb = bgr[:, :, ::-1]
    good_rgb = cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)
    print(
        f"[S03] slice C_CONTIGUOUS={bad_rgb.flags['C_CONTIGUOUS']} (strides={bad_rgb.strides}) | "
        f"cvtColor C_CONTIGUOUS={good_rgb.flags['C_CONTIGUOUS']} (strides={good_rgb.strides})"
    )


# ---------------------------------------------------------------------------
# Scenario 4: Separable Gaussian Blur vs. Bilateral Edge-Preserving Filter
# ---------------------------------------------------------------------------
def scenario_04_gaussian_vs_bilateral() -> None:
    img = np.zeros((120, 120), dtype=np.uint8)
    img[:, 60:] = 200  # Sharp step edge at x=60
    rng = np.random.default_rng(42)
    noisy = np.clip(img.astype(np.int16) + rng.normal(0, 15, img.shape), 0, 255).astype(np.uint8)

    gauss = cv2.GaussianBlur(noisy, (9, 9), sigmaX=2.0)
    bilat = cv2.bilateralFilter(noisy, d=9, sigmaColor=50, sigmaSpace=50)

    # Measure edge sharpness (gradient at x=60)
    g_edge = int(gauss[60, 62]) - int(gauss[60, 58])
    b_edge = int(bilat[60, 62]) - int(bilat[60, 58])
    print(f"[S04] Step-edge contrast | Gaussian={g_edge} (blurred) vs Bilateral={b_edge} (edge-preserved)")


# ---------------------------------------------------------------------------
# Scenario 5: Sobel CV_8U Overflow Trap vs. CV_64F Gradient Magnitude
# ---------------------------------------------------------------------------
def scenario_05_sobel_uint8_vs_float64() -> None:
    gray = np.zeros((60, 100), dtype=np.uint8)
    gray[:, 30:70] = 220  # Left edge: 0->220 (+), Right edge: 220->0 (-)

    sobel_u8 = cv2.Sobel(gray, cv2.CV_8U, 1, 0, ksize=3)
    sobel_f64 = cv2.Sobel(gray, cv2.CV_64F, 1, 0, ksize=3)
    sobel_abs = cv2.convertScaleAbs(sobel_f64)

    print(
        f"[S05] Left edge (u8={sobel_u8[30, 30]}, abs64={sobel_abs[30, 30]}) | "
        f"Right edge (u8={sobel_u8[30, 70]} LOST!, abs64={sobel_abs[30, 70]} PRESERVED)"
    )


# ---------------------------------------------------------------------------
# Scenario 6: Automatic Canny Thresholds via Median Intensity (Otsu-Free)
# ---------------------------------------------------------------------------
def scenario_06_auto_canny() -> None:
    img = np.full((128, 128), 40, dtype=np.uint8)
    cv2.circle(img, (64, 64), 35, 210, -1)
    blurred = cv2.GaussianBlur(img, (5, 5), 1.0)

    # Classic 0.66*median .. 1.33*median heuristic for adaptive Canny
    med = float(np.median(blurred))
    sigma = 0.33
    low = int(max(0, (1.0 - sigma) * med))
    high = int(min(255, (1.0 + sigma) * med))
    edges = cv2.Canny(blurred, low, high)
    print(f"[S06] Auto-Canny (low={low}, high={high}) | Edge pixels={int((edges > 0).sum())}")


# ---------------------------------------------------------------------------
# Scenario 7: Adaptive Thresholding vs. Otsu on Unevenly Lit Document
# ---------------------------------------------------------------------------
def scenario_07_adaptive_vs_otsu_lighting() -> None:
    # Simulate shadow gradient across a white page with dark text bars
    h, w = 120, 240
    illumination = np.linspace(60, 240, w, dtype=np.float32)[None, :]
    page = np.broadcast_to(illumination, (h, w)).copy()
    cv2.rectangle(page, (20, 40), (80, 55), 20, -1)   # Dark text in shadow region
    cv2.rectangle(page, (160, 40), (220, 55), 110, -1) # Text in bright region
    gray = page.astype(np.uint8)

    _, otsu = cv2.threshold(gray, 0, 255, cv2.THRESH_BINARY_INV + cv2.THRESH_OTSU)
    adapt = cv2.adaptiveThreshold(gray, 255, cv2.ADAPTIVE_THRESH_GAUSSIAN_C, cv2.THRESH_BINARY_INV, 25, 12)
    print(f"[S07] Otsu foreground px={int((otsu > 0).sum())} (shadow fails) | Adaptive foreground px={int((adapt > 0).sum())}")


# ---------------------------------------------------------------------------
# Scenario 8: Morphological Opening/Closing + Connected Components Filtering
# ---------------------------------------------------------------------------
def scenario_08_morphology_and_connected_components() -> None:
    mask = np.zeros((150, 200), dtype=np.uint8)
    cv2.rectangle(mask, (30, 30), (90, 90), 255, -1)    # Large part
    cv2.rectangle(mask, (120, 40), (170, 100), 255, -1) # Large part with pinhole
    mask[65:68, 140:143] = 0
    mask[10:12, 10:12] = 255  # Tiny 2x2 salt noise

    kernel = cv2.getStructuringElement(cv2.MORPH_RECT, (5, 5))
    opened = cv2.morphologyEx(mask, cv2.MORPH_OPEN, kernel)   # Removes 2x2 noise
    closed = cv2.morphologyEx(opened, cv2.MORPH_CLOSE, kernel) # Fills 3x3 pinhole

    num_labels, _, stats, centroids = cv2.connectedComponentsWithStats(closed, connectivity=8)
    # Index 0 is background
    blobs = [(int(stats[i, cv2.CC_STAT_AREA]), tuple(np.round(centroids[i], 1))) for i in range(1, num_labels)]
    print(f"[S08] Clean components={len(blobs)} | stats={blobs}")


# ---------------------------------------------------------------------------
# Scenario 9: Perspective Homography Document Dewarping (4-Point Transform)
# ---------------------------------------------------------------------------
def scenario_09_perspective_homography_dewarp() -> None:
    # Draw a tilted trapezoid document on a 300x300 canvas
    canvas = np.zeros((300, 300, 3), dtype=np.uint8)
    src_pts = np.array([[60, 50], [240, 80], [260, 250], [40, 220]], dtype=np.float32)
    cv2.fillConvexPoly(canvas, src_pts.astype(np.int32), (240, 240, 240))
    cv2.putText(canvas, "DOC", (110, 160), cv2.FONT_HERSHEY_SIMPLEX, 1.2, (20, 20, 200), 3)

    dst_w, dst_h = 200, 150
    dst_pts = np.array([[0, 0], [dst_w - 1, 0], [dst_w - 1, dst_h - 1], [0, dst_h - 1]], dtype=np.float32)
    H = cv2.getPerspectiveTransform(src_pts, dst_pts)
    warped = cv2.warpPerspective(canvas, H, (dst_w, dst_h), flags=cv2.INTER_CUBIC)
    print(f"[S09] Homography H cond={np.linalg.cond(H):.1f} | Rectified document shape={warped.shape}")


# ---------------------------------------------------------------------------
# Scenario 10: CLAHE Contrast Enhancement in LAB Color Space (No Hue Shift)
# ---------------------------------------------------------------------------
def scenario_10_clahe_lab_colorspace() -> None:
    bgr = np.full((100, 100, 3), (40, 50, 60), dtype=np.uint8)
    cv2.circle(bgr, (50, 50), 25, (60, 75, 95), -1)

    lab = cv2.cvtColor(bgr, cv2.COLOR_BGR2LAB)
    l_chan, a_chan, b_chan = cv2.split(lab)
    clahe = cv2.createCLAHE(clipLimit=2.5, tileGridSize=(8, 8))
    l_eq = clahe.apply(l_chan)
    enhanced = cv2.cvtColor(cv2.merge([l_eq, a_chan, b_chan]), cv2.COLOR_LAB2BGR)
    print(f"[S10] Original L std={l_chan.std():.2f} -> CLAHE L std={l_eq.std():.2f} | shape={enhanced.shape}")


# ---------------------------------------------------------------------------
# Scenario 11: Letterbox Padding (Aspect-Ratio Preserving YOLO/ViT Preprocess)
# ---------------------------------------------------------------------------
def scenario_11_letterbox_resize() -> None:
    img = np.full((100, 200, 3), 180, dtype=np.uint8)  # 2:1 wide image
    target_w, target_h = 224, 224
    h, w = img.shape[:2]
    scale = min(target_w / w, target_h / h)
    new_w, new_h = int(round(w * scale)), int(round(h * scale))
    resized = cv2.resize(img, (new_w, new_h), interpolation=cv2.INTER_AREA)

    pad_top = (target_h - new_h) // 2
    pad_bottom = target_h - new_h - pad_top
    pad_left = (target_w - new_w) // 2
    pad_right = target_w - new_w - pad_left
    letterboxed = cv2.copyMakeBorder(resized, pad_top, pad_bottom, pad_left, pad_right, cv2.BORDER_CONSTANT, value=(114, 114, 114))
    print(f"[S11] Letterbox (100x200 -> 224x224) | scale={scale:.2f} | pad_tb=({pad_top},{pad_bottom}) | out={letterboxed.shape}")


# ---------------------------------------------------------------------------
# Scenario 12: Bounding Box IoU & Non-Maximum Suppression (cv2.dnn.NMSBoxes)
# ---------------------------------------------------------------------------
def scenario_12_nms_boxes() -> None:
    # Overlapping [x, y, w, h] detections around the same object + 1 separate box
    boxes = [[50, 50, 80, 80], [55, 52, 78, 82], [52, 48, 82, 79], [200, 200, 60, 60]]
    scores = [0.91, 0.78, 0.85, 0.88]
    keep = cv2.dnn.NMSBoxes(boxes, scores, score_threshold=0.5, nms_threshold=0.4)
    kept_indices = np.asarray(keep).flatten().tolist()
    print(f"[S12] NMS reduced {len(boxes)} boxes -> {len(kept_indices)} kept indices={kept_indices}")


# ---------------------------------------------------------------------------
# Scenario 13: ORB Keypoint Matching + RANSAC Homography Outlier Rejection
# ---------------------------------------------------------------------------
def scenario_13_orb_ransac_matching() -> None:
    # Build textured synthetic scene so ORB detects plenty of corners
    rng = np.random.default_rng(7)
    base = np.zeros((200, 200), dtype=np.uint8)
    for _ in range(40):
        x, y = int(rng.integers(20, 180)), int(rng.integers(20, 180))
        cv2.rectangle(base, (x, y), (x + 14, y + 14), int(rng.integers(120, 255)), -1)

    M = cv2.getRotationMatrix2D((100, 100), angle=15, scale=1.0)
    rotated = cv2.warpAffine(base, M, (200, 200))

    orb = cv2.ORB_create(nfeatures=300)
    kp1, des1 = orb.detectAndCompute(base, None)
    kp2, des2 = orb.detectAndCompute(rotated, None)
    bf = cv2.BFMatcher(cv2.NORM_HAMMING, crossCheck=True)
    matches = sorted(bf.match(des1, des2), key=lambda m: m.distance)

    if len(matches) >= 4:
        pts1 = np.float32([kp1[m.queryIdx].pt for m in matches]).reshape(-1, 1, 2)
        pts2 = np.float32([kp2[m.trainIdx].pt for m in matches]).reshape(-1, 1, 2)
        _, inlier_mask = cv2.findHomography(pts1, pts2, cv2.RANSAC, 5.0)
        inliers = int(inlier_mask.sum()) if inlier_mask is not None else 0
        print(f"[S13] ORB matches={len(matches)} | RANSAC inliers={inliers}")


# ---------------------------------------------------------------------------
# Scenario 14: Normalized ImageNet NCHW Tensor via cv2.dnn.blobFromImage
# ---------------------------------------------------------------------------
def scenario_14_dnn_blob_normalization() -> None:
    bgr = np.full((256, 256, 3), (50, 120, 200), dtype=np.uint8)
    # ImageNet mean in RGB: (0.485, 0.456, 0.406) * 255 = (123.675, 116.28, 103.53)
    blob = cv2.dnn.blobFromImage(
        bgr, scalefactor=1.0 / 255.0, size=(224, 224),
        mean=(123.675, 116.28, 103.53), swapRB=True, crop=False
    )
    print(f"[S14] DNN NCHW blob shape={blob.shape}, dtype={blob.dtype}, channel_means={blob[0].mean(axis=(1, 2)).round(3)}")


# ---------------------------------------------------------------------------
# Scenario 15: Threaded Latest-Frame Ring Buffer Pattern (RTSP Lag Prevention)
# ---------------------------------------------------------------------------
def scenario_15_latest_frame_buffer() -> None:
    import threading
    import time

    class LatestFrameSlot:
        """Thread-safe single-slot buffer that always drops stale frames."""
        def __init__(self) -> None:
            self._lock = threading.Lock()
            self._frame: np.ndarray | None = None
            self._ts: float = 0.0

        def put(self, frame: np.ndarray) -> None:
            with self._lock:
                self._frame = frame
                self._ts = time.monotonic()

        def get_latest(self) -> tuple[np.ndarray | None, float]:
            with self._lock:
                return self._frame, self._ts

    slot = LatestFrameSlot()
    for i in range(5):
        slot.put(np.full((10, 10, 3), i, dtype=np.uint8))
    latest, ts = slot.get_latest()
    print(f"[S15] LatestFrameSlot retained frame_id={int(latest[0, 0, 0])} (dropped 4 stale frames)")


# ---------------------------------------------------------------------------
# Scenario 16: Pillow ImageOps.pad + WebP Memory-Budget Binary Search
# ---------------------------------------------------------------------------
def scenario_16_webp_size_budget_encoder() -> None:
    arr = np.random.default_rng(9).integers(0, 255, size=(256, 256, 3), dtype=np.uint8)
    img = ImageOps.pad(Image.fromarray(arr), (200, 200), method=Image.Resampling.LANCZOS, color=(255, 255, 255))

    target_bytes = 12_000
    lo, hi, best_buf = 20, 95, b""
    while lo <= hi:
        mid = (lo + hi) // 2
        buf = BytesIO()
        img.save(buf, format="WEBP", quality=mid)
        data = buf.getvalue()
        if len(data) <= target_bytes:
            best_buf = data
            lo = mid + 1
        else:
            hi = mid - 1
    print(f"[S16] Binary-searched WebP quality={hi} -> {len(best_buf):,} B (budget={target_bytes:,} B)")


if __name__ == "__main__":
    scenario_01_exif_orientation_fix()
    scenario_02_rgba_to_rgb_white_matte()
    scenario_03_cv_mat_strides_and_contiguity()
    scenario_04_gaussian_vs_bilateral()
    scenario_05_sobel_uint8_vs_float64()
    scenario_06_auto_canny()
    scenario_07_adaptive_vs_otsu_lighting()
    scenario_08_morphology_and_connected_components()
    scenario_09_perspective_homography_dewarp()
    scenario_10_clahe_lab_colorspace()
    scenario_11_letterbox_resize()
    scenario_12_nms_boxes()
    scenario_13_orb_ransac_matching()
    scenario_14_dnn_blob_normalization()
    scenario_15_latest_frame_buffer()
    scenario_16_webp_size_budget_encoder()
```


---

## 12. Advanced Geometric Vision, Frequency Domain, Optical Flow & Image Quality

### 12.1 Pinhole Camera Intrinsics ($K$) & Lens Distortion Removal

Real camera lenses introduce **radial distortion** (barrel/pincushion, coefficients $k_1, k_2, k_3$) and **tangential distortion** (lens-sensor tilt, $p_1, p_2$). Mapping 3D world coordinates $(X, Y, Z)$ to 2D pixel $(u, v)$ uses the $3\times 3$ intrinsic matrix $K$:

$$K = \begin{bmatrix} f_x & 0 & c_x \\ 0 & f_y & c_y \\ 0 & 0 & 1 \end{bmatrix}, \qquad \begin{bmatrix} u \\ v \\ 1 \end{bmatrix} \sim K [R \mid t] \begin{bmatrix} X \\ Y \\ Z \\ 1 \end{bmatrix}$$

- **Calibration Workflow:** Capture 15–25 checkerboard images at varied angles $\rightarrow$ `cv2.findChessboardCorners` + `cv2.cornerSubPix` $\rightarrow$ `cv2.calibrateCamera()` $\rightarrow$ persist `(K, dist_coeffs)` JSON.
- **Fast Video Undistortion:** Never call `cv2.undistort()` inside a 30 FPS loop (it recomputes the pixel remap grid every frame). Instead, precompute `mapx, mapy = cv2.initUndistortRectifyMap(K, dist, None, new_K, (w, h), cv2.CV_32FC1)` once at startup and call `cv2.remap(frame, mapx, mapy, cv2.INTER_LINEAR)` per frame!

### 12.2 2D Transformation Hierarchy (2 DOF to 8 DOF)

| Transform | DOF | Preserves | OpenCV Function | Typical Use Case |
| :--- | :---: | :--- | :--- | :--- |
| **Euclidean (Rigid)** | 3 | Lengths, angles | `cv2.estimateAffinePartial2D` (scale=1) | Video stabilization, template alignment |
| **Similarity** | 4 | Angles, length ratios | `cv2.estimateAffinePartial2D` | Face alignment (eyes + nose) |
| **Affine** | 6 | Parallel lines, area ratios | `cv2.getAffineTransform` / `warpAffine` | Deskewing sheared text lines |
| **Projective (Homography)** | 8 | Straight lines | `cv2.getPerspectiveTransform` / `warpPerspective` | Document/receipt 4-corner rectification |

### 12.3 Optical Flow: Lucas-Kanade (Sparse) vs. Farneback (Dense)

Optical flow estimates pixel velocity $(u, v)$ between frames $I(t)$ and $I(t+1)$ under the brightness constancy assumption $I_x u + I_y v + I_t = 0$:
- **Lucas-Kanade (`cv2.calcOpticalFlowPyrLK`):** Solves for $(u, v)$ in a local $w\times w$ window around corner features (`cv2.goodFeaturesToTrack`). Uses image pyramids (`maxLevel=3`) to handle large displacements $> 1\text{ px/frame}$.
- **Farneback (`cv2.calcOpticalFlowFarneback`):** Approximates each neighborhood with quadratic polynomials to produce a dense `(H, W, 2)` `(dx, dy)` flow field—ideal for crowd motion, conveyor-belt speed, and camera pan estimation.

### 12.4 2D Frequency-Domain Filtering (FFT) & Image Quality Assessment (IQA)

- **2D FFT (`np.fft.fft2` + `np.fft.fftshift`):** Periodic banding, halftone screen patterns, and sensor scanlines appear as bright symmetric spikes away from the DC center in the log-magnitude spectrum $\log(1 + |F(u, v)|)$. Zeroing small notch masks at those frequency spikes and inverting (`np.fft.ifft2`) removes periodic noise without blurring sharp edges!
- **Automated Quality Gates Before OCR / ML Inference:**
  1. **Blur Detection:** `cv2.Laplacian(gray, cv2.CV_64F).var()`. Sharp text/images typically score $> 100$; motion-blurred uploads score $< 30$.
  2. **Exposure Clipping:** Fraction of pixels at `0` (crushed shadows) or `255` (blown-out highlights) $> 15\%$ signals failed capture.
  3. **PSNR & SSIM:** Track Peak Signal-to-Noise Ratio ($10 \log_{10}(255^2 / \text{MSE})$) and Structural Similarity when tuning JPEG/WebP compression levels.

### 12.5 Complete Color-Space & Morphological Operation Matrix

| Operation / Flag | Input -> Output | Mathematical / Practical Effect |
| :--- | :--- | :--- |
| `cv2.COLOR_BGR2GRAY` | 3-ch -> 1-ch | $0.299 R + 0.587 G + 0.114 B$ luminance |
| `cv2.COLOR_BGR2HSV` | 3-ch -> 3-ch | Separates Hue (`0..179` in uint8!), Saturation (`0..255`), Value (`0..255`) |
| `cv2.COLOR_BGR2LAB` | 3-ch -> 3-ch | Perceptually uniform; apply CLAHE only to `L` channel |
| `cv2.MORPH_GRADIENT` | `dilate - erode` | Extracts hollow object outlines / boundaries |
| `cv2.MORPH_TOPHAT` | `src - open(src)` | Extracts small bright features (text/spots) on uneven bright backgrounds |
| `cv2.MORPH_BLACKHAT` | `close(src) - src` | Extracts small dark features (cracks/barcodes) on uneven dark backgrounds |

---

## 13. Extended Deep-Dive Scenarios (17–26): Calibration, Flow, FFT, IQA & Stitching

```python
"""
Module 23 Extended Deep-Dive Scenarios (17-26):
Self-contained runnable demonstrations of precomputed undistort remapping,
affine deskewing, Lucas-Kanade & Farneback optical flow, MOG2 background
subtraction, 2D FFT periodic noise notch filtering, Laplacian blur & exposure
quality gates, multi-scale template matching, and contour hierarchy analysis.
"""
from __future__ import annotations

import cv2
import numpy as np


# ---------------------------------------------------------------------------
# Scenario 17: Fast Precomputed Lens Undistortion (initUndistortRectifyMap)
# ---------------------------------------------------------------------------
def scenario_17_fast_undistort_remap() -> None:
    h, w = 240, 320
    # Typical pinhole intrinsics + barrel distortion (k1 = -0.28)
    K = np.array([[280.0, 0.0, w / 2.0], [0.0, 280.0, h / 2.0], [0.0, 0.0, 1.0]], dtype=np.float64)
    dist = np.array([-0.28, 0.08, 0.0, 0.0, 0.0], dtype=np.float64)

    new_K, roi = cv2.getOptimalNewCameraMatrix(K, dist, (w, h), alpha=0.0)
    mapx, mapy = cv2.initUndistortRectifyMap(K, dist, None, new_K, (w, h), cv2.CV_32FC1)

    grid = np.zeros((h, w, 3), dtype=np.uint8)
    for x in range(0, w, 32):
        cv2.line(grid, (x, 0), (x, h - 1), (0, 220, 0), 1)
    undistorted = cv2.remap(grid, mapx, mapy, interpolation=cv2.INTER_LINEAR)
    print(f"[S17] Precomputed remap ready | valid ROI={roi} | undistorted shape={undistorted.shape}")


# ---------------------------------------------------------------------------
# Scenario 18: Automatic Document Deskewing via minAreaRect + warpAffine
# ---------------------------------------------------------------------------
def scenario_18_document_deskew_affine() -> None:
    canvas = np.zeros((200, 300), dtype=np.uint8)
    # Draw rotated text block at -12 degrees
    rect = ((150, 100), (180, 40), -12.0)
    box = np.int32(cv2.boxPoints(rect))
    cv2.fillConvexPoly(canvas, box, 255)

    coords = np.column_stack(np.where(canvas > 0))[:, ::-1]  # (x, y)
    _, _, angle = cv2.minAreaRect(coords.astype(np.float32))
    if angle < -45:
        angle += 90.0
    M = cv2.getRotationMatrix2D((150, 100), angle, 1.0)
    deskewed = cv2.warpAffine(canvas, M, (300, 200), flags=cv2.INTER_CUBIC, borderValue=0)
    print(f"[S18] Detected skew angle={angle:.2f} deg | Deskewed foreground px={int((deskewed > 127).sum())}")


# ---------------------------------------------------------------------------
# Scenario 19: Sparse Optical Flow (Shi-Tomasi Corners + Lucas-Kanade)
# ---------------------------------------------------------------------------
def scenario_19_lucas_kanade_optical_flow() -> None:
    frame1 = np.zeros((160, 160), dtype=np.uint8)
    cv2.rectangle(frame1, (40, 50), (80, 90), 255, -1)
    # Shift object by dx=+12, dy=+5 pixels
    M = np.float32([[1, 0, 12], [0, 1, 5]])
    frame2 = cv2.warpAffine(frame1, M, (160, 160))

    p0 = cv2.goodFeaturesToTrack(frame1, maxCorners=20, qualityLevel=0.01, minDistance=5)
    p1, status, _ = cv2.calcOpticalFlowPyrLK(frame1, frame2, p0, None, winSize=(15, 15), maxLevel=2)
    good_new = p1[status.flatten() == 1].reshape(-1, 2)
    good_old = p0[status.flatten() == 1].reshape(-1, 2)
    mean_shift = (good_new - good_old).mean(axis=0)
    print(f"[S19] LK tracked {len(good_new)} corners | estimated shift (dx, dy)={mean_shift.round(2).tolist()}")


# ---------------------------------------------------------------------------
# Scenario 20: Dense Optical Flow (Farneback) Motion Magnitude Gate
# ---------------------------------------------------------------------------
def scenario_20_farneback_dense_flow() -> None:
    f1 = np.zeros((120, 120), dtype=np.uint8)
    f2 = np.zeros((120, 120), dtype=np.uint8)
    cv2.circle(f1, (50, 60), 18, 220, -1)
    cv2.circle(f2, (58, 60), 18, 220, -1)  # Moved +8 px horizontally

    flow = cv2.calcOpticalFlowFarneback(f1, f2, None, 0.5, 3, 15, 3, 5, 1.2, 0)
    mag, _ = cv2.cartToPolar(flow[..., 0], flow[..., 1])
    moving_px = int((mag > 1.0).sum())
    print(f"[S20] Farneback dense flow | max_mag={mag.max():.2f} px | moving_pixels={moving_px}")


# ---------------------------------------------------------------------------
# Scenario 21: MOG2 Background Subtraction on Synthetic Conveyor Stream
# ---------------------------------------------------------------------------
def scenario_21_mog2_background_subtraction() -> None:
    fgbg = cv2.createBackgroundSubtractorMOG2(history=20, varThreshold=25, detectShadows=False)
    static_bg = np.full((120, 160, 3), 100, dtype=np.uint8)

    # Train background model for 15 frames
    for _ in range(15):
        _ = fgbg.apply(static_bg)

    # Introduce moving package
    frame_with_obj = static_bg.copy()
    cv2.rectangle(frame_with_obj, (60, 40), (100, 80), (20, 200, 230), -1)
    fg_mask = fgbg.apply(frame_with_obj, learningRate=0.0)
    print(f"[S21] MOG2 detected foreground pixels={int((fg_mask > 0).sum())} (expected ~1600)")


# ---------------------------------------------------------------------------
# Scenario 22: 2D FFT Notch Filter Removing Periodic Sensor Banding
# ---------------------------------------------------------------------------
def scenario_22_fft_periodic_noise_removal() -> None:
    h, w = 128, 128
    clean = np.full((h, w), 128.0, dtype=np.float32)
    cv2.circle(clean, (64, 64), 30, 220.0, -1)

    # Add strong horizontal sinusoidal banding at frequency u=16 cycles
    y = np.arange(h)[:, None]
    banding = 45.0 * np.sin(2.0 * np.pi * 16.0 * y / h)
    corrupted = np.clip(clean + banding, 0, 255)

    # 2D FFT + zero out the +/-16 vertical frequency spikes
    fshift = np.fft.fftshift(np.fft.fft2(corrupted))
    cy, cx = h // 2, w // 2
    fshift[cy - 16 - 1:cy - 16 + 2, cx - 1:cx + 2] = 0
    fshift[cy + 16 - 1:cy + 16 + 2, cx - 1:cx + 2] = 0
    restored = np.clip(np.real(np.fft.ifft2(np.fft.ifftshift(fshift))), 0, 255)

    mse_before = float(np.mean((clean - corrupted) ** 2))
    mse_after = float(np.mean((clean - restored) ** 2))
    print(f"[S22] 2D FFT Notch Filter | MSE before={mse_before:.1f} -> after={mse_after:.2f}")


# ---------------------------------------------------------------------------
# Scenario 23: Image Quality Gate (Laplacian Blur + Exposure Clipping + PSNR)
# ---------------------------------------------------------------------------
def scenario_23_image_quality_gate() -> None:
    sharp = np.zeros((128, 128), dtype=np.uint8)
    cv2.putText(sharp, "QA", (20, 85), cv2.FONT_HERSHEY_SIMPLEX, 2.5, 240, 4)
    blurred = cv2.GaussianBlur(sharp, (11, 11), 4.0)

    lap_sharp = float(cv2.Laplacian(sharp, cv2.CV_64F).var())
    lap_blur = float(cv2.Laplacian(blurred, cv2.CV_64F).var())
    psnr = float(cv2.PSNR(sharp, blurred))
    clipped_pct = float(((sharp == 0) | (sharp == 255)).mean())
    print(f"[S23] Laplacian var: sharp={lap_sharp:.1f} vs blur={lap_blur:.1f} | PSNR={psnr:.2f} dB | clipped={clipped_pct:.1%}")


# ---------------------------------------------------------------------------
# Scenario 24: Morphological Top-Hat for Uneven-Background Defect Extraction
# ---------------------------------------------------------------------------
def scenario_24_morphological_tophat() -> None:
    # Bright gradient background with small bright scratches
    bg = np.tile(np.linspace(40, 210, 160, dtype=np.uint8), (120, 1))
    cv2.line(bg, (30, 50), (60, 55), 255, 2)  # Tiny bright scratch
    kernel = cv2.getStructuringElement(cv2.MORPH_RECT, (11, 11))
    tophat = cv2.morphologyEx(bg, cv2.MORPH_TOPHAT, kernel)
    _, defect_mask = cv2.threshold(tophat, 30, 255, cv2.THRESH_BINARY)
    print(f"[S24] Top-Hat isolated scratch pixels={int((defect_mask > 0).sum())} despite 40..210 lighting ramp")


# ---------------------------------------------------------------------------
# Scenario 25: Normalized Cross-Correlation Template Matching (TM_CCOEFF_NORMED)
# ---------------------------------------------------------------------------
def scenario_25_template_matching() -> None:
    scene = np.full((150, 200), 50, dtype=np.uint8)
    template = np.full((30, 30), 50, dtype=np.uint8)
    cv2.circle(template, (15, 15), 10, 230, -1)
    # Place template at (x=110, y=70)
    scene[70:100, 110:140] = template

    res = cv2.matchTemplate(scene, template, cv2.TM_CCOEFF_NORMED)
    _, max_val, _, max_loc = cv2.minMaxLoc(res)
    print(f"[S25] Template matched at top-left={max_loc} (expected (110, 70)) | score={max_val:.4f}")


# ---------------------------------------------------------------------------
# Scenario 26: Contour Hierarchy Analysis (Nested Holes vs Outer Boundaries)
# ---------------------------------------------------------------------------
def scenario_26_contour_hierarchy() -> None:
    mask = np.zeros((160, 160), dtype=np.uint8)
    cv2.rectangle(mask, (20, 20), (140, 140), 255, -1)  # Outer parent
    cv2.rectangle(mask, (50, 50), (110, 110), 0, -1)   # Inner hole (child)

    contours, hierarchy = cv2.findContours(mask, cv2.RETR_CCOMP, cv2.CHAIN_APPROX_SIMPLE)
    # hierarchy[0][i] = [Next, Prev, First_Child, Parent]
    parents = sum(1 for h in hierarchy[0] if h[3] == -1)
    holes = sum(1 for h in hierarchy[0] if h[3] != -1)
    print(f"[S26] Contours={len(contours)} | outer_parents={parents} | inner_holes={holes}")


if __name__ == "__main__":
    scenario_17_fast_undistort_remap()
    scenario_18_document_deskew_affine()
    scenario_19_lucas_kanade_optical_flow()
    scenario_20_farneback_dense_flow()
    scenario_21_mog2_background_subtraction()
    scenario_22_fft_periodic_noise_removal()
    scenario_23_image_quality_gate()
    scenario_24_morphological_tophat()
    scenario_25_template_matching()
    scenario_26_contour_hierarchy()
```

---

## 14. Production Readiness Checklist (Computer Vision)

- [ ] **EXIF & Color Normalization:** `ImageOps.exif_transpose()` applied on all user uploads; alpha channels composited cleanly; BGR->RGB conversion unit-tested.
- [ ] **Contiguity & Dtype:** `np.ascontiguousarray()` or `cv2.cvtColor()` used instead of `[..., ::-1]` negative-stride slices; Sobel/Laplacian run in `CV_64F`.
- [ ] **Video Stream Freshness:** `VideoCapture` wrapped in a latest-frame ring-buffer thread with monotonic timestamps to prevent stale-frame lag.
- [ ] **Precomputed Remaps:** `initUndistortRectifyMap()` + `remap()` used for real-time lens undistortion; resize uses `INTER_AREA` for downscaling.
- [ ] **Quality Gates:** Automated Laplacian blur and exposure-clipping checks reject unusable frames before expensive OCR/DNN inference.
- [ ] **Resource Safety:** `Image.MAX_IMAGE_PIXELS` enforced against decompression bombs; all `Image.open()` calls wrapped in `with` blocks.


---

## 15. Classical Segmentation, Hough Geometry, Pyramids, Color Quantization & Shape Descriptors

### 15.1 Distance Transform + Watershed for Touching Object Splitting

`cv2.connectedComponentsWithStats` merges touching or overlapping objects (cells, pills, screws on a conveyor) into a single blob. The **Distance Transform + Watershed** pipeline splits them cleanly:
1. Compute Euclidean distance to the nearest zero pixel: `dist = cv2.distanceTransform(binary_mask, cv2.DIST_L2, 5)`.
2. Threshold `dist > 0.5 * dist.max()` to extract **sure foreground** seeds (isolated centers of each touching object).
3. Dilate `binary_mask` to get **sure background**, and label unknown boundary pixels as `0`, background as `1`, and each seed as `2, 3, ...`.
4. Run `cv2.watershed(bgr_img, markers)`: pixels on watershed boundaries are marked `-1`, cleanly separating touching instances!

### 15.2 Hough Line (`HoughLinesP`) & Hough Circle (`HoughCircles`) Geometry

- **Probabilistic Hough Lines (`cv2.HoughLinesP`):** Maps edge pixels $(x, y)$ into $(\rho, \theta)$ accumulator space ($\rho = x\cos\theta + y\sin\theta$). Key parameters: `rho=1`, `theta=np.pi/180`, `threshold` (min votes), `minLineLength`, `maxLineGap` (bridges dashed lines).
- **Hough Circles (`cv2.HoughCircles`):** Uses `HOUGH_GRADIENT` (edge gradients vote along normal rays for circle centers, then radius histogramming). Always blur first (`GaussianBlur` / `medianBlur`) and set tight `minDist`, `minRadius`, `maxRadius` to suppress false circles.

### 15.3 Contour Shape Descriptor Reference Table

| Descriptor | Formula / OpenCV Call | Geometric Meaning & Invariance |
| :--- | :--- | :--- |
| **Area & Perimeter** | `cv2.contourArea(c)`, `cv2.arcLength(c, True)` | Basic size; `arcLength(..., True)` assumes closed contour |
| **Circularity** | $4\pi \cdot \text{Area} / \text{Perimeter}^2$ | `1.0` for perfect circle; `~0.785` for square; `< 0.3` for elongated wires |
| **Solidity** | $\text{Area} / \text{cv2.contourArea(cv2.convexHull(c))}$ | `1.0` for convex shapes; `< 0.8` detects concavities, dents, or broken teeth |
| **Extent** | $\text{Area} / (w \cdot h)$ | Ratio of object area to axis-aligned bounding box area |
| **Polygon Approx** | `cv2.approxPolyDP(c, eps * perim, True)` | `len(approx) == 4` detects rectangular cards/documents/screens |
| **Hu Moments** | `cv2.HuMoments(cv2.moments(c))` | 7 moments invariant to translation, scale, and rotation |

### 15.4 Deep-Dive Scenarios (27–34): Watershed, Hough, K-Means, Pyramids, GrabCut & Corners

```python
"""
Module 23 Deep-Dive Scenarios (27-34):
Self-contained runnable demonstrations of Watershed touching-object splitting,
Probabilistic Hough Lines & Circles, K-Means color quantization, Laplacian
pyramid blending, GrabCut segmentation, Sub-pixel corner refinement,
Shape descriptors (circularity/solidity), and Pillow ImageChops diffing.
"""
from __future__ import annotations

import cv2
import numpy as np
from PIL import Image, ImageChops, ImageFilter


# ---------------------------------------------------------------------------
# Scenario 27: Distance Transform + Watershed Splitting of Touching Circles
# ---------------------------------------------------------------------------
def scenario_27_watershed_splitting() -> None:
    mask = np.zeros((160, 220), dtype=np.uint8)
    # Draw two overlapping circles that connectedComponents would merge into 1
    cv2.circle(mask, (80, 80), 40, 255, -1)
    cv2.circle(mask, (135, 80), 40, 255, -1)
    bgr = cv2.cvtColor(mask, cv2.COLOR_GRAY2BGR)

    dist = cv2.distanceTransform(mask, cv2.DIST_L2, 5)
    _, sure_fg = cv2.threshold(dist, 0.65 * dist.max(), 255, 0)
    sure_fg = np.uint8(sure_fg)
    sure_bg = cv2.dilate(mask, np.ones((3, 3), np.uint8), iterations=2)
    unknown = cv2.subtract(sure_bg, sure_fg)

    n_seeds, markers = cv2.connectedComponents(sure_fg)
    markers = markers + 1  # Background becomes 1
    markers[unknown == 255] = 0
    markers = cv2.watershed(bgr, markers)
    boundary_px = int((markers == -1).sum())
    print(f"[S27] Watershed split overlapping circles into {n_seeds - 1} instances | boundary_px={boundary_px}")


# ---------------------------------------------------------------------------
# Scenario 28: Probabilistic Hough Line & Hough Circle Detection
# ---------------------------------------------------------------------------
def scenario_28_hough_lines_and_circles() -> None:
    canvas = np.zeros((200, 240), dtype=np.uint8)
    cv2.line(canvas, (20, 30), (200, 30), 255, 2)
    cv2.line(canvas, (20, 170), (200, 170), 255, 2)
    cv2.circle(canvas, (120, 100), 32, 255, 2)

    edges = cv2.Canny(canvas, 50, 150)
    lines = cv2.HoughLinesP(edges, rho=1, theta=np.pi / 180, threshold=40, minLineLength=80, maxLineGap=10)
    blurred = cv2.GaussianBlur(canvas, (5, 5), 1.2)
    circles = cv2.HoughCircles(blurred, cv2.HOUGH_GRADIENT, dp=1.2, minDist=40, param1=100, param2=25, minRadius=20, maxRadius=50)
    n_lines = 0 if lines is None else len(lines)
    n_circles = 0 if circles is None else circles.shape[1]
    print(f"[S28] Hough detected lines={n_lines} | circles={n_circles}")


# ---------------------------------------------------------------------------
# Scenario 29: K-Means Dominant Color Palette Quantization (cv2.kmeans)
# ---------------------------------------------------------------------------
def scenario_29_kmeans_color_quantization() -> None:
    img = np.zeros((90, 120, 3), dtype=np.uint8)
    img[:, :40] = (220, 40, 40)
    img[:, 40:80] = (40, 200, 40)
    img[:, 80:] = (40, 60, 230)
    # Add sensor noise
    rng = np.random.default_rng(42)
    noisy = np.clip(img.astype(np.int16) + rng.integers(-12, 13, img.shape), 0, 255).astype(np.uint8)

    pixels = noisy.reshape(-1, 3).astype(np.float32)
    criteria = (cv2.TERM_CRITERIA_EPS + cv2.TERM_CRITERIA_MAX_ITER, 20, 1.0)
    _, labels, centers = cv2.kmeans(pixels, K=3, bestLabels=None, criteria=criteria, attempts=3, flags=cv2.KMEANS_PP_CENTERS)
    print(f"[S29] K-Means (K=3) dominant BGR centers={np.uint8(centers).tolist()}")


# ---------------------------------------------------------------------------
# Scenario 30: Multi-Scale Gaussian & Laplacian Pyramid Inspection
# ---------------------------------------------------------------------------
def scenario_30_laplacian_pyramid_reconstruction() -> None:
    img = np.random.default_rng(7).integers(0, 255, size=(128, 128, 3), dtype=np.uint8).astype(np.float32)
    g1 = cv2.pyrDown(img)           # 64x64
    g1_up = cv2.pyrUp(g1)           # 128x128
    lap0 = img - g1_up              # High-frequency detail band
    reconstructed = np.clip(g1_up + lap0, 0, 255)
    max_err = float(np.max(np.abs(img - reconstructed)))
    print(f"[S30] Laplacian pyramid exact reconstruction max_err={max_err:.2e}")


# ---------------------------------------------------------------------------
# Scenario 31: GrabCut Foreground Extraction via Bounding Box Seed
# ---------------------------------------------------------------------------
def scenario_31_grabcut_segmentation() -> None:
    img = np.full((140, 140, 3), (30, 140, 30), dtype=np.uint8)  # Green background
    cv2.circle(img, (70, 70), 32, (20, 30, 220), -1)            # Red foreground object

    mask = np.zeros(img.shape[:2], np.uint8)
    bgd_model = np.zeros((1, 65), np.float64)
    fgd_model = np.zeros((1, 65), np.float64)
    rect = (30, 30, 80, 80)  # (x, y, w, h) enclosing foreground
    cv2.grabCut(img, mask, rect, bgd_model, fgd_model, iterCount=3, mode=cv2.GC_INIT_WITH_RECT)
    fg_mask = np.where((mask == cv2.GC_FGD) | (mask == cv2.GC_PR_FGD), 1, 0).astype(np.uint8)
    print(f"[S31] GrabCut foreground pixels={int(fg_mask.sum())} (circle area ~3217)")


# ---------------------------------------------------------------------------
# Scenario 32: Sub-Pixel Corner Refinement (cv2.cornerSubPix)
# ---------------------------------------------------------------------------
def scenario_32_subpixel_corners() -> None:
    gray = np.zeros((120, 120), dtype=np.uint8)
    cv2.rectangle(gray, (30, 30), (90, 90), 255, -1)
    gray = cv2.GaussianBlur(gray, (3, 3), 0.8)

    corners = cv2.goodFeaturesToTrack(gray, maxCorners=4, qualityLevel=0.05, minDistance=20)
    criteria = (cv2.TERM_CRITERIA_EPS + cv2.TERM_CRITERIA_MAX_ITER, 30, 0.001)
    refined = cv2.cornerSubPix(gray, corners.copy(), winSize=(5, 5), zeroZone=(-1, -1), criteria=criteria)
    print(f"[S32] Integer corner={corners[0, 0].round(2).tolist()} -> SubPixel={refined[0, 0].round(3).tolist()}")


# ---------------------------------------------------------------------------
# Scenario 33: Contour Shape Descriptors (Circularity, Solidity, Poly Approx)
# ---------------------------------------------------------------------------
def scenario_33_shape_descriptors() -> None:
    canvas = np.zeros((160, 260), dtype=np.uint8)
    cv2.circle(canvas, (65, 80), 40, 255, -1)
    cv2.rectangle(canvas, (145, 40), (225, 120), 255, -1)

    contours, _ = cv2.findContours(canvas, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    for idx, c in enumerate(contours):
        area = cv2.contourArea(c)
        perim = cv2.arcLength(c, True)
        circularity = 4.0 * np.pi * area / max(perim ** 2, 1e-6)
        hull_area = cv2.contourArea(cv2.convexHull(c))
        solidity = area / max(hull_area, 1e-6)
        approx = cv2.approxPolyDP(c, 0.03 * perim, True)
        kind = "SQUARE" if len(approx) == 4 else "CIRCLE"
        print(f"[S33] Shape #{idx} ({kind}): circularity={circularity:.3f}, solidity={solidity:.3f}, vertices={len(approx)}")


# ---------------------------------------------------------------------------
# Scenario 34: Pillow ImageFilter UnsharpMask & ImageChops Regression Diff
# ---------------------------------------------------------------------------
def scenario_34_pillow_unsharp_and_diff() -> None:
    base = Image.new("RGB", (100, 100), (240, 240, 240))
    sharpened = base.filter(ImageFilter.UnsharpMask(radius=2, percent=150, threshold=3))
    diff = ImageChops.difference(base, sharpened)
    bbox = diff.getbbox()  # None if images are pixel-identical
    print(f"[S34] ImageChops diff bbox on uniform image={bbox} (identical)")


if __name__ == "__main__":
    scenario_27_watershed_splitting()
    scenario_28_hough_lines_and_circles()
    scenario_29_kmeans_color_quantization()
    scenario_30_laplacian_pyramid_reconstruction()
    scenario_31_grabcut_segmentation()
    scenario_32_subpixel_corners()
    scenario_33_shape_descriptors()
    scenario_34_pillow_unsharp_and_diff()
```


---

## 16. Video Codecs, O(1) LUT Transforms, Pillow Streaming & Vectorized Detection Math

### 16.1 Pillow Streaming (`Image.draft()`, Multi-Frame TIFF/GIF, `ImageFile.Parser`)

- **`img.draft("RGB", (w, h))`:** For JPEGs, configures `libjpeg` to perform **DCT-domain downscaling** (1/2, 1/4, 1/8) *during* decompression—decoding a 4000x3000 JPEG into a 500x375 thumbnail using **8x less RAM and 6x less CPU** than `open()` + `resize()`.
- **Multi-Frame TIFF / Animated WebP / GIF (`ImageSequence.Iterator`):** Never assume `Image.open()` has only 1 frame. Multi-page scanned medical/invoice TIFFs store pages at `img.seek(page_idx)`; iterating with `ImageSequence.Iterator(img)` avoids loading all pages into memory at once.

### 16.2 OpenCV `VideoWriter` FourCC Codecs & Frame-Accurate Seeking

| FourCC Codec | Container | Hardware / License Notes |
| :--- | :--- | :--- |
| `cv2.VideoWriter_fourcc(*"mp4v")` | `.mp4` | Universal built-in OpenCV fallback; moderate compression |
| `cv2.VideoWriter_fourcc(*"avc1")` / `"H264"` | `.mp4` | Best browser/HTML5 compatibility (requires OpenH264 / FFmpeg x264) |
| `cv2.VideoWriter_fourcc(*"MJPG")` | `.avi` | Intra-frame only (every frame is a keyframe); huge files, zero seek lag |
| `cv2.VideoWriter_fourcc(*"XVID")` | `.avi` | Legacy MPEG-4 ASP; reliable on headless Linux without x264 |

- **Frame-Accurate Seeking Trap:** `cap.set(cv2.CAP_PROP_POS_FRAMES, idx)` on H.264/H.265 streams can land on the nearest keyframe or drift by several frames in some FFmpeg builds. For frame-exact ML annotation extraction, decode sequentially from the preceding keyframe or use PyAV (`av.open`).
- **O(1) Lookup Tables (`cv2.LUT`):** Computing `np.power(img / 255.0, gamma) * 255` per pixel in `float32` allocates temporary arrays 4x larger than `img`. Precompute a 256-entry `uint8` table once and call `cv2.LUT(img, lut)`—OpenCV executes a single SIMD byte-lookup pass in $< 0.5\text{ ms}$ on 1080p frames!

### 16.3 Deep-Dive Scenarios (35–42): LUT Gamma, `draft()`, Multi-Page TIFF, Vectorized IoU, Histograms & OCR Prep

```python
"""
Module 23 Deep-Dive Scenarios (35-42):
Self-contained runnable demonstrations of O(1) cv2.LUT gamma correction,
Pillow JPEG draft() DCT-domain downscaling, Multi-page TIFF iteration,
VideoWriter roundtrip, Vectorized NumPy IoU matrix, Histogram Bhattacharyya
comparison, Local contrast Sauvola-style binarization, and End-to-End OCR Prep.
"""
from __future__ import annotations

from io import BytesIO
import tempfile
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageSequence


# ---------------------------------------------------------------------------
# Scenario 35: O(1) Gamma Correction via Precomputed 256-Byte cv2.LUT
# ---------------------------------------------------------------------------
def scenario_35_lut_gamma_correction() -> None:
    img = np.linspace(0, 255, 256, dtype=np.uint8).reshape(16, 16)
    gamma = 0.5  # Brighten midtones
    lut = np.array([np.clip(((i / 255.0) ** gamma) * 255.0, 0, 255) for i in range(256)], dtype=np.uint8)
    bright = cv2.LUT(img, lut)
    print(f"[S35] LUT gamma=0.5 | midtone 64 -> {int(bright[4, 0])} (expected ~128)")


# ---------------------------------------------------------------------------
# Scenario 36: Pillow Image.draft() Fast DCT-Domain JPEG Thumbnailing
# ---------------------------------------------------------------------------
def scenario_36_pillow_jpeg_draft() -> None:
    arr = np.random.default_rng(42).integers(0, 255, size=(1024, 1024, 3), dtype=np.uint8)
    buf = BytesIO()
    Image.fromarray(arr).save(buf, format="JPEG", quality=85)
    buf.seek(0)

    with Image.open(buf) as im:
        im.draft("RGB", (256, 256))  # libjpeg decodes 1/4 DCT blocks directly
        im.load()
        print(f"[S36] JPEG draft(256, 256) decoded directly to size={im.size}, mode={im.mode}")


# ---------------------------------------------------------------------------
# Scenario 37: Multi-Page TIFF Document Streaming (ImageSequence.Iterator)
# ---------------------------------------------------------------------------
def scenario_37_multipage_tiff_streaming() -> None:
    pages = [Image.new("L", (100, 100), color=i * 60) for i in range(3)]
    buf = BytesIO()
    pages[0].save(buf, format="TIFF", save_all=True, append_images=pages[1:])
    buf.seek(0)

    means = []
    with Image.open(buf) as tiff:
        for page in ImageSequence.Iterator(tiff):
            means.append(float(np.asarray(page).mean()))
    print(f"[S37] Streamed {len(means)} TIFF pages | page mean intensities={means}")


# ---------------------------------------------------------------------------
# Scenario 38: OpenCV VideoWriter -> VideoCapture Roundtrip Check
# ---------------------------------------------------------------------------
def scenario_38_videowriter_roundtrip() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        vid_path = Path(tmp) / "test.avi"
        fourcc = cv2.VideoWriter_fourcc(*"MJPG")
        writer = cv2.VideoWriter(str(vid_path), fourcc, 10.0, (160, 120))
        for i in range(5):
            frame = np.full((120, 160, 3), i * 40, dtype=np.uint8)
            writer.write(frame)
        writer.release()

        cap = cv2.VideoCapture(str(vid_path))
        count = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
        cap.release()
        print(f"[S38] VideoWriter MJPG roundtrip | frames_written=5, read_count={count}, size={vid_path.stat().st_size:,} B")


# ---------------------------------------------------------------------------
# Scenario 39: Vectorized Pairwise Bounding-Box IoU Matrix in NumPy
# ---------------------------------------------------------------------------
def scenario_39_vectorized_iou_matrix() -> None:
    # Boxes in [x1, y1, x2, y2] format
    preds = np.array([[10, 10, 50, 50], [100, 100, 140, 140]], dtype=np.float32)
    gts = np.array([[15, 15, 55, 55], [200, 200, 240, 240]], dtype=np.float32)

    tl = np.maximum(preds[:, None, :2], gts[None, :, :2])
    br = np.minimum(preds[:, None, 2:], gts[None, :, 2:])
    inter = np.prod(np.clip(br - tl, 0, None), axis=-1)
    area_p = (preds[:, 2] - preds[:, 0]) * (preds[:, 3] - preds[:, 1])
    area_g = (gts[:, 2] - gts[:, 0]) * (gts[:, 3] - gts[:, 1])
    iou = inter / np.maximum(area_p[:, None] + area_g[None, :] - inter, 1e-9)
    print(f"[S39] Vectorized IoU matrix:\n{iou.round(3)}")


# ---------------------------------------------------------------------------
# Scenario 40: HSV Color Histogram Comparison (Bhattacharyya Distance)
# ---------------------------------------------------------------------------
def scenario_40_histogram_comparison() -> None:
    img_a = np.full((80, 80, 3), (40, 180, 220), dtype=np.uint8)
    img_b = np.full((80, 80, 3), (45, 175, 215), dtype=np.uint8)  # Similar warm tone
    img_c = np.full((80, 80, 3), (220, 40, 30), dtype=np.uint8)   # Blue tone

    def hsv_hist(bgr: np.ndarray) -> np.ndarray:
        hsv = cv2.cvtColor(bgr, cv2.COLOR_BGR2HSV)
        h = cv2.calcHist([hsv], [0, 1], None, [30, 32], [0, 180, 0, 256])
        return cv2.normalize(h, h).flatten()

    ha, hb, hc = hsv_hist(img_a), hsv_hist(img_b), hsv_hist(img_c)
    d_ab = cv2.compareHist(ha, hb, cv2.HISTCMP_BHATTACHARYYA)
    d_ac = cv2.compareHist(ha, hc, cv2.HISTCMP_BHATTACHARYYA)
    print(f"[S40] Bhattacharyya distance | similar={d_ab:.3f} vs different={d_ac:.3f}")


# ---------------------------------------------------------------------------
# Scenario 41: Sauvola-Style Local Contrast Binarization (Integral Image Speed)
# ---------------------------------------------------------------------------
def scenario_41_local_sauvola_binarization() -> None:
    # Unevenly illuminated text-like signal
    h, w = 120, 200
    bg = np.tile(np.linspace(70, 230, w, dtype=np.float32), (h, 1))
    cv2.putText(bg, "INV-99", (20, 75), cv2.FONT_HERSHEY_SIMPLEX, 1.4, 30, 3)
    gray = np.clip(bg, 0, 255).astype(np.float32)

    win = 25
    mean = cv2.boxFilter(gray, cv2.CV_32F, (win, win))
    sq_mean = cv2.boxFilter(gray * gray, cv2.CV_32F, (win, win))
    std = np.sqrt(np.maximum(sq_mean - mean * mean, 0.0))
    # Sauvola threshold: T = mean * (1 + k * (std / R - 1))
    k, R = 0.2, 128.0
    thresh = mean * (1.0 + k * (std / R - 1.0))
    binary = ((gray < thresh) * 255).astype(np.uint8)
    print(f"[S41] Sauvola O(1)-boxFilter binarization | foreground px={int((binary > 0).sum())}")


# ---------------------------------------------------------------------------
# Scenario 42: End-to-End OCR Preprocessing Pipeline (CLAHE + Denoise + Binary)
# ---------------------------------------------------------------------------
def scenario_42_end_to_end_ocr_prep() -> None:
    bgr = np.full((120, 240, 3), 180, dtype=np.uint8)
    cv2.putText(bgr, "TOTAL $42.50", (15, 75), cv2.FONT_HERSHEY_SIMPLEX, 0.9, (40, 40, 40), 2)

    gray = cv2.cvtColor(bgr, cv2.COLOR_BGR2GRAY)
    clahe = cv2.createCLAHE(clipLimit=2.0, tileGridSize=(8, 8)).apply(gray)
    denoised = cv2.bilateralFilter(clahe, d=5, sigmaColor=40, sigmaSpace=40)
    binary = cv2.adaptiveThreshold(denoised, 255, cv2.ADAPTIVE_THRESH_GAUSSIAN_C, cv2.THRESH_BINARY_INV, 21, 10)
    print(f"[S42] OCR Prep output shape={binary.shape}, dtype={binary.dtype}, text_px={int((binary > 0).sum())}")


if __name__ == "__main__":
    scenario_35_lut_gamma_correction()
    scenario_36_pillow_jpeg_draft()
    scenario_37_multipage_tiff_streaming()
    scenario_38_videowriter_roundtrip()
    scenario_39_vectorized_iou_matrix()
    scenario_40_histogram_comparison()
    scenario_41_local_sauvola_binarization()
    scenario_42_end_to_end_ocr_prep()
```


---

## 17. Perceptual Hashing (`dHash`), YOLO Post-Processing, ECC Alignment & Augmentation

### 17.1 Perceptual Image Deduplication (`dHash` / `pHash`)

Exact cryptographic hashes (`SHA-256`) fail if a single JPEG re-encode or 1-pixel crop occurs. **Difference Hash (`dHash`)** generates a 64-bit fingerprint invariant to resizing and compression:
1. Convert to grayscale and resize to `9 x 8` (`width = 9, height = 8`).
2. Compare adjacent horizontal pixels: `diff = arr[:, 1:] > arr[:, :-1]` (8x8 = 64 bits).
3. Pack into a 64-bit integer; two images with **Hamming distance $\le 5$** are near-duplicates!

### 17.2 Vectorized YOLO-Style Detection Post-Processing

Modern ONNX object detectors (YOLOv8/v11) output a raw tensor of shape `(1, 4 + num_classes, 8400)` (`[cx, cy, w, h, class_probs...]`). Fast post-processing in NumPy/OpenCV:
1. Transpose to `(8400, 4 + C)` and compute `class_ids = scores.argmax(axis=1)` and `confidences = scores.max(axis=1)`.
2. Filter `mask = confidences >= conf_thresh` *before* converting `[cx, cy, w, h]` $\rightarrow$ `[x, y, w, h]` and calling `cv2.dnn.NMSBoxes`.

### 17.3 Deep-Dive Scenarios (43–48): `dHash`, YOLO Decode, ECC Alignment, Augmentation & Visualizer

```python
"""
Module 23 Deep-Dive Scenarios (43-48):
Self-contained runnable demonstrations of Perceptual dHash Deduplication,
Vectorized YOLO Output Decoding + NMS, ECC Sub-pixel Image Alignment,
Deterministic Augmentation Pipeline, Pillow High-DPI Badge Rendering,
and Edge-Overlay Debug Visualization.
"""
from __future__ import annotations

from io import BytesIO
import cv2
import numpy as np
from PIL import Image, ImageDraw


# ---------------------------------------------------------------------------
# Scenario 43: 64-Bit Perceptual dHash for Near-Duplicate Image Deduplication
# ---------------------------------------------------------------------------
def compute_dhash(bgr: np.ndarray) -> int:
    gray = cv2.cvtColor(bgr, cv2.COLOR_BGR2GRAY)
    small = cv2.resize(gray, (9, 8), interpolation=cv2.INTER_AREA)
    bits = (small[:, 1:] > small[:, :-1]).flatten()
    h = 0
    for b in bits:
        h = (h << 1) | int(b)
    return h


def scenario_43_perceptual_dhash() -> None:
    img = np.zeros((128, 128, 3), dtype=np.uint8)
    cv2.circle(img, (64, 64), 35, (200, 120, 40), -1)
    # JPEG re-encode changes exact bytes/SHA-256, but dHash remains ~identical
    buf = BytesIO()
    Image.fromarray(cv2.cvtColor(img, cv2.COLOR_BGR2RGB)).save(buf, format="JPEG", quality=60)
    reencoded = cv2.cvtColor(np.asarray(Image.open(buf)), cv2.COLOR_RGB2BGR)

    h1, h2 = compute_dhash(img), compute_dhash(reencoded)
    hamming = (h1 ^ h2).bit_count()
    print(f"[S43] dHash JPEG re-encode Hamming distance={hamming}/64 (<=5 is near-duplicate)")


# ---------------------------------------------------------------------------
# Scenario 44: Vectorized YOLO (1, 84, 8400) Output Decoding + NMSBoxes
# ---------------------------------------------------------------------------
def scenario_44_yolo_onnx_postprocess() -> None:
    rng = np.random.default_rng(42)
    # Simulate YOLOv8 raw output (1, 4 + 80, 100 anchors)
    raw = np.zeros((1, 84, 100), dtype=np.float32)
    raw[0, :4, :] = rng.uniform(50, 200, size=(4, 100))
    raw[0, 4:, :] = rng.uniform(0.0, 0.2, size=(80, 100))
    # Inject 3 high-confidence overlapping detections for class 0
    for idx, (cx, cy, conf) in enumerate([(120, 120, 0.92), (124, 122, 0.85), (300, 300, 0.88)]):
        raw[0, :4, idx] = [cx, cy, 60, 60]
        raw[0, 4 + 0, idx] = conf

    preds = raw[0].T  # (100, 84)
    class_scores = preds[:, 4:]
    class_ids = np.argmax(class_scores, axis=1)
    confs = np.max(class_scores, axis=1)

    keep_mask = confs >= 0.5
    boxes_cxcywh = preds[keep_mask, :4]
    boxes_xywh = np.column_stack([
        boxes_cxcywh[:, 0] - boxes_cxcywh[:, 2] / 2,
        boxes_cxcywh[:, 1] - boxes_cxcywh[:, 3] / 2,
        boxes_cxcywh[:, 2],
        boxes_cxcywh[:, 3],
    ]).tolist()
    kept = cv2.dnn.NMSBoxes(boxes_xywh, confs[keep_mask].tolist(), score_threshold=0.5, nms_threshold=0.45)
    print(f"[S44] YOLO decoded {int(keep_mask.sum())} candidates -> NMS kept {len(kept)} detections")


# ---------------------------------------------------------------------------
# Scenario 45: Sub-Pixel Image Alignment via Enhanced Correlation Coefficient (ECC)
# ---------------------------------------------------------------------------
def scenario_45_ecc_subpixel_alignment() -> None:
    ref = np.zeros((120, 120), dtype=np.uint8)
    cv2.rectangle(ref, (35, 35), (85, 85), 220, -1)
    ref = cv2.GaussianBlur(ref, (5, 5), 1.0)

    # Shift moving image by (dx=3.5, dy=-2.0)
    M_true = np.float32([[1, 0, 3.5], [0, 1, -2.0]])
    mov = cv2.warpAffine(ref, M_true, (120, 120))

    warp_matrix = np.eye(2, 3, dtype=np.float32)
    criteria = (cv2.TERM_CRITERIA_EPS | cv2.TERM_CRITERIA_COUNT, 50, 1e-4)
    cc, warp_est = cv2.findTransformECC(ref, mov, warp_matrix, cv2.MOTION_TRANSLATION, criteria)
    print(f"[S45] ECC alignment cc={cc:.4f} | estimated shift=({warp_est[0, 2]:.2f}, {warp_est[1, 2]:.2f})")


# ---------------------------------------------------------------------------
# Scenario 46: Deterministic Data Augmentation Pipeline (Flip + Brightness + Cutout)
# ---------------------------------------------------------------------------
def scenario_46_deterministic_augmentation() -> None:
    rng = np.random.default_rng(7)
    img = np.full((128, 128, 3), 120, dtype=np.uint8)
    if rng.random() < 0.5:
        img = cv2.flip(img, 1)
    # Random brightness/contrast jitter
    alpha = float(rng.uniform(0.85, 1.15))
    beta = float(rng.uniform(-15, 15))
    aug = cv2.convertScaleAbs(img, alpha=alpha, beta=beta)
    # Cutout / Random Erasing patch
    y0, x0 = int(rng.integers(0, 96)), int(rng.integers(0, 96))
    aug[y0:y0 + 32, x0:x0 + 32] = 0
    print(f"[S46] Augmented shape={aug.shape} | alpha={alpha:.2f}, beta={beta:.1f}, cutout=({x0},{y0})")


# ---------------------------------------------------------------------------
# Scenario 47: Pillow Rounded-Rectangle Pill Badge & Text Overlay Renderer
# ---------------------------------------------------------------------------
def scenario_47_pillow_pill_badge() -> None:
    canvas = Image.new("RGBA", (240, 120), (30, 35, 45, 255))
    draw = ImageDraw.Draw(canvas)
    draw.rounded_rectangle([16, 16, 150, 48], radius=12, fill=(16, 185, 129, 230))
    draw.text((28, 26), "PASS: 99.4%", fill=(255, 255, 255, 255))
    print(f"[S47] Rendered rounded QA badge | mode={canvas.mode}, size={canvas.size}")


# ---------------------------------------------------------------------------
# Scenario 48: Canny Edge-Overlay Debug Visualizer
# ---------------------------------------------------------------------------
def scenario_48_canny_edge_overlay() -> None:
    bgr = np.full((120, 120, 3), (50, 50, 50), dtype=np.uint8)
    cv2.rectangle(bgr, (30, 30), (90, 90), (200, 200, 200), -1)
    edges = cv2.Canny(cv2.cvtColor(bgr, cv2.COLOR_BGR2GRAY), 50, 150)
    overlay = bgr.copy()
    overlay[edges > 0] = (0, 255, 0)  # Highlight detected edges in bright green
    print(f"[S48] Edge-overlay highlighted {int((edges > 0).sum())} edge pixels")


if __name__ == "__main__":
    scenario_43_perceptual_dhash()
    scenario_44_yolo_onnx_postprocess()
    scenario_45_ecc_subpixel_alignment()
    scenario_46_deterministic_augmentation()
    scenario_47_pillow_pill_badge()
    scenario_48_canny_edge_overlay()
```

---

| [🏠 Roadmap](00_README_learning_roadmap.md) | [⬅️ Module 22: PyTorch & Deep Learning](22_pytorch_neural_networks_and_deep_learning.md) | [➡️ Module 24: GenAI, Transformers, Embeddings & RAG](24_genai_transformers_embeddings_and_rag.md) |
| :--- | :--- | :--- |


---

## 18. Alpha Feathering, Frame-Diff Motion Trigger & Color-Space Edge Cases

### 18.1 Premultiplied Alpha & Soft Mask Feathering

When compositing segmented foreground objects (e.g., from GrabCut or U-Net) onto a new background, a hard binary mask creates jagged "staircase" halos. Blur the float32 alpha mask with `cv2.GaussianBlur(alpha, (9, 9), 2.0)` and blend via:

$$I_{\text{out}} = \alpha \cdot I_{\text{fg}} + (1 - \alpha) \cdot I_{\text{bg}}$$

### 18.2 Lightweight Frame-Difference Motion Trigger

Before running an expensive GPU detector on 30 FPS security cameras, compute `cv2.absdiff(prev_gray, cur_gray)`, threshold `> 25`, and only invoke the neural network when changed pixel fraction exceeds `0.5%`—cutting GPU compute by `80–95%` on static scenes.

### 18.3 Deep-Dive Scenarios (49–52): Feathered Blending, Motion Trigger, Color Masking & Aspect-Safe Crop

```python
"""
Module 23 Deep-Dive Scenarios (49-52):
Soft Feathered Alpha Blending, Frame-Diff Motion Trigger, HSV Color Range
Masking (handling Red Hue wrap-around), and Center-Crop Aspect Preserver.
"""
from __future__ import annotations

import cv2
import numpy as np


# ---------------------------------------------------------------------------
# Scenario 49: Soft Feathered Alpha Blending (Anti-Aliased Foreground Cutout)
# ---------------------------------------------------------------------------
def scenario_49_feathered_alpha_blend() -> None:
    fg = np.full((100, 100, 3), (30, 30, 220), dtype=np.float32)
    bg = np.full((100, 100, 3), (220, 220, 220), dtype=np.float32)
    mask = np.zeros((100, 100), dtype=np.float32)
    cv2.circle(mask, (50, 50), 28, 1.0, -1)

    alpha = cv2.GaussianBlur(mask, (9, 9), 2.0)[..., None]
    blended = np.clip(alpha * fg + (1.0 - alpha) * bg, 0, 255).astype(np.uint8)
    print(f"[S49] Feathered blend shape={blended.shape} | edge_pixel={blended[50, 22].tolist()}")


# ---------------------------------------------------------------------------
# Scenario 50: Lightweight Frame-Difference Motion Gate (Zero-GPU Pre-Filter)
# ---------------------------------------------------------------------------
def scenario_50_motion_diff_gate() -> None:
    f1 = np.full((120, 160), 100, dtype=np.uint8)
    f2_static = f1.copy()
    f2_motion = f1.copy()
    cv2.rectangle(f2_motion, (40, 40), (70, 70), 200, -1)

    def has_motion(a: np.ndarray, b: np.ndarray, min_pct: float = 0.005) -> bool:
        diff = cv2.absdiff(a, b)
        _, thresh = cv2.threshold(diff, 25, 255, cv2.THRESH_BINARY)
        return float((thresh > 0).mean()) >= min_pct

    print(f"[S50] Static triggered={has_motion(f1, f2_static)} | Motion triggered={has_motion(f1, f2_motion)}")


# ---------------------------------------------------------------------------
# Scenario 51: HSV Red-Hue Wrap-Around Masking (0..10 and 170..179)
# ---------------------------------------------------------------------------
def scenario_51_hsv_red_wraparound() -> None:
    bgr = np.zeros((60, 60, 3), dtype=np.uint8)
    bgr[:, :30] = (10, 10, 230)   # Pure red (Hue ~ 0)
    bgr[:, 30:] = (230, 10, 10)   # Pure blue (Hue ~ 120)

    hsv = cv2.cvtColor(bgr, cv2.COLOR_BGR2HSV)
    # Red wraps around 0/180 in OpenCV uint8 HSV!
    m1 = cv2.inRange(hsv, np.array([0, 100, 100]), np.array([10, 255, 255]))
    m2 = cv2.inRange(hsv, np.array([170, 100, 100]), np.array([179, 255, 255]))
    red_mask = cv2.bitwise_or(m1, m2)
    print(f"[S51] HSV red-wrap mask detected {int((red_mask > 0).sum())} red pixels (expected 1800)")


# ---------------------------------------------------------------------------
# Scenario 52: Aspect-Ratio-Preserving Center Crop
# ---------------------------------------------------------------------------
def scenario_52_center_crop() -> None:
    img = np.zeros((200, 400, 3), dtype=np.uint8)
    h, w = img.shape[:2]
    target = min(h, w)
    y0, x0 = (h - target) // 2, (w - target) // 2
    cropped = img[y0:y0 + target, x0:x0 + target]
    print(f"[S52] Center-cropped (200x400) -> {cropped.shape}")


if __name__ == "__main__":
    scenario_49_feathered_alpha_blend()
    scenario_50_motion_diff_gate()
    scenario_51_hsv_red_wraparound()
    scenario_52_center_crop()
```


---

## 19. Web Upload Sanitization, Convexity Defects & Multi-Scale Pyramid Search

### 19.1 Sanitizing Untrusted User Image Uploads (Privacy + Security)

User-uploaded JPEGs/PNGs frequently contain sensitive GPS coordinates in EXIF metadata (`GPSInfo`) and arbitrary color modes (`P`, `CMYK`, `RGBA`). A production upload sanitizer should:
1. Validate decoded dimensions against `Image.MAX_IMAGE_PIXELS`.
2. Call `ImageOps.exif_transpose(img)` so orientation is baked into pixel order.
3. Strip all EXIF/XMP metadata by copying pixel data or saving without `exif=` (preserving privacy!).
4. Normalize mode to `RGB` (compositing `RGBA` onto white) and re-encode as `WEBP` or `JPEG`.

### 19.2 Deep-Dive Scenarios (53–55): EXIF Privacy Stripper, Convexity Defects & Pyramid Search

```python
"""
Module 23 Deep-Dive Scenarios (53-55):
Privacy-Safe EXIF Stripper & Re-Encoder, Contour Convexity Defects for
Shape Inspection, and Multi-Scale Gaussian Pyramid Template Search.
"""
from __future__ import annotations

from io import BytesIO
import cv2
import numpy as np
from PIL import Image, ImageOps


# ---------------------------------------------------------------------------
# Scenario 53: Privacy-Safe Upload Sanitizer (Transpose + Strip EXIF + WebP)
# ---------------------------------------------------------------------------
def scenario_53_upload_sanitizer() -> None:
    raw = Image.new("RGB", (120, 80), (40, 120, 200))
    exif = raw.getexif()
    exif[274] = 6  # Orientation=6
    exif[305] = "Sensitive Camera Firmware"
    in_buf = BytesIO()
    raw.save(in_buf, format="JPEG", exif=exif.tobytes())
    in_buf.seek(0)

    with Image.open(in_buf) as im:
        clean = ImageOps.exif_transpose(im).convert("RGB")
        out_buf = BytesIO()
        # Saving without exif= strips all metadata while keeping transposed orientation
        clean.save(out_buf, format="WEBP", quality=85)

    out_buf.seek(0)
    with Image.open(out_buf) as verified:
        print(f"[S53] Sanitized WebP size={verified.size} | EXIF keys remaining={len(verified.getexif())}")


# ---------------------------------------------------------------------------
# Scenario 54: Contour Convexity Defects for Dent / Notch Inspection
# ---------------------------------------------------------------------------
def scenario_54_convexity_defects() -> None:
    mask = np.zeros((160, 160), dtype=np.uint8)
    cv2.rectangle(mask, (30, 30), (130, 130), 255, -1)
    # Carve a triangular notch into the top edge
    pts = np.array([[65, 30], [95, 30], [80, 65]], dtype=np.int32)
    cv2.fillConvexPoly(mask, pts, 0)

    contours, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    cnt = contours[0]
    hull_idx = cv2.convexHull(cnt, returnPoints=False)
    defects = cv2.convexityDefects(cnt, hull_idx)
    max_depth = 0.0 if defects is None else float(defects[:, 0, 3].max()) / 256.0
    print(f"[S54] Convexity defects={0 if defects is None else len(defects)} | max_notch_depth={max_depth:.1f} px")


# ---------------------------------------------------------------------------
# Scenario 55: Multi-Scale Pyramid Template Search (Scale-Invariant Match)
# ---------------------------------------------------------------------------
def scenario_55_multiscale_template_search() -> None:
    scene = np.full((240, 240), 40, dtype=np.uint8)
    cv2.circle(scene, (140, 120), 24, 230, -1)  # Radius 24 in scene

    # Template has radius 12 (0.5x scale of scene circle)
    tmpl = np.full((32, 32), 40, dtype=np.uint8)
    cv2.circle(tmpl, (16, 16), 12, 230, -1)

    best_score, best_scale = -1.0, 1.0
    for scale in (0.5, 0.75, 1.0, 1.5, 2.0):
        resized_scene = cv2.resize(scene, None, fx=scale, fy=scale, interpolation=cv2.INTER_AREA)
        if resized_scene.shape[0] < tmpl.shape[0] or resized_scene.shape[1] < tmpl.shape[1]:
            continue
        res = cv2.matchTemplate(resized_scene, tmpl, cv2.TM_CCOEFF_NORMED)
        _, max_val, _, _ = cv2.minMaxLoc(res)
        if max_val > best_score:
            best_score, best_scale = float(max_val), scale
    print(f"[S55] Multi-scale search best_scale={best_scale} (expected 0.5) | score={best_score:.4f}")


if __name__ == "__main__":
    scenario_53_upload_sanitizer()
    scenario_54_convexity_defects()
    scenario_55_multiscale_template_search()
```


---

## 20. OpenCV `cv2.dnn` ONNX Inference & Performance Optimization Reference

### 20.1 `cv2.dnn` vs. `onnxruntime` Selection Guide

| Criterion | `cv2.dnn.readNetFromONNX()` | `onnxruntime.InferenceSession` |
| :--- | :--- | :--- |
| **Dependencies** | Zero extra packages (built into `opencv-python`) | Requires `onnxruntime` / `onnxruntime-gpu` |
| **Operator Coverage** | Classic CNNs (ResNet, YOLO, MobileNet) | Full ONNX opset 17+ (Transformers, ViT, dynamic shapes) |
| **Backends** | CPU, OpenCL, CUDA (custom build) | CPU, CUDA, TensorRT, DirectML, CoreML |

### 20.2 Deep-Dive Scenario (56): Fast Vectorized Aspect-Preserving Thumbnailer & Sharpness Ranker

```python
"""
Module 23 Deep-Dive Scenario (56):
Batch Frame Sharpness Ranker (selects sharpest keyframe from a burst of frames).
"""
from __future__ import annotations

import cv2
import numpy as np


def select_sharpest_frame(frames_bgr: list[np.ndarray]) -> tuple[int, float]:
    scores = [
        float(cv2.Laplacian(cv2.cvtColor(f, cv2.COLOR_BGR2GRAY), cv2.CV_64F).var())
        for f in frames_bgr
    ]
    best_idx = int(np.argmax(scores))
    return best_idx, scores[best_idx]


def scenario_56_burst_sharpness_ranker() -> None:
    sharp = np.zeros((100, 100, 3), dtype=np.uint8)
    cv2.rectangle(sharp, (25, 25), (75, 75), (255, 255, 255), 2)
    blur_mild = cv2.GaussianBlur(sharp, (5, 5), 1.5)
    blur_heavy = cv2.GaussianBlur(sharp, (15, 15), 4.0)

    idx, score = select_sharpest_frame([blur_heavy, sharp, blur_mild])
    print(f"[S56] Sharpest burst frame index={idx} (expected 1) | Laplacian var={score:.1f}")


if __name__ == "__main__":
    scenario_56_burst_sharpness_ranker()
```

### 20.3 OpenCV Memory & Throughput Micro-Optimizations

- **Preallocate Output Buffers (`dst=`):** Passing `dst=preallocated_buf` to `cv2.resize`, `cv2.cvtColor`, or `cv2.GaussianBlur` inside tight video loops eliminates per-frame heap allocations.
- **Avoid `cv2.imread` in Hot Loops on Network Storage:** Read compressed bytes into memory once and decode with `cv2.imdecode(np.frombuffer(buf, np.uint8), cv2.IMREAD_COLOR)`.
- **Use `cv2.UMat` for OpenCL:** On integrated GPUs without CUDA, wrapping arrays in `cv2.UMat(img)` offloads `GaussianBlur`, `Canny`, and `resize` transparently to OpenCL.
- **Always Check `img is None`:** Both `cv2.imread()` and `cv2.imdecode()` return `None` silently on corrupt or unsupported files rather than raising an exception.
- **Prefer `INTER_AREA` for Downscaling:** `INTER_LINEAR` and `INTER_CUBIC` introduce aliasing/moiré artifacts when shrinking images by $> 2\times$; `INTER_AREA` averages pixel areas cleanly.


---

## 21. Pillow & OpenCV Coordinate Convention & Dtype Cheat Sheet

| Operation / Library | Coordinate Order | Channel Order | Default Dtype |
| :--- | :--- | :--- | :--- |
| **NumPy / OpenCV Array Indexing** | `img[y, x]` (row, col) | `BGR` (OpenCV) | `uint8` (`0..255`) |
| **OpenCV Drawing (`rectangle`, `circle`, `putText`)** | `(x, y)` (col, row) | `BGR` | `uint8` |
| **Pillow `Image.size` / `crop((x1, y1, x2, y2))`** | `(width, height)` / `(x, y)` | `RGB` / `RGBA` | `uint8` |
| **PyTorch / ONNX Vision Tensors (`NCHW`)** | `(B, C, H, W)` | `RGB` (normalized) | `float32` / `float16` |

### 21.1 Deep-Dive Scenario (57): Safe BGR-to-NCHW Tensor Conversion Without Negative Strides

```python
"""
Module 23 Deep-Dive Scenario (57):
Converts OpenCV BGR uint8 (H, W, 3) -> contiguous normalized float32 NCHW (1, 3, H, W).
"""
from __future__ import annotations

import cv2
import numpy as np


def bgr_to_nchw_float32(bgr: np.ndarray, size: tuple[int, int] = (224, 224)) -> np.ndarray:
    resized = cv2.resize(bgr, size, interpolation=cv2.INTER_AREA)
    rgb = cv2.cvtColor(resized, cv2.COLOR_BGR2RGB).astype(np.float32) / 255.0
    mean = np.array([0.485, 0.456, 0.406], dtype=np.float32)
    std = np.array([0.229, 0.224, 0.225], dtype=np.float32)
    norm = (rgb - mean) / std
    nchw = np.ascontiguousarray(norm.transpose(2, 0, 1)[None, ...])
    return nchw


if __name__ == "__main__":
    sample_bgr = np.full((300, 400, 3), (50, 120, 200), dtype=np.uint8)
    tensor = bgr_to_nchw_float32(sample_bgr)
    assert tensor.flags["C_CONTIGUOUS"]
    print(f"[S57] NCHW tensor shape={tensor.shape}, dtype={tensor.dtype}, contiguous={tensor.flags['C_CONTIGUOUS']}")
```


### 21.2 Production Computer Vision Troubleshooting Matrix

| Symptom | Most Likely Cause | Immediate Diagnostic |
| :--- | :--- | :--- |
| **Colors look inverted (blue skin)** | BGR vs. RGB channel swap | Test pipeline with pure-red `(255, 0, 0)` synthetic image |
| **Sideways mobile photos** | Missing `ImageOps.exif_transpose()` | Inspect `img.getexif().get(274)` before resize |
| **Half of edges missing in Sobel** | `ddepth=cv2.CV_8U` clipping negative gradients | Switch to `cv2.CV_64F` + `cv2.convertScaleAbs()` |
| **Stale RTSP video frames** | `VideoCapture` FFmpeg ring-buffer lag | Set `CAP_PROP_BUFFERSIZE=1` + latest-frame thread |
| **Negative stride crash in PyTorch** | `img[:, :, ::-1]` slice passed to `from_numpy` | Use `cv2.cvtColor(..., COLOR_BGR2RGB)` or `np.ascontiguousarray()` |
| **4-channel PNG tensor error** | `RGBA` image fed to 3-channel RGB normalizer | Composite onto white background + `.convert("RGB")` |
| **Black boxes after `cv2.resize`** | Downscaling with `INTER_LINEAR` / `INTER_NEAREST` | Use `cv2.INTER_AREA` for all downscaling |


### 21.3 Image Serialization Format Selection Guide

| Format | Compression | Alpha Support | Best Production Use Case |
| :--- | :--- | :---: | :--- |
| **PNG** | Lossless (DEFLATE) | Yes | UI screenshots, masks, ground-truth labels, lossless archival |
| **JPEG** | Lossy (8x8 DCT) | No | High-throughput photo ingestion (`quality=85`, `optimize=True`) |
| **WebP** | Lossy or Lossless | Yes | Web thumbnails & API responses (25–35% smaller than JPEG/PNG) |
| **TIFF** | Lossless / LZW / PackBits | Yes | Multi-page scanned documents, medical/satellite 16-bit imagery |
| **AVIF** | Lossy / Lossless (AV1) | Yes | Ultra-low-bandwidth CDN delivery (slowest CPU encode) |
