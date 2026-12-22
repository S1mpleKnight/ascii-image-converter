package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
class ConvertBrailleTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void brailleWhiteOnDarkIsFullCell() throws Exception {
		assertEquals(flat("\u28FF"), convert(png(8, 8, Color.WHITE), "dark", "short"));
	}

	@Test
	void brailleBlackOnDarkIsBlankPattern() throws Exception {
		assertEquals(flat("\u2800"), convert(png(8, 8, Color.BLACK), "dark", "short"));
	}

	@Test
	void brailleWhiteOnLightIsBlankPattern() throws Exception {
		assertEquals(flat("\u2800"), convert(png(8, 8, Color.WHITE), "light", "short"));
	}

	@Test
	void brailleWidthCountsTextCells() throws Exception {
		String body = mockMvc.perform(multipart("/api/convert")
						.file(new MockMultipartFile("file", "frame.png", "image/png", png(8, 8, Color.WHITE)))
						.param("width", "20")
						.param("background", "dark")
						.param("algorithm", "braille")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andReturn()
				.getResponse()
				.getContentAsString();
		String ascii = JsonPath.read(body, "$.ascii");
		for (String line : ascii.split("\n", -1)) {
			assertEquals(20, line.codePointCount(0, line.length()));
		}
	}

	@Test
	void brailleIgnoresRamp() throws Exception {
		byte[] image = png(8, 8, Color.WHITE);
		assertEquals(convert(image, "dark", "short"), convert(image, "dark", "long"));
	}

	private String convert(byte[] image, String background, String ramp) throws Exception {
		String body = mockMvc.perform(multipart("/api/convert")
						.file(new MockMultipartFile("file", "frame.png", "image/png", image))
						.param("width", "20")
						.param("background", background)
						.param("ramp", ramp)
						.param("algorithm", "braille")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.ascii");
	}

	private static String flat(String glyph) {
		return String.join("\n", Collections.nCopies(11, glyph.repeat(20)));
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
