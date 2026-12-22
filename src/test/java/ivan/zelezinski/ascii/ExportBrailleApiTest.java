package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ExportBrailleApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void brailleExportDrawsCascadiaDotsAtMeasuredCellWidth() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		MvcResult result = mockMvc.perform(multipart("/api/export")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.param("algorithm", "braille")
						.param("format", "png")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"))
				.andReturn();

		BufferedImage image = ImageIO.read(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()));
		assertEquals(Math.round(20 * 12 * (1200.0 / 2048.0)), image.getWidth());
		assertEquals(Math.round(11 * 12 * 1.05), image.getHeight());
		assertTrue(hasLightInk(image), "Braille export should contain light glyph pixels");
		assertTrue(cascadiaCanDrawFullBrailleCell());
	}

	private static boolean hasLightInk(BufferedImage image) {
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if ((image.getRGB(x, y) & 0xffffff) != 0) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean cascadiaCanDrawFullBrailleCell() throws Exception {
		try (InputStream input = ExportBrailleApiTest.class.getResourceAsStream("/fonts/CascadiaMono-Regular.ttf")) {
			Font font = Font.createFont(Font.TRUETYPE_FONT, input);
			return font.canDisplay('\u28FF') && font.canDisplay('\u2800');
		}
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
