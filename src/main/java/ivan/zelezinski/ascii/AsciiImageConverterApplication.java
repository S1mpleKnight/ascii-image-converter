package ivan.zelezinski.ascii;

import javax.imageio.ImageIO;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AsciiImageConverterApplication {

	public static void main(String[] args) {
		ImageIO.scanForPlugins();
		SpringApplication.run(AsciiImageConverterApplication.class, args);
	}

}
