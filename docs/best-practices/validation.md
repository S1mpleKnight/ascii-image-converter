# Validation

Дата проверки: 22 декабря 2026.

Стек этого репозитория: `spring-boot-starter-validation`.

## Что включает starter

Документация Spring Boot: method validation Bean Validation включается автоматически, если на classpath есть реализация JSR-303, обычно Hibernate Validator из `spring-boot-starter-validation`.

Ограничения `jakarta.validation` на параметрах метода сервиса работают, когда класс помечен `@Validated`. Сообщения ограничений могут брать параметры из `MessageSource` приложения.

Чтобы изменить `ValidatorFactory`, объявляют бин `ValidationConfigurationCustomizer`.

## Проверка в Spring MVC

Документация Spring Framework различает два уровня:

1. `@Valid` / `@Validated` на `@ModelAttribute`, `@RequestBody` или `@RequestPart` — ошибка `MethodArgumentNotValidException`.
2. Constraint-аннотации прямо на параметрах метода контроллера — method validation и `HandlerMethodValidationException`.

Приложение должно уметь обработать оба исключения, если использует соответствующий стиль. `@Valid` сам по себе не является constraint.

На контроллере с class-level `@Validated` method validation идёт через AOP-прокси. Встроенная поддержка Spring MVC 6.1+ рассчитана на контроллер без этой class-level аннотации.

## Как это стыкуется с текущим API

`POST /api/convert` и `POST /api/convert/jobs` принимают multipart-поля и проверяют диапазоны в `ConvertRequestParser`, затем бросают доменные исключения. `POST /api/export/jobs` проверяет `format` через `ExportFormat.parse`. Сообщения для клиента лежат в `messages.properties` и `messages_ru.properties`.

Если проверку переносят на Bean Validation, оба типа MVC-исключений валидации нужно отдавать как Problem Details и не раскрывать внутренности реализации. См. [problem-details.md](problem-details.md).

Вход с границы доверия проверяют до использования. Размеры изображения проверяют до полной загрузки растра. См. [java.md](java.md).

## Источники

- Validation, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/io/validation.html
- Validation, Spring Framework Web MVC: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html
