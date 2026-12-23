package ivan.zelezinski.ascii;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.kafka.config.TopicBuilder;

final class KafkaTopicRetention {

	static final String RETENTION_MS = "1800000";
	static final String SEGMENT_MS = "300000";

	private KafkaTopicRetention() {
	}

	static NewTopic shortLivedTopic(String name) {
		return TopicBuilder.name(name)
				.partitions(1)
				.replicas(1)
				.config(TopicConfig.RETENTION_MS_CONFIG, RETENTION_MS)
				.config(TopicConfig.SEGMENT_MS_CONFIG, SEGMENT_MS)
				.build();
	}

}
