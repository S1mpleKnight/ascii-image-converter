package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;

public interface AsciiStrategy {

	SampleSize sampleSize(int width, int height);

	String render(BufferedImage grid, Background background, Ramp ramp);
}
