package ivan.zelezinski.ascii;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ConvertAdmissionFilter extends OncePerRequestFilter {

	private final ConvertAdmission admission;
	private final MessageSource messageSource;
	private final JsonMapper jsonMapper;

	public ConvertAdmissionFilter(
			ConvertAdmission admission,
			MessageSource messageSource,
			JsonMapper jsonMapper) {
		this.admission = admission;
		this.messageSource = messageSource;
		this.jsonMapper = jsonMapper;
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		if (!"POST".equals(request.getMethod())) {
			filterChain.doFilter(request, response);
			return;
		}
		String path = request.getRequestURI();
		try {
			if ("/api/convert".equals(path)) {
				admission.rejectIfCannotStartSyncConvert();
			} else if ("/api/convert/jobs".equals(path)) {
				admission.rejectIfCannotQueueConvert();
			} else if ("/api/export/jobs".equals(path)) {
				admission.rejectIfCannotAcceptExport();
			}
		} catch (ConvertStoreFullException ex) {
			rejectWithoutSwallowing(request, response, HttpStatus.CONFLICT, "store-full");
			return;
		} catch (ConvertQueueFullException ex) {
			rejectWithoutSwallowing(request, response, HttpStatus.CONFLICT, "queue-full");
			return;
		}
		filterChain.doFilter(request, response);
	}

	private void rejectWithoutSwallowing(
			HttpServletRequest request,
			HttpServletResponse response,
			HttpStatus status,
			String code) throws IOException {
		response.setHeader(HttpHeaders.CONNECTION, "close");
		writeProblem(request, response, status, code);
		response.flushBuffer();
		TomcatUnreadBodyAbort.closeWithoutSwallowing(request);
	}

	private void writeProblem(
			HttpServletRequest request,
			HttpServletResponse response,
			HttpStatus status,
			String code) throws IOException {
		Locale locale = locale(request);
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle(messageSource.getMessage(code + ".title", null, locale));
		problem.setDetail(messageSource.getMessage(code + ".detail", null, locale));
		jsonMapper.writeValue(response.getOutputStream(), problem);
	}

	private static Locale locale(HttpServletRequest request) {
		String header = Optional.ofNullable(request.getHeader("Accept-Language")).orElse("");
		if (header.toLowerCase(Locale.ROOT).startsWith("ru")) {
			return Locale.forLanguageTag("ru");
		}
		return Locale.ENGLISH;
	}

}
