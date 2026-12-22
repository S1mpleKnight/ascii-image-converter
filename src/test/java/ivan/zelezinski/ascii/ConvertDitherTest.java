package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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

@SpringBootTest
@AutoConfigureMockMvc
class ConvertDitherTest {

	private static final String MID_GRAY_DARK = String.join("\n",
			"+=+=+=+=+=+=+=+=+=+=",
			"=+=+=+=+=+=+=+=+=+=+",
			"+=+=+=+=+=+=+=+=+=+=",
			"=+=+=+=+=+=+=+=+=+=+",
			"+=+=+=+=+=+=+=+=+=+=",
			"=+=+=+=++=++=+=++=++",
			"+=+=++=+=+=+=++=+=+=",
			"=+=+=+=+=+=+=+=+=+=+",
			"+=+=+=+=+=+=+=+=+=+=",
			"=+=+=+=+=+=+=+=+=+=+",
			"+=+=+=+=+=+=+=+=+=+=");

	@Autowired
	private MockMvc mockMvc;

	@Test
	void solidWhitePngOnShortRampStaysAtSigns() throws Exception {
		assertEquals(flat(11, "@"), convert(png(8, 8, Color.WHITE), "dark", 11));
	}

	@Test
	void solidBlackPngOnShortRampStaysSpaces() throws Exception {
		assertEquals(flat(11, " "), convert(png(8, 8, Color.BLACK), "dark", 11));
	}

	@Test
	void solidWhitePngOnLightBackgroundStaysSpaces() throws Exception {
		assertEquals(flat(11, " "), convert(png(8, 8, Color.WHITE), "light", 11));
	}

	@Test
	void midGrayOnShortRampUsesTwoNeighborGlyphs() throws Exception {
		byte[] image = png(8, 8, new Color(128, 128, 128));
		String first = convert(image, "dark", 11);
		String second = convert(image, "dark", 11);
		assertEquals(MID_GRAY_DARK, first);
		assertEquals(first, second);
		assertTrue(first.indexOf('=') >= 0);
		assertTrue(first.indexOf('+') >= 0);
	}

	@Test
	void midGrayOnLightUsesInvertedTone() throws Exception {
		String swapped = MID_GRAY_DARK.replace('+', '\u0000').replace('=', '+').replace('\u0000', '=');
		String ascii = convert(png(8, 8, new Color(128, 128, 128)), "light", 11);
		assertEquals(swapped, ascii);
		assertEquals("", ascii.replace("=", "").replace("+", "").replace("\n", ""));
	}

	@Test
	void singleRowMidGrayFollowsLanczosRipple() throws Exception {
		assertEquals(
				"++#*=+#*++#*=+#*++#*",
				convert(png(20, 2, new Color(128, 128, 128)), "dark", 1));
	}

	@Test
	void exactRampLevelStaysOneGlyph() throws Exception {
		assertEquals(flat(11, "-"), convert(png(8, 8, new Color(85, 85, 85)), "dark", 11));
	}

	@Test
	void highGrayOnShortRampUsesTopTwoGlyphs() throws Exception {
		String ascii = convert(png(8, 8, new Color(240, 240, 240)), "dark", 11);
		assertEquals("%@%@%@%@%@%@%@%@%@%@", ascii.substring(0, ascii.indexOf('\n')));
		String glyphs = ascii.replace("\n", "");
		assertEquals(220, glyphs.length());
		assertTrue(glyphs.indexOf('%') >= 0);
		assertTrue(glyphs.indexOf('@') >= 0);
		for (int i = 0; i < glyphs.length(); i++) {
			char glyph = glyphs.charAt(i);
			assertTrue(glyph == '%' || glyph == '@');
		}
	}

	@Test
	void nearBlackClampKeepsFourthRow() throws Exception {
		String ascii = convert(png(8, 8, new Color(8, 8, 8)), "dark", 11);
		assertEquals(" .  . .  .   .  . . ", ascii.split("\n")[3]);
	}

	private String convert(byte[] image, String background, int height) throws Exception {
		String body = mockMvc.perform(multipart("/api/convert")
						.file(new MockMultipartFile("file", "frame.png", "image/png", image))
						.param("width", "20")
						.param("background", background)
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(height))
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.ascii");
	}

	private static String flat(int rows, String glyph) {
		return String.join("\n", Collections.nCopies(rows, glyph.repeat(20)));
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
