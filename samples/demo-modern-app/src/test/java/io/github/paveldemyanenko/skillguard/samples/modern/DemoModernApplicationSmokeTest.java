package io.github.paveldemyanenko.skillguard.samples.modern;

import java.net.URI;
import java.util.Map;

import io.modelcontextprotocol.modern.McpSchema.CallToolResult;
import io.modelcontextprotocol.modern.McpSchema.ElicitResult;
import io.modelcontextprotocol.modern.McpSchema.TextContent;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.HttpClientMcpTransport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke-тест demo-modern-app на чистом окружении.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DemoModernApplicationSmokeTest {

	@LocalServerPort
	private int port;

	@Test
	void challengeSkillMrtrCycle() {
		McpSyncClient client = McpClient
				.sync(HttpClientMcpTransport.builder(URI.create("http://localhost:" + this.port + "/mcp")).build())
				.formElicitation(request -> ElicitResult.accept(Map.of("targetDatabase", "core-db")))
				.build();
		CallToolResult result = client.tool("destructive-sql-guard")
				.arguments(Map.of("targetDatabase", "core-db")).call();
		assertThat(result.isError()).isFalse();
		assertThat(((TextContent) result.content().get(0)).text()).contains("Регламент деструктивных SQL");
	}

	@Test
	void booleanSkillMrtrCycle() {
		McpSyncClient client = McpClient
				.sync(HttpClientMcpTransport.builder(URI.create("http://localhost:" + this.port + "/mcp")).build())
				.formElicitation(request -> ElicitResult.accept(Map.of("confirmed", true)))
				.build();
		CallToolResult result = client.tool("repo-delete-guard").call();
		assertThat(result.isError()).isFalse();
		assertThat(((TextContent) result.content().get(0)).text()).contains("резервная копия");
	}
}