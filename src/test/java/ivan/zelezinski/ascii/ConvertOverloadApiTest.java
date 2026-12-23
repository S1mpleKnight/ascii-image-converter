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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertOverloadApiTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ConvertJobStore convertJobStore;

	@Test
	void successfulConvertStillWorks() throws Exception {
		mockMvc.perform(multipart("/api/convert")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ascii").isString());
	}

	@Test
	void convertStoreFullReturnsConflict() throws Exception {
		List<String> jobIds = new ArrayList<>();
		try {
			MvcResult last = null;
			for (int i = 0; i < ConvertJobStore.MAX_JOBS + 1; i++) {
				last = mockMvc.perform(multipart("/api/convert/jobs")
								.file(jpegFile())
								.param("width", "20")
								.param("background", "dark")
								.header("Accept-Language", "en"))
						.andReturn();
				int statusCode = last.getResponse().getStatus();
				if (statusCode == 202) {
					String jobId = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("jobId");
					String accessToken = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("accessToken");
					jobIds.add(jobId);
					MvcResult done = pollUntilTerminal(jobId, accessToken);
					assertEquals("SUCCEEDED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
					continue;
				}
				break;
			}
			assertEquals(409, last.getResponse().getStatus());
			jsonPath("$.title").value("Store full").match(last);
			jsonPath("$.code").value("store-full").match(last);
			mockMvc.perform(multipart("/api/convert")
							.file(jpegFile())
							.param("width", "20")
							.param("background", "dark")
							.header("Accept-Language", "en"))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.title").value("Store full"))
					.andExpect(jsonPath("$.code").value("store-full"));
		} finally {
			jobIds.forEach(convertJobStore::remove);
		}
	}

	@Test
	void unfinishedConvertJobStillReturnsConvertJobNotReady() throws Exception {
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
		try {
			pollUntilTerminal(jobId, accessToken);
			mockMvc.perform(post("/api/export/jobs")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"convertJobId\":\"" + jobId + "\",\"format\":\"png\"}")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, accessToken))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.title").value("Conversion job not ready"))
					.andExpect(jsonPath("$.code").value("convert-job-not-ready"));
		} finally {
			convertJobStore.remove(jobId);
		}
	}

	private String succeededJob() throws Exception {
		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");
		MvcResult done = pollUntilTerminal(jobId, accessToken);
		assertEquals("SUCCEEDED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		return jobId;
	}

	private MvcResult pollUntilTerminal(String jobId, String accessToken) throws Exception {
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
