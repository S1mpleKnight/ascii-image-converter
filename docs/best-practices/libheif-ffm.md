# libheif-ffm 1.23.1-0.1.0

Дата проверки: 22 декабря 2026.

Стек этого репозитория: `io.github.ghosthack:libheif-ffm` и classifier jars `libheif-ffm-natives` для `windows-x64`, `linux-x64` и `macos-arm64`. Чтение HEIC идёт через встроенный libde265, чтение AVIF — через dav1d.

## Подключение

README библиотеки: основной артефакт даёт FFM-привязки, natives кладут на classpath отдельным classifier. На class path нужен `--enable-native-access=ALL-UNNAMED`. На module path — `--enable-native-access=libheif.ffm`.

Библиотека сама достаёт native из classifier jar в `~/.cache/libheif-ffm/`. Каталог можно заменить через `LIBHEIF_FFM_LIBDIR` или `-Dlibheifffm.libdir`.

В этом сервисе reader регистрируется через `META-INF/services/javax.imageio.spi.ImageReaderSpi`. Дальше работает тот же `ImageReader`, что и для остальных форматов: размеры до полной загрузки растра, `dispose()` в `finally`.

## Ограничения natives

README: bundled native собран без encoder и без динамических codec plugins. Запись HEIC/AVIF этой сборкой недоступна.

Опубликованы только `windows-x64`, `linux-x64` и `macos-arm64`. Для `macos-x64` classifier нет.

Процессу нужен домашний каталог с правом записи, иначе извлечение native в `~/.cache/libheif-ffm/` не удастся.

## Лицензии

- Java-привязки: MIT.
- libheif 1.23.1 и libde265 1.1.1: LGPL v3 or later. Пользователь может подменить native через `LIBHEIF_FFM_LIBDIR`.
- dav1d 1.5.4: BSD-2-Clause.

Тексты лицензий лежат внутри classifier jar.

HEVC/HEIC: Access Advance пишет, что лицензия обычно нужна, если продукт продаётся с возможностью кодировать или декодировать HEVC, включая cloud-based services. AV1/AVIF закрывает Alliance for Open Media Patent License 1.0 на условиях royalty-free.

## Источники

- libheif-ffm README: https://github.com/ghosthack/libheif-ffm
- THIRD-PARTY: https://raw.githubusercontent.com/ghosthack/libheif-ffm/main/THIRD-PARTY.md
- libheif: https://github.com/strukturag/libheif
- Access Advance, What Do We License?: https://accessadvance.com/topic-what-do-we-license/
- AOMedia Patent License 1.0: https://aomedia.org/license/patent-license/
- JEP 472, restricted native access: https://openjdk.org/jeps/472
