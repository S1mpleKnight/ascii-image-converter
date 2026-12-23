package ivan.zelezinski.ascii;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaExportJobQueue implements ExportJobQueue {

	private final KafkaTemplate<String, String> kafkaTemplate;
	private final JsonMapper jsonMapper;
	private final ExportJobHmac hmac;
	private final String topic;

	public KafkaExportJobQueue(
			KafkaTemplate<String, String> kafkaTemplate,
			JsonMapper jsonMapper,
			ExportJobHmac hmac,
			@Value("${ascii.export.jobs-topic}") String topic) {
		this.kafkaTemplate = kafkaTemplate;
		this.jsonMapper = jsonMapper;
		this.hmac = hmac;
		this.topic = topic;
	}

	@Override
	public void enqueue(ExportJobMessage message) {
		try {
			String payload = jsonMapper.writeValueAsString(message);
			ProducerRecord<String, String> record = new ProducerRecord<>(topic, message.exportJobId(), payload);
			record.headers().add(ExportJobHmac.HEADER, hmac.sign(payload).getBytes(StandardCharsets.UTF_8));
			kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
		} catch (Exception ex) {
			throw new ConvertQueueUnavailableException();
		}
	}

}
