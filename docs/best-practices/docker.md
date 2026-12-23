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

`compose.yaml` публикует API на `127.0.0.1:8080` и поднимает один брокер Kafka `apache/kafka:4.4.0` на `127.0.0.1:9092`. Рядом собирается `file-management` из соседнего `file-management-service` на внутреннем порту 8081, без публикации на хост. У `file-management` есть healthcheck: bash открывает TCP на 8081 и читает `GET /health`; сервис считается healthy после того, как HTTP отвечает 200, то есть listener Kafka уже вступил в группу. API в compose работает с профилем `kafka`, ждёт `file-management` с `condition: service_healthy` и ходит в него по `http://file-management:8081`. Образ JRE не содержит curl и wget, поэтому проверка использует bash `/dev/tcp`, как healthcheck API в `compose.home.yaml`. Этот файл остаётся локальным стеком: `docker compose up --build`.

`compose.home.yaml` — overlay для домашнего сервера. Он снимает публикацию портов API и Kafka через `!reset []`, не публикует порты file-management, добавляет сервис `web` из соседнего `ascii-converter-front` и публикует только `${HTTP_BIND:-0.0.0.0}:${HTTP_PORT:-80}`. Браузер открывает одну точку входа; nginx отдаёт статику и проксирует `/api` на API. Команда: `docker compose -f compose.yaml -f compose.home.yaml up --build -d`. Нужен Docker Compose v2 с поддержкой `!reset`.

`.dockerignore` исключает `.git`, `.gradle`, `build`, файлы IDE и `HELP.md`.

Не копируйте в образ секреты и локальные каталоги сборки. `.env` не коммитьте; безопасные значения по умолчанию лежат в `.env.example`. Команды запуска для Windows и домашнего сервера описаны в корневом README.

## Источники

- Building best practices: https://docs.docker.com/build/building/best-practices/
- Multi-stage builds: https://docs.docker.com/build/building/multi-stage/
- Merge Compose files, `!reset`: https://docs.docker.com/reference/compose-file/merge/
