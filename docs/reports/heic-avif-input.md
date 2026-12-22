# Отчёт: вход HEIC и AVIF

Дата: 22 декабря 2026. Работа шла в изолированной копии `H:\IdeaProjects\_wt\p4-heic-avif\`. Живые репозитории не менялись. Коммит не делался.

## Выбор библиотеки

JDK ImageIO и TwelveMonkeys 3.15.3 HEIC/AVIF не читают. NightMonkeys `imageio-heif` 1.1.0 умеет читать и писать через системный libheif 1.16+, требует JDK 22+ и `--enable-native-access=ALL-UNNAMED`. На этой машине Windows нет `libheif`, `heif-convert`, FFmpeg и ImageMagick. Ставить системный libheif ради NightMonkeys не стали.

Выбран `io.github.ghosthack:libheif-ffm` 1.23.1-0.1.0 с bundled natives:

- Java bindings: MIT, JDK 22+
- libheif 1.23.1 + static libde265 1.1.1: LGPL v3+
- dav1d 1.5.4: BSD-2-Clause
- classifiers: `windows-x64`, `linux-x64`, `macos-arm64`

На JDK 25 Windows x64 bundled native загрузился. Smoke decode 32×32 HEIC (`image/heic`) и 32×32 AVIF (`image/avif`) прошёл и с `--enable-native-access=ALL-UNNAMED`, и пока без флага — только с предупреждением JEP 472. В сервисе флаг включён.

## Лицензии кодеков

Access Advance: лицензия HEVC обычно нужна, если продукт продаётся с HEVC decode/encode, включая cloud-based services. Для локального личного сервиса это всё равно отдельный юридический слой, его нельзя закрыть одной библиотекой.

AV1/AVIF: Alliance for Open Media Patent License 1.0 даёт royalty-free patent grant на Implementation при соблюдении условий лицензии.

LGPL natives можно заменить через `LIBHEIF_FFM_LIBDIR`. Тексты COPYING лежат в classifier jar.

## Что сделано

Вход HEIC и AVIF идёт в существующий `POST /api/convert`. Сигнатура `ftyp` больше не даёт 415. Reader ImageIO читает primary image, лимиты стороны и пикселей остаются прежними. Страница принимает `image/heic`, `image/heif`, `image/avif` и расширения `.heic`, `.heif`, `.hif`, `.avif`.

Если native не загрузился, API отвечает 415 `heic-avif-decoder`. Битый HEIC/AVIF остаётся 422 `unreadable-image`.

## Выгрузка

Roadmap кладёт HEIC/AVIF в выгрузку вместе с чтением. Полный шаг выгрузки изображения здесь не делался. Даже для будущего шага bundled libheif-ffm собран без encoder. NightMonkeys write требует системный libheif с HEVC/AV1 encoder. На этой машине рабочего encoder нет. Выгрузка в HEIC/AVIF не реализована.

## Проверка на этой машине

- ОС: Windows 11 amd64
- JDK по умолчанию в PATH: 11; Gradle toolchain: OpenJDK 25.0.2
- Системный libheif: нет
- Bundled `windows-x64` native: загрузился
- Docker в этой задаче не использовался

## Источники

- https://github.com/ghosthack/libheif-ffm
- https://github.com/gotson/NightMonkeys
- https://github.com/strukturag/libheif
- https://accessadvance.com/topic-what-do-we-license/
- https://aomedia.org/license/patent-license/
- https://openjdk.org/jeps/472
