package ivan.zelezinski.ascii;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "ascii.cors.trust-forwarded-headers=true")
@AutoConfigureMockMvc
class ConvertCorsForwardedTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void convertJobsAllowHttpsOriginWhenForwardedProtoIsHttps() throws Exception {
		mockMvc.perform(multipart("/api/convert/jobs")
						.file(pngFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en")
						.header("Host", "bulochnaya-7.fun")
						.header("X-Forwarded-Host", "bulochnaya-7.fun")
						.header("X-Forwarded-Proto", "https")
						.header("Origin", "https://bulochnaya-7.fun"))
				.andExpect(status().isAccepted());
	}

	@Test
	void convertJobsRejectHttpsOriginWhenForwardedProtoIsHttp() throws Exception {
		mockMvc.perform(multipart("/api/convert/jobs")
						.file(pngFile())
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en")
						.header("Host", "bulochnaya-7.fun")
						.header("X-Forwarded-Host", "bulochnaya-7.fun")
						.header("X-Forwarded-Proto", "http")
						.header("Origin", "https://bulochnaya-7.fun"))
				.andExpect(status().isForbidden());
	}

	private static MockMultipartFile pngFile() throws Exception {
		BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.WHITE);
		graphics.fillRect(0, 0, 8, 8);
		graphics.dispose();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "png", output);
		return new MockMultipartFile("file", "white.png", "image/png", output.toByteArray());
	}

}
