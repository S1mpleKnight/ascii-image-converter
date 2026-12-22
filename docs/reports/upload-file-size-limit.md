# Отчёт: лимит размера загружаемого файла

Дата: 22 декабря 2026.

Задача: сверить сетевые рекомендации и типичные размеры JPEG, PNG, GIF, BMP, TIFF и WebP, затем выставить лимит загрузки, отличный от прежних 10 МБ. Лимиты растра не менялись: сторона не больше 8192, число пикселей не больше 16 777 216.

Числа ниже взяты из указанных страниц или посчитаны по опубликованным формулам формата. Если источник не даёт типичный размер в мегабайтах, это сказано прямо.

## Решение

Новый лимит: **50 МБ** на файл и **50 МБ** на весь multipart-запрос.

Spring `DataSize` считает `1MB` как 1 048 576 байт, поэтому `50MB` = 52 428 800 байт.

Почему 10 МБ меняется:

- Официальный JPEG Large/Fine у Canon EOS R5 — около 13,5 МБ. Такой файл первая версия как JPEG принимает, а лимит 10 МБ его отсекал.
- Несжатый 24-битный BMP кадра 4K (3840×2160) по формуле Microsoft занимает 24 883 254 байта, около 23,7 МиБ. Кадр проходит лимиты растра и не проходил 10 МБ.
- Несжатый 24-битный BMP на потолке 16 777 216 пикселей (4096×4096) занимает 50 331 702 байта. Это меньше 50 МБ Spring и больше 10 МБ.
- Веб-картинки в HTTP Archive крошечные, потому что их уже сжали для доставки. Конвертер принимает исходники с телефона, камеры, скриншота и скана, а не готовые ассеты страницы.
- OWASP требует задать лимит размера и принимать только файлы, которые сервис может обработать. Конкретного числа для фотографий OWASP не даёт. Потолок пикселей уже стоит отдельно: маленький файл с огромным растром лимит мегабайт не ловит.

Почему не выше 50 МБ:

- Apple ProRAW около 25 МБ при 12 МП и около 75 МБ при 48 МП. Формат DNG, в первый релиз не входит. 48 МП ещё и выше лимита 16 777 216 пикселей.
- Canon EOS R5 RAW около 45,4 МБ, EOS R8 RAW около 26,1 МБ. RAW первая версия не принимает.
- 32-битный BMP 4096×4096 занимает 67 108 918 байт и остаётся выше 50 МБ. Такой кадр редкий для этого сервиса; обычный 24-битный BMP на том же потолке проходит.
- Cloudflare Free/Pro пропускает загрузку до 100 МБ, так что 50 МБ укладывается в этот практический потолок CDN. Amazon API Gateway держит полезную нагрузку 10 МБ без увеличения; локальный Spring Boot этим квотам не связан, при будущей выкладке через API Gateway лимит пришлось бы снижать или менять вход.

`max-request-size` оставлен равным `max-file-size`, как и раньше. Источник не требует другого соотношения. У Spring по умолчанию файл 1 МБ и запрос 10 МБ; в этом API одно поле файла плюс короткие `width`, `height` и `background`, поэтому один потолок на файл и на запрос согласован.

Tomcat по умолчанию дочитывает только 2 МиБ тела после отказа. Если этого мало, клиент часто не видит 413 и получает обрыв соединения. Поэтому `server.tomcat.max-swallow-size` выставлен в 52MB: чуть выше лимита запроса, чтобы сервер успел дочитать небольшой избыток и вернуть Problem Details.

## Типичные размеры

### Сжатые фото и веб

| Источник | Что измерено | Размер |
| --- | --- | --- |
| Canon EOS Rebel T6s / EOS 760D | JPEG 24 МП, высокое качество, тестовые условия Canon | около 7,6 МБ |
| Canon EOS R8 | JPEG L Fine, около 24,0 МП | около 8,2 МБ |
| Canon EOS R5 | JPEG Large/Fine, 8192×5464, около 44,8 МП | около 13,5 МБ |
| Canon EOS R5 | RAW | около 45,4 МБ |
| Canon EOS R8 | RAW | около 26,1 МБ |
| Apple ProRAW | 12 МП / 48 МП | около 25 МБ / около 75 МБ |
| HTTP Archive, Web Almanac 2025 | медианный файл изображения на странице | 8 КБ |
| HTTP Archive, Web Almanac 2025 | 90-й процентиль файла изображения | 183 КБ desktop, 186 КБ mobile |
| HTTP Archive, Web Almanac 2025 | медианный JPG / PNG / WebP на главной | 43 / 7 / 17 КБ desktop |
| Google WebP | относительно PNG и JPEG | lossless WebP на 26% меньше PNG; lossy WebP на 25–34% меньше JPEG |

Canon пишет, что размер JPEG зависит от сюжета, ISO и Picture Style. Apple пишет, что HEIF и HEVC занимают меньше места, чем JPEG и H.264, без таблицы JPEG в мегабайтах на просмотренных страницах поддержки. Официальной таблицы типичного размера JPEG Pixel в мегабайтах не найдено.

### Скриншоты

Apple: на Mac снимок экрана SDR сохраняется как PNG. Размер файла в мегабайтах Apple не публикует.

Microsoft Support описывает Snipping Tool и не даёт типичный размер PNG. На Microsoft Q&A пользователь с монитором 4K писал, что Print Screen даёт файл больше 8 МБ. Это сообщение пользователя, не спецификация.

### Несжатые BMP и TIFF

Формула Microsoft для несжатого RGB BMP: `stride = ((((width * bitCount) + 31) & ~31) >> 3)`, размер пикселей `height * stride`. Файл BMP добавляет 14-байтный `BITMAPFILEHEADER` и обычно 40-байтный `BITMAPINFOHEADER`.

TIFF 6.0 для несжатого RGB: 8 бит на канал, 3 канала, сжатие 1. Данные пикселей: `width × height × 3` плюс заголовок и IFD.

Посчитано по этим правилам, заголовок BMP 54 байта:

| Кадр | Пиксели | 24-битный BMP | Проходит 10 МБ | Проходит 50 МБ | Проходит лимит растра |
| --- | --- | --- | --- | --- | --- |
| Full HD 1920×1080 | 2 073 600 | 6 220 854 байт | да | да | да |
| 4K 3840×2160 | 8 294 400 | 24 883 254 байт | нет | да | да |
| 4096×4096 | 16 777 216 | 50 331 702 байт | нет | да | да |
| 4096×4096, 32 бит | 16 777 216 | 67 108 918 байт | нет | нет | да |

GIF89a хранит палитру до 256 цветов, поэтому полный кадр обычно меньше несжатого BMP того же размера. Отдельной официальной «типичной» величины GIF в мегабайтах нет.

PNG — lossless. Размер сильно зависит от содержимого: плоский скриншот сжимается сильнее фотографии. Официального единого типичного размера PNG нет.

## Сетевые рекомендации и потолки

| Источник | Что сказано |
| --- | --- |
| OWASP File Upload Cheat Sheet | Задать лимит размера файла. Число выбирают по задаче сервиса. |
| OWASP ASVS 5.0 V5.2.1 | Принимать только файлы такого размера, который приложение может обработать без отказа в обслуживании. |
| OWASP ASVS 5.0 V5.1.1 | В документации указать допустимые типы и максимальный размер. |
| OWASP ASVS 5.0 V5.2.6 | Отклонять изображения с числом пикселей выше лимита. |
| OWASP PHP Configuration Cheat Sheet | Пример `upload_max_filesize = 2M` для PHP. Для фотографий первого релиза этого мало: JPEG Canon 24 МП уже около 7,6–8,2 МБ. |
| Spring Boot | По умолчанию файл 1 МБ, multipart-запрос 10 МБ. |
| Spring DataSize | `1MB` = 1 048 576 байт. |
| nginx | `client_max_body_size` по умолчанию `1m`. |
| Tomcat 11 | `maxSwallowSize` по умолчанию 2 097 152 байт. Это объём тела, который контейнер дочитывает после отказа, не лимит приложения. Если лимит загрузки выше 2 МиБ, swallow size нужно поднять, иначе клиент может не увидеть 413. |
| Spring Boot Tomcat | `server.tomcat.max-swallow-size` по умолчанию `2MB`. |
| Cloudflare | Загрузка на проксируемый домен: Free/Pro 100 МБ, Business 200 МБ. |
| Amazon API Gateway | Полезная нагрузка REST/HTTP API: 10 МБ, увеличить нельзя. |

Дефолты Spring 1 МБ и nginx 1 МБ меньше обычного JPEG с камеры. Их нельзя оставлять как лимит этого конвертера. Квота API Gateway 10 МБ совпадает с прежним значением проекта, но это потолок чужого шлюза, не размер входных файлов сервиса.

## Что осталось как было

- Форматы первого релиза: JPEG, PNG, GIF, BMP, TIFF, WebP.
- HEIC, AVIF, SVG по-прежнему отклоняются.
- Лимиты растра: 8192 по стороне, 16 777 216 пикселей.
- Ответ на слишком большой файл: 413 и `file-too-large`.

## Источники

Проверено 22 декабря 2026.

- OWASP File Upload Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html
- OWASP ASVS 5.0 V5 File Handling: https://asvs.dev/v5.0.0/V5-File-Handling/
- OWASP PHP Configuration Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/PHP_Configuration_Cheat_Sheet.html
- Spring Boot multipart: https://docs.spring.io/spring-boot/how-to/spring-mvc.html
- Spring Boot properties: https://docs.spring.io/spring-boot/appendix/application-properties/index.html
- Spring DataSize: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/util/unit/DataSize.html
- Spring Boot Tomcat `max-swallow-size`: https://docs.spring.io/spring-boot/appendix/application-properties/index.html
- Tomcat 11 HTTP Connector: https://tomcat.apache.org/tomcat-11.0-doc/config/http.html
- nginx `client_max_body_size`: http://nginx.org/en/docs/http/ngx_http_core_module.html#client_max_body_size
- Cloudflare 413 / upload size: https://developers.cloudflare.com/support/troubleshooting/http-status-codes/4xx-client-error/error-413/
- Amazon API Gateway REST quotas: https://docs.aws.amazon.com/apigateway/latest/developerguide/api-gateway-execution-service-limits-table.html
- Canon EOS R8 specifications: https://cam.start.canon/en/C013/manual/html/UG-10_Reference_0100.html
- Canon EOS R5 specifications: https://cam.start.canon/en/C003/manual/html/UG-09_Reference_0100.html
- Canon EOS Rebel T6s / 760D file sizes: https://asia.canon/en/support/8202516100
- Apple ProRAW: https://support.apple.com/en-us/119916
- Apple HEIF/HEVC: https://support.apple.com/en-us/116944
- Apple screenshots on Mac: https://support.apple.com/en-us/102646
- Microsoft Snipping Tool: https://support.microsoft.com/en-us/windows/apps/use-snipping-tool-to-capture-screenshots
- Microsoft Q&A, 4K Print Screen over 8 MB: https://learn.microsoft.com/en-us/answers/questions/2791962/how-to-make-file-size-smaller-for-print-screen-on
- Microsoft BITMAPINFOHEADER stride: https://learn.microsoft.com/en-us/windows/win32/api/wingdi/ns-wingdi-bitmapinfoheader
- Microsoft BITMAPFILEHEADER: https://learn.microsoft.com/en-us/windows/win32/api/wingdi/ns-wingdi-bitmapfileheader
- TIFF 6.0: https://download.osgeo.org/libtiff/doc/TIFF6.pdf
- WebP, Google for Developers: https://developers.google.com/speed/webp
- HTTP Archive Web Almanac 2025, Page Weight: https://almanac.httparchive.org/en/2025/page-weight
- GIF89a: https://www.w3.org/Graphics/GIF/spec-gif89a.txt
- PNG: https://www.w3.org/TR/png/
