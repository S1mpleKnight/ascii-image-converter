# Docker

Дата проверки: 22 декабря 2026.

Стек этого репозитория: `Dockerfile`, `.dockerignore`, `compose.yaml`, `compose.home.yaml`. Образ собирает API на Eclipse Temurin 25.

## Официальные практики сборки

Документация Docker рекомендует:

- multi-stage build: стадия сборки отдельно, в финальный образ попадает только то, что нужно для запуска;
- именовать стадии через `AS` и копировать артефакт через `COPY --from=<stage>`;
- минимальный базовый образ из доверенного источника; для сборки можно взять JDK, для запуска — более узкий runtime;
- `.dockerignore`, чтобы в контекст не попадали лишние файлы;
- закреплять версию базового образа; для полной неизменности — digest;
- пересобирать образы, чтобы подтянуть обновления базового слоя;
- инструкцию `USER`, если сервис может работать без root; явный UID/GID, если номер важен;
- не ставить `sudo` в образ без необходимости.

## Как устроен текущий Dockerfile

- стадия `build` на `eclipse-temurin:25-jdk` собирает `bootJar` через wrapper;
- финальная стадия на `eclipse-temurin:25-jre` копирует jar;
- процесс работает от пользователя `app` с uid/gid 10001;
- порт 8080;
- JVM стартует с `--enable-native-access=ALL-UNNAMED`, домашний каталог `/app` доступен пользователю `app` на запись, чтобы libheif-ffm мог извлечь native в `/app/.cache`.

Документация Docker: публиковать порт контейнера небезопасно по умолчанию, потому что без адреса хоста порт открывается на всех интерфейсах. Порт, который нужен только соседним контейнерам, на хост не публикуют: сервисы ходят друг к другу по имени в сети Compose. Если порт всё же нужен процессу на этой машине, его привязывают к `127.0.0.1`.

`compose.yaml` публикует только API на `127.0.0.1:8080`, чтобы локальный Vite проксировал `/api` на этот адрес. Один брокер Kafka `apache/kafka:4.4.0` слушает `kafka:19092` внутри сети Compose и на хост не публикуется. Рядом собирается `file-management` из соседнего `file-management-service` на внутреннем порту 8081, без публикации на хост. У `file-management` есть healthcheck: bash открывает TCP на 8081 и читает `GET /health`; сервис считается healthy после того, как HTTP отвечает 200, то есть listener Kafka уже вступил в группу. API в compose работает с профилем `kafka`, ждёт `file-management` с `condition: service_healthy` и ходит в него по `http://file-management:8081`. Образ JRE не содержит curl и wget, поэтому проверка использует bash `/dev/tcp`, как healthcheck API в `compose.home.yaml`. Оба сервиса получают `ASCII_EXPORT_HMAC_SECRET` и `FILE_MANAGEMENT_INTERNAL_TOKEN` из окружения; конвертер передаёт внутренний токен в заголовке `X-Internal-Token`. Значения в репозиторий не кладут. Этот файл остаётся локальным стеком: `docker compose up --build`. Привязка API к localhost оставляет порт доступным процессам на той же машине; на общем хосте поднимайте домашний overlay, где API тоже не публикуется.

`compose.home.yaml` — overlay для домашнего сервера. Он снимает публикацию порта API через `!reset []`, не публикует порты Kafka и file-management, добавляет сервис `web` из соседнего `ascii-converter-front` и публикует только `${HTTP_BIND:-0.0.0.0}:${HTTP_PORT:-80}`. Overlay также задаёт API `ASCII_CORS_TRUST_FORWARDED_HEADERS=true`, чтобы CORS учитывал `X-Forwarded-Host` и `X-Forwarded-Proto` от nginx. Браузер открывает одну точку входа; nginx отдаёт статику и проксирует `/api` на API. Команда: `docker compose -f compose.yaml -f compose.home.yaml up --build -d`. Нужен Docker Compose v2 с поддержкой `!reset`.

`.dockerignore` исключает `.git`, `.gradle`, `build`, файлы IDE и `HELP.md`.

Не копируйте в образ секреты и локальные каталоги сборки. `.env` не коммитьте; безопасные значения по умолчанию лежат в `.env.example`. Команды запуска для Windows и домашнего сервера описаны в корневом README.

## Источники

- Building best practices: https://docs.docker.com/build/building/best-practices/
- Multi-stage builds: https://docs.docker.com/build/building/multi-stage/
- Port publishing and mapping: https://docs.docker.com/engine/network/port-publishing/
- Networking in Compose: https://docs.docker.com/compose/how-tos/networking/
- Merge Compose files, `!reset`: https://docs.docker.com/reference/compose-file/merge/
