# Spring Boot 4.2.1

Дата проверки: 22 декабря 2026.

Стек этого репозитория: Spring Boot 4.2.1, Java 25, Gradle plugin `org.springframework.boot`.

## Бины и внедрение зависимостей

Официальная документация Spring Boot рекомендует constructor injection и поиск бинов через `@ComponentScan`. `@SpringBootApplication` уже включает component scan.

Обязательные зависимости передают через конструктор и хранят в `final` полях. Если у класса один конструктор, `@Autowired` на нём не нужен.

Класс приложения держат в верхнем пакете, чтобы scan покрывал компоненты приложения. Здесь это `ivan.zelezinski.ascii`.

## Конфигурация

Свойства приложения держат в `src/main/resources/application.properties`. Секреты в репозиторий не кладут.

Включённые свойства этого сервиса, которые опираются на документацию Spring Boot:

- `spring.mvc.problemdetails.enabled=true` — ответы об ошибках MVC в формате Problem Details;
- лимиты multipart для размера файла и запроса.

Практики Web MVC, Validation и Problem Details вынесены в отдельные файлы этой папки.

## Gradle plugin

Плагин Spring Boot для Gradle 4.2.1 требует Gradle 8.14+ линейки 8.x или Gradle 9.x и умеет работать с configuration cache. Сборка идёт через wrapper репозитория.

## Источники

- Spring Boot 4.2.1 Reference: https://docs.spring.io/spring-boot/4.2.1/reference/index.html
- Spring Beans and Dependency Injection: https://docs.spring.io/spring-boot/4.2.1/reference/using/spring-beans-and-dependency-injection.html
- Servlet Web Applications: https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html
- Gradle Plugin: https://docs.spring.io/spring-boot/4.2.1/gradle-plugin
