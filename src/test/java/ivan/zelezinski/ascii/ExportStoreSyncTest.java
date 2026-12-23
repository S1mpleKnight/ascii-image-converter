package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

class ExportStoreSyncTest {

	@Test
	void expiredJobsDeleteLeftoverRemoteFiles() throws Exception {
		MutableClock clock = new MutableClock(Instant.parse("2026-12-24T00:00:00Z"));
		Set<String> files = ConcurrentHashMap.newKeySet();
		HttpServer server = startFileServer(files);
		try {
			FileManagementClient client = new FileManagementClient(
					"http://127.0.0.1:" + server.getAddress().getPort(),
					"test-internal-token");
			ExportJobStore store = new ExportJobStore(clock, client);
			for (int i = 0; i < ExportJobStore.MAX_JOBS; i++) {
				files.add(store.create("png").id());
			}
			assertEquals(ExportJobStore.MAX_JOBS, files.size());
			clock.advance(ExportJobStore.TTL.plusSeconds(1));
			assertFalse(store.isFull());
			assertTrue(files.isEmpty());
			store.create("png");
		} finally {
			server.stop(0);
		}
	}

	private static HttpServer startFileServer(Set<String> files) throws IOException {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/internal/exports/", exchange -> {
			String path = exchange.getRequestURI().getPath();
			String prefix = "/internal/exports/";
			if ("DELETE".equals(exchange.getRequestMethod()) && path.startsWith(prefix)) {
				files.remove(path.substring(prefix.length()));
				exchange.sendResponseHeaders(204, -1);
			} else {
				exchange.sendResponseHeaders(404, -1);
			}
			exchange.close();
		});
		server.start();
		return server;
	}

}
