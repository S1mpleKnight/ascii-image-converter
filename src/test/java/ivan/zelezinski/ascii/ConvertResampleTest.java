package ivan.zelezinski.ascii;

import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertResampleTest {

	private static final String AT_GRID = String.join("\n", Collections.nCopies(11, "@".repeat(20)));
	private static final String SPACE_GRID = String.join("\n", Collections.nCopies(11, " ".repeat(20)));

	@Autowired
	private MockMvc mockMvc;

	@Test
	void solidWhitePngStillConvertsAfterResample() throws Exception {
		convert(solidPng(8, 8, BufferedImage.TYPE_INT_RGB, 0xFFFFFFFF), "dark")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(AT_GRID));
	}

	@Test
	void scaleUsesLanczosResampleOp() throws Exception {
		String source = Files.readString(Path.of("src/main/java/ivan/zelezinski/ascii/AsciiConverter.java"));
		assertTrue(source.contains("new ResampleOp(width, height, ResampleOp.FILTER_LANCZOS)"));
		assertTrue(source.contains(".filter(source, null)"));
		assertFalse(source.contains("VALUE_INTERPOLATION_BILINEAR"));
		assertFalse(source.contains("drawImage(source, 0, 0, width, height, null)"));
	}

	@Test
	void solidWhitePngDownscaleStaysAtGlyph() throws Exception {
		convert(solidPng(64, 64, BufferedImage.TYPE_INT_RGB, 0xFFFFFFFF), "dark")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(AT_GRID));
	}

	@Test
	void solidBlackPngDownscaleStaysSpaces() throws Exception {
		convert(solidPng(64, 64, BufferedImage.TYPE_INT_RGB, 0xFF000000), "dark")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(SPACE_GRID));
	}

	@Test
	void tinyWhitePngUsesLibraryFallbackAndStillConverts() throws Exception {
		convert(solidPng(2, 2, BufferedImage.TYPE_INT_RGB, 0xFFFFFFFF), "dark")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(AT_GRID));
	}

	@Test
	void horizontalStepPngStaysOnRamp() throws Exception {
		convert(horizontalStepPng(), "dark")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii", matchesPattern(rampGrid())));
	}

	private ResultActions convert(byte[] png, String background) throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "fixture.png", "image/png", png);
		return mockMvc.perform(multipart("/api/convert")
				.file(file)
				.param("width", "20")
				.param("background", background)
				.header("Accept-Language", "en"));
	}

	private static byte[] solidPng(int width, int height, int imageType, int rgb) throws Exception {
		BufferedImage image = new BufferedImage(width, height, imageType);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				image.setRGB(x, y, rgb);
			}
		}
		return writePng(image);
	}

	private static byte[] horizontalStepPng() throws Exception {
		BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				image.setRGB(x, y, x < image.getWidth() / 2 ? 0xFF000000 : 0xFFFFFFFF);
			}
		}
		return writePng(image);
	}

	private static byte[] writePng(BufferedImage image) throws Exception {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return output.toByteArray();
	}

	private static String rampGrid() {
		String glyphs = AsciiRamps.SHORT.replace("-", "") + "-";
		String line = "[" + glyphs + "]{20}";
		return "(" + line + "\\n){10}" + line;
	}

}
