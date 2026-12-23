# Kafka

Дата проверки: 22 декабря 2026.

Стек этого репозитория: Spring Boot 4.2.1, `spring-boot-starter-kafka`, темы `ascii.convert.jobs`, `ascii.export.jobs` и `ascii.export.results`.

## Официальные практики, которые относятся к этому сервису

Документация Spring Boot 4.2.1:

- стартер Kafka подключает автоконфигурацию `spring-kafka`;
- адрес брокера задают `spring.kafka.bootstrap-servers`;
- группу потребителя задают `spring.kafka.consumer.group-id`;
- отправку делает автоконфигурированный `KafkaTemplate`;
- приём делает метод с `@KafkaListener`;
- тему при старте создаёт бин `NewTopic`, если её ещё нет.

Документация Spring Kafka: сериализаторы ключа и значения задают явно, если сообщение — строка.

Официальный образ Apache Kafka `apache/kafka:4.4.0` работает в режиме KRaft без ZooKeeper. Для одного узла в Docker Compose нужны роли broker+controller, listener для сети compose и фактор репликации внутренних тем `1`. Listener для хоста нужен только если клиент на машине разработчика должен ходить в брокер; локальный `compose.yaml` такой порт не публикует.

## Как это стыкуется с текущим API

По умолчанию `ascii.convert.queue=in-process`: очередь конвертации живёт в процессе, Kafka listener не стартует. Так работают `bootRun` и обычные тесты. Выгрузка изображения в этом режиме недоступна.

Профиль `kafka` ставит `ascii.convert.queue=kafka` и включает listener. `spring.kafka.listener.concurrency=1`, темы создаются с одной партицией. У тем `retention.ms=1800000` и `segment.ms=300000`: записи живут около 30 минут, чуть дольше TTL задачи в памяти. `spring.kafka.admin.modify-topic-configs=true` обновляет эти параметры у уже существующих тем. Compose задаёт брокеру `KAFKA_LOG_RETENTION_MS` и `KAFKA_LOG_ROLL_MS` с теми же значениями. API и file-management в контейнерах ходят в Kafka по `kafka:19092`. Конвертер публикует JSON задачи выгрузки в `ascii.export.jobs` с полем `createdAt` и читает JSON результата из `ascii.export.results`. `file-management` пропускает задачу, у которой нет `createdAt` или возраст больше 15 минут. `auto-offset-reset=earliest` сохраняется: простой короче TTL не теряет ещё живые задачи. Байты картинки в Kafka не кладутся: страница забирает файл у конвертера, конвертер читает его у file-management по HTTP. Когда задача конвертера истекает, конвертер удаляет файл через `DELETE /internal/exports/{exportJobId}`.

Локальный Compose оставляет брокер на `PLAINTEXT` внутри сети Compose и не публикует порт Kafka на хост. Подлинность задачи выгрузки проверяет HMAC-SHA256: конвертер кладёт hex-подпись JSON в заголовок Kafka `ascii-export-hmac`, file-management отбрасывает запись без верной подписи. Секрет задают переменной `ASCII_EXPORT_HMAC_SECRET` длиной не меньше 32 символов; в репозиторий его не кладут. Повторная задача с уже сохранённым `exportJobId` не перезаписывает файл.

Тесты `ConvertJobKafkaTest` и `ExportJobKafkaTest` поднимают Embedded Kafka из `spring-boot-starter-kafka-test`. Отдельный кластер для тестов не нужен.

Состояние задачи хранится в памяти одного процесса. Несколько экземпляров API за балансировщиком этот срез ещё не делят.

## Источники

- Apache Kafka Support, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/messaging/kafka.html
- Testing Applications, Spring Kafka: https://docs.spring.io/spring-kafka/reference/testing.html
- Docker, Apache Kafka 4.4: https://kafka.apache.org/44/getting-started/docker/
- apache/kafka Docker Hub: https://hub.docker.com/r/apache/kafka/
- Topic configs, Apache Kafka 4.4: https://kafka.apache.org/44/configuration/topic-configs/
