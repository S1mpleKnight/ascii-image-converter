package ivan.zelezinski.ascii;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

class FakeFfmpegClient implements FfmpegClient {

	private boolean available = true;
	private VideoProbe probe = new VideoProbe("mov,mp4,m4a,3gp,3g2,mj2", 1.0, 10.0, 8, 8, 2);
	private int extractedFrames = 2;

	void reset() {
		available = true;
		probe = new VideoProbe("mov,mp4,m4a,3gp,3g2,mj2", 1.0, 10.0, 8, 8, 2);
		extractedFrames = 2;
	}

	void setAvailable(boolean available) {
		this.available = available;
	}

	void setProbe(VideoProbe probe) {
		this.probe = probe;
	}

	void setExtractedFrames(int extractedFrames) {
		this.extractedFrames = extractedFrames;
	}

	@Override
	public boolean available() {
		return available;
	}

	@Override
	public VideoProbe probe(Path input) {
		return probe;
	}

	@Override
	public void extractFrames(Path input, Path framesDir, VideoLimits limits) {
		try {
			Files.createDirectories(framesDir);
			for (int index = 1; index <= extractedFrames; index++) {
				Path frame = framesDir.resolve(String.format("frame-%06d.png", index));
				ImageIO.write(solidPng(), "png", frame.toFile());
			}
		} catch (IOException ex) {
			throw new UnreadableVideoException(ex);
		}
	}

	@Override
	public VideoEncoder pickEncoder() {
		return new VideoEncoder("libx264", List.of("-c:v", "libx264"));
	}

	@Override
	public void encode(Path framesDir, Path output, double frameRate, VideoEncoder encoder) {
		try {
			Files.writeString(output, "fake-mp4", StandardCharsets.US_ASCII);
		} catch (IOException ex) {
			throw new UnreadableVideoException(ex);
		}
	}

	private static BufferedImage solidPng() {
		BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, 8, 8);
		graphics.dispose();
		return image;
	}

}
