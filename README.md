# ascii-image-converter

HTTP API that converts images to ASCII art.

Frontend: neighboring repository `ascii-converter-front`.
Image export: neighboring repository `file-management-service`.

## Run

Conversion needs this API and the frontend running. Image export also needs Kafka and `file-management-service`.

From this repository, start the API with Docker Compose. Clone `file-management-service` as a sibling first. Set `ASCII_EXPORT_HMAC_SECRET` and `FILE_MANAGEMENT_INTERNAL_TOKEN` to the same secrets on this API and on `file-management-service`. Compose keeps file-management on internal port 8081 and does not publish that port. On Windows PowerShell, if `docker` is not on PATH:

```powershell
$env:Path = "C:\Program Files\Docker\Docker\resources\bin;" + $env:Path
$env:ASCII_EXPORT_HMAC_SECRET = "replace-with-a-32-character-secret"
$env:FILE_MANAGEMENT_INTERNAL_TOKEN = "replace-with-a-long-random-secret"
docker compose up --build
```

The API listens at `http://localhost:8080`. Compose also starts Kafka on the Compose network (not published to the host) and `file-management` (internal port 8081) and runs the API with the `kafka` profile. The API waits until `file-management` reports healthy on `GET /health`. The converter sends `X-Internal-Token` when it reads `GET /internal/exports/{exportJobId}/file`.

A local alternative is `.\gradlew.bat bootRun` on Windows, or `./gradlew bootRun`. That needs JDK 25 and binds the API to `127.0.0.1:8080`. `bootRun` already passes `--enable-native-access=ALL-UNNAMED` for HEIC/AVIF. Without the `kafka` profile the convert job queue stays in process, and image export is unavailable. Image export with a local `file-management-service` also needs the same `FILE_MANAGEMENT_INTERNAL_TOKEN` on both processes.

`POST /api/convert` stays synchronous. `POST /api/convert/jobs` accepts a job and returns 202 `{ jobId, accessToken, status }`. `GET /api/convert/jobs/{jobId}` returns the status and, when ready, the ASCII result. That GET requires header `X-Job-Access-Token` with the convert `accessToken`. A missing or wrong token returns the same 404 Problem Details as an unknown job. A successful convert job keeps the ASCII sheet, width, height, background, algorithm, and original upload filename for 15 minutes.

The converter runs one convert at a time. The in-process wait queue holds 16 pending job ids. Live convert jobs and live export jobs are each capped at 32. Convert jobs also keep at most 128 MiB of upload bytes; a finished job drops its upload. A full queue, a busy synchronous convert, or a full store returns HTTP 409 Problem Details with code `queue-full` or `store-full`. Exporting an unfinished convert job, or fetching an unfinished export file, returns HTTP 409 with code `convert-job-not-ready` or `export-not-ready`. Kafka send timeout stays HTTP 503.

After a convert job succeeds, the page starts export with `POST /api/export/jobs` and JSON `{ "convertJobId", "format" }`, plus header `X-Job-Access-Token` set to the convert `accessToken`. `format` is `jpeg`, `png`, `gif`, `bmp`, `tiff`, or `webp`. The response is 202 `{ exportJobId, accessToken, status }`. `GET /api/export/jobs/{exportJobId}` returns `QUEUED`, `RUNNING`, `SUCCEEDED`, or `FAILED`, plus `problem` on failure. `GET /api/export/jobs/{exportJobId}/file` returns the image bytes when the job has succeeded. Both export GETs require `X-Job-Access-Token` with the export `accessToken`. The converter publishes the sheet to Kafka topic `ascii.export.jobs`, including `createdAt` and that export `accessToken`; `file-management-service` rasterizes it and stores the file. Image bytes stay off Kafka. Export jobs also expire after 15 minutes. Each job carries an HMAC-SHA256 header `ascii-export-hmac`. Set `ASCII_EXPORT_HMAC_SECRET` to the same value of at least 32 characters in the converter and in file-management. File-management skips a job whose `createdAt` is older than that TTL. Kafka topics keep records for 30 minutes. When a converter export job expires, the converter deletes the matching file in file-management so leftover files do not keep the remote store full.

Start the frontend from `ascii-converter-front` with `npm run dev`. The page opens at `http://localhost:5173`.

## Home server

Linux is the usual home-server target. The same Compose files work with Docker Compose v2 on Windows. Clone three repositories as siblings: `ascii-image-converter`, `ascii-converter-front`, and `file-management-service`.

From `ascii-image-converter`:

```bash
docker compose -f compose.yaml -f compose.home.yaml up --build -d
```

Or use `./deploy/home-up.sh`. Stop with `./deploy/home-down.sh` or:

```bash
docker compose -f compose.yaml -f compose.home.yaml down
```

On Windows PowerShell:

```powershell
$env:Path = "C:\Program Files\Docker\Docker\resources\bin;" + $env:Path
.\deploy\home-up.ps1
```

The home stack keeps Kafka, the API, and file-management on the Compose network. The only published port is the frontend: `0.0.0.0:80` by default. Open `http://<server-ip>/`. The page and `/api` share that origin.

Copy `.env.example` to `.env` to change the bind address or port, for example `HTTP_PORT=8088` if port 80 is taken. Put `ASCII_EXPORT_HMAC_SECRET` and `FILE_MANAGEMENT_INTERNAL_TOKEN` in the environment or in `.env`; do not commit those values. HTTPS, a domain name, and host firewall rules are left to the server.

Local development still uses `docker compose up --build` and keeps the API on `127.0.0.1:8080`.

Spring Boot generated notes: [HELP.md](HELP.md).

Reports on the conversion algorithm, libraries, formats, and terms: [docs/reports/](docs/reports/README.md).
