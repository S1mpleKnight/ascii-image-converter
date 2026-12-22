package ivan.zelezinski.ascii;

import io.github.ghosthack.libheifffm.libheif.LibHeif;
import java.awt.image.BufferedImage;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

final class HeifDecoder {

	private HeifDecoder() {
	}

	static HeifRaster decode(byte[] bytes) throws HeifDecodeException {
		HeifNative.requireAvailable();
		try (Arena arena = Arena.ofConfined()) {
			MemorySegment input = copy(arena, bytes);
			MemorySegment context = open(arena, input, bytes.length);
			try {
				MemorySegment handle = primaryHandle(arena, context);
				try {
					return decodeHandle(arena, handle);
				} finally {
					LibHeif.heif_image_handle_release(handle);
				}
			} finally {
				LibHeif.heif_context_free(context);
			}
		} catch (HeifDecodeException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			throw new HeifDecodeException("HEIC/AVIF image could not be read", ex);
		}
	}

	static HeifSize size(byte[] bytes) throws HeifDecodeException {
		HeifNative.requireAvailable();
		try (Arena arena = Arena.ofConfined()) {
			MemorySegment input = copy(arena, bytes);
			MemorySegment context = open(arena, input, bytes.length);
			try {
				MemorySegment handle = primaryHandle(arena, context);
				try {
					return new HeifSize(
							LibHeif.heif_image_handle_get_width(handle),
							LibHeif.heif_image_handle_get_height(handle));
				} finally {
					LibHeif.heif_image_handle_release(handle);
				}
			} finally {
				LibHeif.heif_context_free(context);
			}
		} catch (HeifDecodeException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			throw new HeifDecodeException("HEIC/AVIF image could not be read", ex);
		}
	}

	private static MemorySegment copy(Arena arena, byte[] bytes) {
		MemorySegment input = arena.allocate(bytes.length);
		MemorySegment.copy(bytes, 0, input, ValueLayout.JAVA_BYTE, 0, bytes.length);
		return input;
	}

	private static MemorySegment open(Arena arena, MemorySegment input, int length) throws HeifDecodeException {
		MemorySegment context = LibHeif.heif_context_alloc();
		if (context.equals(MemorySegment.NULL)) {
			throw new HeifDecodeException("HEIC/AVIF context could not be created");
		}
		try {
			HeifNative.check(LibHeif.heif_context_read_from_memory_without_copy(
					arena, context, input, length, MemorySegment.NULL));
			return context;
		} catch (HeifDecodeException ex) {
			LibHeif.heif_context_free(context);
			throw ex;
		}
	}

	private static MemorySegment primaryHandle(Arena arena, MemorySegment context) throws HeifDecodeException {
		MemorySegment handleOut = arena.allocate(ValueLayout.ADDRESS);
		HeifNative.check(LibHeif.heif_context_get_primary_image_handle(arena, context, handleOut));
		MemorySegment handle = handleOut.get(ValueLayout.ADDRESS, 0);
		if (handle.equals(MemorySegment.NULL)) {
			throw new HeifDecodeException("HEIC/AVIF primary image is missing");
		}
		return handle;
	}

	private static HeifRaster decodeHandle(Arena arena, MemorySegment handle) throws HeifDecodeException {
		MemorySegment imageOut = arena.allocate(ValueLayout.ADDRESS);
		HeifNative.check(LibHeif.heif_decode_image(
				arena,
				handle,
				imageOut,
				LibHeif.heif_colorspace_RGB(),
				LibHeif.heif_chroma_interleaved_RGBA(),
				MemorySegment.NULL));
		MemorySegment image = imageOut.get(ValueLayout.ADDRESS, 0);
		if (image.equals(MemorySegment.NULL)) {
			throw new HeifDecodeException("HEIC/AVIF raster is missing");
		}
		try {
			int width = LibHeif.heif_image_handle_get_width(handle);
			int height = LibHeif.heif_image_handle_get_height(handle);
			return new HeifRaster(width, height, toBufferedImage(arena, image, width, height));
		} finally {
			LibHeif.heif_image_release(image);
		}
	}

	private static BufferedImage toBufferedImage(Arena arena, MemorySegment image, int width, int height)
			throws HeifDecodeException {
		MemorySegment strideOut = arena.allocate(ValueLayout.JAVA_INT);
		MemorySegment pixels = LibHeif.heif_image_get_plane_readonly(
				image, LibHeif.heif_channel_interleaved(), strideOut);
		if (pixels.equals(MemorySegment.NULL)) {
			throw new HeifDecodeException("HEIC/AVIF pixel plane is missing");
		}
		int stride = strideOut.get(ValueLayout.JAVA_INT, 0);
		pixels = pixels.reinterpret((long) stride * height);
		BufferedImage raster = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int offset = y * stride + x * 4;
				int red = pixels.get(ValueLayout.JAVA_BYTE, offset) & 0xff;
				int green = pixels.get(ValueLayout.JAVA_BYTE, offset + 1) & 0xff;
				int blue = pixels.get(ValueLayout.JAVA_BYTE, offset + 2) & 0xff;
				int alpha = pixels.get(ValueLayout.JAVA_BYTE, offset + 3) & 0xff;
				raster.setRGB(x, y, (alpha << 24) | (red << 16) | (green << 8) | blue);
			}
		}
		return raster;
	}

}
