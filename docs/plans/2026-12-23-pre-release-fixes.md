# Исправления перед релизом: план реализации

> **For agentic workers:** выполнять задачи строго по порядку 1→10. Шаги с `- [ ]`. Код приложения в этом документе заранее не пишется. Коммит только если пользователь отдельно попросил. Снятие видео делает отдельный исполнитель: этот план Java и TypeScript видео не трогает.

**Goal:** Закрыть находки предрелизной проверки для продукта, который остаётся только с фото и картинкой: честные ошибки высоты, ограниченное хранилище задач, защита SVG, превью листа, тесты поля `algorithm`, размер классов, живые документы и две явные задачи поставки.

**Architecture:** Синхронный `POST /api/convert`, задачи `POST /api/convert/jobs` и выгрузка `POST /api/export` остаются. Пропорциональная высота по-прежнему считается после чтения кадра; задача отдаёт ту же Problem Details, что синхронный путь. Хранилище задач держит байты загрузки только пока задача в очереди или в работе. Страница красит лист фоном завершённой конвертации. TLS в этом плане не внедряется: задача 9 фиксирует работу, которую ещё нужно сделать на хосте.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JUnit; страница React 19, Vite 8, i18next; production-образ nginx.

**Источник:** предрелизная проверка безопасности и ponytail 23 декабря 2026. Решение пользователя после списка: видео снимается целиком, остаётся только изображение.

## Global Constraints

- Версии бэкенда и страницы остаются `1.0.1`. Этот план номер версии не поднимает и тег `1.0.2` не ставит.
- Java-класс не больше 500 строк, считая пустые строки и комментарии. Каждый `record` — отдельный top-level тип.
- Тесты вызывают тот же API, что рабочий код. Перегрузки в production только ради тестов не добавлять.
- Не коммитить и не пушить, пока пользователь не попросит.
- Не менять лимиты 50 МБ, 8192, 16 777 216, ширину 20…400, `MAX_ASCII_HEIGHT = 400`.
- Luma остаётся BT.601: `0.299 R + 0.587 G + 0.114 B`.
- Без поля `algorithm` API использует яркость. Страница всегда шлёт `algorithm`.
- `ConvertApiTest.java` сейчас 714 строк: новые проверки высоты задачи — в `ConvertJobApiTest`, не в этом классе.
- Перед правкой Java, Web MVC, Problem Details, Batik и тестов открыть файл в `docs/best-practices/` бэкенда. Перед правкой страницы открыть практики фронта: React, TypeScript, i18next, Docker, Vite.
- Один будущий коммит — не больше 300 строк кода.
- Исторические файлы в `docs/plans/` за 22 декабря 2026 не переписывать.
- Видео в этом плане не возвращать: лимит 900 кадров и отмена видео-запроса не восстанавливаются.

Рабочий каталог бэкенда: `H:\IdeaProjects\ascii-image-converter`.

Рабочий каталог страницы: `H:\IdeaProjects\ascii-converter-front`.

Проверка бэкенда после каждой серверной задачи:

```
.\gradlew.bat test
```

Ожидание: `BUILD SUCCESSFUL`.

Проверка страницы после задач 4, 5, 6 и 8:

```
npm test
npm run lint
npm run build
```

Ожидание: без ошибок.

Перед задачей 1 убедиться, что снятие видео уже в дереве: нет `POST /api/convert-video`, страница шлёт только картинку. Если видео-код ещё на месте, этот план его не правит и ждёт того исполнителя.

---

## Закрыто снятием видео

Эти находки описывали видео-путь. После снятия видео они не становятся задачами этого плана.

| Находка | Почему закрыта |
| --- | --- |
| High: у видео больше нет потолка кадров; 30 секунд могут дать тысячи PNG | Видео снимается целиком. Потолок 900 кадров не возвращать. |
| Ponytail: документы ещё пишут лимит 900 кадров | Как утверждение о текущем продукте снимается в задаче 8 вместе с пометкой, что видео удалено. Сам лимит не чинить. |
| Ponytail: видео-конвертацию нельзя отменить, она держит единственный слот | Эндпоинт и слот видео уходят вместе с видео. Отмену видео не проектировать. |
| Medium: `ffmpeg`/`ffprobe` без белого списка протоколов | `ProcessFfmpegClient` и `ffprobe` существовали для видео. Задачу «белый список протоколов для видео» не заводить. |

Отдельно, без задачи про видео-протоколы: выгрузка WebP в `WebpEncoder` по-прежнему может вызвать `ffmpeg` на PNG, который сервис сам записал во временный каталог (`sheet.png` → `sheet.webp`). Вход этого вызова — файл сервера, не загрузка пользователя. Если после снятия видео бинарник `ffmpeg` останется только ради WebP, это остаточный локальный вызов, не видео-конвейер. Белый список протоколов для этого вызова этот план не открывает.

---

## Review Focus

Эти входы проверка назвала, узкие тесты «белого квадрата» их не ловят. Проверки стоят в задачах-владельцах.

1. Квадрат 8×8, `width=20`, `height=10` через `POST /api/convert/jobs`: задача должна завершиться `FAILED` с `problem.status` 400 и title `Invalid height`, как синхронный `POST /api/convert`. Сейчас `ConvertJobService.process` ловит `InvalidConvertRequestException` как `RuntimeException` и пишет `convert-failed` со статусом 500. Тест: задача 1, `jobHeightBelowProportionalFailsWithInvalidHeight`.
2. После `SUCCEEDED` или `FAILED` хранилище больше не держит байты загрузки; отказ очереди не оставляет задачу в карте; 65-я живая задача получает отказ. Тесты: задача 2.
3. SVG, где внешний `url(http://…)` стоит только в тексте `<style>`, отклоняется, локальный HTTP-сервер не получает запрос. Тест: задача 3, `styleElementExternalUrlFailsWithoutFetching`.
4. После конвертации на тёмном фоне переключение radio на светлый не перекрашивает уже показанный лист. Скачивание изображения уже берёт `converted.background`. Тест и проверка в браузере: задача 4.
5. Высота `401` при `MAX_HEIGHT = 400` гасит кнопку Convert и показывает `heightInvalid`. Сейчас `heightInvalid` входит в `canConvert`, а абзац ошибки для этого флага не рисуется. Тест: задача 5.

---

## Карта файлов

Бэкенд, изменить:

- `ConvertJobService.java` — в `process` отдельно поймать `InvalidConvertRequestException`; после успеха и ошибки отпустить байты; при отказе очереди убрать задачу из хранилища.
- `ConvertJob.java` — отпустить байты загрузки, сохранив ширину, высоту, фон и опции, пока они ещё нужны опросу.
- `ConvertJobStore.java` — потолок числа задач; удаление по id.
- `ConvertJobRequest.java` — тот же record; пустой `byte[]` допустим только после завершения задачи.
- `SvgXmlGuard.java` — проверка `url(...)` в тексте `<style>`.
- `messages.properties`, `messages_ru.properties` — код отказа при полном хранилище, если не хватит существующего `queue-full`.
- `ConvertExceptionHandler.java` — только если появится новый код отказа.
- `docs/best-practices/spring-web-mvc.md`, `batik.md`, `problem-details.md` — контракт задачи и SVG, если текст ещё описывает старое поведение.
- Живые документы задачи 8: `README.md`, `docs/roadmap.md`, `docs/reports/glossary.md`, при необходимости `docs/best-practices/docker.md`.

Бэкенд, создать или разрезать:

- Тест задачи 1: методы в `ConvertJobApiTest.java`.
- Тест задачи 2: `ConvertJobStoreTest.java` и при необходимости методы в `ConvertJobApiTest.java`.
- Тест задачи 3: метод в `ConvertSvgTest.java`.
- Задача 7: удалить `AsciiSheet.java`; убрать `ToneGrid.from`; разрезать `ConvertApiTest.java` так, чтобы каждый тестовый класс был ≤ 500 строк. Общие фикстуры кадра — пакетный тип в своём `.java`, без новых production-перегрузок.

Страница, изменить:

- `src/App.tsx` — класс листа от фона завершённой конвертации; текст `heightInvalid`, пока Convert погашен.
- `src/api/convert.test.ts` — поле `algorithm` в `FormData`.
- Создать `src/api/exportImage.test.ts` — то же для `POST /api/export`. Видео-тесты не писать: видео к этому шагу уже снято.
- `STACK.md`, `README.md`, `PRODUCT.md`, `docs/best-practices/docker.md` — задача 8, формулировки текущего продукта.
- `.dockerignore`, `Dockerfile` при необходимости комментария — задача 10.
- `nginx.conf` в задаче 9 не переводить на TLS: план фиксирует работу хоста.

Сигнатуры, на которые опираются следующие задачи:

```java
synchronized void releaseUpload() {}

void remove(String jobId) {}

static final int MAX_JOBS = 64;
```

`ConvertJob.releaseUpload` подменяет `byte[]` запроса пустым массивом и оставляет остальные поля. `ConvertJobStore.create` после снятия просроченных задач отказывает, если живых задач уже `MAX_JOBS`. Потолок 64 — вдвое больше ёмкости in-process очереди (32): готовый результат ещё можно опросить, пока принимаются новые задачи. TTL 15 минут не меняется.

Отказ полного хранилища: HTTP 503. Если отдельный код не нужен для ясности оператору, использовать существующий `queue-full`. Если нужен свой текст — `job-store-full` в обоих `messages*.properties` и обработчик рядом с `ConvertQueueFullException`.

---

### Task 1: Высота задачи отдаёт invalid-height

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/ConvertJobService.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertJobApiTest.java`

**Interfaces:**
- Consumes: `InvalidConvertRequestException.getCode()`, сообщения `invalid-height`
- Produces: `FAILED` задачи с `problem.status` 400 и тем же title/detail, что у `POST /api/convert`

Сейчас `ConvertRequestParser.requireHeightInRange` ловит только 1…400 на приёме. Высота ниже пропорциональной всплывает позже в `AsciiConverter.resolveRequestedHeight` как `InvalidConvertRequestException("invalid-height")`. Синхронный контроллер отдаёт это через `ConvertExceptionHandler`. `process` ловит только `ImageTooLargeException`, `UnreadableImageException`, `IOException` и общий `RuntimeException`.

- [ ] **Step 1: Write the failing job test**

В `ConvertJobApiTest`:

- `jobHeightBelowProportionalFailsWithInvalidHeight` — PNG 8×8 белый, `width=20`, `height=10`, `Accept-Language: en`. Submit 202. Опрос до терминального статуса. `status=FAILED`, `problem.status=400`, `problem.title=Invalid height`, `problem.detail` как у синхронного теста `heightBelowProportionalReturnsEnglishProblemDetails`.
- `jobHeightBelowProportionalFailsWithRussianInvalidHeight` — тот же кадр, `Accept-Language: ru`, title `Некорректная высота`.

Квадрат 8×8 при ширине 20 даёт пропорциональную высоту 11: это уже записано в `ConvertApiTest`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertJobApiTest`

Expected: FAIL, задача сейчас завершается `convert-failed` / 500.

- [ ] **Step 3: Map InvalidConvertRequestException in process**

В `ConvertJobService.process` перед общим `RuntimeException` поймать `InvalidConvertRequestException` и вызвать `job.fail(ex.getCode(), 400)`. Код брать из исключения: для этой находки это `invalid-height`. Другие коды того же типа, если конвейер их бросит, получают тот же 400.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`. Синхронные тесты высоты в `ConvertApiTest` без изменений.

---

### Task 2: Хранилище задач отпускает байты и держит потолок

**Files:**
- Modify: `ConvertJob.java`, `ConvertJobStore.java`, `ConvertJobService.java`
- Modify: `messages.properties`, `messages_ru.properties` и `ConvertExceptionHandler.java`, если появится код `job-store-full`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertJobStoreTest.java`
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertJobApiTest.java`

**Interfaces:**
- Consumes: `ConvertJobStore.TTL` = 15 минут, ёмкость in-process очереди 32
- Produces: `MAX_JOBS = 64`, `releaseUpload()`, `remove(jobId)`

Сейчас `ConvertJobStore.create` кладёт задачу с полным `ConvertJobRequest.bytes` и снимает её только по TTL. Успех, ошибка конвертации и отказ `queue.enqueue` оставляют байты в карте. Отклонённая постановка клиенту возвращает 503 без `jobId`, а запись живёт до 15 минут.

- [ ] **Step 1: Write the failing store tests**

`ConvertJobStoreTest` в том же пакете, без Spring, вызывает пакетные методы хранилища:

- `succeededJobDropsUploadBytes` — после `succeed` и `releaseUpload` длина `request().bytes()` равна 0; `ascii` результата на месте.
- `failedJobDropsUploadBytes` — после `fail` и `releaseUpload` длина байтов 0.
- `rejectedCreateDoesNotKeepJob` проверяется на сервисе: очередь бросает `ConvertQueueFullException`, `store.find` пуст.
- `storeRejectsJobAboveCap` — после `MAX_JOBS` живых записей следующий `create` отказывает.

`ConvertJobApiTest`:

- `successfulJobPollStillReturnsAscii` — после успеха повторный GET отдаёт тот же `ascii`. Отпускание байтов не должно ломать опрос.
- `storeFullReturnsServiceUnavailable` — если тест может заполнить хранилище без гонки с рабочим; иначе этот отказ проверяет `ConvertJobStoreTest`, а API-тест остаётся на существующем `queue-full`.

Не добавлять production-метод только чтобы тест прочитал размер карты. Пакетный доступ тестового класса того же пакета допустим: так уже устроены `ConvertJobStore` и `ConvertJob`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertJobStoreTest --tests ivan.zelezinski.ascii.ConvertJobApiTest`

Expected: FAIL, байты остаются, потолка нет, отказ очереди оставляет задачу.

- [ ] **Step 3: Release bytes, drop rejected jobs, add the cap**

После `job.succeed` и `job.fail` в `process` вызвать `releaseUpload`. При ошибке `enqueue` в `submit` вызвать `store.remove(job.id())` и пробросить исключение: клиент по-прежнему получает 503, запись в карте не остаётся.

`create`: сначала `evictExpired`, затем если `jobs.size() >= MAX_JOBS` — отказ. Новую задачу не класть.

TTL 15 минут оставить для готового ASCII и статуса. Байты загрузки после терминального статуса не нужны: повторная конвертация той же задачи не делается.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`. Kafka-профиль использует то же `ConvertJobStore`.

---

### Task 3: SVG проверяет url() в тексте style

**Files:**
- Modify: `src/main/java/ivan/zelezinski/ascii/SvgXmlGuard.java`
- Modify: `docs/best-practices/batik.md` — одна фраза, что текст `<style>` тоже проверяется
- Test: `src/test/java/ivan/zelezinski/ascii/ConvertSvgTest.java`

**Interfaces:**
- Consumes: уже существующий `containsExternalUrlFunction`
- Produces: отказ 422 `Unreadable image`, внешний запрос не уходит

Сейчас `rejectUnsafeAttributes` смотрит значения атрибутов, включая `style="…"`. Текст внутри элемента `<style>` в обход не попадает: `getElementsByTagName("*")` берёт элемент, `getTextContent` не читается.

- [ ] **Step 1: Write the failing SVG test**

`styleElementExternalUrlFailsWithoutFetching` — тот же локальный `HttpServer`, что в `externalImageReferenceFailsWithoutFetching`. SVG:

```xml
<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8">
  <style>rect { fill: url(http://127.0.0.1:PORT/pixel.png); }</style>
  <rect width="8" height="8"/>
</svg>
```

Ожидание: 422, title `Unreadable image`, счётчик попаданий 0.

Второй метод `styleElementInternalUrlStillConverts` — `<style>` с `url(#id)` и простой фигурой, статус 200. Внутренняя ссылка уже разрешена для атрибутов.

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat test --tests ivan.zelezinski.ascii.ConvertSvgTest`

Expected: FAIL, внешний `url` в `<style>` сейчас может пройти страж.

- [ ] **Step 3: Inspect style element text**

В `rejectUnsafeTree` для элемента с local name `style` прогнать `getTextContent()` через `containsJavascript` и `containsExternalUrlFunction`. CDATA внутри `<style>` входит в `getTextContent`. Атрибут `style` уже проверяется. Правило то же: внешний `url(...)` запрещён, `url(#…)` разрешён.

- [ ] **Step 4: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`. Существующие SVG-тесты зелёные.

---

### Task 4: Лист красится фоном завершённой конвертации

**Files:**
- Modify: `H:\IdeaProjects\ascii-converter-front\src\App.tsx`
- Test: проверка в браузере; при появлении чистой функции класса листа — тест рядом

**Interfaces:**
- Consumes: `converted.background`, уже сохранённый в состоянии после успеха
- Produces: класс `sheet-dark` / `sheet-light` от фона показанного листа

Сейчас `sheetClass` берёт живой `background` из radio. Скачивание изображения уже передаёт `converted.background`. После успеха смена radio перекрашивает `<pre>`, хотя глифы выбирались на другом фоне.

- [ ] **Step 1: Paint the sheet from the completed convert**

Пока `converted` задан, класс тона брать из `converted.background`. Пока листа нет, radio может красить пустое превью как сейчас. Алгоритм листа уже берётся из `converted?.algorithm ?? algorithm` — фон выровнять с этим правилом.

- [ ] **Step 2: Verify in the browser**

Открыть страницу, сконвертировать кадр на тёмном фоне, переключить radio на светлый без новой конвертации. Лист остаётся тёмным. Снова Convert — лист светлый. Скачать изображение после переключения radio без новой конвертации: файл соответствует фону показанного листа.

- [ ] **Step 3: Run front-end checks**

Run: `npm test`, `npm run lint`, `npm run build`

Expected: без ошибок.

---

### Task 5: Высота 401 показывает heightInvalid

**Files:**
- Modify: `H:\IdeaProjects\ascii-converter-front\src\App.tsx`
- Modify: при необходимости только отображение; ключ `heightInvalid` уже есть в `en.json` и `ru.json`

**Interfaces:**
- Consumes: `heightInvalid`, `t('heightInvalid')`
- Produces: видимый абзац ошибки, пока Convert погашен из-за высоты вне 1…400 или нецелого ввода

Сейчас `heightOutOfRange` истинен для `401`. `canConvert` ложен. `onConvert` выставил бы `heightInvalid`, но кнопка disabled, клика нет. Абзацы есть для `heightNeedsBlank` и `heightTooSmall`. Для `heightInvalid` абзаца нет.

- [ ] **Step 1: Show the existing invalid-height copy**

Рядом с другими ошибками высоты: если нет общего `error` и `heightInvalid`, показать `<p className="error">{t('heightInvalid')}</p>`. Тот же ключ, что уже стоит в словарях. Новую строку не выдумывать.

- [ ] **Step 2: Verify in the browser**

Выбрать изображение, ввести высоту `401`. Convert погашен, виден текст `Height must be a whole number…` / `Высота должна быть целым числом…`. Ввести допустимую высоту — текст пропадает, Convert доступен. Переключить язык и повторить.

- [ ] **Step 3: Run front-end checks**

Run: `npm test`, `npm run lint`, `npm run build`

Expected: без ошибок.

---

### Task 6: Тесты проверяют, что algorithm уходит в запросе

**Files:**
- Modify: `H:\IdeaProjects\ascii-converter-front\src\api\convert.test.ts`
- Create: `H:\IdeaProjects\ascii-converter-front\src\api\exportImage.test.ts`

**Interfaces:**
- Consumes: `convertImage`, `exportImage`, `FormData` первого `fetch`
- Produces: утверждение `algorithm=brightness` и `algorithm=braille`

`convertForm` уже кладёт `algorithm`. Текущий `convert.test.ts` вызывает `convertImage` и смотрит URL, поле формы не читает. Отдельного теста `exportImage` нет. Видео к этой задаче уже снято: `convertVideo` не покрывать.

- [ ] **Step 1: Write the failing assertions**

В `convert.test.ts` после успешной отправки задачи взять `body` первого вызова `fetch` как `FormData` и проверить `get('algorithm')`. Два случая: вызов без явного алгоритма даёт `brightness`; вызов с `'braille'` даёт `braille`.

В `exportImage.test.ts` замокать `fetch` ответом blob, вызвать `exportImage` с `'braille'` и проверить `algorithm` и `format` в `FormData`.

- [ ] **Step 2: Run tests**

Run: `npm test`

Expected: PASS, если поля уже отправляются. Если утверждение падает, чинить клиентский `FormData`, не тест.

- [ ] **Step 3: Run front-end checks**

Run: `npm test`, `npm run lint`, `npm run build`

Expected: без ошибок.

---

### Task 7: Мёртвый код снят, ConvertApiTest разрезан

**Files:**
- Delete: `src/main/java/ivan/zelezinski/ascii/AsciiSheet.java`
- Modify: `src/main/java/ivan/zelezinski/ascii/ToneGrid.java` — удалить неиспользуемый `from`; оставить `tone`, его зовут `BrightnessStrategy` и `BrailleStrategy`
- Modify: `src/test/java/ivan/zelezinski/ascii/ConvertApiTest.java`
- Create: тестовые классы разреза, каждый ≤ 500 строк
- Create: при необходимости пакетный помощник фикстур кадра в своём `.java`

**Interfaces:**
- Consumes: текущие методы `ConvertApiTest`
- Produces: классы ≤ 500 строк; `ToneGrid.tone` на месте

`AsciiSheet.fromIndices` нигде не вызывается. `ToneGrid.from` нигде не вызывается. `ConvertApiTest.java` — 714 строк.

Разумный разрез:

- `ConvertApiTest` — успешный кадр, SVG/HEIC smoke, CORS, умолчания ширины и фона.
- `ConvertHeightApiTest` — пропорциональная высота, потолок 400, высота ниже пропорции, `401`, нецелое.
- `ConvertLimitApiTest` — слишком большой растр, BMP больше 10 МБ, обрезанный файл, неподдерживаемый тип.
- `ConvertValidationApiTest` — ширина, фон, отсутствие файла, язык сообщений.

Точные границы можно сдвинуть, лишь бы каждый файл был ≤ 500 строк и ни один метод не потерялся. Фикстуры `png` / `jpeg` / `bmp` не копировать четыре раза: один пакетный тип.

- [ ] **Step 1: Confirm dead code and line counts**

Поиск `AsciiSheet` и `ToneGrid.from` по репозиторию. Посчитать строки `ConvertApiTest.java`.

- [ ] **Step 2: Remove dead members and split the test class**

Удалить `AsciiSheet.java`. Удалить только `from` в `ToneGrid`. Разнести тесты. Production-код конвертации не менять.

- [ ] **Step 3: Run module tests**

Run: `.\gradlew.bat test`

Expected: `BUILD SUCCESSFUL`. Каждый затронутый `.java` ≤ 500 строк.

---

### Task 8: Живые документы описывают текущий продукт

**Files:**
- Modify backend: `README.md`, `docs/roadmap.md`, `docs/reports/glossary.md`, `docs/best-practices/spring-web-mvc.md`
- Modify frontend: `STACK.md`, `README.md`, `PRODUCT.md`, `docs/best-practices/docker.md`
- Do not modify: `docs/plans/2026-12-22-*.md`

**Interfaces:**
- Consumes: текущий контракт без `algorithm` → яркость; видео снято
- Produces: живые тексты без лимита 900 кадров как свойства текущего продукта, без ядра дизеринга на странице, с явной пометкой что видео удалено

Править только документы, которые описывают сегодняшний продукт. Журнал `docs/journal.md` хранит прошлые записи: старые абзацы не переписывать. Отчёты исследования видео и пикера не переписывать как историю.

Что должно стать правдой в живых текстах:

- Без `algorithm` API использует яркость. Формулировка про Floyd–Steinberg как умолчание 1.0.1 в `glossary.md` относится к релизу; для текущего API после пикера записать яркость. Страница в `STACK.md` уже пишет `brightness`; убрать «ядро дизеринга» из статуса страницы.
- `STACK.md` больше не обещает пять алгоритмов и дизеринг, если в продукте остались яркость и Брайль.
- Утверждения «лимит 900 кадров» и «30 секунд / convert-video» как описание текущего API и страницы убрать из `README`, `roadmap` (текущий статус), `PRODUCT.md`, `STACK.md`, frontend `README`. Написать, что видео удалено и продукт принимает изображение.
- `spring-web-mvc.md` больше не перечисляет `POST /api/convert-video`, если эндпоинта нет.
- `docs/best-practices/docker.md` бэкенда: ffmpeg в образе описать только если бинарник ещё нужен для WebP; видео-абзац не оставлять как текущий.
- Frontend `docs/best-practices/docker.md`: таймауты 300s больше не объяснять видео-конвертацией, если видео снято; сами таймауты этот шаг может оставить, пока задача 9 не решит поставку.
- Версию в документах не поднимать до 1.0.2. Если `STACK.md` всё ещё пишет 1.0.0, выровнять на текущую 1.0.1 без нового релиза.

- [ ] **Step 1: Update living docs**

Пройти список файлов. Исторические планы не открывать на правку.

- [ ] **Step 2: Run checks**

`.\gradlew.bat test` и `npm test` / `npm run lint` / `npm run build` — документы не должны ломать сборку. Ожидание: без ошибок.

---

### Task 9: Production nginx отдаёт страницу и /api по HTTP

**Files:**
- Не внедрять TLS в этом шаге исполнения плана.
- Зафиксировать работу: `H:\IdeaProjects\ascii-converter-front\nginx.conf`, `compose.home.yaml`, корневой `README.md` бэкенда.

**Interfaces:**
- Consumes: текущий `listen 80`, публикация `${HTTP_PORT:-80}:80`
- Produces: записанное решение, кто терминирует TLS; код сертификатов в этом плане не появляется

Находка Medium: production nginx слушает 80 и проксирует `/api` на `http://api:8080`. README прямо оставляет HTTPS, имя домена и файрвол серверу. Это открытая работа поставки, не молчаливый пропуск.

Работа, которую план ставит, но этот шаг не делает:

1. Выбрать место терминации: TLS на хосте перед контейнером `web`, либо TLS в самом nginx-образе.
2. Выпустить или положить сертификат для выбранного имени. Секреты в git не класть.
3. Отдавать страницу и `/api` по HTTPS; HTTP либо закрыть, либо редиректить на HTTPS.
4. Обновить публикацию порта в `compose.home.yaml` и команды в README.
5. Проверить в браузере, что форма и `/api/convert/jobs` идут на тот же HTTPS origin.

Локальный `docker compose up` и Vite на `http://localhost:5173` этот пункт не ломает.

- [ ] **Step 1: Leave TLS unimplemented and keep the task visible**

Исполнитель этого плана код TLS не пишет. В журнале или README можно оставить одну строку, что HTTPS ещё не включён, если такой строки нет. Молча вычеркнуть находку нельзя.

---

### Task 10: Docker-сборка не запекает локальный .env

**Files:**
- Modify: `H:\IdeaProjects\ascii-converter-front\.dockerignore`
- Modify: `H:\IdeaProjects\ascii-converter-front\docs\best-practices\docker.md`
- Modify: `Dockerfile` только если без правки `.dockerignore` контекст всё ещё копирует env-файлы

**Interfaces:**
- Consumes: `COPY . .` в стадии `build`, Vite читает `.env*`
- Produces: `.env` и `.env.*` не попадают в контекст сборки; `.env.example` можно оставить, если появится

`.gitignore` уже исключает `.env` и `.env.*`. `.dockerignore` исключает `.git`, IDE, `node_modules`, `dist`, `docs`, `*.md`. Локальный `.env` с `VITE_API_BASE_URL` попадёт в `COPY . .` и Vite вшьёт значение в JS. Сейчас в дереве `.env` нет; правило всё равно нужно.

- [ ] **Step 1: Ignore env files in the Docker context**

Добавить в `.dockerignore` строки `.env` и `.env.*`. Если позже появится `.env.example` без секретов, его можно вернуть исключением `!.env.example`. В `docker.md` записать, что env-файлы в контекст не входят.

- [ ] **Step 2: Confirm the ignore list**

Прочитать `.dockerignore` и убедиться, что `.env` закрыт. Полную пересборку образа делать только если пользователь попросит проверить поставку.

---

## Порядок и зависимость

1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9 → 10.

Задачи 1–3 серверные и не зависят от страницы. Задача 1 нужна раньше правок хранилища только порядком плана: оба трогают `ConvertJobService`. Задачи 4–6 — страница. Задача 7 — размер классов после функциональных правок тестов. Задача 8 описывает продукт после снятия видео и после смены умолчания алгоритма. Задачи 9 и 10 — поставка, в конце, обе явные.

Снятие видео идёт параллельно у другого исполнителя. Задачи этого плана не возвращают видео-код.

## Что этот план не делает

Не коммитит. Не поднимает версию до 1.0.2. Не возвращает лимит 900 кадров и отмену видео. Не внедряет TLS. Не пишет Java/TS снятия видео. Не переписывает исторические планы 22 декабря 2026. Не открывает задачу белого списка протоколов для видео. Не добавляет production-перегрузки ради тестов.
