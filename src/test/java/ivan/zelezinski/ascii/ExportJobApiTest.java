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
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ExportJobApiTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();

	@Autowired
	private MockMvc mockMvc;

	private String convertAccessToken;

	@Test
	void unknownExportFormatReturnsProblemDetails() throws Exception {
		mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"missing\",\"format\":\"svg\"}")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid format"))
				.andExpect(jsonPath("$.detail").value("Format must be jpeg, png, gif, bmp, tiff, or webp."));
	}

	@Test
	void unknownExportFormatReturnsRussianProblemDetails() throws Exception {
		mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"missing\",\"format\":\"heic\"}")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Некорректный формат"))
				.andExpect(jsonPath("$.detail").value("Формат должен быть jpeg, png, gif, bmp, tiff или webp."));
	}

	@Test
	void missingConvertJobReturnsNotFoundProblemDetails() throws Exception {
		mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"missing-job\",\"format\":\"png\"}")
						.header("Accept-Language", "en"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Job not found"));
	}

	@Test
	void unfinishedConvertJobReturnsConflictProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"broken.jpg",
				"image/jpeg",
				new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00});
		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");
		pollConvertUntilTerminal(jobId, accessToken);

		mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + jobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, accessToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conversion job not ready"))
				.andExpect(jsonPath("$.code").value("convert-job-not-ready"));
	}

	@Test
	void succeededConvertJobWithoutKafkaReturnsExportUnavailable() throws Exception {
		String jobId = succeededConvertJob();

		mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + jobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, convertAccessToken))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("Export unavailable"));
	}

	@Test
	void unknownExportJobReturnsNotFoundProblemDetails() throws Exception {
		mockMvc.perform(get("/api/export/jobs/missing-export").header("Accept-Language", "en"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Export job not found"));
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
		MvcResult done = pollConvertUntilTerminal(jobId, convertAccessToken);
		assertEquals("SUCCEEDED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		return jobId;
	}

	private MvcResult pollConvertUntilTerminal(String jobId, String accessToken) throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/api/convert/jobs/" + jobId)
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, accessToken))
					.andExpect(status().isOk())
					.andReturn();
			String jobStatus = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("status");
			if ("SUCCEEDED".equals(jobStatus) || "FAILED".equals(jobStatus)) {
				return last;
			}
			Thread.sleep(50);
		}
		assertTrue(false, "job did not finish: " + last.getResponse().getContentAsString());
		return last;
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
