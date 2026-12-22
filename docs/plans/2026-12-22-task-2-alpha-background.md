# Задача 2. Альфа на фон страницы: план реализации

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Свести альфу уже уменьшенного кадра на `#000000` при `background=dark` и на `#f5f5f5` при `background=light`, сохранив альфу на время уменьшения.

**Architecture:** `POST /api/convert` и сигнатура `AsciiConverter.convert` не меняются. `scale` рисует в `TYPE_INT_ARGB` правилом Porter-Duff `Src` и по-прежнему билинейно. Сразу после `scale` и до `toAscii` отдельный метод кладёт этот кадр правилом `SrcOver` на непрозрачный холст цвета листа. Задача 1 к этому моменту уже повернула `source`; этот план поворот не пишет. Если задачи 1 в дереве ещё нет, точка вставки та же: между текущими `scale` и `toAscii`.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JUnit через `.\gradlew.bat test`, `java.awt.AlphaComposite`. Новых зависимостей нет.

**Spec:** [2026-12-22-quality-first-six-design.md](2026-12-22-quality-first-six-design.md), пункт 2. Утверждённое решение: сводить на `#000000` / `#f5f5f5` после уменьшения, альфу через уменьшение сохранить. Эскиз в [2026-12-22-quality-first-six.md](2026-12-22-quality-first-six.md) этим файлом не переписывается; исполнитель задачи 2 работает по этому файлу.

Рабочий каталог команд: `H:\IdeaProjects\ascii-image-converter`.

## Global Constraints

- Ядро своё. Chafa, jp2a, libvips и `ResampleOp` не подключать: resample — задача 3.
- Класс Java не больше 500 строк, считая пустые строки и комментарии (`docs/best-practices/java.md`).
- Каждый `record` — отдельный top-level тип в своём `.java`. В этой задаче record не добавлять.
- Тесты вызывают `POST /api/convert`. Не добавлять перегрузки production только ради тестов (`docs/best-practices/junit.md`).
- Один будущий коммит — не больше 300 строк кода. Коммит и push только если пользователь попросил. Сообщение: `feature: composite image alpha onto page background`.
- Не править `ascii-converter-front`. Цвета листа уже подтверждены: `.sheet-dark` — `background: #000000`, `.sheet-light` — `background: #f5f5f5` (`src/App.css`).
- Не менять лимиты файла, стороны 8192, пикселей 16 777 216, ширины 20…400, `MAX_ASCII_HEIGHT = 400`, `CELL_ASPECT = 0.5`, рампу `" .:-=+*#%@"` и luma `0.299 R + 0.587 G + 0.114 B`.
- `ConvertApiTest.java` не пополнять. Перед правкой открыть `docs/best-practices/java.md` и `docs/best-practices/junit.md`.
- Не реализовывать EXIF. Не менять `reader.setInput`, проверки `isOversized` и расчёт `gridHeight`.

## Review Focus

Пять входов, которые ломают сведение, если тест только «белый квадрат». Каждый закреплён шагом 1.

1. Полностью прозрачный PNG на `light` сейчас садится на чёрный и даёт `@`. После сведения на `#f5f5f5` сетка — пробелы. Тест: `transparentPngOnLightBackgroundBecomesSpaces`.
2. Тот же PNG на `dark` остаётся пробелами. Тест: `transparentPngOnDarkBackgroundStaysSpaces`.
3. Частичная альфа не должна иметь особого случая «только `a = 0`». Красный `RGBA(255,0,0,128)` на `light` даёт `-`, на `dark` даёт `.`. Тесты: `semiTransparentRedOnLightUsesSheetMatte`, `semiTransparentRedOnDarkUsesBlackMatte`.
4. Альфа 0 при ненулевом RGB (прямой, не премультиплицированный красный `0x00FF0000`) на `dark` остаётся пробелом. Уравнение Портера–Даффа, применённое к прямому `getRGB` без умножения на альфу, дало бы `@`. Тест: `transparentRedRgbOnDarkStaysSpaces`.
5. Светлый мат — `#f5f5f5`, не `#ffffff`. Серый `RGBA(205,205,205,51)` на `light` даёт `.`; белый мат дал бы пробел, чёрный — `%`. Тест: `partialGrayOnLightUsesSheetGrayNotWhite`.

Полностью прозрачный кадр и полупрозрачный красный на светлом фоне не отличают `#f5f5f5` от `#ffffff`: оба светлых мата дают пробел и `-` соответственно. Пятый тест для этого и нужен.

## Карта файлов

| Файл | Роль |
| --- | --- |
| `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` | `scale` хранит альфу; новый private `compositeOnBackground` сводит сетку; `convert` вызывает его между `scale` и `toAscii` |
| `src/test/java/ivan/zelezinski/ascii/ConvertAlphaBackgroundTest.java` | HTTP-проверки мата |

`AsciiConverter` сейчас 112 строк. После задачи ориентир около 160. Отдельный класс сведения не заводить. `Background`, `ConvertController` и `build.gradle.kts` не трогать.

Порядок в `convert` после вставки (ориентация, если она уже есть, остаётся выше):

1. Прочитать кадр и проверить лимиты.
2. Посчитать `gridHeight` по сторонам `source`.
3. `scale` → `TYPE_INT_ARGB`.
4. `compositeOnBackground` → непрозрачный `TYPE_INT_RGB`.
5. `toAscii` без изменений.

---

## Оценка, механизмы, доказательства

### Оценка

- Классы: один существующий production-класс `AsciiConverter`; один новый тестовый класс. Новых production-типов нет.
- Объём: около 45 строк в `AsciiConverter` и около 180–220 в тесте. Будущий коммит ориентировочно 230–270 строк кода, ниже потолка 300. Если diff кода перевалит за 300, остановиться и ужать тесты, а не выносить логику в новые типы.
- Риск средний на краях и низкий на сплошных кадрах. Две реальные ошибки: применить премультиплицированное уравнение к прямому RGB и взять белый мат вместо `#f5f5f5`. Билинейная интерполяция прямого альфа-канала может дать тёмную кайму на резком крае; сплошные фикстуры этого не видят. Кайму в этой задаче не лечить сменой типа буфера на `TYPE_INT_ARGB_PRE` и не лечить сведением до `scale`: фильтр меняет задача 3.

### Механизмы

PNG и `BufferedImage.TYPE_INT_ARGB` хранят прямую (не премультиплицированную) альфу. `TYPE_INT_RGB` альфы не хранит: при записи полупрозрачного пикселя цвет приводят к прямому виду и альфу отбрасывают. Сегодня `scale` создаёт именно `TYPE_INT_RGB`. Новый буфер чёрный, `drawImage` смешивает источник с этим чёрным ещё во время уменьшения, и поле `background` на мат не влияет.

Уменьшение и сведение — два разных правила:

- Холст `scale` — `TYPE_INT_ARGB`. Перед `drawImage` выставить `AlphaComposite.Src` (`Ar = As`, `Cr = Cs` в премультиплицированной форме). Правило `Src` записывает уменьшенный образец вместо начального прозрачного буфера. Билинейный хинт оставить. `fillRect` на этом холсте не вызывать. Тип `TYPE_INT_ARGB_PRE` не использовать: второй `SrcOver` поверх уже умноженных каналов затемнил бы цвет второй раз, если формулу потом напишут как для прямого RGB.
- Сведение — новый холст `TYPE_INT_RGB` того же размера. Залить его матом, затем `graphics.setComposite(AlphaComposite.SrcOver)` и `drawImage(scaled, 0, 0, null)` один к одному, без второго масштаба и без билинейного хина. Для непрозрачного мата `Ad = 1`, поэтому `Ar = 1` и `Cr = Cs + Cd·(1−As)`. Если модель источника не премультиплицирована, Java сначала строит `Cs = Csr·Asr` (дополнительный альфа `AlphaComposite` здесь 1). На прямых каналах это то же самое, что `out = c·(a/255) + matte·(1−a/255)`. `toAscii` читает уже непрозрачный RGB.

Мат выбирает `Background`, не яркость кадра:

- `Background.DARK` → `new Color(0, 0, 0)`, то есть `#000000`;
- `Background.LIGHT` → `new Color(0xf5, 0xf5, 0xf5)`, то есть `#f5f5f5`.

`new Color(0xf5f5f5)` не использовать: конструктор `Color(int)` читает `0xAARRGGBB`, и у этого числа альфа 0.

Ожидаемые символы посчитаны по luma BT.601 и рампе `" .:-=+*#%@"` после целочисленного `SrcOver` на прямых каналах. Индекс `round(tone / 255 × 9)`, для `light` тон равен `255 − luma`.

| Пиксель | Фон | RGB после `SrcOver` | Символ |
| --- | --- | --- | --- |
| `0x00000000` | light | `(245,245,245)`, тон 10 | пробел |
| `0x00000000` | dark | `(0,0,0)` | пробел |
| `0x80FF0000` | light | `(250,122,122)`, тон 94.7 | `-` |
| `0x80FF0000` | dark | `(128,0,0)`, тон 38.3 | `.` |
| `0x00FF0000` | dark | `(0,0,0)` | пробел |
| `0x33CDCDCD` | light | `(237,237,237)`, тон 18 | `.` |
| белый непрозрачный | light | `(255,255,255)` | пробел |

Тот же серый на белом мате дал бы `(245,245,245)` и пробел. Тот же красный `a = 128` на чёрном при `light` дал бы `%`.

### Доказательства

Томас Портер и Том Дафф, «Compositing Digital Images», Computer Graphics, том 18, номер 3, июль 1984, стр. 253–259. SIGGRAPH 1984. Прочитанная копия: <https://cseweb.ucsd.edu/~viscomp/classes/cse163/sp18/readings/p253-porter.pdf>. Та же статья: <https://icg.gwu.edu/sites/g/files/zaxdzs6126/files/downloads/Compositing%20Digital%20Images.pdf>.

В §2 они отвергают прямую четвёрку «полупокрытый красный = (1, 0, 0, 0.5)» и хранят премультиплицированное (0.5, 0, 0, 0.5), потому что каждая операция иначе заново умножает цвет на альфу. В §4.3 для оператора *A over B* доли равны 1 и `(1−αA)`, откуда `cO = cA·1 + cB·(1−αA)`. Они прямо пишут, что это почти обычная интерполяция `B' = F·α + B·(1−α)`, «except that our foreground is pre-multiplied by alpha». На непрозрачном мате (`αB = 1`) это и есть наш `SrcOver`. Подставлять прямые каналы PNG в `cO = cA + cB·(1−αA)`, не умножив `cA` на альфу, значит нарушить условие статьи.

Oracle, Java SE 25, `java.awt.AlphaComposite`: <https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/AlphaComposite.html>. Класс реализует 12 правил Портера и Даффа (SIGGRAPH 84, 253–259). Документация предупреждает, что уравнения статьи определены для компонент, уже умноженных на альфу, и что данные `ColorModel` бывают и премультиплицированными, и нет: перед уравнениями вход приводят к премультиплицированной форме. Для `SRC_OVER`: `Fs = 1`, `Fd = (1−As)`, `Ar = As + Ad·(1−As)`, `Cr = Cs + Cd·(1−As)`. Для непремультиплицированного источника: `Cs = Csr·Asr·Aac`. Это и есть вызов `AlphaComposite.SrcOver`.

Oracle, Java SE 25, `BufferedImage`: <https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/awt/image/BufferedImage.html>. `TYPE_INT_ARGB`: цвет не считается премультиплицированным. `TYPE_INT_ARGB_PRE`: цвет премультиплицирован. `TYPE_INT_RGB`: альфы нет; непрозрачный альфа-канал при записи отбрасывают так, как описано в `AlphaComposite`.

Эрик, «GPUs prefer premultiplication», блог Real-Time Rendering, 10 января 2016: <https://www.realtimerendering.com/blog/gpus-prefer-premultiplication/>. PNG он называет unassociated: полупрозрачный красный хранится как `[255,0,0,127]`, а премультиплицированный вид — `[127,0,0,127]`. Интерполяция соседних `[255,0,0,255]` и `[0,0,0,0]` даёт `[127.5,0,0,127.5]`; это верно только как уже премультиплицированный образец. Иначе полностью прозрачный тексел красится в кайму. Отсюда риск билинейного `scale` по прямому `TYPE_INT_ARGB`: его не чинить в этой задаче сведением до фильтра.

Дополнительно, без имени автора и без даты на самой странице: NVIDIA Developer, «Alpha Blending: To Pre or Not To Pre», <https://developer.nvidia.com/content/alpha-blending-pre-or-not-to-pre>. Прямое смешение записано как `DestinationColor.rgb = (SourceColor.rgb * SourceColor.a) + (DestinationColor.rgb * (1 - SourceColor.a))`. Премультиплицированный вариант умножает RGB на альфу до фильтра и смешивает как `SourceColor.rgb * One + DestinationColor.rgb * (1 - SourceColor.a)`. Страница указывает, что ошибка проявляется при фильтрации, а не при одиночном смешении уже умноженных каналов.

---

### Task 2: Альфа на фон страницы

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/AsciiConverter.java` (вызов около строк 61–62; метод `scale` около строк 83–90; номера сдвинутся, если задача 1 уже вставлена выше)
- Create: `src/test/java/ivan/zelezinski/ascii/ConvertAlphaBackgroundTest.java`
- Test: тот же новый класс, через MockMvc

**Interfaces:**
- Consumes: `convert(InputStream imageStream, int width, Optional<Integer> height, Background background)`. `Background.DARK` и `Background.LIGHT`. Кадр `source` на входе в `scale` — тот, по которому уже посчитан `gridHeight`. После задачи 1 это ориентированный растр. Сигнатуру `convert` не расширять.
- Produces: `scale(BufferedImage source, int width, int height)` возвращает `TYPE_INT_ARGB` с альфой уменьшенного кадра, без мата. `compositeOnBackground(BufferedImage scaled, Background background)` — private, возвращает `TYPE_INT_RGB` того же размера. `toAscii(BufferedImage grid, Background background)` без изменений сигнатуры и получает уже сведённый кадр. Задача 3 обязана оставить сведение после `scale`.

**Не делать:** не сводить альфу до уменьшения и не заливать холст `scale` матом или чёрным. Не оставлять `TYPE_INT_RGB` холстом `scale`. Не ставить `TYPE_INT_ARGB_PRE`. Не применять `Cr = Cs + Cd·(1−As)` к прямому `getRGB`, минуя `AlphaComposite`. Не писать `new Color(0xf5f5f5)`. Не менять luma, рампу, контроллер, фронт, Gradle. Не добавлять `ResampleOp` и не убирать билинейный хинт: это задача 3. Не писать отдельный GIF: прозрачный индекс пройдёт тем же `drawImage`. Не добавлять public-метод и record ради теста. Не коммитить в этом проходе, пока пользователь не попросит.

- [ ] **Step 1: Write the failing test**

Создать `ConvertAlphaBackgroundTest` в пакете `ivan.zelezinski.ascii`. Класс пакетный, без `public`. Аннотации `@SpringBootTest` и `@AutoConfigureMockMvc`. Импорт MockMvc-аннотации как в `ConvertApiTest`: `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`.

Общий вызов: `POST /api/convert`, часть `file`, `width=20`, заголовок `Accept-Language: en`. Кадр 8×8 даёт `height` 10: `round(20 × 8/8 × 0.5)`. Ответ 200, `$.width` = 20, `$.height` = 10, `$.ascii` равен десяти строкам одного символа, повторённого 20 раз, соединённым `\n`.

Фикстура с альфой: `BufferedImage` 8×8 типа `TYPE_INT_ARGB`, `setRGB` одного и того же `int` во все пиксели, `ImageIO.write(..., "png", ...)`. `setRGB` кладёт прямую sRGB-четвёрку. `0x80FF0000` передавать как есть: в Java это отрицательный int, маскировать его до 24 бит нельзя. Сразу после записи прочитать PNG обратно: `ImageIO.read(...).getRGB(0, 0)` совпадает с исходным int. Если альфа при записи пропала, падает фикстура, а не проверка мата. Отдельный белый PNG: `TYPE_INT_RGB`, `Color.WHITE`, `fillRect`, тоже PNG. Так у непрозрачного файла нет альфа-канала. Обратное чтение белого даёт `0xFFFFFFFF`.

| Метод | Пиксель | `background` | Символ сетки |
| --- | --- | --- | --- |
| `transparentPngOnLightBackgroundBecomesSpaces` | `0x00000000` | `light` | пробел |
| `transparentPngOnDarkBackgroundStaysSpaces` | `0x00000000` | `dark` | пробел |
| `semiTransparentRedOnLightUsesSheetMatte` | `0x80FF0000` | `light` | `-` |
| `semiTransparentRedOnDarkUsesBlackMatte` | `0x80FF0000` | `dark` | `.` |
| `transparentRedRgbOnDarkStaysSpaces` | `0x00FF0000` | `dark` | пробел |
| `partialGrayOnLightUsesSheetGrayNotWhite` | `0x33CDCDCD` | `light` | `.` |
| `opaqueWhitePngOnLightBackgroundStaysSpaces` | белый `TYPE_INT_RGB` | `light` | пробел |

Ожидаемый `ascii` собирать так: `String.join("\n", Collections.nCopies(10, glyph.repeat(20)))`, где `glyph` — `" "`, `"-"` или `"."`.

- [ ] **Step 2: Run test to verify it fails**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAlphaBackgroundTest
```

Ожидание: FAIL. Красные методы: `transparentPngOnLightBackgroundBecomesSpaces` (сейчас `@`), `semiTransparentRedOnLightUsesSheetMatte` (сейчас `%`), `partialGrayOnLightUsesSheetGrayNotWhite` (сейчас `%`). `transparentPngOnDarkBackgroundStaysSpaces`, `semiTransparentRedOnDarkUsesBlackMatte`, `transparentRedRgbOnDarkStaysSpaces` и `opaqueWhitePngOnLightBackgroundStaysSpaces` на текущем чёрном холсте могут уже быть зелёными. Зелёный непрозрачный белый тест сам по себе сведение не доказывает.

- [ ] **Step 3: Keep alpha through scale, then composite with SrcOver**

В `convert` заменить пару `scale` / `toAscii` на:

```java
BufferedImage scaled = scale(source, width, gridHeight);
BufferedImage grid = compositeOnBackground(scaled, background);
String ascii = toAscii(grid, background);
```

`scale(BufferedImage source, int width, int height)` по-прежнему private static и возвращает `BufferedImage`. Холст — `BufferedImage.TYPE_INT_ARGB`. На `Graphics2D`: `setComposite(AlphaComposite.Src)`, тот же `KEY_INTERPOLATION` / `VALUE_INTERPOLATION_BILINEAR`, `drawImage(source, 0, 0, width, height, null)`. `dispose` в `finally`. Буфер не заливать.

Добавить:

```java
private static BufferedImage compositeOnBackground(BufferedImage scaled, Background background)
private static Color matte(Background background)
```

`compositeOnBackground` создаёт `TYPE_INT_RGB` размера `scaled`, в `try/finally` заливает `matte(background)` через `fillRect`, ставит `AlphaComposite.SrcOver` и рисует `drawImage(scaled, 0, 0, null)`. Интерполяцию на этом `Graphics2D` не включать.

`matte`: для `Background.DARK` вернуть `new Color(0, 0, 0)`; для светлого — `new Color(0xf5, 0xf5, 0xf5)`.

Импорты: `java.awt.AlphaComposite`, `java.awt.Color`. `toAscii` не менять.

- [ ] **Step 4: Run tests to verify they pass**

```
.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertAlphaBackgroundTest
.\gradlew.bat test
```

Ожидание: оба `BUILD SUCCESSFUL`. Старые белые, чёрные и JPEG-фикстуры без альфы остаются прежними: непрозрачный пиксель при `SrcOver` заменяет мат.

- [ ] **Step 5: Commit only if the user asks**

Файлы коммита: `AsciiConverter.java` и `ConvertAlphaBackgroundTest.java`. Этот план в тот коммит не добавлять, если пользователь не попросил коммитить документацию. Сообщение: `feature: composite image alpha onto page background`. В коммите не больше 300 строк кода. Push не делать, пока пользователь не попросил.
