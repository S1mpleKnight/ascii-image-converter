package ivan.zelezinski.ascii;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
class FakeFfmpegClientConfig {

	@Bean
	@Primary
	FakeFfmpegClient fakeFfmpegClient() {
		return new FakeFfmpegClient();
	}

}
