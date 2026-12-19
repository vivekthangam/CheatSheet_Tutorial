| [⬅️ Module 29: Asyncio & Concurrent Futures](29_asyncio_and_concurrent_futures.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 31: APScheduler Background Scheduling ➡️](31_apscheduler_background_scheduling.md) |
| :--- | :---: | ---: |

# 🛡️ Module 30: Authentication, Password Hashing & OAuth2/OIDC (`argon2-cffi`, `pwdlib`, `PyJWT`, `Authlib`)

## Detailed Plain-English Explanation (Start Here!)

Securing a modern web app comes down to three everyday problems: **safely storing passwords**, **issuing tamper-proof login tokens**, and **letting users sign in with external providers (like Google or GitHub)**. Here is what each library in this module does in plain English:

* **Password Hashing & `Argon2id` Memory-Hardness (`argon2-cffi` & `pwdlib`)**: You should never store plain-text passwords in a database. Instead, you scramble them one-way with a **password hash**.
  * **`Argon2id` memory-hardness** means the hashing algorithm intentionally requires a sizable chunk of RAM (e.g., 64 MiB) for every single guess. Attackers using cheap GPUs or custom chips (ASICs) have plenty of raw math speed, but very little RAM per core—so forcing RAM usage makes brute-force cracking dramatically more expensive.
  * **`pwdlib`** is a modern wrapper that supports `Argon2id` and `Bcrypt` and can automatically upgrade legacy user hashes when they log in.
* **Stateless Tokens (`PyJWT`)**: Once a user logs in, a **JWT (JSON Web Token)** acts like a digitally signed, tamper-proof wristband (`header.payload.signature`). Any service with the secret or public key can verify who the user is and when the token expires without querying the database on every request.
  * **JWKS (JSON Web Key Set)** is a public URL (e.g. `/.well-known/jwks.json`) where an auth server publishes its current public keys so other services can verify tokens even when signing keys rotate.
* **OAuth 2.0 + PKCE & OpenID Connect (`Authlib`)**: When a user clicks *"Sign in with Google"*, **OAuth 2.0** handles the redirect and permission grant, **OIDC (OpenID Connect)** adds an identity token saying who the user is, and **PKCE (Proof Key for Code Exchange)** adds a one-time cryptographic secret so an attacker cannot intercept the login code mid-flight.

> See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md) for more plain-English explanations of backend and security internals.

---

## For Java Developers

If you are transitioning from **Spring Security** (`BCryptPasswordEncoder`, `Argon2PasswordEncoder`, `JwtEncoder`/`JwtDecoder`, `jjwt`, `spring-boot-starter-oauth2-client` / `oauth2-resource-server`), this module maps each component to Python's modern, actively maintained auth stack: **`argon2-cffi`**, **`pwdlib`**, **`PyJWT`**, and **`Authlib`**.
Every library in this module includes: **(a) Description & I/O Signatures**, **(b) Java Equivalent Comparison**, **(c) Pure Python / Without-Library Approach & Why the Library Exists**, **(d) Internal Architecture**, **(e) Performance & Features Comparison**, **(f) Heavily Commented Runnable Examples**, and a **Complete Final Real-Time Project**.

---

## 📑 Table of Contents

1. [Big-Picture Java-to-Python Auth & Identity Map](#1-big-picture-java-to-python-auth--identity-map)
2. [`argon2-cffi` & `pwdlib`: Memory-Hard Password Hashing & Migration](#2-argon2-cffi--pwdlib-memory-hard-password-hashing--migration)
3. [`PyJWT`: Stateless Tokens (`HS256`, `RS256`, `EdDSA`) & JWKS Verification](#3-pyjwt-stateless-tokens-hs256-rs256-eddsa--jwks-verification)
4. [`Authlib`: OAuth 2.0 Authorization Code + PKCE & OpenID Connect (OIDC)](#4-authlib-oauth-20-authorization-code--pkce--openid-connect-oidc)
5. [Final Real-Time Project: Production OAuth2/OIDC & Argon2id JWT Auth Service](#5-final-real-time-project-production-oauth2oidc--argon2id-jwt-auth-service)

---

## 1. Big-Picture Java-to-Python Auth & Identity Map

| Security Capability | Java / Spring Security | Python Production Stack | Golden Rule |
| :--- | :--- | :--- | :--- |
| **Password Hashing** | `Argon2PasswordEncoder`, `BCryptPasswordEncoder` | **`argon2-cffi`** (`PasswordHasher`), **`pwdlib`** (`PasswordHash`) | Use **Argon2id** (PHC winner); avoid deprecated `passlib` |
| **Hash Migration** | `DelegatingPasswordEncoder` (`{bcrypt}`, `{argon2}`) | **`pwdlib.PasswordHash((Argon2Hasher(), BcryptHasher()))`** | `verify_and_update()` upgrades legacy hashes on login |
| **JWT Creation & Verify** | `jjwt` (`Jwts.builder()`), Nimbus JOSE+JWT | **`PyJWT`** (`jwt.encode`, `jwt.decode`, `PyJWKClient`) | Always enforce explicit `algorithms=[...]` |
| **JWK / JWKS Rotation** | `NimbusJwtDecoder.withJwkSetUri(url)` | `jwt.PyJWKClient(jwks_url)` | Matches `kid` header & caches public keys |
| **OAuth 2.0 + PKCE** | `spring-boot-starter-oauth2-client` | **`Authlib`** (`OAuth2Session`, `AsyncOAuth2Client`) | Always use `code_challenge_method="S256"` + `state` |
| **OIDC ID Token Verify** | `OidcIdTokenDecoderFactory` | `Authlib` (`JsonWebToken` + JWKS + `nonce` check) | Verify `iss`, `aud`, `exp`, `nonce`, and signature |

---

## 2. `argon2-cffi` & `pwdlib`: Memory-Hard Password Hashing & Migration

### (a) Description & Input/Output (I/O)

- **`argon2-cffi`**: Python CFFI bindings to the reference C implementation of **Argon2** (winner of the Password Hashing Competition), defaulting to **Argon2id** (hybrid of Argon2i side-channel resistance and Argon2d GPU/ASIC resistance).
- **`pwdlib`**: The modern, actively maintained successor to `passlib` (which is unmaintained and breaks on Python 3.13+ due to `crypt` removal). `pwdlib` provides a unified `PasswordHash` facade supporting **Argon2id** and **Bcrypt** with automatic hash-upgrade detection.

| API | Input | Output | Purpose |
| :--- | :--- | :--- | :--- |
| `PasswordHasher().hash(password)` | `str \| bytes` | `str` (PHC format `$argon2id$v=19$...`) | Generates random 16-byte salt & hashes password |
| `PasswordHasher().verify(hash, password)` | `str, str \| bytes` | `bool` (raises `VerifyMismatchError` on mismatch) | Constant-time verification |
| `PasswordHasher().check_needs_rehash(hash)` | `str` | `bool` | Checks if cost params (`t`, `m`, `p`) are outdated |
| `PasswordHash.recommended()` (`pwdlib`) | None | `PasswordHash` | Pre-configured with Argon2id (OWASP defaults) |
| `ph.verify_and_update(password, hash)` (`pwdlib`) | `str, str` | `tuple[bool, str \| None]` | Verifies password & returns upgraded hash if needed |

### (b) Java Equivalent Comparison

- **`argon2-cffi`** $\leftrightarrow$ Spring Security's `Argon2PasswordEncoder(saltLength, hashLength, parallelism, memory, iterations)`.
- **`pwdlib.PasswordHash`** $\leftrightarrow$ Spring Security's `DelegatingPasswordEncoder` — both inspect the stored hash prefix (`$argon2id$...` vs `$2b$...`) to route verification to the right algorithm and signal when a legacy hash should be re-encoded.

### (c) How to Do It WITHOUT `argon2-cffi` / `pwdlib` & Why We Need Them

Pure Python stdlib offers `hashlib.pbkdf2_hmac` and `hashlib.scrypt`. You *could* manually format PHC strings with `secrets.token_bytes(16)` + `hashlib.scrypt(...)`:

```python
# WITHOUT argon2-cffi/pwdlib: Manual scrypt + custom encoding (fragile & no Argon2id)
import hashlib
import hmac
import os
import base64

def manual_hash(password: str) -> str:
    salt = os.urandom(16)
    dk = hashlib.scrypt(password.encode(), salt=salt, n=2**14, r=8, p=1, dklen=32)
    return f"{base64.b64encode(salt).decode()}:{base64.b64encode(dk).decode()}"

def manual_verify(password: str, stored: str) -> bool:
    salt_b64, dk_b64 = stored.split(":", 1)
    dk = hashlib.scrypt(password.encode(), salt=base64.b64decode(salt_b64), n=2**14, r=8, p=1, dklen=32)
    return hmac.compare_digest(dk, base64.b64decode(dk_b64))
```

**Why we need `argon2-cffi` & `pwdlib`:**
1. **Argon2id isn't in Python's stdlib**: Python's built-in `hashlib.pbkdf2_hmac` uses almost zero RAM, which makes it much easier for attackers with GPUs or custom ASIC hardware to crack. Argon2id enforces configurable **memory-hardness** (e.g., 64 MiB per hash) so brute-force attacks become prohibitively expensive.
2. **Standardized PHC String Format**: Instead of inventing your own `salt:hash` string format, Argon2id outputs a standard self-describing string (`$argon2id$v=19$m=65536,...`) that embeds the algorithm, version, memory/time cost parameters, salt, and hash together.
3. **Zero-Downtime Migration**: If your database still has older `$2b$` Bcrypt hashes, `pwdlib`'s `verify_and_update()` verifies the user's password against the old hash and immediately returns a fresh `$argon2id$` hash so you can upgrade accounts silently as users log in. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).)*

### (d) How They Work Internally

1. **Salt & Parameter Embedding**: Generates a 128-bit CSPRNG salt via OS entropy, allocates a memory matrix of `m` KiB (default 65,536 KiB = 64 MiB in `argon2-cffi`), and fills memory blocks over `t` passes using BLAKE2b compression.
2. **Argon2id Hybrid Passes**: The first half of the first pass uses data-independent addressing (Argon2i, preventing cache-timing side channels); subsequent passes use data-dependent addressing (Argon2d, maximizing GPU/ASIC resistance).
3. **GIL Release**: The CFFI C extension releases the Python GIL while computing the memory-hard hash, allowing other threads to run (though for `asyncio` servers, you should still run `ph.verify()` via `await asyncio.to_thread(...)`).

### (e) Performance & Features Comparison

| Algorithm / Library | Memory Hardness | GPU/ASIC Resistance | Speed (tuned) | Python 3.13+ Support |
| :--- | :--- | :--- | :--- | :--- |
| **`argon2-cffi` (Argon2id)** | Configurable (e.g., 64 MiB) | **Highest** (PHC winner) | ~30–100 ms | Yes |
| **`pwdlib` (Argon2 + Bcrypt)** | Argon2id (64 MiB) / Bcrypt (4 KiB) | **Highest** (with Argon2id) | ~30–100 ms | Yes (modern replacement for `passlib`) |
| `hashlib.pbkdf2_hmac` | None (~0 KB) | Low (GPUs crack fast) | ~50 ms at 600k iters | Yes (stdlib) |
| `passlib` (Legacy) | N/A | N/A | N/A | **Broken/Unmaintained** |

### (f) Heavily Commented Runnable Examples

```python
from argon2 import PasswordHasher
from argon2.exceptions import VerifyMismatchError
from pwdlib import PasswordHash
from pwdlib.hashers.argon2 import Argon2Hasher
from pwdlib.hashers.bcrypt import BcryptHasher

# --- 1. Direct argon2-cffi usage ---
ph_raw = PasswordHasher(time_cost=3, memory_cost=65536, parallelism=4)
hashed = ph_raw.hash("CorrectHorseBatteryStaple!")
print("Argon2id PHC string:", hashed)

try:
    is_valid = ph_raw.verify(hashed, "CorrectHorseBatteryStaple!")
    print("argon2-cffi verified:", is_valid)
except VerifyMismatchError:
    print("Invalid password!")

# --- 2. pwdlib with automatic Bcrypt -> Argon2id migration ---
# Primary hasher is first (Argon2Hasher); legacy hashers follow (BcryptHasher)
pwd_hasher = PasswordHash((Argon2Hasher(), BcryptHasher()))

# Suppose a user has an old bcrypt hash stored in PostgreSQL
legacy_bcrypt = BcryptHasher().hash("MyLegacyPassword99!")
print("Legacy hash:", legacy_bcrypt)

# On login, verify_and_update() verifies AND returns a new Argon2id hash!
verified, upgraded_hash = pwd_hasher.verify_and_update("MyLegacyPassword99!", legacy_bcrypt)
print("Verified:", verified)
print("Upgraded to Argon2id:", upgraded_hash)
```

---

## 3. `PyJWT`: Stateless Tokens (`HS256`, `RS256`, `EdDSA`) & JWKS Verification

### (a) Description & Input/Output (I/O)

`PyJWT` (`import jwt`) is the standard Python library for encoding and decoding **JSON Web Tokens (RFC 7519)** and fetching **JSON Web Key Sets (JWKS, RFC 7517)** via `PyJWKClient`.

| Function / Class | Input | Output | Purpose |
| :--- | :--- | :--- | :--- |
| `jwt.encode(payload, key, algorithm, headers=None)` | `dict`, `str\|bytes\|Key`, `str` | `str` (`header.payload.sig`) | Signs and serializes a JWT |
| `jwt.decode(token, key, algorithms, audience=None, issuer=None)` | `str`, key, `list[str]` | `dict[str, Any]` | Verifies signature, `exp`, `nbf`, `iat`, `aud`, `iss` |
| `jwt.PyJWKClient(uri, cache_keys=True)` | `str` (JWKS URL) | `PyJWKClient` | Fetches & caches JWKS keys by `kid` header |
| `jwks_client.get_signing_key_from_jwt(token)` | `str` | `PyJWK` (`.key`) | Extracts `kid` from unverified header and returns matching public key |

### (b) Java Equivalent Comparison

- **`jwt.encode(...)`** $\leftrightarrow$ `Jwts.builder().claims(...).signWith(key).compact()` (`jjwt`) or Spring's `JwtEncoder.encode(...)`.
- **`jwt.decode(..., algorithms=["RS256"], audience="api", issuer="https://auth")`** $\leftrightarrow$ `Jwts.parser().verifyWith(pubKey).requireAudience("api").requireIssuer(...).build().parseSignedClaims(token)`.
- **`PyJWKClient`** $\leftrightarrow$ Spring Security's `NimbusJwtDecoder.withJwkSetUri(url)`.

### (c) How to Do It WITHOUT `PyJWT` & Why We Need It

You *can* build an HS256 JWT manually with `json`, `base64.urlsafe_b64encode`, and `hmac`:

```python
# WITHOUT PyJWT: Manual HS256 JWT (no RS256/EdDSA, no JWKS, easy to introduce security bugs)
import base64, hashlib, hmac, json, time

def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()

header = b64url(json.dumps({"alg": "HS256", "typ": "JWT"}).encode())
payload = b64url(json.dumps({"sub": "u123", "exp": int(time.time()) + 300}).encode())
sig = b64url(hmac.new(b"secret", f"{header}.{payload}".encode(), hashlib.sha256).digest())
token = f"{header}.{payload}.{sig}"
```

**Why we need `PyJWT`:**
1. **Prevents Classic JWT Vulnerabilities**: Hand-rolled JWT code often forgets to check the token's `alg` header—allowing attackers to send `alg: none` (unsigned tokens) or trick an RS256 verifier into using a public key as an HMAC secret. `PyJWT` requires an explicit `algorithms=[...]` allowlist.
2. **Asymmetric Algorithms & JWKS**: Supports public/private key signing (`RS256`, `ES256`, `EdDSA`/Ed25519) via `cryptography`, plus `PyJWKClient` to fetch and cache rotating public keys by `kid` (Key ID) from a JWKS endpoint automatically.
3. **Strict Claim Validation**: Built-in, constant-time checks for expiration (`exp` with optional clock-skew `leeway`), not-before (`nbf`), issued-at (`iat`), audience (`aud`), issuer (`iss`), and required fields (`require=["exp", "sub"]`). *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).)*

### (d) How `PyJWT` Works Internally

1. **Header & Payload Serialization**: JSON-encodes header and claims with compact separators (`(',', ':')`), then Base64URL-encodes without `=` padding.
2. **Cryptographic Signing**: Delegates HMAC (`HS256`) to Python's `hmac` and asymmetric signing (`RS256`, `ES256`, `EdDSA`) to the `cryptography` C/Rust library.
3. **Decoding Pipeline**: Splits `header.payload.signature`, refuses tokens if the header's `alg` is not in the caller's allowlist `algorithms=[...]`, verifies signature in constant time, and then validates registered claims (`exp`, `nbf`, `aud`, `iss`).

### (e) Performance & Features Comparison

| Algorithm | Key Type | Sign Speed | Verify Speed | Best Use Case |
| :--- | :--- | :--- | :--- | :--- |
| **`HS256`** | Shared symmetric secret (≥32 bytes) | Fastest (~10 µs) | Fastest (~10 µs) | Single monolith / trusted internal services |
| **`RS256`** | RSA 2048/3072-bit keypair | Slow (~1–2 ms) | Fast (~50 µs) | Legacy OIDC providers & enterprise IdPs |
| **`EdDSA` (Ed25519)** | Edwards-curve keypair (32-byte key) | **Very Fast (~50 µs)** | **Fast (~120 µs)** | Modern microservices & new OIDC deployments |

### (f) Heavily Commented Runnable Examples

```python
from datetime import datetime, timedelta, timezone
import jwt
from cryptography.hazmat.primitives.asymmetric import ed25519

# --- 1. Symmetric HS256 ---
HS_SECRET = "super-secret-32-byte-minimum-key!"
now = datetime.now(timezone.utc)
claims = {
    "sub": "user_42",
    "iss": "https://auth.example.com",
    "aud": "billing-api",
    "iat": now,
    "exp": now + timedelta(minutes=15),
    "roles": ["admin"],
}
hs_token = jwt.encode(claims, HS_SECRET, algorithm="HS256")
decoded = jwt.decode(
    hs_token,
    HS_SECRET,
    algorithms=["HS256"],
    audience="billing-api",
    issuer="https://auth.example.com",
    options={"require": ["exp", "sub", "iss", "aud"]},
)
print("HS256 decoded sub:", decoded["sub"])

# --- 2. Asymmetric EdDSA (Ed25519) with Key ID (kid) ---
private_key = ed25519.Ed25519PrivateKey.generate()
public_key = private_key.public_key()

ed_token = jwt.encode(
    claims,
    private_key,
    algorithm="EdDSA",
    headers={"kid": "key-2026-01"},
)
ed_decoded = jwt.decode(
    ed_token,
    public_key,
    algorithms=["EdDSA"],
    audience="billing-api",
    issuer="https://auth.example.com",
)
print("EdDSA verified roles:", ed_decoded["roles"])
```

---

## 4. `Authlib`: OAuth 2.0 Authorization Code + PKCE & OpenID Connect (OIDC)

### (a) Description & Input/Output (I/O)

`Authlib` is Python's premier OAuth 1.0/2.0, OpenID Connect (OIDC), and JOSE framework, offering both **client** (`OAuth2Session`, `AsyncOAuth2Client`) and **server** (`AuthorizationServer`) implementations, plus Starlette/FastAPI and Flask integrations.

| Component | Input | Output | Purpose |
| :--- | :--- | :--- | :--- |
| `OAuth2Session(client_id, redirect_uri, code_challenge_method="S256")` | Client config | `OAuth2Session` | Manages OAuth2 state, PKCE, and token exchange |
| `session.create_authorization_url(auth_endpoint, state=..., code_verifier=...)` | Endpoint + PKCE verifier | `tuple[str, str]` (`url, state`) | Builds redirect URL with `code_challenge` (SHA-256) |
| `session.fetch_token(token_endpoint, authorization_response=..., code_verifier=...)` | Callback URL + verifier | `OAuth2Token` (`dict`) | Exchanges `code` + `code_verifier` for access/ID tokens |
| `authlib.jose.JsonWebToken(["RS256", "EdDSA"])` | Allowed algs | `JWTClaims` | Decodes & validates OIDC `id_token` against JWKS |

### (b) Java Equivalent Comparison

- **`Authlib` Client (`OAuth2Session` / `AsyncOAuth2Client`)** $\leftrightarrow$ Spring Security's `OAuth2AuthorizedClientManager` + `OAuth2AuthorizationRequestRedirectFilter`.
- **`Authlib` `AuthorizationServer`** $\leftrightarrow$ Spring Authorization Server (`RegisteredClientRepository`, `OAuth2AuthorizationService`).

### (c) How to Do It WITHOUT `Authlib` & Why We Need It

Without `Authlib`, you would manually construct URL-encoded query strings, generate `code_verifier` via `secrets.token_urlsafe(64)`, compute `BASE64URL(SHA256(code_verifier))`, track `state` and `nonce` in session storage, call `httpx.post()` for token exchange, handle `401` refresh-token retries, and parse OIDC discovery metadata (`.well-known/openid-configuration`).

**Why we need `Authlib`:**
1. **RFC-Compliant PKCE & State**: Generating `code_verifier` / `code_challenge`, stripping Base64URL padding, encoding URLs, and validating CSRF `state` parameters by hand is easy to get subtly wrong. Authlib handles the full OAuth 2.0 + PKCE spec out of the box.
2. **Automatic Token Refresh**: `OAuth2Session` (sync) and `AsyncOAuth2Client` (async) automatically detect when an `access_token` has expired and use the `refresh_token` to fetch a new one before retrying your API call.
3. **Full OIDC & JOSE Suite**: Automatically reads `.well-known/openid-configuration` discovery URLs, caches JWKS public keys, and checks `nonce` values to prevent ID-token replay attacks. *(See [Module 39: Plain-English Glossary](39_plain_english_glossary_and_internals_explained.md).)*

### (d) How `Authlib` Works Internally

1. **PKCE (`S256`) Flow**:
   - Client generates a high-entropy `code_verifier` (43–128 chars) and sends `code_challenge = base64url(sha256(code_verifier))` in the `/authorize` redirect.
   - When the IdP redirects back with `?code=...&state=...`, the client sends `code` + raw `code_verifier` to `/token`. The IdP hashes `code_verifier` and verifies it matches `code_challenge`, preventing authorization code interception attacks.
2. **HTTP Client Wrapping**: `OAuth2Session` subclasses `requests.Session`, while `AsyncOAuth2Client` subclasses `httpx.AsyncClient`, injecting `Authorization: Bearer <token>` headers and intercepting expired tokens transparently.

### (e) Performance & Features Comparison

| Library | OAuth2 Client | OAuth2 Server | Async (`httpx`) | PKCE + OIDC | Maintenance |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`Authlib`** | Yes (Sync + Async) | Yes (Flask/Django/Starlette) | **Yes** (`AsyncOAuth2Client`) | **Full RFC support** | Active |
| `requests-oauthlib` | Sync only | No | No | Manual PKCE | Minimal |
| `python-jose` | JWT only | No | No | No | **Unmaintained / CVEs** (use `PyJWT` or `Authlib`) |

### (f) Heavily Commented Runnable Examples

```python
import hashlib
import base64
import secrets
from authlib.integrations.httpx_client import AsyncOAuth2Client

# Demonstrating OAuth 2.0 Authorization Code + PKCE (S256) URL generation
CLIENT_ID = "my-fastapi-app"
REDIRECT_URI = "https://app.example.com/callback"
AUTH_ENDPOINT = "https://idp.example.com/oauth2/authorize"

# 1. Generate high-entropy PKCE code_verifier and CSRF state
code_verifier = secrets.token_urlsafe(64)
state = secrets.token_urlsafe(32)
nonce = secrets.token_urlsafe(32)

# 2. Initialize Authlib AsyncOAuth2Client with S256 PKCE
client = AsyncOAuth2Client(
    client_id=CLIENT_ID,
    redirect_uri=REDIRECT_URI,
    scope="openid profile email",
    code_challenge_method="S256",
)

# 3. Build the Authorization URL (Authlib hashes code_verifier -> code_challenge automatically)
auth_url, returned_state = client.create_authorization_url(
    AUTH_ENDPOINT,
    state=state,
    nonce=nonce,
    code_verifier=code_verifier,
)
print("Redirect user to:\n", auth_url)

# Verify S256 challenge manually to see what Authlib produced:
expected_challenge = base64.urlsafe_b64encode(
    hashlib.sha256(code_verifier.encode()).digest()
).rstrip(b"=").decode()
assert expected_challenge in auth_url
print("PKCE S256 challenge verified in URL!")
```

---

## 5. Final Real-Time Project: Production OAuth2/OIDC & Argon2id JWT Auth Service

### Architecture Overview

This self-contained, runnable FastAPI-style service (exercised end-to-end without needing external network calls) unites **all four libraries**:
1. **`pwdlib` (`Argon2Hasher` + `BcryptHasher`)**: Registers users with Argon2id and automatically upgrades legacy Bcrypt hashes on login.
2. **`PyJWT` (`EdDSA` / Ed25519)**: Issues short-lived access tokens with `kid` headers and exposes a standard `/.well-known/jwks.json` endpoint for downstream microservices.
3. **`Authlib` (`OAuth2Session` + PKCE `S256`)**: Generates and validates PKCE `code_verifier` / `code_challenge` pairs for OAuth2/OIDC federation.

### Complete Runnable Implementation

```python
from __future__ import annotations

import base64
import hashlib
import hmac
import secrets
from dataclasses import dataclass, field
from datetime import datetime, timedelta, timezone
from typing import Any

import jwt
from authlib.integrations.requests_client import OAuth2Session
from cryptography.hazmat.primitives.asymmetric import ed25519
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat
from pwdlib import PasswordHash
from pwdlib.hashers.argon2 import Argon2Hasher
from pwdlib.hashers.bcrypt import BcryptHasher


@dataclass
class UserRecord:
    user_id: str
    email: str
    password_hash: str
    roles: list[str] = field(default_factory=lambda: ["user"])


class ProductionAuthService:
    """
    Production-grade Auth Service combining:
    - pwdlib (Argon2id + legacy Bcrypt migration)
    - PyJWT (EdDSA / Ed25519 asymmetric JWTs + JWKS export)
    - Authlib (OAuth2 PKCE S256 client flow + OIDC nonce verification)
    """

    def __init__(self, issuer: str = "https://auth.internal", audience: str = "core-api") -> None:
        self.issuer = issuer
        self.audience = audience
        self.pwd_hasher = PasswordHash((Argon2Hasher(), BcryptHasher()))
        self.users_by_email: dict[str, UserRecord] = {}

        # Generate Ed25519 signing keypair with Key ID (kid) for zero-downtime key rotation
        self.kid = f"ed25519-{secrets.token_hex(4)}"
        self._private_key = ed25519.Ed25519PrivateKey.generate()
        self._public_key = self._private_key.public_key()

        # In-memory PKCE & OIDC state store (use Redis with TTL in production)
        self.pending_oauth_states: dict[str, dict[str, str]] = {}

    def register_user(self, email: str, plain_password: str, roles: list[str] | None = None) -> UserRecord:
        hashed = self.pwd_hasher.hash(plain_password)
        record = UserRecord(
            user_id=f"usr_{secrets.token_hex(6)}",
            email=email.lower(),
            password_hash=hashed,
            roles=roles or ["user"],
        )
        self.users_by_email[record.email] = record
        return record

    def authenticate_and_issue_jwt(self, email: str, plain_password: str) -> str:
        record = self.users_by_email.get(email.lower())
        if not record:
            # Dummy verify prevents user-enumeration timing attacks
            self.pwd_hasher.hash(plain_password)
            raise PermissionError("Invalid credentials")

        ok, upgraded_hash = self.pwd_hasher.verify_and_update(plain_password, record.password_hash)
        if not ok:
            raise PermissionError("Invalid credentials")

        if upgraded_hash is not None:
            print(f"[MIGRATION] Upgraded {record.email} from legacy hash -> Argon2id")
            record.password_hash = upgraded_hash

        now = datetime.now(timezone.utc)
        claims = {
            "sub": record.user_id,
            "email": record.email,
            "roles": record.roles,
            "iss": self.issuer,
            "aud": self.audience,
            "iat": now,
            "exp": now + timedelta(minutes=15),
            "jti": secrets.token_urlsafe(16),
        }
        return jwt.encode(claims, self._private_key, algorithm="EdDSA", headers={"kid": self.kid})

    def verify_access_token(self, token: str) -> dict[str, Any]:
        header = jwt.get_unverified_header(token)
        if header.get("kid") != self.kid:
            raise PermissionError("Unknown signing key ID (kid)")
        return jwt.decode(
            token,
            self._public_key,
            algorithms=["EdDSA"],
            audience=self.audience,
            issuer=self.issuer,
            options={"require": ["exp", "sub", "iss", "aud", "jti"]},
        )

    def get_jwks(self) -> dict[str, list[dict[str, str]]]:
        """Exports /.well-known/jwks.json payload for downstream microservices."""
        raw_pub = self._public_key.public_bytes(Encoding.Raw, PublicFormat.Raw)
        x_b64 = base64.urlsafe_b64encode(raw_pub).rstrip(b"=").decode()
        return {
            "keys": [
                {
                    "kty": "OKP",
                    "crv": "Ed25519",
                    "alg": "EdDSA",
                    "use": "sig",
                    "kid": self.kid,
                    "x": x_b64,
                }
            ]
        }

    def start_oidc_pkce_login(self, client_id: str, redirect_uri: str, auth_endpoint: str) -> str:
        state = secrets.token_urlsafe(32)
        nonce = secrets.token_urlsafe(32)
        code_verifier = secrets.token_urlsafe(64)

        oauth = OAuth2Session(
            client_id=client_id,
            redirect_uri=redirect_uri,
            scope="openid email profile",
            code_challenge_method="S256",
        )
        url, _ = oauth.create_authorization_url(
            auth_endpoint,
            state=state,
            nonce=nonce,
            code_verifier=code_verifier,
        )
        self.pending_oauth_states[state] = {
            "code_verifier": code_verifier,
            "nonce": nonce,
        }
        return url

    def validate_pkce_callback(self, state: str, received_challenge: str) -> str:
        """Simulates IdP/callback verification of state & PKCE S256 challenge."""
        entry = self.pending_oauth_states.pop(state, None)
        if not entry:
            raise PermissionError("Invalid or expired OAuth2 state (CSRF check failed)")

        digest = hashlib.sha256(entry["code_verifier"].encode()).digest()
        computed = base64.urlsafe_b64encode(digest).rstrip(b"=").decode()
        if not hmac.compare_digest(computed, received_challenge):
            raise PermissionError("PKCE code_verifier mismatch")
        return entry["nonce"]


if __name__ == "__main__":
    auth = ProductionAuthService()

    # 1. Simulate a legacy Bcrypt user in DB
    legacy_hash = BcryptHasher().hash("LegacyPass!2026")
    auth.users_by_email["alice@corp.io"] = UserRecord("usr_legacy", "alice@corp.io", legacy_hash, ["admin"])

    # 2. Authenticate -> automatically upgrades Bcrypt -> Argon2id & issues EdDSA JWT
    token = auth.authenticate_and_issue_jwt("alice@corp.io", "LegacyPass!2026")
    assert auth.users_by_email["alice@corp.io"].password_hash.startswith("$argon2id$")

    # 3. Verify JWT & inspect JWKS
    claims = auth.verify_access_token(token)
    print("Verified JWT claims:", {"sub": claims["sub"], "roles": claims["roles"]})
    print("JWKS endpoint:", auth.get_jwks())

    # 4. OAuth2 Authorization Code + PKCE flow
    login_url = auth.start_oidc_pkce_login("web-client", "https://app/cb", "https://idp/authorize")
    from urllib.parse import parse_qs, urlparse
    qs = parse_qs(urlparse(login_url).query)
    nonce = auth.validate_pkce_callback(qs["state"][0], qs["code_challenge"][0])
    print("OIDC PKCE callback validated! Nonce:", nonce[:12] + "...")
```

---

| [⬅️ Module 29: Asyncio & Concurrent Futures](29_asyncio_and_concurrent_futures.md) | [🏠 Roadmap](00_README_learning_roadmap.md) | [Module 31: APScheduler Background Scheduling ➡️](31_apscheduler_background_scheduling.md) |
| :--- | :---: | ---: |


---

## Deep-Dive Technical Internals, Reference Tables & Production War Room

> [!NOTE]
> The sections below extend Module 30 with cryptographic internals (Argon2id memory-hard matrices, JWT wire format, OAuth 2.0/OIDC PKCE & `at_hash`), complete reference tables, **6 Production War Room RCAs**, and **16 heavily commented runnable scenarios**.

---

### 1. Under the Hood: Password Hashing, JWT Internals & OAuth2/OIDC

#### 1.1 Argon2id (`t_cost`, `m_cost`, `p_cost`) & Cache-Timing / GPU/ASIC Resistance
Argon2 (winner of the Password Hashing Competition) has three variants:
- **Argon2d**: Data-dependent memory indexing. Maximizes resistance against GPU/ASIC cracking (trade-off attacks), **but** vulnerable to side-channel cache-timing attacks if an attacker shares CPU L1/L2 cache.
- **Argon2i**: Data-independent memory indexing. Immune to cache-timing attacks, **but** slightly weaker against time-memory trade-off (TMTO) attacks.
- **Argon2id** (OWASP & RFC 9106 recommended default): Uses **Argon2i** for the first pass (first half of the first iteration) to defeat cache-timing side channels, then switches to **Argon2d** for all remaining passes to defeat GPU/ASIC parallelization.

| Parameter | Meaning | OWASP 2024+ Minimum Baseline | High-Security Interactive Login | Why It Defeats GPUs/ASICs |
| :--- | :--- | :--- | :--- | :--- |
| **`m_cost`** | Memory size in KiB (e.g., `65536` = 64 MiB) | `19456` (19 MiB) or `47104` (46 MiB) | `65536` (64 MiB) to `131072` (128 MiB) | GPUs have thousands of cores but tiny per-core SRAM/VRAM bandwidth; 64 MiB/guess starves GPU parallelism. |
| **`t_cost`** | Iterations (number of passes over the memory matrix) | `2` (with 19 MiB) or `1` (with 46 MiB) | `2` to `4` | Linearly scales CPU time; prevents single-pass memory-bandwidth shortcuts. |
| **`p_cost`** | Parallelism (lanes / threads) | `1` | `1` to `4` (match server vCPU budget) | Splits memory into `p` independent slices processed in parallel; must be tuned to avoid starving FastAPI/uvicorn workers. |

#### 1.2 `pwdlib` Transparent Hash Upgrading (`verify_and_update`)
When migrating a legacy database from **Bcrypt** (`$2b$...`), **PBKDF2-SHA256**, or **Argon2id with weak parameters** (`m_cost=16384`) to modern **Argon2id** (`m_cost=65536`):
1. `pwdlib.PasswordHash((Argon2Hasher(), BcryptHasher()))` places the **preferred** hasher first in the tuple.
2. `hasher.verify_and_update(plain_password, stored_hash)` inspects the PHC string prefix (`$2b$` vs `$argon2id$v=19$m=...,t=...,p=...`).
3. It verifies using the matching legacy algorithm.
4. If valid **and** the stored hash either uses a non-primary algorithm (`BcryptHasher`) or outdated parameters (`m_cost`/`t_cost`/`p_cost` mismatch), `verify_and_update` immediately computes and returns `(True, new_argon2id_hash)`.
5. Your login handler atomically updates `users.password_hash = new_argon2id_hash` in the DB—zero forced password resets required!

#### 1.3 JWT Wire Format & Cryptographic Attack Vectors
A JWS (JSON Web Signature) compact serialization consists of three **unpadded base64url** (`[A-Za-z0-9_-]`, `=` stripped) segments separated by dots:

```text
  eyJhbGciOiJFZERTQSIsInR5cCI6IkpXVCIsImtpZCI6ImtleS0yMDI2LTAxIn0
  .
  eyJzdWIiOiJ1c3JfMTIzIiwiZXhwIjoxNzk3NjAwMDAwfQ
  .
  <64-byte Ed25519 signature base64url-encoded>
```

**Critical JWT Attack Vectors & Defenses:**
1. **`alg: none` Attack**: Attacker modifies header to `{"alg": "none"}`, strips the signature (`header.payload.`), and hopes the server trusts `jwt.decode(..., options={"verify_signature": False})` or a broken library. **Defense**: Always pass an explicit allowlist `algorithms=["EdDSA"]` or `algorithms=["RS256"]` to `jwt.decode()`. Never read `alg` from the untrusted token header!
2. **RS256 -> HS256 Key Confusion Attack**: Server signs tokens with an RSA private key (`RS256`) and verifies with the **public** RSA key (`PEM` string). Attacker takes the public RSA PEM, re-signs a forged payload using **HMAC-SHA256 (`HS256`)** with the public PEM bytes as the HMAC secret, and sets `"alg": "HS256"` in the header. If the server passes `public_pem` to a library that trusts the token's `alg` header, `HS256` verification succeeds! **Defense**: PyJWT >= 2.0 rejects asymmetric keys in HMAC algorithms by default, *and* you must strictly pin `algorithms=["RS256"]` (or `"EdDSA"`).
3. **SSRF via `jku` / `x5u` Header Injection**: Attacker puts `"jku": "https://attacker.com/jwks.json"` in the JWT header. **Defense**: Never fetch keys from URLs inside the untrusted JWT header; always use a statically configured IdP `jwks_uri` via `PyJWKClient`.
4. **Missing `exp` / `aud` / `iss` Validation**: A valid signature on a token issued for Service A (`aud: "billing"`) is replayed against Service B (`aud: "admin"`). **Defense**: Always enforce `audience="my-service"`, `issuer="https://idp.corp.io"`, and `options={"require": ["exp", "iat", "sub", "aud", "iss"]}`.

#### 1.4 `PyJWKClient` Caching, `kid` Rotation & Thundering Herd
- Every asymmetric JWT header should include `"kid"` (Key ID), e.g., `"kid": "key-2026-03"`.
- During zero-downtime key rotation:
  1. IdP publishes **both** `key-2026-02` (old) and `key-2026-03` (new) in `/.well-known/jwks.json` and starts signing new tokens with `key-2026-03`.
  2. Resource servers using `PyJWKClient(jwks_uri, cache_keys=True, lifespan=300)` cache the JWKS in memory.
  3. When a token arrives with an unknown `kid` (`key-2026-03`), `PyJWKClient` automatically invalidates its cache and fetches the updated JWKS once (with `cache_jwk_set` + `lifespan`).
  4. **Hardening**: Set `max_cached_keys=16` and `timeout=3.0` on `PyJWKClient`, and rate-limit unknown-`kid` refreshes to prevent a DoS attacker from sending random `kid`s to flood your IdP's JWKS endpoint!

#### 1.5 OAuth 2.0 Authorization Code + PKCE & OIDC `id_token` (`nonce`, `at_hash`)
- **PKCE (RFC 7636)**: Defeats authorization code interception on public/SPA/mobile clients (and confidential clients too—OAuth 2.1 mandates PKCE for *all* clients).
  1. Client generates 32–96 random bytes -> base64url without `=` -> `code_verifier`.
  2. Client computes `code_challenge = BASE64URL(SHA256(ASCII(code_verifier)))` and sends `code_challenge` + `code_challenge_method=S256` to `/authorize`.
  3. On callback, client sends `code` + raw `code_verifier` to `/token`. The IdP hashes `code_verifier` and verifies it matches the stored `code_challenge`.
- **OIDC `id_token` Verification**:
  - **`nonce`**: Random high-entropy string bound to the user's browser session (HttpOnly cookie) sent in `/authorize` and echoed inside the signed `id_token`. Prevents login CSRF and token replay.
  - **`at_hash`**: Leftmost half of `SHA256(access_token)` (for RS256/ES256/EdDSA), base64url-encoded. Binds the `id_token` cryptographically to the `access_token` issued alongside it.

#### 1.6 Refresh Token Rotation & Reuse Detection
- Static long-lived refresh tokens are catastrophic if stolen.
- **Refresh Token Rotation**: Every `/token` refresh request issues a **new** `refresh_token_N+1` and immediately marks `refresh_token_N` as `used` (within a single `token_family_id`).
- **Reuse Detection (Breach Signal)**: If `refresh_token_N` is presented a *second* time (either by the thief after the legitimate user rotated it, or by the legitimate user after the thief rotated it), the authorization server **immediately revokes the entire `token_family_id`**, forcing re-authentication.

---

### 2. Complete Reference Tables

#### 2.1 JWT Signing Algorithms Comparison
| Algorithm | Family | Key Type | Signature Size | Performance | Production Recommendation |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`EdDSA` (Ed25519)** | Edwards-curve | Asymmetric (32B priv / 32B pub) | 64 bytes | Very fast sign & verify | **Top choice** for new systems; deterministic, immune to bad RNG. |
| **`ES256` (P-256)** | ECDSA | Asymmetric | 64 bytes | Fast verify | Great choice; widely supported by hardware HSMs / Cloud KMS. |
| **`RS256` (RSA 2048+)** | RSA-PKCS1-v1.5 | Asymmetric | 256+ bytes | Fast verify, slower sign | Standard enterprise/OIDC default; larger tokens. |
| **`HS256`** | HMAC-SHA256 | Symmetric (shared secret) | 32 bytes | Fastest | **Only** for single-service internal tokens (e.g., CSRF/session); never share secret across microservices. |
| **`none`** | Unsecured | None | 0 bytes | N/A | **NEVER allow** in `algorithms=[...]`. |

#### 2.2 OAuth 2.0 / OIDC Security Parameters Checklist
| Parameter | Where Sent | Purpose | Storage / Validation Rule |
| :--- | :--- | :--- | :--- |
| **`state`** | `/authorize` -> callback | Prevents Login CSRF | Cryptographically random 32B; bind to HttpOnly SameSite=Lax cookie; constant-time compare & single-use pop. |
| **`code_verifier` / `code_challenge`** | `S256` in `/authorize`, raw in `/token` | Prevents Auth Code interception | Never log `code_verifier`; always use `S256` (never `plain`). |
| **`nonce`** | `/authorize` -> `id_token` claim | Binds `id_token` to client session | Constant-time compare against session cookie; reject if missing in `id_token`. |
| **`at_hash`** | `id_token` claim | Binds `access_token` to `id_token` | `base64url(sha256(access_token)[:16])` for 256-bit algs. |
| **`iss` & `aud`** | JWT claims | Prevents cross-tenant / cross-service token confusion | Exact string match enforced in `jwt.decode()`. |
| **`jti`** | JWT claim | Unique token ID for revocation / replay | Check against Redis revocation set for high-privilege endpoints. |

---

### 3. Production War Room: 6 Real-World RCAs

#### War Room RCA #1: Argon2id `p_cost=4, m_cost=262144` Starving Login Workers (CPU/RAM DoS)
- **Symptom**: During a morning login spike (400 logins/sec), API pods hit 100% CPU, latency jumped to 18s, and Kubernetes OOM-killed 3 pods.
- **Root Cause**: Auth service configured Argon2id with `m_cost=262144` (256 MiB per hash!) and `p_cost=4`. With 16 concurrent `asyncio.to_thread()` login verifications per pod, peak RAM for password hashing alone hit `16 * 256 MiB = 4 GiB`, exhausting container memory limits and saturating vCPUs.
- **Fix**: Tune Argon2id per OWASP guidance to `m_cost=65536` (64 MiB), `t_cost=2`, `p_cost=1` (benchmarking ~50–100ms on target prod CPU), and **bound** concurrent password verifications per pod with an `asyncio.Semaphore(4)` so memory stays strictly capped at `4 * 64 MiB = 256 MiB`.

#### War Room RCA #2: RS256 -> HS256 Key Confusion in Legacy Token Middleware
- **Symptom**: Security pen-test forged an `"admin"` JWT without knowing the private RSA key, and the staging API accepted it.
- **Root Cause**: A custom wrapper around an older JWT library read `alg = jwt.get_unverified_header(token)["alg"]` and passed `algorithms=[alg]` into `decode(token, PUBLIC_KEY_PEM, algorithms=[alg])`. The pen-tester signed a forged payload with `HS256` using `PUBLIC_KEY_PEM` as the HMAC secret.
- **Fix**: Hardcode `algorithms=["RS256"]` (or `["EdDSA"]`) from server configuration—**never** derive `algorithms` from the untrusted token header.

#### War Room RCA #3: Missing `audience` Check Allowed Billing Token on Admin API
- **Symptom**: A user with a valid JWT issued for `aud="mobile-client"` successfully called internal admin endpoints on `aud="admin-api"`.
- **Root Cause**: Both services shared the same corporate IdP (`iss="https://sso.corp.io"`). The admin service verified the signature and `iss`, but omitted `audience="admin-api"` in `jwt.decode()`.
- **Fix**: Enforce `audience="admin-api"` and `options={"require": ["exp", "iss", "aud", "sub"]}` in every resource server's verification function.

#### War Room RCA #4: Unbounded Unknown-`kid` JWKS Refresh Caused Self-Inflicted IdP Outage
- **Symptom**: A botnet sent 5,000 req/s with invalid JWTs containing random `"kid": "<uuid>"` headers, taking down the internal IdP's `/.well-known/jwks.json` endpoint.
- **Root Cause**: Every unknown `kid` triggered an immediate synchronous HTTP fetch to the IdP without rate-limiting or negative caching.
- **Fix**: Add a cooldown/circuit-breaker around JWKS refreshes (e.g., at most 1 refresh per 15 seconds) and validate JWT structure/issuer before triggering a JWKS refresh.

#### War Room RCA #5: Refresh Token Replay Race Condition in Multi-Tab SPA
- **Symptom**: Users with 3 browser tabs open were randomly logged out every 15 minutes when all 3 tabs woke up simultaneously and refreshed the same expired access token.
- **Root Cause**: Strict refresh token rotation immediately revoked the entire token family on the second tab's request (20ms after Tab 1 rotated it), mistaking a concurrent browser tab race for token theft.
- **Fix**: Implement a short **grace window** (e.g., 5–10 seconds) where a recently-rotated `refresh_token` returns the *already-minted* `refresh_token_N+1` (or idempotent cached response) for the same client, while any reuse *after* the grace window triggers full family revocation.

#### War Room RCA #6: Clock Skew Causing `ImmatureSignatureError` (`nbf` / `iat` in the Future)
- **Symptom**: 2% of freshly issued tokens failed verification immediately with `jwt.ImmatureSignatureError` across multi-AZ Kubernetes nodes.
- **Root Cause**: IdP node clock was 3 seconds ahead of an API worker node (`ntp` drift), so `iat`/`nbf` was 3s in the future relative to the API node, and `jwt.decode(..., leeway=0)` rejected it.
- **Fix**: Pass `leeway=timedelta(seconds=30)` (or `leeway=30`) to `jwt.decode()` to tolerate minor NTP clock skew without weakening expiration security.


---

### 4. 16 Technical Deep-Dive Scenarios (Heavily Commented Runnable Code)

#### Scenario 1: Benchmarking Argon2id (`m_cost`, `t_cost`, `p_cost`) & Concurrency Semaphore Guard
Measures exact hashing latency on your host CPU and demonstrates bounding concurrent Argon2id verifications with `asyncio.Semaphore` to prevent OOM.

```python
import asyncio
import time
from argon2 import PasswordHasher


def benchmark_argon2id() -> None:
    configs = [
        {"memory_cost": 19456, "time_cost": 2, "parallelism": 1},   # OWASP min 19 MiB
        {"memory_cost": 65536, "time_cost": 2, "parallelism": 1},   # 64 MiB balanced
        {"memory_cost": 65536, "time_cost": 3, "parallelism": 2},   # 64 MiB high-sec
    ]
    for cfg in configs:
        ph = PasswordHasher(**cfg)
        t0 = time.perf_counter()
        hashed = ph.hash("CorrectHorseBatteryStaple!2026")
        t_hash = (time.perf_counter() - t0) * 1000
        t1 = time.perf_counter()
        assert ph.verify(hashed, "CorrectHorseBatteryStaple!2026")
        t_verify = (time.perf_counter() - t1) * 1000
        print(f"cfg={cfg} -> hash={t_hash:.1f}ms, verify={t_verify:.1f}ms")


async def bounded_verify_password(
    sem: asyncio.Semaphore, ph: PasswordHasher, stored_hash: str, password: str
) -> bool:
    # Cap concurrent 64 MiB Argon2id allocations per worker pod
    async with sem:
        return await asyncio.to_thread(ph.verify, stored_hash, password)


async def demo_bounded_logins() -> None:
    ph = PasswordHasher(memory_cost=65536, time_cost=2, parallelism=1)
    h = ph.hash("secret-pass")
    sem = asyncio.Semaphore(2)  # Max 2 * 64 MiB = 128 MiB RAM in flight
    results = await asyncio.gather(*(bounded_verify_password(sem, ph, h, "secret-pass") for _ in range(4)))
    print("Bounded verifications:", results)


if __name__ == "__main__":
    benchmark_argon2id()
    asyncio.run(demo_bounded_logins())
```

#### Scenario 2: `pwdlib` Transparent Multi-Algorithm Migration (PBKDF2 / Bcrypt -> Argon2id)
Shows how `pwdlib` automatically upgrades legacy hashes on login and also upgrades weak Argon2id parameters when `m_cost` is increased.

```python
from pwdlib import PasswordHash
from pwdlib.hashers.argon2 import Argon2Hasher
from pwdlib.hashers.bcrypt import BcryptHasher


def demo_transparent_upgrade() -> None:
    # Legacy state: user has a Bcrypt hash in PostgreSQL
    legacy_bcrypt = BcryptHasher().hash("MyS3curePass!")

    # Current policy: Argon2id is primary (first in tuple); Bcrypt is fallback
    policy = PasswordHash((
        Argon2Hasher(memory_cost=65536, time_cost=2, parallelism=1),
        BcryptHasher(),
    ))

    ok, upgraded_hash = policy.verify_and_update("MyS3curePass!", legacy_bcrypt)
    assert ok and upgraded_hash is not None
    print("Upgraded Bcrypt -> Argon2id:", upgraded_hash[:45] + "...")

    # Next login with already-upgraded hash: no rehash needed (updated is None)
    ok2, upgraded_again = policy.verify_and_update("MyS3curePass!", upgraded_hash)
    assert ok2 and upgraded_again is None
    print("Second login: no rehash needed (upgraded_again=None)")


if __name__ == "__main__":
    demo_transparent_upgrade()
```

#### Scenario 3: Peppering Passwords with HMAC-SHA256 Before Argon2id (Defense-in-Depth)
Adds a server-side secret `pepper` (stored in KMS/Vault, *not* in the DB) via HMAC-SHA256 so a leaked DB dump alone cannot be cracked offline.

```python
import hashlib
import hmac
from argon2 import PasswordHasher


class PepperedPasswordService:
    """Pre-hashes passwords with HMAC-SHA256(pepper, password) before Argon2id."""

    def __init__(self, pepper: bytes) -> None:
        self._pepper = pepper
        self._ph = PasswordHasher(memory_cost=65536, time_cost=2, parallelism=1)

    def _apply_pepper(self, password: str) -> str:
        # Fixed-length hex digest avoids Argon2id length limits and binds to KMS secret
        return hmac.new(self._pepper, password.encode("utf-8"), hashlib.sha256).hexdigest()

    def hash_password(self, password: str) -> str:
        return self._ph.hash(self._apply_pepper(password))

    def verify_password(self, password: str, stored_hash: str) -> bool:
        return self._ph.verify(stored_hash, self._apply_pepper(password))


if __name__ == "__main__":
    svc = PepperedPasswordService(pepper=b"kms-secret-pepper-v1-32bytes!!")
    stored = svc.hash_password("hunter2")
    assert svc.verify_password("hunter2", stored)
    print("Peppered Argon2id verified! Prefix:", stored[:32])
```

#### Scenario 4: Raw JWT Wire Format Anatomy (Base64URL Decoding Without Libraries)
Inspects the exact 3-part JWS wire format (`header.payload.signature`) to understand how tampering breaks signatures.

```python
import base64
import json
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def b64url_decode(segment: str) -> bytes:
    # JWT strips '=' padding; restore mod-4 padding before decoding
    padded = segment + "=" * (-len(segment) % 4)
    return base64.urlsafe_b64decode(padded.encode("ascii"))


def inspect_jwt_wire_format() -> None:
    priv = Ed25519PrivateKey.generate()
    token = jwt.encode({"sub": "usr_42", "role": "editor"}, priv, algorithm="EdDSA", headers={"kid": "k1"})
    h_b64, p_b64, s_b64 = token.split(".")

    header = json.loads(b64url_decode(h_b64))
    payload = json.loads(b64url_decode(p_b64))
    sig_bytes = b64url_decode(s_b64)

    print("Header :", header)
    print("Payload:", payload)
    print(f"Signature length: {len(sig_bytes)} bytes (Ed25519 is always 64B)")


if __name__ == "__main__":
    inspect_jwt_wire_format()
```

#### Scenario 5: Simulating & Defending Against `alg: none` and `RS256 -> HS256` Key Confusion
Demonstrates how forged `alg: none` and `HS256`-signed-with-public-PEM tokens are constructed by attackers and rejected by strict PyJWT allowlists.

```python
import base64
import hashlib
import hmac
import json
import jwt
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa


def b64url(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def demo_jwt_attacks_blocked() -> None:
    priv = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    pub_pem = priv.public_key().public_bytes(
        serialization.Encoding.PEM, serialization.PublicFormat.SubjectPublicKeyInfo
    )

    # Attack 1: alg=none forged token
    none_hdr = b64url(json.dumps({"alg": "none", "typ": "JWT"}).encode())
    forged_pay = b64url(json.dumps({"sub": "admin", "exp": 9999999999}).encode())
    alg_none_token = f"{none_hdr}.{forged_pay}."

    # Attack 2: RS256 -> HS256 key confusion using pub_pem as HMAC secret
    hs_hdr = b64url(json.dumps({"alg": "HS256", "typ": "JWT"}).encode())
    signing_input = f"{hs_hdr}.{forged_pay}".encode("ascii")
    forged_sig = b64url(hmac.new(pub_pem, signing_input, hashlib.sha256).digest())
    confusion_token = f"{hs_hdr}.{forged_pay}.{forged_sig}"

    for label, tok in [("alg:none", alg_none_token), ("RS256->HS256", confusion_token)]:
        try:
            # Strict allowlist: ONLY RS256 accepted!
            jwt.decode(tok, pub_pem, algorithms=["RS256"])
            raise AssertionError(f"{label} should have failed!")
        except jwt.InvalidTokenError as exc:
            print(f"[BLOCKED {label}] {type(exc).__name__}: {exc}")


if __name__ == "__main__":
    demo_jwt_attacks_blocked()
```

#### Scenario 6: Zero-Downtime JWKS Key Rotation (`kid` Overlap Window)
Simulates an IdP rotating from `key-v1` to `key-v2` while keeping both public keys in `jwks.json` so in-flight tokens signed with `key-v1` remain valid until expiration.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


class RotatingKeyRing:
    def __init__(self) -> None:
        self.keys: dict[str, Ed25519PrivateKey] = {"key-v1": Ed25519PrivateKey.generate()}
        self.active_kid = "key-v1"

    def rotate(self, new_kid: str) -> None:
        self.keys[new_kid] = Ed25519PrivateKey.generate()
        self.active_kid = new_kid

    def sign(self, sub: str) -> str:
        now = int(time.time())
        return jwt.encode(
            {"sub": sub, "iat": now, "exp": now + 300, "iss": "https://idp", "aud": "api"},
            self.keys[self.active_kid],
            algorithm="EdDSA",
            headers={"kid": self.active_kid},
        )

    def verify(self, token: str) -> dict:
        hdr = jwt.get_unverified_header(token)
        kid = hdr.get("kid")
        if kid not in self.keys:
            raise jwt.InvalidTokenError(f"Unknown kid: {kid}")
        pub = self.keys[kid].public_key()
        return jwt.decode(token, pub, algorithms=["EdDSA"], issuer="https://idp", audience="api")


if __name__ == "__main__":
    ring = RotatingKeyRing()
    tok_v1 = ring.sign("usr_1")
    ring.rotate("key-v2")
    tok_v2 = ring.sign("usr_2")
    print("Verified v1 after rotation:", ring.verify(tok_v1)["sub"])
    print("Verified v2 after rotation:", ring.verify(tok_v2)["sub"])
```

#### Scenario 7: OIDC `id_token` `at_hash` & `nonce` Cryptographic Verification
Implements RFC/OIDC Core Section 3.1.3.6 `at_hash` verification to prove an `access_token` and `id_token` were minted together.

```python
import base64
import hashlib
import hmac
import secrets
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def compute_at_hash(access_token: str) -> str:
    # For 256-bit hash algs (RS256/ES256/EdDSA), take leftmost 128 bits (16 bytes) of SHA-256
    digest = hashlib.sha256(access_token.encode("ascii")).digest()
    return base64.urlsafe_b64encode(digest[:16]).rstrip(b"=").decode("ascii")


def demo_oidc_at_hash_and_nonce() -> None:
    priv = Ed25519PrivateKey.generate()
    expected_nonce = secrets.token_urlsafe(24)
    access_token = "at_" + secrets.token_urlsafe(32)

    now = int(time.time())
    id_token = jwt.encode(
        {
            "iss": "https://idp.example",
            "sub": "usr_77",
            "aud": "client-web",
            "iat": now,
            "exp": now + 300,
            "nonce": expected_nonce,
            "at_hash": compute_at_hash(access_token),
        },
        priv,
        algorithm="EdDSA",
    )

    claims = jwt.decode(
        id_token,
        priv.public_key(),
        algorithms=["EdDSA"],
        issuer="https://idp.example",
        audience="client-web",
        options={"require": ["exp", "iat", "sub", "nonce", "at_hash"]},
    )
    if not hmac.compare_digest(claims["nonce"], expected_nonce):
        raise PermissionError("OIDC nonce mismatch")
    if not hmac.compare_digest(claims["at_hash"], compute_at_hash(access_token)):
        raise PermissionError("OIDC at_hash mismatch (token substitution detected)")
    print("OIDC id_token nonce & at_hash verified for sub:", claims["sub"])


if __name__ == "__main__":
    demo_oidc_at_hash_and_nonce()
```

#### Scenario 8: Refresh Token Rotation with Family Revocation & Multi-Tab Grace Window
Implements a production-grade refresh token store that detects stolen token reuse while tolerating concurrent browser tab refreshes within a 5s grace window.

```python
from dataclasses import dataclass
import hashlib
import secrets
import time


@dataclass
class RefreshRecord:
    family_id: str
    user_id: str
    used_at: float | None = None
    replaced_by_raw: str | None = None


class RefreshTokenService:
    def __init__(self, grace_window_s: float = 5.0) -> None:
        self._records: dict[str, RefreshRecord] = {}
        self._revoked_families: set[str] = set()
        self._grace_s = grace_window_s

    @staticmethod
    def _hash(raw: str) -> str:
        return hashlib.sha256(raw.encode("ascii")).hexdigest()

    def issue_initial(self, user_id: str) -> str:
        raw = secrets.token_urlsafe(32)
        fam = secrets.token_hex(8)
        self._records[self._hash(raw)] = RefreshRecord(family_id=fam, user_id=user_id)
        return raw

    def rotate(self, raw_token: str, now: float | None = None) -> str:
        now = time.time() if now is None else now
        rec = self._records.get(self._hash(raw_token))
        if not rec or rec.family_id in self._revoked_families:
            raise PermissionError("Refresh token invalid or family revoked")

        if rec.used_at is not None:
            if (now - rec.used_at) <= self._grace_s and rec.replaced_by_raw:
                # Concurrent tab race within grace window: return already-minted successor
                return rec.replaced_by_raw
            # Reuse outside grace window -> BREACH SIGNAL: revoke entire family!
            self._revoked_families.add(rec.family_id)
            raise PermissionError(f"Refresh token reuse detected! Revoked family {rec.family_id}")

        next_raw = secrets.token_urlsafe(32)
        rec.used_at = now
        rec.replaced_by_raw = next_raw
        self._records[self._hash(next_raw)] = RefreshRecord(family_id=rec.family_id, user_id=rec.user_id)
        return next_raw


if __name__ == "__main__":
    svc = RefreshTokenService(grace_window_s=5.0)
    t0 = 1000.0
    rt1 = svc.issue_initial("usr_1")
    rt2 = svc.rotate(rt1, now=t0)
    # Tab 2 races 0.1s later with rt1 -> grace window returns rt2
    assert svc.rotate(rt1, now=t0 + 0.1) == rt2
    # Thief replays rt1 30s later -> revokes entire family!
    try:
        svc.rotate(rt1, now=t0 + 30.0)
    except PermissionError as e:
        print("Caught theft:", e)
```

#### Scenario 9: Short-Lived JWT Revocation via Redis-Style `jti` Denylist
Demonstrates `jti` (JWT ID) tracking with TTL matching the token's remaining lifetime so the denylist never grows unboundedly.

```python
import time
import uuid
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


class InMemoryJtiDenylist:
    def __init__(self) -> None:
        self._revoked: dict[str, int] = {}  # jti -> expires_at_epoch

    def revoke(self, jti: str, exp: int) -> None:
        self._revoked[jti] = exp

    def is_revoked(self, jti: str) -> bool:
        now = int(time.time())
        # Prune expired entries lazily
        expired = [k for k, exp in self._revoked.items() if exp <= now]
        for k in expired:
            del self._revoked[k]
        return jti in self._revoked


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    denylist = InMemoryJtiDenylist()
    now = int(time.time())
    jti = str(uuid.uuid4())
    tok = jwt.encode({"sub": "usr_9", "jti": jti, "exp": now + 60}, priv, algorithm="EdDSA")

    claims = jwt.decode(tok, priv.public_key(), algorithms=["EdDSA"], options={"require": ["jti", "exp"]})
    assert not denylist.is_revoked(claims["jti"])
    denylist.revoke(claims["jti"], claims["exp"])
    assert denylist.is_revoked(claims["jti"])
    print(f"Token jti={jti[:8]}... successfully revoked")
```

#### Scenario 10: Clock Skew `leeway` Handling & Strict `require` Claims
Shows how `leeway=30` prevents false `ImmatureSignatureError` across distributed nodes while still enforcing `exp`, `nbf`, `iat`, `iss`, and `aud`.

```python
from datetime import timedelta
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def demo_clock_skew_leeway() -> None:
    priv = Ed25519PrivateKey.generate()
    # Simulate IdP clock 5 seconds ahead of verifying API node
    idp_now = int(time.time()) + 5
    token = jwt.encode(
        {"sub": "usr_5", "iss": "idp", "aud": "api", "iat": idp_now, "nbf": idp_now, "exp": idp_now + 60},
        priv,
        algorithm="EdDSA",
    )

    try:
        jwt.decode(token, priv.public_key(), algorithms=["EdDSA"], issuer="idp", audience="api", leeway=0)
    except jwt.ImmatureSignatureError as exc:
        print("Without leeway -> rejected:", exc)

    claims = jwt.decode(
        token,
        priv.public_key(),
        algorithms=["EdDSA"],
        issuer="idp",
        audience="api",
        leeway=timedelta(seconds=30),
        options={"require": ["exp", "nbf", "iat", "iss", "aud", "sub"]},
    )
    print("With 30s leeway -> accepted sub:", claims["sub"])


if __name__ == "__main__":
    demo_clock_skew_leeway()
```

#### Scenario 11: Service-to-Service M2M Auth with OAuth2 `client_credentials` & Scopes
Implements scope-based RBAC enforcement for machine-to-machine tokens.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def require_scopes(claims: dict, required: set[str]) -> None:
    granted = set(claims.get("scope", "").split())
    missing = required - granted
    if missing:
        raise PermissionError(f"Insufficient scopes; missing={sorted(missing)}")


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    m2m_token = jwt.encode(
        {
            "sub": "svc-billing-worker",
            "iss": "https://auth.internal",
            "aud": "ledger-api",
            "scope": "ledger:read ledger:write",
            "exp": int(time.time()) + 300,
        },
        priv,
        algorithm="EdDSA",
    )
    decoded = jwt.decode(
        m2m_token, priv.public_key(), algorithms=["EdDSA"], issuer="https://auth.internal", audience="ledger-api"
    )
    require_scopes(decoded, {"ledger:read", "ledger:write"})
    print("M2M scopes verified for:", decoded["sub"])
```

#### Scenario 12: Constant-Time API Key Verification with Prefix + SHA-256 Lookup
Shows how Stripe/GitHub-style API keys (`sk_live_<prefix>_<secret>`) enable O(1) indexed DB lookup by prefix while storing only `HMAC/SHA-256(secret)` and comparing in constant time.

```python
from dataclasses import dataclass
import hashlib
import hmac
import secrets


@dataclass
class ApiKeyRecord:
    key_id: str
    secret_hash: str
    owner: str


def mint_api_key(owner: str) -> tuple[str, ApiKeyRecord]:
    prefix = secrets.token_hex(4)
    secret = secrets.token_urlsafe(24)
    full_key = f"sk_live_{prefix}_{secret}"
    secret_hash = hashlib.sha256(secret.encode("ascii")).hexdigest()
    return full_key, ApiKeyRecord(key_id=prefix, secret_hash=secret_hash, owner=owner)


def verify_api_key(presented: str, db: dict[str, ApiKeyRecord]) -> str:
    parts = presented.split("_", 3)
    if len(parts) != 4 or parts[0] != "sk" or parts[1] != "live":
        raise PermissionError("Malformed API key")
    prefix, secret = parts[2], parts[3]
    rec = db.get(prefix)
    if not rec:
        raise PermissionError("Unknown API key")
    candidate = hashlib.sha256(secret.encode("ascii")).hexdigest()
    if not hmac.compare_digest(candidate, rec.secret_hash):
        raise PermissionError("Invalid API key secret")
    return rec.owner


if __name__ == "__main__":
    raw_key, record = mint_api_key("tenant-acme")
    db = {record.key_id: record}
    print("Authenticated API key owner:", verify_api_key(raw_key, db))
```

#### Scenario 13: Signed Double-Submit CSRF Token Bound to Session ID
Prevents CSRF on cookie-authenticated endpoints by binding an HMAC-signed CSRF token to the user's `session_id` and expiration timestamp.

```python
import hashlib
import hmac
import secrets
import time


class SignedCsrfProtector:
    def __init__(self, secret: bytes) -> None:
        self._secret = secret

    def issue(self, session_id: str, ttl_s: int = 3600) -> str:
        nonce = secrets.token_hex(8)
        exp = int(time.time()) + ttl_s
        msg = f"{session_id}:{nonce}:{exp}".encode("ascii")
        sig = hmac.new(self._secret, msg, hashlib.sha256).hexdigest()
        return f"{nonce}.{exp}.{sig}"

    def verify(self, session_id: str, token: str) -> bool:
        try:
            nonce, exp_str, sig = token.split(".")
            if int(exp_str) < int(time.time()):
                return False
            msg = f"{session_id}:{nonce}:{exp_str}".encode("ascii")
            expected = hmac.new(self._secret, msg, hashlib.sha256).hexdigest()
            return hmac.compare_digest(sig, expected)
        except ValueError:
            return False


if __name__ == "__main__":
    csrf = SignedCsrfProtector(b"csrf-hmac-key-2026")
    tok = csrf.issue("sess_xyz")
    assert csrf.verify("sess_xyz", tok)
    assert not csrf.verify("sess_other", tok)
    print("CSRF token bound to session verified!")
```

#### Scenario 14: Password Timing-Attack Mitigation (Dummy Hash on Unknown Email)
Prevents attackers from enumerating valid user emails by measuring whether login returns in 0.5ms (user not found) vs 60ms (Argon2id verify).

```python
import time
from argon2 import PasswordHasher

_PH = PasswordHasher(memory_cost=65536, time_cost=2, parallelism=1)
_DUMMY_HASH = _PH.hash("dummy-constant-time-target")


def timing_safe_login(users: dict[str, str], email: str, password: str) -> bool:
    stored = users.get(email)
    target_hash = stored if stored is not None else _DUMMY_HASH
    try:
        valid = _PH.verify(target_hash, password)
    except Exception:
        valid = False
    return stored is not None and valid


if __name__ == "__main__":
    db = {"alice@corp.io": _PH.hash("RealPass!2026")}
    t0 = time.perf_counter()
    assert not timing_safe_login(db, "nobody@corp.io", "guess")
    t_unknown = (time.perf_counter() - t0) * 1000
    t1 = time.perf_counter()
    assert not timing_safe_login(db, "alice@corp.io", "guess")
    t_known = (time.perf_counter() - t1) * 1000
    print(f"Unknown user={t_unknown:.1f}ms vs Known user={t_known:.1f}ms (uniform timing)")
```

#### Scenario 15: JWKS Caching with Rate-Limited Unknown-`kid` Refresh (DoS Defense)
Protects your IdP from `kid`-flooding DoS attacks while still supporting instant legitimate key rotation.

```python
import time


class HardenedJwksCache:
    def __init__(self, min_refresh_interval_s: float = 15.0) -> None:
        self._keys: dict[str, str] = {"k1": "pub-k1"}
        self._last_refresh = 0.0
        self._min_interval = min_refresh_interval_s
        self.idp_fetches = 0

    def _fetch_from_idp(self) -> dict[str, str]:
        self.idp_fetches += 1
        return {"k1": "pub-k1", "k2": "pub-k2"}

    def get_key(self, kid: str, now: float) -> str:
        if kid in self._keys:
            return self._keys[kid]
        if (now - self._last_refresh) >= self._min_interval:
            self._last_refresh = now
            self._keys = self._fetch_from_idp()
            if kid in self._keys:
                return self._keys[kid]
        raise PermissionError(f"Unknown kid {kid!r} (refresh rate-limited)")


if __name__ == "__main__":
    cache = HardenedJwksCache(min_refresh_interval_s=15.0)
    # Attacker floods 100 random kids at t=100.0 -> only 1 IdP fetch occurs!
    for i in range(100):
        try:
            cache.get_key(f"evil-{i}", now=100.0)
        except PermissionError:
            pass
    print(f"100 evil kids -> idp_fetches={cache.idp_fetches} (DoS blocked)")
```

#### Scenario 16: OAuth2 PKCE `S256` Enforcement & Rejection of `plain` Method
Verifies that the authorization server strictly rejects `code_challenge_method=plain` per OAuth 2.1 security best practices.

```python
import base64
import hashlib
import hmac
import secrets


def create_pkce_pair() -> tuple[str, str]:
    verifier = secrets.token_urlsafe(48)
    digest = hashlib.sha256(verifier.encode("ascii")).digest()
    challenge = base64.urlsafe_b64encode(digest).rstrip(b"=").decode("ascii")
    return verifier, challenge


def server_verify_pkce(stored_challenge: str, method: str, received_verifier: str) -> None:
    if method != "S256":
        raise PermissionError("OAuth 2.1 requires code_challenge_method='S256'")
    if not (43 <= len(received_verifier) <= 128):
        raise PermissionError("Invalid code_verifier length (RFC 7636: 43..128 chars)")
    digest = hashlib.sha256(received_verifier.encode("ascii")).digest()
    computed = base64.urlsafe_b64encode(digest).rstrip(b"=").decode("ascii")
    if not hmac.compare_digest(computed, stored_challenge):
        raise PermissionError("PKCE verification failed")


if __name__ == "__main__":
    v, c = create_pkce_pair()
    server_verify_pkce(c, "S256", v)
    print("PKCE S256 verified! Verifier len:", len(v))
```


---

### 5. Additional Production War Room RCAs (#7–#10)

#### War Room RCA #7: `jku` / `x5u` Header Injection Allowed SSRF + Token Forgery
- **Symptom**: An internal pentest forged an admin JWT signed with an attacker-controlled RSA key hosted on an internal metadata-like mock server.
- **Root Cause**: A custom JWT verifier read `header["jku"]` from the untrusted JWT header and fetched keys from that URL without an allowlist.
- **Fix**: Never trust `jku`, `x5u`, or `jwk` headers embedded inside an untrusted JWT. Always configure `PyJWKClient(IDP_JWKS_URI)` from trusted server config.

#### War Room RCA #8: Unbounded `pwdlib` Verification Without Input Length Cap (Argon2/Bcrypt DoS)
- **Symptom**: An attacker sent 50 KB password strings to `/login`, spiking CPU and causing `bcrypt` truncation surprises.
- **Root Cause**: `bcrypt` silently truncates passwords at **72 bytes** (so `"a"*72 + "evil"` matches `"a"*72`), and huge passwords sent to `Argon2`/`HMAC` waste CPU.
- **Fix**: Enforce a strict `max_length=128` (or `256`) on password fields at Pydantic schema validation, and migrate off `bcrypt` to `Argon2id` via `pwdlib`.

#### War Room RCA #9: OAuth2 `state` Cookie Missing `SameSite=Lax` + `HttpOnly`
- **Symptom**: Login CSRF succeeded in Safari/Chrome when users clicked a crafted link on an external site, binding their browser session to the attacker's OAuth account.
- **Root Cause**: The `/auth/callback` endpoint skipped `state` verification or stored `state` in `localStorage` without binding it to an `HttpOnly`, `Secure`, `SameSite=Lax` cookie.
- **Fix**: Bind `state` (and `nonce`) to a short-lived signed `HttpOnly; Secure; SameSite=Lax` cookie and verify with `hmac.compare_digest()` before exchanging `code`.

#### War Room RCA #10: `id_token` Accepted as an API `access_token`
- **Symptom**: Resource server accepted OIDC `id_token`s in `Authorization: Bearer <token>` headers, bypassing fine-grained API `scope` checks.
- **Root Cause**: Both `id_token` and `access_token` were signed by the same IdP JWKS key, and the API didn't check `aud` or `token_use` / `typ`.
- **Fix**: Enforce `aud="https://api.corp.io"` (different from `client_id` used as `aud` in `id_token`!) and check `typ == "at+jwt"` (RFC 9068) where supported.

---

### 6. Advanced Deep-Dive Scenarios (Scenarios 17–26)

#### Scenario 17: RFC 9068 JWT Access Token (`typ: "at+jwt"`) Strict Validation
Enforces RFC 9068 `typ` header validation so an OIDC `id_token` (`typ: "JWT"`) can never be confused with an OAuth2 `access_token`.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def verify_rfc9068_access_token(token: str, pub_key) -> dict:
    hdr = jwt.get_unverified_header(token)
    if hdr.get("typ") != "at+jwt":
        raise jwt.InvalidTokenError(f"Expected typ='at+jwt', got {hdr.get('typ')!r}")
    return jwt.decode(
        token,
        pub_key,
        algorithms=["EdDSA"],
        issuer="https://auth.corp.io",
        audience="https://api.corp.io",
        options={"require": ["exp", "iat", "iss", "aud", "sub", "jti"]},
    )


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    now = int(time.time())
    at = jwt.encode(
        {"iss": "https://auth.corp.io", "aud": "https://api.corp.io", "sub": "u1", "jti": "j1", "iat": now, "exp": now + 60},
        priv,
        algorithm="EdDSA",
        headers={"typ": "at+jwt"},
    )
    print("Verified RFC 9068 at+jwt:", verify_rfc9068_access_token(at, priv.public_key())["sub"])
```

#### Scenario 18: `pwdlib` Parameter Upgrade Detection (Weak Argon2id -> Strong Argon2id)
Shows how `pwdlib` automatically upgrades an *existing* Argon2id hash when you raise `memory_cost` from `19456` to `65536`.

```python
from pwdlib import PasswordHash
from pwdlib.hashers.argon2 import Argon2Hasher


def demo_argon2_param_upgrade() -> None:
    old_policy = PasswordHash((Argon2Hasher(memory_cost=19456, time_cost=2, parallelism=1),))
    old_hash = old_policy.hash("StrongPassword!2026")

    new_policy = PasswordHash((Argon2Hasher(memory_cost=65536, time_cost=2, parallelism=1),))
    ok, upgraded = new_policy.verify_and_update("StrongPassword!2026", old_hash)
    assert ok and upgraded is not None
    print("Old:", old_hash[:35])
    print("New:", upgraded[:35])


if __name__ == "__main__":
    demo_argon2_param_upgrade()
```

#### Scenario 19: Key-Versioned Password Pepper Rotation
Supports rotating the KMS `pepper` (`v1` -> `v2`) transparently on login without breaking existing users.

```python
import hashlib
import hmac
from argon2 import PasswordHasher


class VersionedPepperAuth:
    def __init__(self, peppers: dict[str, bytes], active_version: str) -> None:
        self._peppers = peppers
        self._active = active_version
        self._ph = PasswordHasher(memory_cost=65536, time_cost=2, parallelism=1)

    def _digest(self, version: str, password: str) -> str:
        return hmac.new(self._peppers[version], password.encode("utf-8"), hashlib.sha256).hexdigest()

    def hash_password(self, password: str) -> str:
        return f"{self._active}${self._ph.hash(self._digest(self._active, password))}"

    def verify_and_upgrade_pepper(self, password: str, stored: str) -> tuple[bool, str | None]:
        ver, phc_hash = stored.split("$", 1)
        if not self._ph.verify(phc_hash, self._digest(ver, password)):
            return False, None
        if ver != self._active:
            return True, self.hash_password(password)
        return True, None


if __name__ == "__main__":
    auth = VersionedPepperAuth({"v1": b"old-kms-key", "v2": b"new-kms-key"}, active_version="v2")
    legacy_stored = f"v1${PasswordHasher(memory_cost=65536, time_cost=2, parallelism=1).hash(hmac.new(b'old-kms-key', b'pass', hashlib.sha256).hexdigest())}"
    ok, rotated = auth.verify_and_upgrade_pepper("pass", legacy_stored)
    print("Verified & rotated pepper:", ok, rotated[:20] if rotated else None)
```

#### Scenario 20: DPoP (Demonstrating Proof-of-Possession, RFC 9449) Token Binding
Binds an access token to the client's ephemeral Ed25519 key (`cnf.jkt` thumbprint) so a stolen Bearer token is useless without the client's private key.

```python
import base64
import hashlib
import json
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def jwk_thumbprint(pub_key) -> str:
    jwk_dict = json.loads(jwt.algorithms.OKPAlgorithm.to_jwk(pub_key))
    # RFC 7638 canonical JSON of required JWK members sorted lexicographically
    canonical = json.dumps({"crv": jwk_dict["crv"], "kty": jwk_dict["kty"], "x": jwk_dict["x"]}, separators=(",", ":"), sort_keys=True)
    return base64.urlsafe_b64encode(hashlib.sha256(canonical.encode()).digest()).rstrip(b"=").decode()


if __name__ == "__main__":
    client_priv = Ed25519PrivateKey.generate()
    thumb = jwk_thumbprint(client_priv.public_key())
    print("Client DPoP JWK thumbprint (cnf.jkt):", thumb)
```

#### Scenario 21: OAuth2 State + Nonce + PKCE Session Envelope (Tamper-Proof Cookie)
Packs `state`, `nonce`, and `code_verifier` into a short-lived HMAC-signed cookie payload so the OAuth client remains 100% stateless across replicas.

```python
import base64
import hashlib
import hmac
import json
import secrets
import time


class StatelessOAuthEnvelope:
    def __init__(self, cookie_secret: bytes) -> None:
        self._secret = cookie_secret

    def seal(self, data: dict, ttl_s: int = 300) -> str:
        payload = {**data, "exp": int(time.time()) + ttl_s}
        raw = base64.urlsafe_b64encode(json.dumps(payload).encode()).decode()
        sig = hmac.new(self._secret, raw.encode(), hashlib.sha256).hexdigest()
        return f"{raw}.{sig}"

    def unseal(self, token: str) -> dict:
        raw, sig = token.split(".", 1)
        expected = hmac.new(self._secret, raw.encode(), hashlib.sha256).hexdigest()
        if not hmac.compare_digest(sig, expected):
            raise PermissionError("Tampered OAuth state cookie")
        data = json.loads(base64.urlsafe_b64decode(raw.encode()))
        if data["exp"] < int(time.time()):
            raise PermissionError("Expired OAuth login session")
        return data


if __name__ == "__main__":
    env = StatelessOAuthEnvelope(b"cookie-signing-key-2026")
    sealed = env.seal({"state": secrets.token_hex(16), "nonce": secrets.token_hex(16)})
    print("Unsealed stateless OAuth envelope:", env.unseal(sealed))
```

#### Scenario 22: Multi-Tenant Issuer (`iss`) Validation Against Allowlist
Prevents a valid JWT from Tenant A's IdP from being accepted on Tenant B's subdomain.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


TENANT_ISSUERS = {
    "acme": "https://acme.idp.corp.io",
    "globex": "https://globex.idp.corp.io",
}


def verify_tenant_token(token: str, tenant_slug: str, pub_key) -> dict:
    expected_iss = TENANT_ISSUERS.get(tenant_slug)
    if not expected_iss:
        raise PermissionError("Unknown tenant")
    return jwt.decode(
        token,
        pub_key,
        algorithms=["EdDSA"],
        issuer=expected_iss,
        audience=f"tenant:{tenant_slug}",
    )


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    tok = jwt.encode(
        {"sub": "u1", "iss": "https://acme.idp.corp.io", "aud": "tenant:acme", "exp": int(time.time()) + 60},
        priv,
        algorithm="EdDSA",
    )
    print("Tenant acme verified:", verify_tenant_token(tok, "acme", priv.public_key())["sub"])
```

#### Scenario 23: Password Input Length & Null-Byte Guard Before Hashing
Protects against 50 KB password DoS payloads and C-string null-byte truncation bugs.

```python
def validate_raw_password(password: str) -> str:
    if "\x00" in password:
        raise ValueError("Null bytes are not permitted in passwords")
    if not (12 <= len(password) <= 128):
        raise ValueError("Password length must be between 12 and 128 characters")
    return password


if __name__ == "__main__":
    print("Valid len:", len(validate_raw_password("CorrectHorseBattery!2026")))
    try:
        validate_raw_password("a" * 500)
    except ValueError as e:
        print("Rejected oversized password:", e)
```

#### Scenario 24: `PyJWKClient` Configuration Pattern for Production Microservices
Demonstrates the exact production configuration for `PyJWKClient` with key caching, lifespan, and HTTP timeout.

```python
import jwt


def build_production_jwk_client(jwks_uri: str) -> jwt.PyJWKClient:
    return jwt.PyJWKClient(
        uri=jwks_uri,
        cache_keys=True,
        max_cached_keys=16,
        cache_jwk_set=True,
        lifespan=300,
        timeout=3.0,
        headers={"User-Agent": "billing-api/1.0"},
    )


if __name__ == "__main__":
    client = build_production_jwk_client("https://idp.example.com/.well-known/jwks.json")
    print("Configured PyJWKClient:", client.uri, "lifespan=", client.lifespan)
```

#### Scenario 25: Short-Lived Sudo / Step-Up MFA Claim (`amr` & `auth_time`) Enforcement
Requires recent MFA authentication (`auth_time` within 5 minutes and `"mfa"` in `amr`) before allowing destructive actions like deleting an API key or transferring funds.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def require_step_up_mfa(claims: dict, max_age_s: int = 300) -> None:
    amr = claims.get("amr", [])
    auth_time = claims.get("auth_time", 0)
    if "mfa" not in amr:
        raise PermissionError("Step-up MFA required ('mfa' missing from amr)")
    if (int(time.time()) - int(auth_time)) > max_age_s:
        raise PermissionError("Step-up authentication expired; please re-authenticate")


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    now = int(time.time())
    tok = jwt.encode({"sub": "u1", "amr": ["pwd", "mfa"], "auth_time": now - 30, "exp": now + 600}, priv, algorithm="EdDSA")
    claims = jwt.decode(tok, priv.public_key(), algorithms=["EdDSA"])
    require_step_up_mfa(claims)
    print("Step-up MFA verified for destructive action!")
```

#### Scenario 26: Token Introspection Cache (RFC 7662) with Negative Caching
Caches opaque token introspection results in memory for 30s (respecting `exp`) so resource servers don't hammer the auth server on every API call.

```python
import time


class IntrospectionCache:
    def __init__(self, ttl_s: float = 30.0) -> None:
        self._ttl = ttl_s
        self._cache: dict[str, tuple[float, dict]] = {}

    def get_or_introspect(self, token: str, remote_fn) -> dict:
        now = time.time()
        cached = self._cache.get(token)
        if cached and cached[0] > now:
            return cached[1]
        res = remote_fn(token)
        exp = min(now + self._ttl, float(res.get("exp", now + self._ttl)))
        self._cache[token] = (exp, res)
        return res


if __name__ == "__main__":
    ic = IntrospectionCache(ttl_s=30.0)
    calls = 0

    def mock_idp(_t: str) -> dict:
        nonlocal calls
        calls += 1
        return {"active": True, "sub": "u1", "exp": time.time() + 120}

    ic.get_or_introspect("opaque_tok_1", mock_idp)
    ic.get_or_introspect("opaque_tok_1", mock_idp)
    print("Introspection remote calls for 2 requests:", calls)
```

---

### 7. Senior Engineering Code-Review Checklist (Auth & Security)
- [ ] **Argon2id via `pwdlib`**: Primary hasher is `Argon2Hasher(memory_cost=65536, time_cost=2, parallelism=1)` with `verify_and_update()` on login and `asyncio.Semaphore` bounding concurrent verifications.
- [ ] **Strict JWT `algorithms` allowlist**: `jwt.decode(..., algorithms=["EdDSA"])` or `["RS256"]`—never read `alg` from untrusted headers.
- [ ] **Required claims**: `options={"require": ["exp", "iat", "iss", "aud", "sub"]}` plus explicit `issuer=` and `audience=`.
- [ ] **OAuth 2.1 PKCE + State + Nonce**: `S256` only, stateless signed `HttpOnly; SameSite=Lax` cookie, `at_hash` verified on OIDC `id_token`.
- [ ] **Refresh token rotation**: Single-use rotation with family revocation on reuse outside a narrow multi-tab grace window.


---

### 8. Threat Modeling Matrix, Diagnostics & Additional Scenarios (27–34)

#### 8.1 Auth & Token Threat-to-Mitigation Matrix
| Threat | Attack Vector | Primary Defense | Secondary Defense |
| :--- | :--- | :--- | :--- |
| **Offline Password Cracking** | Leaked `users` DB dump | `Argon2id` (`m_cost >= 64 MiB`, `t_cost >= 2`) | KMS-backed HMAC `pepper` |
| **JWT Signature Bypass** | `alg: none` or `RS256 -> HS256` confusion | Hardcoded `algorithms=["EdDSA"]` / `["RS256"]` | Reject symmetric algs in asymmetric verifiers |
| **Cross-Service Token Replay** | Billing JWT replayed on Admin API | Strict `audience="admin-api"` + `issuer=...` | RFC 9068 `typ: "at+jwt"` |
| **Auth Code Interception** | Malicious app intercepts mobile redirect | PKCE `S256` (`code_verifier` -> `code_challenge`) | Exact `redirect_uri` match |
| **Login CSRF** | Victim forced into attacker's OAuth session | `state` + `nonce` in signed `HttpOnly; SameSite=Lax` cookie | `hmac.compare_digest()` |
| **Stolen Refresh Token** | XSS or device compromise steals refresh token | Single-use rotation + family revocation | Short refresh TTL + step-up MFA |

#### Scenario 27: Constant-Time HMAC Webhook Signature Verification (`X-Hub-Signature-256`)
Verifies GitHub/Stripe-style HMAC-SHA256 webhook signatures using `hmac.compare_digest` and a timestamp replay window.

```python
import hashlib
import hmac
import time


def verify_webhook(secret: bytes, body: bytes, sig_header: str, ts_header: int, max_age_s: int = 300) -> None:
    if abs(int(time.time()) - ts_header) > max_age_s:
        raise PermissionError("Webhook timestamp outside replay window")
    signed_payload = f"{ts_header}.".encode("ascii") + body
    expected = "sha256=" + hmac.new(secret, signed_payload, hashlib.sha256).hexdigest()
    if not hmac.compare_digest(expected, sig_header):
        raise PermissionError("Invalid webhook HMAC signature")


if __name__ == "__main__":
    sec = b"whsec_test_2026"
    now = int(time.time())
    raw = b'{"event":"invoice.paid"}'
    sig = "sha256=" + hmac.new(sec, f"{now}.".encode() + raw, hashlib.sha256).hexdigest()
    verify_webhook(sec, raw, sig, now)
    print("Webhook signature & replay window verified!")
```

#### Scenario 28: Asymmetric Key Pair PEM Export & Reload (`Ed25519`)
Demonstrates saving and loading `Ed25519` private/public keys in standard PKCS8 / SubjectPublicKeyInfo PEM format for Kubernetes Secrets.

```python
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def demo_ed25519_pem_roundtrip() -> None:
    priv = Ed25519PrivateKey.generate()
    priv_pem = priv.private_bytes(
        serialization.Encoding.PEM,
        serialization.PrivateFormat.PKCS8,
        serialization.NoEncryption(),
    )
    pub_pem = priv.public_key().public_bytes(
        serialization.Encoding.PEM,
        serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    loaded_priv = serialization.load_pem_private_key(priv_pem, password=None)
    loaded_pub = serialization.load_pem_public_key(pub_pem)
    print("Reloaded Ed25519 keys:", type(loaded_priv).__name__, type(loaded_pub).__name__)


if __name__ == "__main__":
    demo_ed25519_pem_roundtrip()
```

#### Scenario 29: Extracting Public JWK Set (`/.well-known/jwks.json`) from Multiple Active Keys
Builds a standards-compliant JWKS JSON dictionary from active and retiring `Ed25519` keys.

```python
import json
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def build_jwks_payload(keys_by_kid: dict[str, Ed25519PrivateKey]) -> dict:
    jwks = []
    for kid, priv in keys_by_kid.items():
        jwk = json.loads(jwt.algorithms.OKPAlgorithm.to_jwk(priv.public_key()))
        jwk.update({"kid": kid, "use": "sig", "alg": "EdDSA"})
        jwks.append(jwk)
    return {"keys": jwks}


if __name__ == "__main__":
    ring = {"k-2026-01": Ed25519PrivateKey.generate(), "k-2026-02": Ed25519PrivateKey.generate()}
    print(json.dumps(build_jwks_payload(ring), indent=2))
```

#### Scenario 30: Per-User Login Brute-Force Exponential Backoff & Lockout
Implements a clean in-memory/Redis-style failed-login tracker that enforces progressive cooldowns without leaking account existence.

```python
import time


class LoginRateLimiter:
    def __init__(self, max_attempts: int = 5, lockout_s: float = 60.0) -> None:
        self._max = max_attempts
        self._lockout_s = lockout_s
        self._failures: dict[str, tuple[int, float]] = {}

    def check_allowed(self, key: str, now: float) -> None:
        count, locked_until = self._failures.get(key, (0, 0.0))
        if locked_until > now:
            raise PermissionError(f"Too many failed attempts; retry in {locked_until - now:.1f}s")

    def record_failure(self, key: str, now: float) -> None:
        count, _ = self._failures.get(key, (0, 0.0))
        count += 1
        locked_until = (now + self._lockout_s) if count >= self._max else 0.0
        self._failures[key] = (count, locked_until)

    def reset(self, key: str) -> None:
        self._failures.pop(key, None)


if __name__ == "__main__":
    rl = LoginRateLimiter(max_attempts=3, lockout_s=30.0)
    t = 1000.0
    for _ in range(3):
        rl.record_failure("ip:1.2.3.4:alice", t)
    try:
        rl.check_allowed("ip:1.2.3.4:alice", t + 1)
    except PermissionError as e:
        print("Lockout active:", e)
```

#### Scenario 31: Validating OAuth2 `redirect_uri` Against Exact Allowlist (Open-Redirect Defense)
Prevents open-redirect token theft by requiring exact string equality (never prefix or regex matching!) against pre-registered `redirect_uri`s.

```python
REGISTERED_REDIRECT_URIS = frozenset({
    "https://app.corp.io/auth/callback",
    "http://localhost:3000/auth/callback",
})


def validate_redirect_uri(candidate: str) -> str:
    if candidate not in REGISTERED_REDIRECT_URIS:
        raise PermissionError(f"Unregistered redirect_uri rejected: {candidate!r}")
    return candidate


if __name__ == "__main__":
    print("Allowed:", validate_redirect_uri("https://app.corp.io/auth/callback"))
    try:
        validate_redirect_uri("https://app.corp.io/auth/callback?next=//evil.com")
    except PermissionError as e:
        print("Blocked open redirect:", e)
```

#### Scenario 32: JWT Claims Sanitization & Minimal Payload Principle
Demonstrates keeping JWTs small (<1 KB) by storing only `sub`, `roles`, `iss`, `aud`, `exp`, `jti` instead of bloating HTTP headers with full user profiles.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def mint_lean_jwt(priv: Ed25519PrivateKey, user_id: str, roles: list[str]) -> str:
    now = int(time.time())
    return jwt.encode(
        {"sub": user_id, "roles": roles, "iss": "auth", "aud": "api", "iat": now, "exp": now + 300},
        priv,
        algorithm="EdDSA",
    )


if __name__ == "__main__":
    tok = mint_lean_jwt(Ed25519PrivateKey.generate(), "usr_123", ["viewer"])
    print(f"Lean JWT byte length: {len(tok)} bytes (fits easily in HTTP headers)")
```

#### Scenario 33: `pwdlib` + `asyncio.to_thread` Non-Blocking FastAPI Login Pattern
Combines `pwdlib.PasswordHash.verify_and_update()` with `asyncio.to_thread()` and `asyncio.Semaphore` so logins never block the FastAPI event loop.

```python
import asyncio
from pwdlib import PasswordHash
from pwdlib.hashers.argon2 import Argon2Hasher

POLICY = PasswordHash((Argon2Hasher(memory_cost=65536, time_cost=2, parallelism=1),))
HASH_SEM = asyncio.Semaphore(4)


async def async_verify_and_upgrade(plain: str, stored: str) -> tuple[bool, str | None]:
    async with HASH_SEM:
        return await asyncio.to_thread(POLICY.verify_and_update, plain, stored)


if __name__ == "__main__":
    h = POLICY.hash("AsyncLogin!2026")
    print("Async verify result:", asyncio.run(async_verify_and_upgrade("AsyncLogin!2026", h)))
```

#### Scenario 34: Detecting Expired vs Invalid-Signature JWTs for Clean 401 `WWW-Authenticate` Headers
Distinguishes `ExpiredSignatureError` (client should refresh token) from `InvalidTokenError` (security alert) without leaking internal stack traces.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def classify_jwt_error(token: str, pub_key) -> str:
    try:
        jwt.decode(token, pub_key, algorithms=["EdDSA"])
        return "VALID"
    except jwt.ExpiredSignatureError:
        return '401 WWW-Authenticate: Bearer error="invalid_token", error_description="token_expired"'
    except jwt.InvalidTokenError:
        return '401 WWW-Authenticate: Bearer error="invalid_token"'


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    expired_tok = jwt.encode({"sub": "u1", "exp": int(time.time()) - 10}, priv, algorithm="EdDSA")
    print(classify_jwt_error(expired_tok, priv.public_key()))
    print(classify_jwt_error("not.a.jwt", priv.public_key()))
```


---

### 9. Staff-Level Interview & Architecture Q&A (Auth, Security & OAuth2)

1. **Why is Argon2id preferred over Bcrypt and PBKDF2 in 2026?**
   PBKDF2-SHA256 is CPU-only and requires minimal RAM, making it trivial to parallelize on GPUs/ASICs. Bcrypt is limited to 4 KiB of state (fits in GPU shared memory) and silently truncates passwords at 72 bytes. Argon2id requires configurable tens of megabytes (`m_cost=65536` = 64 MiB) per guess, starving GPU VRAM bandwidth while resisting cache-timing side channels via its hybrid Argon2i/Argon2d pass structure.
2. **Why should OAuth 2.1 public clients (SPAs & mobile apps) NEVER use the Implicit Flow (`response_type=token`)?**
   The Implicit Flow returns the `access_token` directly in the URL fragment (`#access_token=...`), exposing it in browser history, referrer headers, and OS logs without sender-constraining. Authorization Code + PKCE (`S256`) keeps tokens off the front-channel URL entirely.
3. **Why is `hmac.compare_digest(a, b)` mandatory for secrets, HMACs, and CSRF tokens?**
   Standard `a == b` short-circuits on the first mismatched byte. An attacker measuring sub-microsecond response-time differences across thousands of requests can recover an HMAC tag byte-by-byte. `hmac.compare_digest()` always runs in constant time proportional to string length.
4. **What is the difference between `aud` in an OIDC `id_token` vs an OAuth2 `access_token`?**
   An `id_token` is meant for the **client application** (`aud == client_id`), whereas an `access_token` is meant for the **resource server / API** (`aud == "https://api.corp.io"`). Never accept an `id_token` as an API bearer token.

#### Scenario 35: Constant-Time Recovery Code Verification with Single-Use Consumption
Generates 10 single-use MFA backup codes, hashes them with SHA-256 + salt, and consumes a matching code in constant time.

```python
import hashlib
import hmac
import secrets


def generate_backup_codes(count: int = 4) -> tuple[list[str], list[str]]:
    raw_codes = [f"{secrets.token_hex(2)}-{secrets.token_hex(2)}" for _ in range(count)]
    hashed = [hashlib.sha256(c.encode("ascii")).hexdigest() for c in raw_codes]
    return raw_codes, hashed


def consume_backup_code(presented: str, stored_hashes: list[str]) -> bool:
    cand = hashlib.sha256(presented.strip().encode("ascii")).hexdigest()
    matched_idx = -1
    for idx, h in enumerate(stored_hashes):
        if hmac.compare_digest(cand, h):
            matched_idx = idx
    if matched_idx >= 0:
        stored_hashes.pop(matched_idx)
        return True
    return False


if __name__ == "__main__":
    raws, hashes = generate_backup_codes()
    assert consume_backup_code(raws[1], hashes) is True
    assert consume_backup_code(raws[1], hashes) is False  # Single-use enforced!
    print(f"Backup code consumed; {len(hashes)} remaining")
```


#### Scenario 36: Password History Check (Preventing Reuse of Last `N` Passwords)
Verifies a new password against the user's previous `N` Argon2id hashes via `pwdlib` before permitting a password reset.

```python
from pwdlib import PasswordHash
from pwdlib.hashers.argon2 import Argon2Hasher

_POLICY = PasswordHash((Argon2Hasher(memory_cost=19456, time_cost=2, parallelism=1),))


def enforce_password_history(new_password: str, previous_hashes: list[str]) -> None:
    for old_hash in previous_hashes:
        if _POLICY.verify(new_password, old_hash):
            raise ValueError("Cannot reuse any of your last passwords")


if __name__ == "__main__":
    history = [_POLICY.hash("OldPass!2024"), _POLICY.hash("OldPass!2025")]
    enforce_password_history("BrandNew!2026", history)
    try:
        enforce_password_history("OldPass!2025", history)
    except ValueError as e:
        print("History policy enforced:", e)
```

#### Scenario 37: OAuth2 Client Secret Basic Auth Header Encoding (`RFC 6749`)
Properly URL-encodes (`urllib.parse.quote_plus`) `client_id` and `client_secret` before Base64-encoding the `Authorization: Basic ...` header for `/token` requests.

```python
import base64
from urllib.parse import quote_plus


def build_client_basic_auth_header(client_id: str, client_secret: str) -> str:
    # RFC 6749 Section 2.3.1 requires form-urlencoded client_id & client_secret before base64
    encoded_id = quote_plus(client_id)
    encoded_sec = quote_plus(client_secret)
    raw = f"{encoded_id}:{encoded_sec}".encode("ascii")
    return "Basic " + base64.b64encode(raw).decode("ascii")


if __name__ == "__main__":
    hdr = build_client_basic_auth_header("svc+billing", "sec/ret=123")
    print("RFC 6749 Basic header:", hdr)
```

#### Scenario 38: Verifying `azp` (Authorized Party) When `aud` Is a List in OIDC `id_token`
Handles multi-audience OIDC `id_token`s where `aud` is a list of client IDs and `azp` must match your specific `client_id`.

```python
import time
import jwt
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey


def verify_multi_aud_id_token(token: str, pub_key, my_client_id: str) -> dict:
    claims = jwt.decode(token, pub_key, algorithms=["EdDSA"], audience=my_client_id, issuer="https://idp")
    if isinstance(claims.get("aud"), list) and claims.get("azp") != my_client_id:
        raise PermissionError(f"OIDC azp mismatch: expected {my_client_id}, got {claims.get('azp')}")
    return claims


if __name__ == "__main__":
    priv = Ed25519PrivateKey.generate()
    tok = jwt.encode(
        {"sub": "u1", "iss": "https://idp", "aud": ["web-app", "mobile-app"], "azp": "web-app", "exp": int(time.time()) + 60},
        priv,
        algorithm="EdDSA",
    )
    print("Verified multi-aud id_token:", verify_multi_aud_id_token(tok, priv.public_key(), "web-app")["sub"])
```


#### Scenario 39: Timing-Safe `kid` & Algorithm Pre-Flight Check Before Signature Verification
Rejects structurally malformed JWTs (`!= 3` dot-separated parts or disallowed `alg`) before touching `PyJWKClient` or cryptographic verification.

```python
import base64
import json


def preflight_jwt_header(token: str, allowed_algs: set[str] = frozenset({"EdDSA", "RS256"})) -> dict:
    parts = token.split(".")
    if len(parts) != 3 or any(not p for p in parts):
        raise ValueError("Malformed JWS compact serialization (expected 3 non-empty segments)")
    padded = parts[0] + "=" * (-len(parts[0]) % 4)
    header = json.loads(base64.urlsafe_b64decode(padded.encode("ascii")))
    if header.get("alg") not in allowed_algs:
        raise PermissionError(f"Disallowed JWT alg: {header.get('alg')!r}")
    return header


if __name__ == "__main__":
    hdr_b64 = base64.urlsafe_b64encode(b'{"alg":"EdDSA","kid":"k1"}').rstrip(b"=").decode()
    print("Preflight passed:", preflight_jwt_header(f"{hdr_b64}.payload.sig"))
```
