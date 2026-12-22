package ivan.zelezinski.ascii;

import java.nio.file.Path;

public interface FfmpegClient {

	boolean available();

	VideoProbe probe(Path input);

	void extractFrames(Path input, Path framesDir, VideoLimits limits);

	VideoEncoder pickEncoder();

	void encode(Path framesDir, Path output, double frameRate, VideoEncoder encoder);

}
