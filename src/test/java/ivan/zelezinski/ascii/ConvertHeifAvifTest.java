package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertHeifAvifTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void heifDecoderLoadsHevcAndAv1() {
		assertTrue(HeifNative.available());
	}

	@Test
	void tinyHeicConvertsToAscii() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"tiny.heic",
				"image/heic",
				fixture("tiny.heic"));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").isNotEmpty());
	}

	@Test
	void tinyAvifConvertsToAscii() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"tiny.avif",
				"image/avif",
				fixture("tiny.avif"));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").isNotEmpty());
	}

	@Test
	void truncatedAvifReturnsRussianUnreadableProblemDetails() throws Exception {
		byte[] avif = new byte[] {
				0x00, 0x00, 0x00, 0x18,
				'f', 't', 'y', 'p',
				'a', 'v', 'i', 'f',
				0x00, 0x00, 0x00, 0x00,
				'a', 'v', 'i', 'f'
		};
		MockMultipartFile file = new MockMultipartFile("file", "photo.avif", "image/avif", avif);

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.status").value(422))
				.andExpect(jsonPath("$.title").value("Изображение не читается"))
				.andExpect(jsonPath("$.detail").value("Файл похож на изображение, но растр прочитать нельзя."));
	}

	@Test
	void imageFormatAcceptsHeicAndAvifSignatures() throws Exception {
		assertTrue(ImageFormat.isSupported(fixture("tiny.heic")));
		assertTrue(ImageFormat.isSupported(fixture("tiny.avif")));
		assertTrue(ImageFormat.isHeicOrAvif(fixture("tiny.heic")));
		assertTrue(ImageFormat.isHeicOrAvif(fixture("tiny.avif")));
	}

	@Test
	void decoderReadsPrimarySizeWithoutKeepingTheRaster() throws Exception {
		HeifSize heic = HeifDecoder.size(fixture("tiny.heic"));
		HeifSize avif = HeifDecoder.size(fixture("tiny.avif"));
		assertEquals(32, heic.width());
		assertEquals(32, heic.height());
		assertEquals(32, avif.width());
		assertEquals(32, avif.height());
	}

	private static byte[] fixture(String name) throws Exception {
		try (InputStream input = ConvertHeifAvifTest.class.getResourceAsStream("/heif/" + name)) {
			if (input == null) {
				throw new IllegalStateException("Missing fixture " + name);
			}
			return input.readAllBytes();
		}
	}

}
