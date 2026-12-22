# ascii-image-converter

HTTP API that converts images to ASCII art.

Frontend: neighboring repository `ascii-converter-front`.

## Run

Conversion needs both this API and the frontend running.

From this repository, start the API with Docker Compose. On Windows PowerShell, if `docker` is not on PATH:

```powershell
$env:Path = "C:\Program Files\Docker\Docker\resources\bin;" + $env:Path
docker compose up --build
```

The API listens at `http://localhost:8080`. Compose also starts Kafka and runs the API with the `kafka` profile.

A local alternative is `.\gradlew.bat bootRun` on Windows, or `./gradlew bootRun`. That needs JDK 25 and binds the API to `127.0.0.1:8080`. `bootRun` already passes `--enable-native-access=ALL-UNNAMED` for HEIC/AVIF. Without the `kafka` profile the job queue stays in process.

`POST /api/convert` stays synchronous. `POST /api/convert/jobs` accepts a job; `GET /api/convert/jobs/{jobId}` returns the status and, when ready, the ASCII result.

`POST /api/export` takes the same multipart fields as convert, plus optional `format` (`jpeg`, `png`, `gif`, `bmp`, `tiff`, `webp`). If `format` is omitted, JPEG/PNG/GIF/BMP/TIFF/WebP keep the uploaded type; HEIC, AVIF, and SVG default to PNG. WebP uses FFmpeg with libwebp when `ffmpeg` is on PATH; otherwise the service uses the bundled `sober-imageio-webp` writer. The Docker image installs the distribution `ffmpeg` package so WebP export can use libwebp.

Start the frontend from `ascii-converter-front` with `npm run dev`. The page opens at `http://localhost:5173`.

## Home server

Linux is the usual home-server target. The same Compose files work with Docker Compose v2 on Windows. Clone both repositories as siblings: `ascii-image-converter` and `ascii-converter-front`.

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

The home stack keeps Kafka and the API on the Compose network. The only published port is the frontend: `0.0.0.0:80` by default. Open `http://<server-ip>/`. The page and `/api` share that origin.

Copy `.env.example` to `.env` to change the bind address or port, for example `HTTP_PORT=8088` if port 80 is taken. There are no secrets in these files. HTTPS, a domain name, and host firewall rules are left to the server.

Local development still uses `docker compose up --build` and keeps the API on `127.0.0.1:8080`.

Spring Boot generated notes: [HELP.md](HELP.md).

Reports on the conversion algorithm, libraries, formats, and terms: [docs/reports/](docs/reports/README.md).
