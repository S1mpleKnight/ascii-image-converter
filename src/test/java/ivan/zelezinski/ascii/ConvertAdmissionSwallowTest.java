package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConvertAdmissionSwallowTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();
	private static final String BOUNDARY = "ascii-admission-boundary";
	private static final HttpClient HTTP = HttpClient.newBuilder()
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(5))
			.build();

	@LocalServerPort
	private int port;

	@Autowired
	private ConvertJobStore convertJobStore;

	@Test
	void overloadedConvertReturnsConflictWithoutSwallowingSlowBody() throws Exception {
		List<String> jobIds = fillConvertStore();
		try {
			byte[] body = multipartBody(new byte[512 * 1024]);
			Instant started = Instant.now();
			Integer status = postConvertAllowingAbort(body, true);
			Duration elapsed = Duration.between(started, Instant.now());
			assertTrue(elapsed.compareTo(Duration.ofSeconds(3)) < 0, "overload reject swallowed the body: " + elapsed);
			if (status != null) {
				assertEquals(409, status);
			}
		} finally {
			jobIds.forEach(convertJobStore::remove);
		}
	}

	@Test
	void overloadedConvertStillReturnsConflictForSmallBody() throws Exception {
		List<String> jobIds = fillConvertStore();
		try {
			HttpResponse<String> response = postConvert(multipartBody(jpeg(8, 8, Color.WHITE)), false);
			assertEquals(409, response.statusCode());
			assertTrue(response.body().contains("Store full"));
			assertEquals("close", response.headers().firstValue("Connection").orElse(""));
		} finally {
			jobIds.forEach(convertJobStore::remove);
		}
	}

	private List<String> fillConvertStore() throws Exception {
		List<String> jobIds = new ArrayList<>();
		byte[] body = multipartBody(jpeg(8, 8, Color.WHITE));
		for (int i = 0; i < ConvertJobStore.MAX_JOBS; i++) {
			HttpResponse<String> submitted = post("/api/convert/jobs", body, false);
			assertEquals(202, submitted.statusCode(), submitted.body());
			String jobId = (String) JSON.parseMap(submitted.body()).get("jobId");
			String accessToken = (String) JSON.parseMap(submitted.body()).get("accessToken");
			jobIds.add(jobId);
			assertEquals("SUCCEEDED", pollUntilTerminal(jobId, accessToken));
		}
		return jobIds;
	}

	private String pollUntilTerminal(String jobId, String accessToken) throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
		HttpResponse<String> last = null;
		while (Instant.now().isBefore(deadline)) {
			last = HTTP.send(
					HttpRequest.newBuilder()
							.uri(URI.create("http://localhost:" + port + "/api/convert/jobs/" + jobId))
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, accessToken)
							.GET()
							.build(),
					HttpResponse.BodyHandlers.ofString());
			assertEquals(200, last.statusCode());
			String jobStatus = (String) JSON.parseMap(last.body()).get("status");
			if ("SUCCEEDED".equals(jobStatus) || "FAILED".equals(jobStatus)) {
				return jobStatus;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("job did not finish: " + last.body());
	}

	private Integer postConvertAllowingAbort(byte[] body, boolean slow) throws Exception {
		try {
			return post("/api/convert", body, slow).statusCode();
		} catch (IOException ex) {
			return null;
		}
	}

	private HttpResponse<String> postConvert(byte[] body, boolean slow) throws Exception {
		return post("/api/convert", body, slow);
	}

	private HttpResponse<String> post(String path, byte[] body, boolean slow) throws Exception {
		HttpRequest.BodyPublisher publisher = slow
				? HttpRequest.BodyPublishers.ofInputStream(() -> new SlowInputStream(body))
				: HttpRequest.BodyPublishers.ofByteArray(body);
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://localhost:" + port + path))
				.timeout(Duration.ofSeconds(8))
				.header("Accept-Language", "en")
				.header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
				.POST(publisher)
				.build();
		return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private static byte[] multipartBody(byte[] file) {
		byte[] header = (
				"--" + BOUNDARY + "\r\n"
						+ "Content-Disposition: form-data; name=\"file\"; filename=\"white.jpg\"\r\n"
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
		byte[] body = new byte[header.length + file.length + footer.length];
		System.arraycopy(header, 0, body, 0, header.length);
		System.arraycopy(file, 0, body, header.length, file.length);
		System.arraycopy(footer, 0, body, header.length + file.length, footer.length);
		return body;
	}

	private static byte[] jpeg(int width, int height, Color color) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.dispose();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, "jpg", output);
		return output.toByteArray();
	}

	private static final class SlowInputStream extends InputStream {

		private final byte[] body;
		private int index;

		private SlowInputStream(byte[] body) {
			this.body = body;
		}

		@Override
		public int read() throws IOException {
			if (index >= body.length) {
				return -1;
			}
			pauseIfNeeded();
			return body[index++] & 0xff;
		}

		@Override
		public int read(byte[] buffer, int offset, int length) throws IOException {
			if (index >= body.length) {
				return -1;
			}
			pauseIfNeeded();
			int copied = Math.min(length, Math.min(1024, body.length - index));
			System.arraycopy(body, index, buffer, offset, copied);
			index += copied;
			return copied;
		}

		private void pauseIfNeeded() throws IOException {
			if (index == 0 || index % 8192 != 0) {
				return;
			}
			try {
				Thread.sleep(80);
			} catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IOException(ex);
			}
		}

	}

}
