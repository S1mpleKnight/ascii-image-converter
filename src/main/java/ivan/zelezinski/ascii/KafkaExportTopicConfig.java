package ivan.zelezinski.ascii;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaExportTopicConfig {

	@Bean
	NewTopic exportJobsTopic(@Value("${ascii.export.jobs-topic}") String topic) {
		return TopicBuilder.name(topic).partitions(1).replicas(1).build();
	}

	@Bean
	NewTopic exportResultsTopic(@Value("${ascii.export.results-topic}") String topic) {
		return TopicBuilder.name(topic).partitions(1).replicas(1).build();
	}

}
