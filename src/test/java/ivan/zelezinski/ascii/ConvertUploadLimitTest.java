package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConvertUploadLimitTest {

	private static final String BOUNDARY = "ascii-limit-boundary";

	@LocalServerPort
	private int port;

	@Test
	void fileLargerThanFiftyMegabytesReturnsFileTooLargeProblemDetails() throws Exception {
		HttpResponse<String> response = postOversizedFile("en");

		assertEquals(413, response.statusCode());
		assertTrue(response.body().contains("File too large"));
		assertTrue(response.body().contains("The image must be 50 MB or smaller."));
	}

	@Test
	void fileLargerThanFiftyMegabytesReturnsRussianFileTooLargeProblemDetails() throws Exception {
		HttpResponse<String> response = postOversizedFile("ru");

		assertEquals(413, response.statusCode());
		assertTrue(response.body().contains("Файл слишком большой"));
		assertTrue(response.body().contains("Изображение должно быть не больше 50 МБ."));
	}

	private HttpResponse<String> postOversizedFile(String language) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + "/api/convert"))
				.header("Accept-Language", language)
				.header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
				.POST(HttpRequest.BodyPublishers.ofByteArray(oversizedMultipartBody()))
				.build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

	private static byte[] oversizedMultipartBody() {
		byte[] header = (
				"--" + BOUNDARY + "\r\n"
						+ "Content-Disposition: form-data; name=\"file\"; filename=\"huge.jpg\"\r\n"
						+ "Content-Type: image/jpeg\r\n"
						+ "\r\n")
				.getBytes(StandardCharsets.US_ASCII);
		byte[] footer = (
				"\r\n--" + BOUNDARY + "\r\n"
						+ "Content-Disposition: form-data; name=\"width\"\r\n"
						+ "\r\n"
						+ "20\r\n"
						+ "--" + BOUNDARY + "\r\n"
						+ "Content-Disposition: form-data; name=\"background\"\r\n"
						+ "\r\n"
						+ "dark\r\n"
						+ "--" + BOUNDARY + "--\r\n")
				.getBytes(StandardCharsets.US_ASCII);
		byte[] file = new byte[50 * 1024 * 1024 + 1];
		byte[] body = new byte[header.length + file.length + footer.length];
		System.arraycopy(header, 0, body, 0, header.length);
		System.arraycopy(file, 0, body, header.length, file.length);
		System.arraycopy(footer, 0, body, header.length + file.length, footer.length);
		return body;
	}

}
