package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import org.apache.batik.bridge.UserAgent;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.ImageTranscoder;

final class SvgBufferedImageTranscoder extends ImageTranscoder {

	private BufferedImage image;

	@Override
	public BufferedImage createImage(int width, int height) {
		if (width > AsciiConverter.MAX_SOURCE_SIDE
				|| height > AsciiConverter.MAX_SOURCE_SIDE
				|| (long) width * height > AsciiConverter.MAX_SOURCE_PIXELS) {
			throw new ImageTooLargeException();
		}
		return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
	}

	@Override
	public void writeImage(BufferedImage image, TranscoderOutput output) {
		this.image = image;
	}

	BufferedImage image() {
		return image;
	}

	@Override
	protected UserAgent createUserAgent() {
		return new SvgUserAgent();
	}

}
