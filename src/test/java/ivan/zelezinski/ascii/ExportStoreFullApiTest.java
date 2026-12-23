package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
		"ascii.convert.queue=kafka",
		"spring.kafka.listener.auto-startup=true",
		"spring.kafka.consumer.group-id=ascii-export-store-full-test",
		"ascii.export.hmac-secret=test-export-hmac-secret-32bytes!!"
})
@AutoConfigureMockMvc
@EmbeddedKafka(topics = { "ascii.convert.jobs", "ascii.export.jobs", "ascii.export.results" }, partitions = 1)
class ExportStoreFullApiTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ExportJobStore exportJobStore;

	private String convertAccessToken;

	@Test
	void exportStoreFullReturnsConflict() throws Exception {
		String convertJobId = succeededConvertJob();
		List<String> exportJobIds = new ArrayList<>();
		try {
			for (int i = 0; i < ExportJobStore.MAX_JOBS; i++) {
				MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
								.contentType(MediaType.APPLICATION_JSON)
								.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
								.header("Accept-Language", "en")
								.header(JobAccessTokens.HEADER, convertAccessToken))
						.andExpect(status().isAccepted())
						.andReturn();
				exportJobIds.add((String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId"));
			}
			mockMvc.perform(post("/api/export/jobs")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, convertAccessToken))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.status").value(409))
					.andExpect(jsonPath("$.title").value("Store full"))
					.andExpect(jsonPath("$.code").value("store-full"));
			mockMvc.perform(post("/api/export/jobs")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{")
							.header("Accept-Language", "en"))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.title").value("Store full"))
					.andExpect(jsonPath("$.code").value("store-full"));
		} finally {
			exportJobIds.forEach(exportJobStore::remove);
		}
	}

	@Test
	void exportFileBeforeReadyStillReturnsExportNotReady() throws Exception {
		String convertJobId = succeededConvertJob();
		MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, convertAccessToken))
				.andExpect(status().isAccepted())
				.andReturn();
		String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
		String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");
		mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, exportAccessToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Export not ready"))
				.andExpect(jsonPath("$.code").value("export-not-ready"));
	}

	private String succeededConvertJob() throws Exception {
		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		convertAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/api/convert/jobs/" + jobId)
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, convertAccessToken))
					.andExpect(status().isOk())
					.andReturn();
			String jobStatus = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("status");
			if ("SUCCEEDED".equals(jobStatus) || "FAILED".equals(jobStatus)) {
				assertEquals("SUCCEEDED", jobStatus);
				return jobId;
			}
			Thread.sleep(50);
		}
		assertTrue(false, "convert job did not finish: " + last.getResponse().getContentAsString());
		return jobId;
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

}
