package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertExifOrientationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void jpegOrientation6SwapsGridToPortrait() throws Exception {
		MvcResult result = post(jpegWithExifOrientation(6), "photo.jpg", "image/jpeg");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(23).match(result);
		assertWhiteTopBlackBottom(ascii(result));
	}

	@Test
	void tiffOrientation6SwapsGridToPortrait() throws Exception {
		MvcResult result = post(tiffWithRotate270(), "photo.tif", "image/tiff");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(23).match(result);
		assertWhiteTopBlackBottom(ascii(result));
	}

	@Test
	void jpegOrientation9StaysLandscapeWithoutError() throws Exception {
		MvcResult result = post(jpegWithExifOrientation(9), "photo.jpg", "image/jpeg");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(6).match(result);
		jsonPath("$.title").doesNotExist().match(result);
	}

	@Test
	void tiffWithoutOrientationKeepsStoredSides() throws Exception {
		MvcResult result = post(tiffWithoutOrientation(), "photo.tif", "image/tiff");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(6).match(result);
	}

	private MvcResult post(byte[] bytes, String filename, String contentType) throws Exception {
		MockMultipartFile file = new MockMultipartFile("file", filename, contentType, bytes);
		return mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andReturn();
	}

	private static String ascii(MvcResult result) throws Exception {
		String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
		return (String) JsonParserFactory.getJsonParser().parseMap(body).get("ascii");
	}

	private static void assertWhiteTopBlackBottom(String ascii) {
		String[] lines = ascii.split("\n", -1);
		assertEquals(23, lines.length);
		assertEquals("@".repeat(20), lines[0]);
		assertEquals(" ".repeat(20), lines[22]);
	}

	private static byte[] jpegWithExifOrientation(int orientation) throws IOException {
		byte[] encoded = writeJpeg(splitBlackAndWhite());
		if ((encoded[0] & 0xff) != 0xff || (encoded[1] & 0xff) != 0xd8) {
			throw new IOException("JPEG fixture does not start with SOI");
		}
		byte[] tiff = exifTiff(orientation);
		int length = 2 + 6 + tiff.length;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(encoded, 0, 2);
		out.write(0xff);
		out.write(0xe1);
		out.write((length >> 8) & 0xff);
		out.write(length & 0xff);
		out.write("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
		out.write(tiff);
		out.write(encoded, 2, encoded.length - 2);
		return out.toByteArray();
	}

	private static byte[] exifTiff(int orientation) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DataOutputStream data = new DataOutputStream(bytes)) {
			data.writeBytes("MM");
			data.writeShort(42);
			data.writeInt(8);
			data.writeShort(1);
			data.writeShort(0x0112);
			data.writeShort(3);
			data.writeInt(1);
			data.writeShort(orientation);
			data.writeShort(0);
			data.writeInt(0);
		}
		return bytes.toByteArray();
	}

	private static byte[] tiffWithRotate270() throws IOException {
		BufferedImage image = splitBlackAndWhite();
		Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("TIFF");
		if (!writers.hasNext()) {
			throw new IOException("No TIFF writer");
		}
		ImageWriter writer = writers.next();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
			writer.setOutput(stream);
			ImageWriteParam param = writer.getDefaultWriteParam();
			IIOMetadata metadata = writer.getDefaultImageMetadata(new ImageTypeSpecifier(image), param);
			IIOMetadataNode root = new IIOMetadataNode("javax_imageio_1.0");
			IIOMetadataNode dimension = new IIOMetadataNode("Dimension");
			IIOMetadataNode orientation = new IIOMetadataNode("ImageOrientation");
			orientation.setAttribute("value", "Rotate270");
			dimension.appendChild(orientation);
			root.appendChild(dimension);
			metadata.mergeTree("javax_imageio_1.0", root);
			writer.write(null, new IIOImage(image, null, metadata), param);
		} finally {
			writer.dispose();
		}
		return out.toByteArray();
	}

	private static byte[] tiffWithoutOrientation() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!ImageIO.write(splitBlackAndWhite(), "TIFF", out)) {
			throw new IOException("No TIFF writer");
		}
		return out.toByteArray();
	}

	private static byte[] writeJpeg(BufferedImage image) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "jpg", out)) {
			throw new IOException("No JPEG writer");
		}
		return out.toByteArray();
	}

	private static BufferedImage splitBlackAndWhite() {
		BufferedImage image = new BufferedImage(16, 8, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, 8, 8);
		graphics.setColor(Color.BLACK);
		graphics.fillRect(8, 0, 8, 8);
		graphics.dispose();
		return image;
	}

}
