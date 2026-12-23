package ivan.zelezinski.ascii;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@Configuration
public class CorsConfig {

	private final List<String> allowedOrigins;

	private final boolean trustForwardedHeaders;

	public CorsConfig(
			@Value("${ascii.cors.allowed-origins:http://localhost:5173}") String allowedOrigins,
			@Value("${ascii.cors.trust-forwarded-headers:false}") boolean trustForwardedHeaders) {
		this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
				.map(String::trim)
				.filter(origin -> !origin.isEmpty())
				.toList();
		this.trustForwardedHeaders = trustForwardedHeaders;
	}

	@Bean
	CorsFilter corsFilter() {
		CorsConfigurationSource source = this::configurationFor;
		return new CorsFilter(source);
	}

	private CorsConfiguration configurationFor(HttpServletRequest request) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
		configuration.setAllowedHeaders(List.of("Accept-Language", "Content-Type", JobAccessTokens.HEADER));
		configuration.setExposedHeaders(List.of("Content-Type", "Content-Disposition"));
		String origin = request.getHeader(HttpHeaders.ORIGIN);
		if (origin != null && CorsOrigins.allows(origin, allowedOrigins, request, trustForwardedHeaders)) {
			configuration.setAllowedOrigins(List.of(origin));
		}
		return configuration;
	}

}
