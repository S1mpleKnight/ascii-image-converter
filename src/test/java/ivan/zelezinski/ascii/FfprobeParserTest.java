package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FfprobeParserTest {

	@Test
	void defaultFfprobeOutputYieldsProbeFields() {
		String output = """
				codec_name=h264
				width=1280
				height=720
				avg_frame_rate=30/1
				nb_frames=90
				duration=3.000000
				format_name=mov,mp4,m4a,3gp,3g2,mj2
				duration=3.000000
				""";

		VideoProbe probe = FfprobeParser.parse(output);

		assertEquals(1280, probe.width());
		assertEquals(720, probe.height());
		assertEquals(30.0, probe.frameRate());
		assertEquals(3.0, probe.durationSeconds());
		assertEquals(90, probe.frameCount());
		assertTrue(FfprobeParser.formatAllowed(probe.formatName()));
	}

}
