# Web2APK Pro Isolated Build Backend

Standalone authenticated build worker that compiles imported HTML/CSS/JS websites and WebView configurations into genuine signed Android **APK** and **AAB** packages using **JDK 17**, **Gradle 8.11.1**, **Android SDK 35** (`build-tools;35.0.0` including `apksigner` & `zipalign`), `jarsigner`, and **Google Bundletool 1.17.2**.

## Host / Cloud Platform Requirements
- **Minimum RAM**: **4 GB RAM** (Gradle JVM + Kotlin daemon + AAPT2 peak around 2–3 GB)
- **Recommended CPU**: 2+ vCPU
- **Storage**: At least **8 GB free disk** (Docker image ~2.5 GB + Gradle dependency cache + job artifacts)
- **Network**: Outbound HTTPS on first Gradle run to fetch AndroidX artifacts from `dl.google.com` & `repo.maven.apache.org`
- **Compatible Cloud Hosts**: Any Docker container platform with >=4 GB RAM (Railway, Render Standard/Pro, Fly.io `performance-2x` / 4GB+, Cloud Run 4GiB, AWS ECS, DigitalOcean Droplet / App Platform, VPS)

## Quick Start (Docker)
```bash
docker build -t web2apk-build-backend ./build-backend

docker run -d \
  --name web2apk-worker \
  -p 8787:8787 \
  -e BUILD_BACKEND_TOKEN="your-long-random-secret-token" \
  -e MAX_CONCURRENT_BUILDS=1 \
  -e BUILD_TIMEOUT_MS=300000 \
  web2apk-build-backend
```

## Environment Variables
| Variable | Required | Default | Purpose |
|---|---|---|---|
| `BUILD_BACKEND_TOKEN` | **Yes** | `""` | Shared Bearer auth token (must match `BUILD_BACKEND_TOKEN` in AI Studio Secrets) |
| `PORT` | No | `8787` | HTTP listen port |
| `BUILD_TIMEOUT_MS` | No | `300000` | Per-job Gradle/signing timeout (ms) |
| `MAX_CONCURRENT_BUILDS` | No | `1` | Max parallel Gradle builds (keep `1` on 4 GB hosts to avoid OOM) |
| `JOB_TTL_MS` | No | `86400000` | Retention window before finished job workspaces expire (24h) |
| `JOBS_ROOT` | No | `/tmp/web2apk-jobs` | Isolated directory for per-build workspaces and artifacts |
| `RELEASE_KEYSTORE_PATH` | Optional | `""` | Path inside container to release `.jks`/`.keystore` for `signed_release` |
| `RELEASE_KEYSTORE_PASS` | Optional | `""` | Keystore password (passed via env vars to `apksigner`/`jarsigner`, never CLI args) |
| `RELEASE_KEY_ALIAS` | Optional | `""` | Signing key alias |
| `RELEASE_KEY_PASS` | Optional | `RELEASE_KEYSTORE_PASS` | Key password |

## API Endpoints
- `GET /healthz` — Unauthenticated container health probe (`{ ok: true, status: "healthy" }`)
- `GET /api/health` — Authenticated readiness probe returning SDK path, active/queued job counts, and detected tools (`gradle`, `apksigner`, `zipalign`, `jarsigner`, `bundletool`)
- `POST /api/builds` — Authenticated `multipart/form-data` endpoint (`config` JSON, `workspace_zip` <= 50 MB, optional `app_icon` PNG/JPG/WEBP); returns HTTP `202` with `{ id, status, progress, logs, artifacts }`
- `GET /api/builds/:id` — Authenticated polling endpoint returning live build stage (`queued`, `preparing`, `compiling`, `signing`, `succeeded`, `failed`), percentage, logs, and artifact SHA-256/byte sizes
- `GET /api/builds/:id/artifact?type=apk|aab` — Authenticated binary download stream for generated APK or AAB
