package ivan.zelezinski.ascii;

import java.awt.image.BufferedImage;
import org.springframework.stereotype.Component;

@Component
public class BrightnessStrategy implements AsciiStrategy {

	@Override
	public SampleSize sampleSize(int width, int height) {
		return new SampleSize(width, height);
	}

	@Override
	public String render(BufferedImage grid, Background background, Ramp ramp) {
		String characters = AsciiRamps.characters(ramp);
		StringBuilder ascii = new StringBuilder();
		for (int y = 0; y < grid.getHeight(); y++) {
			if (y > 0) {
				ascii.append('\n');
			}
			for (int x = 0; x < grid.getWidth(); x++) {
				double tone = ToneGrid.tone(grid.getRGB(x, y), background);
				int index = (int) Math.round(tone / 255.0 * (characters.length() - 1));
				ascii.append(characters.charAt(index));
			}
		}
		return ascii.toString();
	}
}
