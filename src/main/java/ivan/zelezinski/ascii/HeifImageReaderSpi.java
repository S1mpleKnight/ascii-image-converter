package ivan.zelezinski.ascii;

import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageReader;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;

public final class HeifImageReaderSpi extends ImageReaderSpi {

	private static final String[] NAMES = {"heif", "HEIF", "heic", "HEIC", "avif", "AVIF"};
	private static final String[] SUFFIXES = {"heif", "heic", "hif", "avif"};
	private static final String[] MIME_TYPES = {"image/heif", "image/heic", "image/avif"};

	public HeifImageReaderSpi() {
		super(
				"ascii-image-converter",
				"1.0",
				NAMES,
				SUFFIXES,
				MIME_TYPES,
				HeifImageReader.class.getName(),
				new Class<?>[] {ImageInputStream.class},
				null,
				false,
				null,
				null,
				null,
				null,
				true,
				null,
				null,
				null,
				null);
	}

	@Override
	public boolean canDecodeInput(Object source) throws IOException {
		if (!HeifNative.available() || !(source instanceof ImageInputStream stream)) {
			return false;
		}
		stream.mark();
		try {
			byte[] header = new byte[64];
			int read = stream.read(header);
			if (read < 12) {
				return false;
			}
			byte[] sample = new byte[read];
			System.arraycopy(header, 0, sample, 0, read);
			return ImageFormat.isHeicOrAvif(sample);
		} finally {
			stream.reset();
		}
	}

	@Override
	public ImageReader createReaderInstance(Object extension) {
		return new HeifImageReader(this);
	}

	@Override
	public String getDescription(Locale locale) {
		return "HEIF/HEIC/AVIF reader";
	}

}
