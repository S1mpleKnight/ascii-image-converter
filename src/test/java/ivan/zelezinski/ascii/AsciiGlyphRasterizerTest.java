package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AsciiGlyphRasterizerTest {

	@Autowired
	private AsciiGlyphRasterizer rasterizer;

	@Test
	void darkSheetUsesLightInkOnDarkPaper() {
		BufferedImage image = rasterizer.render(
				new ConvertResponse("@@\n@@", 2, 2),
				Background.DARK,
				ConvertOptions.legacy(Ramp.SHORT));

		assertTrue(image.getWidth() >= 2);
		assertTrue(image.getHeight() >= 2);
		assertEquals(0x000000, image.getRGB(0, 0) & 0xffffff);
	}

	@Test
	void lightSheetUsesLightMatte() {
		BufferedImage image = rasterizer.render(
				new ConvertResponse(".", 1, 1),
				Background.LIGHT,
				ConvertOptions.legacy(Ramp.SHORT));

		assertEquals(0xf5f5f5, image.getRGB(0, 0) & 0xffffff);
	}

}
