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
	void darkSheetUsesEvenDimensionsAndLightInk() {
		BufferedImage image = rasterizer.rasterize("@@\n@@", Background.DARK);

		assertEquals(0, image.getWidth() % 2);
		assertEquals(0, image.getHeight() % 2);
		assertTrue(image.getWidth() >= 2 * rasterizer.cellWidth());
		assertTrue(image.getHeight() >= 2 * rasterizer.cellHeight());
		assertEquals(0x000000, image.getRGB(0, 0) & 0xffffff);
	}

	@Test
	void lightSheetUsesLightMatte() {
		BufferedImage image = rasterizer.rasterize(".", Background.LIGHT);

		assertEquals(0xf5f5f5, image.getRGB(0, 0) & 0xffffff);
	}

}
