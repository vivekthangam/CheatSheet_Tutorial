[🏠 Back to Home](../README.md)

# 🛠️ Helm 3 Production Troubleshooting & Fix Guide

> **A Senior SRE / Platform Engineer's Playbook** for diagnosing and recovering broken Helm 3 releases, corrupted state Secrets, CRD ownership conflicts, Go template nil-pointer panics, hook deadlocks, OCI registry auth failures, and RBAC blocks in production Kubernetes clusters.

---

## 📋 Table of Contents
1. [How Helm 3 Stores State (Mental Model)](#1-how-helm-3-stores-state-mental-model)
2. [Fix 1: Stuck `pending-upgrade`, `pending-install`, and `pending-rollback` Releases](#2-fix-1-stuck-pending-upgrade--pending-install--pending-rollback)
3. [Fix 2: Secret / ConfigMap Release State Recovery (Decode, Patch, Re-encode)](#3-fix-2-secret--configmap-release-state-recovery)
4. [Fix 3: CRD Ownership & Upgrade Conflicts (`crds/` vs Templates)](#4-fix-3-crd-ownership--upgrade-conflicts)
5. [Fix 4: Go Template Nil-Pointer & YAML Indentation Errors](#5-fix-4-go-template-nil-pointer--yaml-indentation-errors)
6. [Fix 5: Hook Deadlocks (`pre-upgrade`, `post-install`, Stuck Jobs)](#6-fix-5-hook-deadlocks)
7. [Fix 6: Atomic Rollback, `--cleanup-on-fail` & Safe Upgrades](#7-fix-6-atomic-rollback--safe-upgrades)
8. [Fix 7: OCI Registry Authentication Failures (ECR, GHCR, Harbor)](#8-fix-7-oci-registry-authentication-failures)
9. [Fix 8: RBAC Permission Errors (Namespace vs Cluster-Scoped)](#9-fix-8-rbac-permission-errors)
10. [Fix 9: `helm diff`, `--dry-run`, `helm template --debug` & `--validate`](#10-fix-9-helm-diff--dry-run-debugging)

---

## 1. How Helm 3 Stores State (Mental Model)

Unlike Helm 2 (Tiller), **Helm 3 is a pure client-side CLI**. All release state lives inside Kubernetes `Secret` objects (default driver) or `ConfigMap` objects in the **target release namespace**:

```text
Namespace: payments-prod
└── Secret: sh.helm.release.v1.payments-api.v14
    ├── labels:
    │   ├── owner: helm
    │   ├── name: payments-api
    │   ├── version: "14"
    │   └── status: deployed | superseded | failed | pending-install | pending-upgrade | pending-rollback
    └── data.release:
        └── base64( base64( gzip( JSON_release_object ) ) )   <-- Double base64-encoded!
```

> **Key Insight**: A Helm `Secret` is double base64-encoded (`Secret.data.release` is base64-encoded by Kubernetes, and the inner Helm payload is *also* base64-encoded gzipped JSON).

---

## 2. Fix 1: Stuck `pending-upgrade` / `pending-install` / `pending-rollback`

### Symptom
```text
Error: UPGRADE FAILED: another operation (install/upgrade/rollback) is in progress
```
This happens when a CI/CD runner (GitHub Actions, ArgoCD, GitLab Runner) is killed (`SIGKILL` / OOM / runner timeout) mid-deployment, leaving the latest revision Secret stuck in `status=pending-upgrade`.

### Diagnosis
```bash
helm history <release-name> -n <namespace>
kubectl get secrets -n <namespace> -l owner=helm,name=<release-name>
```

### Safe Resolution Path
1. **Case A — Previous revision was `deployed` (e.g., v13 `deployed`, v14 `pending-upgrade`)**:
   Roll back cleanly to the last known good revision:
   ```bash
   helm rollback <release-name> 13 -n <namespace> --wait --timeout 5m
   ```
2. **Case B — `helm rollback` also refuses or `pending-install` on v1**:
   - For **`pending-install` on v1**: Delete the release Secret (or `helm uninstall`) and clean up orphaned resources:
     ```bash
     helm uninstall <release-name> -n <namespace>
     # If uninstall fails because status is pending-install:
     kubectl delete secret sh.helm.release.v1.<release-name>.v1 -n <namespace>
     ```
   - For **`pending-upgrade` when you cannot roll back**: Patch the stuck revision's status label from `pending-upgrade` to `failed` (or delete the incomplete `v14` Secret if v13 is `deployed` and you want v13 to be active again). **Never delete the only `deployed` revision!**

---

## 3. Fix 2: Secret / ConfigMap Release State Recovery

When a release Secret has corrupted metadata, wrong `status`, or an immutable field conflict inside stored state, you can inspect and repair the release object directly.

### Step 1: Decode the Release Secret
```bash
NAMESPACE="payments-prod"
RELEASE="payments-api"
REV="14"

kubectl get secret "sh.helm.release.v1.${RELEASE}.v${REV}" -n "$NAMESPACE" \
  -o jsonpath='{.data.release}' | base64 -d | base64 -d | gunzip > release_v${REV}.json

# Inspect status, chart version, and rendered manifest
jq '{name, version, info}' release_v${REV}.json
```

### Step 2: Patch the Release Status (e.g., `pending-upgrade` -> `failed`)
```bash
# Back up first!
kubectl get secret "sh.helm.release.v1.${RELEASE}.v${REV}" -n "$NAMESPACE" -o yaml > backup_v${REV}.yaml

# Update JSON status inside the payload
jq '.info.status = "failed"' release_v${REV}.json > release_v${REV}_fixed.json

# Re-encode (gzip -> base64 single-line; Kubernetes Secret stringData or data handles outer base64)
NEW_PAYLOAD=$(gzip -c release_v${REV}_fixed.json | base64 -w 0)

kubectl patch secret "sh.helm.release.v1.${RELEASE}.v${REV}" -n "$NAMESPACE" \
  --type='merge' \
  -p "{\"metadata\":{\"labels\":{\"status\":\"failed\"}},\"data\":{\"release\":\"$(printf '%s' "$NEW_PAYLOAD" | base64 -w 0)\"}}"
```

> **ConfigMap Driver**: If your cluster uses `--driver=configmap` (`HELM_DRIVER=configmap`), replace `secret` with `configmap` in the commands above.

---

## 4. Fix 3: CRD Ownership & Upgrade Conflicts

### Why CRDs Break in Helm 3
1. Helm 3's `crds/` folder **only installs CRDs on `helm install`** — it **never upgrades or deletes** CRDs during `helm upgrade` or `helm uninstall`.
2. If a CRD already exists in the cluster (installed manually or by another release), `helm install` fails with:
   ```text
   Error: INSTALLATION FAILED: rendered manifests contain a resource that already exists. Unable to continue with install: CustomResourceDefinition "certificates.cert-manager.io" in namespace "" exists and cannot be imported into the current release: invalid ownership metadata; label validation error: missing key "app.kubernetes.io/managed-by": must be set to "Helm"
   ```

### Fix A: Adopt Existing CRDs into a Helm Release
Add the required Helm ownership labels and annotations to the existing CRD:
```bash
CRD="certificates.cert-manager.io"
RELEASE="cert-manager"
NS="cert-manager"

kubectl label crd "$CRD" app.kubernetes.io/managed-by=Helm --overwrite
kubectl annotate crd "$CRD" \
  meta.helm.sh/release-name="$RELEASE" \
  meta.helm.sh/release-namespace="$NS" \
  --overwrite
```

### Fix B: Upgrade CRDs Safely Without Deleting Custom Resources
Never `kubectl delete crd` in production (it cascades and deletes every Custom Resource instance!). Instead:
```bash
# 1. Keep CRDs protected from accidental helm uninstall
# Annotate in template: "helm.sh/resource-policy": keep

# 2. Upgrade CRDs using Server-Side Apply (avoids 262KB annotation limit!)
kubectl apply --server-side --force-conflicts -f charts/mychart/crds/

# 3. Then run helm upgrade skipping crds/
helm upgrade <release> charts/mychart -n <ns> --skip-crds
```

---

## 5. Fix 4: Go Template Nil-Pointer & YAML Indentation Errors

### 5.1 Nil-Pointer Panics
```text
Error: template: app/templates/deployment.yaml:42:18: executing "app/templates/deployment.yaml" at <.Values.ingress.tls.secretName>: nil pointer evaluating interface {}.tls
```
If `.Values.ingress` is `nil` or omitted in `values-prod.yaml`, accessing `.Values.ingress.tls.secretName` crashes.

**Fixes:**
```yaml
# Pattern 1: Guard every level with `if`
{{- if and .Values.ingress .Values.ingress.tls .Values.ingress.tls.secretName }}
secretName: {{ .Values.ingress.tls.secretName }}
{{- end }}

# Pattern 2: Use Sprig's `dig` (safe nested lookup with default)
secretName: {{ dig "ingress" "tls" "secretName" "default-tls" .Values.AsMap }}

# Pattern 3: Use `default dict` for intermediate maps
{{- $tls := (.Values.ingress | default dict).tls | default dict }}
secretName: {{ $tls.secretName | default "default-tls" }}
```

### 5.2 YAML Indentation Errors (`indent` vs `nindent` & `toYaml`)
`indent 8` indents the current line (often breaking key:value alignment). **`nindent 8` emits a newline first**, then indents every line by 8 spaces.

```yaml
# WRONG: puts 8 spaces after `resources:` on the same line or misaligns first key
resources: {{ toYaml .Values.resources | indent 10 }}

# RIGHT: newline + 10 spaces
resources:
  {{- toYaml .Values.resources | nindent 10 }}
```

### 5.3 Rendering Dynamic Values Inside `values.yaml` (`tpl`)
If a user passes `extraEnv: "https://{{ .Release.Name }}.internal"` in `values.yaml`, `{{ .Values.extraEnv }}` outputs literal braces unless wrapped with `tpl`:
```yaml
value: {{ tpl .Values.extraEnv . | quote }}
```

---

## 6. Fix 5: Hook Deadlocks

### Symptom
```text
Error: UPGRADE FAILED: pre-upgrade hooks failed: timed out waiting for the condition
```
A `Job` annotated with `"helm.sh/hook": pre-upgrade` failed (e.g., DB migration crash, `ImagePullBackOff`) and remains in the cluster. On the next `helm upgrade`, Helm cannot create a `Job` with the same name or waits forever.

### Root Cause & Fix
Always define **`helm.sh/hook-delete-policy`**:
```yaml
metadata:
  name: {{ include "app.fullname" . }}-db-migrate
  annotations:
    "helm.sh/hook": pre-upgrade,pre-install
    "helm.sh/hook-weight": "-5"
    # Deletes previous hook Job BEFORE creating the new one (prevents AlreadyExists deadlock)
    "helm.sh/hook-delete-policy": before-hook-creation,hook-succeeded
```

**Unsticking a deadlocked cluster right now:**
```bash
# Inspect failing hook pod logs
kubectl get jobs,pods -n <ns> -l app.kubernetes.io/instance=<release>
kubectl logs job/<hook-job-name> -n <ns>

# Delete the stuck hook Job so the next upgrade/rollback can proceed
kubectl delete job <hook-job-name> -n <ns>
```

---

## 7. Fix 6: Atomic Rollback & Safe Upgrades

Never run bare `helm upgrade` in production CI/CD. Use `--atomic` and `--cleanup-on-fail`:

```bash
helm upgrade --install payments-api oci://registry.example.com/charts/payments-api \
  --version 2.4.1 \
  --namespace payments-prod \
  --create-namespace \
  --values values-prod.yaml \
  --atomic \
  --cleanup-on-fail \
  --timeout 5m0s
```

- **`--atomic`**: Automatically sets `--wait`; if any Pod/Job fails readiness within `--timeout`, Helm **automatically rolls back** to the previous `deployed` revision.
- **`--cleanup-on-fail`**: Deletes newly created resources from the failed revision that didn't exist in the previous revision.

---

## 8. Fix 7: OCI Registry Authentication Failures

### Symptoms
- `Error: failed to authorize: failed to fetch oauth token: unexpected status: 401 Unauthorized`
- `Error: pull access denied, repository does not exist or may require authorization`

### Fixes by Registry
1. **AWS ECR (Tokens expire every 12 hours!)**:
   ```bash
   aws ecr get-login-password --region us-east-1 | \
     helm registry login --username AWS --password-stdin 123456789012.dkr.ecr.us-east-1.amazonaws.com
   ```
2. **GitHub Container Registry (GHCR)**:
   ```bash
   echo "$GITHUB_PAT" | helm registry login ghcr.io -u <github-user> --password-stdin
   ```
3. **Private Harbor / Self-Signed TLS**:
   ```bash
   helm registry login harbor.internal.corp --username robot\$ci --password-stdin --ca-file /etc/ssl/certs/corp-ca.crt
   ```
4. **Verify cached credentials**:
   Check `~/.config/helm/registry/config.json` (Linux/macOS) or `%APPDATA%\helm\registry\config.json` (Windows). If stale, run `helm registry logout <registry>` and re-login.

---

## 9. Fix 8: RBAC Permission Errors

### Symptom
```text
Error: UPGRADE FAILED: secrets is forbidden: User "system:serviceaccount:ci:deployer" cannot create resource "secrets" in API group "" in the namespace "payments-prod"
```

### Diagnosis & Fix
Even if a chart only deploys `Deployment` and `Service`, **Helm itself** needs permissions in the target namespace to read/write its `sh.helm.release.v1.*` Secrets:

```yaml
# Minimum Namespace Role for a Helm CI/CD ServiceAccount
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: helm-deployer
  namespace: payments-prod
rules:
  - apiGroups: [""]
    resources: ["secrets", "configmaps", "services", "serviceaccounts", "pods"]
    verbs: ["get", "list", "watch", "create", "update", "patch", "delete"]
  - apiGroups: ["apps"]
    resources: ["deployments", "replicasets", "statefulsets"]
    verbs: ["get", "list", "watch", "create", "update", "patch", "delete"]
```
*(If the chart creates `ClusterRole`, `ClusterRoleBinding`, `IngressClass`, or `CRD`s, the deployer ServiceAccount also needs a `ClusterRoleBinding`.)*

---

## 10. Fix 9: `helm diff`, `--dry-run` & Debug Workflows

Always preview rendered YAML and live cluster diffs before mutating production:

```bash
# 1. Local template rendering + lint (catches nil-pointers & YAML syntax offline)
helm lint ./charts/payments-api -f values-prod.yaml
helm template payments-api ./charts/payments-api -f values-prod.yaml --debug > rendered.yaml

# 2. Server-side dry-run (validates against Kubernetes API schema & admission webhooks without persisting)
helm upgrade --install payments-api ./charts/payments-api \
  -n payments-prod -f values-prod.yaml \
  --dry-run=server --debug

# 3. Live diff using helm-diff plugin (shows exact line-by-line changes vs deployed release)
helm plugin install https://github.com/databus23/helm-diff
helm diff upgrade payments-api ./charts/payments-api -n payments-prod -f values-prod.yaml --allow-unreleased
```
