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
- `POST /api/export` с необязательным `format`;
- `POST /api/convert-video`.

Синхронный `POST /api/convert` остаётся для старых клиентов.

Меняйте mapping и имена полей только вместе с контрактом API и тестами.

## Multipart и ошибки MVC

Лимиты размера файла и запроса задают свойствами Spring Boot. Превышение лимита — ошибка MVC; её обрабатывают вместе с остальными ошибками, см. [problem-details.md](problem-details.md).

Встроенные исключения Spring MVC реализуют `ErrorResponse` и могут отдавать RFC 9457. Для своего `@ControllerAdvice` документация предлагает расширить `ResponseEntityExceptionHandler`, если нужно перехватить эти исключения и сохранить единый формат ответа.

## CORS

CORS настраивают явно: разрешённый origin, методы и заголовки. Текущая конфигурация разрешает `http://localhost:5173` для `/api/**`.

## Источники

- Servlet Web Applications, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html
- Error Responses, Spring Framework: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
