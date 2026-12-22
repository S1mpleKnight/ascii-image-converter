# Apache Batik 1.20

Дата проверки: 22 декабря 2026.

Стек этого репозитория: `org.apache.xmlgraphics:batik-transcoder:1.20` для растеризации недоверенного SVG в `BufferedImage`. Плагин TwelveMonkeys `imageio-batik` не подключается: он собран против Batik 1.19.

## Совместимость

Страницы установки и FAQ Batik требуют Java 8 или новее. Java 25 этому требованию удовлетворяет. Spring Boot 4.2.1 отдельной зависимости на Batik не задаёт.

Релиз 1.20 вышел 20 октября 2026 и закрывает CVE 2026 года, включая SSRF. Для недоверенного SVG нужна именно эта линия, не 1.19.

## Растеризация

Документация Transcoder API: `ImageTranscoder` переводит SVG в растр. Приложение задаёт вход `TranscoderInput` и получает изображение через свою реализацию `createImage` / `writeImage`.

`KEY_MAX_WIDTH` и `KEY_MAX_HEIGHT` ограничивают размер создаваемого растра. `KEY_EXECUTE_ONLOAD` по умолчанию `false`. `KEY_ALLOW_EXTERNAL_RESOURCES` выключает внешние ресурсы на стороне транскодера.

## Недоверенный SVG

Страница безопасности Apache XML Graphics: спецификация SVG не ограничивает сложность документа. Приложения, которые принимают SVG из недоверенного источника, должны ставить лимиты времени и памяти, желательно в отдельном процессе.

Страница Script security: контроль скриптов и внешних ресурсов задаёт `UserAgent`. Для этого сервиса используются `NoLoadScriptSecurity` и `NoLoadExternalResourceSecurity`.

`ApplicationSecurityEnforcer` ставит `SecurityManager`. В Java 25 Security Manager постоянно отключён (JEP 486), поэтому этот помощник Batik не используется.

TwelveMonkeys README требует читать страницу безопасности XML Graphics и держать обновлённый Batik.

## XML

OWASP XXE Prevention Cheat Sheet и JAXP Security Guide Java 25: для DOM — `DocumentBuilderFactory.newDefaultInstance()`, `FEATURE_SECURE_PROCESSING`, запрет DOCTYPE, пустые `ACCESS_EXTERNAL_DTD` и `ACCESS_EXTERNAL_SCHEMA`. Если защитная настройка не ставится, разбор недоверенного XML не продолжают.

Перед Batik сервис дополнительно отклоняет `<script>`, `foreignObject`, обработчики `on*`, внешние `href`/`src` и `url(...)` кроме внутренних `#`.

## Источники

- Apache Batik: https://xmlgraphics.apache.org/batik/
- Batik install notes: https://xmlgraphics.apache.org/batik/install.html
- Batik FAQ: https://xmlgraphics.apache.org/batik/faq.html
- Transcoder API: https://xmlgraphics.apache.org/batik/using/transcoder.html
- Script security: https://xmlgraphics.apache.org/batik/using/scripting/security.html
- Apache XML Graphics security: https://xmlgraphics.apache.org/security
- TwelveMonkeys README: https://github.com/haraldk/TwelveMonkeys/blob/master/README.md
- Maven Central imageio-batik 3.15.3: https://central.sonatype.com/artifact/com.twelvemonkeys.imageio/imageio-batik/3.15.3
- OWASP XXE Prevention Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/XML_External_Entity_Prevention_Cheat_Sheet.html
- JAXP Security Guide, Java 25: https://docs.oracle.com/en/java/javase/25/security/java-api-xml-processing-jaxp-security-guide.html
- JEP 486: https://openjdk.org/jeps/486
