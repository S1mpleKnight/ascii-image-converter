package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class ConvertSvgTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void simpleSvgConvertsToAscii() throws Exception {
		MockMultipartFile file = svgFile("white.svg", """
				<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8">
				  <rect width="8" height="8" fill="#ffffff"/>
				</svg>
				""");

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.width").value(20))
				.andExpect(jsonPath("$.height").value(11))
				.andExpect(jsonPath("$.ascii").isNotEmpty());
	}

	@Test
	void xxeDoctypeIsRejectedWithoutLeakingEntityContent() throws Exception {
		MockMultipartFile file = svgFile("xxe.svg", """
				<?xml version="1.0"?>
				<!DOCTYPE svg [
				  <!ENTITY xxe SYSTEM "file:///c:/windows/win.ini">
				]>
				<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8">
				  <text x="0" y="8">&xxe;</text>
				</svg>
				""");

		MvcResult result = mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.title").value("Unreadable image"))
				.andReturn();

		String body = result.getResponse().getContentAsString();
		assertFalse(body.contains("[fonts]"));
		assertFalse(body.contains("win.ini"));
	}

	@Test
	void externalImageReferenceFailsWithoutFetching() throws Exception {
		AtomicInteger hits = new AtomicInteger();
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/pixel.png", exchange -> {
			hits.incrementAndGet();
			exchange.sendResponseHeaders(200, 0);
			exchange.close();
		});
		server.start();
		try {
			int port = server.getAddress().getPort();
			MockMultipartFile file = svgFile("external.svg", """
					<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8">
					  <image href="http://127.0.0.1:%d/pixel.png" width="8" height="8"/>
					</svg>
					""".formatted(port));

			mockMvc.perform(multipart("/api/convert")
							.file(file)
							.param("width", "20")
							.param("background", "dark")
							.header("Accept-Language", "en"))
					.andExpect(status().isUnprocessableContent())
					.andExpect(jsonPath("$.title").value("Unreadable image"));
			assertEquals(0, hits.get());
		} finally {
			server.stop(0);
		}
	}

	@Test
	void scriptedSvgIsRejected() throws Exception {
		MockMultipartFile file = svgFile("script.svg", """
				<svg xmlns="http://www.w3.org/2000/svg" width="8" height="8">
				  <script>alert(1)</script>
				  <rect width="8" height="8" fill="white"/>
				</svg>
				""");

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.title").value("Unreadable image"));
	}

	@Test
	void oversizedSvgIsRejected() throws Exception {
		MockMultipartFile file = svgFile("huge.svg", """
				<svg xmlns="http://www.w3.org/2000/svg" width="10000" height="10000">
				  <rect width="10000" height="10000" fill="white"/>
				</svg>
				""");

		mockMvc.perform(multipart("/api/convert")
						.file(file)
						.param("width", "20")
						.param("background", "dark")
						.header("Accept-Language", "en"))
				.andExpect(status().isContentTooLarge())
				.andExpect(jsonPath("$.title").value("Image too large"));
	}

	private static MockMultipartFile svgFile(String name, String svg) {
		return new MockMultipartFile(
				"file",
				name,
				"image/svg+xml",
				svg.getBytes(StandardCharsets.UTF_8));
	}

}
