package ivan.zelezinski.ascii;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class FileManagementClient {

	private final RestClient restClient;

	public FileManagementClient(
			@Value("${ascii.file-management.base-url}") String baseUrl,
			@Value("${ascii.file-management.internal-token}") String internalToken) {
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
		requestFactory.setReadTimeout(Duration.ofSeconds(30));
		this.restClient = RestClient.builder()
				.baseUrl(baseUrl)
				.requestFactory(requestFactory)
				.defaultHeader("X-Internal-Token", internalToken)
				.build();
	}

	public byte[] fetch(String exportJobId, String accessToken) {
		try {
			byte[] bytes = restClient.get()
					.uri("/internal/exports/{exportJobId}/file", exportJobId)
					.header(JobAccessTokens.HEADER, accessToken)
					.retrieve()
					.body(byte[].class);
			if (bytes == null || bytes.length == 0) {
				throw new ExportFileUnavailableException();
			}
			return bytes;
		} catch (RestClientException ex) {
			throw new ExportFileUnavailableException();
		}
	}

	public void delete(String exportJobId) {
		try {
			restClient.delete()
					.uri("/internal/exports/{exportJobId}", exportJobId)
					.retrieve()
					.toBodilessEntity();
		} catch (RestClientException ignored) {
		}
	}

}
