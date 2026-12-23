package ivan.zelezinski.ascii;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class CorsOrigins {

	private CorsOrigins() {
	}

	static boolean allows(
			String origin,
			List<String> configuredOrigins,
			HttpServletRequest request,
			boolean trustForwardedHeaders) {
		if (configuredOrigins.contains(origin)) {
			return true;
		}
		return sameOrigin(origin, request, trustForwardedHeaders);
	}

	private static boolean sameOrigin(String origin, HttpServletRequest request, boolean trustForwardedHeaders) {
		URI originUri;
		try {
			originUri = URI.create(origin);
		} catch (IllegalArgumentException ex) {
			return false;
		}
		String originHost = originUri.getHost();
		String originScheme = originUri.getScheme();
		if (originHost == null || originScheme == null) {
			return false;
		}
		String requestHostHeader = requestHostHeader(request, trustForwardedHeaders);
		if (requestHostHeader == null) {
			return false;
		}
		String requestHost = hostName(requestHostHeader);
		if (requestHost == null || !originHost.equalsIgnoreCase(requestHost)) {
			return false;
		}
		String requestScheme = requestScheme(request, trustForwardedHeaders);
		if (!originScheme.equalsIgnoreCase(requestScheme)) {
			return false;
		}
		return originPort(originUri, originScheme) == requestPort(requestHostHeader, requestScheme);
	}

	private static String requestHostHeader(HttpServletRequest request, boolean trustForwardedHeaders) {
		if (trustForwardedHeaders) {
			String forwarded = firstHeaderValue(request.getHeader("X-Forwarded-Host"));
			if (forwarded != null) {
				return forwarded;
			}
		}
		String host = firstHeaderValue(request.getHeader("Host"));
		if (host != null) {
			return host;
		}
		return Optional.ofNullable(request.getServerName()).filter(name -> !name.isBlank()).orElse(null);
	}

	private static String requestScheme(HttpServletRequest request, boolean trustForwardedHeaders) {
		if (trustForwardedHeaders) {
			String forwarded = firstHeaderValue(request.getHeader("X-Forwarded-Proto"));
			if (forwarded != null) {
				return forwarded.toLowerCase(Locale.ROOT);
			}
		}
		return Optional.ofNullable(request.getScheme()).orElse("http").toLowerCase(Locale.ROOT);
	}

	private static String hostName(String hostHeader) {
		String value = hostHeader.strip();
		if (value.startsWith("[")) {
			int end = value.indexOf(']');
			if (end < 0) {
				return null;
			}
			return value.substring(1, end);
		}
		int colon = value.lastIndexOf(':');
		if (colon > 0 && value.indexOf(':') == colon) {
			return value.substring(0, colon);
		}
		return value;
	}

	private static int originPort(URI originUri, String scheme) {
		if (originUri.getPort() >= 0) {
			return originUri.getPort();
		}
		return defaultPort(scheme);
	}

	private static int requestPort(String hostHeader, String scheme) {
		String value = hostHeader.strip();
		if (value.startsWith("[")) {
			int end = value.indexOf(']');
			if (end >= 0 && end + 1 < value.length() && value.charAt(end + 1) == ':') {
				return parsePort(value.substring(end + 2), scheme);
			}
			return defaultPort(scheme);
		}
		int colon = value.lastIndexOf(':');
		if (colon > 0 && value.indexOf(':') == colon) {
			return parsePort(value.substring(colon + 1), scheme);
		}
		return defaultPort(scheme);
	}

	private static int parsePort(String raw, String scheme) {
		try {
			int port = Integer.parseInt(raw);
			if (port > 0 && port <= 65535) {
				return port;
			}
		} catch (NumberFormatException ex) {
			return defaultPort(scheme);
		}
		return defaultPort(scheme);
	}

	private static int defaultPort(String scheme) {
		if ("https".equalsIgnoreCase(scheme)) {
			return 443;
		}
		return 80;
	}

	private static String firstHeaderValue(String header) {
		if (header == null || header.isBlank()) {
			return null;
		}
		String first = header.split(",", 2)[0].strip();
		if (first.isEmpty()) {
			return null;
		}
		return first;
	}

}
