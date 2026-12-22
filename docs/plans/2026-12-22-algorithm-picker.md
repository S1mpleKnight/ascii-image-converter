# Пикер алгоритмов ASCII: план реализации

> **For agentic workers:** выполнять задачи строго по порядку 1→8. Шаги с `- [ ]`. Код приложения в этом документе заранее не пишется. Коммит только если пользователь отдельно попросил. Не начинать, пока пользователь не одобрит [дизайн](2026-12-22-algorithm-picker-design.md).

**Goal:** Дать странице выбор из пяти способов перевода картинки в текст и провести каждый способ через свою стратегию на сервере.

**Architecture:** Общий путь чтения кадра остаётся в `AsciiConverter`. После Lanczos и фона стратегия сама задаёт размер сетки и собирает строку. Новые поля формы необязательны: без `algorithm` ответ как сегодня.

**Tech Stack:** Java 25, Spring Boot 4.2.1, TwelveMonkeys 3.15.3, JUnit; страница React 19, Vite 8, i18next, IBM Plex, Cascadia Mono для Брайля.

**Spec:** [2026-12-22-algorithm-picker-design.md](2026-12-22-algorithm-picker-design.md)

**Report:** [../reports/ascii-algorithm-picker.md](../reports/ascii-algorithm-picker.md)

## Global Constraints

- Ядро своё, без jp2a, AAlib, Chafa и OpenCV.
- Java-класс не больше 500 строк. Каждый `record` — отдельный top-level тип.
- Тесты вызывают тот же API, что рабочий код. Перегрузки в production только ради тестов не добавлять.
- Не коммитить и не пушить, пока пользователь не попросит.
- Не менять лимиты 50 МБ, 8192, 16 777 216, ширину 20…400, `MAX_ASCII_HEIGHT = 400`.
- Luma остаётся BT.601: `0.299 R + 0.587 G + 0.114 B`.
- `ConvertApiTest.java` уже больше 700 строк: новые проверки — в новых классах.
- Перед правкой Java, Web MVC, Problem Details и тестов открыть файл в `docs/best-practices/` бэкенда. Перед правкой страницы открыть практики фронта: React, TypeScript, i18next, IBM Plex, oxlint.
- Один будущий коммит — не больше 300 строк кода.
- Порядок roadmap про выгрузку и видео этот план не двигает.

Рабочий каталог бэкенда: `H:\IdeaProjects\ascii-image-converter`.

Рабочий каталог страницы: `H:\IdeaProjects\ascii-converter-front`.

Проверка бэкенда после каждой серверной задачи:

```
.\gradlew.bat test
```

Ожидание: `BUILD SUCCESSFUL`.

Проверка страницы после задач 7 и 8:

```
npm test
npm run lint
npm run build
```

Ожидание: без ошибок.

---

## Review Focus

1. Запрос без `algorithm` и с короткой рампой должен дать тот же лист, что сегодняшний Floyd–Steinberg, включая уже записанный узор mid-gray в `ConvertDitherTest`.
2. Белый кадр на тёмном фоне в режиме Брайля должен дать ряды `U+28FF`, не `@` и не ASCII-пробелы.
3. Вертикальная граница чёрного и белого в режиме контуров должна дать столбец `|`, горизонтальная — ряд `=`.
4. Неизвестные `algorithm=tone` и `dither=stucki` должны вернуть 400 Problem Details на языке `Accept-Language`.
5. Лист Брайля в браузере должен сохранить ширину колонок: глифы Cascadia Mono, без запасного пропорционального шрифта.

---

## Карта файлов

Бэкенд, создать:

- `Algorithm.java`, `Dither.java` — перечисления режимов.
- `ConvertOptions.java` — record выбранных режима, рампы и ядра.
- `AsciiStrategy.java` — интерфейс стратегии.
- `AsciiStrategies.java` — выбор стратегии, в том числе совместимость без `algorithm`.
- `ToneGrid.java` — luma и тон с учётом фона, общий для стратегий.
- `BrightnessStrategy.java`, `DitherStrategy.java`, `EdgeStrategy.java`, `ShapeStrategy.java`, `BrailleStrategy.java`.
- `Atkinson.java` — ядро Аткинсона рядом с `FloydSteinberg.java`.
- `GlyphAtlas.java` — кэш растров IBM Plex Mono.
- `src/main/resources/fonts/IBMPlexMono-Regular.ttf` и текст лицензии OFL.
- Тесты: `ConvertAlgorithmApiTest.java`, `ConvertBrightnessTest.java`, `ConvertAtkinsonTest.java`, `ConvertEdgeTest.java`, `ConvertShapeTest.java`, `ConvertBrailleTest.java`.

Бэкенд, изменить:

- `AsciiConverter.java` — принять `ConvertOptions`, спросить размер сетки у стратегии, вызвать `render`.
- `ConvertController.java` — разобрать `algorithm` и `dither`.
- `ConvertExceptionHandler.java` — имена параметров.
- `messages.properties`, `messages_ru.properties`.
- `docs/best-practices/spring-web-mvc.md` — новые поля контракта.
- При необходимости `FloydSteinberg.java` не менять поведение.

Страница, изменить:

- `src/api/convert.ts` — типы и поля формы.
- `src/App.tsx` — пикер.
- `src/locales/en.json`, `src/locales/ru.json`.
- `src/gridHeight.ts` — аспект Брайля после замера Cascadia Mono.
- `src/main.tsx`, `src/App.css` — шрифт листа.
- `PRODUCT.md`, `DESIGN.md`, `STACK.md`, `docs/best-practices/ibm-plex.md`.

Сигнатуры, на которые опираются следующие задачи:

```java
public record ConvertOptions(Algorithm algorithm, Ramp ramp, Dither dither, boolean algorithmSpecified) {}

public interface AsciiStrategy {
	SampleSize sampleSize(int width, int height);
	String render(BufferedImage grid, Background background, Ramp ramp);
}

public record SampleSize(int width, int height) {}
```

`ConvertOptions` собирает контроллер. Если `algorithmSpecified == false`, `AsciiStrategies` выбирает сегодняшнее поведение по `ramp`.

`AsciiConverter.convert` получает `ConvertOptions` вместо одного `Ramp`. Других production-вызовов `convert` нет.

## Регистрация в `AsciiStrategies`

Парсер контроллера с задачи 1 знает все строковые значения `algorithm` и `dither`. Неизвестная строка — сразу `InvalidConvertRequestException` (400). Выбор **готовой** стратегии идёт отдельным `switch` и растёт по задачам 1→5. Пока ветка не добавлена, распознанный режим даёт `UnimplementedAlgorithmException` (тот же 400 Problem Details, `title` / `detail` как у `Invalid algorithm`, код `invalid-algorithm`), чтобы отличать опечатку от ещё не подключённой ветки только по логам. Страница (задачи 7–8) не выкатывается, пока все пять веток зарегистрированы (конец задачи 5).

| После задачи | `algorithmSpecified=false` | Явные запросы |
| --- | --- | --- |
| 1 | `ramp=long` → `BrightnessStrategy`; иначе → `DitherStrategy(FLOYD_STEINBERG)` | `brightness`; `dither` + `floyd-steinberg` |
| 2 | без изменений | + `dither` + `atkinson` |
| 3 | без изменений | + `edges` |
| 4 | без изменений | + `shape` |
| 5 | без изменений | + `braille` (все пять режимов) |

Legacy-путь **не** выставляет `algorithm=DITHER` в options: у `ConvertOptions` только флаг `algorithmSpecified=false`, а `AsciiStrategies` ветвится по `ramp`, как в таблице.

---

### Task 1: Поля API и совместимость без смены картинки

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/Algorithm.java`
- Create: `src/main/java/ivan/zelezinski/ascii/Dither.java`
- Create: `src/main/java/ivan/zelezinski/ascii/ConvertOptions.java`
- Create: `src/main/java/ivan/zelezinski/ascii/AsciiStrategy.java`
- Create: `src/main/java/ivan/zelezinski/ascii/SampleSize.java`
- Create: `src/main/java/ivan/zelezinski/ascii/AsciiStrategies.java`
- Create: `src/main/java/ivan/zelezinski/ascii/UnimplementedAlgorithmException.java` — распознанный режим ещё не подключён в registry
- Create: `src/main/java/ivan/zelezinski/ascii/ToneGrid.java`
- Create: `src/main/java/ivan/zelezinski/ascii/BrightnessStrategy.java`
- Create: `src/main/java/ivan/zelezinski/ascii/DitherStrategy.java`
- Modify: `AsciiConverter.java`, `ConvertController.java`, `ConvertExceptionHandler.java`, messages, `spring-web-mvc.md`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertAlgorithmApiTest.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertBrightnessTest.java`

**Interfaces:**
- Consumes: текущие `Ramp`, `Background`, `FloydSteinberg.indices`, `AsciiRamps.characters`
- Produces: `ConvertOptions`, `AsciiStrategy`, разбор полей, стратегии brightness и dither/floyd-steinberg

- [ ] **Step 1: Write the failing API tests**

`ConvertAlgorithmApiTest`:

- `omittedAlgorithmKeepsShortRampDitherPattern` — mid-gray PNG, без `algorithm`, ожидание равно сегодняшнему `MID_GRAY_DARK` из `ConvertDitherTest`.
- `unknownAlgorithmReturnsEnglishProblemDetails` — `algorithm=tone`, `Accept-Language: en`, status 400, title `Invalid algorithm`.
- `unknownDitherReturnsEnglishProblemDetails` — `algorithm=dither`, `dither=stucki`, status 400, title `Invalid dither`.
- `unknownAlgorithmReturnsRussianProblemDetails` — тот же `tone`, `Accept-Language: ru`.

`ConvertBrightnessTest`:

- `brightnessShortRampMidGrayIsPlus` — `algorithm=brightness`, `ramp=short`, серый 128, тёмный фон: лист из `+`, без смеси `=` и `+`. Индекс: `round(128/255*9) = 5`, символ `AsciiRamps.SHORT.charAt(5)` = `+`.
- `brightnessLongRampWhiteIsDollar` — `algorithm=brightness`, `ramp=long`, белый, тёмный фон: `$`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAlgorithmApiTest --tests ivan.zelezinski.ascii.ConvertBrightnessTest`

Expected: FAIL, поля и классы ещё не существуют.

- [ ] **Step 3: Add enums, options, parser, brightness and current dither**

`Algorithm`: `BRIGHTNESS`, `EDGES`, `SHAPE`, `DITHER`, `BRAILLE`.

`Dither`: `FLOYD_STEINBERG`, `ATKINSON`.

Контроллер: нет `algorithm` → `algorithmSpecified=false`, `dither=FLOYD_STEINBERG`. Есть `algorithm=dither` и нет `dither` → `FLOYD_STEINBERG`. Иное неизвестное значение → `InvalidConvertRequestException`.

Парсер с первого шага принимает все пять имён `algorithm` и оба имени `dither`. В `AsciiStrategies` после шага 3 работают только строки таблицы «После задачи 1»; остальные распознанные режимы бросают `UnimplementedAlgorithmException`. Задачи 2–5 добавляют ветки по одной. Тесты задачи 1 шлют только отсутствие `algorithm`, `brightness` и `dither=floyd-steinberg`.

Тексты:

- en: `Invalid algorithm` / `Algorithm must be brightness, edges, shape, dither, or braille.`
- ru: `Некорректный алгоритм` / `Алгоритм должен быть brightness, edges, shape, dither или braille.`
- en: `Invalid dither` / `Dither must be floyd-steinberg or atkinson.`
- ru: `Некорректный дизеринг` / `Дизеринг должен быть floyd-steinberg или atkinson.`

`BrightnessStrategy.sampleSize` возвращает `width` × `height`. `render` повторяет нынешний `quantize`.

`DitherStrategy` с `FLOYD_STEINBERG` повторяет нынешний короткий путь и умеет длинную рампу. `ConvertExceptionHandler` мапит `UnimplementedAlgorithmException` в Problem Details с кодом `invalid-algorithm`, как при опечатке в имени.

`DitherStrategy` в задаче 1 создаётся только для `FLOYD_STEINBERG`; запрос `dither=atkinson` до задачи 2 идёт в `UnimplementedAlgorithmException`.

`AsciiConverter` после композита спрашивает `sampleSize`. Для brightness и dither размер совпадает с нынешней сеткой, повторный Lanczos не нужен: если запрошенный размер равен уже полученной сетке, стратегия рисует её. Для shape и braille позже сетка будет крупнее: converter уменьшает исходный ориентированный кадр сразу в размер стратегии, затем сводит альфу.

Вынести этот порядок в задачу 1: высота текстовой сетки считается как сейчас; размер растра = `strategy.sampleSize(width, gridHeight)`; Lanczos в этот размер; композит; `render`.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`. Старые тесты без `algorithm` зелёные. Новые тесты яркости зелёные.

---

### Task 2: Ядро Аткинсона

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/Atkinson.java`
- Modify: `DitherStrategy.java`, `AsciiStrategies.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertAtkinsonTest.java`

**Interfaces:**
- Consumes: тон сетки, длина рампы
- Produces: `Atkinson.indices(double[][] tone, int rampLength)`

- [ ] **Step 1: Write the failing tests**

- `atkinsonWhiteStaysAtSigns` — белый PNG, `algorithm=dither`, `dither=atkinson`, тёмный фон: `@`.
- `atkinsonBlackStaysSpaces` — чёрный: пробелы.
- `atkinsonMidGrayDiffersFromFloydSteinberg` — серый 128, короткая рампа: лист Аткинсона не равен листу Floyd–Steinberg на том же кадре, оба детерминированы при повторе.
- `atkinsonLongRampIsAccepted` — `ramp=long`, `dither=atkinson`, белый: `$`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAtkinsonTest`

Expected: FAIL, `dither=atkinson` даёт не тот лист (ядро ещё не подключено) или `UnimplementedAlgorithmException` до шага 3.

- [ ] **Step 3: Implement Atkinson.indices**

Квантование ступени то же, что в `FloydSteinberg.indices`. Раздача `error / 8` в `(x+1,y)`, `(x+2,y)`, `(x-1,y+1)`, `(x,y+1)`, `(x+1,y+1)`, `(x,y+2)`. За край не писать. `DitherStrategy` выбирает ядро по `ConvertOptions.dither`. Чтобы стратегия знала ядро, `render` получает его через конструктор `DitherStrategy(Dither dither)`.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`.

---

### Task 3: Контуры

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/EdgeStrategy.java`
- Modify: `AsciiStrategies.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertEdgeTest.java`

**Interfaces:**
- Consumes: `ToneGrid`
- Produces: `EdgeStrategy`

- [ ] **Step 1: Write the failing tests**

Собрать PNG 64×64: левая половина чёрная, правая белая. `algorithm=edges`, `width=20`.

- `verticalEdgeUsesPipe`
- горизонтальная граница: верх чёрный, низ белый, `horizontalEdgeUsesEquals`
- `flatWhiteHasNoEdges` — белый кадр: только пробелы
- `edgesIgnoreRamp` — тот же вертикальный кадр с `ramp=long` даёт тот же лист, что с `short`

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertEdgeTest`

Expected: FAIL, `algorithm=edges` ещё не в `AsciiStrategies` (ошибка или неверный лист) до шага 3.

- [ ] **Step 3: Implement EdgeStrategy**

Собель 3×3 по тону. Край сетки: сосед за границей равен краевой ячейке. Нормировка на максимум величины кадра. Порог `0.5`. Индекс знака: `floor(atan2(Gy, Gx) / π * 2 + 0.5)` приведённый к `0…3` в порядке `"=/|\\"`. Проверка на синтетике важнее совпадения с jp2a один в один: вертикальная граница обязана дать `|`.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`.

---

### Task 4: Сопоставление по форме

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/GlyphAtlas.java`
- Create: `src/main/java/ivan/zelezinski/ascii/ShapeStrategy.java`
- Create: `src/main/resources/fonts/IBMPlexMono-Regular.ttf`
- Create: `src/main/resources/fonts/OFL.txt`
- Modify: `AsciiConverter.java` если sample size ещё не учитывается, `AsciiStrategies.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertShapeTest.java`

**Interfaces:**
- Consumes: рампа, фон, плитка кадра
- Produces: `GlyphAtlas.raster(char glyph)`, `ShapeStrategy`

- [ ] **Step 1: Write the failing tests**

- `shapeWhiteOnDarkUsesDensestShortGlyph` — белый кадр, `algorithm=shape`, `ramp=short`: лист из `@`. На тёмном фоне тон белого максимальный; самый плотный знак короткой рампы — `@`.
- `shapeBlackOnDarkUsesSpace` — чёрный: пробелы.
- `shapeLongRampWhiteUsesDollar` — белый, длинная рампа: `$`.
- `shapeIsDeterministic` — один PNG дважды даёт одну строку.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertShapeTest`

Expected: FAIL.

- [ ] **Step 3: Embed IBM Plex Mono and match by MSE**

Положить Regular TTF и OFL из официального релиза IBM Plex. `GlyphAtlas` при создании рисует каждый символ рампы в клетку `TILE_W` × `TILE_H` на том же фоне, что лист: тёмный фон — светлый глиф на чёрном, светлый — тёмный глиф на `#f5f5f5`. Стартовые `TILE_W=8`, `TILE_H=14`. MSE — среднее квадратов разностей тона. При равной ошибке брать символ с меньшим индексом рампы.

`sampleSize` = `(width * TILE_W, height * TILE_H)`.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`. Если белый кадр не дал `@`, сначала сверить растр глифа и фон атласа, не подгонять тест под случайный символ.

---

### Task 5: Брайль

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/BrailleStrategy.java`
- Modify: `AsciiStrategies.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertBrailleTest.java`

**Interfaces:**
- Consumes: сетка `2*width` × `4*height`
- Produces: `BrailleStrategy`

- [ ] **Step 1: Write the failing tests**

- `brailleWhiteOnDarkIsFullCell` — белый, тёмный фон: каждый символ `'\u28FF'`.
- `brailleBlackOnDarkIsBlankPattern` — чёрный: каждый символ `'\u2800'`.
- `brailleWhiteOnLightIsBlankPattern` — белый, светлый фон: `'\u2800'`.
- `brailleWidthCountsTextCells` — `width=20`, JSON `width=20`, в каждой строке 20 code points, не 40.
- `brailleIgnoresRamp` — `ramp=long` не меняет белый лист.

Считать code points через `ascii.codePointCount`, не через `ascii.length()`, если позже появятся символы вне BMP. Для Брайля все символы в BMP, проверка всё равно через `codePointAt`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertBrailleTest`

Expected: FAIL.

- [ ] **Step 3: Implement BrailleStrategy**

`sampleSize(width, height)` = `(width * 2, height * 4)`. Порог: тон `>= 128` ставит точку. Сборка mask по таблице дизайна. Символ `(char) (0x2800 + mask)`.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`.

---

### Task 6: Документы контракта бэкенда

**Files:**
- Modify: `docs/best-practices/spring-web-mvc.md`
- Modify: `README.md` — поля формы
- Modify: `docs/reports/glossary.md` — термины algorithm, dither, braille, если словарь уже держит поля API

- [ ] **Step 1: Update the contract notes**

В spring-web-mvc записать необязательные `algorithm` и `dither` и правило совместимости без `algorithm`.

- [ ] **Step 2: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`.

---

### Task 7: Пикер на странице

**Files:**
- Modify: `H:\IdeaProjects\ascii-converter-front\src\api\convert.ts`
- Modify: `src/App.tsx`
- Modify: `src/locales/en.json`, `src/locales/ru.json`
- Test: существующий `npm test`; при появлении чистой функции видимости рампы — рядом тест

**Interfaces:**
- Consumes: API задачи 1–5
- Produces: форма всегда шлёт `algorithm`; при `dither` шлёт `dither`

- [ ] **Step 1: Add types and request fields**

```ts
export type Algorithm = 'brightness' | 'edges' | 'shape' | 'dither' | 'braille'
export type Dither = 'floyd-steinberg' | 'atkinson'
```

`convertImage` принимает `algorithm` и `dither`. Поле `dither` кладётся в `FormData` только при `algorithm === 'dither'`.

- [ ] **Step 2: Add picker controls**

Пять radio в `fieldset`. По умолчанию `dither`. Второй `fieldset` для ядра виден только при `dither`. Блок рампы скрыт при `edges` и `braille`. Ключи локалей: `algorithmLabel`, `algorithmBrightness`, `algorithmEdges`, `algorithmShape`, `algorithmDither`, `algorithmBraille`, `ditherLabel`, `ditherFloyd`, `ditherAtkinson`. Подписи целыми фразами, `en` и `ru` синхронно.

- [ ] **Step 3: Run front-end checks**

Run: `npm test`, `npm run lint`, `npm run build`

Expected: без ошибок.

---

### Task 8: Шрифт Брайля, аспект сетки, проверка в браузере

**Files:**
- Modify: `package.json` — зависимость `@fontsource/cascadia-mono`
- Modify: `src/main.tsx`, `src/App.css`, `src/gridHeight.ts`, `src/gridHeight.test.ts`
- Modify: `PRODUCT.md`, `DESIGN.md`, `STACK.md`, `docs/best-practices/ibm-plex.md`
- Modify backend+frontend height helpers only if Braille aspect differs: `AsciiConverter.CELL_ASPECT` остаётся для не-Брайля; для Брайля отдельная константа после замера.

- [ ] **Step 1: Install Cascadia Mono and switch the sheet**

```
npm install @fontsource/cascadia-mono
```

Импорт `@fontsource/cascadia-mono/latin-400.css` и `@fontsource/cascadia-mono/braille-400.css`. Класс листа `sheet-braille` задаёт `"Cascadia Mono", monospace`.

- [ ] **Step 2: Measure Cascadia Mono cell aspect**

Снять advance и высоту строки тем же способом, каким для IBM Plex Mono получили `0.6 / 1.05`. Записать число в `gridHeight.ts` и в `AsciiConverter`. Тест `gridHeight.test.ts` проверяет новую формулу на квадрате.

Пока число не снято, задачу не закрывать выдуманной константой.

- [ ] **Step 3: Verify in the browser**

Открыть `http://localhost:5173/`. Для одной картинки прогнать пять режимов. Проверить: дизеринг по умолчанию совпадает с нынешним листом; яркость на сером поле ровная; контуры дают `|` и `=`; форма меняет знаки относительно яркости; Брайль читается точками, колонки не пляшут. Переключить язык и фон. Скопировать и скачать TXT.

- [ ] **Step 4: Run front-end checks and backend tests**

`npm test`, `npm run lint`, `npm run build`, `.\gradlew.bat test`.

Expected: без ошибок.

---

## Порядок и зависимость

1 → 2 → 3 → 4 → 5 → 6 → 7 → 8.

Задачи 2–5 можно писать после задачи 1, но план держит один порядок, чтобы `AsciiStrategies` открывал режимы по одному и каждый шаг оставлял зелёный `gradlew test`.

Страница не подключается, пока сервер не принимает все пять значений.

## Что этот план не делает

Не утверждает дизайн. Не двигает roadmap. Не коммитит. Не начинает выгрузку изображения и видео.
