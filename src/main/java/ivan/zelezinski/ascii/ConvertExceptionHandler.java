package ivan.zelezinski.ascii;

import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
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

	@ExceptionHandler(ImageTooLargeException.class)
	public ProblemDetail handleImageTooLarge(ImageTooLargeException ex, WebRequest request) {
		return problem(HttpStatus.CONTENT_TOO_LARGE, "image-too-large", request);
	}

	@ExceptionHandler(ImageUploadTooLargeException.class)
	public ProblemDetail handleImageUploadTooLarge(ImageUploadTooLargeException ex, WebRequest request) {
		return problem(HttpStatus.CONTENT_TOO_LARGE, "file-too-large", request);
	}

	@ExceptionHandler(ConvertJobNotFoundException.class)
	public ProblemDetail handleConvertJobNotFound(ConvertJobNotFoundException ex, WebRequest request) {
		return problem(HttpStatus.NOT_FOUND, "job-not-found", request);
	}

	@ExceptionHandler(ConvertQueueFullException.class)
	public ProblemDetail handleConvertQueueFull(ConvertQueueFullException ex, WebRequest request) {
		return problem(HttpStatus.CONFLICT, "queue-full", request);
	}

	@ExceptionHandler(ConvertStoreFullException.class)
	public ProblemDetail handleConvertStoreFull(ConvertStoreFullException ex, WebRequest request) {
		return problem(HttpStatus.CONFLICT, "store-full", request);
	}

	@ExceptionHandler(ConvertQueueUnavailableException.class)
	public ProblemDetail handleConvertQueueUnavailable(ConvertQueueUnavailableException ex, WebRequest request) {
		return problem(HttpStatus.SERVICE_UNAVAILABLE, "queue-unavailable", request);
	}

	@ExceptionHandler(ExportJobNotFoundException.class)
	public ProblemDetail handleExportJobNotFound(ExportJobNotFoundException ex, WebRequest request) {
		return problem(HttpStatus.NOT_FOUND, "export-job-not-found", request);
	}

	@ExceptionHandler(ConvertJobNotReadyException.class)
	public ProblemDetail handleConvertJobNotReady(ConvertJobNotReadyException ex, WebRequest request) {
		return problem(HttpStatus.CONFLICT, "convert-job-not-ready", request);
	}

	@ExceptionHandler(ExportUnavailableException.class)
	public ProblemDetail handleExportUnavailable(ExportUnavailableException ex, WebRequest request) {
		return problem(HttpStatus.SERVICE_UNAVAILABLE, "export-unavailable", request);
	}

	@ExceptionHandler(ExportNotReadyException.class)
	public ProblemDetail handleExportNotReady(ExportNotReadyException ex, WebRequest request) {
		return problem(HttpStatus.CONFLICT, "export-not-ready", request);
	}

	@ExceptionHandler(ExportFileUnavailableException.class)
	public ProblemDetail handleExportFileUnavailable(ExportFileUnavailableException ex, WebRequest request) {
		return problem(HttpStatus.SERVICE_UNAVAILABLE, "export-file-unavailable", request);
	}

	@ExceptionHandler(ExportFailedException.class)
	public ProblemDetail handleExportFailed(ExportFailedException ex, WebRequest request) {
		ConvertJobProblem remote = ex.getProblem();
		if (remote == null) {
			return problem(HttpStatus.INTERNAL_SERVER_ERROR, "export-failed", request);
		}
		ProblemDetail problem = ProblemDetail.forStatus(remote.status());
		problem.setTitle(remote.title());
		problem.setDetail(remote.detail());
		return problem;
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
			MaxUploadSizeExceededException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		ProblemDetail problem = problem(HttpStatus.CONTENT_TOO_LARGE, "upload-too-large", request);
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

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestParameter(
			MissingServletRequestParameterException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, parameterErrorCode(ex.getParameterName()), request);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(
			TypeMismatchException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		String parameterName = Optional.ofNullable(ex.getPropertyName()).orElse("");
		ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, parameterErrorCode(parameterName), request);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	private static String parameterErrorCode(String parameterName) {
		if ("background".equals(parameterName)) {
			return "invalid-background";
		}
		if ("height".equals(parameterName)) {
			return "invalid-height";
		}
		if ("ramp".equals(parameterName)) {
			return "invalid-ramp";
		}
		if ("format".equals(parameterName)) {
			return "invalid-format";
		}
		if ("algorithm".equals(parameterName)) {
			return "invalid-algorithm";
		}
		return "invalid-width";
	}

	private ProblemDetail problem(HttpStatus status, String code, WebRequest request) {
		Locale locale = request.getLocale();
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle(messageSource.getMessage(code + ".title", null, locale));
		problem.setDetail(messageSource.getMessage(code + ".detail", null, locale));
		problem.setProperty("code", code);
		return problem;
	}

}
