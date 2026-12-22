package ivan.zelezinski.ascii;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class VideoFormat {

	private VideoFormat() {
	}

	public static boolean isSupported(byte[] header) {
		return isEbml(header) || isIsoBmffOrQuickTime(header);
	}

	static boolean isEbml(byte[] header) {
		return header.length >= 4
				&& (header[0] & 0xff) == 0x1a
				&& (header[1] & 0xff) == 0x45
				&& (header[2] & 0xff) == 0xdf
				&& (header[3] & 0xff) == 0xa3;
	}

	static boolean isIsoBmffOrQuickTime(byte[] header) {
		if (header.length < 8) {
			return false;
		}
		if (ImageFormat.isHeicOrAvif(header)) {
			return false;
		}
		String atom = new String(header, 4, 4, StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
		return "ftyp".equals(atom)
				|| "moov".equals(atom)
				|| "mdat".equals(atom)
				|| "wide".equals(atom)
				|| "free".equals(atom)
				|| "skip".equals(atom);
	}

}
