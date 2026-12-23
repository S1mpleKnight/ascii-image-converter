package ivan.zelezinski.ascii;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.lang.reflect.Field;
import org.apache.catalina.connector.Request;
import org.apache.coyote.ActionCode;

final class TomcatUnreadBodyAbort {

	private TomcatUnreadBodyAbort() {
	}

	static void closeWithoutSwallowing(HttpServletRequest request) {
		org.apache.coyote.Request coyoteRequest = coyoteRequest(request);
		if (coyoteRequest == null) {
			return;
		}
		coyoteRequest.action(ActionCode.DISABLE_SWALLOW_INPUT, null);
	}

	private static org.apache.coyote.Request coyoteRequest(HttpServletRequest request) {
		HttpServletRequest current = request;
		while (current instanceof HttpServletRequestWrapper wrapper) {
			ServletRequest inner = wrapper.getRequest();
			if (!(inner instanceof HttpServletRequest httpRequest)) {
				return null;
			}
			current = httpRequest;
		}
		try {
			Field facadeRequest = current.getClass().getDeclaredField("request");
			if (!facadeRequest.trySetAccessible()) {
				return null;
			}
			Object catalinaRequest = facadeRequest.get(current);
			if (catalinaRequest instanceof Request connectorRequest) {
				return connectorRequest.getCoyoteRequest();
			}
		} catch (ReflectiveOperationException ignored) {
			return null;
		}
		return null;
	}

}
