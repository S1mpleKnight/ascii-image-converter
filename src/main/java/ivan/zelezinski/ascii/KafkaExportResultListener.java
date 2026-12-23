package ivan.zelezinski.ascii;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaExportResultListener {

	private final ExportJobService exportJobService;
	private final JsonMapper jsonMapper;

	public KafkaExportResultListener(ExportJobService exportJobService, JsonMapper jsonMapper) {
		this.exportJobService = exportJobService;
		this.jsonMapper = jsonMapper;
	}

	@KafkaListener(topics = "${ascii.export.results-topic}", groupId = "ascii-export-results")
	public void onResult(String payload) {
		try {
			exportJobService.apply(jsonMapper.readValue(payload, ExportResultMessage.class));
		} catch (RuntimeException ex) {
			// Ignore a malformed result so one bad message does not stop the listener.
		}
	}

}
