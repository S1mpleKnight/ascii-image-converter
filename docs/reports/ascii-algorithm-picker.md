# Отчёт: пять алгоритмов ASCII для выбора на странице

Дата: 22 декабря 2026.

Задача: разобрать пять алгоритмов, которые пользователь хочет выбирать на странице, и записать, что каждый делает, чего уже нет в текущем пайплайне и что это значит для Strategy на бэкенде. Код этим отчётом не меняется. Коммит не делается.

Источники — страницы владельцев, спецификации, man-страницы, исходники библиотек и Unicode. Если утверждение опирается только на вторичный текст или страницу не удалось открыть, это сказано прямо. Архив методов: [ascii-methods-and-libraries.md](ascii-methods-and-libraries.md).

Проверка источников выполнена 22 декабря 2026.

---

## Текущий пайплайн

`POST /api/convert` принимает `file`, `width` 20…400, необязательные `height` и `ramp`, `background` `dark` или `light`. `AsciiConverter.convert` читает кадр, применяет EXIF Orientation, считает высоту сетки с `CELL_ASPECT = 0.6 / 1.05`, уменьшает кадр Lanczos (`ResampleOp.FILTER_LANCZOS`) до сетки символов, сводит альфу на фон, считает тон и собирает строку.

Тон: luma ITU-R BT.601-7 §2.5.1  
`EY′ = 0.299 ER′ + 0.587 EG′ + 0.114 EB′`.  
PDF рекомендации открыт 22 декабря 2026.  
https://www.itu.int/rec/R-REC-BT.601-7-201103-I/en  
https://www.itu.int/dms_pubrec/itu-r/rec/bt/R-REC-BT.601-7-201103-I!!PDF-E.pdf

Фон `dark` оставляет luma. Фон `light` берёт `255 − luma`. После уменьшения одна ячейка — один пиксель RGB.

Рампы в `AsciiRamps`:

- `short`: `" .:-=+*#%@"` (10 знаков). Совпадает с короткой рампой Paul Bourke.
- `long`: 70 знаков Bourke, развёрнутые так, что индекс 0 — пробел.

`ramp=short` (и отсутствие поля) идёт в `FloydSteinberg.indices`. `ramp=long` берёт ближайший глиф: `round(tone / 255.0 * (length − 1))`, без dither.

Страница держит радиовыбор `short` / `long`. Лист ASCII рисуется `"IBM Plex Mono"`, `line-height: 1.05`.

Ширина и высота ответа — размер сетки в символах. Потолок высоты 400.

---

## Сводная таблица

| Алгоритм | Что выбирает глиф | Сетка отсчётов относительно символов | Набор знаков | Рампа short/long | Фон dark/light | Уже в проекте |
| --- | --- | --- | --- | --- | --- | --- |
| Яркость / brightness mapping | ближайший уровень рампы по одному тону ячейки | 1×1 на символ | рампа Bourke | да, это текущий смысл рампы | инверсия тона до индекса | да, `ramp=long` |
| Края | направленный знак `=/|\\`, если градиент выше порога; иначе пробел (режим «только края», как jp2a `--edges-only`) | 1×1 на символ; градиенту нужны соседи | `=/|\\` | поле `ramp` принимается, глиф не выбирается | Собель по тону с учётом фона; порог 0.5 после нормировки | нет |
| Форма / spatial matching | глиф, чей растр ближе к плитке (MSE, SSIM или таблица AAlib) | плитка крупнее 1 пикселя; AAlib берёт 2×2 отсчёта на символ | алфавит шрифта, часто длинная рампа Bourke | рампа задаёт алфавит, не индекс тона | фон задаёт цвет бумаги при растеризации глифа | нет |
| Dither Floyd–Steinberg | квантование тона плюс раздача ошибки 7/16, 3/16, 5/16, 1/16 | 1×1 на символ | короткая рампа | сейчас включён только на `short` | инверсия тона до диффузии | да, только `short` |
| Dither Atkinson | квантование плюс шесть долей по 1/8; 1/4 ошибки отбрасывается | 1×1 на символ | имеет смысл на короткой рампе и на Braille | отдельный режим или флаг; сейчас нет | та же инверсия тона | нет |
| Braille U+2800…U+28FF | 8 двоичных точек 2×4 | **2× ширина и 4× высота** символьной сетки | 256 шаблонов Unicode | рампа не используется | порог по тону; `light` поднимает точки на тёмных местах исходника, если тон уже инвертирован | нет |

Общий вход всех режимов: тот же растр после decode, Orientation и сведения альфы. Общий выход: текст сетки плюс `width` и `height` **в символах**. Braille меняет плотность resample, не смысл полей `width`/`height`.

---

## 1. Классическая яркость / Brightness Mapping

### Что делает

1. Уменьшить кадр до сетки символов.
2. Перевести ячейку в один тон.
3. Отобразить тон на индекс рампы.
4. Взять символ с этим индексом.

Wikipedia описывает автоматическую конвертацию как частный случай: кадр сводят к серому с меньшей разрядностью и каждому уровню назначают символ. Это вторичный обзор, со ссылкой `[citation needed]` у фразы про vector quantization.  
https://en.wikipedia.org/wiki/ASCII_art

Владелец классических рамп — страница Paul Bourke, февраль 1997, открыта 22 декабря 2026. Длинная «стандартная» рампа black → white:

```
"$@B%8&WM#*oahkbdpqwmZO0QLCJUYXzcvunxrjft/\|()1{}[]?-_+~<>i!lI;:,"^`'. "
```

Короткая рампа на 10 уровней: `" .:-=+*#%@"`. Bourke пишет, что плотность глифа зависит от шрифта, ячейка выше, чем шире, и при неизвестной пропорции шрифта по вертикали часто берут вдвое меньше отсчётов. Если пропорция известна, выборку можно сделать точной.  
https://paulbourke.net/dataformats/asciiart/

Проект разворачивает длинную рампу, чтобы пробел оставался индексом 0 на тёмном фоне. Это решение продукта, не цитата Bourke: у Bourke строка идёт от плотного к редкому.

### Вход, выход, сетка, набор

- Вход: RGB ячейки после resample.
- Выход: один символ рампы.
- Сетка символов совпадает с сеткой отсчётов.
- Набор знаков — выбранная рампа. Короткая даёт 10 ступеней, длинная 70.

### Что уже есть

`ramp=long` — ближайший глиф без dither. Формула индекса: `round(tone / 255.0 * (characters.length() - 1))`. Luma BT.601 и инверсия фона уже стоят до этой формулы.

`ramp=short` сейчас не является чистым brightness mapping: на короткой рампе стоит Floyd–Steinberg.

### Java

Отдельная native-зависимость не нужна. Достаточно цикла по уже уменьшенной сетке. Класс выбора глифа лучше держать отдельно от `AsciiConverter`: файл конвертера уже 173 строки, лимит класса 500.

Растеризовать шрифт для этого режима не требуется. Качество рампы всё равно зависит от IBM Plex Mono: Bourke прямо пишет про разную плотность глифов в разных гарнитурах. Калибровка рампы по покрытию чернил в этом отчёте не измерялась.

### Рампа и фон

- `short` без dither — чистый brightness mapping на 10 знаков. Сейчас такого режима нет: short всегда с Floyd–Steinberg.
- `long` — текущий brightness mapping на 70 знаков.
- `dark`: больший тон → более плотный глиф.
- `light`: тон инвертирован до индекса, белый исходник даёт пробел.

### Отказы и пределы качества

Один тон на ячейку теряет контур внутри клетки. SIGGRAPH 2010 пишет, что тоновые методы дают полутоновый результат и требуют высокой текстовой плотности.  
https://ttwong12.github.io/papers/asciiart/asciiart.html

Длинная рампа не равна линейной шкале покрытия IBM Plex Mono. Bourke предупреждает о шрифте; измерение покрытия Plex в этом отчёте не делалось.

На узкой сетке портрет читается как зерно. Смена рампы не возвращает детали, которые Lanczos уже усреднил в один пиксель ячейки.

### Источники

- https://paulbourke.net/dataformats/asciiart/
- https://www.itu.int/dms_pubrec/itu-r/rec/bt/R-REC-BT.601-7-201103-I!!PDF-E.pdf
- https://en.wikipedia.org/wiki/ASCII_art (вторичный)

---

## 2. Края / Edge Detection

### Что делает

Режим края не заменяет тон целиком, если следовать jp2a. Man-страница Debian для jp2a 1.3.0 (22 сентября 2024) описывает два флага:

- `--edge-threshold`: градиент выше порога закрашивает линии и края направленными глифами, пример в man: `-/|\`. Порог зависит от кадра, ориентир около `0.5`.
- `--edges-only`: рисовать только края, как линейный рисунок; использовать вместе с `--edge-threshold`.

Та же man задаёт `--background=light|dark` и `--invert`. Веса яркости по умолчанию: `0.2989 / 0.5866 / 0.1145`, близко к BT.601, но не те же числа, что в рекомендации ITU.  
https://manpages.debian.org/unstable/jp2a/jp2a.1.en.html

Исходник форка Talinx/jp2a `src/image.c` (ветка `master`, открыт 22 декабря 2026) уточняет реализацию:

- направленные знаки в коде: `"=/|\\"` , не строка `-/|\` из man;
- градиент — свёртка 2×2, не Sobel:

```
kernel_x = { -1, 0, 1, 0 }
kernel_y = { -1, 1, 0, 0 }
```

по четырём соседним яркостям `(x,y)`, `(x+1,y)`, `(x,y+1)`, `(x+1,y+1)`;
- величина `sqrt(gx² + gy²)`;
- направление `atan(gy / gx)`;
- индекс в четыре направленных знака: `direction / π * 4 + 0.5`, затем `fmod(..., 4)`.

https://raw.githubusercontent.com/Talinx/jp2a/master/src/image.c

Расхождение man и исходника по набору знаков реальное. Для этого проекта достаточно зафиксировать один набор и не копировать jp2a как процесс.

### Sobel и Canny

Оператор Sobel–Feldman: доклад 1968 года в SAIL, сами авторы его не публиковали. Irwin Sobel в заметке 2014/2015 (обновление 14 июня 2015) даёт ядра 3×3:

```
x:  -1  0  1     y:  1  2  1
    -2  0  2         0  0  0
    -1  0  1        -1 -2 -1
```

и порог края `|G′|² > T`.  
https://skynet.ecn.purdue.edu/~ace/vip/History_and_Definition_of_Sobel_Operator.pdf

Документация OpenCV 4.14 повторяет те же ядра 3×3 и величину `G = sqrt(Gx² + Gy²)`. OpenCV — стандартная документация реализации, не исходная публикация Sobel.  
https://docs.opencv.org/4.14.0/d2/d2c/tutorial_sobel_derivatives.html

Canny, 1986: детектор с критериями detection, localization и одного отклика на край; практическая схема — максимумы величины градиента после сглаживания Gaussian, затем пороги.  
John Canny, «A Computational Approach to Edge Detection», IEEE TPAMI, vol. PAMI-8, no. 6, pp. 679–698, November 1986.  
https://doi.org/10.1109/tpami.1986.4767851  
PDF копия открыта: https://www.cse.ust.hk/~quan/comp5421/notes/canny1986.pdf

Учебник OpenCV описывает шаги Canny: Gaussian, Sobel, non-maximum suppression, hysteresis с двумя порогами. На выходе тонкие бинарные края.  
https://docs.opencv.org/4.14.0/da/d22/tutorial_py_canny.html

Для ASCII-сетки Canny избыточен. Ячейка уже один усреднённый отсчёт. jp2a для той же задачи берёт простой градиент и порог, без thinning и hysteresis. Canny ещё и требует OpenCV/нативной библиотеки либо своей реализации NMS. Для выбора глифа `-/|\` достаточно величины и направления градиента на сетке символов или на чуть более плотной сетке. Имеет смысл считать градиент после Lanczos, на той же сетке, что и тон.

### Вход, выход, сетка, набор

- Вход: яркость соседних ячеек.
- Выход: направленный знак на сильном крае; иначе символ рампы, либо пробел в режиме «только края».
- Размер символьной сетки тот же, что у brightness mapping.
- Набор: рампа плюс несколько направленных ASCII-знаков. Unicode не обязателен.

### Что уже есть

Краевого режима нет. Есть luma, resample и рампы, которые можно оставить для не-краевых ячеек.

### Java

Ядра 2×2 или Sobel 3×3 пишутся циклом по `double[][]` тона. Новая native-зависимость не нужна. Порог — параметр продукта; jp2a называет ориентир `0.5` в своих единицах градиента, переносить это число без калибровки нельзя.

На границе сетки ядро обрезается или дополняется краем. Это решение реализации, jp2a в прочитанном фрагменте берёт `x+1`/`y+1` без показанной в этом отчёте защиты последней колонки.

### Рампа и фон

Рампа остаётся нужной, если края только подсвечиваются. В режиме «только края» рампа не выбирает глиф.

Инверсия фона меняет тон, но направление края после `255 − luma` меняет знак градиента. Набор из четырёх направлений обычно симметричен (`/` и `\\`, `|` и `-`), поэтому картинка края часто переживает инверсию. Это наблюдение о симметрии знаков, не утверждение jp2a. Надёжнее считать градиент по luma до инверсии и применять инверсию только к тоновой заливке.

`background=light` на странице рисует тёмные глифы на светлом листе. Направленные ASCII-знаки это переживают, если шрифт моноширинный.

### Отказы и пределы качества

Порог либо съедает слабые края, либо заливает шум. JPEG и мелкий текст дают ложные края. На сетке 20 символов направление уже грубое. Фото с мягким светом почти не выигрывает: края редкие, остальное снова тон.

Набор `-/|\` не рисует кривую лучше, чем позволяет шаг сетки. Это ограничение ASCII-клетки, не выбранного оператора.

### Источники

- https://manpages.debian.org/unstable/jp2a/jp2a.1.en.html
- https://raw.githubusercontent.com/Talinx/jp2a/master/src/image.c
- https://skynet.ecn.purdue.edu/~ace/vip/History_and_Definition_of_Sobel_Operator.pdf
- https://docs.opencv.org/4.14.0/d2/d2c/tutorial_sobel_derivatives.html
- https://doi.org/10.1109/tpami.1986.4767851
- https://docs.opencv.org/4.14.0/da/d22/tutorial_py_canny.html

---

## 3. Форма / Spatial Matching

### Что делает

Глиф выбирается сравнением формы, не одним средним тоном.

**AAlib.** Домашняя страница Jan Hubicka: после неудачной конвертации netpbm автор сделал конвертер, который строил таблицу приближения по bitmap шрифта.  
https://aa-project.sourceforge.net/

Документация AAlib: `aa_render` переводит image buffer в ascii-art; координаты рендера — экранные, «they can be twice smaller»; первый вызов строит lookup tables. Параметры: bright, contrast, gamma, dither (`none` / error distribution / Floyd–Steinberg), inversion.  
https://aa-project.sourceforge.net/aalib/aalib_16.html

Исходник `aalib.c` (зеркало 1480c1/aalib): `c->mulx = 2`, `c->muly = 2`, размер image buffer = ширина экрана × 2 и высота × 2.  
https://raw.githubusercontent.com/1480c1/aalib/master/src/aalib.c

`aarender.c`: на символ читаются четыре яркости 2×2. Если четыре отсчёта близки, берётся `filltable` по среднему тону. Иначе четыре старших полубайта собирают индекс в таблицу формы `c->table`. Floyd–Steinberg в AAlib раздаёт ошибку среднего тона ячейки.  
https://raw.githubusercontent.com/1480c1/aalib/master/src/aarender.c

`aamktabl.c`: таблица формы на 65536 записей; для глифа считаются яркости четырёх квадрантов и сумма; расстояние — взвешенная сумма квадратов.  
https://raw.githubusercontent.com/1480c1/aalib/master/src/aamktabl.c

AAlib — shape matching плюс полутон, с аттрибутами dim/bold терминала. Для веб-листа без ANSI-атрибутов переносится идея «растр шрифта → ближайшая форма», не весь API AAlib. Саму библиотеку как native/JNI ядро этот отчёт не предлагает: roadmap уже держит своё Java-ядро.

**korhner/asciimg.** README и страница автора: кэш растров шрифта; `BestCharacterFitStrategy.calculateError`; глиф с наименьшей ошибкой. Две стратегии: MSE и SSIM. Алфавит по умолчанию — длинная рампа Bourke.  
https://github.com/korhner/asciimg  
https://raw.githubusercontent.com/korhner/asciimg/master/README.md  
https://korhner.github.io/java/image-processing/ascii-art-generator-part-2/

`ColorSquareErrorFitStrategy` считает средний квадрат разности пикселей.  
https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/character_fit_strategy/ColorSquareErrorFitStrategy.java

`AsciiConverter.convertImage` режет кадр на плитки размера растра глифа и сравнивает каждую плитку со всеми символами кэша.  
https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/converter/AsciiConverter.java

`AsciiImgCache` рисует глиф через `Graphics2D` и `TextLayout`.  
https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/AsciiImgCache.java

Реализация SSIM у korhner упрощённая: автор пишет, что подобрал вариант под эту задачу, и ссылается на Wikipedia. Каноническая статья SSIM в этом отчёте не открывалась. Для первой версии shape matching достаточно MSE по растру IBM Plex Mono.

**SIGGRAPH 2010 — другой метод.** Xu, Zhang, Wong, «Structure-based ASCII Art», ACM TOG 29(4), 2010. Авторы пишут, что тоновые методы дают halftone и требуют высокого текстового разрешения. Их метод приближает **линии** изображения формой символов, вводит alignment-insensitive shape similarity (AISS) и ограниченную деформацию контура. Это оптимизация структуры, не выбор ближайшего тона и не MSE плитки фиксированной сетки.  
https://ttwong12.github.io/papers/asciiart/asciiart.html

Roadmap уже ставит SIGGRAPH 2010 отдельным поздним пунктом. В picker пяти названных алгоритмов его нет.

### Вход, выход, сетка, набор

- Вход: плитка пикселей на символ, не один тон. Размер плитки = размер растра глифа, либо 2×2 как у AAlib.
- Выход: символ из алфавита.
- Символьная сетка та же; resample идёт в `width * tileW` на `height * tileH`, либо в `2*width` на `2*height`.
- Набор: алфавит, который умеет растеризовать серверный шрифт. Рампа short/long здесь — список кандидатов.

### Что уже есть

Формы нет. Есть TwelveMonkeys resample и знание `CELL_ASPECT`. Сервер сейчас не растеризует IBM Plex Mono.

### Java

Чистый Java2D достаточен: `BufferedImage`, `Font`, `Graphics2D`. Нужен файл шрифта на сервере, тот же IBM Plex Mono, что на странице. Иначе MSE сравнивает плитку с чужим глифом.

Кэш растров строится один раз на процесс. На сетке 400×400 и алфавите 70 стоимость — 400×400×70 сравнений плиток. Это тяжелее brightness mapping, но без native-кода.

Каждый новый тип — свой файл: кэш глифов, стратегия ошибки, конвертер режима. Лимит 500 строк.

Не подключать asciimg как зависимость: README отсылает к блогу, последний разбор сообщества в архиве уже отметил слабое сопровождение. Код полезен как образец MSE.

### Рампа и фон

`short` и `long` задают, среди каких глифов искать. Индекс тона больше не считается.

Фон меняет, что считать «чернилами». asciimg рисует чёрный глиф на белом. Для `dark` листа страница рисует светлые глифы на чёрном. Растр для MSE должен совпасть с тем, что увидит пользователь: либо инвертировать плитку и глиф вместе, либо сравнивать покрытие. Иначе `light` и `dark` дадут разный подбор формы при одном исходнике.

### Отказы и пределы качества

Качество привязано к шрифту сервера и к тому, что браузер рисует тем же шрифтом. Fallback `monospace` ломает и ширину, и форму.

MSE любит средний тон и может выбрать букву, которая совпала яркостью и промахнулась контуром. SSIM korhner — эвристика автора.

Мелкий кегль и антиалиасинг Java2D не равны растеризации браузера. Полного совпадения ждать не стоит.

Плоский кадр почти не выигрывает у brightness mapping: форма внутри клетки пустая.

### Источники

- https://aa-project.sourceforge.net/
- https://aa-project.sourceforge.net/aalib/
- https://aa-project.sourceforge.net/aalib/aalib_16.html
- https://raw.githubusercontent.com/1480c1/aalib/master/src/aalib.c
- https://raw.githubusercontent.com/1480c1/aalib/master/src/aarender.c
- https://raw.githubusercontent.com/1480c1/aalib/master/src/aamktabl.c
- https://github.com/korhner/asciimg
- https://raw.githubusercontent.com/korhner/asciimg/master/README.md
- https://korhner.github.io/java/image-processing/ascii-art-generator-part-2/
- https://ttwong12.github.io/papers/asciiart/asciiart.html

---

## 4. Dithering: Floyd–Steinberg и Atkinson

Оба алгоритма — error diffusion: ошибка квантования уходит ещё не обработанным соседям. На ASCII их вешают на индекс рампы, не на палитру `IndexColorModel`. Поэтому `DiffusionDither` TwelveMonkeys по-прежнему не подходит: это уже записано в плане Floyd–Steinberg.

### Floyd–Steinberg

Шаги:

1. Идти по сетке сверху вниз, слева направо.
2. Квантовать текущий тон к уровню рампы.
3. Ошибка = тон − уровень.
4. Отдать ошибку соседям с весами 7/16, 3/16, 5/16, 1/16.
5. Соседа за краем пропустить.

Библиографическая карточка: Robert W. Floyd, Louis Steinberg, «An Adaptive Algorithm for Spatial Greyscale», Proceedings of the Society for Information Display, vol. 17, no. 2, pp. 75–77, 1976.  
https://isgwww.cs.uni-magdeburg.de/~stefans/npr/entry-Floyd-1976-AAS.html

Текст статьи 1976 года в открытом виде в этом заходе снова не скачивался. План `docs/plans/2026-12-22-task-5-floyd-steinberg.md` уже фиксирует: журнальная версия 1976, веса 7/16, 3/16, 5/16, 1/16, источник весов в репозитории — Ulichney и вторичные разборы, не самостоятельно прочитанная страница SID.

Текущий `FloydSteinberg.indices` совпадает с этой схемой: буфер `double`, прямой проход, без серпантина, уровень `index * 255.0 / (rampLength - 1)`.

Wikipedia Floyd–Steinberg — вторичный текст; она повторяет те же веса и цитирует фразу статьи про шахматку плотности 0.5.  
https://en.wikipedia.org/wiki/Floyd%E2%80%93Steinberg_dithering

### Atkinson

Оригинальной статьи Atkinson найти не удалось. Страница Tinrocket / John Balestrieri, 8 января 2003: автор пишет, что Bill Atkinson сообщил ему детали алгоритма. На странице три пункта: начать со стандартного dither; раздать только 3/4 ошибки; дальше «propagate the error to the neighbors as follows». Схема соседей на открытой странице — изображение, текстовой матрицы весов в выгрузке нет.  
https://2002-2010.tinrocket.com/projects/programming/graphics/00158/index.html

Лучший открытый технический источник с явными весами, найденный в этом заходе: учебный разбор Wolfram Community, 2018. Матрица:

```
{{0, 0, 1, 1},
 {1, 1, 1, 0},
 {0, 1, 0, 0}} / 8
```

Текущая клетка — первая единица во второй строке (`diffusionPosition = {1, 2}`). Шесть соседей получают по 1/8. Сумма долей 6/8. В ссылках той же страницы: «Bill Atkinson, private correspondence with John Balestrieri, January 2003 (unpublished)».  
https://community.wolfram.com/t/wsc18-analysing-image-dithering/12839

Wikipedia Atkinson показывает ту же карту `1/8` и пишет, что наружу уходит только 3/4 ошибки. Статья ссылается на книгу Kopec 2025 и блоги. Это вторичный источник. Утверждение Wikipedia, что алгоритм «used in the original Macintosh», в этом отчёте не проверялось по документам Apple.  
https://en.wikipedia.org/wiki/Atkinson_dithering

Страница Tanner Helland с исходниками dither 22 декабря 2026 ответила 403.  
https://tannerhelland.com/2012/12/28/dithering-eleven-algorithms-source-code.html

Итог по Atkinson: публикация автора **не найдена, веса 1/8 по шести соседям — unverified относительно первоисточника Atkinson**. Для реализации брать матрицу из Wolfram/Wikipedia и явно пометить происхождение как вторичное, пока не появится текст самого Atkinson или разбор исходника HyperScan.

Шаги Atkinson на сетке тона:

1. Квантовать текущую ячейку.
2. Ошибка = тон − уровень.
3. Прибавить `error/8` к `(x+1,y)`, `(x+2,y)`, `(x-1,y+1)`, `(x,y+1)`, `(x+1,y+1)`, `(x,y+2)`.
4. Четверть ошибки отбросить.
5. Край: отсутствующего соседа пропустить; отброшенная доля края отдельно не компенсируется.

Ядро смотрит на два столбца вправо и на две строки вниз. Буферу нужны три строки, не две.

### Вход, выход, сетка, набор

- Вход: сетка тона того же размера, что символы.
- Выход: индексы рампы.
- Размер сетки не меняется.
- Dither имеет смысл, когда ступеней мало. Короткая рампа: шаг `255/9 ≈ 28.3`. Длинная: шаг `255/69 ≈ 3.7`. Текущий продукт поэтому dither'ит только `short`.

Braille — отдельный случай: точка только on/off, ступеней две. README TheZoraiz прямо советует dither для braille, потому что иначе полутона пропадают.  
https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/README.md

### Что уже есть

Floyd–Steinberg на `ramp=short`. Atkinson нет. Отдельного поля `dither` нет.

### Java

Оба ядра — циклы по `double[][]`, без native-кода. Atkinson можно поставить рядом с `FloydSteinberg` отдельным классом. Накопление ошибки держать в `double`, как уже сделано для Floyd–Steinberg.

Серпантин в текущем Floyd–Steinberg запрещён планом. Для Atkinson тот же прямой проход проще сравнивать.

### Рампа и фон

Если picker разводит алгоритм и рампу, появляются комбинации, которых сейчас нет:

- brightness + `short` без dither;
- Floyd–Steinberg + `long`;
- Atkinson + `short` или `long`.

Имеет смысл оставить правило продукта: dither по умолчанию на короткой рампе; на длинной — ближайший глиф. Иначе picker обещает больше режимов, чем нужно первой версии.

Инверсия фона делается до диффузии, как сейчас: ошибка считается уже в пространстве тона листа.

На `light` средняя серая клетка меняет ближайший индекс. Золотые тесты короткой рампы это уже учитывают.

### Отказы и пределы качества

Floyd–Steinberg сохраняет среднюю яркость и даёт направленный след растра.

Atkinson отбрасывает четверть ошибки: светлые поля выбеливаются, тёмные заливаются, локальный контраст выше. Wikipedia и Wolfram описывают этот эффект; первоисточник Atkinson недоступен.

На длинной рампе dither почти не виден и добавляет шум.

На последней колонке и нижних строках часть ошибки пропадает. Это общее свойство причинного ядра.

### Источники

- https://isgwww.cs.uni-magdeburg.de/~stefans/npr/entry-Floyd-1976-AAS.html
- план репозитория `docs/plans/2026-12-22-task-5-floyd-steinberg.md`
- https://en.wikipedia.org/wiki/Floyd%E2%80%93Steinberg_dithering (вторичный)
- https://2002-2010.tinrocket.com/projects/programming/graphics/00158/index.html
- https://community.wolfram.com/t/wsc18-analysing-image-dithering/12839 (веса Atkinson; вторичный)
- https://en.wikipedia.org/wiki/Atkinson_dithering (вторичный)
- https://www.unicode.org/charts/PDF/U2800.pdf (для связи с двоичной точкой Braille)

---

## 5. Unicode Braille Patterns

### Что делает

Каждый символ блока — готовая маска точек. Конвертер:

1. Строит сетку отсчётов плотнее символьной.
2. Переводит отсчёт в тон.
3. Решает, поднята ли точка.
4. Складывает биты в код `U+2800 + mask`.
5. Печатает символ на клетку 2×4.

Это режим двоичной мозаики. Рампа Bourke в нём не участвует.

### Unicode: диапазон, сетка 2×4, нумерация

Кодовая таблица Unicode 18.0: блок Braille Patterns, диапазон `2800–28FF`.  
https://www.unicode.org/charts/PDF/U2800.pdf  
Список имён: https://www.unicode.org/Public/18.0.0/charts/nameslist/2800/

Стандарт Unicode 18.0, глава 21, §21.1, открыт 22 декабря 2026:

- шесть или восемь точек, два вертикальных ряда по три или четыре;
- Unicode кодирует все 256 восьмиточечных шаблонов, включая 64 шеститочечных;
- имена строятся по номерам точек:

```
1  4
2  5
3  6
7  8
```

- пустой шаблон — `BRAILLE PATTERN BLANK` (U+2800);
- порядок блока совпадает с ISO/TR 11548-1; каждой точке дан восьмеричный вес `1, 2, 4, 10, 20, 40, 100, 200`;
- U+2800 в многих шрифтах выглядит как пустая клетка фиксированной ширины и при этом не является пробелом.

https://unicode.org/versions/Unicode18.0.0/core-spec/chapter-21/

Глава 21 задаёт восьмеричные веса ISO, не фразу «bit 0 = dot 1». Двоичная раскладка читается с таблицы имён:

| Точка | Клетка | Имя | Код | Маска |
| --- | --- | --- | --- | --- |
| 1 | верх слева | DOTS-1 | U+2801 | 0x01 |
| 2 | второй ряд слева | DOTS-2 | U+2802 | 0x02 |
| 3 | третий ряд слева | DOTS-3 | U+2804 | 0x04 |
| 4 | верх справа | DOTS-4 | U+2808 | 0x08 |
| 5 | второй ряд справа | DOTS-5 | U+2810 | 0x10 |
| 6 | третий ряд справа | DOTS-6 | U+2820 | 0x20 |
| 7 | низ слева | DOTS-7 | U+2840 | 0x40 |
| 8 | низ справа | DOTS-8 | U+2880 | 0x80 |

U+2800 + сумма масок = нужный шаблон. Пример стандарта DOTS-1247 = U+284B совпадает с `0x01+0x02+0x08+0x40`.

### Нужна ли более плотная сетка

Да. Одна клетка Braille — две колонки и четыре ряда точек. Чтобы каждая точка получила свой отсчёт, resample должен дать `2 * width` по горизонтали и `4 * height` по вертикали.

TheZoraiz/ascii-image-converter в `image_manipulation/ascii_conversions.go` делает именно это: цикл `i += 4`, `j += 2`, таблица

```
{0x1, 0x8},
{0x2, 0x10},
{0x4, 0x20},
{0x40, 0x80}
```

порог `BrailleThreshold`, база `0x2800`. README предупреждает: вид зависит от шрифта терминала; `--dither` помогает, потому что точка только on/off.  
https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/image_manipulation/ascii_conversions.go  
https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/README.md

Если оставить текущий resample «один пиксель на символ», восемь точек одной клетки получат один и тот же тон. Режим выродится в грубый полутон из нескольких шаблонов.

`CELL_ASPECT` по-прежнему относится к символьной клетке IBM Plex Mono. Меняется плотность выборки внутри клетки, не формула высоты в символах. Для Braille имеет смысл отдельно проверить, что шрифт показа Braille сохраняет ту же ширину клетки; иначе картинка поедет. Измерение метрик запасного шрифта в этом отчёте не делалось.

### Вход, выход, сетка, набор

- Вход: тон сетки `2W × 4H`.
- Выход: `W × H` символов U+2800…U+28FF. В JSON каждый символ — одна UTF-16 code unit в BMP.
- `width`/`height` ответа остаются символьными.
- Рампа не используется. Порог точки — новый параметр, либо константа продукта.

При `width=400` и портрете сетка символов может быть 400×400. Сетка точек тогда 800×1600. Лимит `MAX_ASCII_HEIGHT = 400` относится к символам; лимит исходного растра 8192 / 16 777 216 пикселей к этой промежуточной сетке не применяется автоматически. Размер промежуточного буфера нужно считать явно.

### Что уже есть

Braille нет. Есть Lanczos, luma, инверсия тона. Этого хватает как основы, плюс другой размер resample и упаковка битов.

### Java

`char` или `int` code point, без native-кода. Порог: точка поднята, если тон выше порога. TheZoraiz использует порог 0…255 и отдельный флаг negative.

Для полутона TheZoraiz советует dither. На сетке точек можно прогнать Floyd–Steinberg или Atkinson до порога 128. Это уже комбинация двух режимов; picker должен решить, входит ли dither в Braille по умолчанию.

### Рампа и фон

Поле `ramp` для Braille лучше игнорировать или отвергать, чтобы клиент не думал, что 10/70 знаков участвуют.

Фон:

- `dark`: высокий тон поднимает точку, как светлая точка на тёмном листе;
- `light`: после `255 − luma` точка поднимается на тёмных местах исходника, чтобы рисунок читался тёмными точками на светлом листе.

Порог после инверсии должен остаться в том же пространстве тона, что и решение «точка on».

U+2800 нельзя заменять обычным пробелом: Unicode прямо пишет, что BLANK не ведёт себя как space. Для TXT и `<pre>` оставлять U+2800, иначе колонки съедут в среде, где пустой Braille и пробел разной ширины.

### Шрифт страницы

Лист сейчас: `"IBM Plex Mono", monospace`.

Первичный changelog IBM Plex Mono 2.5.0 (11 июня 2026) перечисляет новые блоки и не называет Braille.  
https://github.com/IBM/plex/releases

Каталоги глифов Everything Fonts и Glyph Sleuth для IBM Plex Mono перечисляют блоки до Block Elements и не содержат Braille Patterns. Это вторичные инвентари. Файл шрифта из репозитория IBM в этом заходе скачать не удалось (404 по двум путям `raw.githubusercontent.com`). Локальный `node_modules` Fontsource в рабочей копии фронтенда не найден. Покрытие именно того файла, который отдаёт страница, **не проверено разбором cmap**.  
https://everythingfonts.com/font/ibm-plex-mono/glyphs  
https://beniza.github.io/glyph-sleuth/font/ibm-plex-mono/

Если глифа нет, браузер берёт fallback другой ширины и ломает сетку. Для режима Braille странице нужен моноширинный шрифт с блоком U+2800…U+28FF или явный `@font-face` fallback с этой же шириной клетки. TheZoraiz предупреждает о том же для терминала.

### Отказы и пределы качества

Без dither фото в Braille становится почти бинарным.

Порог 128 режет тёмные кадры в пустые клетки и светлые — в U+28FF.

Восьмиточечная клетка выше, чем шире; при неверной ширине fallback-шрифта ряды точек перестают стыковаться.

Скринридер может попытаться прочитать Braille как текст. Для листа ASCII это отдельный вопрос доступности; в этом отчёте он не разбирался.

### Источники

- https://www.unicode.org/charts/PDF/U2800.pdf
- https://www.unicode.org/Public/18.0.0/charts/nameslist/2800/
- https://unicode.org/versions/Unicode18.0.0/core-spec/chapter-21/
- https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/image_manipulation/ascii_conversions.go
- https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/README.md
- https://github.com/IBM/plex/releases

---

## Что это значит для Strategy и picker

Пользователь хочет все пять режимов на странице и Strategy на бэкенде. Текущий API знает только `ramp=short|long`. Эти два поля лучше развести.

### Поля

Имеет смысл новое поле алгоритма, например `mode` или `algorithm`, со значениями вроде:

- `brightness`
- `edges`
- `shape`
- `dither` (внутри — Floyd–Steinberg или Atkinson, если оба входят в первую поставку)
- `braille`

`ramp` остаётся для режимов, где есть рампа: brightness, edges (заливка), shape (алфавит), dither.

`background` остаётся для всех режимов.

Отсутствие нового поля должно сохранить сегодняшний ответ: короткая рампа + Floyd–Steinberg. Иначе текущие клиенты и тесты белого квадрата сменят поведение.

Неизвестное значение — 400 Problem Details, как сейчас для `ramp`.

### Кто что делает в Strategy

Общий каркас остаётся в `AsciiConverter`: decode, лимиты, Orientation, высота по `CELL_ASPECT`, альфа на фон.

Стратегия получает уже прочитанный кадр и возвращает символьную сетку. Различия стратегий:

| Стратегия | Resample | Тон | Выбор глифа |
| --- | --- | --- | --- |
| brightness | `W × H` | BT.601 + фон | индекс рампы |
| edges | `W × H` | BT.601 | градиент, иначе рампа |
| shape | `W*tileW × H*tileH` или `2W × 2H` | плитка | MSE к растру Plex |
| dither | `W × H` | BT.601 + фон | FS или Atkinson по рампе |
| braille | `2W × 4H` | BT.601 + фон | 8 порогов → U+2800+mask |

Каждый режим — свой класс, каждый record — свой файл, каждый класс ≤ 500 строк. `AsciiConverter` только выбирает стратегию.

Тесты вызывают тот же `POST /api/convert`, без укороченных перегрузок.

### Страница

Сейчас picker рампы — два radio. Новый picker алгоритма — отдельная группа. Подпись рампы нужно прятать или делать неактивной для Braille.

Для Braille лист не может остаться на одном IBM Plex Mono, если в шрифте нет блока Braille. Это работа фронтенда, не только API.

`width` 20…400 остаётся шириной в символах. Подсказка ширины для Braille должна говорить, что детализация точек выше, чем число колонок.

### Что сознательно не входит в эти пять режимов

- Обёртка jp2a, AAlib, Chafa, asciimg процессом или JAR.
- OpenCV ради Sobel/Canny.
- SIGGRAPH 2010.
- Цвет ячейки.
- Калибровка рампы по покрытию IBM Plex Mono: полезно, но это не отдельный алгоритм из списка пользователя.

### Порядок внедрения, если работу утвердят

1. Поле алгоритма и Strategy, default = текущее поведение.
2. Brightness без dither как отдельный режим, если picker должен показывать «чистую» яркость.
3. Atkinson рядом с уже существующим Floyd–Steinberg.
4. Края на той же сетке, Sobel или ядро jp2a, без Canny.
5. Braille с resample `2W×4H` и шрифтом показа.
6. Shape matching последним из пяти: нужен серверный шрифт и кэш растров.

Этот порядок — рекомендация отчёта, не утверждённый план.

---

## Непроверенное и недоступное

- Текст статьи Floyd–Steinberg 1976 в этом заходе не скачивался. Веса взяты из уже записанного плана репозитория и вторичных источников.
- Оригинальная публикация Atkinson не найдена. Tinrocket подтверждает переписку 2003 года и долю 3/4, но схема соседей на странице — картинка без текстовых весов. Веса 1/8 взяты из Wolfram Community 2018 и Wikipedia. Помечено **unverified** относительно автора.
- Tanner Helland, dither source: HTTP 403.
- Unicode `CodeCharts.pdf`: HTTP 500. Таблица U2800.pdf и глава 21 открылись.
- PDF ITU BT.601-7 открыт; HTML-карточка рекомендации тоже открыта.
- cmap файла IBM Plex Mono, который реально отдаёт Fontsource на странице, не разбирался. Вторичные каталоги не показывают Braille. Два raw-пути шрифта IBM дали 404.
- Каноническая статья SSIM не открывалась; SSIM описан по коду и тексту korhner.
- Страница Bourke открыта; плотность глифов IBM Plex Mono не измерялась.
- Утверждение Wikipedia, что Atkinson dithering стоял в original Macintosh, по документам Apple не проверялось.

---

## Источники

**Яркость, luma, текущий продукт**

- https://paulbourke.net/dataformats/asciiart/
- https://www.itu.int/rec/R-REC-BT.601-7-201103-I/en
- https://www.itu.int/dms_pubrec/itu-r/rec/bt/R-REC-BT.601-7-201103-I!!PDF-E.pdf
- https://en.wikipedia.org/wiki/ASCII_art

**Края**

- https://manpages.debian.org/unstable/jp2a/jp2a.1.en.html
- https://github.com/Talinx/jp2a
- https://raw.githubusercontent.com/Talinx/jp2a/master/src/image.c
- https://skynet.ecn.purdue.edu/~ace/vip/History_and_Definition_of_Sobel_Operator.pdf
- https://docs.opencv.org/4.14.0/d2/d2c/tutorial_sobel_derivatives.html
- https://docs.opencv.org/4.14.0/da/d22/tutorial_py_canny.html
- https://doi.org/10.1109/tpami.1986.4767851
- https://www.cse.ust.hk/~quan/comp5421/notes/canny1986.pdf

**Форма**

- https://aa-project.sourceforge.net/
- https://aa-project.sourceforge.net/aalib/
- https://aa-project.sourceforge.net/aalib/aalib_16.html
- https://raw.githubusercontent.com/1480c1/aalib/master/src/aalib.c
- https://raw.githubusercontent.com/1480c1/aalib/master/src/aarender.c
- https://raw.githubusercontent.com/1480c1/aalib/master/src/aamktabl.c
- https://github.com/korhner/asciimg
- https://raw.githubusercontent.com/korhner/asciimg/master/README.md
- https://korhner.github.io/java/image-processing/ascii-art-generator-part-2/
- https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/AsciiImgCache.java
- https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/converter/AsciiConverter.java
- https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/character_fit_strategy/ColorSquareErrorFitStrategy.java
- https://raw.githubusercontent.com/korhner/asciimg/master/src/main/java/io/korhner/asciimg/image/character_fit_strategy/StructuralSimilarityFitStrategy.java
- https://ttwong12.github.io/papers/asciiart/asciiart.html

**Dither**

- https://isgwww.cs.uni-magdeburg.de/~stefans/npr/entry-Floyd-1976-AAS.html
- https://en.wikipedia.org/wiki/Floyd%E2%80%93Steinberg_dithering
- https://2002-2010.tinrocket.com/projects/programming/graphics/00158/index.html
- https://community.wolfram.com/t/wsc18-analysing-image-dithering/12839
- https://en.wikipedia.org/wiki/Atkinson_dithering
- https://tannerhelland.com/2012/12/28/dithering-eleven-algorithms-source-code.html (403 на 2026-12-22)

**Braille**

- https://www.unicode.org/charts/PDF/U2800.pdf
- https://www.unicode.org/Public/18.0.0/charts/nameslist/2800/
- https://unicode.org/versions/Unicode18.0.0/core-spec/chapter-21/
- https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/README.md
- https://raw.githubusercontent.com/TheZoraiz/ascii-image-converter/master/image_manipulation/ascii_conversions.go
- https://github.com/IBM/plex/releases
- https://everythingfonts.com/font/ibm-plex-mono/glyphs
- https://beniza.github.io/glyph-sleuth/font/ibm-plex-mono/
