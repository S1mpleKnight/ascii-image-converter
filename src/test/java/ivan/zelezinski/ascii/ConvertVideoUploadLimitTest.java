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
class ConvertVideoUploadLimitTest {

	private static final String BOUNDARY = "ascii-video-limit-boundary";

	@LocalServerPort
	private int port;

	@Test
	void videoLargerThanHundredMegabytesReturnsVideoTooLargeProblemDetails() throws Exception {
		HttpResponse<String> response = postOversizedVideo("en");

		assertEquals(413, response.statusCode());
		assertTrue(response.body().contains("Video too large") || response.body().contains("File too large"));
		assertTrue(response.body().contains("100 MB"));
	}

	private HttpResponse<String> postOversizedVideo(String language) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + "/api/convert-video"))
				.header("Accept-Language", language)
				.header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
				.POST(HttpRequest.BodyPublishers.ofByteArray(oversizedMultipartBody()))
				.build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

	private static byte[] oversizedMultipartBody() {
		byte[] header = (
				"--" + BOUNDARY + "\r\n"
						+ "Content-Disposition: form-data; name=\"file\"; filename=\"huge.mp4\"\r\n"
						+ "Content-Type: video/mp4\r\n"
						+ "\r\n")
				.getBytes(StandardCharsets.US_ASCII);
		byte[] footer = (
				"\r\n--" + BOUNDARY + "\r\n"
						+ "Content-Disposition: form-data; name=\"width\"\r\n"
						+ "\r\n"
						+ "20\r\n"
						+ "--" + BOUNDARY + "--\r\n")
				.getBytes(StandardCharsets.US_ASCII);
		byte[] file = new byte[100 * 1024 * 1024 + 1];
		byte[] body = new byte[header.length + file.length + footer.length];
		System.arraycopy(header, 0, body, 0, header.length);
		System.arraycopy(file, 0, body, header.length, file.length);
		System.arraycopy(footer, 0, body, header.length + file.length, footer.length);
		return body;
	}

}
