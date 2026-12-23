package ivan.zelezinski.ascii;

import java.util.concurrent.TimeUnit;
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
	private final String topic;

	public KafkaExportJobQueue(
			KafkaTemplate<String, String> kafkaTemplate,
			JsonMapper jsonMapper,
			@Value("${ascii.export.jobs-topic}") String topic) {
		this.kafkaTemplate = kafkaTemplate;
		this.jsonMapper = jsonMapper;
		this.topic = topic;
	}

	@Override
	public void enqueue(ExportJobMessage message) {
		try {
			String payload = jsonMapper.writeValueAsString(message);
			kafkaTemplate.send(topic, message.exportJobId(), payload).get(5, TimeUnit.SECONDS);
		} catch (Exception ex) {
			throw new ConvertQueueUnavailableException();
		}
	}

}
