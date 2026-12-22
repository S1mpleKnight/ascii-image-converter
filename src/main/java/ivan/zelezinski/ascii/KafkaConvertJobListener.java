package ivan.zelezinski.ascii;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaConvertJobListener {

	private final ConvertJobService convertJobService;

	public KafkaConvertJobListener(ConvertJobService convertJobService) {
		this.convertJobService = convertJobService;
	}

	@KafkaListener(topics = "${ascii.convert.topic}")
	public void onJob(String jobId) {
		convertJobService.process(jobId);
	}

}
