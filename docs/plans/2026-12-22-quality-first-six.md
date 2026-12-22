# Первые шесть доработок качества: план реализации

> **For agentic workers:** выполнять задачи строго по порядку 1→6. Шаги с `- [ ]`. Код приложения в этом документе не пишется заранее: исполнитель реализует по шагам. Коммит только если пользователь отдельно попросил.

**Goal:** Провести шесть пунктов качества из `docs/roadmap.md` через текущий `AsciiConverter`, не меняя ядро сервиса.

**Architecture:** Тот же `POST /api/convert` и тот же tone-based путь. После чтения кадра применяются Orientation, уменьшение с альфой, сведение на фон страницы, luma, рампа и dither. Новые зависимости — только артефакты TwelveMonkeys 3.15.3.

**Tech Stack:** Java 25, Spring Boot 4.2.1, TwelveMonkeys ImageIO 3.15.3, JUnit через `.\gradlew.bat test`.

**Spec:** [2026-12-22-quality-first-six-design.md](2026-12-22-quality-first-six-design.md)

## Global Constraints

- Ядро: свой Java/Spring-конвертер плюс TwelveMonkeys. Chafa и jp2a не подключать.
- Java-класс не больше 500 строк, считая пустые строки и комментарии (`docs/best-practices/java.md`).
- Каждый `record` — отдельный top-level тип в своём `.java` файле.
- Тесты вызывают тот же API, что рабочий код. Не добавлять перегрузки в production только ради тестов (`docs/best-practices/junit.md`).
- Один будущий коммит — не больше 300 строк кода. Не коммитить и не пушить, пока пользователь не попросит.
- Не править репозиторий `ascii-converter-front`.
- Не менять лимиты файла 50 МБ, стороны 8192, пикселей 16 777 216, ширины 20…400, `MAX_ASCII_HEIGHT = 400`.
- Luma остаётся BT.601: `0.299 R + 0.587 G + 0.114 B`.
- `ConvertApiTest.java` уже 711 строк: новые тесты качества — в новых классах. В `ConvertApiTest` допустима только правка ожидаемых чисел высоты в задаче 6.
- Перед правкой Java, Gradle, Web MVC, Problem Details, TwelveMonkeys и тестов открыть соответствующий файл в `docs/best-practices/`.
- Порядок задач обязателен: 2 опирается на сохранённую альфу, 3 — на ARGB-сетку, 5 — на выбор рампы из задачи 4, 6 меняет высоту после того, как предыдущие шаги уже стабилизировали тон.

Рабочий каталог команд: `H:\IdeaProjects\ascii-image-converter`.

Проверка всего модуля после каждой задачи:

```
.\gradlew.bat test
```

Ожидание: `BUILD SUCCESSFUL`.

---

## Review Focus

Эти входы спецификация подразумевает, а узкие тесты «белого квадрата» не ловят. Проверки стоят в задачах-владельцах.

1. JPEG или TIFF с Orientation 6 и сторонами 16×8: без поворота сетка была бы низкой и широкой по смыслу кадра; после задачи 1 высота считается по портрету. Тест: задача 1, `jpegOrientation6SwapsGridToPortrait`.
2. Полностью прозрачный PNG на `light`: сейчас альфа садится на чёрный и даёт `@`; после задачи 2 ячейка должна стать пробелом. Тест: задача 2, `transparentPngOnLightBackgroundBecomesSpaces`.
3. Тот же прозрачный PNG на `dark` остаётся пробелами. Тест: задача 2, `transparentPngOnDarkBackgroundStaysSpaces`.
4. Неизвестное значение `ramp` даёт 400 Problem Details, а не 500. Тест: задача 4, `unknownRampReturnsEnglishProblemDetails`.
5. Равномерный серый, который не лежит на ступени короткой рампы, без dither даёт одно и то же полотно; после dither в кадре появляются оба соседних глифа. Тест: задача 5, `midGrayOnShortRampUsesTwoNeighborGlyphs`.

---

## Карта файлов

| Файл | Задача | Роль |
| --- | --- | --- |
| `build.gradle.kts` | 1, 3 | `contrib` и явный `common-image` |
| `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` | 1–6 | чтение, порядок шагов, сетка, тон |
| `src/main/java/ivan/zelezinski/ascii/ConvertController.java` | 4 | поле `ramp` |
| `src/main/java/ivan/zelezinski/ascii/Ramp.java` | 4 | enum `SHORT` / `LONG` |
| `src/main/java/ivan/zelezinski/ascii/AsciiRamps.java` | 4 | строки рамп, если `AsciiConverter` иначе расползётся |
| `src/main/resources/messages.properties` | 4 | `invalid-ramp` |
| `src/main/resources/messages_ru.properties` | 4 | `invalid-ramp` |
| `src/main/java/ivan/zelezinski/ascii/ConvertExceptionHandler.java` | 4 | `parameterErrorCode` для `ramp` |
| `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java` | 1 | Orientation |
| `src/test/java/ivan/zelezinski/ascii/ConvertAlphaBackgroundTest.java` | 2 | альфа |
| `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java` | 3 | resample не ломает сплошной кадр |
| `src/test/java/ivan/zelezinski/ascii/ConvertRampTest.java` | 4 | выбор рампы |
| `src/test/java/ivan/zelezinski/ascii/ConvertDitherTest.java` | 5 | dither |
| `src/test/java/ivan/zelezinski/ascii/ConvertApiTest.java` | 6 | только числа высоты |
| `src/test/java/ivan/zelezinski/ascii/ConvertCellAspectTest.java` | 6 | новая пропорция |

Новые production-классы держать короткими. Если `AsciiConverter` подходит к 500 строкам, вынести поворот, resample, сведение альфы или dither в отдельные классы того же пакета. Не класть несколько `record` в один файл.

Целевой порядок внутри `convert` после всех шести задач:

1. Прочитать кадр с метаданными, проверить лимиты по stored-размерам, применить Orientation.
2. Посчитать высоту сетки по уже ориентированным сторонам и текущему `CELL_ASPECT`.
3. Уменьшить кадр в растр с альфой.
4. Свести альфу на фон `background`.
5. Посчитать тон; на короткой рампе прогнать dither; собрать строку.

---

### Task 1: EXIF Orientation для JPEG/TIFF

**Files:**
- Modify: `build.gradle.kts`
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java`

**Interfaces:**
- Consumes: текущий `AsciiConverter.convert(InputStream, int, Optional<Integer>, Background)`.
- Produces: тот же `convert`. После чтения `source.getWidth()` и `source.getHeight()` — уже ориентированные стороны. Последующие задачи считают сетку по этим сторонам.

**Не делать:** не вызывать `EXIFUtilities.readWithOrientation` вместо текущего reader: этот метод читает растр до проверки `MAX_SOURCE_SIDE` и `MAX_SOURCE_PIXELS`. Не применять Orientation к stored-размерам до проверки лимита. Не трогать фронт. Не добавлять тесты в `ConvertApiTest`.

- [ ] **Step 1: Write the failing test**

Создать `ConvertExifOrientationTest` с `@SpringBootTest` и `@AutoConfigureMockMvc`, по образцу `ConvertApiTest`.

Фикстура JPEG 16×8: левая половина 8×8 белая, правая 8×8 чёрная, в APP1 тег Orientation = 6. После применения Orientation кадр становится 8×16: верх белый, низ чёрный.

Проверки метода `jpegOrientation6SwapsGridToPortrait`:

- `POST /api/convert` с `width=20`, `background=dark`
- `status` 200
- `$.width` = 20
- `$.height` = 20 (`round(20 * 16/8 * 0.5)`; без поворота было бы 5)
- первая строка `ascii` состоит из 20 символов `@`
- последняя строка состоит из 20 пробелов

Второй метод `tiffWithoutOrientationKeepsStoredSides`: TIFF 16×8 без Orientation, те же цвета, `width=20`, `background=dark` → `$.height` = 5.

Сборка JPEG с EXIF — в самом тесте, без нового production-API. Минимальный APP1: после `FF D8` сегмент `FF E1`, TIFF little-endian, один IFD с тегом 0x0112 тип SHORT значение 6.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertExifOrientationTest
```

Ожидание: FAIL. `jpegOrientation6SwapsGridToPortrait` получит height 5 или перепутанные строки, потому что Orientation ещё не применяется.

- [ ] **Step 3: Apply orientation after the existing size checks**

В `build.gradle.kts` добавить:

```
implementation("com.twelvemonkeys.contrib:contrib:3.15.3")
```

В `AsciiConverter.convert`:

- заменить `reader.setInput(input, true, true)` на `reader.setInput(input, true, false)`, иначе метаданные отбрасываются;
- проверки `isOversized` по `reader.getWidth(0)` / `getHeight(0)` и повторно по decoded `source` оставить на stored-размерах, до поворота;
- после успешного `reader.read(0)` и второй проверки размера:
  - `IIOMetadata metadata = reader.getImageMetadata(0)`;
  - `int orientation = EXIFUtilities.findImageOrientation(metadata).value()`;
  - `source = TIFFUtilities.applyOrientation(source, orientation)`;
- высоту сетки считать уже по повёрнутому `source`.

`findImageOrientation` при отсутствии тега возвращает Normal. Отдельной ошибки на битый Orientation нет.

Импорты: `javax.imageio.metadata.IIOMetadata`, `com.twelvemonkeys.contrib.exif.EXIFUtilities`, `com.twelvemonkeys.contrib.tiff.TIFFUtilities`.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertExifOrientationTest
.\gradlew.bat test
```

Ожидание: PASS, существующие тесты без Orientation зелёные.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: apply EXIF orientation before ASCII grid`

---

### Task 2: Альфа на фон страницы

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertAlphaBackgroundTest.java`

**Interfaces:**
- Consumes: ориентированный `BufferedImage source` из задачи 1; `Background background`.
- Produces: уменьшение больше не обязано отдавать непрозрачный `TYPE_INT_RGB`. До задачи 3 допустим промежуточный ARGB. `toAscii` получает уже сведённый непрозрачный кадр. Цвета фона: dark `0x000000`, light `0xf5f5f5`.

**Не делать:** не сводить альфу до resample. Не оставлять `TYPE_INT_RGB` как холст уменьшения: `drawImage` снова посадит альфу на чёрный. Не менять формулу luma. Не править фронт.

- [ ] **Step 1: Write the failing test**

`ConvertAlphaBackgroundTest`, MockMvc.

Фикстура: PNG 8×8, `TYPE_INT_ARGB`, все пиксели `0x00000000`.

`transparentPngOnLightBackgroundBecomesSpaces`: `width=20`, `background=light` → сетка 20×10 из пробелов.

`transparentPngOnDarkBackgroundStaysSpaces`: тот же файл, `background=dark` → сетка 20×10 из пробелов.

`opaqueWhitePngOnLightBackgroundStaysSpaces`: обычный белый PNG, `background=light` → пробелы, как сейчас.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAlphaBackgroundTest
```

Ожидание: FAIL на `transparentPngOnLightBackgroundBecomesSpaces` — сейчас будет `@`.

- [ ] **Step 3: Keep alpha through scale, then composite**

В `scale` создавать холст `TYPE_INT_ARGB`, не заливать его чёрным через RGB-тип.

После `scale` вызвать сведение сетки на фон:

- для каждого пикселя `a`, `r`, `g`, `b`;
- фон dark: `br=0, bg=0, bb=0`; light: `br=0xf5, bg=0xf5, bb=0xf5`;
- `out = round(c * a/255 + bc * (1 - a/255))` по каждому каналу;
- записать непрозрачный RGB.

`toAscii` по-прежнему читает RGB. Формула luma не меняется.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAlphaBackgroundTest
.\gradlew.bat test
```

Ожидание: PASS. Белые и чёрные непрозрачные фикстуры ведут себя как раньше.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: composite image alpha onto page background`

---

### Task 3: Качественный resample вместо bilinear Graphics2D

**Files:**
- Modify: `build.gradle.kts`
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java`

**Interfaces:**
- Consumes: ориентированный кадр с альфой из задач 1–2; целевые `width` и `gridHeight`.
- Produces: `scale(BufferedImage source, int width, int height)` возвращает уменьшенный кадр с альфой. Сведение на фон из задачи 2 идёт после этого метода.

**Не делать:** не возвращать единственный bilinear `Graphics2D` как основной путь. Не сводить альфу внутри `ResampleOp`. Не подключать libvips. Не писать тест, который требует побайтового совпадения с Lanczos: достаточно, что сплошной кадр и текущие API-тесты живы, а в коде больше нет `VALUE_INTERPOLATION_BILINEAR` как единственного фильтра.

- [ ] **Step 1: Write the failing test**

Пока `scale` ещё на `Graphics2D`, тест `solidWhitePngStillConvertsAfterResample` сам по себе может пройти. Поэтому красный шаг этой задачи — проверка исходника плюс регрессия API.

В `ConvertResampleTest`:

- `solidWhitePngStillConvertsAfterResample`: белый PNG 8×8, `width=20`, `background=dark` → 20×10 из `@`.
- Отдельный метод читает `AsciiConverter.java` как текст и проверяет, что в файле есть `ResampleOp` и `FILTER_LANCZOS`. Это страховка, что замена действительно произошла. Основной контракт по-прежнему HTTP.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertResampleTest
```

Ожидание: FAIL на проверке, что в `AsciiConverter.java` есть `FILTER_LANCZOS`.

- [ ] **Step 3: Replace Graphics2D scale with ResampleOp**

В `build.gradle.kts` добавить явную зависимость, даже если `contrib` уже тянет `common-image`:

```
implementation("com.twelvemonkeys.common:common-image:3.15.3")
```

`scale`:

```java
BufferedImageOp resampler = new ResampleOp(width, height, ResampleOp.FILTER_LANCZOS);
return resampler.filter(source, null);
```

Удалить `Graphics2D`, `RenderingHints` и создание `TYPE_INT_RGB` из `scale`. Импорты: `com.twelvemonkeys.image.ResampleOp`, `java.awt.image.BufferedImageOp`.

Если меньшая сторона входа или выхода не больше support фильтра, `ResampleOp` сам падает обратно на bilinear. Это поведение библиотеки, отдельно не обходить.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertResampleTest
.\gradlew.bat test
```

Ожидание: PASS.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: resample ASCII grid with Lanczos`

---

### Task 4: Длинная рампа и выбор рампы

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/Ramp.java`
- Create: `src/main/java/ivan/zelezinski/ascii/AsciiRamps.java` (если строки не остаются константами `AsciiConverter`)
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- Modify: `src/main/java/ivan/zelezinski/ascii/ConvertController.java`
- Modify: `src/main/java/ivan/zelezinski/ascii/ConvertExceptionHandler.java`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_ru.properties`
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertRampTest.java`

**Interfaces:**
- Consumes: `convert(..., Background background)` из предыдущих задач.
- Produces:
  - `enum Ramp { SHORT, LONG }`
  - `AsciiConverter.convert(InputStream imageStream, int width, Optional<Integer> height, Background background, Ramp ramp)`
  - поле формы `ramp`: отсутствует → `SHORT`; `short` → `SHORT`; `long` → `LONG`; иначе `InvalidConvertRequestException("invalid-ramp")`
  - `AsciiRamps.SHORT` = `" .:-=+*#%@"`
  - `AsciiRamps.LONG` = разворот 70 знаков Бурка, индекс 0 — пробел, последний символ — `$`

Строка Бурка black→white, как в статье 1997 года:

```
$@B%8&WM#*oahkbdpqwmZO0QLCJUYXzcvunxrjft/\|()1{}[]?-_+~<>i!lI;:,"^`'. 
```

В Java обратный слэш писать как `\\`. После разворота длина 70, `charAt(0) == ' '`, `charAt(69) == '$'`. Индекс по-прежнему `round(tone / 255.0 * (ramp.length() - 1))`.

**Не делать:** не менять рампу по умолчанию на длинную. Не добавлять перегрузку `convert` без `Ramp`. Не править фронт и не добавлять поле в `ascii-converter-front`. Не включать dither в этой задаче.

- [ ] **Step 1: Write the failing test**

`ConvertRampTest`:

- `omittedRampKeepsShortRampAtSigns`: белый PNG, `width=20`, `background=dark`, без `ramp` → `@`.
- `shortRampWhiteJpegOnDarkBackgroundConverts`: то же с `ramp=short`.
- `longRampWhitePngOnDarkBackgroundEndsWithDollar`: `ramp=long` → каждая ячейка `$`, не `@`.
- `longRampBlackPngOnDarkBackgroundIsSpaces`: чёрный PNG, `ramp=long`, `background=dark` → пробелы.
- `unknownRampReturnsEnglishProblemDetails`: `ramp=medium` → 400, title `Invalid ramp`, detail `Ramp must be short or long.`
- `unknownRampReturnsRussianProblemDetails`: тот же запрос, `Accept-Language: ru` → `Некорректная рампа` / `Рампа должна быть short или long.`

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertRampTest
```

Ожидание: FAIL. Поле `ramp` контроллер пока игнорирует, длинная рампа не выбирается.

- [ ] **Step 3: Add ramp parameter and messages**

`ConvertController.convert` принимает `@RequestParam(name = "ramp", required = false) String ramp`. Разбор рядом с `parseBackground`. Вызов сервиса передаёт `Ramp`.

`ConvertExceptionHandler.parameterErrorCode`: если имя параметра `ramp`, вернуть `invalid-ramp`.

Сообщения:

```
invalid-ramp.title=Invalid ramp
invalid-ramp.detail=Ramp must be short or long.
```

```
invalid-ramp.title=Некорректная рампа
invalid-ramp.detail=Рампа должна быть short или long.
```

`toAscii` берёт строку из выбранного `Ramp`. Старую константу `RAMP` заменить на `AsciiRamps.SHORT` либо оставить `RAMP` как алиас короткой — в тестах API это не видно. Длина индекса больше не зашита как `9`.

Все существующие вызовы `asciiConverter.convert` в контроллере должны передавать `Ramp`. Других production-вызовов нет.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertRampTest
.\gradlew.bat test
```

Ожидание: PASS. Запросы без `ramp` совпадают с прежним ответом.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: add optional long ASCII ramp`

---

### Task 5: Dither на короткой рампе

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertDitherTest.java`
- Create: helper class `FloydSteinberg` in the same package if `AsciiConverter` would grow too far

**Interfaces:**
- Consumes: `Ramp` из задачи 4; сетка после сведения альфы; тон dark = luma, light = `255 − luma`.
- Produces: для `Ramp.SHORT` индекс ячейки берётся после Floyd–Steinberg по сетке тона. Для `Ramp.LONG` индекс считается как сейчас, без dither.

Алгоритм: обойти сетку сверху вниз, слева направо. Для ячейки взять тон плюс накопленную ошибку, выбрать ближайший уровень `index * 255 / (rampLength - 1)`, ошибку `actual − level` раздать 7/16 вправо, 3/16 влево-вниз, 5/16 вниз, 1/16 вправо-вниз. Края обрезать. Серпантин не включать: так проще повторить тест.

**Не делать:** не вызывать `DiffusionDither`. Не включать dither на длинной рампе. Не добавлять поле API `dither`. Не ломать сплошной белый и сплошной чёрный: на них ошибка нулевая, `@` и пробел остаются.

- [ ] **Step 1: Write the failing test**

`ConvertDitherTest`:

- `solidWhitePngOnShortRampStaysAtSigns`: белый PNG, без `ramp` → все `@`.
- `solidBlackPngOnShortRampStaysSpaces`: чёрный PNG, `background=dark` → все пробелы.
- `midGrayOnShortRampUsesTwoNeighborGlyphs`: PNG 8×8 цвета `RGB(128, 128, 128)`, `width=20`, `background=dark`, без `ramp`. Ближайший уровень короткой рампы для luma 128 — один символ; после Floyd–Steinberg в `ascii` встречаются оба соседних глифа этой ступени, различных символов не меньше двух.
- `midGrayOnLongRampKeepsNearestGlyph`: тот же серый PNG, `ramp=long` → все ячейки равны одному символу ближайшего уровня длинной рампы.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertDitherTest
```

Ожидание: FAIL на `midGrayOnShortRampUsesTwoNeighborGlyphs`. Сейчас равномерный серый даёт одно полотно одного символа.

- [ ] **Step 3: Apply Floyd–Steinberg only for the short ramp**

В `toAscii` сначала заполнить `double[][] tone` размером сетки. Если `ramp == Ramp.SHORT`, заменить выбор индекса на проход Floyd–Steinberg по этой матрице. Если `ramp == Ramp.LONG`, оставить `round(tone / 255.0 * (length - 1))`.

Не менять luma и инверсию фона: dither работает уже по тону.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertDitherTest
.\gradlew.bat test
```

Ожидание: PASS. Сплошные кадры без `ramp` совпадают с прежними ответами.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: dither short ASCII ramp`

---

### Task 6: CELL_ASPECT под IBM Plex Mono

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` (`CELL_ASPECT`)
- Modify: `src/test/java/ivan/zelezinski/ascii/ConvertApiTest.java` (только ожидаемые высоты)
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertCellAspectTest.java`

**Interfaces:**
- Consumes: ориентированные стороны кадра из задачи 1; формула высоты та же.
- Produces: `CELL_ASPECT = 0.6 / 1.05`. Автовысота: `min(400, max(1, round(width * imgH / imgW * CELL_ASPECT)))`.

Ожидаемые высоты после замены `0.5` на `0.6 / 1.05` (посчитать в тесте той же формулой, не магическим «примерно 0.57»):

- квадрат, width 20 → `round(20 * 0.6 / 1.05)` = 11
- квадрат, width 100 → `round(100 * 0.6 / 1.05)` = 57
- квадрат, width 400 → `round(400 * 0.6 / 1.05)` = 229
- портрет 8×16, width 400 → `min(400, round(400 * 16/8 * 0.6 / 1.05))` = 400
- JPEG Orientation 6 из задачи 1, stored 16×8, width 20 → `round(20 * 16/8 * 0.6 / 1.05)` = 23

**Не делать:** не оставлять `0.5`. Не править `ascii-converter-front` (`CELL_ASPECT = 0.5` на странице останется до отдельной фронтовой задачи). Не менять правило «заданная высота не ниже пропорциональной». Не раздувать `ConvertApiTest` новыми методами.

- [ ] **Step 1: Write the failing test**

`ConvertCellAspectTest`:

- `squarePngUsesIbmPlexMonoCellAspect`: белый PNG 8×8, `width=20` → `$.height` = 11.
- `defaultWidthSquareUsesIbmPlexMonoCellAspect`: тот же файл без width → `$.width` = 100, `$.height` = 57.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertCellAspectTest
```

Ожидание: FAIL. Сейчас высота квадрата при width 20 равна 10.

- [ ] **Step 3: Change the constant and existing height expectations**

В `AsciiConverter` заменить `static final double CELL_ASPECT = 0.5` на `static final double CELL_ASPECT = 0.6 / 1.05`.

В `ConvertApiTest` обновить только числа высоты и связанные `nCopies(...)` для квадратных и портретных фикстур:

- height 10 → 11 там, где кадр квадратный и width 20
- height 50 → 57 там, где width по умолчанию 100
- height 200 → 229 для квадрата width 400
- `height=10` в тестах «равно пропорции» → 11
- `height=9` в тестах «ниже пропорции» → 10
- `height=15` выше пропорции можно оставить, если 15 ≥ 11
- портрет width 400 height 400 не меняется
- `tallThinPngCapsAsciiHeight` остаётся 400

В `ConvertExifOrientationTest.jpegOrientation6SwapsGridToPortrait` height 20 заменить на 23.

Число строк `ascii` в этих тестах должно совпасть с новой высотой.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertCellAspectTest
.\gradlew.bat test
```

Ожидание: PASS.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: match CELL_ASPECT to IBM Plex Mono`

---

## Self-review

Покрытие дизайна: Orientation, альфа на цвета листа, Lanczos, выбор рампы, dither короткой рампы, CELL_ASPECT — у каждого пункта своя задача. Поздние пункты roadmap в задачи не входят.

Имена: `Ramp.SHORT` / `Ramp.LONG`, поле `ramp`, код `invalid-ramp`, `CELL_ASPECT = 0.6 / 1.05`, фон light `0xf5f5f5`. Задача 5 опирается на `Ramp` из задачи 4. Задача 6 пересчитывает высоты, которые задача 1 зафиксировала при `0.5`.

Review Focus закрыт тестами задач 1, 2, 4 и 5.

Коммиты в шагах не выполняются сами: только по просьбе пользователя, каждый в пределах 300 строк кода.
