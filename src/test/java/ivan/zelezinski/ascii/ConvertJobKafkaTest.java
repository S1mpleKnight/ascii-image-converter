package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.Instant;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
		"ascii.convert.queue=kafka",
		"spring.kafka.listener.auto-startup=true",
		"spring.kafka.consumer.group-id=ascii-convert-kafka-test"
})
@AutoConfigureMockMvc
@EmbeddedKafka(topics = "ascii.convert.jobs", partitions = 1)
class ConvertJobKafkaTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();

	@Autowired
	private MockMvc mockMvc;

	@Test
	void kafkaQueueConvertsSubmittedJpegJob() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.jpg",
				"image/jpeg",
				jpeg(8, 8, Color.WHITE));

		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.status").value("QUEUED"))
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/api/convert/jobs/" + jobId)
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, accessToken))
					.andExpect(status().isOk())
					.andReturn();
			String jobStatus = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("status");
			if ("SUCCEEDED".equals(jobStatus) || "FAILED".equals(jobStatus)) {
				break;
			}
			Thread.sleep(50);
		}
		assertEquals("SUCCEEDED", JSON.parseMap(last.getResponse().getContentAsString()).get("status"));
		jsonPath("$.width").value(20).match(last);
		assertTrue(((String) JSON.parseMap(last.getResponse().getContentAsString()).get("ascii")).contains("@"));
	}

	@Test
	void kafkaQueueConvertsSyncJpeg() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.jpg",
				"image/jpeg",
				jpeg(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.ascii").isString())
				.andExpect(jsonPath("$.jobId").doesNotExist());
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

}
