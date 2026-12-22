package ivan.zelezinski.ascii;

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
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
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
class ExportFormatsTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void jpegUploadDefaultsToJpegExport() throws Exception {
		assertDefaultExport("white.jpg", "image/jpeg", jpeg(8, 8, Color.WHITE), "image/jpeg", "white-ascii.jpg", "jpeg");
	}

	@Test
	void gifUploadDefaultsToSingleFrameGif() throws Exception {
		byte[] body = export("white.gif", "image/gif", gif(8, 8, Color.WHITE), null);
		assertEquals(ExportFormat.GIF, ImageFormat.detect(body).orElseThrow());
		assertEquals(1, frameCount(body, "gif"));
		assertReadable(body);
	}

	@Test
	void bmpUploadDefaultsToBmpExport() throws Exception {
		assertDefaultExport("white.bmp", "image/bmp", bmp(8, 8, Color.WHITE), "image/bmp", "white-ascii.bmp", "bmp");
	}

	@Test
	void tiffUploadDefaultsToTiffExport() throws Exception {
		assertDefaultExport("white.tiff", "image/tiff", tiff(8, 8, Color.WHITE), "image/tiff", "white-ascii.tiff", "tiff");
	}

	@Test
	void webpUploadDefaultsToWebpExport() throws Exception {
		byte[] uploaded = webp(8, 8, Color.WHITE);
		assertEquals(ExportFormat.WEBP, ImageFormat.detect(uploaded).orElseThrow());
		byte[] body = export("white.webp", "image/webp", uploaded, null);
		assertEquals(ExportFormat.WEBP, ImageFormat.detect(body).orElseThrow());
		assertReadable(body);
	}

	@Test
	void pngUploadCanExportAsWebpWithoutFallingBackToPng() throws Exception {
		byte[] body = export("white.png", "image/png", png(8, 8, Color.WHITE), "webp");
		assertEquals(ExportFormat.WEBP, ImageFormat.detect(body).orElseThrow());
		assertReadable(body);
	}

	@Test
	void unknownFormatReturnsRussianProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", "white.png", "image/png", png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/export")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.param("format", "heic")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Некорректный формат"))
				.andExpect(jsonPath("$.detail").value("Формат должен быть jpeg, png, gif, bmp, tiff или webp."));
	}

	private void assertDefaultExport(
			String filename,
			String contentType,
			byte[] uploaded,
			String expectedType,
			String downloadName,
			String imageIoName) throws Exception {
		MvcResult result = mockMvc.perform(multipart("/api/export")
						.file(new MockMultipartFile("file", filename, contentType, uploaded))
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(content().contentType(expectedType))
				.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + downloadName + "\""))
				.andReturn();
		assertReadable(result.getResponse().getContentAsByteArray());
		assertTrue(ImageIO.getImageReadersByFormatName(imageIoName).hasNext()
				|| ImageIO.read(new ByteArrayInputStream(result.getResponse().getContentAsByteArray())) != null);
	}

	private byte[] export(String filename, String contentType, byte[] uploaded, String format) throws Exception {
		var request = multipart("/api/export")
				.file(new MockMultipartFile("file", filename, contentType, uploaded))
				.param("width", "20")
				.param("background", "dark")
				.header("Accept-Language", "en");
		if (format != null) {
			request.param("format", format);
		}
		return mockMvc.perform(request)
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsByteArray();
	}

	private static void assertReadable(byte[] body) throws Exception {
		BufferedImage image = ImageIO.read(new ByteArrayInputStream(body));
		assertTrue(image != null && image.getWidth() > 0 && image.getHeight() > 0);
	}

	private static int frameCount(byte[] body, String format) throws Exception {
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format);
		ImageReader reader = readers.next();
		try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(body))) {
			reader.setInput(input, false, false);
			return reader.getNumImages(true);
		} finally {
			reader.dispose();
		}
	}

	private static byte[] png(int width, int height, Color color) throws Exception {
		return write(width, height, color, "png");
	}

	private static byte[] jpeg(int width, int height, Color color) throws Exception {
		return write(width, height, color, "jpg");
	}

	private static byte[] gif(int width, int height, Color color) throws Exception {
		return write(width, height, color, "gif");
	}

	private static byte[] bmp(int width, int height, Color color) throws Exception {
		return write(width, height, color, "bmp");
	}

	private static byte[] tiff(int width, int height, Color color) throws Exception {
		return write(width, height, color, "tiff");
	}

	private static byte[] webp(int width, int height, Color color) throws Exception {
		ImageIO.scanForPlugins();
		BufferedImage image = solid(width, height, color);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "webp", output)) {
			throw new IllegalStateException("Test WebP writer is missing");
		}
		return output.toByteArray();
	}

	private static byte[] write(int width, int height, Color color, String format) throws Exception {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		if (!ImageIO.write(solid(width, height, color), format, output)) {
			throw new IllegalStateException("No writer for " + format);
		}
		return output.toByteArray();
	}

	private static BufferedImage solid(int width, int height, Color color) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.dispose();
		return image;
	}

}
