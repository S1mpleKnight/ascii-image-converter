package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ExportApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void pngUploadExportsPngSheetWhenFormatOmitted() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		MvcResult result = mockMvc.perform(multipart("/api/export")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"white-ascii.png\""))
				.andReturn();

		byte[] body = result.getResponse().getContentAsByteArray();
		assertTrue(body.length > 8);
		assertArrayEquals(new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a}, slice(body, 8));
		BufferedImage image = ImageIO.read(new ByteArrayInputStream(body));
		assertEquals(Math.round(20 * 12 * 0.6), image.getWidth());
		assertEquals(Math.round(11 * 12 * 1.05), image.getHeight());
	}

	@Test
	void jpegUploadCanExportAsPngWhenFormatIsChosen() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.jpg",
				"image/jpeg",
				jpeg(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/export")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.param("format", "png")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, org.hamcrest.Matchers.containsString("white-ascii.png")));
	}

	@Test
	void unknownExportFormatReturnsProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/export")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.param("format", "svg")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid format"))
				.andExpect(jsonPath("$.detail").value("Format must be jpeg, png, gif, bmp, tiff, or webp."));
	}

	private static byte[] slice(byte[] bytes, int length) {
		byte[] slice = new byte[length];
		System.arraycopy(bytes, 0, slice, 0, length);
		return slice;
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
