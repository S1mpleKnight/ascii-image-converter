package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.batik.transcoder.SVGAbstractTranscoder;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.springframework.stereotype.Component;

@Component
public class SvgRasterizer {

	static final int TIMEOUT_SECONDS = 5;

	private final ExecutorService executor = Executors.newThreadPerTaskExecutor(
			Thread.ofVirtual().name("svg-raster-", 0).factory());

	public BufferedImage rasterize(byte[] svgBytes) {
		SvgXmlGuard.inspect(svgBytes);
		Future<BufferedImage> future = executor.submit(() -> transcode(svgBytes));
		try {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (TimeoutException ex) {
			future.cancel(true);
			throw new UnreadableImageException(ex);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			future.cancel(true);
			throw new UnreadableImageException(ex);
		} catch (ExecutionException ex) {
			throw unwrap(ex);
		}
	}

	private static BufferedImage transcode(byte[] svgBytes) {
		SvgBufferedImageTranscoder transcoder = new SvgBufferedImageTranscoder();
		transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_ALLOW_EXTERNAL_RESOURCES, Boolean.FALSE);
		transcoder.addTranscodingHint(SVGAbstractTranscoder.KEY_EXECUTE_ONLOAD, Boolean.FALSE);
		transcoder.addTranscodingHint(
				SVGAbstractTranscoder.KEY_MAX_WIDTH, (float) AsciiConverter.MAX_SOURCE_SIDE);
		transcoder.addTranscodingHint(
				SVGAbstractTranscoder.KEY_MAX_HEIGHT, (float) AsciiConverter.MAX_SOURCE_SIDE);
		try {
			transcoder.transcode(new TranscoderInput(new ByteArrayInputStream(svgBytes)), null);
		} catch (TranscoderException ex) {
			throw unwrapTranscoder(ex);
		}
		BufferedImage image = transcoder.image();
		if (image == null) {
			throw new UnreadableImageException(new IOException("SVG could not be rasterized"));
		}
		return image;
	}

	private static RuntimeException unwrap(ExecutionException ex) {
		Throwable cause = ex.getCause();
		if (cause instanceof ImageTooLargeException tooLarge) {
			return tooLarge;
		}
		if (cause instanceof UnreadableImageException unreadable) {
			return unreadable;
		}
		if (cause instanceof RuntimeException runtime) {
			return new UnreadableImageException(runtime);
		}
		return new UnreadableImageException(ex);
	}

	private static RuntimeException unwrapTranscoder(TranscoderException ex) {
		Throwable cause = ex.getCause();
		if (cause instanceof ImageTooLargeException tooLarge) {
			return tooLarge;
		}
		Throwable nested = ex.getException();
		if (nested instanceof ImageTooLargeException tooLarge) {
			return tooLarge;
		}
		return new UnreadableImageException(ex);
	}

}
