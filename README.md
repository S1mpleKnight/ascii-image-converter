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

`POST /api/export` takes the same multipart fields as convert, plus optional `format` (`jpeg`, `png`, `gif`, `bmp`, `tiff`, `webp`). If `format` is omitted, JPEG/PNG/GIF/BMP/TIFF/WebP keep the uploaded type; HEIC, AVIF, and SVG default to PNG. WebP uses FFmpeg with libwebp when `ffmpeg` is on PATH; otherwise the service uses the bundled `sober-imageio-webp` writer.

`POST /api/convert-video` needs `ffmpeg` and `ffprobe` on `PATH`, or the commands set by `ascii.ffmpeg.command` and `ascii.ffprobe.command`. The Docker image installs the distribution `ffmpeg` package. Without those binaries image conversion still works, and video conversion returns Problem Details that FFmpeg is unavailable.

Start the frontend from `ascii-converter-front` with `npm run dev`. The page opens at `http://localhost:5173`.

Spring Boot generated notes: [HELP.md](HELP.md).

Reports on the conversion algorithm, libraries, formats, and terms: [docs/reports/](docs/reports/README.md).
