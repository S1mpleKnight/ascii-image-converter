# Gradle Kotlin DSL

Дата проверки: 22 декабря 2026.

Стек этого репозитория: Gradle Wrapper, `settings.gradle.kts`, `build.gradle.kts`, Java plugin, Spring Boot plugin.

## Официальные практики, которые относятся к этой сборке

Gradle рекомендует:

- Kotlin DSL (`*.gradle.kts`) для новых сборок;
- блок `plugins {}` для подключения плагинов;
- актуальную minor-версию используемой major-линии Gradle и совместимые версии плагинов;
- не использовать внутренние API Gradle и Kotlin DSL;
- задать имя корневого проекта в `settings.gradle.kts`;
- объявлять зависимости одной строкой `group:artifact:version`;
- проверять SHA-256 дистрибутива Gradle Wrapper и проверять wrapper при обновлении;
- предпочитать `-bin` дистрибутив wrapper;
- держать кодировку файлов UTF-8.

Плагин Spring Boot 4.2.1 требует Gradle 8.14+ или 9.x. Wrapper этого репозитория указывает `gradle-9.9.4-bin.zip` и `validateDistributionUrl=true`.

## Как устроена эта сборка

- один проект, исходники лежат в корневом проекте;
- репозиторий зависимостей — `mavenCentral()`;
- тесты запускаются через `useJUnitPlatform()`;
- toolchain языка — Java 25;
- тестам, `bootRun` и `bootJar` нужен `--enable-native-access=ALL-UNNAMED` из-за libheif-ffm.

Version catalog, convention plugins и composite `build-logic` Gradle советует для более крупных сборок. В этом одномодульном репозитории их нет; не добавляйте их без отдельной задачи.

## Источники

- Gradle Best Practices Index: https://docs.gradle.org/current/userguide/best_practices_index.html
- General Gradle Best Practices: https://docs.gradle.org/current/userguide/best_practices_general.html
- Kotlin DSL Primer: https://docs.gradle.org/current/userguide/kotlin_dsl.html
- Migrating build logic from Groovy to Kotlin: https://docs.gradle.org/current/userguide/migrating_from_groovy_to_kotlin_dsl.html
- Spring Boot Gradle Plugin 4.2.1: https://docs.spring.io/spring-boot/4.2.1/gradle-plugin
