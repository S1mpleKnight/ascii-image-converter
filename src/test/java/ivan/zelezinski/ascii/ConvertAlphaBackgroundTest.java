package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
class ConvertAlphaBackgroundTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void transparentPngOnLightBackgroundBecomesSpaces() throws Exception {
		convertAscii(argbPng(0x00000000), "light", String.join("\n",
				" .  .  .  .  .  .  .",
				"  .  .  .  .  .  .  ",
				".  .  .  .  .  .  . ",
				" .  .  .  .  .  .  .",
				"  .  .  .  .  .  .  ",
				".  .  . . . .  . . .",
				" .  . .   .  . .    ",
				"  . .  . .  .   . . ",
				".  .  .   .  . .  . ",
				" .  .  . . .  . .  .",
				"  .  .  .   .    .  "));
	}

	@Test
	void transparentPngOnDarkBackgroundStaysSpaces() throws Exception {
		convert(argbPng(0x00000000), "dark", " ");
	}

	@Test
	void semiTransparentRedOnLightUsesSheetMatte() throws Exception {
		convertAscii(argbPng(0x80FF0000), "light", String.join("\n",
				"--=--=--=--=--=--=--",
				"=--=--=--=--=--=--=-",
				"-=--=--=--=--=--=--=",
				"--=--=--=--=--=--=--",
				"=--=--=--=--=--=--=-",
				"-=--=--=--=--=--=--=",
				"--=--=--=--=--=--=--",
				"=--=--=--=--=--=--=-",
				"-=--=--=--=--=--=--=",
				"--=--=--=--=--=--=--",
				"=--=--=--=-=-=-=--=-"));
	}

	@Test
	void semiTransparentRedOnDarkUsesBlackMatte() throws Exception {
		convertAscii(argbPng(0x80FF0000), "dark", String.join("\n",
				".:..:..:..:..:..:..:",
				"..:..:..:..:..:..:..",
				":..:..:..:..:..:..:.",
				".:..:..:..:..:..:..:",
				"..:..:..:..:..:..:..",
				":..:..:..:..:..:..:.",
				".:..:.:.:.:..:.:.:.:",
				"..:..:...:.:..:.....",
				":..:..:.:...:..:.::.",
				".:..:..:..:..:..:..:",
				"..:..:..:..:..:..:.."));
	}

	@Test
	void transparentRedRgbOnDarkStaysSpaces() throws Exception {
		convert(argbPng(0x00FF0000), "dark", " ");
	}

	@Test
	void partialGrayOnLightUsesSheetGrayNotWhite() throws Exception {
		convertAscii(argbPng(0x33CDCDCD), "light", String.join("\n",
				". .. .. .. .. .. .. ",
				".. .. .. .. .. .. ..",
				" .. .. .. .. .. .. .",
				". .. . . . . . . . .",
				".. . .. ... ... ... ",
				" . .. .. . .. .. . .",
				"... .. .. . . . .. .",
				" . . .. .... ... .. ",
				". ... . .  .. . . ..",
				".. . ... .. .. ... .",
				" .. . . .. . .. . . "));
	}

	@Test
	void opaqueWhitePngOnLightBackgroundStaysSpaces() throws Exception {
		convert(opaqueWhitePng(), "light", " ");
	}

	private void convert(byte[] png, String background, String glyph) throws Exception {
		convertAscii(png, background, String.join("\n", Collections.nCopies(11, glyph.repeat(20))));
	}

	private void convertAscii(byte[] png, String background, String ascii) throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "alpha.png", "image/png", png);

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", background)
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(ascii));
	}

	private static byte[] argbPng(int pixel) throws IOException {
		BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				image.setRGB(x, y, pixel);
			}
		}
		byte[] png = writePng(image);
		assertRoundTrip(png, pixel);
		return png;
	}

	private static byte[] opaqueWhitePng() throws IOException {
		BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		try {
			graphics.setColor(Color.WHITE);
			graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
		} finally {
			graphics.dispose();
		}
		byte[] png = writePng(image);
		assertRoundTrip(png, 0xFFFFFFFF);
		return png;
	}

	private static byte[] writePng(BufferedImage image) throws IOException {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "png", output)) {
			throw new IOException("PNG writer is missing");
		}
		return output.toByteArray();
	}

	private static void assertRoundTrip(byte[] png, int pixel) throws IOException {
		try (ByteArrayInputStream input = new ByteArrayInputStream(png)) {
			BufferedImage readBack = ImageIO.read(input);
			assertEquals(pixel, readBack.getRGB(0, 0), "PNG round-trip dropped the source pixel");
		}
	}

}
