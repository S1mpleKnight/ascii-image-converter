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
import java.util.Collections;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import javax.imageio.ImageIO;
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
class ConvertPngTextChunkTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void pngWithLargeAndManyTextChunksConverts() throws Exception {
		MvcResult result = post(pngWithTextChunks(), "notes.png", "image/png");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(11).match(result);
		jsonPath("$.ascii").value(whiteSquareAscii()).match(result);
	}

	@Test
	void normalPngConverts() throws Exception {
		MvcResult result = post(png(8, 8, Color.WHITE), "white.png", "image/png");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(11).match(result);
		jsonPath("$.ascii").value(whiteSquareAscii()).match(result);
	}

	@Test
	void jpegWithExifOrientationStillConverts() throws Exception {
		MvcResult result = post(jpegWithExifOrientation(6), "photo.jpg", "image/jpeg");
		status().isOk().match(result);
		jsonPath("$.width").value(20).match(result);
		jsonPath("$.height").value(23).match(result);
		assertWhiteTopBlackBottom(ascii(result));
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

	private static String whiteSquareAscii() {
		return String.join("\n", Collections.nCopies(11, "@".repeat(20)));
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

	private static byte[] pngWithTextChunks() throws Exception {
		byte[] png = png(8, 8, Color.WHITE);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(png, 0, 33);
		byte[] largeText = "x".repeat(32 * 1024).getBytes(StandardCharsets.ISO_8859_1);
		for (int i = 0; i < 24; i++) {
			writeChunk(out, "tEXt", tEXt("Comment" + i, largeText));
		}
		byte[] inflated = "z".repeat(200 * 1024).getBytes(StandardCharsets.ISO_8859_1);
		for (int i = 0; i < 8; i++) {
			writeChunk(out, "zTXt", zTXt("Zip" + i, inflated));
			writeChunk(out, "iTXt", iTXt("Intl" + i, inflated, true));
			writeChunk(out, "iTXt", iTXt("Plain" + i, largeText, false));
		}
		out.write(png, 33, png.length - 33);
		return out.toByteArray();
	}

	private static byte[] tEXt(String keyword, byte[] text) throws IOException {
		ByteArrayOutputStream data = new ByteArrayOutputStream();
		data.write(keyword.getBytes(StandardCharsets.ISO_8859_1));
		data.write(0);
		data.write(text);
		return data.toByteArray();
	}

	private static byte[] zTXt(String keyword, byte[] text) throws IOException {
		ByteArrayOutputStream data = new ByteArrayOutputStream();
		data.write(keyword.getBytes(StandardCharsets.ISO_8859_1));
		data.write(0);
		data.write(0);
		data.write(deflate(text));
		return data.toByteArray();
	}

	private static byte[] iTXt(String keyword, byte[] text, boolean compressed) throws IOException {
		ByteArrayOutputStream data = new ByteArrayOutputStream();
		data.write(keyword.getBytes(StandardCharsets.ISO_8859_1));
		data.write(0);
		data.write(compressed ? 1 : 0);
		data.write(0);
		data.write(0);
		data.write(0);
		data.write(compressed ? deflate(text) : text);
		return data.toByteArray();
	}

	private static byte[] deflate(byte[] text) {
		Deflater deflater = new Deflater();
		deflater.setInput(text);
		deflater.finish();
		ByteArrayOutputStream compressed = new ByteArrayOutputStream();
		byte[] buffer = new byte[1024];
		while (!deflater.finished()) {
			int length = deflater.deflate(buffer);
			compressed.write(buffer, 0, length);
		}
		deflater.end();
		return compressed.toByteArray();
	}

	private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
		DataOutputStream chunk = new DataOutputStream(out);
		chunk.writeInt(data.length);
		byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
		chunk.write(typeBytes);
		chunk.write(data);
		CRC32 crc = new CRC32();
		crc.update(typeBytes);
		crc.update(data);
		chunk.writeInt((int) crc.getValue());
	}

	private static byte[] png(int width, int height, Color color) throws Exception {
		return write(width, height, color, "png");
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
