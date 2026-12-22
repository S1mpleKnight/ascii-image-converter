# Отчёт: хранение изображений и форматы

Сохранено 22 декабря 2026. Исходное исследование выполнено 20 декабря 2026. Ниже полный текст отчёта, без сокращения терминов, таблиц и источников.

Обновление 22 декабря 2026: лимит загрузки изменён с 10 МБ на 50 МБ. Разбор размеров файлов и сетевых потолков лежит в [upload-file-size-limit.md](upload-file-size-limit.md). Текст ниже сохранён как архив исходного исследования.

Этот файл — архив исследования. Порядок этапов хранения зафиксирован в `docs/roadmap.md`: сначала эфемерная обработка, затем локальный диск с TTL, затем S3-совместимое хранилище.

---

Сервису на первой версии достаточно принимать JPEG, PNG, GIF, BMP, TIFF и WebP, сразу приводить файл к нормализованному растру и по умолчанию удалять оригинал. Облако и отдельное объектное хранилище для локальной разработки не нужны. Ниже — разбор по вопросам, с опорой на официальные спецификации и документацию стека проекта.

Проект сейчас — Spring Boot 4.2.1 / Java 25, лимит загрузки 10 МБ, TwelveMonkeys 3.15.3 для JPEG, BMP, TIFF и WebP. GIF и PNG уже есть в JDK ImageIO. Базы, Redis и постоянного хранилища файлов в коде пока нет.

---

## 1. Какие входные форматы принимать сначала

Для ASCII-арта нужен один статичный растр. Имеет смысл принимать форматы, которые текущий стек уже умеет декодировать, и отложить всё, что требует нативных кодеков или отдельного XML-рендера.

| Формат | Принимать сначала | Почему | Java / TwelveMonkeys |
|---|---|---|---|
| JPEG | Да | Основной формат фото с телефонов и камер | JDK читает; TwelveMonkeys добавляет CMYK, YCCK, «кривые» ICC и JPEG без JFIF |
| PNG | Да | Скриншоты, графика, альфа | JDK ImageIO |
| GIF | Да, как статичный кадр | Часто встречается; для ASCII достаточно первого кадра | JDK ImageIO; анимацию ImageIO отдаёт покадрово |
| BMP | Да | Простой растр, уже подключён плагин | JDK + TwelveMonkeys |
| TIFF | Да, первая страница | Сканы и архивы; уже подключён плагин | JDK + TwelveMonkeys, включая BigTIFF |
| WebP | Да, статичный | Распространён в вебе | TwelveMonkeys только чтение |
| HEIC / AVIF | Позже | Фото с iPhone и современные веб-форматы | Нет в JDK и TwelveMonkeys |
| SVG | Позже | Вектор, скрипты, внешние ресурсы | Только через Batik |

### JPEG
ITU-T T.81 описывает сжатие полутоновых и цветных неподвижных изображений. Стандартного альфа-канала у обычного JPEG нет. У фото с камер часто есть EXIF, включая тег Orientation (значения 1–8). `ImageIO.read()` ориентацию не применяет: автор TwelveMonkeys прямо пишет, что встроенный JPEG-ридер её игнорирует. TwelveMonkeys JPEG по умолчанию переводит CMYK/YCCK в RGB и использует встроенный ICC, если он совместим с данными.

### PNG
Спецификация PNG задаёт lossless-растр, опциональную альфу, чанки `sRGB` и `iCCP`. PNG третьей версии также описывает APNG. В JDK 25 анимация PNG ещё не реализована: задача JDK-8365877 открыта, при этом спецификация требует статичное изображение, которое старые декодеры показывают вместо анимации. Для ASCII достаточно этого статичного кадра.

### GIF
GIF89a поддерживает палитру до 256 цветов, прозрачный индекс и несколько кадров. JDK умеет читать и писать GIF, в том числе последовательности. Для конвертера разумно брать первый кадр и явно сообщать, что анимация не сохраняется.

### BMP
Официальное описание Microsoft: заголовок, таблица цветов и пиксели; файлы часто крупные и слабо сжатые. Лимит 10 МБ здесь особенно полезен.

### TIFF
TIFF 6.0 допускает несколько IFD в одном файле; baseline-ридер не обязан читать страницы после первой. JDK TIFF поддерживает разные схемы сжатия, включая JPEG-in-TIFF, и альфу через ExtraSamples. Для первой версии достаточно первой полноразмерной страницы.

### WebP
Контейнер WebP поддерживает lossy/lossless, альфу, ICC, EXIF и анимацию. TwelveMonkeys читает WebP и не пишет его. Анимированный WebP декодируется покадрово; автор библиотеки указывает, что кадры хранятся как дельты со смещениями, а метаданные анимации через `IIOMetadata` пока не отдаются. Для ASCII: статичный WebP принимать, анимированный — либо отклонять, либо брать первый полный кадр после собственной сборки. Сборка кадров — отдельная работа, её лучше не включать в первую версию.

### HEIC / AVIF
ISO/IEC 23008-12 описывает HEIF; бренд `heic` — это HEVC внутри HEIF, типичный формат камеры iOS. AVIF — профиль AV1 в том же семействе, с альфой и последовательностями. JDK ImageIO эти форматы не читает. TwelveMonkeys их тоже не поддерживает. NightMonkeys `imageio-heif` добавляет HEIF и AVIF, но требует JDK 22+, `--enable-native-access` и установленный libheif с нужным кодеком. Сам libheif для HEIC по умолчанию опирается на libde265. У HEVC есть патентные пулы; Access Advance пишет, что лицензия обычно нужна, если продукт умеет кодировать или декодировать HEVC. Для личного локального сервиса это отдельный юридический и операционный слой, поэтому HEIC лучше отложить и в ошибке предлагать сохранить фото как JPEG.

### SVG
SVG 2 — XML-язык векторной графики со скриптами и внешними ссылками. TwelveMonkeys читает SVG только вместе с Batik и прямо отсылает к странице безопасности Apache XML Graphics. Batik 1.20 закрыл несколько CVE 2026 года, включая SSRF. Apache отдельно предупреждает: спецификация SVG не ограничивает сложность документа, а обработка недоверенного SVG должна идти с лимитами времени и памяти, желательно в отдельном процессе. Для ASCII-конвертера SVG на старте лучше не принимать.

### Общие риски форматов
- **Анимация.** GIF, APNG, animated WebP, HEIF sequences. Для ASCII достаточно одного кадра.
- **Альфа.** PNG, GIF, WebP, TIFF, AVIF. Перед расчётом яркости альфу нужно свести на фон, иначе прозрачные пиксели дадут ложные «дыры».
- **EXIF Orientation.** Критично для JPEG и TIFF. Без поворота портрет с телефона уедет набок.
- **Цветовые профили.** CMYK JPEG без TwelveMonkeys часто не читается штатным JDK-ридером. Для ASCII после декодирования достаточно привести растр к RGB/sRGB и затем к яркости.
- **Бомбы распаковки.** Файл на несколько килобайт может объявить огромные ширину и высоту. OWASP ASVS 5.2.6 требует отклонять изображения с числом пикселей выше лимита. TwelveMonkeys 3.15.0 отдельно ужесточил защиту от OOME. Лимит 10 МБ сам по себе пиксельную бомбу не ловит: размеры нужно читать через `ImageReader.getWidth/getHeight` до полной загрузки растра.

Универсального «правильного» лимита пикселей в спецификациях нет. ImageMagick в примере websafe-политики отвергает стороны больше 8000 пикселей; это иллюстрация механизма, не норма для этого проекта. Конкретные пороги нужно выбрать по доступной памяти JVM. Число «сколько мегапикселей выдержит этот сервис» в открытых источниках для данного стека не зафиксировано.

---

## 2. Что оставлять после загрузки

Конвертер — одноразовый преобразователь: пользователь отдал картинку и получил ASCII. Долго хранить промежуточные представления обычно незачем.

| Артефакт | Нужен | Когда |
|---|---|---|
| Исходные байты | Только на время запроса | Повторная конвертация с другими параметрами, разбор ошибки, история по явному согласию |
| Нормализованный PNG | В памяти или во временном файле | Удобный промежуточный растр без EXIF и лишних метаданных |
| Миниатюра | Почти никогда на старте | Имеет смысл только если появится галерея истории |
| Результат TXT | Да, как ответ | Основной продукт сервиса |
| Результат HTML | Да, как ответ | Уже есть Thymeleaf |
| Результат PNG с нарисованным ASCII | По желанию | Если нужен скачиваемый «постер»; это уже новый растр, его тоже не обязательно хранить |

**Что расточительно**
- Хранить оригинал, нормализованный PNG, миниатюру и три вида результата для каждой загрузки.
- Класть растры в Redis «на всякий случай».
- Писать исходники в БД как BYTEA, если нет требования транзакционно хранить файл вместе с записью.
- Сохранять EXIF, GPS и ICC в долгоживущих копиях: OWASP советует для изображений декодировать и перекодировать, убирая лишние метаданные.

Практичная схема первой версии: принять файл → проверить → декодировать → конвертировать → вернуть TXT/HTML → удалить временные файлы. Нормализованный PNG можно держать только пока живёт запрос.

---

## 3. Локальная ФС, BLOB, object storage, Redis

### Локальная файловая система
Подходит для первой версии и локальной разработки. Spring Boot и так пишет multipart во временный каталог: порог `file-size-threshold` по умолчанию `0B`, то есть файл сразу уходит на диск. OWASP требует хранить загрузки вне webroot и давать файлам имена, сгенерированные сервером. Минусы появляются позже: несколько экземпляров приложения не видят чужой диск, деплой может стереть каталог, бэкапы нужно делать отдельно.

### BLOB в базе
PostgreSQL умеет `bytea` и Large Objects. Документация pgJDBC прямо говорит: `bytea` плохо подходит для очень больших бинарных данных, а удаление строки с Large Object само Large Object не удаляет. OWASP допускает хранение в БД как дополнительную технику, но предупреждает о росте БД, бэкапов и стоимости выборок. Для этого сервиса BLOB оправдан только крошечными служебными данными. Сами картинки в PostgreSQL класть не стоит.

### Object storage (S3 / MinIO и совместимые)
AWS описывает S3 как хранилище объектов любого типа, с приватными бакетами по умолчанию и Block Public Access. Типичная схема: байты в бакете, в БД только ключ и метаданные. Azure Blob и Google Cloud Storage устроены так же: неструктурированные файлы, HTTP-доступ, Java SDK. Это правильный слой, когда появятся история, несколько инстансов или выкладка наружу.

### Redis
Redis хранит структуры данных в памяти. Строка Redis может содержать JPEG, но официальный лимит одной строки — 512 МБ, а persistence Redis сделан для восстановления датасета, не для файлового архива. Redis уместен для короткоживущих вещей: статус задачи, rate limit, кэш уже посчитанного ASCII по хешу параметров. Как основное хранилище оригиналов он не подходит.

### Приватность: удалять оригинал или хранить историю
Фотографии людей и EXIF с геометками — персональные данные, если по ним можно идентифицировать человека. GDPR ст. 5 требует минимизации данных и ограничения срока хранения. Для конвертера без аккаунтов разумный default: оригинал удаляется сразу после успешной или неуспешной обработки, результат отдаётся в ответе и на сервере не остаётся. Историю имеет смысл включать только если пользователь явно просит «сохранить мои конвертации»; тогда хранить лучше результат и урезанные метаданные, а исходник — ограниченное время.

---

## 4. Облако для личного local-first Java-проекта

Облако не нужно, пока сервис крутится на одной машине, история не хранится, а файлы живут секунды внутри запроса.

Когда объектное хранилище всё же понадобится:
- **Локально, без облака:** S3-совместимый сервер. Исторически это MinIO. Сейчас README репозитория `minio/minio` помечен как больше не поддерживаемый; community edition раздаётся исходниками, лицензия AGPL v3. Для нового проекта это уже не безусловный default. Альтернативы с официальной документацией: LocalStack как эмулятор S3 API для разработки и Garage как self-hosted S3-совместимое хранилище. У Garage нет ACL/policies AWS и versioning; страница совместимости сама предупреждает, что таблица может устареть.
- **Позже в облаке:** Amazon S3, если нужен именно AWS; Azure Blob или GCS — если проект уже живёт в том облаке. Для Java есть официальные SDK: AWS SDK for Java 2.x, Azure Blob Java, Google Cloud Storage Java. Spring Cloud AWS умеет свой endpoint, в документации прямо упомянуты LocalStack и MinIO.
- **Когда облако избыточно:** один процесс, нет истории, нет раздачи файлов другим пользователям, нет требования пережить пересоздание контейнера.

БД и Redis «на будущее» для хранения картинок не обязательны. БД понадобится, если появятся пользователи и история; Redis — если появятся очередь, лимиты или кэш.

---

## 5. Рекомендуемый пайплайн предобработки

Только верхний уровень, без эксплойт-деталей.

1. **Приём.** Лимит размера уже стоит 10 МБ. Тип определять по содержимому и найденному `ImageReader`, а не по `Content-Type` и расширению. Имя файла пользователя не использовать как путь.
2. **Проверка заголовка.** До полного декодирования прочитать ширину и высоту, число кадров/страниц. Отклонить слишком большие размеры и слишком много кадров.
3. **Антивирус / контент.** На старте достаточно allowlist форматов, magic bytes и перекодирования. Если сервис начнёт хранить или отдавать чужие файлы, OWASP ASVS 5.4.3 требует антивирусную проверку. ClamAV умеет сканировать поток через `INSTREAM`. Антивирус не ловит пиксельную бомбу: в обсуждении ASVS это отдельно отмечено.
4. **Декодирование.** Один кадр/страница в `BufferedImage`. В web-приложении TwelveMonkeys настоятельно рекомендует `IIOProviderContextListener`; зависимость `servlet:3.15.3:jakarta` в проекте уже есть.
5. **EXIF-поворот.** Для JPEG и TIFF применить Orientation. Готовый путь — `EXIFUtilities.readWithOrientation` из артефакта `com.twelvemonkeys.contrib:contrib`. Штатный `ImageIO.read()` этого не делает.
6. **Цвет и альфа.** Свести альфу на фон, привести к RGB/sRGB, для ASCII посчитать яркость. ICC имеет смысл учитывать на этапе декодирования JPEG; хранить профиль дальше не нужно.
7. **Уменьшение.** ASCII обычно строится по небольшой сетке символов, поэтому исходник 4000×3000 незачем держать целиком до самого конца. Сначала ограничить пиксели, затем уменьшить. libvips здесь полезен как ориентир: для JPEG/WebP/пирамидального TIFF выгодно уменьшать уже при загрузке, а финальный resize делать отдельно. В текущем Java-стеке это можно сделать средствами ImageIO/`ResampleOp` TwelveMonkeys; переход на libvips — отдельное решение, не обязательное для первой версии.
8. **Нормализация.** При необходимости перекодировать промежуточный растр в PNG без EXIF.
9. **Конвертация и очистка.** Построить TXT/HTML, удалить временные файлы, исходник не оставлять.

`ImageIO.read()` кладёт первый кадр целиком в память. Для больших TIFF/BMP это главный потребитель RAM. Лимит пикселей важнее лимита мегабайт.

---

## 6. Топ-3 стратегии именно для этого проекта

### 1 место. Эфемерная обработка без постоянного хранилища
Принять JPEG/PNG/GIF/BMP/TIFF/WebP, обработать в запросе, вернуть ASCII, удалить оригинал.

- Плюсы: совпадает с текущим стеком; нет БД, Redis и облака; минимум персональных данных; проще локальный запуск.
- Минусы: нельзя повторно скачать прошлый результат; нельзя масштабировать на несколько инстансов с общей историей.
- Когда: локальная разработка и первая рабочая версия.

### 2 место. Локальный диск + метаданные, короткий TTL
Если появится «повторить с другими параметрами» или история на той же машине: файлы вне webroot, в БД только id, хеш, размеры, статус, срок удаления. Redis — только статусы и лимиты.

- Плюсы: можно пересчитать ASCII без повторной загрузки; проще отлаживать.
- Минусы: нужны бэкапы каталога, TTL, уборка сиротских файлов; диск не переживает несколько инстансов.
- Когда: локальная версия с историей, один хост.

### 3 место. S3-совместимое хранилище + БД метаданных
Байты в приватном бакете, ключ в БД, lifecycle на удаление. Локально — эмулятор или self-hosted S3 API; в облаке — S3 / Azure Blob / GCS.

- Плюсы: несколько инстансов, переживает деплой, привычная схема для выкладки.
- Минусы: лишняя инфраструктура для личного конвертера; у MinIO сейчас сломанный статус community-поддержки; облако добавляет ключи, сеть и стоимость.
- Когда: выкладка, несколько процессов, явная история.

Хранение оригиналов в PostgreSQL BYTEA и хранение картинок в Redis в этот топ не входят: для данного сервиса они хуже по эксплуатации и приватности.

---

## Рекомендация

**Локальная разработка.** Стратегия 1. Принимать JPEG, PNG, GIF, BMP, TIFF и статичный WebP. GIF/TIFF/анимированный WebP сводить к одному кадру. HEIC/AVIF/SVG отклонять с понятной ошибкой. Оригинал не хранить. Нормализованный PNG не писать на диск без нужды. Redis и облако не поднимать ради картинок. Лимит 10 МБ оставить и добавить лимит пикселей и проверку размеров до полного decode. Обязательно применять EXIF Orientation.

**Позже, при выкладке.** Если история не нужна — оставить эфемерную обработку даже на сервере. Если история или несколько инстансов появятся — стратегия 3: приватный бакет, метаданные в БД, удаление оригинала по TTL, результат хранить только по явному запросу пользователя. Локальный S3-совместимый сервер имеет смысл лишь как rehearsal этой схемы, не как обязательный компонент первой версии.

Числа, которые нельзя выдать как факт: оптимальный лимит мегапикселей для этой JVM, стоимость S3/Azure/GCS для такого трафика, доля HEIC среди будущих загрузок. Их в источниках для этого проекта нет.

---

## 7. Источники

### Java, TwelveMonkeys, форматы
- Java ImageIO, JDK 25: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/package-summary.html
- ImageReader.getWidth: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageReader.html
- ImageIO.setUseCache: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageIO.html
- JPEG metadata / ICC в JDK: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/jpeg_metadata.html
- TIFF metadata JDK: https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/tiff_metadata.html
- TwelveMonkeys README: https://github.com/haraldk/TwelveMonkeys
- TwelveMonkeys formats: https://haraldk.github.io/TwelveMonkeys/
- TwelveMonkeys 3.15.0: https://github.com/haraldk/TwelveMonkeys/releases/tag/twelvemonkeys-3.15.0
- TwelveMonkeys 3.15.3: https://github.com/haraldk/TwelveMonkeys/releases/tag/twelvemonkeys-3.15.3
- EXIF orientation, issue 288: https://github.com/haraldk/TwelveMonkeys/issues/288
- EXIFUtilities: https://github.com/haraldk/TwelveMonkeys/blob/master/contrib/src/main/java/com/twelvemonkeys/contrib/exif/EXIFUtilities.java
- Animated WebP, issue 673: https://github.com/haraldk/TwelveMonkeys/issues/673
- WebP animation frames, issue 772: https://github.com/haraldk/TwelveMonkeys/issues/772
- WebP animation metadata, issue 711: https://github.com/haraldk/TwelveMonkeys/issues/711
- JPEGImageReader CMYK/ICC: https://github.com/haraldk/TwelveMonkeys/blob/master/imageio/imageio-jpeg/src/main/java/com/twelvemonkeys/imageio/plugins/jpeg/JPEGImageReader.java
- NightMonkeys: https://github.com/gotson/NightMonkeys
- NightMonkeys README: https://raw.githubusercontent.com/gotson/NightMonkeys/main/README.md
- OpenJDK APNG/PNG3: https://bugs.openjdk.org/browse/JDK-8365877

### Спецификации форматов
- ITU-T T.81 / JPEG: https://www.w3.org/Graphics/JPEG/itu-t81.pdf
- CIPA EXIF 2.3, Orientation: https://www.cipa.jp/std/documents/e/DC-008-2012_E.pdf
- PNG: https://www.w3.org/TR/png/
- GIF89a: https://www.w3.org/Graphics/GIF/spec-gif89a.txt
- WebP RIFF: https://developers.google.com/speed/webp/docs/riff_container
- TIFF 6.0: https://download.osgeo.org/libtiff/doc/TIFF6.pdf
- BMP, Microsoft Learn: https://learn.microsoft.com/en-us/windows/win32/gdi/bitmap-storage
- ISO/IEC 23008-12 HEIF: https://www.iso.org/standard/89035.html
- HEIF/HEIC, Library of Congress: https://www.loc.gov/preservation/digital/formats/fdd/fdd000525.shtml
- AVIF: https://aomediacodec.github.io/av1-avif/
- SVG 2: https://www.w3.org/TR/SVG2/
- libheif: https://github.com/strukturag/libheif
- Access Advance HEVC FAQ: https://accessadvance.com/faq/

### Безопасность загрузки и SVG
- OWASP File Upload Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html
- OWASP ASVS 5.0 V5: https://raw.githubusercontent.com/OWASP/ASVS/v5.0.0/5.0/en/0x14-V5-File-Handling.md
- OWASP Unrestricted File Upload: https://owasp.org/www-community/vulnerabilities/Unrestricted_File_Upload
- Apache Batik / XML Graphics security: https://xmlgraphics.apache.org/security
- Batik script/external resource security: https://xmlgraphics.apache.org/batik/using/scripting/security.html
- ImageMagick security policy: https://imagemagick.org/security-policy/
- ClamAV INSTREAM: https://docs.clamav.net/manual/Usage/ClamdProtocol.html
- GDPR Art. 5: https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32016R0679

### Spring, хранение, облако
- Spring Boot 4.2.1 multipart: https://docs.spring.io/spring-boot/4.2.1/how-to/spring-mvc.html
- Spring Boot multipart properties: https://docs.spring.io/spring-boot/appendix/application-properties/index.html
- Spring uploading files guide: https://spring.io/guides/gs/uploading-files/
- PostgreSQL bytea: https://www.postgresql.org/docs/current/datatype-binary.html
- PostgreSQL Large Objects: https://www.postgresql.org/docs/current/lo-intro.html
- pgJDBC binary data: https://jdbc.postgresql.org/documentation/binary-data/
- Redis data types: https://redis.io/docs/latest/develop/data-types/
- Redis strings, 512 MB: https://redis.io/docs/latest/develop/data-types/strings/
- Redis persistence: https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/
- Amazon S3 overview: https://docs.aws.amazon.com/AmazonS3/latest/userguide/Welcome.html
- S3 security best practices: https://docs.aws.amazon.com/AmazonS3/latest/userguide/security-best-practices.html
- S3 durability: https://docs.aws.amazon.com/AmazonS3/latest/userguide/DataDurability.html
- AWS SDK for Java 2.x S3: https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/examples-s3.html
- Spring Cloud AWS: https://docs.awspring.io/spring-cloud-aws/docs/current/reference/html/index.html
- Azure Blob Storage: https://learn.microsoft.com/en-us/azure/storage/blobs/storage-blobs-introduction
- Azure Blob Java: https://learn.microsoft.com/en-us/azure/storage/blobs/storage-blob-java-get-started
- Google Cloud Storage: https://cloud.google.com/storage/docs/introduction
- GCS Java libraries: https://cloud.google.com/storage/docs/reference/libraries
- MinIO README, статус «no longer maintained»: https://raw.githubusercontent.com/minio/minio/master/README.md
- MinIO docs: https://docs.min.io/
- LocalStack S3: https://docs.localstack.cloud/aws/services/s3/
- Garage S3 compatibility: https://garagehq.deuxfleurs.fr/documentation/reference-manual/s3-compatibility/
- Garage quick start: https://garagehq.deuxfleurs.fr/documentation/quick-start/

### Предобработка / уменьшение
- libvips open file / sequential access: https://www.libvips.org/API/current/ctor.Image.new_from_file.html
- libvips jpegload shrink/autorotate: https://www.libvips.org/API/current/ctor.Image.jpegload.html
- libvips shrinking HOWTO: https://github.com/libvips/libvips/wiki/HOWTO----Image-shrinking

