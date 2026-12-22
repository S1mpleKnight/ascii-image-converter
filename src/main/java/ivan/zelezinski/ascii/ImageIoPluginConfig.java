package ivan.zelezinski.ascii;

import com.twelvemonkeys.servlet.image.IIOProviderContextListener;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ImageIoPluginConfig {

	@Bean
	ServletListenerRegistrationBean<IIOProviderContextListener> iioProviderContextListener() {
		return new ServletListenerRegistrationBean<>(new IIOProviderContextListener());
	}

}
