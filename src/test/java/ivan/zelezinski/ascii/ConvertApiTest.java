package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void whiteJpegOnDarkBackgroundConverts() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.jpg",
				"image/jpeg",
				jpeg(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", java.util.Collections.nCopies(11, "@".repeat(20)))));
	}

	@Test
	void tallThinPngCapsAsciiHeight() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"tall.png",
				"image/png",
				png(1, 500, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(400))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", java.util.Collections.nCopies(400, "@".repeat(20)))));
	}

	@Test
	void oversizedPngHeaderWithoutRasterReturnsImageTooLargeProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"bomb.png",
				"image/png",
				pngHeaderOnly(8193, 1));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.status").value(413))
				.andExpect(jsonPath("$.title").value("Image too large"))
				.andExpect(jsonPath("$.detail").value("The decoded image must be at most 8192 pixels on a side and 16777216 pixels in total."));
	}

	@Test
	void oversizedPngReturnsImageTooLargeProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"wide.png",
				"image/png",
				png(8193, 1, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.status").value(413))
				.andExpect(jsonPath("$.title").value("Image too large"))
				.andExpect(jsonPath("$.detail").value("The decoded image must be at most 8192 pixels on a side and 16777216 pixels in total."));
	}

	@Test
	void oversizedPngReturnsRussianImageTooLargeProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"wide.png",
				"image/png",
				png(8193, 1, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.status").value(413))
				.andExpect(jsonPath("$.title").value("Изображение слишком большое"))
				.andExpect(jsonPath("$.detail").value("Растр должен быть не больше 8192 пикселей по стороне и не больше 16777216 пикселей."));
	}

	@Test
	void bmpLargerThanTenMegabytesConverts() throws Exception {
		byte[] bytes = bmp(2000, 2000, Color.WHITE);
		assertTrue(bytes.length > 10 * 1024 * 1024);
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"wide.bmp",
				"image/bmp",
				bytes);

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11));
	}

	@Test
	void truncatedPngReturnsUnreadableProblemDetails() throws Exception {
		byte[] truncatedPng = new byte[] {
				(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a,
				0x00, 0x00, 0x00, 0x00
		};
		MockMultipartFile file = new MockMultipartFile("file", "broken.png", "image/png", truncatedPng);

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.status").value(422))
				.andExpect(jsonPath("$.title").value("Unreadable image"))
				.andExpect(jsonPath("$.detail").value("The file looks like an image, but the raster could not be read."));
	}

	@Test
	void convertAllowsLocalFrontendOrigin() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en")
						.header("Origin", "http://localhost:5173"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
	}

	@Test
	void svgFileReturnsUnsupportedProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"icon.svg",
				"image/svg+xml",
				"<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>".getBytes(java.nio.charset.StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.title").value("SVG is not supported"))
				.andExpect(jsonPath("$.detail").value("Upload a JPEG, PNG, GIF, BMP, TIFF, or WebP image."));
	}

	@Test
	void heicFileAsksToSaveAsJpeg() throws Exception {
		byte[] heic = new byte[] {
				0x00, 0x00, 0x00, 0x18,
				'f', 't', 'y', 'p',
				'h', 'e', 'i', 'c',
				0x00, 0x00, 0x00, 0x00,
				'h', 'e', 'i', 'c'
		};
		MockMultipartFile file = new MockMultipartFile("file", "photo.heic", "image/heic", heic);

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.title").value("HEIC or AVIF is not supported"))
				.andExpect(jsonPath("$.detail").value("Save the image as JPEG and upload it again."));
	}

	@Test
	void textFileReturnsUnsupportedTypeProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"notes.txt",
				"text/plain",
				"not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.status").value(415))
				.andExpect(jsonPath("$.title").value("Unsupported image"))
				.andExpect(jsonPath("$.detail").value("Use JPEG, PNG, GIF, BMP, TIFF, or WebP."));
	}

	@Test
	void unknownBackgroundReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "blue")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid background"))
				.andExpect(jsonPath("$.detail").value("Background must be dark or light."));
	}

	@Test
	void widthBelowRangeReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "19")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid width"))
				.andExpect(jsonPath("$.detail").value("Width must be an integer from 20 to 400."));
	}

	@Test
	void missingFileReturnsRussianProblemDetails() throws Exception {
		mockMvc.perform(multipart("/api/convert")
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Нет изображения"))
				.andExpect(jsonPath("$.detail").value("Выберите файл изображения и отправьте его в части file."));
	}

	@Test
	void missingFileReturnsEnglishProblemDetails() throws Exception {
		mockMvc.perform(multipart("/api/convert")
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Missing image"))
				.andExpect(jsonPath("$.detail").value("Choose an image file and send it as the file part."));
	}

	@Test
	void blackSquareOnLightBackgroundBecomesAtSigns() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"black.png",
				"image/png",
				png(8, 8, Color.BLACK));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(11, "@".repeat(20)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "light")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	@Test
	void nonIntegerWidthReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "abc")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid width"))
				.andExpect(jsonPath("$.detail").value("Width must be an integer from 20 to 400."));
	}

	@Test
	void unknownBackgroundReturnsRussianProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "blue")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Некорректный фон"))
				.andExpect(jsonPath("$.detail").value("Фон должен быть dark или light."));
	}

	@Test
	void omittedWidthAndBackgroundUseDefaults() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(57, "@".repeat(100)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(100))
				.andExpect(jsonPath("$.height").value(57))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	@Test
	void widthAboveRangeReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "401")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid width"))
				.andExpect(jsonPath("$.detail").value("Width must be an integer from 20 to 400."));
	}

	@Test
	void nonIntegerWidthReturnsRussianProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "abc")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Некорректная ширина"))
				.andExpect(jsonPath("$.detail").value("Ширина должна быть целым числом от 20 до 400."));
	}

	@Test
	void omittedWidthDefaultsTo100() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(57, "@".repeat(100)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(100))
				.andExpect(jsonPath("$.height").value(57))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	@Test
	void omittedBackgroundDefaultsToDark() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(11, "@".repeat(20)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	@Test
	void widthFourHundredConvertsSquareToProportionalHeight() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "400")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(400))
				.andExpect(jsonPath("$.height").value(229))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", java.util.Collections.nCopies(229, "@".repeat(400)))));
	}

	@Test
	void omittedHeightKeepsAutomaticProportionalHeight() throws Exception {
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
				.andExpect(jsonPath("$.height").value(11));
	}

	@Test
	void heightEqualToProportionalConverts() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("height", "11")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", java.util.Collections.nCopies(11, "@".repeat(20)))));
	}

	@Test
	void heightAboveProportionalConvertsTallerGrid() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("height", "15")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(15))
				.andExpect(jsonPath("$.ascii").value(String.join("\n", java.util.Collections.nCopies(15, "@".repeat(20)))));
	}

	@Test
	void heightBelowProportionalReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("height", "10")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid height"))
				.andExpect(jsonPath("$.detail").value(
						"Height must be an integer from the proportional height of this image up to 400."));
	}

	@Test
	void heightBelowProportionalReturnsRussianProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("height", "10")
						.param("background", "dark")
						.header("Accept-Language", "ru"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Некорректная высота"))
				.andExpect(jsonPath("$.detail").value(
						"Высота должна быть целым числом не меньше пропорциональной высоты этого изображения и не больше 400."));
	}

	@Test
	void heightAboveRangeReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("height", "401")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid height"))
				.andExpect(jsonPath("$.detail").value(
						"Height must be an integer from the proportional height of this image up to 400."));
	}

	@Test
	void nonIntegerHeightReturnsEnglishProblemDetails() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("height", "abc")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.title").value("Invalid height"))
				.andExpect(jsonPath("$.detail").value(
						"Height must be an integer from the proportional height of this image up to 400."));
	}

	@Test
	void portraitAtWidthFourHundredKeepsProportionalHeight() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"portrait.png",
				"image/png",
				png(8, 16, Color.WHITE));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "400")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(400))
				.andExpect(jsonPath("$.height").value(400));
	}

	@Test
	void whiteSquareOnDarkBackgroundBecomesAtSigns() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"white.png",
				"image/png",
				png(8, 8, Color.WHITE));

		String expectedAscii = String.join("\n", java.util.Collections.nCopies(11, "@".repeat(20)));

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").value(expectedAscii));
	}

	private static byte[] pngHeaderOnly(int width, int height) throws Exception {
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		DataOutputStream output = new DataOutputStream(png);
		output.write(new byte[] {
				(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
		});
		ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
		DataOutputStream header = new DataOutputStream(ihdr);
		header.writeInt(width);
		header.writeInt(height);
		header.writeByte(8);
		header.writeByte(2);
		header.writeByte(0);
		header.writeByte(0);
		header.writeByte(0);
		byte[] ihdrBytes = ihdr.toByteArray();
		output.writeInt(ihdrBytes.length);
		output.write("IHDR".getBytes(StandardCharsets.US_ASCII));
		output.write(ihdrBytes);
		CRC32 crc = new CRC32();
		crc.update("IHDR".getBytes(StandardCharsets.US_ASCII));
		crc.update(ihdrBytes);
		output.writeInt((int) crc.getValue());
		output.flush();
		return png.toByteArray();
	}

	private static byte[] png(int width, int height, Color color) throws Exception {
		return write(width, height, color, "png");
	}

	private static byte[] jpeg(int width, int height, Color color) throws Exception {
		return write(width, height, color, "jpg");
	}

	private static byte[] bmp(int width, int height, Color color) throws Exception {
		return write(width, height, color, "bmp");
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
