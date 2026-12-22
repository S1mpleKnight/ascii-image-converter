# Качественный resample Lanczos: план реализации

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

Этот документ — только задача 3 из шести. Исполнять после задачи 2. Коммит только если пользователь отдельно попросил. Этот проход план не исполняет.

**Goal:** Заменить единственный bilinear `Graphics2D` в `AsciiConverter.scale` на `ResampleOp` с `FILTER_LANCZOS`, не сбрасывая альфу, которую задача 2 сохраняет до сведения на фон.

**Architecture:** `POST /api/convert` и расчёт сетки не меняются. `scale(BufferedImage, int, int)` по-прежнему получает уже ориентированный кадр и целевые `width` и `gridHeight`, а возвращает уменьшенный или увеличенный кадр. Вызов `filter(source, null)` создаёт назначение с той же цветовой моделью, что у входа, поэтому альфа-канал остаётся каналом, а не фоном. Сведение на `#000000` / `#f5f5f5` остаётся там, куда его поставила задача 2: после `scale`, до `toAscii`.

**Tech Stack:** Java 25, Spring Boot 4.2.1, `com.twelvemonkeys.common:common-image:3.15.3` (`com.twelvemonkeys.image.ResampleOp`), JUnit через `.\gradlew.bat test`.

**Spec:** [2026-12-22-quality-first-six-design.md](2026-12-22-quality-first-six-design.md), пункт 3 и рекомендация 4. Границы задачи в [2026-12-22-quality-first-six.md](2026-12-22-quality-first-six.md), раздел Task 3. Оба файла этот план не правит.

## Global Constraints

- Ядро: свой Java/Spring-конвертер плюс TwelveMonkeys. Chafa, jp2a и libvips не подключать.
- Утверждённый вызов: `new ResampleOp(width, height, ResampleOp.FILTER_LANCZOS)` и `filter(source, null)`. Другой фильтр не подставлять.
- Java-класс не больше 500 строк, считая пустые строки и комментарии (`docs/best-practices/java.md`).
- Каждый `record` — отдельный top-level тип в своём `.java` файле. В этой задаче новых record нет.
- Тесты вызывают тот же HTTP API, что рабочий код. Не делать `scale` публичным и не добавлять перегрузки только ради тестов (`docs/best-practices/junit.md`).
- Один будущий коммит — не больше 300 строк кода. Не коммитить и не пушить, пока пользователь не попросит.
- Не править `ascii-converter-front`.
- Не менять лимиты файла 50 МБ, стороны 8192, пикселей 16 777 216, ширины 20…400, `MAX_ASCII_HEIGHT = 400`.
- Luma остаётся BT.601: `0.299 R + 0.587 G + 0.114 B`. `CELL_ASPECT` остаётся `0.5` до задачи 6.
- `ConvertApiTest.java` не менять. Новые проверки — только в `ConvertResampleTest`.
- Перед правкой Java, Gradle и тестов открыть `docs/best-practices/java.md`, `docs/best-practices/gradle.md`, `docs/best-practices/junit.md`. `docs/best-practices/twelvemonkeys.md` описывает плагины ImageIO, не `ResampleOp`.
- Задачи 1, 2, 4, 5 и 6 не реализовывать. Задача 3 предполагает, что альфа уже переживает уменьшение и сводится после `scale`.

Рабочий каталог команд: `H:\IdeaProjects\ascii-image-converter`.

## Review Focus

Эти входы сплошной белый квадрат 8×8 не ловит. Проверки стоят в шаге 1.

1. Полностью прозрачный PNG 64×64 на `light` после Lanczos всё ещё сводится в пробелы. Если `scale` посадит альфу на чёрный, снова будут `@`. Тест: `transparentPngOnLightBackgroundStaysSpacesAfterLanczos`.
2. Тот же прозрачный PNG на `dark` остаётся пробелами. Тест: `transparentPngOnDarkBackgroundStaysSpacesAfterLanczos`.
3. Белый PNG 2×2 меньше support фильтра (3.0). Библиотека сама уходит в bilinear и не должна бросать исключение; кадр остаётся `@`. Тест: `tinyWhitePngUsesLibraryFallbackAndStillConverts`.
4. Белый и чёрный PNG 64×64 — сильное уменьшение, путь Lanczos, а не запасной bilinear. Постоянное поле не должно породить чужие глифы. Тесты: `solidWhitePngDownscaleStaysAtGlyph`, `solidBlackPngDownscaleStaysSpaces`.
5. Резкая граница чёрное/белое может дать кольца Lanczos. Контракт этого входа: HTTP 200, сетка 20×10, каждый символ из рампы. Побайтовое ASCII не фиксировать. Тест: `horizontalStepPngStaysOnRamp`.

Существующий `ConvertApiTest.bmpLargerThanTenMegabytesConverts` (BMP 2000×2000) остаётся проверкой большого растра. Новый кадр на 16 777 216 пикселей не добавлять.

## Карта файлов

| Файл | Действие | Роль |
| --- | --- | --- |
| `build.gradle.kts` | Modify | явная зависимость `common-image:3.15.3` |
| `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` | Modify | тело `scale` |
| `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java` | Create | HTTP-регрессия и проверка исходника |

Новый production-класс не создавать. `AsciiConverter.java` сейчас 112 строк; замена `scale` оставляет класс далеко от 500. Сведение альфы, если задача 2 вынесла его в отдельный метод, не переносить и не переписывать.

## Classpath

`ResampleOp` — класс TwelveMonkeys, не JDK. Пакет `com.twelvemonkeys.image`, артефакт `com.twelvemonkeys.common:common-image`. В `build.gradle.kts` прямой строки `common-image` нет. На classpath класса он уже попадает транзитивно: `imageio-jpeg:3.15.3` → `imageio-core` → `common-image`, а родительский POM `com.twelvemonkeys.imageio:imageio:3.15.3` ставит версию `common-image` в `${project.version}`, то есть 3.15.3. Исходник тега `twelvemonkeys-3.15.3` содержит `FILTER_LANCZOS = 13` и конструктор `(int width, int height, int filterType)`.

Утверждённый API доступен. Заменять его не нужно. Явную зависимость всё равно добавить: resample не должен зависеть от того, что плагин JPEG тянет `common-image` транзитивно. Задача 1 может позже добавить `contrib`; на этот артефакт не опираться.

## Зависимость от задачи 2

Задача 2 оставляет альфу на время уменьшения и сводит уже сетку: `dark` → `0x000000`, `light` → `0xf5f5f5`, канал `out = round(c * a/255 + bc * (1 - a/255))`. Этот код стоит после вызова `scale`. Задача 3 меняет только тело `scale`.

Признак, что задача 2 уже в дереве: полностью прозрачный PNG на `light` даёт пробелы, а не `@`. Если тесты прозрачности в шаге 2 падают, остановиться. Не чинить альфу внутри задачи 3 и не реализовывать задачу 2.

---

### Task 3: Качественный resample вместо bilinear Graphics2D

**Files:**
- Modify: `build.gradle.kts` (блок `dependencies`)
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` — метод `scale` (сейчас строки 83–90) и его импорты
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertResampleTest.java`

**Interfaces:**
- Consumes: `AsciiConverter.convert(InputStream, int, Optional<Integer>, Background)` после задач 1–2. Высота сетки уже посчитана: `proportionalHeight = max(1, round(width * sourceHeight / sourceWidth * CELL_ASPECT))`, `automaticHeight = min(MAX_ASCII_HEIGHT, proportionalHeight)`, `gridHeight` — либо `automaticHeight`, либо запрошенная высота из диапазона `[automaticHeight, MAX_ASCII_HEIGHT]`. `CELL_ASPECT` на этот момент равен `0.5`. Кадр в `scale` может быть с альфой.
- Produces: та же сигнатура `private static BufferedImage scale(BufferedImage source, int width, int height)`. Возврат — кадр `width` на `height` с цветовой моделью входа. У входа с альфой у результата есть альфа. Сведение задачи 2 читает этот результат и только потом отдаёт непрозрачный RGB в `toAscii`.

**Не делать:** не оставлять `Graphics2D` и `VALUE_INTERPOLATION_BILINEAR` в `scale`. Не создавать в `scale` холст `TYPE_INT_RGB` и не передавать такой холст в `filter`. Не сводить альфу внутри `scale`. Не вызывать `new ResampleOp(width, height)` без третьего аргумента, даже хотя `FILTER_UNDEFINED` внутри библиотеки тоже становится Lanczos. Не переключаться на `FILTER_MITCHELL`, хотя комментарий библиотеки помечает Mitchell как выбор ImageMagick для палитры, альфы или увеличения. Не обходить запасной bilinear, когда меньшая сторона входа или выхода не больше `support` (3.0). Не делать предварительный проход `FILTER_POINT`. Не требовать побайтового совпадения с эталоном Lanczos. Не менять формулу высоты, luma, рампу, лимиты растра. Не трогать `ConvertApiTest`. Не делать `scale` публичным.

- [ ] **Step 1: Write the failing test**

Создать `ConvertResampleTest` в пакете `ivan.zelezinski.ascii` с `@SpringBootTest` и `@AutoConfigureMockMvc`, по образцу `ConvertApiTest`. Класс и методы без `public`. Фикстуры собирать в тесте через `BufferedImage.setRGB` и `ImageIO.write`, без нового production-API.

Общий вызов: `POST /api/convert`, часть `file`, `width=20`, `Accept-Language: en`. Для квадратного входа ожидаемая высота `10`: `round(20 * 1 * 0.5)`.

`solidWhitePngStillConvertsAfterResample`: PNG 8×8, каждый пиксель `0xFFFFFFFF`, `background=dark`. Ожидание: 200, `$.width` = 20, `$.height` = 10, `$.ascii` — 10 строк по 20 символов `@`.

`scaleUsesLanczosResampleOp`: прочитать `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` через `Path.of(...)` из каталога проекта (Gradle запускает тест оттуда). В тексте есть `ResampleOp` и `FILTER_LANCZOS`. В тексте нет `VALUE_INTERPOLATION_BILINEAR`, `Graphics2D` и `TYPE_INT_RGB`.

`transparentPngOnLightBackgroundStaysSpacesAfterLanczos`: PNG 64×64, `TYPE_INT_ARGB`, каждый пиксель `0x00000000`, `background=light`. Ожидание: 200, сетка 20×10 из пробелов.

`transparentPngOnDarkBackgroundStaysSpacesAfterLanczos`: тот же файл, `background=dark`. Ожидание: 200, сетка 20×10 из пробелов.

`solidWhitePngDownscaleStaysAtGlyph`: PNG 64×64, каждый пиксель `0xFFFFFFFF`, `background=dark`. Ожидание: 200, сетка 20×10 из `@`.

`solidBlackPngDownscaleStaysSpaces`: PNG 64×64, каждый пиксель `0xFF000000`, `background=dark`. Ожидание: 200, сетка 20×10 из пробелов.

`tinyWhitePngUsesLibraryFallbackAndStillConverts`: PNG 2×2, каждый пиксель `0xFFFFFFFF`, `background=dark`. Ожидание: 200, сетка 20×10 из `@`.

`horizontalStepPngStaysOnRamp`: PNG 32×32, левая половина `0xFF000000`, правая `0xFFFFFFFF`, `background=dark`. Ожидание: 200, `$.width` = 20, `$.height` = 10, десять строк длины 20, каждый символ входит в `AsciiConverter.RAMP` (`" .:-=+*#%@"`). Точную строку не сравнивать.

Пока `scale` на `Graphics2D`, белые и чёрные сплошные кадры могут уже проходить. Красный сигнал задачи — `scaleUsesLanczosResampleOp`.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertResampleTest
```

Ожидание: FAIL в `scaleUsesLanczosResampleOp`, потому что в `AsciiConverter.java` ещё нет `FILTER_LANCZOS`.

Если прозрачные тесты тоже падают и дают `@` на `light`, задачи 2 в дереве нет. Остановиться. Не добавлять сведение альфы в этом шаге.

- [ ] **Step 3: Replace Graphics2D scale with ResampleOp**

В `build.gradle.kts` в `dependencies`, рядом с остальными строками TwelveMonkeys:

```kotlin
implementation("com.twelvemonkeys.common:common-image:3.15.3")
```

В `AsciiConverter` удалить импорты `java.awt.Graphics2D` и `java.awt.RenderingHints`, если они больше нигде не используются. Добавить `com.twelvemonkeys.image.ResampleOp` и `java.awt.image.BufferedImageOp`.

Заменить тело `scale`. Сигнатура та же:

```java
private static BufferedImage scale(BufferedImage source, int width, int height) {
	BufferedImageOp resampler = new ResampleOp(width, height, ResampleOp.FILTER_LANCZOS);
	return resampler.filter(source, null);
}
```

`filter(source, null)` обязателен: второй аргумент `null` заставляет `createCompatibleDestImage` взять цветовую модель входа. У модели с альфой альфа есть и у результата; у модели без альфы альфы нет. Комментарий библиотеки: либо альфа есть у обоих изображений, либо ни у одного. Свой холст `TYPE_INT_RGB` это правило ломает.

Вызов `scale(source, width, gridHeight)` в `convert` не двигать. Код сведения на фон, который задача 2 поставила после него, не удалять и не вкладывать в `scale`. Формулу `gridHeight` не менять.

Если меньшая сторона входа или выхода не больше 3, `ResampleOp.filter` сам вызывает `AffineTransformOp` с `TYPE_BILINEAR`. Это поведение тега 3.15.3. Отдельной ветки в `AsciiConverter` для него нет.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertResampleTest
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAlphaBackgroundTest
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertApiTest.bmpLargerThanTenMegabytesConverts
.\gradlew.bat test
```

Ожидание: `BUILD SUCCESSFUL`. `ConvertResampleTest` зелёный. Прозрачность задачи 2 жива. BMP 2000×2000 по-прежнему даёт width 20 и height 10. Полный набор тестов зелёный.

Если `ConvertAlphaBackgroundTest` ещё не существует, второй командой не заменять реализацию задачи 2. Вернуться к условию остановки из шага 2.

- [ ] **Step 5: Commit only if the user asks**

В коммит, если попросят, входят только `build.gradle.kts`, `AsciiConverter.java` и `ConvertResampleTest.java`. Сообщение: `feature: resample ASCII grid with Lanczos`.

Оценка размера: около 1 строки Gradle, замена короткого тела `scale` и новый тест примерно 180–220 строк. Вместе это меньше 300 строк кода. Если тест разрастается выше примерно 250 строк, новые случаи не добавлять. Не править `docs/roadmap.md`, `docs/journal.md`, `docs/plans/README.md`, `docs/plans/2026-12-22-quality-first-six.md`, `docs/plans/2026-12-22-quality-first-six-design.md`.

## Что не делать

- Не реализовывать задачи 1, 2, 4, 5, 6 и не менять их файлы, кроме `AsciiConverter.scale` и одной строки в `build.gradle.kts`.
- Не коммитить, не пушить и не удалять файлы, пока пользователь не попросил коммит.
- Не подменять `FILTER_LANCZOS` на bicubic `Graphics2D`, Mitchell, Box или свой sinc.
- Не писать двухпроходное уменьшение (`FILTER_POINT`, затем Lanczos), хотя пример в javadoc `ResampleOp` для очень больших кадров это предлагает.
- Не премультиплировать альфу и не сводить её до `toAscii`.
- Не ослаблять проверки `MAX_SOURCE_SIDE` и `MAX_SOURCE_PIXELS`: resample идёт только после них.
- Не фиксировать глифы на границе чёрного и белого. Отрицательные лепестки Lanczos их меняют; сплошные поля и рамка символов — достаточный контракт.

## Оценка, механизмы, доказательства

### Оценка

Затронуты три файла: правка `build.gradle.kts`, правка `AsciiConverter.java`, новый `ConvertResampleTest.java`. Новых production-типов и record нет. Производственный diff — порядка 10–20 строк. Тест — порядка 180–220 строк. Будущий коммит укладывается в 300 строк кода. `AsciiConverter` остаётся около 110 строк при пределе 500.

Риск корректности для сплошного кадра низкий: библиотека при одинаковых отсчётах в окне оставляет исходный отсчёт, не накапливая веса. Риск альфы средний: отдельный канал альфы сохраняется только если назначение наследует цветовую модель входа; холст `TYPE_INT_RGB` снова посадит прозрачность на чёрный и откатит задачу 2. На полупрозрачном крае и на резкой границе отрицательные веса дают кольца, глифы рядом с границей могут отличаться от bilinear. Риск производительности средний на большом входе и низкий на фикстурах тестов. Худший кадр внутри уже действующих лимитов — до 8192 по стороне и до 16 777 216 пикселей. Ядро Lanczos3 при уменьшении растягивается в исходных пикселях примерно как `3 / scale`. Проход разделимый, но на каждый отсчёт окна создаются объекты вкладчиков. BMP 2000×2000 из `ConvertApiTest` станет медленнее одного `drawImage` и должен остаться в пределах обычного прогона `test`. Отдельный потолок по времени не вводить.

### Механизмы

`ResampleOp` стоит только внутри `private static scale`. Снаружи метод по-прежнему вызывается одной строкой после расчёта `gridHeight` и до сведения альфы и `toAscii`.

Размер сетки эта задача не выбирает заново. Ширина — аргумент запроса, контроллер уже отсекает её диапазоном 20…400. Высота — `max(1, round(width * sourceHeight / sourceWidth * 0.5))`, затем потолок `MAX_ASCII_HEIGHT` (400). Если клиент передал высоту, `resolveRequestedHeight` принимает только значение от этой автоматической высоты до 400. В `ResampleOp` уходят уже готовые `width` и `gridHeight`. Квадрат при ширине 20 даёт высоту 10. Это число используют тесты задачи.

Тип входа — тот `BufferedImage`, который вернул `ImageReader`: у JPEG альфы обычно нет, у PNG с прозрачностью цветовая модель с альфой. Тип выхода при `filter(source, null)` строится через `createCompatibleDestImage`: растр совместим с моделью входа, флаг premultiplied копируется. Свой `BufferedImage` в `scale` не выделять.

Фильтр `FILTER_LANCZOS` в теге 3.15.3 — это Lanczos3: `sinc(t) * sinc(t / 3)` при `|t| < 3`, `support()` равен 3.0. Уменьшение (`scale < 1`) расширяет окно в координатах исходника и нормирует веса. Каналы, включая альфу, фильтруются раздельно и обрезаются в диапазон компоненты. Это не сведение на фон: фон по-прежнему накладывает код задачи 2 формулой поверх уже уменьшенной альфы.

Если `min(входная ширина, входная высота) <= 3` или `min(width, height) <= 3`, `filter` не строит окно Lanczos и вызывает `fastResample` с `AffineTransformOp.TYPE_BILINEAR`. Назначение и там создаётся из цветовой модели входа, если второй аргумент `filter` равен `null`. Для 2×2 при сетке 20×10 срабатывает именно эта ветка. Для 8×8 и 64×64 при сетке 20×10 обе меньшие стороны больше 3, работает Lanczos.

### Доказательства

Цитаты ниже сняты со страниц по указанным URL. Год указан только там, где его даёт сама страница или исходник.

**Claude E. Duchon, «Lanczos Filtering in One and Two Dimensions», Journal of Applied Meteorology, том 18, номер 8, стр. 1016–1022, август 1979.** DOI: https://doi.org/10.1175/1520-0450(1979)018%3C1016:LFIOAT%3E2.0.CO;2 . Страница журнала: https://journals.ametsoc.org/view/journals/apme/18/8/1520-0450_1979_018_1016_lfioat_2_0_co_2.xml .

Аннотация: «A Fourier method of filtering digital data called Lanczos filtering is described. Its principal feature is the use of “sigma factors” which significantly reduce the amplitude of the Gibbs oscillation.» Дальше: простота весов и достаточная АЧХ делают метод удобным, и разбор доведён до двух измерений. Это статья про фильтр цифровых рядов с сигма-множителями, а не про сравнение bilinear и Lanczos на фотографиях. Связь с ядром изображения прямая по формуле: сигма-множитель Ланцоша — это `sinc`, которым обрезают усечённый ряд, чтобы уменьшить колебание Гиббса. В `ResampleOp` то же семейство записано как Lanczos3.

**Ken Turkowski, «Filters for Common Resampling Tasks», 10 April 1990; глава Graphics Gems I, Academic Press, 1990, стр. 147–165.** PDF: https://people.csail.mit.edu/ericchan/bib/pdf/ResamplingFilters.pdf . Библиография автора: http://www.realitypixels.com/turk/computergraphics/papers.html .

Из PDF, раздел про оконный sinc: «The Lanczos-windowed sinc function filters have been shown to be particularly useful for graphics applications.» Сноска о сравнении box, Gaussian, усечённого sinc и нескольких оконных sinc, включая Lanczos: «The Lanczos-windowed sinc functions offered the best compromise in terms of reduction of aliasing, sharpness, and minimal ringing.» Там же дана формула трёхлепесткового ядра, совпадающая с кодом TwelveMonkeys:

`Lanczos3(x) = sinc(x) * sinc(x/3)` при `|x| < 3`, и `0` иначе.

Turkowski отдельно различает interpolation (больше отсчётов) и decimation (меньше отсчётов). Уменьшение фото до сетки символов — decimation. Tent, то есть линейное / bilinear ядро, он ставит среди простых фильтров: оно сильнее глушит алиасинг, чем box, ценой более сильного завала в полосе пропускания, то есть более размытой картинки.

**Dale Schumacher, «General Filtered Image Rescaling», Graphics Gems III, Academic Press.** Указатель кода: https://github.com/erich666/GraphicsGems/blob/master/gemsiii/README — gem I.2, файл `filter.c`, «Dale Schumacher, General Filtered Image Rescaling». Год в этом указателе не назван. Класс `ResampleOp` в теге 3.15.3 сам пишет, что реализация основана на этом примере из Graphics Gems III и что описание алгоритмов интерполяции лежит там же, «Academic Press, 1994»: https://github.com/haraldk/TwelveMonkeys/blob/twelvemonkeys-3.15.3/common/common-image/src/main/java/com/twelvemonkeys/image/ResampleOp.java .

Тот же файл фиксирует механизм, который использует план. Класс: «For higher quality output, use more sophisticated interpolation algorithms, like FILTER_MITCHELL or FILTER_LANCZOS.» Константа: «Lanczos interpolation. High quality.» `FILTER_LANCZOS = 13` с пометкой `IM default`. Внутренний `LanczosFilter` помечен `AKA Lanczos3`, `support()` возвращает `3.0`, вес — `sinc(t) * sinc(t / 3.0)` при `t < 3`. Перед общим путём есть обход: если меньшая сторона входа или выхода не больше `filter.support()`, вызывается быстрый resample с bilinear. `createCompatibleDestImage` копирует цветовую модель входа и предупреждает, что альфа должна быть либо у обоих изображений, либо ни у одного. Артефакт, в котором лежит класс: https://repo1.maven.org/maven2/com/twelvemonkeys/common/common-image/3.15.3/ .

**Anthony Thyssen, ImageMagick Examples, «Resampling Filters».** Отдельного года у страницы нет; автор указан внизу страницы. URL: https://usage.imagemagick.org/filter/ .

Про Triangle / Bilinear: фильтр взвешивает соседние пиксели по близости к новой позиции, и «This produces a more global averaging of colors when images are being reduced in size.» Про Lanczos: по умолчанию у ImageMagick фильтр Lanczos имеет 3 лепестка; двулепестковый Lanczos2 популярен тем, что избегает положительных ringing artefacts оконного sinc; для ортогонального уменьшения обсуждается и 4 лепестка — он лучше держит муар на мелком повторяющемся рисунке, но колец больше. Это практическое сравнение, почему один bilinear на сильном уменьшении фото до сетки символов слабее Lanczos3 и почему кольца на резкой границе в этой задаче не фиксируются побайтово.

Итог для исполнителя: один вызов `FILTER_LANCZOS`, назначение `null`, сведение альфы снаружи `scale`. Утверждённый класс на classpath есть, подмена алгоритма не требуется.
