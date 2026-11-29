package io.github.paveldemyanenko.skillguard.samples.legacy;

import java.time.Duration;
import java.util.Map;

import io.modelcontextprotocol.client.McpAsyncClient;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test of demo-legacy-webflux-app on a clean context.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemoLegacyWebFluxApplicationSmokeTest {

	@LocalServerPort
	private int port;

	@Test
	void asyncElicitationCycle() {
		McpAsyncClient client = McpClient
				.async(HttpClientStreamableHttpTransport.builder("http://localhost:" + this.port).endpoint("/mcp")
						.build())
				.elicitation(request -> Mono
						.just(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true))))
				.build();
		client.initialize().block(Duration.ofSeconds(10));

		StepVerifier.create(client.callTool(new CallToolRequest("destructive-sql-guard", Map.of())))
				.assertNext(result -> {
					assertThat(result.isError()).isFalse();
					assertThat(((TextContent) result.content().get(0)).text())
							.contains("Destructive SQL operations");
				})
				.verifyComplete();
	}
}