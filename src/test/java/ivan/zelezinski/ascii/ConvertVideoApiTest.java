package ivan.zelezinski.ascii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FakeFfmpegClientConfig.class)
class ConvertVideoApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private FakeFfmpegClient fakeFfmpegClient;

	@BeforeEach
	void resetFake() {
		fakeFfmpegClient.reset();
	}

	@Test
	void shortMp4ConvertsToDownloadableMp4() throws Exception {
		mockMvc.perform(multipart("/api/convert-video")
						.file(mp4File())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("video/mp4"))
				.andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("clip-ascii.mp4")))
				.andExpect(content().bytes("fake-mp4".getBytes(StandardCharsets.US_ASCII)));
	}

	@Test
	void missingVideoReturnsEnglishProblemDetails() throws Exception {
		mockMvc.perform(multipart("/api/convert-video")
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Missing video"))
				.andExpect(jsonPath("$.detail").value("Choose a video file and send it as the file part."));
	}

	@Test
	void jpegUploadedAsVideoReturnsUnsupportedVideo() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"photo.jpg",
				"image/jpeg",
				new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00, 0x01, 0x02, 0x03, 0x04});

		mockMvc.perform(multipart("/api/convert-video")
						.file(file)
						.param("width", "20")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.title").value("Unsupported video"))
				.andExpect(jsonPath("$.detail").value("Use MP4, WebM, MOV, or MKV."));
	}

	@Test
	void videoLongerThanThirtySecondsReturnsVideoTooLong() throws Exception {
		fakeFfmpegClient.setProbe(new VideoProbe("mov,mp4,m4a,3gp,3g2,mj2", 31.0, 10.0, 8, 8, 310));

		mockMvc.perform(multipart("/api/convert-video")
						.file(mp4File())
						.param("width", "20")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Video too long"))
				.andExpect(jsonPath("$.detail").value(
						"The video must be 30 seconds or shorter and at most 900 frames."));
	}

	@Test
	void missingFfmpegReturnsServiceUnavailable() throws Exception {
		fakeFfmpegClient.setAvailable(false);

		mockMvc.perform(multipart("/api/convert-video")
						.file(mp4File())
						.param("width", "20")
						.header("Accept-Language", "ru"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("FFmpeg недоступен"))
				.andExpect(jsonPath("$.detail").value("Для конвертации видео нужны ffmpeg и ffprobe на этой машине."));
	}

	@Test
	void imageLargerThanFiftyMegabytesIsRejectedByImageHandler() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"huge.jpg",
				"image/jpeg",
				new byte[50 * 1024 * 1024 + 1]);

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.header("Accept-Language", "en"))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.title").value("File too large"))
				.andExpect(jsonPath("$.detail").value("The image must be 50 MB or smaller."));
	}

	private static MockMultipartFile mp4File() {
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
		return new MockMultipartFile("file", "clip.mp4", "video/mp4", bytes);
	}

}
