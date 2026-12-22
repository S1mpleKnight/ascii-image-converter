package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.concurrent.TimeUnit;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class WebpEncoder {

	private final String ffmpegCommand;
	private final Boolean ffmpegReady;

	public WebpEncoder(@Value("${ascii.export.ffmpeg:ffmpeg}") String ffmpegCommand) {
		this.ffmpegCommand = ffmpegCommand;
		this.ffmpegReady = probeFfmpeg(ffmpegCommand);
		ImageIO.scanForPlugins();
	}

	public byte[] encode(BufferedImage image) {
		if (Boolean.TRUE.equals(ffmpegReady)) {
			try {
				return encodeWithFfmpeg(image);
			} catch (IOException | InterruptedException | RuntimeException ex) {
				if (ex instanceof InterruptedException) {
					Thread.currentThread().interrupt();
				}
				return encodeWithImageIo(image);
			}
		}
		return encodeWithImageIo(image);
	}

	private byte[] encodeWithFfmpeg(BufferedImage image) throws IOException, InterruptedException {
		Path directory = Files.createTempDirectory("ascii-webp-");
		Path png = directory.resolve("sheet.png");
		Path webp = directory.resolve("sheet.webp");
		try {
			if (!ImageIO.write(image, "png", png.toFile())) {
				throw new WebpEncodeException("PNG temp file for WebP encode could not be written");
			}
			Process process = new ProcessBuilder(
					ffmpegCommand,
					"-hide_banner",
					"-loglevel",
					"error",
					"-y",
					"-i",
					png.toAbsolutePath().toString(),
					"-c:v",
					"libwebp",
					"-lossless",
					"1",
					webp.toAbsolutePath().toString())
					.redirectErrorStream(true)
					.start();
			boolean finished = process.waitFor(30, TimeUnit.SECONDS);
			if (!finished) {
				process.destroyForcibly();
				throw new WebpEncodeException("FFmpeg WebP encode timed out");
			}
			if (process.exitValue() != 0 || !Files.isRegularFile(webp)) {
				String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
				throw new WebpEncodeException("FFmpeg WebP encode failed: " + output.strip());
			}
			byte[] bytes = Files.readAllBytes(webp);
			requireWebp(bytes);
			return bytes;
		} finally {
			Files.deleteIfExists(webp);
			Files.deleteIfExists(png);
			Files.deleteIfExists(directory);
		}
	}

	private static byte[] encodeWithImageIo(BufferedImage image) {
		ImageIO.scanForPlugins();
		Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("webp");
		if (!writers.hasNext()) {
			throw new WebpEncodeException(
					"WebP encoder is missing. Install FFmpeg with libwebp, or keep sober-imageio-webp on the classpath.");
		}
		ImageWriter writer = writers.next();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
			writer.setOutput(stream);
			ImageWriteParam param = writer.getDefaultWriteParam();
			writer.write(null, new IIOImage(image, null, null), param);
		} catch (IOException ex) {
			throw new WebpEncodeException("WebP image could not be encoded", ex);
		} finally {
			writer.dispose();
		}
		byte[] bytes = output.toByteArray();
		requireWebp(bytes);
		return bytes;
	}

	private static void requireWebp(byte[] bytes) {
		if (ImageFormat.detect(bytes).filter(ExportFormat.WEBP::equals).isEmpty()) {
			throw new WebpEncodeException("WebP encoder did not return a WebP file");
		}
	}

	private static boolean probeFfmpeg(String command) {
		try {
			Process process = new ProcessBuilder(command, "-hide_banner", "-encoders")
					.redirectErrorStream(true)
					.start();
			boolean finished = process.waitFor(8, TimeUnit.SECONDS);
			if (!finished) {
				process.destroyForcibly();
				return false;
			}
			String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			return process.exitValue() == 0 && output.contains("libwebp");
		} catch (IOException | InterruptedException ex) {
			if (ex instanceof InterruptedException) {
				Thread.currentThread().interrupt();
			}
			return false;
		}
	}
}
