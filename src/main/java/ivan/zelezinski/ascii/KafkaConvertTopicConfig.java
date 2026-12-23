package ivan.zelezinski.ascii;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "ascii.convert.queue", havingValue = "kafka")
public class KafkaConvertTopicConfig {

	@Bean
	NewTopic convertJobsTopic(@Value("${ascii.convert.topic}") String topic) {
		return KafkaTopicRetention.shortLivedTopic(topic);
	}

}
