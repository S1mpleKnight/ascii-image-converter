# EXIF Orientation для JPEG и TIFF — план реализации

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Телефонный JPEG и TIFF с тегом Orientation встают так, как их показывает просмотрщик, до подсчёта высоты ASCII-сетки.

**Architecture:** Остаётся текущий `ImageReader` в `AsciiConverter.convert`. Лимиты стороны и пикселей по-прежнему считаются по stored-размерам до полного чтения. `ignoreMetadata` становится `false`. После `read(0)` и повторной проверки размера растр поворачивается через `EXIFUtilities.findImageOrientation` и `TIFFUtilities.applyOrientation`. Высота сетки считается уже по повёрнутым сторонам. Отдельного пути чтения нет.

**Tech Stack:** Java 25, Spring Boot 4.2.1, TwelveMonkeys ImageIO и `contrib` 3.15.3, JUnit через `.\gradlew.bat test`.

**Spec:** [2026-12-22-quality-first-six-design.md](2026-12-22-quality-first-six-design.md), решение 1 в разделе «Открытые выборы и рекомендации». Пользователь утвердил дизайн («делаем так»). Этот файл покрывает только задачу 1. Задачи 2–6 сюда не входят.

## Global Constraints

- Ядро: свой Java/Spring-конвертер плюс TwelveMonkeys. Chafa и jp2a не подключать.
- Java-класс не больше 500 строк, считая пустые строки и комментарии (`docs/best-practices/java.md`).
- Каждый `record` — отдельный top-level тип в своём `.java` файле. В этой задаче новых `record` нет.
- Тесты вызывают тот же API, что рабочий код: `POST /api/convert`. Не добавлять перегрузки `convert` только ради тестов (`docs/best-practices/junit.md`).
- Один будущий коммит — не больше 300 строк кода. Не коммитить и не пушить, пока пользователь не попросит.
- Не править репозиторий `ascii-converter-front`.
- Не менять лимиты файла, стороны 8192, пикселей 16 777 216, ширины 20…400, `MAX_ASCII_HEIGHT = 400`, `CELL_ASPECT = 0.5`, рампу и luma BT.601.
- `ConvertApiTest.java` не менять. Новые проверки — только в `ConvertExifOrientationTest`.
- Перед правкой открыть `docs/best-practices/java.md`, `junit.md`, `twelvemonkeys.md` и, для строки зависимости, `gradle.md`.
- Зависимость одной строкой `group:artifact:version`. Version catalog не заводить.
- Отступы в Java — табы, как в `AsciiConverter.java`.

Рабочий каталог команд: `H:\IdeaProjects\ascii-image-converter`.

## Review Focus

Эти входы дизайн подразумевает, а тест белого квадрата их не ловит. Проверки стоят в задаче ниже.

1. JPEG 16×8, левая половина белая, правая чёрная, Orientation 6: без поворота сетка широкая и низкая; после задачи высота портретная, верх белый, низ чёрный. Тест: `jpegOrientation6SwapsGridToPortrait`.
2. Тот же растр в TIFF с тегом 274 = 6 даёт ту же портретную сетку. Тест: `tiffOrientation6SwapsGridToPortrait`.
3. JPEG с Orientation 9 (в CIPA DC-008 значение `Other`, reserved) остаётся ландшафтным и отвечает 200, без новой ошибки. Тест: `jpegOrientation9StaysLandscapeWithoutError`.
4. TIFF 16×8 без поворота (тег отсутствует или равен 1) сохраняет stored-стороны. Тест: `tiffWithoutOrientationKeepsStoredSides`.
5. JPEG без APP1/Exif по-прежнему даёт высоту 10 на белом квадрате 8×8. Это уже закреплено `ConvertApiTest.whiteJpegOnDarkBackgroundConverts`. Новый дубль не писать. Полный `.\gradlew.bat test` обязан остаться зелёным.

Лимит 8192 / 16 777 216 уже закреплён `ConvertApiTest.oversizedPngHeaderWithoutRasterReturnsImageTooLargeProblemDetails` и `oversizedPngReturnsImageTooLargeProblemDetails`. Поворот 1–8 не меняет предикат `isOversized`: стороны только меняются местами, произведение то же. Отдельный «бомбовый» JPEG с Orientation 6 этот порядок не доказывает. Порядок держится кодом: обе проверки `isOversized` остаются до `applyOrientation`.

## Карта файлов

| Файл | Действие | Роль |
| --- | --- | --- |
| `build.gradle.kts` | Modify | одна строка `com.twelvemonkeys.contrib:contrib:3.15.3` |
| `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` | Modify | `ignoreMetadata = false`, поворот после второй проверки размера |
| `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java` | Create | контракт HTTP для Orientation 6, 9 и отсутствия тега |

`ConvertController`, `ImageFormat`, `ConvertResponse` и обработчики ошибок не меняются. Сигнатура `convert(InputStream, int, Optional<Integer>, Background)` не меняется.

Новый production-класс не создавать: `AsciiConverter` сейчас 112 строк, добавка около 20 строк. Вынос понадобится только если файл подойдёт к 500 строкам. В этой задаче он не подойдёт.

## Конфликт с кодом: утверждённый путь возможен

Утверждённое решение и код TwelveMonkeys 3.15.3 совпадают. Второй `ImageReader` не нужен.

Сейчас `AsciiConverter` делает `reader.setInput(input, true, true)`. Третий аргумент — `ignoreMetadata`. Документация `ImageReader.setInput` прямо говорит: при `true` последующий `getImageMetadata` может вернуть `null`. Меняется только этот флаг, на `false`. `seekForwardOnly` остаётся `true`.

Порядок в `convert`, который надо сохранить:

1. `getWidth(0)` / `getHeight(0)` — stored-размеры из SOF (JPEG) или из тегов ширины и высоты (TIFF), ещё без поворота.
2. `isOversized` — при превышении `ImageTooLargeException`, до `read`.
3. `read(0)`, проверка `source == null`, вторая `isOversized` по `source.getWidth()` / `source.getHeight()`.
4. `getImageMetadata(0)`, затем `findImageOrientation`, затем `applyOrientation`.
5. Высота сетки по уже повёрнутому `source`.

`JPEGImageReader` 3.15.3 в `getImageMetadata` не вызывает `checkBounds` и собирает метаданные из сегментов, которые `initHeader` уже прочитал внутри `read`. Вызов после `read(0)` для JPEG законен. Контракт Oracle: при `seekForwardOnly` после `read(0)` `minIndex` становится 0, индекс 0 всё ещё допустим.

Собственный `EXIFUtilities.readWithOrientation` читает метаданные до `read`, но сам `read` делает до наших лимитов. Его не вызывать. Если `getImageMetadata(0)` у TIFF после `read(0)` бросит `IndexOutOfBoundsException`, единственный допустимый сдвиг: снять метаданные тем же reader после первой проверки размера и до `read(0)`, а `applyOrientation` всё равно вызвать после `read(0)` и после второй проверки размера. Это не новый путь чтения.

Имена в стандартных метаданных не равны градусам. И JPEG-, и TIFF-плагин 3.15.3 кладут тег 6 в `ImageOrientation` со значением `Rotate270`. `Orientation.Rotate270.value()` возвращает целое 6. `TIFFUtilities.applyOrientation` для 6 делает `quadrantRotate(1)`: положительный квадрант крутит ось +X к оси +Y. У растра ось Y смотрит вниз, поэтому это 90° по часовой на экране. Для кадра «левое белое, правое чёрное» верх становится белым, низ чёрным, stored 16×8 становится 8×16. В тест TIFF писать атрибут `Rotate270`, не `Rotate90`. `Rotate90` в этом плагине — тег 8, и верх получится чёрным.

Расхождение, которое эта задача не чинит. У TIFF-плагина 3.15.3 строки для тегов 5 и 7 не совпадают с enum `Orientation`, через который проходит `findImageOrientation(...).value()`. Для тега 6, а также для 1, 2, 3, 4 и 8, круг сходится. Для 5 и 7 на TIFF целое, которое вернёт `.value()`, не равно исходному тегу. JPEG для тех же чисел с enum сходится. Ручную таблицу поправок не добавлять и тесты на 5 и 7 не писать: это был бы второй смысл поверх утверждённых двух вызовов. Телефонный портрет — тег 6.

Фикстура JPEG. Набросок в общем плане шести задач говорит «минимальный APP1 и TIFF little-endian». Reader 3.15.3 так файл не увидит. `getExif()` берёт APP1 только с идентификатором `Exif`, а `parseExif` ждёт после идентификатора байт выравнивания и TIFF. Голая TIFF-структура сразу после `FF E1` даст `Normal`, и тест упадёт не из-за поворота. Каноническая сборка — та, что уже есть в тесте библиотеки `createJPEGWithExifOrientation`: big-endian `MM`, заголовок `Exif\0\0`. Little-endian сам по себе законный TIFF, но в этой задаче один layout, чтобы исполнитель не выбирал.

`findImageOrientation(null)` и неизвестная строка возвращают `Orientation.Normal`, не `null` и не исключение. Отдельной ошибки на битый Orientation нет.

---

### Task 1: EXIF Orientation для JPEG/TIFF

**Files:**

- Modify: `build.gradle.kts` (блок `dependencies`)
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` (`setInput` около строки 40, блок после второй `isOversized` около строк 50–56)
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java`

**Interfaces:**

- Consumes: `AsciiConverter.convert(InputStream imageStream, int width, Optional<Integer> height, Background background)`.
- Produces: тот же `convert`. После возврата из чтения `source.getWidth()` и `source.getHeight()` — уже ориентированные стороны. Задачи 2–6, когда до них дойдёт очередь, считают сетку по этим сторонам. Нового метода в публичном API нет.

**Не делать:** см. раздел в конце задачи. Код приложения в шагах ниже не расписывается целиком: у поворота два вызова библиотеки, у теста — имена, утверждения и layout фикстуры.

- [ ] **Step 1: Write the failing test**

Создать `ConvertExifOrientationTest`. Класс и методы без `public`. Аннотации и импорт MockMvc скопировать с `ConvertApiTest`: `@SpringBootTest`, `@AutoConfigureMockMvc`, импорт `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`. Поле `@Autowired MockMvc mockMvc`.

Общий растр фикстур 16×8, `TYPE_INT_RGB`: `x < 8` белый, `x >= 8` чёрный. Сборка только в тесте.

Запрос всех четырёх методов: `POST /api/convert`, часть `file`, `width=20`, `background=dark`, заголовок `Accept-Language: en`.

`jpegOrientation6SwapsGridToPortrait`:

- status 200
- `$.width` = 20
- `$.height` = 20
- в `$.ascii` ровно 20 строк; строка 0 равна `"@".repeat(20)`; строка 19 равна `" ".repeat(20)`
- средние строки не закреплять: bilinear на границе белого и чёрного их смешает

Ожидаемая высота: `round(20 * 16/8 * 0.5) = 20`. Без поворота было бы `round(20 * 8/16 * 0.5) = 5`. Белый на `dark` — luma 255, индекс 9 рампы `" .:-=+*#%@"`, символ `@`. Чёрный — пробел. Верх белый и низ чёрный следуют из тега 6 и `quadrantRotate(1)`, не из имени `Rotate270`.

`tiffOrientation6SwapsGridToPortrait`: те же четыре утверждения, файл `image/tiff`.

`jpegOrientation9StaysLandscapeWithoutError`:

- status 200
- `$.width` = 20
- `$.height` = 5
- тело не Problem Details

`tiffWithoutOrientationKeepsStoredSides`:

- status 200
- `$.width` = 20
- `$.height` = 5

JPEG с тегом собирать так. `ImageIO.write` рисунка в JPEG. Сразу после первых двух байт (`FF D8`) вставить APP1, хвост JPEG писать как был:

- маркер `0xFFE1`
- длина сегмента = `2 + 6 + tiff.length` (поле длины считает само себя, идентификатор и TIFF, но не маркер)
- байты `Exif\0\0` в US-ASCII
- TIFF big-endian одним IFD0 и одним тегом

TIFF внутри APP1, `DataOutputStream` (big-endian):

- `MM`, short 42, int 8 — смещение IFD
- short 1 — число записей
- short `0x0112`, short 3 (SHORT), int 1, short `6` или `9`, short 0 — значение короткого типа лежит в первых двух байтах четырёхбайтового поля
- int 0 — следующего IFD нет

Для Orientation 6 в это поле пишется 6, для теста значения 9 пишется 9. Других IFD и других тегов в APP1 нет: тег 274 относится к 0th IFD, а плагин 3.15.3 ещё не ограничен PR 1428 и может взять Orientation из IFD1, если в IFD0 тега нет.

TIFF с тегом 6 писать штатным `ImageWriter` формата `TIFF`, не новым production-API:

- `getDefaultImageMetadata`
- `mergeTree` формата `javax_imageio_1.0`
- дерево: корень `javax_imageio_1.0`, дочерний `Dimension`, дочерний `ImageOrientation` с атрибутом `value` = `Rotate270`
- `writer.write` с этим metadata, затем `dispose`

`setFromTree` с деревом из одного `Dimension` не вызывать: он соберёт IFD заново и может потерять ширину и полосы. `ImageIO.write` без metadata — фикстура «тега нет». Writer может записать Orientation 1; для `applyOrientation` это тот же кадр без поворота.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertExifOrientationTest
```

Ожидание: FAIL у `jpegOrientation6SwapsGridToPortrait` и `tiffOrientation6SwapsGridToPortrait`. Высота будет 5, либо верх и низ не совпадут с белым и чёрным. `jpegOrientation9StaysLandscapeWithoutError` и `tiffWithoutOrientationKeepsStoredSides` уже зелёные: сейчас тег не применяется. Если падает сборка TIFF или JPEG из-за фикстуры, чинить фикстуру, а не `AsciiConverter`.

- [ ] **Step 3: Apply orientation after the existing size checks**

В `build.gradle.kts` рядом с остальными строками TwelveMonkeys 3.15.3 добавить:

```kotlin
implementation("com.twelvemonkeys.contrib:contrib:3.15.3")
```

Другие версии и артефакты не менять. `common-image` в этой задаче не добавлять.

В `AsciiConverter` заменить `reader.setInput(input, true, true)` на `reader.setInput(input, true, false)`.

Обе проверки `isOversized` оставить на stored-размерах, до поворота.

После второй успешной проверки размера вызвать приватный метод того же класса:

```java
private static BufferedImage applyStoredOrientation(BufferedImage source, IIOMetadata metadata)
```

Тело — ровно утверждённые вызовы, без своей таблицы тегов:

```java
int orientation = EXIFUtilities.findImageOrientation(metadata).value();
return TIFFUtilities.applyOrientation(source, orientation);
```

Аргумент metadata — `reader.getImageMetadata(0)`. Результат записать обратно в `source` до формулы `proportionalHeight`. `null` и неизвестное значение обрабатывает библиотека: она возвращает `Normal`, а `applyOrientation` для 1 возвращает тот же `BufferedImage`. Свой `if` на `null` и свой `switch` по 1…8 не писать.

Импорты: `javax.imageio.metadata.IIOMetadata`, `com.twelvemonkeys.contrib.exif.EXIFUtilities`, `com.twelvemonkeys.contrib.tiff.TIFFUtilities`.

`reader.dispose()` в `finally` не трогать. Метаданные читать до `dispose`.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertExifOrientationTest
.\gradlew.bat test
```

Ожидание: оба раза `BUILD SUCCESSFUL`. Четыре новых метода зелёные. `whiteJpegOnDarkBackgroundConverts` по-прежнему ждёт высоту 10.

- [ ] **Step 5: Commit only if the user asks**

Не коммитить и не пушить из этого плана самому. Если пользователь попросит, сообщение ровно такое:

```
feature: apply EXIF orientation before ASCII grid
```

В коммит входят только три файла этой задачи. Строк кода в diff должно быть не больше 300.

### Не делать

- Не вызывать `EXIFUtilities.readWithOrientation` ни в одной перегрузке.
- Не ставить `ignoreMetadata = true`.
- Не применять поворот к числам `getWidth` / `getHeight` до `isOversized` и не двигать вторую проверку размера после `applyOrientation`.
- Не писать второй reader, свой разбор APP1 в production и свою матрицу 1…8.
- Не чинить в этой задаче расхождение имён TIFF для тегов 5 и 7.
- Не менять `CELL_ASPECT`, рампу, luma, альфу, resample, dither.
- Не трогать фронт, `ConvertApiTest`, контроллер, `ImageFormat`, сообщения об ошибках.
- Не добавлять `record` и не добавлять перегрузку `convert`.
- Не поднимать TwelveMonkeys выше 3.15.3 и не добавлять `common-image` ради этой задачи.
- Не коммитить и не пушить без отдельной просьбы. Не править `docs/roadmap.md`, `docs/journal.md`, `docs/plans/README.md`, общий план шести задач и файл дизайна.

## Оценка, механизмы, доказательства

### Оценка

- Классы: меняется `AsciiConverter` (112 строк, станет примерно 130–140). Новый production-класс не нужен. Новый тестовый класс один. `build.gradle.kts` — плюс одна строка. `ConvertController` и `ImageFormat` не затрагиваются.
- Объём будущего коммита: примерно 180–250 строк кода (тест с двумя сборщиками фикстур даёт основную массу). Потолок 300 строк не выбирается. Потолок 500 строк на класс не выбирается.
- Риск низкий в production и средний в фикстуре. Ошибочный APP1 без `Exif\0\0` или TIFF-атрибут `Rotate90` вместо `Rotate270` дают зелёный тест не на том кадре. Алгоритм поворота уже лежит в `contrib` 3.15.3. Регрессия белого JPEG и лимита PNG закрывается существующим `ConvertApiTest`.

### Механизмы

Тот же `ImageReader`, который уже выбирает `ImageIO.getImageReaders`. Для JPEG это TwelveMonkeys `JPEGImageReader`: ширина — `SOF.samplesPerLine`, высота — `SOF.lines`, оба до декодирования энтропии. EXIF читается из APP1 с идентификатором `Exif`. `JPEGImage10Metadata.getExifOrientation` переводит тег 274 из каталога EXIF в узел стандартного формата `javax_imageio_1.0` / `Dimension` / `ImageOrientation`. Для числа 6 атрибут равен `Rotate270`.

Для TIFF тот же шаг делает `TIFFImageMetadata`: тег 274 = 6 тоже становится `Rotate270`. Отдельной ветки «если JPEG, иначе TIFF» в `AsciiConverter` нет. Нет узла или узел незнакомый — `findImageOrientation` возвращает `Normal`.

Поворот — `TIFFUtilities.applyOrientation(BufferedImage, int)`. Целое берётся из `Orientation.value()`, это число TIFF 1…8, не градусы и не имя `Rotate270`. Для 6 библиотека меняет стороны местами и поворачивает растр на один положительный квадрант. Значение 1 возвращает тот же объект без `AffineTransformOp`.

Место в пайплайне: после второй проверки stored-размера и до `round(width * height / width * CELL_ASPECT)`. Контроллер, лимиты файла и Problem Details не участвуют. PNG, GIF, BMP и WebP без стандартного `ImageOrientation` остаются как были: библиотека отдаёт `Normal`.

### Доказательства

Стандарт. CIPA DC-008-2012, *Exchangeable image file format for digital still cameras: Exif Version 2.3*, Camera & Imaging Products Association, редакция декабря 2012 (технически то же, что JEITA CP-3451C). Текст взят из открытого PDF, не из пересказа:

> Orientation. The image orientation viewed in terms of rows and columns. Tag = 274 (112.H). Type = SHORT. Count = 1. Default = 1. … 6 = The 0th row is the visual right-hand side of the image, and the 0th column is the visual top. … Other = reserved.

https://cipa.jp/std/documents/e/DC-008-2012_E.pdf

Отсюда тест: значение 6 описывает, где в кадре лежит нулевая строка и нулевой столбец, а не «поменять ширину и высоту». Значение вне 1…8 стандарт помечает как reserved, поэтому задача не заводит новую ошибку.

Популярная статья. Dave Perrett, *EXIF orientation handling is a ghetto*, 28 июля 2012:

> One of these tags specifies the orientation of the photo, and has 8 possible values which cover every possible combination of rotation and mirroring of an image. This enables you to take a picture with your camera sideways or upside-down … and stand a reasonable chance of having it display properly.

Там же про стороны, которые путают вёрстку:

> Is a 640x480 landscape picture with a 90° rotation tag technically landscape or portrait? Is it 640x480 or 480x640? (Short answer - it depends).

https://www.daveperrett.com/articles/2012/07/28/exif-orientation-handling-is-a-ghetto/

Это причина считать высоту сетки после поворота, а не по stored-сторонам SOF.

Официальная документация механизма, которым задача пользуется.

Oracle, Java SE 25, *Standard (Plug-in Neutral) Metadata Format Specification*. Узел `ImageOrientation`: «The desired orientation of the image in terms of flips and counter-clockwise rotations». Допустимые значения включают `Normal`, `Rotate90`, `Rotate180`, `Rotate270`, `FlipH`, `FlipV`, `FlipHRotate90`, `FlipVRotate90`.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/metadata/doc-files/standard_metadata.html

`Rotate270` в этой спецификации — 270° против часовой, то есть 90° по часовой. Поэтому плагин кладёт EXIF 6 в строку `Rotate270`, а не в `Rotate90`.

Oracle, Java SE 25, `ImageReader.setInput`:

> The ignoreMetadata parameter, if set to true, allows the reader to disregard any metadata encountered during the read. Subsequent calls to the getStreamMetadata and getImageMetadata methods may return null.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/imageio/ImageReader.html

Oracle, Java SE 25, `AffineTransform.quadrantRotate`: поворот на положительное число квадрантов ведёт точки с положительной оси X к положительной оси Y. Это направление поворота внутри `applyOrientation` для тега 6.

https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/geom/AffineTransform.html

TwelveMonkeys 3.15.3, `EXIFUtilities.findImageOrientation` (Harald Kuhr, исходник тега `twelvemonkeys-3.15.3`): если тега нет или значение не совпало, возвращается `Normal`, не `null`. Тот же класс в `readWithOrientation` сначала читает кадр целиком; этот метод задача не вызывает, потому что чтение там раньше проверки лимита.

https://github.com/haraldk/TwelveMonkeys/blob/twelvemonkeys-3.15.3/contrib/src/main/java/com/twelvemonkeys/contrib/exif/EXIFUtilities.java

`TIFFUtilities.applyOrientation(BufferedImage, int)` того же тега: ветка `ORIENTATION_RIGHTTOP` (целое 6) помечена как поворот на 90° и вызывает `quadrantRotate(1)`.

https://github.com/haraldk/TwelveMonkeys/blob/twelvemonkeys-3.15.3/contrib/src/main/java/com/twelvemonkeys/contrib/tiff/TIFFUtilities.java

Страница Aware Systems с таблицей тега 274 отдала 404. Вместо неё процитирован PDF CIPA. Номер страницы PDF не указываю: извлечение текста не сохранило устойчивый номер листа.
