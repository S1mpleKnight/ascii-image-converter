package ivan.zelezinski.ascii;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaConvertJobQueue implements ConvertJobQueue {

	static final int CAPACITY = 16;

	private final KafkaTemplate<String, String> kafkaTemplate;
	private final String topic;
	private final Set<String> pendingJobIds = ConcurrentHashMap.newKeySet();

	public KafkaConvertJobQueue(
			KafkaTemplate<String, String> kafkaTemplate,
			@Value("${ascii.convert.topic}") String topic) {
		this.kafkaTemplate = kafkaTemplate;
		this.topic = topic;
	}

	@Override
	public void enqueue(String jobId) {
		synchronized (pendingJobIds) {
			if (pendingJobIds.size() >= CAPACITY) {
				throw new ConvertQueueFullException();
			}
			pendingJobIds.add(jobId);
		}
		try {
			kafkaTemplate.send(topic, jobId, jobId).get(5, TimeUnit.SECONDS);
		} catch (Exception ex) {
			pendingJobIds.remove(jobId);
			throw new ConvertQueueUnavailableException();
		}
	}

	@Override
	public boolean hasCapacity() {
		return pendingJobIds.size() < CAPACITY;
	}

	void markTaken(String jobId) {
		pendingJobIds.remove(jobId);
	}

}
