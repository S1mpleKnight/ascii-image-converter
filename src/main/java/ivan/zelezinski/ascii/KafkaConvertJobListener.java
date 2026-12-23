package ivan.zelezinski.ascii;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaConvertJobListener {

	private final ConvertJobService convertJobService;
	private final ConvertWorkLimiter limiter;
	private final KafkaConvertJobQueue queue;

	public KafkaConvertJobListener(
			ConvertJobService convertJobService,
			ConvertWorkLimiter limiter,
			KafkaConvertJobQueue queue) {
		this.convertJobService = convertJobService;
		this.limiter = limiter;
		this.queue = queue;
	}

	@KafkaListener(topics = "${ascii.convert.topic}")
	public void onJob(String jobId) {
		queue.markTaken(jobId);
		limiter.acquire();
		try {
			convertJobService.process(jobId);
		} finally {
			limiter.release();
		}
	}

}
