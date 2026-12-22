package ivan.zelezinski.ascii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Collections;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertRampTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void omittedRampKeepsShortRampAtSigns() throws Exception {
		expectGlyph(png(8, 8, Color.WHITE), "white.png", "image/png", null, "dark", '@');
	}

	@Test
	void shortRampWhiteJpegOnDarkBackgroundConverts() throws Exception {
		expectGlyph(jpeg(8, 8, Color.WHITE), "white.jpg", "image/jpeg", "short", "dark", '@');
	}

	@Test
	void longRampWhitePngOnDarkBackgroundEndsWithDollar() throws Exception {
		expectGlyph(png(8, 8, Color.WHITE), "white.png", "image/png", "long", "dark", '$');
	}

	@Test
	void longRampBlackPngOnDarkBackgroundIsSpaces() throws Exception {
		expectGlyph(png(8, 8, Color.BLACK), "black.png", "image/png", "long", "dark", ' ');
	}

	@Test
	void longRampWhitePngOnLightBackgroundIsSpaces() throws Exception {
		expectGlyph(png(8, 8, Color.WHITE), "white.png", "image/png", "long", "light", ' ');
	}

	@Test
	void longRampBlackPngOnLightBackgroundEndsWithDollar() throws Exception {
		expectGlyph(png(8, 8, Color.BLACK), "black.png", "image/png", "long", "light", '$');
	}

	@Test
	void midGrayPngOnLongRampIsN() throws Exception {
		expectGlyph(png(8, 8, new Color(128, 128, 128)), "gray.png", "image/png", "long", "dark", 'n');
	}

	@Test
	void longRampKeepsBackslashAndQuote() throws Exception {
		expectGlyph(png(8, 8, new Color(103, 103, 103)), "gray.png", "image/png", "long", "dark", '\\');
		expectGlyph(png(8, 8, new Color(18, 18, 18)), "gray.png", "image/png", "long", "dark", '"');
	}

	@Test
	void unknownRampReturnsEnglishProblemDetails() throws Exception {
		expectRampProblem("medium", "en", "Invalid ramp", "Ramp must be short or long.");
	}

	@Test
	void unknownRampReturnsRussianProblemDetails() throws Exception {
		expectRampProblem("medium", "ru", "Некорректная рампа", "Рампа должна быть short или long.");
	}

	@Test
	void rampOutsideShortOrLongReturnsEnglishProblemDetails() throws Exception {
		expectRampProblem("LONG", "en", "Invalid ramp", "Ramp must be short or long.");
		expectRampProblem("", "en", "Invalid ramp", "Ramp must be short or long.");
	}

	private void expectGlyph(
			byte[] image,
			String filename,
			String contentType,
			String ramp,
			String background,
			char glyph) throws Exception {
		String ascii = String.join("\n", Collections.nCopies(11, String.valueOf(glyph).repeat(20)));
		MockMultipartFile file = new MockMultipartFile("file", filename, contentType, image);
		MockMultipartHttpServletRequestBuilder request = multipart("/api/convert")
				.file(file)
				.param("width", "20")
				.param("background", background)
				.header("Accept-Language", "en");
		if (ramp != null) {
			request.param("ramp", ramp);
		}
		mockMvc.perform(request)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(ascii));
	}

	private void expectRampProblem(String ramp, String language, String title, String detail) throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));
		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.param("ramp", ramp)
						.header("Accept-Language", language))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value(title))
				.andExpect(jsonPath("$.detail").value(detail));
	}

	private static byte[] png(int width, int height, Color color) throws Exception {
		return write(width, height, color, "png");
	}

	private static byte[] jpeg(int width, int height, Color color) throws Exception {
		return write(width, height, color, "jpg");
	}

	private static byte[] write(int width, int height, Color color, String format) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.dispose();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, format, output);
		return output.toByteArray();
	}

}
