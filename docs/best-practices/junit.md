# JUnit

Дата проверки: 22 декабря 2026.

Стек этого репозитория: тесты на JUnit Jupiter через Spring Boot 4.2.1. Документация Spring Boot 4.2 указывает JUnit 6; актуальный user guide на дату проверки — JUnit 6.1.3. Gradle запускает тесты через `useJUnitPlatform()`.

## Классы и методы

JUnit User Guide:

- тестовый класс, тестовый метод и lifecycle-метод не обязаны быть `public`, но не должны быть `private`;
- обычно модификатор `public` опускают, если нет технической причины;
- тестовый метод не возвращает значение, кроме `@TestFactory`;
- по умолчанию JUnit создаёт новый экземпляр класса на каждый тестовый метод.

Имена тестов в этом репозитории описывают поведение: `whiteJpegOnDarkBackgroundConverts`.

## Утверждения

Все утверждения Jupiter — статические методы `org.junit.jupiter.api.Assertions`. Сообщение об ошибке можно передать последним аргументом, в том числе как `Supplier<String>`.

`assertThrows` возвращает исключение, чтобы проверить его дальше. `assertAll` выполняет группу проверок и собирает все падения.

`assertTimeoutPreemptively` выполняет код в другом потоке и может сломать проверки, которые держат состояние в `ThreadLocal`, включая транзакционный тестовый код Spring.

## Spring Boot

`@SpringBootTest` поднимает `ApplicationContext` через `SpringApplication`. Для JUnit 6 отдельно писать `@ExtendWith(SpringExtension.class)` не нужно: `@SpringBootTest` уже мета-аннотирован.

По умолчанию `@SpringBootTest` не стартует сервер (`webEnvironment = MOCK`). Для MockMvc документация указывает `@AutoConfigureMockMvc`. Для реального порта — `webEnvironment = RANDOM_PORT`.

Текущие тесты API используют `@SpringBootTest` и `@AutoConfigureMockMvc`. Тест лимита загрузки поднимает `RANDOM_PORT`.

Не добавляйте в production-код перегрузки только ради коротких тестов. Тесты вызывают тот же API, что и рабочий код.

Правило проекта о 500 строках относится к Java-классам, включая тестовые. См. [java.md](java.md).

## Источники

- JUnit 6.1.3 Overview: https://docs.junit.org/6.1.3/overview.html
- Test Classes and Methods: https://docs.junit.org/6.1.3/writing-tests/test-classes-and-methods.html
- Assertions: https://docs.junit.org/6.1.3/writing-tests/assertions.html
- Build Support, Gradle: https://docs.junit.org/6.1.3/running-tests/build-support.html
- Testing, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/testing/index.html
- Testing Spring Boot Applications: https://docs.spring.io/spring-boot/4.2.1/reference/testing/spring-boot-applications.html
