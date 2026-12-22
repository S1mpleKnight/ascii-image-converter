# TwelveMonkeys ImageIO 3.15.3

Дата проверки: 22 декабря 2026.

Стек этого репозитория: плагины `imageio-jpeg`, `imageio-bmp`, `imageio-tiff`, `imageio-webp` версии 3.15.3 и `com.twelvemonkeys.servlet:servlet:3.15.3` с classifier `jakarta`.

## Подключение

Официальный README: плагины достаточно добавить в classpath. Их находит механизм ImageIO. Для простого чтения достаточно `ImageIO.read`. Для контроля процесса чтения README описывает работу через `ImageReader`.

Когда нужен размер до полной загрузки растра, README указывает `reader.getWidth(n)` и `reader.getHeight(n)`: так можно узнать размеры, не читая всё изображение в память.

`ImageInputStream` открывают в try-with-resources.

## Освобождение reader

README TwelveMonkeys: `reader.dispose()` вызывают в `finally`, иначе возможны утечки памяти.

Oracle `ImageReader.dispose()`: ресурсы reader нужно освободить, когда reader больше не нужен; иначе reader может держать их неограниченно долго. После `dispose()` дальнейшие вызовы методов не определены.

Документация JPEG metadata в JDK отдельно требует вызывать `dispose()` у JPEG reader и writer: они держат native-ресурсы, которые сборщик мусора забирает плохо.

## Веб-приложение

README: реестр ImageIO глобален для VM и плохо стыкуется с servlet context. Для web app strongly recommended `IIOProviderContextListener`: он вызывает `ImageIO.scanForPlugins()` при старте контекста и снимает локальные провайдеры при остановке. Для Jakarta Servlet нужен artifact с classifier `jakarta`.

Загрузка плагинов из `WEB-INF/lib` без listener в README названа неподдерживаемой.

Плагины регистрирует `IIOProviderContextListener` через `ServletListenerRegistrationBean`. Зависимость servlet jakarta для этого listener. Если меняете жизненный цикл плагинов, сверяйтесь с разделом README про web app.

## Память

Сопровождающий TwelveMonkeys в issue о памяти: ImageIO строится вокруг `BufferedImage` в памяти. Нижний уровень `ImageReader` позволяет задать destination, subsample или region через `ImageReadParam`, если формат это поддерживает.

Лимиты размеров изображения до полной загрузки согласуются с Secure Coding Guidelines for Java SE. См. [java.md](java.md).

## Источники

- TwelveMonkeys README: https://github.com/haraldk/TwelveMonkeys/blob/master/README.md
- ImageReader, Java SE 25: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageReader.html
- JPEG Metadata Format Specification and Usage Notes: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/jpeg_metadata.html
- Java Image I/O API Guide, Writing Image I/O Applications: https://docs.oracle.com/javase/8/docs/technotes/guides/imageio/spec/apps.fm3.html
