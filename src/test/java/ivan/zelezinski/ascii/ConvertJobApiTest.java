package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertJobApiTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();

	@Autowired
	private MockMvc mockMvc;

	@Test
	void submittedJpegJobSucceedsWithSameAsciiAsSyncConvert() throws Exception {
		MockMultipartFile file = jpegFile();
		MvcResult sync = mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andReturn();
		String expectedAscii = (String) JSON.parseMap(sync.getResponse().getContentAsString()).get("ascii");

		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.status").value("QUEUED"))
				.andExpect(jsonPath("$.jobId").isString())
				.andExpect(jsonPath("$.accessToken").isString())
				.andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/convert/jobs/")))
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		MvcResult done = pollUntilTerminal(jobId, accessToken, "en");
		status().isOk().match(done);
		assertEquals("SUCCEEDED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		assertEquals(expectedAscii, JSON.parseMap(done.getResponse().getContentAsString()).get("ascii"));
		jsonPath("$.width").value(20).match(done);
		jsonPath("$.height").value(11).match(done);
	}

	@Test
	void unknownJobReturnsNotFoundProblemDetails() throws Exception {
		mockMvc.perform(get("/api/convert/jobs/missing-job").header("Accept-Language", "en"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.title").value("Job not found"));
	}

	@Test
	void jobStatusWithoutMatchingAccessTokenReturnsNotFound() throws Exception {
		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		mockMvc.perform(get("/api/convert/jobs/" + jobId).header("Accept-Language", "en"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Job not found"));
		mockMvc.perform(get("/api/convert/jobs/" + jobId)
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, "wrong-token"))
				.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/convert/jobs/" + jobId)
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.jobId").value(jobId));
	}

	@Test
	void invalidWidthOnSubmitReturnsBadRequest() throws Exception {
		mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "10")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid width"));
	}

	@Test
	void truncatedJpegJobFailsWithUnreadableProblem() throws Exception {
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

		MvcResult done = pollUntilTerminal(jobId, accessToken, "en");
		assertEquals("FAILED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		jsonPath("$.problem.status").value(422).match(done);
		jsonPath("$.problem.title").value("Unreadable image").match(done);
	}

	@Test
	void jobHeightBelowProportionalFailsWithInvalidHeight() throws Exception {
		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("height", "10")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		MvcResult done = pollUntilTerminal(jobId, accessToken, "en");
		assertEquals("FAILED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		jsonPath("$.problem.status").value(400).match(done);
		jsonPath("$.problem.title").value("Invalid height").match(done);
		jsonPath("$.problem.detail")
				.value("Height must be an integer from the proportional height of this image up to 400.")
				.match(done);
	}

	@Test
	void jobHeightBelowProportionalFailsWithRussianInvalidHeight() throws Exception {
		MvcResult submitted = mockMvc.perform(multipart("/api/convert/jobs")
						.file(jpegFile())
						.param("width", "20")
						.param("height", "10")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		String accessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		MvcResult done = pollUntilTerminal(jobId, accessToken, "ru");
		assertEquals("FAILED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		jsonPath("$.problem.status").value(400).match(done);
		jsonPath("$.problem.title").value("Некорректная высота").match(done);
	}

	@Test
	void syncConvertStillReturnsAsciiWithoutJobId() throws Exception {
		mockMvc.perform(multipart("/api/convert")
						.file(jpegFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ascii").isString())
				.andExpect(jsonPath("$.jobId").doesNotExist());
	}

	private MvcResult pollUntilTerminal(String jobId, String accessToken, String language) throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/api/convert/jobs/" + jobId)
							.header("Accept-Language", language)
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
