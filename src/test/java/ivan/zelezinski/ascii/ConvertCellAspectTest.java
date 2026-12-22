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

@SpringBootTest
@AutoConfigureMockMvc
class ConvertCellAspectTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void squarePngUsesIbmPlexMonoCellAspect() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", Collections.nCopies(11, "@".repeat(20)))));
	}

	@Test
	void defaultWidthSquareUsesIbmPlexMonoCellAspect() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(100))
				.andExpect(jsonPath("$.height").value(57))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", Collections.nCopies(57, "@".repeat(100)))));
	}

	@Test
	void landscapePngUsesIbmPlexMonoCellAspect() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"wide.png",
				"image/png",
				png(16, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(6))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", Collections.nCopies(6, "@".repeat(20)))));
	}

	@Test
	void portraitEightByFifteenAtWidth400StaysAtCap() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"portrait.png",
				"image/png",
				png(8, 15, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "400")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(400))
				.andExpect(jsonPath("$.height").value(400))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", Collections.nCopies(400, "@".repeat(400)))));
	}

	@Test
	void widePngKeepsHeightAtLeastOne() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"wide.png",
				"image/png",
				png(400, 1, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(1))
				.andExpect(jsonPath("$.ascii").value("@".repeat(20)));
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
