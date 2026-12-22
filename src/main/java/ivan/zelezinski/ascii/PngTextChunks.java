package ivan.zelezinski.ascii;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class PngTextChunks {

	private static final byte[] SIGNATURE = {
			(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
	};

	private PngTextChunks() {
	}

	static byte[] stripIfPng(byte[] bytes) {
		if (bytes == null || !startsWithSignature(bytes)) {
			return bytes;
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length);
		out.write(bytes, 0, SIGNATURE.length);
		int offset = SIGNATURE.length;
		boolean removed = false;
		while (offset + 12 <= bytes.length) {
			int length = chunkLength(bytes, offset);
			if (length < 0) {
				break;
			}
			long chunkSize = 12L + length;
			if (offset + chunkSize > bytes.length) {
				break;
			}
			String type = new String(bytes, offset + 4, 4, StandardCharsets.US_ASCII);
			int size = (int) chunkSize;
			if (isTextChunk(type)) {
				removed = true;
			} else {
				out.write(bytes, offset, size);
			}
			offset += size;
			if ("IEND".equals(type)) {
				break;
			}
		}
		if (!removed && offset == bytes.length) {
			return bytes;
		}
		if (offset < bytes.length) {
			out.write(bytes, offset, bytes.length - offset);
		}
		return out.toByteArray();
	}

	private static boolean startsWithSignature(byte[] bytes) {
		return bytes.length >= SIGNATURE.length
				&& Arrays.equals(bytes, 0, SIGNATURE.length, SIGNATURE, 0, SIGNATURE.length);
	}

	private static int chunkLength(byte[] bytes, int offset) {
		int length = ((bytes[offset] & 0xff) << 24)
				| ((bytes[offset + 1] & 0xff) << 16)
				| ((bytes[offset + 2] & 0xff) << 8)
				| (bytes[offset + 3] & 0xff);
		return length < 0 ? -1 : length;
	}

	private static boolean isTextChunk(String type) {
		return "tEXt".equals(type) || "zTXt".equals(type) || "iTXt".equals(type);
	}

}
