# CELL_ASPECT под IBM Plex Mono: план реализации

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

Этот документ — только задача 6 из шести. Исполнять после задач 1–5. Коммит только если пользователь отдельно попросил. Этот проход план не исполняет.

**Goal:** Заменить приближение `CELL_ASPECT = 0.5` на `0.6 / 1.05`, чтобы автовысота сетки совпала с шириной глифа IBM Plex Mono и с `line-height` листа превью.

**Architecture:** Меняется одна константа в `AsciiConverter`. Формула высоты, потолок `MAX_ASCII_HEIGHT = 400` и правило «запрошенная высота не ниже автоматической» остаются на месте. Контроллер по-прежнему отсекает высоту диапазоном 1…400 до вызова конвертера. Страница свою копию `CELL_ASPECT = 0.5` в этом плане не меняет.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JUnit через `.\gradlew.bat test`. Превью: IBM Plex Mono, `font-size: 12px`, `line-height: 1.05` в `.sheet`.

**Spec:** [2026-12-22-quality-first-six-design.md](2026-12-22-quality-first-six-design.md), пункт 6 и рекомендация 7. Границы задачи в [2026-12-22-quality-first-six.md](2026-12-22-quality-first-six.md), раздел Task 6. Оба файла этот план не правит.

## Global Constraints

- Ядро: свой Java/Spring-конвертер плюс TwelveMonkeys. Chafa и jp2a не подключать.
- Утверждённая константа: `static final double CELL_ASPECT = 0.6 / 1.05`. Десятичное «примерно 0.57» не подставлять.
- Java-класс не больше 500 строк, считая пустые строки и комментарии (`docs/best-practices/java.md`).
- Каждый `record` — отдельный top-level тип в своём `.java` файле. В этой задаче новых record нет.
- Тесты вызывают `POST /api/convert`. Не делать формулу высоты публичной и не добавлять перегрузки только ради тестов (`docs/best-practices/junit.md`).
- Один будущий коммит — не больше 300 строк кода. Не коммитить и не пушить, пока пользователь не попросит.
- Не править `ascii-converter-front` в этой задаче. Дизайн оставляет зеркало страницы отдельной работой.
- Не менять лимиты файла 50 МБ, стороны 8192, пикселей 16 777 216, ширины 20…400, `MAX_ASCII_HEIGHT = 400`.
- Luma остаётся BT.601: `0.299 R + 0.587 G + 0.114 B`.
- В `ConvertApiTest` допустима только правка чисел высоты и связанных `nCopies`. Новые методы туда не добавлять.
- Перед правкой Java и тестов открыть `docs/best-practices/java.md` и `docs/best-practices/junit.md`.
- Задачи 1–5 не реализовывать. Если их тесты уже зашили высоту при `0.5`, поправить числа по формуле ниже.

Рабочий каталог команд: `H:\IdeaProjects\ascii-image-converter`.

## Review Focus

Эти входы квадрат 8×8 при ширине 20 не ловит сам по себе. Проверки стоят в шаге 1 и в таблице правок `ConvertApiTest`.

1. Портрет 8×15 при `width=400` раньше давал 375 строк и в потолок не упирался. После константы сырая высота `round(400 * 15/8 * 0.6 / 1.05)` = 429, ответ обязан остаться 400. Тест: `portraitEightByFifteenAtWidth400StaysAtCap`.
2. Запрошенная высота 10 у квадрата при `width=20` была равна старому полу и проходила. Новый пол — 11, поэтому 10 отклоняется как `invalid-height`. Тест уже есть: `heightBelowProportionalReturnsEnglishProblemDetails` и русский близнец, параметр `height` меняется с `9` на `10`.
3. Широкий кадр 16×8 при `width=20` становится 6 строк, а не прежние 5. Тест: `landscapePngUsesIbmPlexMonoCellAspect`. Если к этому моменту есть `ConvertExifOrientationTest.tiffWithoutOrientationKeepsStoredSides`, там то же число 6.
4. Кадр 400×1 при `width=20` даёт сырой `round` меньше 1. Ответ остаётся 1. Тест: `widePngKeepsHeightAtLeastOne`.
5. Страница всё ещё считает минимум с `CELL_ASPECT = 0.5`. Для квадрата при ширине 20 она показывает минимум 10 и может отправить `height=10`, а API вернёт Problem Details `invalid-height`. Это ожидаемый разрыв до отдельной фронтовой правки. Бэкенд-проверка — тот же `heightBelow` с параметром `10`. `App.tsx` в этой задаче не менять.

## Карта файлов

| Файл | Действие | Роль |
| --- | --- | --- |
| `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` | Modify | `CELL_ASPECT` |
| `src/test/java/ivan/zelezinski/ascii/ConvertCellAspectTest.java` | Create | новые высоты и потолок |
| `src/test/java/ivan/zelezinski/ascii/ConvertApiTest.java` | Modify | только числа уже существующих ожиданий |
| `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java` | Modify, если класс уже есть | 20→23 и 5→6 |
| `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java` | Modify, если класс уже есть | квадрат 20×10 становится 20×11 |
| `src/main/java/ivan/zelezinski/ascii/ConvertController.java` | не менять | диапазон 1…400 уже проверяется здесь |

`AsciiConverter.java` сейчас 113 строк. Замена константы и одна строка комментария оставляют класс далеко от 500. Новый тестовый класс держать короче 500 строк.

Файлы страницы эта задача не меняет. Зеркало, если пользователь позже попросит отдельный коммит:

| Файл | Что там сейчас |
| --- | --- |
| `H:\IdeaProjects\ascii-converter-front\src\App.tsx` | `CELL_ASPECT = 0.5` (строка 10); `proportionalGridHeight` (строки 31–34) повторяет `min(400, max(1, round(...)))` |
| `H:\IdeaProjects\ascii-converter-front\src\App.css` | `.sheet`: `font-family: "IBM Plex Mono"`, `font-size: 12px`, `line-height: 1.05` (строки 205–214). Менять не нужно |
| `H:\IdeaProjects\ascii-converter-front\src\main.tsx` | импорт `@fontsource/ibm-plex-mono/400.css`. Менять не нужно |

`line-height: 1.5` у `.lede` в том же CSS — это абзац вступления, не лист ASCII.

## Как константа меняет высоту

Сейчас в `AsciiConverter.convert`:

```java
int proportionalHeight = Math.max(
        1,
        (int) Math.round(width * (double) source.getHeight() / source.getWidth() * CELL_ASPECT));
int automaticHeight = Math.min(MAX_ASCII_HEIGHT, proportionalHeight);
```

`resolveRequestedHeight` принимает запрошенную высоту только если `automaticHeight <= requested <= MAX_ASCII_HEIGHT`. Сравнение идёт с уже обрезанной `automaticHeight`, не с сырым `round`.

Новая константа — `0.6 / 1.05` (double, то же деление, что в Java). Это ровно `8/7` от старого `0.5`: незакрытая потолком сетка становится выше примерно на 14,3%. Пересчитывать нужно сырое выражение. Умножение уже округлённой старой высоты на `8/7` может разойтись на строку.

`Math.round(double)` для положительных чисел — `floor(x + 0.5)`. Ни одно значение ниже не попало на границу `.5`.

| Кадр | width | Сырая высота | Ответ |
| --- | --- | --- | --- |
| квадрат | 20 | `round(20 * 0.6 / 1.05)` = 11 | 11 (было 10) |
| квадрат | 100 | `round(100 * 0.6 / 1.05)` = 57 | 57 (было 50) |
| квадрат | 400 | `round(400 * 0.6 / 1.05)` = 229 | 229 (было 200) |
| 16×8 | 20 | `round(20 * 8/16 * 0.6 / 1.05)` = 6 | 6 (было 5) |
| 8×16, в том числе JPEG Orientation 6 из 16×8 | 20 | `round(20 * 16/8 * 0.6 / 1.05)` = 23 | 23 (было 20) |
| 8×15 | 400 | `round(400 * 15/8 * 0.6 / 1.05)` = 429 | 400 (было 375, потолок не срабатывал) |
| 8×16 | 400 | `round(400 * 16/8 * 0.6 / 1.05)` = 457 | 400 (и раньше было 400) |
| 1×500 | 20 | 5714 | 400 (и раньше было 400) |
| 400×1 | 20 | `round(...)` = 0 | 1 (и раньше было 1) |

Потолок при ширине 400 начинается, когда `imgH / imgW > 1.05 / 0.6 = 1.75`. Раньше порог был 2. Портрет 1×2 при ширине 400 хочет 457 строк и остаётся 400: на листе он примерно на 12,5% короче калиброванной пропорции (`400 / 457`). `MAX_ASCII_HEIGHT` из-за этого не поднимать.

Минимальная допустимая высота для такого портрета тоже 400: пол равен `automaticHeight`, а она уже обрезана. Запрос 457 контроллер отвергает как высоту больше 400. Запрос 15 у квадрата при ширине 20 по-прежнему законен: 15 ≥ 11.

---

### Task 6: Константа ячейки IBM Plex Mono

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` — объявление `CELL_ASPECT` (строка 19)
- Modify: `src/test/java/ivan/zelezinski/ascii/ConvertApiTest.java` — только числа из таблицы шага 3
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertCellAspectTest.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertCellAspectTest.java`
- Modify, если файл уже есть: `src/test/java/ivan/zelezinski/ascii/ConvertExifOrientationTest.java`
- Modify, если файл уже есть: `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java` и любой другой тест задач 1–5, где высота посчитана при `0.5`

**Interfaces:**
- Consumes: `AsciiConverter.convert(InputStream, int, Optional<Integer>, Background)` после задач 1–5. Стороны в формуле — уже ориентированные. Сигнатуру `convert` не менять. Если задача 4 добавила аргумент `Ramp`, существующий вызов с рампой по умолчанию остаётся тем, через который идут эти тесты: новый параметр в тест не передавать, пока умолчание — короткая рампа.
- Produces: `static final double CELL_ASPECT = 0.6 / 1.05`. Автовысота: `min(400, max(1, round(width * imgH / imgW * CELL_ASPECT)))`. Пол запрошенной высоты — эта автовысота, не сырой `round`, если он больше 400.

**Не делать:** не оставлять `0.5`. Не писать `0.57` или `0.571428`. Не поднимать `MAX_ASCII_HEIGHT`. Не сравнивать запрошенную высоту с необрезанным `round`, если он больше 400. Не менять тексты `invalid-height`. Не трогать `ConvertController.requireHeightInRange`. Не добавлять методы в `ConvertApiTest`. Не создавать EXIF-фикстуры в этой задаче. Не править `ascii-converter-front`. Не править `docs/roadmap.md`, `docs/journal.md`, `docs/plans/README.md`, общий план шести задач и дизайн. Не править `docs/reports`.

- [ ] **Step 1: Write the failing test**

Создать `ConvertCellAspectTest` с `@SpringBootTest` и `@AutoConfigureMockMvc`, по образцу `ConvertApiTest`. Свой `private static byte[] png(...)` через `ImageIO`, как `ConvertApiTest.write`. Не открывать helper из `ConvertApiTest`.

Общий вызов: `POST /api/convert`, `background=dark`, `Accept-Language: en`, белый PNG.

- `squarePngUsesIbmPlexMonoCellAspect`: PNG 8×8, `width=20`. Ожидание: 200, `$.width` = 20, `$.height` = 11, `$.ascii` — 11 строк по 20 символов `@`.
- `defaultWidthSquareUsesIbmPlexMonoCellAspect`: тот же файл, поле `width` не передавать. Ожидание: 200, `$.width` = 100, `$.height` = 57, `$.ascii` — 57 строк по 100 символов `@`.
- `landscapePngUsesIbmPlexMonoCellAspect`: PNG 16×8, `width=20`. Ожидание: 200, `$.width` = 20, `$.height` = 6, `$.ascii` — 6 строк по 20 символов `@`.
- `portraitEightByFifteenAtWidth400StaysAtCap`: PNG 8×15, `width=400`. Ожидание: 200, `$.width` = 400, `$.height` = 400, `$.ascii` — 400 строк по 400 символов `@`.
- `widePngKeepsHeightAtLeastOne`: PNG 400×1, `width=20`. Ожидание: 200, `$.width` = 20, `$.height` = 1, `$.ascii` — одна строка из 20 символов `@`.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertCellAspectTest
```

Ожидание: FAIL. Квадрат при width 20 сейчас имеет height 10, а не 11. Квадрат без width — height 50, а не 57. Кадр 16×8 — height 5, а не 6. Кадр 8×15 при width 400 — height 375, а не 400. `widePngKeepsHeightAtLeastOne` уже проходит: и при `0.5` ответ равен 1.

- [ ] **Step 3: Change the constant and existing height expectations**

В `AsciiConverter` заменить строку константы на:

```java
// IBM Plex Mono advance is 600/1000 em; the preview line box is 1.05.
static final double CELL_ASPECT = 0.6 / 1.05;
```

Тело формулы, `Math.max(1, ...)`, `Math.min(MAX_ASCII_HEIGHT, ...)` и `resolveRequestedHeight` не переписывать.

В `ConvertApiTest` поменять только эти числа:

| Метод | Было | Стало |
| --- | --- | --- |
| `whiteJpegOnDarkBackgroundConverts` | height 10, `nCopies(10, ...)` | 11 |
| `bmpLargerThanTenMegabytesConverts` | height 10 у BMP 2000×2000, width 20 | 11 |
| `blackSquareOnLightBackgroundBecomesAtSigns` | height 10, `nCopies(10, ...)` | 11 |
| `omittedBackgroundDefaultsToDark` | height 10, `nCopies(10, ...)` | 11 |
| `omittedHeightKeepsAutomaticProportionalHeight` | height 10 | 11 |
| `whiteSquareOnDarkBackgroundBecomesAtSigns` | height 10, `nCopies(10, ...)` | 11 |
| `omittedWidthAndBackgroundUseDefaults` | height 50, `nCopies(50, ...)` | 57 |
| `omittedWidthDefaultsTo100` | height 50, `nCopies(50, ...)` | 57 |
| `widthFourHundredConvertsSquareToProportionalHeight` | height 200, `nCopies(200, ...)` | 229 |
| `heightEqualToProportionalConverts` | параметр `height=10`, json height 10, `nCopies(10, ...)` | везде 11 |
| `heightBelowProportionalReturnsEnglishProblemDetails` | параметр `height=9` | `10` |
| `heightBelowProportionalReturnsRussianProblemDetails` | параметр `height=9` | `10` |

Тексты `$.detail` не менять. Оставить как есть:

- `heightAboveProportionalConvertsTallerGrid`: параметр и ответ 15
- `tallThinPngCapsAsciiHeight`: height 400
- `portraitAtWidthFourHundredKeepsProportionalHeight`: PNG 8×16, width 400, height 400
- `heightAboveRange` (401) и нецелая высота
- `convertAllowsLocalFrontendOrigin`: высоты там нет

Если класс уже есть, поправить и его, тем же правилом «меняется число строк, глиф сплошного поля остаётся»:

- `ConvertExifOrientationTest.jpegOrientation6SwapsGridToPortrait`: `$.height` 20 → 23. Первая строка по-прежнему 20 символов `@`, последняя — 20 пробелов.
- `ConvertExifOrientationTest.tiffWithoutOrientationKeepsStoredSides`: `$.height` 5 → 6.
- `ConvertResampleTest`: каждый квадрат при `width=20`, где план задачи 3 зафиксировал сетку 20×10, становится 20×11. Это `solidWhitePngStillConvertsAfterResample`, `transparentPngOnLightBackgroundStaysSpacesAfterLanczos`, `transparentPngOnDarkBackgroundStaysSpacesAfterLanczos`, `solidWhitePngDownscaleStaysAtGlyph`, `solidBlackPngDownscaleStaysSpaces`, `tinyWhitePngUsesLibraryFallbackAndStillConverts`, `horizontalStepPngStaysOnRamp`. У ступенчатого кадра по-прежнему каждый символ из рампы; фиксировать побайтовое ASCII не начинать.

После этого найти в `src/test` остальные `$.height` и `nCopies`, посчитанные от `0.5`. Пересчитать их формулой из таблицы. Высоту 400 у уже упёршихся кадров не увеличивать. Высоту 15 и отказ 401 не трогать. Если тестового класса ещё нет, не создавать его здесь.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertCellAspectTest
.\gradlew.bat test
```

Ожидание: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit only if the user asks**

Сообщение, если попросят: `feature: match CELL_ASPECT to IBM Plex Mono`

В коммит входит только репозиторий `ascii-image-converter`. Страница — не этот коммит. Вместе с однострочным зеркалом `App.tsx` diff всё равно меньше 300 строк кода, так что лимит 300 два коммита не требует. Делит их утверждённый скоуп: дизайн оставляет фронт отдельной работой.

## Оценка, механизмы, доказательства

### Оценка

Файлы, которые задача обязана задеть: `AsciiConverter.java` (константа и одна строка комментария), новый `ConvertCellAspectTest.java` (около 120–160 строк), `ConvertApiTest.java` (около 20 строк, где меняются числа). Если тесты задач 1–5 уже лежат в дереве, к ним добавляются точечные правки высот: два числа в EXIF-тесте и сетка 20×10 → 20×11 в resample-тесте. Грубый размер будущего коммита — около 150 строк кода, с запасом на соседние тесты около 220. Это меньше 300. `AsciiConverter` остаётся около 114 строк при пределе 500.

Риск: картинки становятся выше, пока не упираются в 400. Квадрат при ширине 20 вырастает с 10 до 11 строк, при ширине 100 — с 50 до 57, при ширине 400 — с 200 до 229. Портрет выше отношения 1,75 при ширине 400 обрезается: 8×15 переходит с 375 строк на потолок 400, 8×16 хочет 457 и по-прежнему отдаёт 400, поэтому на листе такой кадр короче калиброванной пропорции. Старые тесты и клиенты, у которых высота зашита под `0.5`, разойдутся с API. Страница до отдельной правки продолжает считать минимум как `0.5` и может отправить высоту, которую API уже отвергает.

Фронт в этот коммит не входит. Если позже выровнять `App.tsx`, это ещё одна строка. CSS `.sheet` уже содержит нужные `12px` и `1.05`.

### Механизмы

Одна константа `CELL_ASPECT` на весь расчёт высоты. Произведение `width * imgH / imgW * CELL_ASPECT` округляется, затем поднимается до 1 и обрезается 400. Запрошенная высота обязана попасть в отрезок от этой уже обрезанной автовысоты до 400. `ConvertController` проверяет только абсолютный диапазон 1…400 и пропорцию не знает.

`0.6` — ширина продвижения глифа IBM Plex Mono, 600 единиц при 1000 единицах на em. `1.05` — безразмерный `line-height` листа. Единица em и `font-size` сокращаются: при 12px ширина глифа 7,2px, бокс строки 12,6px, отношение снова `0.6 / 1.05`.

Страница повторяет ту же формулу в `proportionalGridHeight` и держит свою копию константы. Пока копия равна `0.5`, подсказка минимума на странице ниже пола API.

### Доказательства

Сверка со стилями сделана по `src/App.css`, правило `.sheet`: `font-family: "IBM Plex Mono", monospace`, `font-size: 12px`, `line-height: 1.05`. Поправка константы не нужна: `1.05` в таблице стилей совпадает с утверждённым решением. `0.6` подтверждают и описание IBM, и замер файла, которым пользуется страница.

Замер 22 декабря 2026. Файл `@fontsource/ibm-plex-mono@5.3.2`, `files/ibm-plex-mono-latin-400-normal.woff` — та же мажорная версия, что в зависимости фронта `^5.3.2`, семейство IBM Plex Mono Regular, запись версии Version 2.3. В таблице `head` `unitsPerEm` = 1000. В `hmtx` у всех кодов U+0020…U+007E, включая пробел и `@`, ширина продвижения 600. Отношение `600 / 1000` = 0,6 em. Вертикальные метрики `hhea` и OS/2: подъём 1025, спуск −275, line gap 0, то есть `(1025 + 275) / 1000` = 1,3 em. Это высота строки для `line-height: normal`. Лист её перекрывает значением 1.05, поэтому в константу 1,3 не подставлять.

- IBM Design Language, страница Typeface, IBM, текст на странице по состоянию на 22 декабря 2026: «The monospaced version of IBM Plex is especially designed to fit every glyph into a 600 unit space, which takes its cues from the typewriter era.» https://www.ibm.com/design/language/typography/typeface/
- Bold Monday, комментарий в репозитории IBM Plex от 27 марта 2018: «All glyphs in all weights of IBM Plex Mono have the same advance width of 600 units.» https://github.com/IBM/plex/issues/153
- Mike Abbink, комментарий в том же репозитории от 21 января 2022: «spacing wise the glyphs fit nicely inside 600 unit widths.» https://github.com/IBM/plex/issues/401
- Microsoft, OpenType specification 1.9.1, глава TrueType fundamentals, 2024. Про квадрат em: «An FUnit is the smallest measurable unit in the em square, an imaginary square that is used to size and align glyphs.» Там же: «The number of units per em is always the same in both x and y directions.» И про размер em на кегле: «An em square is exactly 9 points high when a glyph is displayed at 9 points, exactly 10 points high when the font is displayed at 10 points, and so on.» https://learn.microsoft.com/en-us/typography/opentype/spec/ttch01
- Microsoft, OpenType specification 1.9.1, таблица `hmtx`: «The advance width is always obtained from the 'hmtx' table.» Ширина в долях em — это значение `hmtx`, делённое на `unitsPerEm`. https://learn.microsoft.com/en-us/typography/opentype/spec/hmtx
- MDN, свойство CSS `line-height`, страница просмотрена 22 декабря 2026. Про безразмерное число: «The used value is this unitless number multiplied by the element's own font size.» https://developer.mozilla.org/en-US/docs/Web/CSS/Reference/Properties/line-height

Файл замера: https://cdn.jsdelivr.net/npm/@fontsource/ibm-plex-mono@5.3.2/files/ibm-plex-mono-latin-400-normal.woff

## Self-review

Дизайн просит заменить `0.5` на `0.6 / 1.05` и не трогать страницу в этом скоупе. Константа, формула, пол, потолок 400 для портрета шириной 400 и список файлов страницы, которые правка не трогает, стоят в задаче выше. Стили `.sheet` совпали с `1.05`; замер шрифта дал `600/1000`. Поправка числа не требуется. Вертикальные 1,3 em файла записаны и в константу не идут.

Имена тестов и чисел в шаге 1 совпадают с таблицей высот. `ConvertController` и `MAX_ASCII_HEIGHT` не входят в правку. Коммит один, бэкенд, меньше 300 строк кода; фронт остаётся следующим коммитом по скоупу, а не из-за лимита строк.
