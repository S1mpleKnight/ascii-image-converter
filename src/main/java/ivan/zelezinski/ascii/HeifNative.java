package ivan.zelezinski.ascii;

import io.github.ghosthack.libheifffm.libheif.LibHeif;
import io.github.ghosthack.libheifffm.libheif.heif_error;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;

final class HeifNative {

	private static final boolean AVAILABLE = load();

	private HeifNative() {
	}

	static boolean available() {
		return AVAILABLE;
	}

	static void requireAvailable() throws HeifDecodeException {
		if (!AVAILABLE) {
			throw new HeifDecodeException("HEIC/AVIF decoder is unavailable");
		}
	}

	static void check(MemorySegment error) throws HeifDecodeException {
		int code = heif_error.code(error);
		if (code != LibHeif.heif_error_Ok()) {
			throw new HeifDecodeException(message(error, code));
		}
	}

	private static boolean load() {
		try (Arena arena = Arena.ofConfined()) {
			check(LibHeif.heif_init(arena, MemorySegment.NULL));
			return LibHeif.heif_have_decoder_for_format(LibHeif.heif_compression_HEVC()) != 0
					&& LibHeif.heif_have_decoder_for_format(LibHeif.heif_compression_AV1()) != 0;
		} catch (Throwable ex) {
			return false;
		}
	}

	private static String message(MemorySegment error, int code) {
		MemorySegment message = heif_error.message(error);
		if (message.equals(MemorySegment.NULL)) {
			return "libheif error " + code;
		}
		return message.reinterpret(1024).getString(0);
	}

}
