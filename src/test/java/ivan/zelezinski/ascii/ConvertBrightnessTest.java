package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
class ConvertBrightnessTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void brightnessShortRampMidGrayIsPlus() throws Exception {
		String ascii = convert(png(8, 8, new Color(128, 128, 128)), "short");
		assertEquals(flat(11, "+"), ascii);
		assertTrue(ascii.indexOf('=') < 0);
	}

	@Test
	void brightnessLongRampWhiteIsDollar() throws Exception {
		String ascii = convert(png(8, 8, Color.WHITE), "long");
		assertEquals(flat(11, "$"), ascii);
	}

	private String convert(byte[] image, String ramp) throws Exception {
		String body = mockMvc.perform(multipart("/api/convert")
						.file(new MockMultipartFile("file", "frame.png", "image/png", image))
						.param("width", "20")
						.param("background", "dark")
						.param("ramp", ramp)
						.param("algorithm", "brightness")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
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
