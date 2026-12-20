package ivan.zelezinski.ascii;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ConvertExceptionHandler extends ResponseEntityExceptionHandler {

	private final MessageSource messageSource;

	public ConvertExceptionHandler(MessageSource messageSource) {
		this.messageSource = messageSource;
	}

	@ExceptionHandler(InvalidConvertRequestException.class)
	public ProblemDetail handleInvalidConvertRequest(InvalidConvertRequestException ex, WebRequest request) {
		return problem(HttpStatus.BAD_REQUEST, ex.getCode(), request);
	}

	@ExceptionHandler(UnsupportedImageException.class)
	public ProblemDetail handleUnsupportedImage(UnsupportedImageException ex, WebRequest request) {
		return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.getCode(), request);
	}

	@ExceptionHandler(UnreadableImageException.class)
	public ProblemDetail handleUnreadableImage(UnreadableImageException ex, WebRequest request) {
		return problem(HttpStatus.UNPROCESSABLE_CONTENT, "unreadable-image", request);
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
			MaxUploadSizeExceededException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		ProblemDetail problem = problem(HttpStatus.CONTENT_TOO_LARGE, "file-too-large", request);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestPart(
			MissingServletRequestPartException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "missing-image", request);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	private ProblemDetail problem(HttpStatus status, String code, WebRequest request) {
		Locale locale = request.getLocale();
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle(messageSource.getMessage(code + ".title", null, locale));
		problem.setDetail(messageSource.getMessage(code + ".detail", null, locale));
		return problem;
	}

}
