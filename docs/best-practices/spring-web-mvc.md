# Spring Web MVC

Дата проверки: 22 декабря 2026.

Стек этого репозитория: `spring-boot-starter-webmvc`, контроллер `POST /api/convert`, multipart-загрузка.

## Контроллеры

Spring Boot описывает servlet-приложение так: `@RestController` обрабатывает HTTP, методы помечают mapping-аннотациями вроде `@PostMapping`. Зависимости контроллера внедряют через конструктор.

Текущий контракт:

- путь `/api/convert`;
- `consumes = multipart/form-data`;
- поля формы `file`, `width`, `background`, плюс необязательные `height` и `ramp`;
- успешный ответ — JSON.

Рядом стоят:

- `POST /api/convert/jobs` и `GET /api/convert/jobs/{jobId}`;
- `POST /api/export/jobs`, `GET /api/export/jobs/{exportJobId}` и `GET /api/export/jobs/{exportJobId}/file`.

`POST /api/convert/jobs` возвращает `jobId` и `accessToken`. `GET /api/convert/jobs/{jobId}` требует заголовок `X-Job-Access-Token`. `POST /api/export/jobs` требует тот же заголовок с токеном задачи конвертации и возвращает `exportJobId` и свой `accessToken`. GET статуса и файла выгрузки требуют заголовок с токеном выгрузки.

Синхронный `POST /api/convert` остаётся для старых клиентов. Он ставит ту же задачу в очередь, что и `POST /api/convert/jobs`, ждёт единственный worker и возвращает ASCII в том же запросе.

Меняйте mapping и имена полей только вместе с контрактом API и тестами.

## Multipart и ошибки MVC

Лимиты размера файла и запроса задают свойствами Spring Boot. Превышение лимита — ошибка MVC; её обрабатывают вместе с остальными ошибками, см. [problem-details.md](problem-details.md).

Встроенные исключения Spring MVC реализуют `ErrorResponse` и могут отдавать RFC 9457. Для своего `@ControllerAdvice` документация предлагает расширить `ResponseEntityExceptionHandler`, если нужно перехватить эти исключения и сохранить единый формат ответа.

## CORS

CORS настраивают явно: разрешённый origin, методы и заголовки. Для `/api/**` разрешены origin из `ascii.cors.allowed-origins` (по умолчанию `http://localhost:5173`) и тот же origin, что у запроса: схема, хост и порт совпадают с `Host` и схемой соединения. `X-Forwarded-Host` и `X-Forwarded-Proto` учитываются только при `ascii.cors.trust-forwarded-headers=true`. По умолчанию флаг выключен: прямой доступ к `:8080` не должен принимать эти заголовки от клиента. Домашний overlay `compose.home.yaml` включает флаг, потому что nginx перезаписывает forwarded-заголовки и остаётся единственным входом к API. Разрешённые заголовки запроса: `Accept-Language`, `Content-Type` и `X-Job-Access-Token`. Так страница на домашнем сервере ходит в API через nginx с одного адреса, в том числе когда HTTPS заканчивается на Cloudflare, а контейнер nginx слушает HTTP. Чужой origin получает 403.

## Источники

- Servlet Web Applications, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html
- Error Responses, Spring Framework: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
