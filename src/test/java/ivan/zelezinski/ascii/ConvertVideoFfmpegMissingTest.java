package ivan.zelezinski.ascii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertVideoFfmpegMissingTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private FfmpegClient ffmpegClient;

	@Test
	void convertVideoWithoutFfmpegReturnsUnavailableProblemDetails() throws Exception {
		Assumptions.assumeFalse(ffmpegClient.available(), "ffmpeg is installed; skip the missing-binary path");

		byte[] bytes = new byte[32];
		bytes[3] = 24;
		bytes[4] = 'f';
		bytes[5] = 't';
		bytes[6] = 'y';
		bytes[7] = 'p';
		bytes[8] = 'i';
		bytes[9] = 's';
		bytes[10] = 'o';
		bytes[11] = 'm';
		MockMultipartFile file = new MockMultipartFile("file", "clip.mp4", "video/mp4", bytes);

		mockMvc.perform(multipart("/api/convert-video")
						.file(file)
						.param("width", "20")
						.header("Accept-Language", "en"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("FFmpeg unavailable"))
				.andExpect(jsonPath("$.detail").value("Video conversion needs ffmpeg and ffprobe on this machine."));
	}

}
