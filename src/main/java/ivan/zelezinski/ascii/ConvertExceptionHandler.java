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
import org.springframework.web.context.request.ServletWebRequest;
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

	@ExceptionHandler(VideoUploadTooLargeException.class)
	public ProblemDetail handleVideoUploadTooLarge(VideoUploadTooLargeException ex, WebRequest request) {
		return problem(HttpStatus.CONTENT_TOO_LARGE, "video-too-large", request);
	}

	@ExceptionHandler(UnsupportedVideoException.class)
	public ProblemDetail handleUnsupportedVideo(UnsupportedVideoException ex, WebRequest request) {
		return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "unsupported-video", request);
	}

	@ExceptionHandler(UnreadableVideoException.class)
	public ProblemDetail handleUnreadableVideo(UnreadableVideoException ex, WebRequest request) {
		return problem(HttpStatus.UNPROCESSABLE_CONTENT, "unreadable-video", request);
	}

	@ExceptionHandler(VideoTooLongException.class)
	public ProblemDetail handleVideoTooLong(VideoTooLongException ex, WebRequest request) {
		return problem(HttpStatus.BAD_REQUEST, "video-too-long", request);
	}

	@ExceptionHandler(FfmpegUnavailableException.class)
	public ProblemDetail handleFfmpegUnavailable(FfmpegUnavailableException ex, WebRequest request) {
		return problem(HttpStatus.SERVICE_UNAVAILABLE, "ffmpeg-unavailable", request);
	}

	@ExceptionHandler(WebpEncodeException.class)
	public ProblemDetail handleWebpEncode(WebpEncodeException ex, WebRequest request) {
		return problem(HttpStatus.SERVICE_UNAVAILABLE, "webp-encode-failed", request);
	}

	@ExceptionHandler(ConvertJobNotFoundException.class)
	public ProblemDetail handleConvertJobNotFound(ConvertJobNotFoundException ex, WebRequest request) {
		return problem(HttpStatus.NOT_FOUND, "job-not-found", request);
	}

	@ExceptionHandler(ConvertQueueFullException.class)
	public ProblemDetail handleConvertQueueFull(ConvertQueueFullException ex, WebRequest request) {
		return problem(HttpStatus.SERVICE_UNAVAILABLE, "queue-full", request);
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
			MaxUploadSizeExceededException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		String code = videoRequest(request) ? "video-too-large" : "upload-too-large";
		ProblemDetail problem = problem(HttpStatus.CONTENT_TOO_LARGE, code, request);
		return handleExceptionInternal(ex, problem, headers, status, request);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestPart(
			MissingServletRequestPartException ex,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {
		String code = videoRequest(request) ? "missing-video" : "missing-image";
		ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, code, request);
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

	private static boolean videoRequest(WebRequest request) {
		if (request instanceof ServletWebRequest servletRequest) {
			return servletRequest.getRequest().getRequestURI().contains("/api/convert-video");
		}
		return false;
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
		return "invalid-width";
	}

	private ProblemDetail problem(HttpStatus status, String code, WebRequest request) {
		Locale locale = request.getLocale();
		ProblemDetail problem = ProblemDetail.forStatus(status);
		problem.setTitle(messageSource.getMessage(code + ".title", null, locale));
		problem.setDetail(messageSource.getMessage(code + ".detail", null, locale));
		return problem;
	}

}
