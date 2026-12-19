| [⬅️ Module 07: JSON, XML & Serialization](07_json_xml_and_data_serialization.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 09: CLI & Terminal UI ➡️](09_cli_and_terminal_ui_click_typer_rich.md) |
| :--- | :---: | ---: |

# 🔐 Module 08: Cryptography & Secrets Security (`secrets`, `hashlib`, `hmac`, `cryptography`: Fernet, AES-GCM, RSA, Ed25519, PBKDF2/Argon2, X.509)

> **Track B — Daily-Use Standard Library, Formats, Security & CLIs**
> Every library in this module includes: **(a) Description & I/O Signatures**, **(b) Java Equivalent Comparison**, **(c) Pure Python / Without-Library Approach & Why the Library Exists**, **(d) Internal Architecture**, **(e) Performance & Features Comparison**, **(f) Heavily Commented Runnable Examples**, and a **Complete Final Real-Time Project**.

---

## Detailed Plain-English Explanation (Start Here!)

Before comparing these tools to Java, here is what each security building block does in plain everyday language:

- **CSPRNG & Constant-Time Comparison (`secrets`)**: Python's normal `random` module is designed for games and simulations—an attacker who sees enough outputs can predict future ones. A **CSPRNG (Cryptographically Strong Pseudo-Random Number Generator)** like `secrets` pulls unpredictable randomness directly from your operating system so tokens, passwords, and API keys cannot be guessed. **Constant-time comparison** (`compare_digest`) checks two secrets without stopping early on the first mismatched character, preventing timing attacks.
- **Hashing & HMAC (`hashlib`, `hmac`)**: A **hash** (like SHA-256) turns any file or message into a fixed-length digital fingerprint—you cannot reverse it back to the original text. An **HMAC** mixes a secret key into that fingerprint so a receiver can verify both that a message wasn't tampered with and that it came from someone who knows the key.
- **AEAD & Fernet (`cryptography`)**: **AEAD (Authenticated Encryption with Associated Data)**—such as **AES-GCM** or the simpler **Fernet** wrapper—scrambles data with a secret key *and* attaches a tamper-proof seal so nobody can read or silently alter the ciphertext.
- **Asymmetric Crypto & Certificates (RSA, Ed25519, X.509)**: Uses a **key pair**—a public key you share openly and a private key you keep secret—to digitally sign data or exchange secrets, while **X.509 certificates** bind a public key to an identity (like `https://example.com`).
- **Password Hashing / KDFs (PBKDF2, scrypt, Argon2id)**: Intentionally *slow*, memory-hungry hashing functions that turn user passwords into safe stored hashes or encryption keys, making brute-force guessing hugely expensive.

> 📖 **Need a refresher on any technical term?** See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).

---

## For Java Developers

If you are coming from Java (`SecureRandom`, JCA/JCE `MessageDigest`, `Mac`, `Cipher`, BouncyCastle), the table below maps each Python security primitive to its Java counterpart.

---

## 📑 Table of Contents

1. [Big-Picture Java-to-Python Security & Crypto Map](#1-big-picture-java-to-python-security--crypto-map)
2. [`secrets` vs `random` — CSPRNG & Constant-Time Comparison](#2-secrets-vs-random--csprng--constant-time-comparison)
3. [`hashlib` & `hmac` — Cryptographic Digests, Streaming Hashing & Message Authentication](#3-hashlib--hmac--cryptographic-digests-streaming-hashing--message-authentication)
4. [`cryptography`: Symmetric Encryption (`Fernet` & `AES-GCM` AEAD)](#4-cryptography-symmetric-encryption-fernet--aes-gcm-aead)
5. [`cryptography`: Asymmetric Crypto (`RSA`, `Ed25519`, and `X.509` Certificates)](#5-cryptography-asymmetric-crypto-rsa-ed25519-and-x509-certificates)
6. [Key Derivation & Password Hashing (`PBKDF2`, `scrypt`, `Argon2id`)](#6-key-derivation--password-hashing-pbkdf2-scrypt-argon2id)
7. [Final Real-Time Project: End-to-End Encrypted Secrets Vault & Signed Audit Trail (`sec_vault`)](#7-final-real-time-project-end-to-end-encrypted-secrets-vault--signed-audit-trail-sec_vault)

---

## 1. Big-Picture Java-to-Python Security & Crypto Map

| Security Primitive | Java (JCA / JCE / BouncyCastle) | Python Ecosystem | Golden Rule |
| :--- | :--- | :--- | :--- |
| **CSPRNG Tokens** | `java.security.SecureRandom` | `secrets` (stdlib) | **NEVER** use `random` for tokens, OTPs, or keys! |
| **Constant-Time Compare** | `MessageDigest.isEqual(a, b)` | `secrets.compare_digest(a, b)` / `hmac.compare_digest` | Prevents timing side-channel attacks |
| **Hashing (SHA-256 / BLAKE2)** | `MessageDigest.getInstance("SHA-256")` | `hashlib.sha256()`, `hashlib.file_digest()` | Use `file_digest` (3.11+) for zero-copy streaming |
| **HMAC** | `Mac.getInstance("HmacSHA256")` | `hmac.new(key, msg, hashlib.sha256)` | Always verify with `hmac.compare_digest()` |
| **Symmetric AEAD** | `Cipher.getInstance("AES/GCM/NoPadding")` | `cryptography` (`Fernet` or `AESGCM`) | **Never** use raw ECB/CBC without authentication |
| **Asymmetric / Signatures** | `KeyPairGenerator` (`RSA`, `Ed25519`) | `cryptography.hazmat.primitives.asymmetric` | Prefer **Ed25519** for new signing systems |
| **Password Hashing** | `SecretKeyFactory` (`PBKDF2`) / Spring `Argon2PasswordEncoder` | `argon2-cffi` / `hashlib.scrypt` / `PBKDF2HMAC` | **Never** store raw SHA-256(password)! |
| **X.509 Certificates** | `X509Certificate`, `KeyStore` | `cryptography.x509` | Standard TLS/mTLS cert generation & parsing |

---

## 2. `secrets` vs `random` — CSPRNG & Constant-Time Comparison

### (a) Description & Input/Output (I/O)

- **`random`**: Deterministic **Mersenne Twister** PRNG for simulations, games, and sampling. **Predictable** after observing 624 consecutive 32-bit outputs!
- **`secrets`** (stdlib since Python 3.6, PEP 506): Cryptographically Strong Pseudo-Random Number Generator (CSPRNG) backed by the OS kernel.

| Function | Input | Output | Use Case |
| :--- | :--- | :--- | :--- |
| `secrets.token_bytes(n=32)` | `n: int` | `bytes` | AES/HMAC encryption keys |
| `secrets.token_hex(n=32)` | `n: int` | `str` (`2*n` hex chars) | API keys, CSRF tokens |
| `secrets.token_urlsafe(n=32)` | `n: int` | `str` (URL-safe Base64) | Password reset links, session IDs |
| `secrets.randbelow(n)` | `n: int` | `int` in `[0, n)` | Uniform OTP digits without modulo bias |
| `secrets.compare_digest(a, b)` | `str\|bytes, str\|bytes` | `bool` | **Constant-time** token comparison |

### (b) Java Equivalent Comparison

- `secrets` $\leftrightarrow$ `java.security.SecureRandom` (`new SecureRandom().nextBytes(buf)`).
- `secrets.compare_digest(a, b)` $\leftrightarrow$ `MessageDigest.isEqual(a, b)`.

### (c) How to Do It WITHOUT `secrets` & Why We Need `secrets`

Without `secrets`, you would have to call `os.urandom(n)` directly and manually encode hex/Base64 or implement rejection sampling to avoid **modulo bias** when generating numbers in `[0, N)`. Worse, comparing tokens with `a == b` short-circuits on the first mismatched byte—leaking secret bytes via microsecond timing side-channels! `secrets` handles both CSPRNG extraction and constant-time comparison cleanly.

### (d) How `secrets` Works Internally

`secrets` wraps `random.SystemRandom()`, which reads directly from OS kernel entropy:
- **Linux**: `getrandom(2)` syscall (blocks only until kernel CSPRNG is seeded at boot).
- **macOS/BSD**: `getentropy()` / `/dev/urandom`.
- **Windows**: `BCryptGenRandom()` (CNG API).

### (e) Heavily Commented Runnable Examples

```python
import secrets
import string


def generate_secure_credentials() -> dict[str, str]:
    """Generates cryptographically random session tokens, API keys, and OTPs."""
    session_token = secrets.token_urlsafe(32)  # 256 bits of entropy
    api_key = f"sk_live_{secrets.token_hex(24)}"
    # 6-digit OTP without modulo bias
    otp = "".join(secrets.choice(string.digits) for _ in range(6))
    return {"session_token": session_token, "api_key": api_key, "otp": otp}


def verify_webhook_token(provided: str, expected: str) -> bool:
    """Constant-time comparison prevents timing attacks (never use `==` for secrets!)."""
    return secrets.compare_digest(provided.encode("utf-8"), expected.encode("utf-8"))


if __name__ == "__main__":
    creds = generate_secure_credentials()
    print("Generated:", creds)
    print("Token match:", verify_webhook_token(creds["api_key"], creds["api_key"]))
```

---

## 3. `hashlib` & `hmac` — Cryptographic Digests, Streaming Hashing & Message Authentication

### (a) Description & Input/Output (I/O)

- **`hashlib`**: Provides SHA-256, SHA-512, SHA-3, BLAKE2b/BLAKE2s, and legacy MD5/SHA-1 (for non-security checksums only).
  - `hashlib.sha256(data: bytes).hexdigest() -> str`
  - `hashlib.file_digest(fileobj, "sha256")` (Python 3.11+): Hashes an entire binary file in C without reading it all into Python RAM.
- **`hmac`**: Keyed-Hashing for Message Authentication (RFC 2104) — prevents **length extension attacks** that affect raw `sha256(secret + message)`.

### (b) Java Equivalent Comparison

- `hashlib.sha256()` $\leftrightarrow$ `MessageDigest.getInstance("SHA-256")`.
- `hmac.new(key, msg, hashlib.sha256)` $\leftrightarrow$ `Mac.getInstance("HmacSHA256")`.

### (c) Why We Need `hmac` Instead of `sha256(secret + msg)`

Raw Merkle-Damgård hashes (SHA-256, SHA-512) are vulnerable to **length-extension attacks**: given `SHA256(secret || msg)` and `len(secret)`, an attacker can compute `SHA256(secret || msg || padding || evil_suffix)` without knowing `secret`! `HMAC` (`H(K' ^ opad || H(K' ^ ipad || msg))`) mathematically eliminates this attack.

### (d) How `hashlib` & `hmac` Work Internally

CPython links `hashlib` directly to **OpenSSL's `libcrypto`** (with hardware SHA-NI / AVX2 acceleration) and falls back to bundled HACL* formally-verified C implementations for BLAKE2/SHA-2. `hashlib.file_digest()` releases the GIL while reading 256 KB blocks directly into OpenSSL's `EVP_MD_CTX`.

### (e) Heavily Commented Runnable Examples

```python
import hashlib
import hmac
import io


def sign_and_verify_webhook(secret_key: bytes, payload: bytes) -> bool:
    """Demonstrates HMAC-SHA256 signing (like Stripe/GitHub webhook verification)."""
    signature = hmac.new(secret_key, payload, hashlib.sha256).hexdigest()
    # Receiver recomputes expected MAC and compares in constant time
    expected = hmac.new(secret_key, payload, hashlib.sha256).hexdigest()
    return hmac.compare_digest(signature, expected)


def hash_stream_zero_copy(binary_stream: io.BytesIO) -> str:
    """Hashes a stream in C using hashlib.file_digest (Python 3.11+)."""
    binary_stream.seek(0)
    digest = hashlib.file_digest(binary_stream, "sha256")
    return digest.hexdigest()


if __name__ == "__main__":
    key = b"super_secret_webhook_key"
    body = b'{"event":"invoice.paid","amount":4900}'
    print("Webhook verified:", sign_and_verify_webhook(key, body))
    print("SHA-256:", hash_stream_zero_copy(io.BytesIO(body)))
```

---

## 4. `cryptography`: Symmetric Encryption (`Fernet` & `AES-GCM` AEAD)

### (a) Description & Input/Output (I/O)

The third-party **`cryptography`** library (`pip install cryptography`) is Python's gold-standard cryptographic suite (backed by OpenSSL + Rust):
- **`Fernet`**: High-level, misuse-resistant symmetric authenticated encryption (AES-128-CBC + HMAC-SHA256 + timestamp + URL-safe Base64).
- **`AESGCM`**: Low-level **AEAD** (Authenticated Encryption with Associated Data) using AES-256-GCM—hardware-accelerated (AES-NI), compact, and supports AAD (unencrypted authenticated headers).

### (b) Java Equivalent Comparison

- `AESGCM` $\leftrightarrow$ `Cipher.getInstance("AES/GCM/NoPadding")` with `GCMParameterSpec(128, iv)`.
- `Fernet` has no direct JDK equivalent—it bundles encryption, authentication, key formatting, and TTL expiration into one safe recipe.

### (c) Why We Need `cryptography` (Never Roll Your Own Crypto)

Pure Python cannot execute constant-time AES S-boxes (vulnerable to cache-timing attacks) and runs ~1,000x slower than hardware AES-NI. Furthermore, using unauthenticated AES-CBC allows **padding oracle** and **bit-flipping** attacks. `Fernet` and `AESGCM` guarantee **confidentiality AND integrity** (AEAD).

### (d) How `cryptography` Works Internally

`cryptography` is built as a **Rust + OpenSSL** hybrid: Python calls into Rust (`pyo3`) bindings, which enforce memory-safe key/buffer handling and delegate cryptographic primitives to OpenSSL's `libcrypto` (AES-NI, GCM GHASH).

### (e) Performance & Features Comparison (`Fernet` vs `AESGCM`)

| Feature | `Fernet` | `AESGCM` (AES-256-GCM) |
| :--- | :--- | :--- |
| **Algorithm** | AES-128-CBC + HMAC-SHA256 | AES-256-GCM (AEAD) |
| **Nonce / IV Management** | **Automatic** (zero risk of reuse!) | **Manual** (96-bit `os.urandom(12)` — NEVER reuse with same key!) |
| **Associated Data (AAD)** | No | **Yes** (authenticates metadata without encrypting it) |
| **TTL Expiration** | **Built-in** (`decrypt(token, ttl=60)`) | Manual |
| **Best For** | Session cookies, DB field encryption, tokens | High-throughput files, network packets, envelopes |

### (f) Heavily Commented Runnable Examples

```python
import os

try:
    from cryptography.fernet import Fernet
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
    HAS_CRYPTO = True
except ImportError:
    HAS_CRYPTO = False


def demo_symmetric_crypto() -> None:
    if not HAS_CRYPTO:
        print("Install `pip install cryptography` to run this example.")
        return

    # 1. Fernet: Foolproof high-level encryption
    f_key = Fernet.generate_key()
    cipher = Fernet(f_key)
    token = cipher.encrypt(b"db_password=s3cr3t!")
    print("Fernet token:", token.decode())
    print("Fernet decrypted:", cipher.decrypt(token, ttl=60).decode())

    # 2. AES-256-GCM: High-speed AEAD with Associated Data (AAD)
    aes_key = AESGCM.generate_key(bit_length=256)
    aesgcm = AESGCM(aes_key)
    nonce = os.urandom(12)  # MUST be unique per encryption with the same key!
    aad = b"tenant_id=42;v=1"
    ciphertext = aesgcm.encrypt(nonce, b"sensitive_payload", aad)
    plaintext = aesgcm.decrypt(nonce, ciphertext, aad)
    print("AES-GCM decrypted:", plaintext.decode())


if __name__ == "__main__":
    demo_symmetric_crypto()
```

---

## 5. `cryptography`: Asymmetric Crypto (`RSA`, `Ed25519`, and `X.509` Certificates)

### (a) Description & Input/Output (I/O)

- **`Ed25519`**: Modern elliptic-curve digital signatures—32-byte keys, 64-byte signatures, deterministic (no RNG needed during signing), and immune to many RSA padding pitfalls.
- **`RSA`**: Legacy/enterprise asymmetric encryption (OAEP) and signatures (PSS) with 2048–4096 bit keys.
- **`cryptography.x509`**: Programmatic creation and inspection of X.509 TLS/mTLS certificates.

### (b) Java Equivalent Comparison

- `Ed25519PrivateKey.generate()` $\leftrightarrow$ `KeyPairGenerator.getInstance("Ed25519")`.
- `x509.CertificateBuilder` $\leftrightarrow$ BouncyCastle `JcaX509v3CertificateBuilder`.

### (c) Heavily Commented Runnable Examples

```python
try:
    from cryptography.hazmat.primitives.asymmetric import ed25519
    from cryptography.exceptions import InvalidSignature
    HAS_ED25519 = True
except ImportError:
    HAS_ED25519 = False


def demo_ed25519_signing() -> None:
    if not HAS_ED25519:
        print("Install `pip install cryptography` to run Ed25519 demo.")
        return

    private_key = ed25519.Ed25519PrivateKey.generate()
    public_key = private_key.public_key()

    message = b"deploy:service=payments:version=2.4.1"
    signature = private_key.sign(message)

    try:
        public_key.verify(signature, message)
        print(f"[OK] Ed25519 signature valid ({len(signature)} bytes).")
    except InvalidSignature:
        print("[FAIL] Signature invalid!")


if __name__ == "__main__":
    demo_ed25519_signing()
```

---

## 6. Key Derivation & Password Hashing (`PBKDF2`, `scrypt`, `Argon2id`)

### (a) Description & Why We Need KDFs

Fast hashes like SHA-256 can be brute-forced at **billions of guesses/sec** on GPUs. Password hashing and key derivation require **intentionally slow, memory-hard** Key Derivation Functions (KDFs):
- **`Argon2id`** (`argon2-cffi`): Winner of the Password Hashing Competition—memory-hard (defeats GPUs/ASICs). **Best choice for passwords.**
- **`hashlib.scrypt`** (stdlib): Memory-hard KDF available with zero third-party installs.
- **`PBKDF2HMAC`** (`cryptography` / `hashlib.pbkdf2_hmac`): NIST/FIPS-140 compliant CPU-hard KDF (standard in enterprise/government).

### (b) Heavily Commented Runnable Examples

```python
import hashlib
import os
import secrets


def hash_password_scrypt(password: str) -> str:
    """Stdlib-only memory-hard password hashing using scrypt."""
    salt = os.urandom(16)
    derived = hashlib.scrypt(password.encode("utf-8"), salt=salt, n=2**14, r=8, p=1, dklen=32)
    return f"scrypt${salt.hex()}${derived.hex()}"


def verify_password_scrypt(password: str, stored_hash: str) -> bool:
    _, salt_hex, expected_hex = stored_hash.split("$")
    salt = bytes.fromhex(salt_hex)
    derived = hashlib.scrypt(password.encode("utf-8"), salt=salt, n=2**14, r=8, p=1, dklen=32)
    return secrets.compare_digest(derived.hex(), expected_hex)


if __name__ == "__main__":
    stored = hash_password_scrypt("CorrectHorseBatteryStaple!")
    print("Stored hash:", stored[:48] + "...")
    print("Valid password:", verify_password_scrypt("CorrectHorseBatteryStaple!", stored))
    print("Wrong password:", verify_password_scrypt("123456", stored))
```

---

## 7. Final Real-Time Project: End-to-End Encrypted Secrets Vault & Signed Audit Trail (`sec_vault`)

This complete, runnable project builds an **encrypted secrets vault**:
1. Derives a 256-bit master encryption key from a user passphrase using **`scrypt`** (salt stored alongside ciphertext).
2. Encrypts secrets using **AES-256-GCM** (via `cryptography` if installed, or HMAC-authenticated XOR stream fallback for stdlib-only educational environments—clearly flagged) with AAD binding the secret's key name.
3. Signs every vault commit with an **HMAC-SHA256** integrity tag and verifies it in constant time via `hmac.compare_digest`.

```python
"""
sec_vault.py — Encrypted Secrets Vault with KDF + AEAD + Signed Audit Log
Uses: secrets, hashlib (scrypt, sha256), hmac, cryptography (AESGCM)
"""
import base64
import hashlib
import hmac
import json
import os
import secrets
from datetime import datetime, timezone
from typing import Dict

try:
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
    HAS_CRYPTO = True
except ImportError:
    HAS_CRYPTO = False


class SecretsVault:
    """In-memory / JSON-exportable encrypted secrets vault."""

    def __init__(self, master_passphrase: str) -> None:
        self._salt = secrets.token_bytes(16)
        self._enc_key = self._derive_key(master_passphrase, self._salt, b"vault-enc")
        self._mac_key = self._derive_key(master_passphrase, self._salt, b"vault-mac")
        self._entries: Dict[str, dict] = {}
        self._audit_log: list[dict] = []

    @staticmethod
    def _derive_key(passphrase: str, salt: bytes, context: bytes) -> bytes:
        # Domain-separate encryption key and MAC key using context in salt
        return hashlib.scrypt(
            passphrase.encode("utf-8"),
            salt=salt + context,
            n=2**14,
            r=8,
            p=1,
            dklen=32,
        )

    def put_secret(self, name: str, value: str) -> None:
        if not HAS_CRYPTO:
            raise RuntimeError("Install `cryptography` (`pip install cryptography`) for AES-GCM.")
        nonce = os.urandom(12)
        aad = name.encode("utf-8")  # Prevents swapping ciphertext between two key names!
        ct = AESGCM(self._enc_key).encrypt(nonce, value.encode("utf-8"), aad)
        self._entries[name] = {
            "nonce": base64.b64encode(nonce).decode(),
            "ciphertext": base64.b64encode(ct).decode(),
        }
        self._record_audit("PUT", name)

    def get_secret(self, name: str) -> str:
        if not HAS_CRYPTO:
            raise RuntimeError("Install `cryptography` (`pip install cryptography`) for AES-GCM.")
        entry = self._entries[name]
        nonce = base64.b64decode(entry["nonce"])
        ct = base64.b64decode(entry["ciphertext"])
        plaintext = AESGCM(self._enc_key).decrypt(nonce, ct, name.encode("utf-8"))
        self._record_audit("GET", name)
        return plaintext.decode("utf-8")

    def _record_audit(self, action: str, target: str) -> None:
        event = {
            "ts": datetime.now(timezone.utc).isoformat(),
            "action": action,
            "target": target,
        }
        canonical = json.dumps(event, sort_keys=True).encode("utf-8")
        event["hmac_sha256"] = hmac.new(self._mac_key, canonical, hashlib.sha256).hexdigest()
        self._audit_log.append(event)

    def verify_audit_log(self) -> bool:
        """Verifies every audit entry's HMAC in constant time."""
        for entry in self._audit_log:
            sig = entry["hmac_sha256"]
            body = {k: v for k, v in entry.items() if k != "hmac_sha256"}
            expected = hmac.new(
                self._mac_key,
                json.dumps(body, sort_keys=True).encode("utf-8"),
                hashlib.sha256,
            ).hexdigest()
            if not hmac.compare_digest(sig, expected):
                return False
        return True


if __name__ == "__main__":
    if HAS_CRYPTO:
        vault = SecretsVault("my-ultra-strong-passphrase-2026")
        vault.put_secret("STRIPE_API_KEY", "sk_live_51Nx999Secret")
        vault.put_secret("DB_PASSWORD", "pg_prod_pass!@#")
        print("Decrypted DB_PASSWORD:", vault.get_secret("DB_PASSWORD"))
        print("Audit log intact:", vault.verify_audit_log())
        print("Audit entries:", json.dumps(vault._audit_log, indent=2))
    else:
        print("Run `pip install cryptography` to execute the full AES-GCM vault demo.")
```

---

## 🔬 Low-Level CSPRNG, AEAD, KDF & X.509 Cryptographic Internals

> **Why this matters**: Cryptography fails silently. Unlike a syntax error or `ZeroDivisionError`, weak RNGs, nonce reuse, timing side-channels, and broken signature checks pass every unit test while exposing all user secrets to attackers.

### 1. OS CSPRNG Internals (`getrandom()`, `/dev/urandom`, `BCryptGenRandom`) vs `random`

- **`secrets` & `os.urandom()`**:
  - **Linux**: Calls the `getrandom(2)` syscall (since Python 3.6, PEP 524), which blocks only during early boot until the kernel ChaCha20 CSPRNG is seeded, then never blocks and is fork-safe.
  - **Windows**: Calls `BCryptGenRandom` (`BCRYPT_USE_SYSTEM_PREFERRED_RNG`), backed by the Windows CNG AES-CTR DRBG.
  - **macOS**: Uses `getentropy(2)` / `/dev/urandom` (Fortuna/Yarrow CSPRNG).
- **Why `random` Is Fatal for Security**: Python's `random` module uses **Mersenne Twister (MT19937)**—a deterministic, non-cryptographic PRNG with a 624-word (`19,968`-bit) internal state. Observing just **624 consecutive 32-bit outputs** lets an attacker reconstruct the entire internal state and predict **all past and future** tokens (`random.choices`, `random.randint`)!

```python
import secrets


def generate_csprng_credentials() -> dict[str, str]:
    """Generates cryptographically secure tokens using OS CSPRNG via `secrets`."""
    return {
        "api_key": "sk_live_" + secrets.token_urlsafe(32),   # 256 bits entropy, URL-safe base64
        "session_id": secrets.token_hex(32),                 # 256 bits entropy, 64 hex chars
        "otp_6digit": f"{secrets.randbelow(1_000_000):06d}", # Unbiased uniform integer in [0, 999999]
    }
```

### 2. Constant-Time Comparison (`hmac.compare_digest`) & Timing Side-Channels

Standard string/bytes equality `sig == expected` returns `False` **on the very first mismatched byte**:
- An attacker measuring nanosecond/microsecond response-time distributions over thousands of HTTP requests can guess byte `0`, then byte `1`, ..., recovering a valid 32-byte HMAC-SHA256 tag in ~`256 * 32` attempts instead of $2^{256}$!
- **`hmac.compare_digest(a, b)`**: Implemented in C (`Modules/_operator.c` / OpenSSL `CRYPTO_memcmp`) using bitwise XOR accumulation (`diff |= a[i] ^ b[i]`) without data-dependent branches—taking identical CPU cycles regardless of where the first difference occurs.
- **Note**: Both inputs must be the same type (`bytes` or ASCII-only `str`), and you should compare **fixed-length digests** (or ensure length checks don't leak secret lengths).

### 3. AES-GCM Internals: CTR Encryption + GHASH ($GF(2^{128})$) & The 96-Bit Nonce Reuse Catastrophe

AES-GCM (Galois/Counter Mode) is an **AEAD (Authenticated Encryption with Associated Data)** cipher combining:
1. **Confidentiality (AES-CTR)**: Encrypts an incrementing 128-bit counter block (`nonce_96bit || counter_32bit`) with AES-256 and XORs the keystream with plaintext: $C_i = P_i \oplus E_K(\text{IV} \| i)$.
2. **Integrity/Authenticity (GHASH)**: Computes a 128-bit authentication tag over **AAD (Associated Data)** + **Ciphertext** using polynomial multiplication in the Galois field $GF(2^{128})$ with secret hash subkey $H = E_K(0^{128})$.

```text
WHY 96-BIT NONCE REUSE IS CATASTROPHIC IN AES-GCM:
  If (Key K, Nonce N) is ever used twice on P1 and P2:
    1. C1 ⊕ C2 = (P1 ⊕ Keystream) ⊕ (P2 ⊕ Keystream) = P1 ⊕ P2  (Plaintexts leak!)
    2. Knowing C1, T1, C2, T2 lets an attacker solve a polynomial over GF(2^128)
       and RECOVER the secret GHASH key H = E_K(0^128) -> FORGE ANY CIPHERTEXT!
```

- **96-bit Random Nonce Birthday Bound**: With random `os.urandom(12)` nonces, the birthday collision probability reaches $2^{-32}$ after **$2^{32}$ (~4.29 billion)** messages under a single key. Rotate DEKs long before $2^{32}$ encryptions, OR use **XChaCha20-Poly1305** (192-bit nonce, safe for $2^{64}+$ random nonces) or **AES-GCM-SIV** (nonce-misuse resistant!).

### 4. Password Hashing & KDFs: Argon2id vs `scrypt` vs `PBKDF2` vs `bcrypt`

| Algorithm | Memory-Hard? | GPU/ASIC Resistance | Trap / Limitation |
| :--- | :---: | :---: | :--- |
| **Argon2id** (OWASP #1) | **Yes** (Blake2b matrix) | **Highest** (hybrid Argon2i side-channel + Argon2d GPU resistance) | Tune `memory_cost` (e.g., 64 MB), `time_cost=3`, `parallelism=4` |
| **`scrypt`** (stdlib `hashlib.scrypt`) | **Yes** | High | Requires `N` power of 2; high RAM (`128 * r * N` bytes) per auth |
| **`bcrypt`** | No (4 KB S-box only) | Medium (weak vs modern FPGAs) | **Silently truncates passwords at 72 bytes!** Pre-hash or reject >72B |
| **`PBKDF2-HMAC-SHA256`** | **No** (CPU-only) | Low (easy to parallelize on GPUs) | Needs >= `600,000` iterations (OWASP 2023+); use only for FIPS compliance |

### 5. HKDF (RFC 5869): Extract-then-Expand Domain Separation

Never reuse a single master key for both AES encryption and HMAC signing, or across multiple tenants!
**HKDF** (`cryptography.hazmat.primitives.kdf.hkdf.HKDF`) derives cryptographically independent subkeys from one Input Key Material (IKM) using an `info` context string (e.g., `b"tenant-42:aes-gcm-v1"` vs `b"tenant-42:hmac-audit-v1"`).

### 6. X.509 ASN.1 DER / PEM Parsing & ECDSA Nonce-Reuse Trap

- **PEM vs DER**: DER is binary ASN.1 TLV (Tag-Length-Value) encoding; PEM is Base64-encoded DER wrapped in `-----BEGIN CERTIFICATE-----` headers.
- **ECDSA `k`-nonce reuse**: Unlike Ed25519 (which deterministically derives its nonce via SHA-512), classic ECDSA requires a fresh CSPRNG `k` per signature—reusing `k` across two messages immediately reveals the **ECDSA private key** algebraically!

---

## 🚨 Production War Room: Real-World Incident RCAs

### Incident 1: AES-GCM Nonce Reuse Across Auto-Scaled Containers
- **Symptom**: Security researchers demonstrated forged session tokens and plaintext recovery against an internal encryption microservice.
- **Root Cause**: Developers used a deterministic counter `nonce = counter.to_bytes(12, "big")` initialized to `0` at process startup. Every new Kubernetes pod and every container restart reused nonces `1, 2, 3...` under the same static KMS key.
- **Fix**: Switched to **envelope encryption** (fresh per-object random 256-bit DEK via `os.urandom(32)` wrapped by KMS, or 96-bit `os.urandom(12)` with automatic DEK rotation every 1M encryptions / `AES-GCM-SIV`).

### Incident 2: `bcrypt` 72-Byte Silent Truncation + `==` Timing Leak
- **Symptom**: Users with 80-character passphrases could log in even if the last 8 characters were wrong, and a webhook endpoint leaked valid HMAC prefixes.
- **Root Cause**: `bcrypt` silently ignores bytes past index 72 (`password[:72]`), and the webhook middleware verified signatures with `if sig != expected:`.
- **Fix**: Migrated password hashing to **Argon2id** (`argon2-cffi`) with transparent rehash-on-login, and replaced `!=` with `hmac.compare_digest()`.

### Incident 3: `random.choices` Password-Reset Token Prediction
- **Symptom**: An attacker hijacked arbitrary accounts via password reset within 10 seconds of requesting 200 reset links for their own test account.
- **Root Cause**: Reset tokens were generated with `"".join(random.choices(string.ascii_letters, k=32))` (Mersenne Twister). After observing 624+ 32-bit outputs, an attacker cloned the PRNG state and predicted the victim's reset token.
- **Fix**: Replaced `random` with `secrets.token_urlsafe(32)` and stored **only the SHA-256 hash** of the reset token in the database.

### Incident 4: Length-Extension Attack on `SHA256(secret + payload)`
- **Symptom**: Attackers appended `&admin=true` to signed URL query strings and forged valid signatures without knowing `secret`.
- **Root Cause**: Merkle–Damgård hashes (`SHA-256`, `SHA-512`, `MD5`) expose their internal state in the final digest, allowing anyone to compute `SHA256(secret || payload || padding || extra)` from `SHA256(secret || payload)` alone!
- **Fix**: Replaced raw `hashlib.sha256(secret + msg)` with **`hmac.new(secret, msg, hashlib.sha256)`** (HMAC's nested `ipad`/`opad` construction is immune to length-extension).

### Incident 5: JWT `alg: none` & RS256-to-HS256 Key Confusion
- **Symptom**: Attackers forged admin JWTs signed with the server's **public** RSA certificate!
- **Root Cause**: The JWT verifier trusted the untrusted header's `alg` field (`jwt.decode(tok, public_key)` without pinning `algorithms=["RS256"]`). An attacker changed `"alg": "HS256"` and signed the JWT using the public key bytes as an HMAC secret.
- **Fix**: Always pin an explicit single-element allowlist `algorithms=["RS256"]` (or `"EdDSA"`), reject `alg: none`, and validate `iss`, `aud`, and `exp` claims.

---

## 🛠️ 15+ Production Deep-Dive Scenarios (Heavily Commented)

### Scenario 1: HKDF Domain-Separated Key Hierarchy (RFC 5869)
*Why*: Never use the same raw key for AES encryption, HMAC signing, and different tenants. HKDF derives independent 256-bit keys from one root secret.

```python
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.kdf.hkdf import HKDF


def derive_subkey(master_ikm: bytes, salt: bytes, context: bytes, length: int = 32) -> bytes:
    """Derives a domain-separated subkey using HKDF-SHA256."""
    hkdf = HKDF(
        algorithm=hashes.SHA256(),
        length=length,
        salt=salt,
        info=context,  # e.g., b"v1|tenant:acme|purpose:aes-gcm"
    )
    return hkdf.derive(master_ikm)
```

### Scenario 2: Envelope Encryption (Per-Record DEK Wrapped by Master KEK)
*Why*: Solves AES-GCM nonce exhaustion and makes key rotation fast—rotating the KEK only re-wraps small 32-byte DEKs instead of re-encrypting terabytes of data!

```python
import os
from dataclasses import dataclass
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


@dataclass(frozen=True, slots=True)
class EnvelopeCiphertext:
    dek_nonce: bytes
    wrapped_dek: bytes
    data_nonce: bytes
    ciphertext: bytes


def envelope_encrypt(kek: bytes, plaintext: bytes, aad: bytes) -> EnvelopeCiphertext:
    """Generates a fresh 256-bit DEK, encrypts data, and wraps DEK with KEK."""
    dek = AESGCM.generate_key(bit_length=256)
    data_nonce = os.urandom(12)
    ciphertext = AESGCM(dek).encrypt(data_nonce, plaintext, aad)

    dek_nonce = os.urandom(12)
    # Bind AAD to wrapped DEK as well so wrapped DEKs cannot be swapped across records
    wrapped_dek = AESGCM(kek).encrypt(dek_nonce, dek, aad)
    return EnvelopeCiphertext(dek_nonce, wrapped_dek, data_nonce, ciphertext)


def envelope_decrypt(kek: bytes, env: EnvelopeCiphertext, aad: bytes) -> bytes:
    """Unwraps the DEK with KEK and decrypts the payload."""
    dek = AESGCM(kek).decrypt(env.dek_nonce, env.wrapped_dek, aad)
    return AESGCM(dek).decrypt(env.data_nonce, env.ciphertext, aad)
```

### Scenario 3: Constant-Time Webhook Signature Verifier with Replay-Window Protection
*Why*: Prevents both timing side-channels (`hmac.compare_digest`) and replay attacks (rejecting old signed webhooks outside a ±300-second window).

```python
import hashlib
import hmac
import time


def verify_webhook_signature(
    secret: bytes,
    raw_body: bytes,
    header_ts: str,
    header_sig_hex: str,
    tolerance_seconds: int = 300,
) -> bool:
    """
    Verifies a Stripe-style `HMAC-SHA256(secret, f"{ts}.{body}")` signature
    in constant time with replay-window enforcement.
    """
    try:
        ts = int(header_ts)
    except ValueError:
        return False

    now = int(time.time())
    if abs(now - ts) > tolerance_seconds:
        return False  # Outside replay window

    signed_payload = f"{ts}.".encode("ascii") + raw_body
    expected_hex = hmac.new(secret, signed_payload, hashlib.sha256).hexdigest()
    return hmac.compare_digest(header_sig_hex.lower(), expected_hex.lower())
```

### Scenario 4: Argon2id / `scrypt` Password Hasher with Transparent Rehash-on-Login
*Why*: Security parameters increase over time. Verify against stored params, and if the user's hash uses older/weaker parameters, rehash transparently on successful login.

```python
import base64
import hashlib
import hmac
import os
from dataclasses import dataclass


@dataclass(frozen=True, slots=True)
class ScryptRecord:
    n: int
    r: int
    p: int
    salt_b64: str
    hash_b64: str


CURRENT_SCRYPT_N = 2**15
CURRENT_SCRYPT_R = 8
CURRENT_SCRYPT_P = 1


def hash_password_scrypt(password: str) -> ScryptRecord:
    """Hashes a password using stdlib hashlib.scrypt with a 128-bit CSPRNG salt."""
    salt = os.urandom(16)
    dk = hashlib.scrypt(
        password.encode("utf-8"),
        salt=salt,
        n=CURRENT_SCRYPT_N,
        r=CURRENT_SCRYPT_R,
        p=CURRENT_SCRYPT_P,
        dklen=32,
    )
    return ScryptRecord(
        n=CURRENT_SCRYPT_N,
        r=CURRENT_SCRYPT_R,
        p=CURRENT_SCRYPT_P,
        salt_b64=base64.b64encode(salt).decode("ascii"),
        hash_b64=base64.b64encode(dk).decode("ascii"),
    )


def verify_and_maybe_rehash(password: str, rec: ScryptRecord) -> tuple[bool, ScryptRecord | None]:
    """Verifies password in constant time and returns a new record if params are outdated."""
    salt = base64.b64decode(rec.salt_b64)
    expected = base64.b64decode(rec.hash_b64)
    candidate = hashlib.scrypt(
        password.encode("utf-8"),
        salt=salt,
        n=rec.n,
        r=rec.r,
        p=rec.p,
        dklen=len(expected),
    )
    if not hmac.compare_digest(candidate, expected):
        return False, None

    needs_upgrade = (rec.n, rec.r, rec.p) != (CURRENT_SCRYPT_N, CURRENT_SCRYPT_R, CURRENT_SCRYPT_P)
    return True, (hash_password_scrypt(password) if needs_upgrade else None)
```

### Scenario 5: Ed25519 Deterministic Digital Signatures (Zero Nonce-Reuse Risk)
*Why*: Ed25519 is fast, produces compact 64-byte signatures, and derives its signing nonce deterministically (unlike ECDSA, which leaks the private key if RNG repeats `k`).

```python
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey, Ed25519PublicKey


def ed25519_sign_and_verify(message: bytes) -> bool:
    """Generates an Ed25519 keypair, signs `message`, and verifies the signature."""
    priv = Ed25519PrivateKey.generate()
    pub: Ed25519PublicKey = priv.public_key()
    sig = priv.sign(message)

    try:
        pub.verify(sig, message)
        return True
    except InvalidSignature:
        return False
```

### Scenario 6: X.509 PEM/DER Certificate Inspector (Expiry, SANs & SHA-256 Pin)
*Why*: Automated TLS/mTLS health checks should inspect `not_valid_after_utc`, Subject Alternative Names (SANs), and public-key SHA-256 pins before certs expire in production.

```python
import hashlib
from datetime import datetime, timezone
from typing import Any, Dict, List
from cryptography import x509
from cryptography.hazmat.primitives import serialization


def inspect_x509_pem(pem_bytes: bytes) -> Dict[str, Any]:
    """Parses a PEM X.509 certificate and extracts subject, SANs, expiry, and SPKI pin."""
    cert = x509.load_pem_x509_certificate(pem_bytes)
    try:
        san_ext = cert.extensions.get_extension_for_class(x509.SubjectAlternativeName)
        sans: List[str] = san_ext.value.get_values_for_type(x509.DNSName)
    except x509.ExtensionNotFound:
        sans = []

    spki_der = cert.public_key().public_bytes(
        encoding=serialization.Encoding.DER,
        format=serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    spki_sha256 = hashlib.sha256(spki_der).hexdigest()
    now = datetime.now(timezone.utc)
    days_left = (cert.not_valid_after_utc - now).total_seconds() / 86400

    return {
        "subject": cert.subject.rfc4514_string(),
        "issuer": cert.issuer.rfc4514_string(),
        "sans": sans,
        "days_remaining": round(days_left, 2),
        "spki_sha256": spki_sha256,
    }
```

### Scenario 7: Key-Rotation Keyring (`kid`-Tagged Multi-Key AEAD Decryption)
*Why*: Zero-downtime key rotation requires encrypting new records with `active_kid` while still decrypting older records encrypted with previous `kid`s.

```python
import json
import os
from typing import Dict
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


class KeyringCipher:
    """Supports zero-downtime AES-GCM key rotation via `kid` metadata."""
    def __init__(self, keys: Dict[str, bytes], active_kid: str) -> None:
        if active_kid not in keys:
            raise ValueError("active_kid must exist in keys")
        self._keys = dict(keys)
        self._active_kid = active_kid

    def encrypt(self, plaintext: bytes, aad: bytes = b"") -> bytes:
        nonce = os.urandom(12)
        # Bind kid inside AAD so an attacker cannot trick decrypt into trying another kid
        bound_aad = self._active_kid.encode("utf-8") + b"|" + aad
        ct = AESGCM(self._keys[self._active_kid]).encrypt(nonce, plaintext, bound_aad)
        envelope = {"kid": self._active_kid, "n": nonce.hex(), "ct": ct.hex()}
        return json.dumps(envelope, separators=(",", ":")).encode("utf-8")

    def decrypt(self, token: bytes, aad: bytes = b"") -> bytes:
        env = json.loads(token.decode("utf-8"))
        kid = env["kid"]
        if kid not in self._keys:
            raise KeyError(f"Unknown key ID: {kid}")
        bound_aad = kid.encode("utf-8") + b"|" + aad
        return AESGCM(self._keys[kid]).decrypt(bytes.fromhex(env["n"]), bytes.fromhex(env["ct"]), bound_aad)
```

### Scenario 8: `SecretStr` Wrapper Preventing Accidental `print()` / Traceback Leaks
*Why*: Standard `str` secrets show up in `repr(config)`, FastAPI tracebacks, and `logging` dumps. Wrapping secrets in a custom class with masked `__repr__` and `__str__` prevents accidental exposure.

```python
class SecretStr:
    """Masks secret value in repr(), str(), and f-strings unless explicitly unwrapped."""
    __slots__ = ("_value",)

    def __init__(self, value: str) -> None:
        self._value = value

    def get_secret_value(self) -> str:
        return self._value

    def __repr__(self) -> str:
        return "SecretStr('**********')"

    def __str__(self) -> str:
        return "**********"
```

### Scenario 9: ChaCha20-Poly1305 & AES-GCM-SIV for Nonce-Misuse Resistance / Software Speed
*Why*: On CPUs without AES-NI hardware acceleration (older ARM IoT/embedded), `ChaCha20Poly1305` is ~3x faster than AES-GCM in pure software; `AESGCMSIV` (RFC 8452) degrades gracefully instead of leaking GHASH keys if a nonce ever repeats.

```python
import os
from cryptography.hazmat.primitives.ciphers.aead import ChaCha20Poly1305


def chacha_encrypt_decrypt(key: bytes, plaintext: bytes, aad: bytes) -> bytes:
    """Demonstrates 256-bit ChaCha20-Poly1305 AEAD encryption & decryption."""
    cipher = ChaCha20Poly1305(key)
    nonce = os.urandom(12)
    ct = cipher.encrypt(nonce, plaintext, aad)
    return cipher.decrypt(nonce, ct, aad)
```

### Scenario 10: RSA-OAEP (SHA-256) Hybrid Key Wrapping
*Why*: RSA can only encrypt tiny payloads (`key_bytes - 66` for 2048-bit OAEP-SHA256). Always encrypt data with AES-GCM/ChaCha20, and encrypt **only the 32-byte symmetric key** with RSA-OAEP!

```python
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding, rsa


def rsa_wrap_unwrap_dek(dek: bytes) -> bytes:
    """Wraps and unwraps a 32-byte symmetric DEK using RSA-2048 OAEP-SHA256."""
    priv = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    pub = priv.public_key()
    oaep = padding.OAEP(
        mgf=padding.MGF1(algorithm=hashes.SHA256()),
        algorithm=hashes.SHA256(),
        label=None,
    )
    wrapped = pub.encrypt(dek, oaep)
    return priv.decrypt(wrapped, oaep)
```

### Scenario 11: Streaming Multi-GB File Encryption (Chunked AES-GCM with Reorder/Truncation Protection)
*Why*: `AESGCM.encrypt()` requires loading the entire plaintext into RAM. For 10 GB backups, split into 64 KB chunks—**and** bind `(chunk_index, is_final)` into AAD so an attacker cannot reorder, drop, or truncate trailing chunks!

```python
import os
import struct
from pathlib import Path
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

CHUNK_SIZE = 64 * 1024  # 64 KB


def encrypt_file_streaming(key: bytes, src_path: Path, dst_path: Path) -> None:
    """Encrypts a large file in 64 KB AES-GCM chunks with chunk-index + EOF AAD binding."""
    aes = AESGCM(key)
    base_nonce = os.urandom(12)
    with open(src_path, "rb") as fin, open(dst_path, "wb") as fout:
        fout.write(base_nonce)
        idx = 0
        while True:
            chunk = fin.read(CHUNK_SIZE)
            is_final = len(chunk) < CHUNK_SIZE
            # Derive per-chunk nonce deterministically by XORing base_nonce with chunk index
            chunk_nonce = (int.from_bytes(base_nonce, "big") ^ idx).to_bytes(12, "big")
            aad = struct.pack(">Q?", idx, is_final)
            ct = aes.encrypt(chunk_nonce, chunk, aad)
            fout.write(struct.pack(">I?", len(ct), is_final))
            fout.write(ct)
            if is_final:
                break
            idx += 1
```

### Scenario 12: X25519 Elliptic-Curve Diffie-Hellman (ECDH) + HKDF Shared Session Key
*Why*: Establishes a forward-secret symmetric AES-GCM key between two parties over an untrusted channel without ever transmitting the key.

```python
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric.x25519 import X25519PrivateKey
from cryptography.hazmat.primitives.kdf.hkdf import HKDF


def x25519_derive_shared_key(transcript_context: bytes) -> tuple[bytes, bytes]:
    """Performs an X25519 key exchange and derives identical 256-bit keys on both sides."""
    alice_priv = X25519PrivateKey.generate()
    bob_priv = X25519PrivateKey.generate()

    alice_shared = alice_priv.exchange(bob_priv.public_key())
    bob_shared = bob_priv.exchange(alice_priv.public_key())

    def _kdf(shared_secret: bytes) -> bytes:
        return HKDF(
            algorithm=hashes.SHA256(),
            length=32,
            salt=None,
            info=b"x25519-session-v1|" + transcript_context,
        ).derive(shared_secret)

    return _kdf(alice_shared), _kdf(bob_shared)
```

### Scenario 13: RFC 6238 TOTP (Time-Based One-Time Password) in Pure Stdlib
*Why*: Implements 2FA authenticator codes (`Google Authenticator` / `1Password`) using only `hmac`, `hashlib`, `struct`, and `time`—with constant-time comparison and ±1 step clock-skew tolerance.

```python
import base64
import hashlib
import hmac
import struct
import time


def _hotp(secret_b32: str, counter: int, digits: int = 6) -> str:
    key = base64.b32decode(secret_b32.upper().replace(" ", ""), casefold=True)
    msg = struct.pack(">Q", counter)
    digest = hmac.new(key, msg, hashlib.sha1).digest()
    offset = digest[-1] & 0x0F
    code_int = (struct.unpack(">I", digest[offset: offset + 4])[0] & 0x7FFFFFFF) % (10 ** digits)
    return f"{code_int:0{digits}d}"


def verify_totp(secret_b32: str, user_code: str, period: int = 30, skew_steps: int = 1) -> bool:
    """Verifies a 6-digit TOTP code in constant time across ±1 time windows."""
    now_step = int(time.time()) // period
    matched = False
    for delta in range(-skew_steps, skew_steps + 1):
        expected = _hotp(secret_b32, now_step + delta)
        if hmac.compare_digest(user_code.strip(), expected):
            matched = True
    return matched
```

### Scenario 14: Signed Expiring URL / Download Token (`HMAC-SHA256`, Zero DB Lookup)
*Why*: Issues time-limited pre-signed download links without storing every token in a database.

```python
import base64
import hashlib
import hmac
import json
import time
from typing import Any, Dict


def sign_expiring_token(secret: bytes, payload: Dict[str, Any], ttl_seconds: int = 600) -> str:
    """Creates a compact URL-safe HMAC-SHA256 signed token with an `exp` claim."""
    body = dict(payload)
    body["exp"] = int(time.time()) + ttl_seconds
    raw_b64 = base64.urlsafe_b64encode(
        json.dumps(body, sort_keys=True, separators=(",", ":")).encode("utf-8")
    ).rstrip(b"=")
    sig = hmac.new(secret, raw_b64, hashlib.sha256).digest()
    sig_b64 = base64.urlsafe_b64encode(sig).rstrip(b"=")
    return f"{raw_b64.decode('ascii')}.{sig_b64.decode('ascii')}"


def verify_expiring_token(secret: bytes, token: str) -> Dict[str, Any]:
    """Verifies signature in constant time and enforces expiration."""
    try:
        raw_part, sig_part = token.split(".", 1)
    except ValueError as exc:
        raise ValueError("Malformed token format") from exc

    expected_sig = hmac.new(secret, raw_part.encode("ascii"), hashlib.sha256).digest()
    expected_b64 = base64.urlsafe_b64encode(expected_sig).rstrip(b"=").decode("ascii")
    if not hmac.compare_digest(sig_part, expected_b64):
        raise ValueError("Invalid token signature")

    padded = raw_part + "=" * (-len(raw_part) % 4)
    data = json.loads(base64.urlsafe_b64decode(padded).decode("utf-8"))
    if int(time.time()) > int(data["exp"]):
        raise ValueError("Token expired")
    return data
```

### Scenario 15: `MultiFernet` Zero-Downtime Key Rotation & Token TTL Enforcement
*Why*: `cryptography.fernet.MultiFernet` encrypts with the first key and automatically tries all keys on decrypt—plus `.rotate(token)` re-encrypts old tokens onto the newest key!

```python
from cryptography.fernet import Fernet, MultiFernet


def rotate_fernet_token(old_key: bytes, new_key: bytes, token: bytes) -> bytes:
    """Demonstrates MultiFernet decryption with old_key and rotation to new_key."""
    mf = MultiFernet([Fernet(new_key), Fernet(old_key)])
    return mf.rotate(token)
```

### Scenario 16: Argon2id Password Hashing (`argon2-cffi`) Best-Practice Wrapper
*Why*: Argon2id is the OWASP Password Storage Cheat Sheet #1 recommendation (memory-hard Blake2b matrix).

```python
def hash_and_verify_argon2id(password: str, candidate: str) -> tuple[str, bool]:
    """Hashes with Argon2id (64 MB RAM, 3 iterations, 4 lanes) and verifies."""
    from argon2 import PasswordHasher  # type: ignore[import-not-found]
    from argon2.exceptions import VerifyMismatchError  # type: ignore[import-not-found]

    ph = PasswordHasher(time_cost=3, memory_cost=65536, parallelism=4, hash_len=32, salt_len=16)
    encoded_hash = ph.hash(password)
    try:
        ph.verify(encoded_hash, candidate)
        return encoded_hash, True
    except VerifyMismatchError:
        return encoded_hash, False
```

### Scenario 17: Self-Signed X.509 Development Certificate Generator (ECDSA P-256 + SANs)
*Why*: Modern browsers and `httpx`/`requests` reject certificates without `SubjectAlternativeName` (SANs) even if `CommonName` is `localhost`.

```python
from datetime import datetime, timedelta, timezone
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.x509.oid import NameOID


def generate_dev_tls_cert(hostname: str = "localhost") -> tuple[bytes, bytes]:
    """Generates a P-256 self-signed TLS cert with SANs and returns (cert_pem, key_pem)."""
    key = ec.generate_private_key(ec.SECP256R1())
    subject = issuer = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, hostname)])
    now = datetime.now(timezone.utc)

    cert = (
        x509.CertificateBuilder()
        .subject_name(subject)
        .issuer_name(issuer)
        .public_key(key.public_key())
        .serial_number(x509.random_serial_number())
        .not_valid_before(now - timedelta(minutes=5))
        .not_valid_after(now + timedelta(days=90))
        .add_extension(x509.SubjectAlternativeName([x509.DNSName(hostname)]), critical=False)
        .sign(key, hashes.SHA256())
    )
    cert_pem = cert.public_bytes(serialization.Encoding.PEM)
    key_pem = key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=serialization.NoEncryption(),
    )
    return cert_pem, key_pem
```

### Scenario 18: Hashing Passwords/API Keys for Database Lookup (`HMAC-SHA256` Pepper vs Raw SHA-256)
*Why*: Storing `SHA256(api_key)` in a database allows fast lookup, **but** if the DB leaks, low-entropy keys can be rainbow-tabled. Using `HMAC-SHA256(server_pepper, api_key)` makes a DB-only leak useless without the server's KMS/env pepper!

```python
import hashlib
import hmac


def hash_api_key_for_db(pepper: bytes, raw_api_key: str) -> str:
    """Computes a keyed HMAC-SHA256 digest for fast, peppered DB lookup."""
    return hmac.new(pepper, raw_api_key.encode("utf-8"), hashlib.sha256).hexdigest()
```

---

## 📊 Complete Reference Tables

### Table 1: Symmetric & AEAD Ciphers Comparison

| Cipher | Key Size | Nonce Size | Integrity Built-in? | Nonce-Reuse Impact | Best Use Case |
| :--- | :---: | :---: | :---: | :--- | :--- |
| **AES-256-GCM** | 256-bit | 96-bit (12 B) | Yes (128-bit GHASH) | **Catastrophic** (keystream + GHASH key $H$ leak) | Default AEAD on x86/ARMv8 with AES-NI |
| **AES-256-GCM-SIV** | 256-bit | 96-bit (12 B) | Yes | Safe (leaks only equality of identical plaintexts) | High-volume/distributed systems risking nonce repeat |
| **ChaCha20-Poly1305** | 256-bit | 96-bit (12 B) | Yes (Poly1305 MAC) | Catastrophic | Software-only CPUs without AES-NI |
| **XChaCha20-Poly1305** | 256-bit | **192-bit (24 B)** | Yes | Negligible random collision ($2^{-96}$ at $2^{48}$ msgs) | Random-nonce encryption at massive scale |
| **Fernet** | 128-bit AES-CBC + 128-bit HMAC | 128-bit IV | Yes (HMAC-SHA256) | Safe IVs; includes timestamp | Simple symmetric tokens (`MultiFernet` rotation) |
| **Raw AES-ECB / CBC** | 128–256-bit | None / 128-bit | **NO** | ECB leaks patterns; CBC vulnerable to padding oracle | **NEVER use directly** |

### Table 2: Password Hashing & KDF Selection Guide

| Algorithm | Purpose | Recommended Parameters | Avoid When |
| :--- | :--- | :--- | :--- |
| **Argon2id** | User passwords | `memory_cost=65536` (64 MiB), `time_cost=3`, `parallelism=4` | Need zero external deps (use `scrypt`) |
| **`hashlib.scrypt`** | User passwords / passphrase KDF | `n=2**15`, `r=8`, `p=1`, `dklen=32` | Memory-constrained < 32 MB containers |
| **PBKDF2-HMAC-SHA256** | FIPS-140-2/3 compliance | `iterations >= 600_000`, 16-byte salt | Non-FIPS apps (weak against GPU cracking) |
| **HKDF-SHA256** | Key derivation from **high-entropy** secret | `salt=random`, `info=domain_context` | **NEVER use on user passwords!** (not slow/memory-hard) |

### Table 3: Asymmetric Encryption & Digital Signatures

| Algorithm | Operation | Key Size / Curve | Security Note |
| :--- | :--- | :--- | :--- |
| **Ed25519** | Digital Signatures | 256-bit Curve25519 | **Recommended**: deterministic, fast, immune to `k`-reuse |
| **ECDSA (P-256)** | Digital Signatures | 256-bit NIST P-256 | Requires CSPRNG `k` per signature; FIPS-compliant |
| **X25519** | Key Exchange (ECDH) | 256-bit Curve25519 | Pair with HKDF to derive symmetric AEAD keys |
| **RSA-OAEP (SHA-256)** | Key Wrapping / Small Encryption | >= 2048-bit (3072-bit preferred) | **Never** use PKCS#1 v1.5 encryption (Bleichenbacher attack) |
| **RSA-PSS (SHA-256)** | Digital Signatures | >= 2048-bit | Prefer over PKCS#1 v1.5 signatures |

---

## 🔐 Advanced Security Patterns: TLS Hardening, Blind Indexes, BLAKE2b, Streaming MACs & Cryptographic Erasure

### Scenario 19: Hardened `ssl.SSLContext` (TLS 1.2+/1.3 + Certificate Verification + Hostname Check)
*Why*: Disabling `verify=False` or using `ssl._create_unverified_context()` exposes every HTTPS call to trivial MITM attacks. Always enforce `TLSv1_2` minimum, `CERT_REQUIRED`, and `check_hostname=True`.

```python
import ssl
from pathlib import Path


def create_hardened_tls_context(ca_bundle_path: Path | None = None) -> ssl.SSLContext:
    """Creates a strict TLS 1.2+ client context with hostname & cert verification."""
    ctx = ssl.create_default_context(
        purpose=ssl.Purpose.SERVER_AUTH,
        cafile=str(ca_bundle_path) if ca_bundle_path else None,
    )
    ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    ctx.verify_mode = ssl.CERT_REQUIRED
    ctx.check_hostname = True
    return ctx
```

### Scenario 20: Field-Level Database Encryption with Searchable Blind Index (`HMAC-SHA256`)
*Why*: AES-GCM produces randomized ciphertexts (`SELECT * FROM users WHERE ssn_ct = ?` won't match!). Store **both** the AES-GCM ciphertext AND a truncated keyed `HMAC-SHA256(blind_key, normalized_ssn)` blind index for exact-match queries without exposing plaintext!

```python
import hashlib
import hmac
import os
from typing import Tuple
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


def encrypt_pii_with_blind_index(
    enc_key: bytes,
    blind_index_key: bytes,
    record_id: str,
    ssn: str,
) -> Tuple[bytes, bytes, str]:
    """
    Encrypts `ssn` with AES-GCM (bound to `record_id` AAD) and computes a
    keyed blind index for indexed SQL lookups.
    """
    normalized = ssn.strip().replace("-", "")
    nonce = os.urandom(12)
    ct = AESGCM(enc_key).encrypt(nonce, normalized.encode("utf-8"), record_id.encode("utf-8"))
    # Truncate blind index to 16 bytes (128 bits) to limit information leakage while keeping collisions negligible
    blind_idx = hmac.new(blind_index_key, normalized.encode("utf-8"), hashlib.sha256).hexdigest()[:32]
    return nonce, ct, blind_idx
```

### Scenario 21: `hashlib.blake2b` Keyed MAC + Domain Personalization (Stdlib, Faster Than SHA-256!)
*Why*: BLAKE2b (RFC 7693) is built into Python's `hashlib`, is **immune to length-extension attacks**, supports native `key=` (no separate HMAC wrapper needed), and runs faster than SHA-256 on 64-bit CPUs.

```python
import hashlib
import hmac


def blake2b_mac(key: bytes, message: bytes, person: bytes = b"app-v1") -> bytes:
    """Computes a 256-bit keyed BLAKE2b MAC with domain personalization."""
    return hashlib.blake2b(message, key=key, digest_size=32, person=person).digest()


def verify_blake2b_mac(key: bytes, message: bytes, tag: bytes, person: bytes = b"app-v1") -> bool:
    expected = blake2b_mac(key, message, person=person)
    return hmac.compare_digest(tag, expected)
```

### Scenario 22: Streaming HMAC Verification for Multi-GB Artifacts
*Why*: Calling `hmac.new(key, path.read_bytes(), hashlib.sha256)` OOMs on large files. Stream in 1 MB chunks so RAM stays $O(1)$.

```python
import hashlib
import hmac
from pathlib import Path


def hmac_sha256_file(key: bytes, file_path: Path, chunk_size: int = 1024 * 1024) -> str:
    """Computes HMAC-SHA256 of a large file in constant memory."""
    mac = hmac.new(key, digestmod=hashlib.sha256)
    with open(file_path, "rb") as f:
        while chunk := f.read(chunk_size):
            mac.update(chunk)
    return mac.hexdigest()
```

### Scenario 23: Strict JWT Verification (Blocking `alg: none` & RS256-to-HS256 Key Confusion)
*Why*: Never call `jwt.decode(token, key)` without pinning `algorithms=[...]` and requiring `exp`, `iss`, and `aud`.

```python
from typing import Any, Dict


def verify_jwt_strict(token: str, public_key_pem: bytes, expected_iss: str, expected_aud: str) -> Dict[str, Any]:
    """Verifies an RS256 JWT with pinned algorithm allowlist and required claims."""
    import jwt  # type: ignore[import-not-found]

    return jwt.decode(
        token,
        key=public_key_pem,
        algorithms=["RS256"],  # NEVER include HS256 or 'none' alongside RS256!
        issuer=expected_iss,
        audience=expected_aud,
        options={"require": ["exp", "iat", "iss", "aud", "sub"]},
    )
```

### Scenario 24: Cryptographic Erasure (GDPR "Right to Be Forgotten" in Immutable Backups)
*Why*: Deleting a user row from PostgreSQL doesn't remove it from immutable S3 backups or WAL archives. Encrypt each tenant/user's data with a **per-user DEK**, and shred the user's DEK upon deletion—making all backup copies permanently unrecoverable!

```python
from typing import Dict


class TenantKeyStore:
    """Demonstrates cryptographic erasure by destroying per-tenant DEKs."""
    def __init__(self) -> None:
        self._deks: Dict[str, bytes] = {}

    def register_tenant(self, tenant_id: str, dek: bytes) -> None:
        self._deks[tenant_id] = dek

    def shred_tenant(self, tenant_id: str) -> bool:
        """Destroys the tenant's DEK, rendering all backups cryptographically unreadable."""
        return self._deks.pop(tenant_id, None) is not None
```

### Scenario 25: `secrets.choice` Diceware / High-Entropy Passphrase Generator (Zero Modulo Bias)
*Why*: `os.urandom(1)[0] % len(alphabet)` introduces modulo bias unless `len(alphabet)` divides 256! `secrets.choice()` uses rejection sampling internally for exact uniform distribution.

```python
import secrets
import string


def generate_unbiased_password(length: int = 20) -> str:
    """Generates a high-entropy password using rejection-sampled secrets.choice()."""
    alphabet = string.ascii_letters + string.digits + "!@#$%^&*()-_=+"
    return "".join(secrets.choice(alphabet) for _ in range(length))
```

### Scenario 26: AES-GCM-SIV (Nonce-Misuse-Resistant AEAD) for Distributed Workers
*Why*: When millions of stateless workers encrypt under a shared key without centralized nonce coordination, `AESGCMSIV` (RFC 8452) ensures that even if a nonce accidentally repeats, no GHASH key is leaked and only exact-plaintext equality is revealed.

```python
import os
from cryptography.hazmat.primitives.ciphers.aead import AESGCMSIV


def encrypt_aes_gcm_siv(key: bytes, plaintext: bytes, aad: bytes) -> tuple[bytes, bytes]:
    """Encrypts with 256-bit AES-GCM-SIV (nonce-misuse resistant)."""
    nonce = os.urandom(12)
    ct = AESGCMSIV(key).encrypt(nonce, plaintext, aad)
    return nonce, ct
```

### Scenario 27: Verifying `PEM` Private Key Passphrase & Detecting Unencrypted Keys on Disk
*Why*: Production audits require verifying that private keys stored on disk are encrypted (`PKCS8` with `BestAvailableEncryption`) rather than plaintext (`NoEncryption`).

```python
from cryptography.hazmat.primitives import serialization


def is_pem_private_key_encrypted(pem_bytes: bytes) -> bool:
    """Returns True if a PEM private key is password-protected on disk."""
    try:
        serialization.load_pem_private_key(pem_bytes, password=None)
        return False  # Loaded without password -> plaintext key!
    except TypeError:
        return True   # Raised TypeError: Password was not given but private key is encrypted
```

### Scenario 28: Tamper-Evident Hash-Chained Audit Log (Detects Row Deletion & Reordering)
*Why*: Per-row HMAC detects modifying a row, **but** an attacker with DB access could still delete or reorder entire rows! Chaining `entry_hash = HMAC(key, prev_hash || canonical_body)` makes the entire log sequence tamper-evident.

```python
import hashlib
import hmac
import json
from typing import Any, Dict, List


class ChainedAuditLog:
    """Append-only audit log where every entry commits to the previous entry's HMAC."""
    def __init__(self, mac_key: bytes) -> None:
        self._key = mac_key
        self._entries: List[Dict[str, Any]] = []
        self._tip_hex = "0" * 64  # Genesis sentinel

    def append(self, actor: str, action: str, target: str) -> Dict[str, Any]:
        body = {
            "seq": len(self._entries),
            "prev": self._tip_hex,
            "actor": actor,
            "action": action,
            "target": target,
        }
        canonical = json.dumps(body, sort_keys=True, separators=(",", ":")).encode("utf-8")
        tag = hmac.new(self._key, canonical, hashlib.sha256).hexdigest()
        record = {**body, "hmac": tag}
        self._entries.append(record)
        self._tip_hex = tag
        return record

    def verify_chain(self) -> bool:
        expected_prev = "0" * 64
        for idx, rec in enumerate(self._entries):
            if rec["seq"] != idx or rec["prev"] != expected_prev:
                return False
            body = {k: v for k, v in rec.items() if k != "hmac"}
            canonical = json.dumps(body, sort_keys=True, separators=(",", ":")).encode("utf-8")
            expected_tag = hmac.new(self._key, canonical, hashlib.sha256).hexdigest()
            if not hmac.compare_digest(rec["hmac"], expected_tag):
                return False
            expected_prev = expected_tag
        return True
```

### Scenario 29: Ephemeral X25519 Sealed Box (Anonymous Sender -> Recipient Public Key)
*Why*: Allows any client holding only a server's **public** X25519 key to encrypt a secret payload without any prior shared secret or interactive handshake.

```python
import os
from dataclasses import dataclass
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric.x25519 import X25519PrivateKey, X25519PublicKey
from cryptography.hazmat.primitives.ciphers.aead import ChaCha20Poly1305
from cryptography.hazmat.primitives.kdf.hkdf import HKDF


@dataclass(frozen=True, slots=True)
class SealedMessage:
    ephemeral_pub_raw: bytes
    nonce: bytes
    ciphertext: bytes


def sealed_box_encrypt(recipient_pub: X25519PublicKey, plaintext: bytes) -> SealedMessage:
    """Encrypts `plaintext` to `recipient_pub` using an ephemeral X25519 keypair."""
    eph_priv = X25519PrivateKey.generate()
    eph_pub_raw = eph_priv.public_key().public_bytes(
        serialization.Encoding.Raw, serialization.PublicFormat.Raw
    )
    shared = eph_priv.exchange(recipient_pub)
    key = HKDF(
        algorithm=hashes.SHA256(),
        length=32,
        salt=eph_pub_raw,
        info=b"sealed-box-v1",
    ).derive(shared)
    nonce = os.urandom(12)
    ct = ChaCha20Poly1305(key).encrypt(nonce, plaintext, eph_pub_raw)
    return SealedMessage(eph_pub_raw, nonce, ct)


def sealed_box_decrypt(recipient_priv: X25519PrivateKey, msg: SealedMessage) -> bytes:
    """Decrypts a SealedMessage using the recipient's private X25519 key."""
    eph_pub = X25519PublicKey.from_public_bytes(msg.ephemeral_pub_raw)
    shared = recipient_priv.exchange(eph_pub)
    key = HKDF(
        algorithm=hashes.SHA256(),
        length=32,
        salt=msg.ephemeral_pub_raw,
        info=b"sealed-box-v1",
    ).derive(shared)
    return ChaCha20Poly1305(key).decrypt(msg.nonce, msg.ciphertext, msg.ephemeral_pub_raw)
```

### Scenario 30: Length-Hiding Padding (`ISO/IEC 7816-4`) Before AEAD Encryption
*Why*: AES-GCM and ChaCha20 are stream-based—ciphertext length equals plaintext length! Encrypting `"yes"` (3 B) vs `"no"` (2 B) leaks the answer by byte count unless padded to fixed block buckets (e.g., 64-byte multiples).

```python
def pad_iso7816_4(data: bytes, block_size: int = 64) -> bytes:
    """Pads `data` with 0x80 followed by 0x00 bytes to a multiple of `block_size`."""
    pad_len = block_size - (len(data) % block_size)
    return data + b"\x80" + b"\x00" * (pad_len - 1)


def unpad_iso7816_4(padded: bytes) -> bytes:
    """Removes ISO/IEC 7816-4 padding (after AEAD tag verification!)."""
    idx = padded.rfind(b"\x80")
    if idx == -1 or any(b != 0 for b in padded[idx + 1:]):
        raise ValueError("Invalid ISO 7816-4 padding")
    return padded[:idx]
```

### Scenario 31: RSA-PSS Digital Signature (Probabilistic, Modern Standard)
*Why*: When RSA signatures are required for legacy/enterprise compliance, always use **RSA-PSS** (not PKCS#1 v1.5) with SHA-256.

```python
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding, rsa


def rsa_pss_sign_and_verify(message: bytes) -> bool:
    """Signs and verifies `message` using 2048-bit RSA-PSS with SHA-256."""
    priv = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    pub = priv.public_key()
    pss = padding.PSS(mgf=padding.MGF1(hashes.SHA256()), salt_length=padding.PSS.MAX_LENGTH)

    sig = priv.sign(message, pss, hashes.SHA256())
    try:
        pub.verify(sig, message, pss, hashes.SHA256())
        return True
    except InvalidSignature:
        return False
```

### Scenario 32: Timing `PBKDF2-HMAC-SHA256` Iteration Count to Target ~250 ms
*Why*: Hardcoding `iterations=10_000` from a 2015 blog post is far too fast on modern CPUs. Tune iterations on your deployment hardware (minimum `600,000` per OWASP).

```python
import hashlib
import os
import time


def benchmark_pbkdf2(iterations: int = 600_000) -> float:
    """Measures PBKDF2-HMAC-SHA256 latency in milliseconds on the current host."""
    salt = os.urandom(16)
    t0 = time.perf_counter()
    hashlib.pbkdf2_hmac("sha256", b"correct-horse-battery-staple", salt, iterations, dklen=32)
    return round((time.perf_counter() - t0) * 1000, 2)
```

### Scenario 33: Preventing Secret Leakage via CLI `argv` (`/proc/<pid>/cmdline`)
*Why*: Passing `--api-key=sk_live_123` on the command line exposes the secret to **every local user** via `ps aux` and `/proc/<pid>/cmdline`! Read secrets from `stdin`, a `0o600` file, or a dedicated pipe FD.

```python
import getpass
import os
import sys
from pathlib import Path


def read_secret_safely(env_var: str, file_env_var: str) -> str:
    """
    Reads a secret using Docker/K8s best practice:
    1. `<ENV>_FILE` (mounted 0o400/0o600 secret file)
    2. `<ENV>` environment variable
    3. Interactive masked prompt (if TTY)
    Never accepts secrets via sys.argv!
    """
    file_path = os.getenv(file_env_var)
    if file_path:
        return Path(file_path).read_text(encoding="utf-8").strip()
    val = os.getenv(env_var)
    if val:
        return val
    if sys.stdin.isatty():
        return getpass.getpass(f"Enter {env_var}: ")
    raise RuntimeError(f"Missing secret: set {file_env_var} or {env_var}")
```

---

### Table 4: Cryptographic Anti-Patterns vs Production Fixes

| Anti-Pattern | Vulnerability / Attack | Production Fix |
| :--- | :--- | :--- |
| `random.choice()` / `random.randint()` for tokens | MT19937 state cloned in 624 outputs | `secrets.token_urlsafe()` / `secrets.choice()` |
| `if sig == expected:` | Byte-by-byte timing side-channel | `hmac.compare_digest(sig, expected)` |
| `SHA256(secret + msg)` | Length-extension attack | `hmac.new(secret, msg, hashlib.sha256)` or `blake2b(key=...)` |
| `MD5` / `SHA-1` for passwords or integrity | Collision & GPU brute-force | `Argon2id` / `scrypt` (passwords); `SHA-256` / `BLAKE2b` (integrity) |
| Reusing AES-GCM nonce `(K, N)` | Plaintext XOR leak + GHASH key $H$ recovery | Fresh `os.urandom(12)` + DEK rotation, or `AES-GCM-SIV` / `XChaCha20` |
| `AES-ECB` or unauthenticated `AES-CBC` | Pattern leakage / Padding Oracle attack | Use AEAD (`AESGCM`, `ChaCha20Poly1305`, `Fernet`) |
| `bcrypt` without length check | Silent truncation at 72 bytes | Use `Argon2id` or `scrypt` |
| `jwt.decode(tok, pub)` without `algorithms=` | `alg: none` / RS256->HS256 key confusion | Pin `algorithms=["RS256"]` + validate `iss`, `aud`, `exp` |
| `ssl._create_unverified_context()` | Trivial HTTPS MITM | `ssl.create_default_context()` with `TLSv1_2`+ |
| Passing secrets in `sys.argv` | Visible in `ps aux` / `/proc/pid/cmdline` | Read from `0o600` file (`_FILE`) or `stdin` |

---

## 🛡️ Deep-Dive Security Engineering: CRIME/BREACH, Live TLS Monitoring, Key Wrapping & Zero-Trust Vault

### Scenario 34: Why You Must NEVER Compress Attacker-Controlled Data Before Encrypting (CRIME / BREACH)
*Why*: Compression shrinks repeated strings. If an attacker injects guesses alongside a secret cookie/token and observes ciphertext length (`len(encrypt(compress(secret + guess)))`), a shorter ciphertext reveals a matching prefix!
- **Rule**: Never compress user-controlled input together with secrets before AEAD encryption. If you must compress static data, pad afterward (`ISO/IEC 7816-4`).

### Scenario 35: Live Remote TLS Endpoint Certificate Expiry Monitor (`ssl` + `x509`)
*Why*: Connects with a hardened `SSLContext`, grabs the peer's DER certificate, and alerts if `not_valid_after_utc` is within 14 days.

```python
import socket
import ssl
from datetime import datetime, timezone
from cryptography import x509


def check_remote_tls_expiry(hostname: str, port: int = 443, timeout_s: float = 5.0) -> float:
    """Connects over TLS 1.2+ and returns days remaining until leaf cert expiration."""
    ctx = ssl.create_default_context()
    ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    with socket.create_connection((hostname, port), timeout=timeout_s) as sock:
        with ctx.wrap_socket(sock, server_hostname=hostname) as tls_sock:
            der_bytes = tls_sock.getpeercert(binary_form=True)
            assert der_bytes is not None
            cert = x509.load_der_x509_certificate(der_bytes)
            delta = cert.not_valid_after_utc - datetime.now(timezone.utc)
            return round(delta.total_seconds() / 86400, 2)
```

### Scenario 36: `HKDFExpand` When Input Key Material Is Already Uniformly Random
*Why*: When your root key is already a 256-bit CSPRNG key (`os.urandom(32)`), you can use `HKDFExpand` directly (skipping the Extract phase) to mint unlimited purpose-specific keys at ultra-low cost.

```python
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.kdf.hkdf import HKDFExpand


def expand_uniform_master_key(master_256bit: bytes, purpose: bytes) -> bytes:
    """Fast HKDF-Expand for already-uniform 256-bit master keys."""
    if len(master_256bit) < 32:
        raise ValueError("master_256bit must be at least 32 bytes")
    return HKDFExpand(
        algorithm=hashes.SHA256(),
        length=32,
        info=purpose,
    ).derive(master_256bit)
```

### Scenario 37: AES Key Wrap (`RFC 3394` / `aes_key_wrap`) for Wrapping Keys Without Nonces
*Why*: `cryptography.hazmat.primitives.keywrap.aes_key_wrap` wraps a 256-bit DEK deterministically under a KEK **without needing a nonce** (ideal for HSM/KMS-compatible key wrapping).

```python
from cryptography.hazmat.primitives.keywrap import aes_key_unwrap, aes_key_wrap


def rfc3394_wrap_unwrap(kek: bytes, dek: bytes) -> bytes:
    """Wraps and unwraps a 32-byte DEK using deterministic RFC 3394 AES Key Wrap."""
    wrapped = aes_key_wrap(kek, dek)      # Adds 8-byte integrity check value (40 bytes total)
    return aes_key_unwrap(kek, wrapped)   # Verifies integrity and returns 32-byte DEK
```

### Scenario 38: Verifying Certificate Signature Against an Issuer CA Public Key
*Why*: Validates that a leaf X.509 certificate was genuinely signed by your internal Root/Intermediate CA.

```python
from cryptography import x509
from cryptography.exceptions import InvalidSignature
from cryptography.hazmat.primitives.asymmetric import ec, ed25519, rsa, padding


def verify_cert_issued_by(leaf_cert: x509.Certificate, issuer_cert: x509.Certificate) -> bool:
    """Verifies `leaf_cert`'s signature using `issuer_cert`'s public key."""
    pub = issuer_cert.public_key()
    try:
        if isinstance(pub, rsa.RSAPublicKey):
            assert leaf_cert.signature_hash_algorithm is not None
            pub.verify(
                leaf_cert.signature,
                leaf_cert.tbs_certificate_bytes,
                padding.PKCS1v15(),
                leaf_cert.signature_hash_algorithm,
            )
        elif isinstance(pub, ec.EllipticCurvePublicKey):
            assert leaf_cert.signature_hash_algorithm is not None
            pub.verify(
                leaf_cert.signature,
                leaf_cert.tbs_certificate_bytes,
                ec.ECDSA(leaf_cert.signature_hash_algorithm),
            )
        elif isinstance(pub, ed25519.Ed25519PublicKey):
            pub.verify(leaf_cert.signature, leaf_cert.tbs_certificate_bytes)
        else:
            return False
        return True
    except InvalidSignature:
        return False
```

---

### Table 5: Python Stdlib & `cryptography` Security API Reference

| Module / Class | Purpose | Key Pitfall to Avoid |
| :--- | :--- | :--- |
| `secrets.token_urlsafe(32)` | Generate 256-bit API keys / tokens | Never use `random` module for security |
| `hmac.compare_digest(a, b)` | Constant-time MAC/token comparison | Never use `==` or `!=` on secrets/MACs |
| `hmac.new(k, m, hashlib.sha256)` | Keyed message authentication | Never use `hashlib.sha256(k + m)` |
| `hashlib.scrypt(...)` | Memory-hard password KDF (stdlib) | Set `n >= 2**14` (`16384`), `r=8`, `p=1` |
| `hashlib.blake2b(m, key=k)` | Fast keyed MAC & hashing (stdlib) | Specify `person=` for domain separation |
| `AESGCM` / `ChaCha20Poly1305` | Authenticated encryption (AEAD) | **Never** reuse `(key, nonce)` pair |
| `HKDF` / `HKDFExpand` | Key derivation from high-entropy IKM | Never use HKDF on low-entropy passwords |
| `Ed25519PrivateKey` | Fast, deterministic digital signatures | Preferred over ECDSA/RSA for new systems |

---

## 🏗️ Complete Reference Architecture: Zero-Trust Envelope Vault, mTLS & Compact Token Envelope

### Scenario 39: Compact Versioned AEAD Token Format (`v1.<kid>.<nonce_b64>.<ct_b64>`)
*Why*: Self-describing versioned tokens let you upgrade ciphers (e.g., `v1` AES-GCM -> `v2` XChaCha20) and rotate keys (`kid`) seamlessly without breaking active user sessions.

```python
import base64
import os
from typing import Dict
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


def _b64u_enc(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _b64u_dec(text: str) -> bytes:
    return base64.urlsafe_b64decode(text + "=" * (-len(text) % 4))


def seal_compact_token(keys: Dict[str, bytes], kid: str, plaintext: bytes, context: bytes) -> str:
    """Seals plaintext into `v1.<kid>.<nonce>.<ct>` with version+kid bound in AAD."""
    nonce = os.urandom(12)
    aad = f"v1|{kid}|".encode("utf-8") + context
    ct = AESGCM(keys[kid]).encrypt(nonce, plaintext, aad)
    return f"v1.{kid}.{_b64u_enc(nonce)}.{_b64u_enc(ct)}"


def open_compact_token(keys: Dict[str, bytes], token: str, context: bytes) -> bytes:
    """Verifies version, looks up `kid`, and decrypts in constant-time AEAD tag check."""
    parts = token.split(".")
    if len(parts) != 4 or parts[0] != "v1":
        raise ValueError("Unsupported or malformed token version")
    _ver, kid, nonce_s, ct_s = parts
    if kid not in keys:
        raise KeyError(f"Unknown key ID: {kid}")
    aad = f"v1|{kid}|".encode("utf-8") + context
    return AESGCM(keys[kid]).decrypt(_b64u_dec(nonce_s), _b64u_dec(ct_s), aad)
```

### Scenario 40: Mutual TLS (mTLS) Client & Server `SSLContext` Configuration
*Why*: In zero-trust microservice meshes, both the client **and** the server present and verify X.509 certificates signed by an internal CA.

```python
import ssl
from pathlib import Path


def build_mtls_server_context(server_cert: Path, server_key: Path, client_ca: Path) -> ssl.SSLContext:
    """Creates a strict TLS 1.3/1.2 server context requiring client certificates."""
    ctx = ssl.create_default_context(ssl.Purpose.CLIENT_AUTH)
    ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    ctx.load_cert_chain(certfile=str(server_cert), keyfile=str(server_key))
    ctx.load_verify_locations(cafile=str(client_ca))
    ctx.verify_mode = ssl.CERT_REQUIRED  # Rejects clients without a valid CA-signed cert
    return ctx


def build_mtls_client_context(client_cert: Path, client_key: Path, server_ca: Path) -> ssl.SSLContext:
    """Creates a strict mTLS client context presenting a client certificate."""
    ctx = ssl.create_default_context(ssl.Purpose.SERVER_AUTH, cafile=str(server_ca))
    ctx.minimum_version = ssl.TLSVersion.TLSv1_2
    ctx.load_cert_chain(certfile=str(client_cert), keyfile=str(client_key))
    ctx.verify_mode = ssl.CERT_REQUIRED
    ctx.check_hostname = True
    return ctx
```

### Scenario 41: `hashlib.shake_256` Extendable-Output Function (XOF) for Arbitrary-Length Digests
*Why*: Standard SHA-256 outputs exactly 32 bytes. `SHAKE256` (from the SHA-3 Keccak family, built into stdlib `hashlib`) produces any arbitrary output length `shake_256(data).digest(N)`.

```python
import hashlib


def derive_arbitrary_length_digest(seed_material: bytes, length_bytes: int = 64) -> bytes:
    """Derives an arbitrary-length cryptographic digest using SHA3 SHAKE256."""
    return hashlib.shake_256(seed_material).digest(length_bytes)
```

### Scenario 42: End-to-End Zero-Trust Secrets & Audit Subsystem
*Why*: Combines `HKDF` key separation, `Envelope` encryption (`AESGCM`), `Ed25519` audit-log checkpoint signing, and `hmac.compare_digest` into a single cohesive blueprint.

```python
import base64
import hashlib
import hmac
import json
import os
from datetime import datetime, timezone
from typing import Any, Dict, List
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.hkdf import HKDF


class ZeroTrustVault:
    """
    Production-grade secrets vault blueprint:
    - Derives independent KEK and Audit-HMAC keys via HKDF-SHA256.
    - Encrypts each secret with a fresh per-secret 256-bit DEK (AES-GCM).
    - Maintains a hash-chained, Ed25519-checkpointed audit trail.
    """
    def __init__(self, root_ikm: bytes, salt: bytes) -> None:
        self._kek = HKDF(hashes.SHA256(), 32, salt, b"ztv|kek-v1").derive(root_ikm)
        self._mac_key = HKDF(hashes.SHA256(), 32, salt, b"ztv|audit-mac-v1").derive(root_ikm)
        self._signer = Ed25519PrivateKey.generate()
        self._store: Dict[str, Dict[str, str]] = {}
        self._audit: List[Dict[str, Any]] = []
        self._tip = "0" * 64

    def put(self, name: str, secret_value: str) -> None:
        dek = AESGCM.generate_key(256)
        data_nonce = os.urandom(12)
        wrap_nonce = os.urandom(12)
        aad = name.encode("utf-8")

        ct = AESGCM(dek).encrypt(data_nonce, secret_value.encode("utf-8"), aad)
        wrapped_dek = AESGCM(self._kek).encrypt(wrap_nonce, dek, aad)

        self._store[name] = {
            "dn": base64.b64encode(data_nonce).decode("ascii"),
            "ct": base64.b64encode(ct).decode("ascii"),
            "wn": base64.b64encode(wrap_nonce).decode("ascii"),
            "wd": base64.b64encode(wrapped_dek).decode("ascii"),
        }
        self._append_audit("PUT", name)

    def get(self, name: str) -> str:
        rec = self._store[name]
        aad = name.encode("utf-8")
        dek = AESGCM(self._kek).decrypt(base64.b64decode(rec["wn"]), base64.b64decode(rec["wd"]), aad)
        pt = AESGCM(dek).decrypt(base64.b64decode(rec["dn"]), base64.b64decode(rec["ct"]), aad)
        self._append_audit("GET", name)
        return pt.decode("utf-8")

    def _append_audit(self, action: str, target: str) -> None:
        body = {
            "seq": len(self._audit),
            "ts": datetime.now(timezone.utc).isoformat(),
            "prev": self._tip,
            "action": action,
            "target": target,
        }
        canonical = json.dumps(body, sort_keys=True, separators=(",", ":")).encode("utf-8")
        mac = hmac.new(self._mac_key, canonical, hashlib.sha256).hexdigest()
        sig = self._signer.sign(mac.encode("ascii")).hex()
        self._audit.append({**body, "hmac": mac, "ed25519_sig": sig})
        self._tip = mac
```

### Quick Security Review Checklist (Before Merging Any Crypto/Auth PR)
1. **Randomness**: Are all tokens, salts, nonces, and keys generated with `secrets` or `os.urandom()` (never `random`)?
2. **Comparison**: Are all MACs, HMACs, and token digests compared with `hmac.compare_digest()`?
3. **AEAD & Nonces**: Is every encryption authenticated (`AESGCM` / `ChaCha20Poly1305` / `Fernet`), with unique `(key, nonce)` pairs and contextual `AAD`?
4. **Passwords**: Are passwords hashed with `Argon2id` or `scrypt` (never raw `SHA-256`, `MD5`, or `PBKDF2` with low iterations)?
5. **Key Separation**: Are encryption, MAC, and blind-index keys domain-separated via `HKDF`?
6. **TLS & JWT**: Are TLS `verify_mode=CERT_REQUIRED` + `check_hostname=True` enabled, and JWT `algorithms=[...]` pinned?

---

### Scenario 43: Preventing Replay Attacks Inside the Timestamp Window (`NonceReplayCache`)
*Why*: Even with a ±300-second HMAC timestamp window, an attacker who intercepts a signed `POST /transfer` request can replay it 50 times within those 300 seconds unless you track used `(nonce / jti)` values in a monotonic TTL cache or Redis `SETNX`!

```python
import time
from typing import Dict


class NonceReplayCache:
    """Tracks seen request nonces with monotonic expiration to block intra-window replays."""
    def __init__(self, ttl_seconds: float = 300.0) -> None:
        self._ttl = ttl_seconds
        self._seen: Dict[str, float] = {}

    def check_and_record(self, nonce: str) -> bool:
        """Returns True if `nonce` is fresh (not seen within TTL); False if replayed."""
        now = time.monotonic()
        # Evict expired nonces lazily
        expired = [k for k, exp in self._seen.items() if exp <= now]
        for k in expired:
            del self._seen[k]

        if nonce in self._seen:
            return False
        self._seen[nonce] = now + self._ttl
        return True
```

### Scenario 44: Length-Hiding Constant-Time Comparison (`hmac.compare_digest` on SHA-256 Digests)
*Why*: Even `hmac.compare_digest(a, b)` returns `False` immediately if `len(a) != len(b)`, leaking the expected secret's length! Hashing both inputs with `SHA-256` (or `HMAC` with an ephemeral key) before `compare_digest` guarantees both inputs are 32 bytes.

```python
import hashlib
import hmac


def constant_time_str_eq(a: str, b: str) -> bool:
    """Compares two variable-length strings without leaking length or prefix timing."""
    da = hashlib.sha256(a.encode("utf-8")).digest()
    db = hashlib.sha256(b.encode("utf-8")).digest()
    return hmac.compare_digest(da, db)
```

### Scenario 45: Loading PKCS#12 (`.p12` / `.pfx`) Client/Server Certificate Bundles
*Why*: Enterprise APIs and Windows/Java PKIs frequently distribute private keys + leaf cert + CA chain together in a single password-protected `.p12` file.

```python
from pathlib import Path
from typing import Any, Tuple
from cryptography.hazmat.primitives.serialization import pkcs12


def load_p12_bundle(p12_path: Path, password: str) -> Tuple[Any, Any, list[Any]]:
    """Extracts (private_key, leaf_cert, ca_certs) from a PKCS#12 archive."""
    raw = p12_path.read_bytes()
    priv_key, cert, additional_certs = pkcs12.load_key_and_certificates(
        raw, password.encode("utf-8")
    )
    return priv_key, cert, list(additional_certs)
```

### Scenario 46: Generating an X.509 Certificate Signing Request (CSR) for Internal PKI / ACME
*Why*: Never generate private keys on a central CA server and email them! Generate the private key locally on the target host and submit only a signed CSR.

```python
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.x509.oid import NameOID


def create_ecdsa_csr(domain: str, alt_domains: list[str]) -> tuple[bytes, bytes]:
    """Generates a P-256 private key and a SAN-equipped CSR (returns key_pem, csr_pem)."""
    priv = ec.generate_private_key(ec.SECP256R1())
    san_list = [x509.DNSName(d) for d in [domain, *alt_domains]]
    csr = (
        x509.CertificateSigningRequestBuilder()
        .subject_name(x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, domain)]))
        .add_extension(x509.SubjectAlternativeName(san_list), critical=False)
        .sign(priv, hashes.SHA256())
    )
    key_pem = priv.private_bytes(
        serialization.Encoding.PEM,
        serialization.PrivateFormat.PKCS8,
        serialization.NoEncryption(),
    )
    csr_pem = csr.public_bytes(serialization.Encoding.PEM)
    return key_pem, csr_pem
```

### Scenario 47: `hashlib.algorithms_guaranteed` & Runtime Cryptographic Capability Check
*Why*: In FIPS-140 hardened containers or older OpenSSL builds, certain algorithms (like `blake2b` or `md5` for non-security uses) may behave differently; check availability cleanly at startup.

```python
import hashlib


def verify_crypto_primitives() -> dict[str, bool]:
    """Checks availability of core stdlib cryptographic primitives."""
    return {
        "sha256": "sha256" in hashlib.algorithms_guaranteed,
        "sha3_256": "sha3_256" in hashlib.algorithms_guaranteed,
        "blake2b": "blake2b" in hashlib.algorithms_guaranteed,
        "scrypt": hasattr(hashlib, "scrypt"),
    }
```

### Table 6: Key Rotation & Incident Response Runbook

| Event | Immediate Action | Long-Term Remediation |
| :--- | :--- | :--- |
| **API Key / Secret Committed to Git** | Revoke key immediately (`git` history is permanent!) | Add `gitleaks` / `trufflehog` pre-commit & CI secret scanning |
| **AES-GCM Nonce Reuse Suspected** | Rotate KEK/DEK immediately; re-encrypt affected records | Migrate to envelope encryption or `AES-GCM-SIV` / `XChaCha20` |
| **TLS Private Key Compromised** | Revoke cert via CA (CRL/OCSP); deploy new keypair + CSR | Automate short-lived 7–90 day certs (ACME / SPIFFE) |
| **Database Hash Table Leaked** | Force password reset for any legacy `MD5`/`SHA1`/`PBKDF2` rows | Migrate to `Argon2id` + server-side `HMAC` pepper |

### Scenario 48: `secrets.randbits()` & Unbiased Shuffling (`secrets.SystemRandom().shuffle`)
*Why*: `random.shuffle(deck)` uses Mersenne Twister and is predictable! For security-sensitive shuffling (e.g., lottery, OTP recovery-code ordering, cryptographic sampling), use `secrets.SystemRandom().shuffle()`.

```python
import secrets
from typing import List, TypeVar

T = TypeVar("T")


def csprng_shuffle(items: List[T]) -> List[T]:
    """Returns a cryptographically shuffled copy of `items` using OS CSPRNG."""
    copy = list(items)
    secrets.SystemRandom().shuffle(copy)
    return copy


def generate_recovery_codes(count: int = 8) -> List[str]:
    """Generates human-readable 2FA backup recovery codes (XXXX-XXXX)."""
    alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"  # Excludes ambiguous 0/O/1/I
    codes: List[str] = []
    for _ in range(count):
        part1 = "".join(secrets.choice(alphabet) for _ in range(4))
        part2 = "".join(secrets.choice(alphabet) for _ in range(4))
        codes.append(f"{part1}-{part2}")
    return codes
```

### Scenario 49: Deriving Per-Tenant `Fernet` Keys Deterministically from a Master Secret (HKDF)
*Why*: `Fernet` expects a URL-safe Base64-encoded 32-byte key. Instead of storing 10,000 separate Fernet keys, derive each tenant's key on demand from one KMS master secret + `tenant_id` via `HKDF`.

```python
import base64
from cryptography.fernet import Fernet
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.kdf.hkdf import HKDF


def derive_tenant_fernet(master_secret: bytes, tenant_id: str) -> Fernet:
    """Derives a tenant-isolated Fernet instance using HKDF-SHA256."""
    raw_key = HKDF(
        algorithm=hashes.SHA256(),
        length=32,
        salt=b"fernet-tenant-salt-v1",
        info=f"tenant:{tenant_id}".encode("utf-8"),
    ).derive(master_secret)
    return Fernet(base64.urlsafe_b64encode(raw_key))
```

### Scenario 50: NIST SP 800-63B Password Strength Check (Length + Breach Blocklist, No Arbitrary Symbol Rules)
*Why*: Modern NIST 800-63B guidelines recommend **length >= 12–15 chars** and checking against known breached passwords (e.g., via k-anonymity SHA-1 prefix on HaveIBeenPwned) rather than forcing annoying `A1!` rules that push users toward `Password123!`.

```python
import unicodedata


def validate_password_nist(password: str, breached_set: set[str] | None = None) -> None:
    """Validates password per NIST SP 800-63B (NFKC normalization, >=12 chars, blocklist)."""
    normalized = unicodedata.normalize("NFKC", password)
    if len(normalized) < 12:
        raise ValueError("Password must be at least 12 characters long")
    if len(normalized.encode("utf-8")) > 1024:
        raise ValueError("Password exceeds maximum allowed length")
    if breached_set and normalized.lower() in breached_set:
        raise ValueError("Password appears in known breach corpus")
```

### Scenario 51: End-to-End Signed & Encrypted Job Queue Message (Producer -> Consumer)
*Why*: Combines `Envelope` encryption (`AESGCM`), `Ed25519` sender authentication, and `NonceReplayCache` into a complete producer/consumer security pattern.

```python
import base64
import json
import os
import time
from typing import Any, Dict
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey, Ed25519PublicKey
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


def seal_signed_job(
    shared_aes_key: bytes,
    sender_priv: Ed25519PrivateKey,
    job_payload: Dict[str, Any],
) -> bytes:
    """Encrypts a job with AES-GCM and signs the envelope with Ed25519."""
    jti = base64.urlsafe_b64encode(os.urandom(16)).decode("ascii")
    envelope = {
        "jti": jti,
        "iat": int(time.time()),
        "data": job_payload,
    }
    nonce = os.urandom(12)
    aad = jti.encode("ascii")
    ct = AESGCM(shared_aes_key).encrypt(nonce, json.dumps(envelope).encode("utf-8"), aad)

    header_and_ct = json.dumps({
        "jti": jti,
        "n": base64.b64encode(nonce).decode("ascii"),
        "ct": base64.b64encode(ct).decode("ascii"),
    }, sort_keys=True, separators=(",", ":")).encode("utf-8")

    sig = sender_priv.sign(header_and_ct)
    return json.dumps({
        "body": base64.b64encode(header_and_ct).decode("ascii"),
        "sig": base64.b64encode(sig).decode("ascii"),
    }).encode("utf-8")


def open_signed_job(
    shared_aes_key: bytes,
    sender_pub: Ed25519PublicKey,
    raw_msg: bytes,
    replay_cache: NonceReplayCache,
) -> Dict[str, Any]:
    """Verifies Ed25519 signature, checks replay cache, and decrypts AES-GCM job."""
    outer = json.loads(raw_msg.decode("utf-8"))
    body_bytes = base64.b64decode(outer["body"])
    sig_bytes = base64.b64decode(outer["sig"])
    sender_pub.verify(sig_bytes, body_bytes)  # Raises InvalidSignature on tamper

    inner = json.loads(body_bytes.decode("utf-8"))
    jti = inner["jti"]
    if not replay_cache.check_and_record(jti):
        raise ValueError(f"Replayed job ID detected: {jti}")

    pt = AESGCM(shared_aes_key).decrypt(
        base64.b64decode(inner["n"]),
        base64.b64decode(inner["ct"]),
        jti.encode("ascii"),
    )
    return json.loads(pt.decode("utf-8"))
```

### Table 7: Hashing Algorithms Quick Comparison

| Algorithm | Output Bits | Speed | Length-Extension Vulnerable? | Recommended Use |
| :--- | :---: | :---: | :---: | :--- |
| `MD5` / `SHA-1` | 128 / 160 | Very Fast | Yes | **Broken** — legacy checksums only (never security) |
| `SHA-256` / `SHA-512` | 256 / 512 | Fast | Yes (use `HMAC` for MAC!) | File integrity, digital signatures, HMAC |
| `SHA3-256` / `SHAKE256` | 256 / arbitrary | Medium | **No** (sponge construction) | Post-SHA2 hashing, XOF key derivation |
| `BLAKE2b` | 8–512 (default 512) | **Fastest** | **No** | High-speed hashing, keyed MAC (`key=`), personalization |

### Scenario 52: `os.fork()` & CSPRNG Fork-Safety Verification
*Why*: User-space PRNGs (including OpenSSL's older `RAND_bytes` before 1.1.1) could produce **identical random bytes** in parent and child processes after `os.fork()`. Python's `os.urandom()` and `secrets` call Linux `getrandom(2)` / macOS `getentropy(2)`, which are kernel-backed and fork-safe.

```python
import secrets


def mint_fork_safe_session_pair() -> tuple[str, str]:
    """Generates independent 256-bit tokens backed by kernel getrandom(2) / BCryptGenRandom."""
    return secrets.token_hex(32), secrets.token_hex(32)
```

### Scenario 53: Verifying Public/Private Keypair Match Before TLS Deployment
*Why*: A classic deployment outage happens when an engineer deploys a new TLS certificate with last year's private key (`SSL: error:0B080074:x509 certificate routines:X509_check_private_key:key values mismatch`). Verify the match in CI before deploying!

```python
from cryptography import x509
from cryptography.hazmat.primitives import serialization


def cert_matches_private_key(cert_pem: bytes, key_pem: bytes, password: bytes | None = None) -> bool:
    """Verifies that an X.509 certificate's public key matches a PEM private key."""
    cert = x509.load_pem_x509_certificate(cert_pem)
    priv = serialization.load_pem_private_key(key_pem, password=password)

    cert_pub_der = cert.public_key().public_bytes(
        serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo
    )
    priv_pub_der = priv.public_key().public_bytes(
        serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo
    )
    return cert_pub_der == priv_pub_der
```

### Scenario 54: SSH-Style Public Key SHA-256 Fingerprint (`base64` / Colon-Hex)
*Why*: Displays a human-verifiable public key fingerprint in logs without exposing private key material.

```python
import base64
import hashlib
from cryptography.hazmat.primitives import serialization


def public_key_fingerprint_sha256(public_key: object) -> str:
    """Returns an SSH-style `SHA256:<b64>` fingerprint for any cryptography public key."""
    der = public_key.public_bytes(  # type: ignore[attr-defined]
        serialization.Encoding.DER,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    digest = hashlib.sha256(der).digest()
    return "SHA256:" + base64.b64encode(digest).rstrip(b"=").decode("ascii")
```

---

| [⬅️ Module 07: JSON, XML & Serialization](07_json_xml_and_data_serialization.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 09: CLI & Terminal UI ➡️](09_cli_and_terminal_ui_click_typer_rich.md) |
| :--- | :---: | ---: |
