package ivan.zelezinski.ascii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void textFileReturnsUnsupportedTypeProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"notes.txt",
				"text/plain",
				"not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.title").value("Unsupported image"))
				.andExpect(jsonPath("$.detail").value("Use JPEG, PNG, GIF, BMP, TIFF, or WebP."));
	}

	@Test
	void unknownBackgroundReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "blue")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid background"))
				.andExpect(jsonPath("$.detail").value("Background must be dark or light."));
	}

	@Test
	void widthBelowRangeReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "19")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid width"))
				.andExpect(jsonPath("$.detail").value("Width must be an integer from 20 to 200."));
	}

	@Test
	void missingFileReturnsRussianProblemDetails() throws Exception {
		mockMvc.perform(multipart("/api/convert")
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Нет изображения"))
				.andExpect(jsonPath("$.detail").value("Выберите файл изображения и отправьте его в части file."));
	}

	@Test
	void missingFileReturnsEnglishProblemDetails() throws Exception {
		mockMvc.perform(multipart("/api/convert")
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Missing image"))
				.andExpect(jsonPath("$.detail").value("Choose an image file and send it as the file part."));
	}

	@Test
	void blackSquareOnLightBackgroundBecomesAtSigns() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"black.png",
				"image/png",
				png(8, 8, Color.BLACK));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(10, "@".repeat(20)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "light")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(10))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	@Test
	void whiteSquareOnDarkBackgroundBecomesAtSigns() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(10, "@".repeat(20)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(10))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	private static byte[] png(int width, int height, Color color) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.dispose();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

}
