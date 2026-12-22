# Задача 4. Выбор рампы: план реализации

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Оставить короткую рампу по умолчанию и принять необязательное поле `ramp=short|long`, где `long` — разворот 70 знаков Бурка, переданный в расчёт тона отдельным аргументом.

**Architecture:** `POST /api/convert` разбирает `ramp` так же, как `background`: нет поля → `SHORT`, точные `short` и `long` → enum, любое иное значение → 400 Problem Details. `AsciiConverter.toAscii` получает `Ramp` и индексирует строку этой рампы формулой `round(tone / 255.0 * (length - 1))`. Фон по-прежнему задаёт тон до индекса: `dark` берёт luma, `light` берёт `255 - luma`. Dither в этой задаче нет. Страница получает такой же радиовыбор, как у фона, отдельным коммитом во фронтенд-репозитории.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JUnit через `.\gradlew.bat test`. Фронт: React 19, Vite, i18next, словари `en` и `ru`.

**Spec:** [2026-12-22-quality-first-six-design.md](2026-12-22-quality-first-six-design.md), пункт 4 и рекомендация 5. Общий файл [2026-12-22-quality-first-six.md](2026-12-22-quality-first-six.md) не править. Исполнитель задачи 4 берёт шаги из этого файла. Имена `Ramp`, `AsciiRamps`, `invalid-ramp` совпадают с черновиком задачи 4 в общем файле, чтобы задача 5 могла на них опереться.

Дизайн шести задач оставил переключатель страницы за скоупом. Этот проход включает контрол отдельным коммитом: задание просит ту же отправку, что у `width` и `background`. Запрос без поля по-прежнему выбирает короткую рампу.

## Global Constraints

- Ядро остаётся своим Java/Spring-конвертером. Chafa, jp2a и libcaca не подключать.
- Java-класс не больше 500 строк, считая пустые строки и комментарии (`docs/best-practices/java.md`). Это касается и тестового класса.
- Новый тип — enum `Ramp` в своём файле, как `Background`. Отдельного `record` эта задача не вводит. Несколько record в одном файле не появляются.
- Тесты вызывают `POST /api/convert` через MockMvc. Перегрузку `convert` без `Ramp` не добавлять.
- Один будущий коммит — не больше 300 строк кода. Считать добавленные строки `.java` и `.properties` в `git diff --numstat`. Markdown не считать. Коммит и push только если пользователь отдельно попросил.
- Бэкенд и фронт лежат в разных репозиториях, поэтому это два коммита: сначала API в `ascii-image-converter`, затем контрол в `ascii-converter-front`. Вместе они могут перейти 300 строк, по отдельности каждый остаётся внутри лимита.
- Luma остаётся `0.299 R + 0.587 G + 0.114 B`. `CELL_ASPECT` остаётся `0.5`. Лимиты файла, стороны, пикселей, ширины 20…400 и `MAX_ASCII_HEIGHT = 400` не менять.
- Существующие тесты `ConvertApiTest` не переписывать: запрос без `ramp` сохраняет прежний ответ.
- Перед правкой открыть `docs/best-practices/java.md`, `spring-web-mvc.md`, `validation.md`, `problem-details.md`, `junit.md`. Перед фронтом открыть `docs/best-practices/react.md`, `i18next.md`, `react-i18next.md` в `ascii-converter-front`.
- Не править `docs/roadmap.md`, `docs/journal.md`, `docs/plans/README.md`, `docs/plans/2026-12-22-quality-first-six.md`, `docs/plans/2026-12-22-quality-first-six-design.md`.

Рабочий каталог API: `H:\IdeaProjects\ascii-image-converter`. Каталог страницы: `H:\IdeaProjects\ascii-converter-front`.

## Review Focus

Эти входы легко пропустить, если проверить только белый квадрат на короткой рампе. Тесты стоят в задаче 1.

1. Белый PNG, `ramp=long`, `background=light`: тон инвертирован, ячейки — пробелы. Тест `longRampWhitePngOnLightBackgroundIsSpaces`.
2. Чёрный PNG, `ramp=long`, `background=light`: ячейки — `$`. Тест `longRampBlackPngOnLightBackgroundEndsWithDollar`.
3. `ramp=LONG` и пустое `ramp=` дают 400, тот же английский Problem Details, что и `medium`. Тест `rampOutsideShortOrLongReturnsEnglishProblemDetails`.
4. Серый PNG `RGB(128, 128, 128)`, `ramp=long`, `background=dark`: вся сетка из одного глифа `n`. Это ближайший уровень без dither. Тест `midGrayPngOnLongRampIsN`.
5. Серый `RGB(103, 103, 103)` даёт `\`, серый `RGB(18, 18, 18)` даёт `"`. Так ловится испорченный Java-литерал. Тест `longRampKeepsBackslashAndQuote`.

## Оценка, механизмы, доказательства

### Оценка

Затрагиваются `ConvertController` (сейчас 74 строки), `ConvertExceptionHandler` (108), `AsciiConverter` (113), новые `Ramp` и `AsciiRamps`, словари `messages.properties` и `messages_ru.properties`, новый `ConvertRampTest`. На странице: `src/api/convert.ts`, `src/App.tsx`, `src/locales/en.json`, `src/locales/ru.json`. В `docs/best-practices/spring-web-mvc.md` одна строка контракта: к полям формы добавляется необязательный `ramp`. Новый CSS не нужен: радиокнопки уже живут в `.field` и `.choices`.

Объём API: около 60 строк production и 180–220 строк теста, если писатель PNG/JPEG один на класс, а каждый тест не копирует весь `ConvertApiTest`. Итого коммит API около 240–280 добавленных строк кода. Коммит страницы около 50–60 строк: тип и `append` в клиенте, состояние и fieldset в `App.tsx`, четыре ключа в каждом словаре.

Риск низкий для уже сохранённого поведения: поле необязательное, пропуск даёт сегодняшнюю короткую рампу, `ConvertApiTest` это держит. Острый край — литерал из 70 знаков с кавычкой и обратной косой. Его держат `$`, пробел, `n`, `\` и `"`.

### Механизмы

Поле формы `ramp` необязательное, тип `String`, рядом с `background`. Разбор: `Optional.ofNullable(ramp).orElse("short")`, затем точное равенство `"short"` → `Ramp.SHORT`, `"long"` → `Ramp.LONG`. Регистр, пробелы и пустая строка не приводятся. Иное значение бросает `InvalidConvertRequestException("invalid-ramp")`. Это тот же приём, что у `parseBackground`: проверка в коде контроллера, без Bean Validation. `ConvertExceptionHandler.parameterErrorCode` для имени `ramp` возвращает `invalid-ramp`, чтобы промах типа или отсутствующий обязательный параметр не получил код `invalid-width`. Ответ 400 на `medium` идёт через код исключения, не через `TypeMismatchException`. Тексты берутся из `MessageSource` по `Accept-Language`, запасной язык `en`.

`AsciiConverter.convert` получает `Ramp` последним аргументом. `toAscii(BufferedImage grid, Background background, Ramp ramp)` берёт строку через `AsciiRamps.characters(ramp)`. Константа `AsciiConverter.RAMP` удаляется, чтобы короткая строка жила в одном месте.

Тон считается как сейчас. Luma `0.299 R + 0.587 G + 0.114 B`. При `Background.DARK` тон равен luma. При `Background.LIGHT` тон равен `255.0 - luma`. Индекс: `(int) Math.round(tone / 255.0 * (characters.length() - 1))`. Для короткой строки множитель 9, для длинной 69. Число 9 в формуле не остаётся. Округление остаётся `Math.round`, как в текущем `toAscii`.

Проверенные уровни длинной рампы на двойной точности IEEE-754, той же, что у `double` в Java. Сплошной серый `g` даёт luma `g`, потому что коэффициенты в сумме дают 1; для 128 сумма в double равна `127.99999999999999`, и индекс всё равно 35.

| Кадр | Фон | Индекс | Глиф |
| --- | --- | --- | --- |
| белый, luma 255 | dark | 69 | `$` |
| чёрный, luma 0 | dark | 0 | пробел |
| белый | light | 0 | пробел |
| чёрный | light | 69 | `$` |
| `RGB(128,128,128)` | dark | 35 | `n` |
| `RGB(103,103,103)` | dark | 28 | `\` |
| `RGB(18,18,18)` | dark | 5 | `"` |

Сетка для этих фикстур: квадрат 8×8, `width=20`, высота `round(20 * 0.5) = 10`. В `ascii` десять строк по 20 одинаковых глифов, между строками `\n`.

### Доказательства

Источник рампы прочитан 22 декабря 2026 со страницы Paul Bourke, «Character representation of grey scale images», February 1997, <https://paulbourke.net/dataformats/asciiart/>. В первом `<pre>` страница даёт «standard» ramp, black → white, и короткую последовательность на 10 уровней серого. Извлечённая длинная строка имеет длину 70, один символ `\`, одну кавычку `"` и завершающий пробел U+0020. Короткая строка со страницы равна текущей `AsciiConverter.RAMP`: ` .:-=+*#%@`.

Утверждённая строка из черновика задачи 4 совпадает с этим `<pre>` посимвольно, включая завершающий пробел. Расхождения нет. В коде хранится разворот: индекс 0 — пробел, индекс 69 — `$`, длина 70. Разворот нужен, потому что текущая короткая рампа уже идёт от редкого к плотному, а индекс 0 на тёмном фоне — это чёрный кадр.

Близкий пересказ Bourke: стандартная рампа для серых картинок идёт от чёрного к белому; более убедительная короткая последовательность покрывает 10 уровней серого; видимая плотность части глифов зависит от гарнитуры; при программной выборке реальных изображений по вертикали обычно берут примерно вдвое меньше отсчётов.

Классическая статья о том, зачем ступеней тона больше: Xuemiao Xu, Linling Zhang, Tien-Tsin Wong, «Structure-based ASCII Art», ACM Transactions on Graphics (SIGGRAPH 2010 issue), Vol. 29, No. 4, July 2010, pp. 52:1–52:9, <https://ttwong12.github.io/papers/asciiart/asciiart.html>. Из аннотации на странице авторов: существующие tone-based методы дают результат вроде полутона и требуют высокого разрешения текста, потому что большее разрешение текста даёт больше разнообразия тона. Длинная рампа как раз увеличивает число ступеней. Задача 4 только добавляет выбор строки; структуру линий из этой статьи не реализовывать.

Популярная статья с той же рампой и формулой индекса: «ASCII art», scipython.com, дата на странице 17 March 2022, <https://scipython.com/blog/ascii-art/>. Подписи автора на странице нет. Статья пишет, что последовательность из 70 знаков взята у Bourke (1997) и идёт от самого плотного глифа к пробелу. Плотный глиф на тёмном фоне читается как светлый участок; на бумаге и на светлом фоне направление обратное, для этого у скрипта есть `--invert`. Яркость Pillow: `L = 0.299R + 0.587G + 0.114B` (ITU-R 601-2). Уровень `ℓ` рисуется символом на позиции `k = (1 - ℓ)(n - 1)` с округлением до ближайшего целого: `$` при `ℓ = 1`, пробел при `ℓ = 0`. В конце статьи: короткую последовательность из десяти знаков (пробел и `.:-=+*#%@`) можно дизерить диффузией ошибки. Это аргумент задачи 5. В задаче 4 индекс остаётся ближайшим уровнем, без диффузии. Направление в нашем API другое, чем `k = (1 - ℓ)(n - 1)` при тёмном фоне: у нас строка уже развёрнута, поэтому тёмный фон использует `ℓ * (n - 1)`, а светлый сначала подставляет `255 - luma`. Итог для белого и чёрного тот же: на тёмном фоне белое становится `$`, чёрное — пробелом.

Официальный инструмент: `jp2a(1)`, Christian Stigen Larsen и Christoph Raitzig. Man-страница Debian, 22 сентября 2024, версия 1.3.0: <https://manpages.debian.org/trixie/jp2a/jp2a.1.en.html>. Исходник `src/options.c` форка, копирайт 2006–2016 и 2020–2024: <https://raw.githubusercontent.com/Talinx/jp2a/master/src/options.c>. Справка в этом файле: `--chars` выбирает палитру, левый символ — чёрный пиксель, правый — белый, символов не меньше двух. Там же `ascii_palette_length = 23`, веса `0.2989f`, `0.5866f`, `0.1145f`. `--background=dark` ставит `invert = 1`, `--background=light` ставит `invert = 0`. Man-страница показывает default `--chars` со хвостом `...',;:clodxkO0KXNWM`; HTML схлопнул пробелы в начале строки, поэтому число этих пробелов из HTML не берётся. Для API взята схема: длина рампы равна длине переданной строки, фон — отдельный переключатель. Сервис jp2a не вызывает и оставляет веса BT.601, уже стоящие в `toAscii`.

Man-страница `img2txt(1)` libcaca, Sam Hocevar и Jean-Yves Lamoureux, дата на странице 2007-11-07, <https://man.archlinux.org/man/extra/libcaca/img2txt.1.en>: `--dither` по умолчанию `fstein` (Floyd Steinberg), а значение `none` — nearest color. Ближайший глиф и dither в этом инструменте разделены. Задача 4 делает ближайший индекс. Floyd–Steinberg остаётся задаче 5 и только для `Ramp.SHORT`.

Страница ITU-R BT.601-7 подтверждена как рекомендация «Studio encoding parameters of digital television…», approved 2011-03-08, <https://www.itu.int/rec/R-REC-BT.601-7-201103-I/en>. Открытый текст рекомендации коэффициенты не показал, поэтому числа `0.299 / 0.587 / 0.114` цитируются по scipython, а не по PDF ITU.

Локальный архив, не замена внешним источникам: `docs/reports/ascii-methods-and-libraries.md`, раздел 1, пункт 4, сохранено 22 декабря 2026. Там же указаны Bourke, scipython и man jp2a.

### Строки, которые фиксирует план

Короткая, она же текущая, длина 10:

```text
 .:-=+*#%@
```

Длинная у Bourke, black → white, длина 70, последний символ пробел:

```text
$@B%8&WM#*oahkbdpqwmZO0QLCJUYXzcvunxrjft/\|()1{}[]?-_+~<>i!lI;:,"^`'. 
```

Разворот, который хранит `AsciiRamps.LONG`. В Java-литерале кавычка записана как `\"`, обратная косая как `\\`:

```java
" .'`^\",:;Il!i><~+_-?][}{1)(|\\/tfjrxnuvczXYUJCLQ0OZmwqpdbkhao*#MW&8%B@$"
```

После компиляции: `charAt(0) == ' '`, `charAt(69) == '$'`, `length() == 70`, `charAt(5) == '"'`, `charAt(28) == '\\'`, `charAt(35) == 'n'`.

---

### Task 1: Поле `ramp` и две строки

**Files:**
- Create: `src/main/java/ivan/zelezinski/ascii/Ramp.java`
- Create: `src/main/java/ivan/zelezinski/ascii/AsciiRamps.java`
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java`
- Modify: `src/main/java/ivan/zelezinski/ascii/ConvertController.java`
- Modify: `src/main/java/ivan/zelezinski/ascii/ConvertExceptionHandler.java`
- Modify: `src/main/resources/messages.properties`
- Modify: `src/main/resources/messages_ru.properties`
- Modify: `docs/best-practices/spring-web-mvc.md` (в списке полей формы добавить необязательный `ramp`)
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertRampTest.java`

**Interfaces:**
- Consumes: текущий `AsciiConverter.convert(InputStream, int, Optional<Integer>, Background)` и `parseBackground`.
- Produces:
  - `public enum Ramp { SHORT, LONG }`
  - `AsciiRamps.SHORT`, `AsciiRamps.LONG`, `static String characters(Ramp ramp)`
  - `ConvertResponse convert(InputStream imageStream, int width, Optional<Integer> height, Background background, Ramp ramp)`
  - поле формы `ramp`: отсутствует → `SHORT`; `short` → `SHORT`; `long` → `LONG`; иначе `InvalidConvertRequestException("invalid-ramp")`
  - `toAscii` выбирает глиф из `AsciiRamps.characters(ramp)`

Задача 5 может ветвиться по `ramp == Ramp.SHORT` внутри `toAscii`. Сейчас ветки dither нет.

**Не делать:** не менять рампу по умолчанию на длинную. Не добавлять перегрузку `convert` без `Ramp`. Не вызывать `AsciiRamps` из теста: тест ходит в HTTP. Не включать Floyd–Steinberg и не читать `DiffusionDither`. Не обрезать и не менять регистр значения `ramp`. Не переносить проверку на `@Pattern` / Bean Validation. Не хардкодить множитель `9`. Не менять luma, `CELL_ASPECT` и лимиты. Не править фронт в этом коммите. Не править общие планы из Global Constraints.

- [ ] **Step 1: Write the failing test**

Создать `ConvertRampTest` с `@SpringBootTest` и `@AutoConfigureMockMvc`, в пакете `ivan.zelezinski.ascii`. Писатель кадра скопировать по образцу `write` в `ConvertApiTest`: `BufferedImage.TYPE_INT_RGB`, заливка `Color`, `ImageIO.write`. Отдельный production-метод для фикстур не добавлять.

Общие ожидания успешного кадра 8×8 при `width=20` и без `height`: `status` 200, `$.width` = 20, `$.height` = 10, `$.ascii` — десять строк по 20 глифов через `\n`.

Методы:

- `omittedRampKeepsShortRampAtSigns`: белый PNG, `background=dark`, параметр `ramp` не передавать. Все ячейки `@`.
- `shortRampWhiteJpegOnDarkBackgroundConverts`: белый JPEG 8×8, `ramp=short`, `background=dark`. Все ячейки `@`.
- `longRampWhitePngOnDarkBackgroundEndsWithDollar`: белый PNG, `ramp=long`, `background=dark`. Все ячейки `$`.
- `longRampBlackPngOnDarkBackgroundIsSpaces`: чёрный PNG, `ramp=long`, `background=dark`. Все ячейки — пробел.
- `longRampWhitePngOnLightBackgroundIsSpaces`: белый PNG, `ramp=long`, `background=light`. Все ячейки — пробел.
- `longRampBlackPngOnLightBackgroundEndsWithDollar`: чёрный PNG, `ramp=long`, `background=light`. Все ячейки `$`.
- `midGrayPngOnLongRampIsN`: PNG 8×8, `new Color(128, 128, 128)`, `width=20`, `ramp=long`, `background=dark`. Все ячейки `n`.
- `longRampKeepsBackslashAndQuote`: два запроса. `new Color(103, 103, 103)`, `ramp=long`, `background=dark` → все ячейки `\`. `new Color(18, 18, 18)`, те же параметры → все ячейки `"`. В Java-ожидании глиф обратной косой — это символ `\`, не пара символов `\\` в тексте ответа.
- `unknownRampReturnsEnglishProblemDetails`: `ramp=medium`, белый PNG, `width=20`, `background=dark`, `Accept-Language: en`. Статус 400, `$.status` = 400, `$.title` = `Invalid ramp`, `$.detail` = `Ramp must be short or long.`
- `unknownRampReturnsRussianProblemDetails`: тот же запрос с `Accept-Language: ru`. `$.title` = `Некорректная рампа`, `$.detail` = `Рампа должна быть short или long.`
- `rampOutsideShortOrLongReturnsEnglishProblemDetails`: два запроса, `ramp=LONG` и `ramp=` (пустая строка), оба с `Accept-Language: en`. Оба дают тот же 400, title и detail, что `medium`.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertRampTest
```

Ожидание: класс падает. `longRampWhitePngOnDarkBackgroundEndsWithDollar` получает `@`. `longRampBlackPngOnLightBackgroundEndsWithDollar` получает `@`. `midGrayPngOnLongRampIsN` получает глиф короткой рампы. `unknownRampReturnsEnglishProblemDetails` получает 200. Методы, которым и сегодняшняя короткая рампа даёт тот же глиф (`omittedRamp…`, чёрный кадр на `dark`, белый кадр на `light`), могут пройти до правки production. Падение класса держится на длинной рампе и на 400.

- [ ] **Step 3: Add ramp parameter, strings, and messages**

`Ramp.java`: `public enum Ramp { SHORT, LONG }`.

`AsciiRamps.java`: package-private `final class`. Приватный конструктор. Константы `SHORT` и `LONG` — Java-литералы из раздела «Строки». `characters(Ramp ramp)` возвращает `LONG` при `Ramp.LONG` и `SHORT` при `Ramp.SHORT`.

`AsciiConverter.convert` принимает `Ramp ramp` последним параметром и передаёт его в `toAscii`. В `toAscii` строка — `AsciiRamps.characters(ramp)`. Индекс — `Math.round(tone / 255.0 * (characters.length() - 1))` с приведением к `int`. Поле `RAMP` удалить.

`ConvertController.convert` принимает `@RequestParam(name = "ramp", required = false) String ramp`. Рядом с разбором фона:

```java
Ramp parsedRamp = parseRamp(Optional.ofNullable(ramp).orElse("short"));
```

`parseRamp` повторяет форму `parseBackground`: `"short"` → `Ramp.SHORT`, `"long"` → `Ramp.LONG`, иначе `new InvalidConvertRequestException("invalid-ramp")`. Вызов `asciiConverter.convert` передаёт `parsedRamp`.

В `parameterErrorCode` имя `"ramp"` возвращает `"invalid-ramp"`. Ветку поставить до общего `return "invalid-width"`.

`messages.properties`:

```properties
invalid-ramp.title=Invalid ramp
invalid-ramp.detail=Ramp must be short or long.
```

`messages_ru.properties`:

```properties
invalid-ramp.title=Некорректная рампа
invalid-ramp.detail=Рампа должна быть short или long.
```

В `docs/best-practices/spring-web-mvc.md` в текущем контракте перечислить необязательное поле `ramp` рядом с `height`.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertRampTest
.\gradlew.bat test
```

Ожидание: `BUILD SUCCESSFUL`. Запросы без `ramp` в старых тестах совпадают с прежним ответом.

Перед коммитом посчитать добавленные строки `.java` и `.properties`. Если сумма больше 300, ужать тест за счёт общего писателя кадра. Набор методов из шага 1 не расширять и не выкидывать.

- [ ] **Step 5: Commit only if the user asks**

```
feature: add optional long ASCII ramp
```

Не пушить.

---

### Task 2: Радиовыбор рампы на странице

Делать после того, как API из задачи 1 принимает `ramp`. До этого страница может продолжать работать без поля: сервер со старым контрактом лишнее поле игнорирует и рисует короткую рампу, а выбор «длинная» начнёт действовать только с новым API.

**Files:**
- Modify: `H:\IdeaProjects\ascii-converter-front\src\api\convert.ts`
- Modify: `H:\IdeaProjects\ascii-converter-front\src\App.tsx`
- Modify: `H:\IdeaProjects\ascii-converter-front\src\locales\en.json`
- Modify: `H:\IdeaProjects\ascii-converter-front\src\locales\ru.json`

**Interfaces:**
- Consumes: поле формы `ramp` со значениями `short` и `long`. Пропуск поля на сервере равен `short`.
- Produces: `export type Ramp = 'short' | 'long'`. `convertImage(file, width, height, background, ramp, language)` всегда делает `body.append('ramp', ramp)`. Состояние страницы стартует с `'short'`.

**Не делать:** не добавлять тестовый раннер и Vitest. Не добавлять CSS. Не менять отправку `width`, `height` и `background`. Не переводить текст ASCII. Не слать `ramp` только когда выбрана длинная рампа: поле уходит всегда, как `background`. Не коммитить этот репозиторий вместе с Java-файлами.

- [ ] **Step 1: Add the client field and the control**

В `convert.ts` объявить `Ramp`. Вставить аргумент `ramp: Ramp` перед `language`. В `FormData` после `background` добавить `body.append('ramp', ramp)`.

В `App.tsx` импортировать тип `Ramp`. Состояние `useState<Ramp>('short')`. Передать его в `convertImage` рядом с `background`.

Сразу после fieldset фона добавить такой же `fieldset` с `className="field"` и внутренним `div.choices`. `legend` — `t('rampLabel')`. Две радиокнопки `name="ramp"`, `checked` по состоянию, `onChange` ставит `'short'` или `'long'`. Подписи — `t('rampShort')` и `t('rampLong')`. Под группой `<small>{t('rampHint')}</small>`.

Ключи по смыслу, целиком в обоих словарях:

```json
"rampLabel": "Ramp",
"rampShort": "Short",
"rampLong": "Long",
"rampHint": "Short uses 10 characters. Long uses 70."
```

```json
"rampLabel": "Рампа",
"rampShort": "Короткая",
"rampLong": "Длинная",
"rampHint": "Короткая использует 10 знаков. Длинная использует 70."
```

- [ ] **Step 2: Run lint and build**

Каталог `H:\IdeaProjects\ascii-converter-front`:

```
npm run lint
npm run build
```

Ожидание: обе команды завершаются без ошибок.

- [ ] **Step 3: Check the control in the browser**

Поднять API на `localhost:8080` и страницу через `npm run dev`. Прокси Vite уже направляет `/api` на порт 8080.

Сценарий: оставить рампу «короткая» и фон «тёмный», конвертировать светлый кадр, на листе `@`. Переключить рампу на «длинная», конвертировать снова, на листе `$`. Вернуть «короткая», снова `@`. Переключить язык и убедиться, что видны `Ramp` / `Рампа`, `Short` / `Короткая`, `Long` / `Длинная` и обе подсказки. Страница ошибки API по-прежнему показывает `detail` как пришёл, без отдельного перевода на клиенте.

Если браузер недоступен, так и написать в отчёте. `npm run lint` и `npm run build` этого не заменяют: клики остаются непроверенными.

- [ ] **Step 4: Commit only if the user asks**

```
feature: add ramp choice on the page
```

Не пушить.

---

## Self-review

Покрытие спеки: необязательное `ramp`, значения `short|long`, пропуск = короткая, длинная = разворот 70 знаков Бурка, индекс от длины выбранной строки, инверсия тона по `background`, 400 Problem Details, dither не входит. Контрол страницы вынесен во второй коммит, как просил этот проход планирования.

Имена сходятся: `Ramp.SHORT`, `Ramp.LONG`, `AsciiRamps.characters`, аргумент `ramp` у `convert` и у `convertImage`, код `invalid-ramp`.

Пять входов из Review Focus закрыты методами задачи 1. Пустой Review Focus здесь был бы пропуском проверки.
