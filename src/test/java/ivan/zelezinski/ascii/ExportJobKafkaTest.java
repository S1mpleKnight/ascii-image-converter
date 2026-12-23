package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
		"ascii.convert.queue=kafka",
		"spring.kafka.listener.auto-startup=true",
		"spring.kafka.consumer.group-id=ascii-export-kafka-test",
		"ascii.export.hmac-secret=test-export-hmac-secret-32bytes!!"
})
@AutoConfigureMockMvc
@EmbeddedKafka(topics = { "ascii.convert.jobs", "ascii.export.jobs", "ascii.export.results" }, partitions = 1)
class ExportJobKafkaTest {

	private static final JsonParser JSON = JsonParserFactory.getJsonParser();
	private static final String HMAC_SECRET = "test-export-hmac-secret-32bytes!!";
	private static final byte[] PNG_BYTES = pngBytes();
	private static final Map<String, byte[]> FILES = new ConcurrentHashMap<>();
	private static final String INTERNAL_TOKEN = "test-internal-token";
	private static final HttpServer FILE_SERVER = startFileServer();

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private KafkaTemplate<String, String> kafkaTemplate;

	@Autowired
	private EmbeddedKafkaBroker embeddedKafka;

	private String convertAccessToken;

	@DynamicPropertySource
	static void fileManagementUrl(DynamicPropertyRegistry registry) {
		registry.add("ascii.file-management.base-url", () -> "http://127.0.0.1:" + FILE_SERVER.getAddress().getPort());
		registry.add("ascii.file-management.internal-token", () -> INTERNAL_TOKEN);
	}

	@AfterAll
	static void stopFileServer() {
		FILE_SERVER.stop(0);
	}

	@Test
	void kafkaExportJobPublishesAsciiAndServesFetchedFile() throws Exception {
		String convertJobId = succeededConvertJob("white.jpg", "dark", null);
		try (Consumer<String, String> consumer = jobsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.jobs");

			MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, convertAccessToken))
					.andExpect(status().isAccepted())
					.andExpect(jsonPath("$.exportJobId").isString())
					.andExpect(jsonPath("$.accessToken").isString())
					.andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/export/jobs/")))
					.andReturn();
			String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
			String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

			ConsumerRecord<String, String> published = awaitJobRecord(consumer, exportJobId);
			Map<String, Object> job = JSON.parseMap(published.value());
			assertEquals(exportJobId, job.get("exportJobId"));
			assertEquals(hmacHex(published.value()), headerValue(published, ExportJobHmac.HEADER));
			assertEquals(20, ((Number) job.get("width")).intValue());
			assertEquals(11, ((Number) job.get("height")).intValue());
			assertEquals("dark", job.get("background"));
			assertEquals("brightness", job.get("algorithm"));
			assertEquals("png", job.get("format"));
			assertEquals("white-ascii.png", job.get("fileName"));
			assertTrue(job.get("createdAt") != null);
			assertEquals(exportAccessToken, job.get("accessToken"));
			assertTrue(((String) job.get("ascii")).contains("@"));
			Instant createdAt = Instant.parse(job.get("createdAt").toString());
			assertTrue(createdAt.isAfter(Instant.now().minus(Duration.ofMinutes(1))));
			assertFalse(createdAt.isAfter(Instant.now().plusSeconds(5)));

			mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file").header("Accept-Language", "en"))
					.andExpect(status().isNotFound());
			mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, exportAccessToken))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.title").value("Export not ready"))
					.andExpect(jsonPath("$.code").value("export-not-ready"));

			FILES.put(exportJobId, PNG_BYTES);
			kafkaTemplate.send(
							"ascii.export.results",
							exportJobId,
							"{\"exportJobId\":\"" + exportJobId
									+ "\",\"status\":\"SUCCEEDED\",\"contentType\":\"image/png\",\"fileName\":\"white-ascii.png\",\"problem\":null}")
					.get();

			MvcResult done = pollExportUntilTerminal(exportJobId, exportAccessToken);
			assertEquals("SUCCEEDED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));

			MvcResult file = mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, exportAccessToken))
					.andExpect(status().isOk())
					.andExpect(content().contentType("image/png"))
					.andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"white-ascii.png\""))
					.andReturn();
			assertArrayEquals(PNG_BYTES, file.getResponse().getContentAsByteArray());
		}
	}

	@Test
	void brailleConvertJobPublishesBrailleAlgorithm() throws Exception {
		String convertJobId = succeededConvertJob("white.png", "light", "braille");
		try (Consumer<String, String> consumer = jobsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.jobs");
			MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, convertAccessToken))
					.andExpect(status().isAccepted())
					.andReturn();
			String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
			Map<String, Object> job = JSON.parseMap(awaitJobRecord(consumer, exportJobId).value());
			assertEquals("light", job.get("background"));
			assertEquals("braille", job.get("algorithm"));
			assertEquals("white-ascii.png", job.get("fileName"));
		}
	}

	@Test
	void failedExportResultReturnsProblemOnStatus() throws Exception {
		String convertJobId = succeededConvertJob("white.jpg", "dark", null);
		MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, convertAccessToken))
				.andExpect(status().isAccepted())
				.andReturn();
		String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
		String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		kafkaTemplate.send(
						"ascii.export.results",
						exportJobId,
						"{\"exportJobId\":\"" + exportJobId
								+ "\",\"status\":\"FAILED\",\"contentType\":null,\"fileName\":\"white-ascii.png\","
								+ "\"problem\":{\"title\":\"Export failed\",\"detail\":\"The ASCII sheet could not be exported. Try again.\",\"status\":500}}")
				.get();

		MvcResult done = pollExportUntilTerminal(exportJobId, exportAccessToken);
		assertEquals("FAILED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		jsonPath("$.problem.status").value(500).match(done);
		jsonPath("$.problem.title").value("Export failed").match(done);

		mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, exportAccessToken))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.title").value("Export failed"));
	}

	@Test
	void forgedFailedResultDoesNotFlipSucceededExport() throws Exception {
		String convertJobId = succeededConvertJob("white.jpg", "dark", null);
		try (Consumer<String, String> consumer = jobsConsumer()) {
			embeddedKafka.consumeFromAnEmbeddedTopic(consumer, "ascii.export.jobs");
			MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, convertAccessToken))
					.andExpect(status().isAccepted())
					.andReturn();
			String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
			String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");
			awaitJobRecord(consumer, exportJobId);

			FILES.put(exportJobId, PNG_BYTES);
			kafkaTemplate.send(
							"ascii.export.results",
							exportJobId,
							"{\"exportJobId\":\"" + exportJobId
									+ "\",\"status\":\"SUCCEEDED\",\"contentType\":\"image/png\",\"fileName\":\"white-ascii.png\",\"problem\":null}")
					.get();
			MvcResult done = pollExportUntilTerminal(exportJobId, exportAccessToken);
			assertEquals("SUCCEEDED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));

			kafkaTemplate.send(
							"ascii.export.results",
							exportJobId,
							"{\"exportJobId\":\"" + exportJobId
									+ "\",\"status\":\"FAILED\",\"contentType\":null,\"fileName\":\"white-ascii.png\","
									+ "\"problem\":{\"title\":\"Export failed\",\"detail\":\"forged\",\"status\":500}}")
					.get();
			Thread.sleep(500);

			mockMvc.perform(get("/api/export/jobs/" + exportJobId)
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, exportAccessToken))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.status").value("SUCCEEDED"));
			mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, exportAccessToken))
					.andExpect(status().isOk())
					.andExpect(content().contentType("image/png"));
		}
	}

	@Test
	void unknownExportResultLeavesLiveJobUnchanged() throws Exception {
		String convertJobId = succeededConvertJob("white.jpg", "dark", null);
		MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, convertAccessToken))
				.andExpect(status().isAccepted())
				.andReturn();
		String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
		String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		kafkaTemplate.send(
						"ascii.export.results",
						"missing-export",
						"{\"exportJobId\":\"missing-export\",\"status\":\"SUCCEEDED\",\"contentType\":\"image/png\","
								+ "\"fileName\":\"stolen.png\",\"problem\":null}")
				.get();
		Thread.sleep(500);

		mockMvc.perform(get("/api/export/jobs/" + exportJobId)
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, exportAccessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("RUNNING"));
		mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, exportAccessToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Export not ready"));
	}

	@Test
	void failedExportDownloadIgnoresUnknownProblemStatus() throws Exception {
		String convertJobId = succeededConvertJob("white.jpg", "dark", null);
		MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, convertAccessToken))
				.andExpect(status().isAccepted())
				.andReturn();
		String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
		String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		kafkaTemplate.send(
						"ascii.export.results",
						exportJobId,
						"{\"exportJobId\":\"" + exportJobId
								+ "\",\"status\":\"FAILED\",\"contentType\":null,\"fileName\":\"white-ascii.png\","
								+ "\"problem\":{\"title\":\"Export failed\",\"detail\":\"The ASCII sheet could not be exported. Try again.\",\"status\":200}}")
				.get();

		MvcResult done = pollExportUntilTerminal(exportJobId, exportAccessToken);
		assertEquals("FAILED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		jsonPath("$.problem.status").value(500).match(done);

		mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, exportAccessToken))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.status").value(500))
				.andExpect(jsonPath("$.title").value("Export failed"));
	}

	@Test
	void failedExportKeepsKnownConflictProblemStatus() throws Exception {
		String convertJobId = succeededConvertJob("white.jpg", "dark", null);
		MvcResult submitted = mockMvc.perform(post("/api/export/jobs")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"convertJobId\":\"" + convertJobId + "\",\"format\":\"png\"}")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, convertAccessToken))
				.andExpect(status().isAccepted())
				.andReturn();
		String exportJobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("exportJobId");
		String exportAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");

		kafkaTemplate.send(
						"ascii.export.results",
						exportJobId,
						"{\"exportJobId\":\"" + exportJobId
								+ "\",\"status\":\"FAILED\",\"contentType\":null,\"fileName\":\"white-ascii.png\","
								+ "\"problem\":{\"title\":\"Store full\",\"detail\":\"The export store is full.\",\"status\":409}}")
				.get();

		MvcResult done = pollExportUntilTerminal(exportJobId, exportAccessToken);
		assertEquals("FAILED", JSON.parseMap(done.getResponse().getContentAsString()).get("status"));
		jsonPath("$.problem.status").value(409).match(done);

		mockMvc.perform(get("/api/export/jobs/" + exportJobId + "/file")
						.header("Accept-Language", "en")
						.header(JobAccessTokens.HEADER, exportAccessToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	private String succeededConvertJob(String filename, String background, String algorithm) throws Exception {
		var request = multipart("/api/convert/jobs")
				.file(imageFile(filename))
				.param("width", "20")
				.param("background", background)
				.header("Accept-Language", "en");
		if (algorithm != null) {
			request.param("algorithm", algorithm);
		}
		MvcResult submitted = mockMvc.perform(request)
				.andExpect(status().isAccepted())
				.andReturn();
		String jobId = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("jobId");
		convertAccessToken = (String) JSON.parseMap(submitted.getResponse().getContentAsString()).get("accessToken");
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/api/convert/jobs/" + jobId)
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, convertAccessToken))
					.andExpect(status().isOk())
					.andReturn();
			String jobStatus = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("status");
			if ("SUCCEEDED".equals(jobStatus) || "FAILED".equals(jobStatus)) {
				assertEquals("SUCCEEDED", jobStatus);
				return jobId;
			}
			Thread.sleep(50);
		}
		assertTrue(false, "convert job did not finish: " + last.getResponse().getContentAsString());
		return jobId;
	}

	private MvcResult pollExportUntilTerminal(String exportJobId, String accessToken) throws Exception {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		MvcResult last = null;
		while (Instant.now().isBefore(deadline)) {
			last = mockMvc.perform(get("/api/export/jobs/" + exportJobId)
							.header("Accept-Language", "en")
							.header(JobAccessTokens.HEADER, accessToken))
					.andExpect(status().isOk())
					.andReturn();
			String jobStatus = (String) JSON.parseMap(last.getResponse().getContentAsString()).get("status");
			if ("SUCCEEDED".equals(jobStatus) || "FAILED".equals(jobStatus)) {
				return last;
			}
			Thread.sleep(50);
		}
		assertTrue(false, "export job did not finish: " + last.getResponse().getContentAsString());
		return last;
	}

	private ConsumerRecord<String, String> awaitJobRecord(Consumer<String, String> consumer, String exportJobId) {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
		while (Instant.now().isBefore(deadline)) {
			for (ConsumerRecord<String, String> record : KafkaTestUtils.getRecords(
					consumer, Duration.ofMillis(500))) {
				Map<String, Object> job = JSON.parseMap(record.value());
				if (exportJobId.equals(job.get("exportJobId"))) {
					return record;
				}
			}
		}
		throw new AssertionError("export job was not published: " + exportJobId);
	}

	private static String headerValue(ConsumerRecord<String, String> record, String name) {
		Header header = record.headers().lastHeader(name);
		byte[] value = Optional.ofNullable(header).map(Header::value).orElse(null);
		if (value == null) {
			return null;
		}
		return new String(value, StandardCharsets.UTF_8);
	}

	private static String hmacHex(String payload) throws Exception {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(HMAC_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
	}

	private Consumer<String, String> jobsConsumer() {
		Map<String, Object> props = KafkaTestUtils.consumerProps(embeddedKafka, "ascii-export-jobs-test", true);
		props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
		return new DefaultKafkaConsumerFactory<String, String>(props).createConsumer();
	}

	private static MockMultipartFile imageFile(String filename) throws Exception {
		if (filename.endsWith(".png")) {
			return new MockMultipartFile("file", filename, "image/png", png(8, 8, Color.WHITE));
		}
		return new MockMultipartFile("file", filename, "image/jpeg", jpeg(8, 8, Color.WHITE));
	}

	private static HttpServer startFileServer() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			server.createContext("/internal/exports/", exchange -> {
				String path = exchange.getRequestURI().getPath();
				String prefix = "/internal/exports/";
				String suffix = "/file";
				if ("DELETE".equals(exchange.getRequestMethod()) && path.startsWith(prefix) && !path.endsWith(suffix)) {
					String token = exchange.getRequestHeaders().getFirst("X-Internal-Token");
					if (!INTERNAL_TOKEN.equals(token)) {
						exchange.sendResponseHeaders(401, -1);
						exchange.close();
						return;
					}
					FILES.remove(path.substring(prefix.length()));
					exchange.sendResponseHeaders(204, -1);
					exchange.close();
					return;
				}
				if (!path.startsWith(prefix) || !path.endsWith(suffix)
						|| exchange.getRequestHeaders().getFirst(JobAccessTokens.HEADER) == null) {
					exchange.sendResponseHeaders(404, -1);
					exchange.close();
					return;
				}
				String token = exchange.getRequestHeaders().getFirst("X-Internal-Token");
				if (!INTERNAL_TOKEN.equals(token)) {
					exchange.sendResponseHeaders(401, -1);
					exchange.close();
					return;
				}
				String exportJobId = path.substring(prefix.length(), path.length() - suffix.length());
				byte[] bytes = FILES.get(exportJobId);
				if (bytes == null) {
					exchange.sendResponseHeaders(404, -1);
					exchange.close();
					return;
				}
				exchange.getResponseHeaders().add("Content-Type", "image/png");
				exchange.sendResponseHeaders(200, bytes.length);
				try (OutputStream output = exchange.getResponseBody()) {
					output.write(bytes);
				}
			});
			server.start();
			return server;
		} catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static byte[] pngBytes() {
		try {
			return png(2, 2, Color.WHITE);
		} catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static byte[] png(int width, int height, Color color) throws Exception {
		return write(width, height, color, "png");
	}

	private static byte[] jpeg(int width, int height, Color color) throws Exception {
		return write(width, height, color, "jpg");
	}

	private static byte[] write(int width, int height, Color color, String format) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(color);
		graphics.fillRect(0, 0, width, height);
		graphics.dispose();
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		ImageIO.write(image, format, output);
		return output.toByteArray();
	}

}
