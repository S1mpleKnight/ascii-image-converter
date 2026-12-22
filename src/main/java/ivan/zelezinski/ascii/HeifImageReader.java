package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;

final class HeifImageReader extends ImageReader {

	private byte[] bytes;
	private HeifRaster raster;

	HeifImageReader(ImageReaderSpi originatingProvider) {
		super(originatingProvider);
	}

	@Override
	public int getNumImages(boolean allowSearch) {
		return 1;
	}

	@Override
	public int getWidth(int imageIndex) throws IOException {
		checkIndex(imageIndex);
		return currentSize().width();
	}

	@Override
	public int getHeight(int imageIndex) throws IOException {
		checkIndex(imageIndex);
		return currentSize().height();
	}

	@Override
	public Iterator<ImageTypeSpecifier> getImageTypes(int imageIndex) throws IOException {
		checkIndex(imageIndex);
		return List.of(ImageTypeSpecifier.createFromBufferedImageType(BufferedImage.TYPE_INT_ARGB)).iterator();
	}

	@Override
	public IIOMetadata getStreamMetadata() {
		return null;
	}

	@Override
	public IIOMetadata getImageMetadata(int imageIndex) throws IOException {
		checkIndex(imageIndex);
		return null;
	}

	@Override
	public BufferedImage read(int imageIndex, ImageReadParam param) throws IOException {
		checkIndex(imageIndex);
		return raster().image();
	}

	@Override
	public void setInput(Object input, boolean seekForwardOnly, boolean ignoreMetadata) {
		super.setInput(input, seekForwardOnly, ignoreMetadata);
		bytes = null;
		raster = null;
	}

	@Override
	public void dispose() {
		bytes = null;
		raster = null;
		super.dispose();
	}

	private HeifSize currentSize() throws IOException {
		if (raster != null) {
			return new HeifSize(raster.width(), raster.height());
		}
		return HeifDecoder.size(inputBytes());
	}

	private HeifRaster raster() throws IOException {
		if (raster == null) {
			raster = HeifDecoder.decode(inputBytes());
		}
		return raster;
	}

	private byte[] inputBytes() throws IOException {
		if (bytes != null) {
			return bytes;
		}
		if (!(input instanceof ImageInputStream stream)) {
			throw new IOException("HEIC/AVIF input is missing");
		}
		stream.seek(0);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int read;
		while ((read = stream.read(buffer)) != -1) {
			output.write(buffer, 0, read);
		}
		bytes = output.toByteArray();
		if (bytes.length == 0) {
			throw new IOException("HEIC/AVIF input is empty");
		}
		return bytes;
	}

	private static void checkIndex(int imageIndex) {
		if (imageIndex != 0) {
			throw new IndexOutOfBoundsException("Only the primary HEIC/AVIF image is available");
		}
	}

}
