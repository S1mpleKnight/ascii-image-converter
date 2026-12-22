package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class VideoFormatTest {

	@Test
	void mp4FtypHeaderIsAccepted() {
		byte[] header = new byte[16];
		header[4] = 'f';
		header[5] = 't';
		header[6] = 'y';
		header[7] = 'p';
		header[8] = 'i';
		header[9] = 's';
		header[10] = 'o';
		header[11] = 'm';
		assertTrue(VideoFormat.isSupported(header));
	}

	@Test
	void webmEbmlHeaderIsAccepted() {
		byte[] header = new byte[] {0x1a, 0x45, (byte) 0xdf, (byte) 0xa3, 0x01, 0x02, 0x03, 0x04};
		assertTrue(VideoFormat.isSupported(header));
	}

	@Test
	void heicFtypHeaderIsRejected() {
		byte[] header = "xxxxftypheicxxxx".getBytes(StandardCharsets.US_ASCII);
		assertFalse(VideoFormat.isSupported(header));
	}

	@Test
	void jpegHeaderIsRejected() {
		byte[] header = new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00};
		assertFalse(VideoFormat.isSupported(header));
	}

}
