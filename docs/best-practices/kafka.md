# Kafka

Дата проверки: 22 декабря 2026.

Стек этого репозитория: Spring Boot 4.2.1, `spring-boot-starter-kafka`, тема `ascii.convert.jobs`.

## Официальные практики, которые относятся к этому сервису

Документация Spring Boot 4.2.1:

- стартер Kafka подключает автоконфигурацию `spring-kafka`;
- адрес брокера задают `spring.kafka.bootstrap-servers`;
- группу потребителя задают `spring.kafka.consumer.group-id`;
- отправку делает автоконфигурированный `KafkaTemplate`;
- приём делает метод с `@KafkaListener`;
- тему при старте создаёт бин `NewTopic`, если её ещё нет.

Документация Spring Kafka: сериализаторы ключа и значения задают явно, если сообщение — строка.

Официальный образ Apache Kafka `apache/kafka:4.4.0` работает в режиме KRaft без ZooKeeper. Для одного узла в Docker Compose нужны роли broker+controller, отдельные listeners для хоста и для сети compose, и фактор репликации внутренних тем `1`.

## Как это стыкуется с текущим API

По умолчанию `ascii.convert.queue=in-process`: очередь живёт в процессе, Kafka listener не стартует. Так работают `bootRun` и обычные тесты.

Профиль `kafka` ставит `ascii.convert.queue=kafka` и включает listener. Compose поднимает брокер и API с этим профилем.

Тест `ConvertJobKafkaTest` поднимает Embedded Kafka из `spring-boot-starter-kafka-test`. Отдельный кластер для тестов не нужен.

Состояние задачи хранится в памяти одного процесса. Несколько экземпляров API за балансировщиком этот срез ещё не делят.

## Источники

- Apache Kafka Support, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/messaging/kafka.html
- Testing Applications, Spring Kafka: https://docs.spring.io/spring-kafka/reference/testing.html
- Docker, Apache Kafka 4.4: https://kafka.apache.org/44/getting-started/docker/
- apache/kafka Docker Hub: https://hub.docker.com/r/apache/kafka/
