package ivan.zelezinski.ascii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
		"ascii.convert.queue=kafka",
		"spring.kafka.listener.auto-startup=true",
		"spring.kafka.consumer.group-id=ascii-convert-kafka-queue-full-test"
})
@AutoConfigureMockMvc
@EmbeddedKafka(topics = "ascii.convert.jobs", partitions = 1)
@Import(ConvertQueueFullKafkaTest.BlockingConvertConfig.class)
class ConvertQueueFullKafkaTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private BlockingConvertConfig.Gate gate;

	@AfterEach
	void releaseWorker() {
		gate.release.countDown();
	}

	@Test
	void kafkaConvertQueueFullReturnsConflict() throws Exception {
		mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted());
		assertTrueStarted();

		for (int i = 0; i < KafkaConvertJobQueue.CAPACITY; i++) {
			mockMvc.perform(multipart("/api/convert/jobs")
							.file(jpegFile())
							.param("width", "20")
							.param("background", "dark")
							.header("Accept-Language", "en"))
					.andExpect(status().isAccepted());
		}

		mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.title").value("Queue full"));

		mockMvc.perform(multipart("/api/convert")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Queue full"));
	}

	private void assertTrueStarted() throws InterruptedException {
		if (!gate.started.await(10, TimeUnit.SECONDS)) {
			throw new AssertionError("convert worker did not start");
		}
	}

	private static MockMultipartFile jpegFile() throws Exception {
		return new MockMultipartFile("file", "white.jpg", "image/jpeg", jpeg(8, 8, Color.WHITE));
	}

	private static byte[] jpeg(int width, int height, Color color) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.dispose();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "jpg", output);
		return output.toByteArray();
	}

	@TestConfiguration
	static class BlockingConvertConfig {

		static final class Gate {
			final CountDownLatch started = new CountDownLatch(1);
			final CountDownLatch release = new CountDownLatch(1);
		}

		@Bean
		Gate gate() {
			return new Gate();
		}

		@Bean
		@Primary
		ConvertPipeline blockingPipeline(
				AsciiConverter asciiConverter,
				SvgRasterizer svgRasterizer,
				Gate gate) {
			return new ConvertPipeline(asciiConverter, svgRasterizer) {
				@Override
				public ConvertResponse convert(ConvertJobRequest request) throws IOException {
					gate.started.countDown();
					try {
						if (!gate.release.await(30, TimeUnit.SECONDS)) {
							throw new IllegalStateException("blocked convert timed out");
						}
					} catch (InterruptedException ex) {
						Thread.currentThread().interrupt();
						throw new IllegalStateException(ex);
					}
					return super.convert(request);
				}
			};
		}

	}

}
