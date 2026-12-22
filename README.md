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

The API listens at `http://localhost:8080`.

A local alternative is `.\gradlew.bat bootRun` on Windows, or `./gradlew bootRun`. That needs JDK 25.

Start the frontend from `ascii-converter-front` with `npm run dev`. The page opens at `http://localhost:5173`.

Spring Boot generated notes: [HELP.md](HELP.md).

Reports on the conversion algorithm, libraries, formats, and terms: [docs/reports/](docs/reports/README.md).
