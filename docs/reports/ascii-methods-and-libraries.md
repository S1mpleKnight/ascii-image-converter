# Отчёт: методы, алгоритмы и библиотеки ASCII-конвертации

Сохранено 22 декабря 2026. Исходное исследование выполнено 20 декабря 2026. Ниже полный текст отчёта, без сокращения терминов, таблиц и источников.

Этот файл — архив исследования. Принятые решения первой версии сжато записаны в `docs/roadmap.md`. Как устроен текущий код — в `docs/reports/tone-based-mechanism.md`.

---

Проект `ascii-image-converter` сейчас — заготовка Spring Boot. Стек уже выбран: Java 25, Spring Boot 4.2.1, Gradle, Thymeleaf, TwelveMonkeys ImageIO. Ниже — обзор темы, существующих решений, отзывов и трёх лучших вариантов для этого сервиса. Счётчики звёзд GitHub сняты через GitHub API 20 декабря 2026. Если источник не удалось проверить, это указано отдельно.

---

## 1. Что это за задача

**ASCII-art** — картинка из печатных символов фиксированной ширины. Wikipedia описывает автоматическую конвертацию как частный случай векторного квантования: изображение сводят к оттенкам серого с меньшей разрядностью и каждому уровню назначают символ. Три ограничения качества: **глубина тона**, **резкость**, **пропорции** символьной ячейки. [Wikipedia: ASCII art](https://en.wikipedia.org/wiki/ASCII_art)

Рядом стоят родственные форматы:

- **ANSI-art** — текст плюс управляющие последовательности цвета и курсора (наследие IBM PC / ANSI.SYS). [Wikipedia: ASCII art, раздел ANSI](https://en.wikipedia.org/wiki/ASCII_art)
- **Unicode block-art** — символы блока Block Elements (`▀▄█░▒▓` и квадранты, U+2580–U+259F). [Unicode Block Elements](https://www.unicode.org/Public/18.0.0/charts/nameslist/2580/)
- **Braille-art** — 256 шаблонов U+2800–U+28FF; одна ячейка кодирует сетку 2×4 точек. [Unicode Braille Patterns](https://www.unicode.org/Public/18.0.0/charts/nameslist/2800/)

### Как работает классический конвертер

1. **Чтение изображения.** Для Java это ImageIO; TwelveMonkeys добавляет WebP, TIFF, PSD и другие форматы, которых нет в JDK. [TwelveMonkeys](https://haraldk.github.io/TwelveMonkeys/)
2. **Уменьшение до сетки символов.** Один символ соответствует прямоугольной области исходника. Масштабирование лучше делать с усреднением (Lanczos / качественный resample), иначе детали пропадают. TwelveMonkeys даёт `ResampleOp` с Lanczos/Mitchell. [TwelveMonkeys](https://haraldk.github.io/TwelveMonkeys/)
3. **Яркость.** RGB переводят в luma. ITU-R BT.601-7 задаёт  
   `Y' = 0.299 R' + 0.587 G' + 0.114 B'`. [ITU-R BT.601-7](https://www.itu.int/rec/R-REC-BT.601-7-201103-I/en)  
   jp2a по умолчанию использует близкие веса `0.2989 / 0.5866 / 0.1145`. [man jp2a](https://manpages.debian.org/unstable/jp2a/jp2a.1.en.html)  
   Для sRGB чаще берут BT.709: `0.2126 / 0.7152 / 0.0722`. Простое среднее `(R+G+B)/3` хуже совпадает с восприятием.
4. **Рампа символов.** Яркость индексирует строку символов от «плотных» к «редким». Paul Bourke (1997) дал длинную рампу из 70 символов и короткую `" .:-=+*#%@"`. Он же отметил: плотность глифов зависит от шрифта, а ячейка выше, чем шире, поэтому по вертикали обычно берут примерно вдвое меньше отсчётов. [Paul Bourke](https://paulbourke.net/dataformats/asciiart/)
5. **Коррекция пропорций.** SciPythons показывает практическую формулу: высота в символах = ширина × (высота/ширина картинки) × (ширина ячейки / высота ячейки). Для JetBrains Mono это около `0.45`, часто берут `0.5`. [SciPythons](https://scipython.com/blog/ascii-art/)
6. **Инверсия фона.** На тёмном терминале плотный глиф читается как светлый участок; на светлой странице рампу разворачивают. [SciPythons](https://scipython.com/blog/ascii-art/)
7. **Цвет (по желанию).** Символ красят средним цветом ячейки: ANSI в терминале, CSS в HTML.
8. **Выход.** Текст, HTML в `<pre>`, PNG с отрисованными глифами.

Рампа Bourke не привязана к шрифту. SciPythons измерил покрытие чернилами для JetBrains Mono: 16% пар символов стоят в неверном порядке, `@` закрывает лишь около четверти ячейки. Более точный тон получается, если рампу калибровать по реальному шрифту. [SciPythons](https://scipython.com/blog/ascii-art/)

### Более сильные алгоритмы

- **Подбор глифа по форме.** AAlib строил таблицу приближения по растру шрифта. [AA-project](https://aa-project.sourceforge.net/) Java-проект asciimg сравнивает плитку с растром каждого символа по MSE или SSIM. [korhner, часть 2](https://korhner.github.io/java/image-processing/ascii-art-generator-part-2/)
- **Края.** jp2a умеет подсвечивать градиент направленными символами `-/|\`. [man jp2a](https://manpages.debian.org/unstable/jp2a/jp2a.1.en.html)
- **Structure-based ASCII art** (Xu, Zhang, Wong, SIGGRAPH 2010): тоновые методы дают «полутоновую» картинку и требуют высокого разрешения текста; метод подгоняет контуры символами через метрику AISS и ограниченную деформацию. [страница статьи](https://ttwong12.github.io/papers/asciiart/asciiart.html), [ACM](https://dl.acm.org/doi/10.1145/1833349.1778789)
- **Unicode-мозаика.** Chafa по умолчанию комбинирует несколько диапазонов Unicode и прямо пишет, что один только `U+2580` даёт «приемлемый», но более слабый результат. [Chafa](https://hpjansson.org/chafa/)

---

## 2. Существующие решения

### Классические CLI и библиотеки

| Решение | Язык | Тип | Лицензия | Цвет | Выход | Звёзды / статус |
|---|---|---|---|---|---|---|
| [jp2a](https://github.com/cslarsen/jp2a) | C | CLI | GPL-2.0 | ANSI / truecolor / CSS | текст, HTML | 1092★, 15 issues; репозиторий cslarsen почти не двигался с 2017; man Debian указывает homepage форка [Talinx/jp2a](https://github.com/Talinx/jp2a) |
| [libcaca / img2txt](https://github.com/cacalabs/libcaca) | C | библиотека + CLI | WTFPL | да | ANSI, UTF-8, HTML, SVG, TGA | 710★, 39 issues; dither Floyd–Steinberg, учёт размера шрифта 6×10 |
| [AAlib](https://aa-project.sourceforge.net/aalib/) | C | библиотека | LGPLv2 (по Wikipedia) | в основном тон | терминал | последний релиз 1.4rc4, 2001; использовалась в MPlayer/VLC |
| [Chafa](https://github.com/hpjansson/chafa) | C | CLI + C API | LGPL-3.0+ | truecolor / 256 / 16 | Unicode, ANSI, Sixel, Kitty, iTerm2 | **5480★**, 59 issues; релиз 1.18.3 от 2026-09-23 |
| [ascii-image-converter](https://github.com/TheZoraiz/ascii-image-converter) | Go | CLI + Go-пакет | Apache-2.0 | 24/8 бит, grayscale | терминал, TXT, PNG, экспериментальный GIF, braille | **3611★**, 23 issues; последний push 2024-04-14 |

### Java

Готовой «взрослой» Java-библиотеки уровня Chafa нет.

- **[korhner/asciimg](https://github.com/korhner/asciimg)** — MIT, 424★, 5 issues, последний push 2021-09-05. Библиотека: кэш растров шрифта, MSE/SSIM, выход строка или PNG. Цвет в исходном плане автора так и остался в списке «дальнейшей работы». [блог](https://korhner.github.io/java/image-processing/ascii-art-generator-part-2/)
- **[Furlanetto-Dev/image-to-ascii](https://github.com/Furlanetto-Dev/image-to-ascii)** — MIT, 13★, Maven `io.github.seujorgenochurras:image-to-ascii:0.0.5`. Рампа, «HUMAN_EYE», ANSI-цвет, даже ASCII-видео. Мало отзывов.
- **img2a (Teriks)** — Maven Central всё ещё публикует `com.github.teriks:img2a:1.2.3`, BSD-3-Clause, выход текст / HTML5 / картинка, цвет. [Maven Central](https://central.sonatype.com/artifact/com.github.teriks/img2a/1.2.3). Страница GitHub и API 20.12.2026 вернули **404**, поэтому звёзды и живость репозитория **не подтверждены**.
- **[alcibiade/asciiart](https://github.com/SoominHan/asciiart)** / Maven `org.alcibiade:asciiart-core:1.1.0`, LGPLv3. В основном таблицы и графики для логов; `PictureWidget` умеет картинку в текст. Это не специализированный фотоконвертер.

TwelveMonkeys — не конвертер ASCII, а чтение форматов и resample/dither для своего пайплайна.

### Python и JavaScript

- **[ascii_magic](https://github.com/LeandroBarone/python-ascii_magic)** — MIT, 191★, 0 открытых issues; PyPI 2.7.5, порядка 32.6 тыс. загрузок за неделю. Рампа, `width_ratio` по умолчанию 2.2, терминал, HTML, PNG. [PyPI](https://pypi.org/project/ascii-magic/)
- **[IonicaBizau/image-to-ascii](https://github.com/IonicaBizau/image-to-ascii)** — MIT, **1665★**. Рампа по умолчанию `" .,:;i1tfLCG08@"`, цвет ANSI включён по умолчанию, `pxWidth: 2` для пропорций.
- **[aalib.js](https://mir3z.github.io/aalib.js/)** — браузерная JS-библиотека, цветные символы.
- **[chafa-wasm](https://github.com/hectorm/chafa-wasm)** — Chafa в браузере/Node.

### Веб-сервисы

- **[asciiart.eu](https://www.asciiart.eu/image-to-ascii)** — много рамп, яркость/контраст, края, копирование, PNG и TXT. Политика: инструменты обрабатывают файлы **в браузере**, на сервер не загружают. [privacy](https://www.asciiart.eu/privacy-policy)
- **[TEXT-IMAGE.com](https://www.text-image.com/convert/ascii.html)** — загрузка файла, ширина в символах; на Reddit в 2015 хвалили автокоррекцию пропорций. Политику хранения загрузок на этой странице проверить не удалось.
- **GlassGiant** — исторически известный конвертер; 20.12.2026 страница ответила «temporarily unavailable».
- **[font.gg](https://www.font.gg/image-to-ascii)** — локально в браузере; режимы Classic/Blocks/Braille; явно предупреждает про растяжение и высоту ячейки; TXT хранит пробелы, PNG и HTML — цвет.
- Сравнение kott.io (сентябрь 2026) само по себе вторичный обзор и продвигает свой продукт; полезно как список критериев: длина рампы, dither, цвет, экспорт, пропорции. [kott.io](https://kott.io/journal/best-online-image-to-ascii-converters-tested-and-ranked)

---

## 3. Что хвалят и на что жалуются

**Качество зависит от картинки и размера.** В issue TheZoraiz пользователь сравнил слабый результат с примерами в README. Автор ответил: «Ascii art can be a hit or miss depending on the image»; помогают большая сетка, другая рампа или braille. [issue #46](https://github.com/TheZoraiz/ascii-image-converter/issues/46)

**Пропорции и шрифт.** На Reddit спрашивали конвертер, который сохраняет пропорции: «art becomes higher because of proportion of a single letter». [r/opensource](https://www.reddit.com/r/opensource/comments/152wqbw/looking_for_a_good_open_source_image_to_ascii_art/) В 2015 хвалили text-image.com за автокоррекцию и всё равно писали, что в комментарии Reddit картинка «still too high». [тред 2015](https://www.reddit.com/r/InternetIsBeautiful/comments/2yca7x/turn_images_into_ascii_art/) font.gg прямо советует увеличить высоту ячейки, если вставка выглядит растянутой. [font.gg](https://www.font.gg/image-to-ascii)

**Копирование.** TXT сохраняет пробелы; цвет живёт в HTML/PNG. Вставка в чат без моноширинного блока ломает сетку. [r/ASCII](https://www.reddit.com/r/ASCII/comments/l0lqzl/how_to_upload_ascii_to_reddit_without_it_getting/)

**Шрифт в браузере.** Stack Overflow: `font-family: monospace` недостаточно; если глифа нет, браузер берёт fallback другой ширины и ломает рисунок. Надёжнее свой `@font-face` с полным набором символов. [SO 26367341](https://stackoverflow.com/questions/26367341/which-font-to-render-ascii-art-on-all-browsers) Для braille TheZoraiz пишет, что отображение «heavily depends» на шрифте терминала; в issue #50 смена шрифта исправила «едва видимые» точки. [README](https://github.com/TheZoraiz/ascii-image-converter), [issue #50](https://github.com/TheZoraiz/ascii-image-converter/issues/50)

**Цвет и сохранение.** Пользователь хотел файл с escape-последовательностями; `--save-txt` пишет только бесцветный текст. Автор признал, что проект «technically» не поддерживается: релиза не было годами. [issue #40](https://github.com/TheZoraiz/ascii-image-converter/issues/40)

**Скорость и качество CLI.** На HN chafa хвалят как сильный инструмент терминальной графики; отдельно отмечают Unicode-мозаику как более качественную, чем одни half-block или braille. [HN, 228 points](https://news.ycombinator.com/item?id=46278208) В треде 2022 писали, что chafa заметно лучше libcaca, потому что использует больший набор Unicode. [HN 2022](https://news.ycombinator.com/item?id=32797681)

**Приватность.** Современные веб-конвертеры делают упор на обработку в браузере: asciiart.eu, font.gg и ряд других прямо пишут, что картинка не уходит на сервер. Для Spring-сервиса это важный контраст: загрузка на сервер требует явной политики (не хранить исходник, лимит размера, удаление после ответа).

**Сопровождение.** jp2a: автор больше не поддерживает Windows-бинарники; в issues есть зависания и претензии к цвету. [jp2a issues](https://github.com/cslarsen/jp2a/issues), [issue #3](https://github.com/cslarsen/jp2a/issues/3) Man-страница Debian уже указывает новый homepage форка.

Отзывов уровня «рейтинг продукта» у Java-библиотек почти нет: 13 звёзд у Furlanetto и недоступный GitHub img2a — слишком мало, чтобы судить о качестве по сообществу.

---

## 4. Топ-3 варианта для этого проекта

Критерии: Java/Spring без чужого процесса, контроль качества, цвет, TXT+HTML+PNG, лицензия, отзывы.

### 1. Свой tone-based конвертер на ImageIO + TwelveMonkeys — лучший вариант по умолчанию

**Суть.** Свой код: чтение → качественный resize с учётом пропорций ячейки → luma → рампа (короткая и Bourke) → опциональный цвет ячейки → TXT / HTML `<pre>` / PNG глифов.

**Почему первое место.**
- Полностью ложится на уже выбранный стек.
- Алгоритм документирован десятилетиями: Bourke, Wikipedia, jp2a, SciPythons.
- Можно сразу закрыть типичные жалобы: пропорции, инверсия под светлый/тёмный фон, моноширинный шрифт в CSS, несколько форматов выхода.
- TwelveMonkeys уже даёт WebP/TIFF и хороший resample; Floyd–Steinberg в той же библиотеке пригодится для короткой рампы.

**Компромиссы.** Тон без формы даёт «зернистый» портрет на узкой сетке — это прямо сказано в статье SIGGRAPH 2010. Нужно самим калибровать рампу и шрифт.

**Отзывы.** Пользователи стабильно требуют пропорции, размер сетки и предсказуемый шрифт — это как раз параметры такого конвертера. [r/opensource](https://www.reddit.com/r/opensource/comments/152wqbw/looking_for_a_good_open_source_image_to_ascii_art/), [SciPythons](https://scipython.com/blog/ascii-art/)

**Чему учиться, не оборачивая:** jp2a (HTML/CSS, края), ascii-image-converter (PNG/TXT, цвет, braille), ascii_magic (`width_ratio`, HTML, PNG).

### 2. Подбор глифа по форме (как asciimg / AAlib) плюс Unicode-блоки

**Суть.** Для выбранного моноширинного шрифта заранее растеризовать символы и для каждой плитки выбрать ближайший глиф (MSE, SSIM или покрытие + направление края). Отдельный режим: half-block / квадранты / braille.

**Почему второе.** Лучше держит контуры, чем одна яркость. Есть живой Java-ориентир: korhner/asciimg, 424★, MIT. Chafa показывает, что смесь Unicode-символов заметно поднимает качество. [asciimg](https://github.com/korhner/asciimg), [Chafa](https://hpjansson.org/chafa/)

**Компромиссы.** Медленнее: на каждую ячейку перебор алфавита. Качество привязано к шрифту сервера. Braille и блоки часто «ломаются», если у клиента нет глифов. [issue #50](https://github.com/TheZoraiz/ascii-image-converter/issues/50), [SO про fallback-шрифт](https://stackoverflow.com/questions/26367341/which-font-to-render-ascii-art-on-all-browsers)

**Отзывы.** HN: мозаика Chafa выглядит лучше привычных half-block/braille. asciimg мало обсуждают; 5 открытых issues, последний push в 2021 — библиотеку лучше читать как учебный код, не как зависимость.

### 3. Structure-based ASCII art (SIGGRAPH 2010) как отдельный режим

**Суть.** Не тон, а линии: векторизация, подбор символа по форме, лёгкая деформация контура.

**Почему третье.** Это единственный широко цитируемый академический ответ на «ASCII похож на полутон». Для логотипов и рисунков результат ближе к ручной работе. [Xu et al., 2010](https://ttwong12.github.io/papers/asciiart/asciiart.html)

**Компромиссы.** Тяжёлая оптимизация, слабая фотореалистичность, нет готовой Java-библиотеки. Для первого релиза веб-сервиса избыточно.

**Отзывы.** Авторы пишут про user study против тоновых методов; независимых пользовательских обзоров готового продукта на этом алгоритме в ходе поиска не нашлось.

### Что сознательно не ставить в топ как основу сервиса

- **Обернуть Chafa/jp2a процессом** — лучшее качество «из коробки», но GPL/LGPL, нативная зависимость и чужой CLI плохо стыкуются с чистым Java-сервисом.
- **Взять Furlanetto / img2a / alcibiade как ядро** — мало звёзд или узкая задача; img2a на GitHub сейчас даже не открылся.
- **Проксировать чужой веб-конвертер** — нет контроля качества, лицензии и приватности загрузок.

---

## 5. Рекомендация

**По умолчанию для Java web service: вариант 1 — свой luminance-ramp конвертер.**

Практичный минимум первой версии:

- загрузка через TwelveMonkeys/ImageIO;
- ширина в символах и авто-высота с коэффициентом ячейки около 0.5, с возможностью подстроить;
- luma BT.601 или BT.709, не среднее RGB;
- две рампы: короткая Bourke и длинная;
- переключатель светлый/тёмный фон;
- цвет ячейки в HTML;
- выходы: копируемый текст, HTML, PNG;
- свой моноширинный шрифт в CSS;
- исходник после ответа не хранить, лимит размера файла.

Вариант 2 имеет смысл вторым режимом («чётче / Unicode»). Вариант 3 — исследовательский режим позже.

Готовые Java-библиотеки стоит читать как примеры, не подключать как основу: сообщество маленькое, сопровождение слабое, а ядро алгоритма для этого стека короткое и полностью контролируемое.

---

## 6. Источники

**Тема и алгоритмы**
- https://en.wikipedia.org/wiki/ASCII_art
- https://paulbourke.net/dataformats/asciiart/
- https://scipython.com/blog/ascii-art/
- https://www.itu.int/rec/R-REC-BT.601-7-201103-I/en
- https://www.unicode.org/Public/18.0.0/charts/nameslist/2580/
- https://www.unicode.org/Public/18.0.0/charts/nameslist/2800/
- https://ttwong12.github.io/papers/asciiart/asciiart.html
- https://dl.acm.org/doi/10.1145/1833349.1778789
- https://aa-project.sourceforge.net/
- https://aa-project.sourceforge.net/aalib/
- https://en.wikipedia.org/wiki/AAlib

**Инструменты и библиотеки**
- https://github.com/cslarsen/jp2a
- https://github.com/Talinx/jp2a
- https://manpages.debian.org/unstable/jp2a/jp2a.1.en.html
- https://github.com/cacalabs/libcaca
- https://manpages.debian.org/unstable/caca-utils/img2txt.1.en.html
- https://github.com/hpjansson/chafa
- https://hpjansson.org/chafa/
- https://github.com/hectorm/chafa-wasm
- https://github.com/TheZoraiz/ascii-image-converter
- https://github.com/korhner/asciimg
- https://korhner.github.io/java/image-processing/ascii-art-generator/
- https://korhner.github.io/java/image-processing/ascii-art-generator-part-2/
- https://github.com/Furlanetto-Dev/image-to-ascii
- https://central.sonatype.com/artifact/com.github.teriks/img2a/1.2.3
- https://github.com/SoominHan/asciiart
- https://central.sonatype.com/artifact/org.alcibiade/asciiart-core/1.1.0
- https://github.com/LeandroBarone/python-ascii_magic
- https://pypi.org/project/ascii-magic/
- https://github.com/IonicaBizau/image-to-ascii
- https://www.npmjs.com/package/image-to-ascii
- https://mir3z.github.io/aalib.js/
- https://haraldk.github.io/TwelveMonkeys/
- https://github.com/haraldk/TwelveMonkeys

**Веб-сервисы**
- https://www.asciiart.eu/image-to-ascii
- https://www.asciiart.eu/privacy-policy
- https://www.text-image.com/convert/ascii.html
- http://www.glassgiant.com/ascii/ (на момент проверки: temporarily unavailable)
- https://www.font.gg/image-to-ascii
- https://kott.io/journal/best-online-image-to-ascii-converters-tested-and-ranked

**Отзывы и обсуждения**
- https://github.com/TheZoraiz/ascii-image-converter/issues/46
- https://github.com/TheZoraiz/ascii-image-converter/issues/40
- https://github.com/TheZoraiz/ascii-image-converter/issues/50
- https://github.com/cslarsen/jp2a/issues
- https://github.com/cslarsen/jp2a/issues/3
- https://news.ycombinator.com/item?id=46278208
- https://news.ycombinator.com/item?id=32797681
- https://news.ycombinator.com/item?id=28548120
- https://www.reddit.com/r/opensource/comments/152wqbw/looking_for_a_good_open_source_image_to_ascii_art/
- https://www.reddit.com/r/InternetIsBeautiful/comments/2yca7x/turn_images_into_ascii_art/
- https://www.reddit.com/r/ASCII/comments/l0lqzl/how_to_upload_ascii_to_reddit_without_it_getting/
- https://stackoverflow.com/questions/26367341/which-font-to-render-ascii-art-on-all-browsers
- https://stackoverflow.com/questions/32987103/image-to-ascii-art-conversion
- https://stackoverflow.com/questions/56100461/how-to-draw-an-image-using-ascii-symbols

**GitHub API (звёзды на 2026-12-20)**  
`hpjansson/chafa` 5480; `TheZoraiz/ascii-image-converter` 3611; `IonicaBizau/image-to-ascii` 1665; `cslarsen/jp2a` 1092; `cacalabs/libcaca` 710; `korhner/asciimg` 424; `LeandroBarone/python-ascii_magic` 191; `Furlanetto-Dev/image-to-ascii` 13.

