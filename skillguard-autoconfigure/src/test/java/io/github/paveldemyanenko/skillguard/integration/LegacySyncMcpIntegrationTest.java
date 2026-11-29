package io.github.paveldemyanenko.skillguard.integration;

import java.util.Map;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.ElicitResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for Legacy Sync (protocol 2025-11-25, STREAMABLE):
 * elicitation via McpSyncServerExchange, timeouts and fail-closed outcomes.
 */
@SpringBootTest(classes = LegacySyncMcpIntegrationTest.TestApp.class,
		webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = {
				"spring.autoconfigure.exclude=org.springframework.ai.mcp.server.webflux.autoconfigure.McpServerStreamableHttpWebFluxAutoConfiguration",
				"spring.ai.mcp.server.protocol=STREAMABLE",
				"spring.ai.mcp.server.type=SYNC",
				"mcp.skill.elicitation-timeout=10s",
				"mcp.skill.skills[0].name=sql-guard",
				"mcp.skill.skills[0].description=Safe destructive SQL",
				"mcp.skill.skills[0].instruction=SQL GUARD INSTRUCTION",
				"mcp.skill.skills[1].name=repo-guard",
				"mcp.skill.skills[1].description=Repo deletion guard",
				"mcp.skill.skills[1].instruction=REPO GUARD INSTRUCTION",
				"mcp.skill.skills[1].elicitation-strategy=CHALLENGE_TEXT_FORM",
				"mcp.skill.skills[1].challenge-field-name=targetRepo" })
class LegacySyncMcpIntegrationTest {

	@LocalServerPort
	private int port;

	private McpSyncClient client(ElicitResult response) {
		McpSyncClient client = McpClient
				.sync(HttpClientStreamableHttpTransport.builder("http://localhost:" + this.port).endpoint("/mcp")
						.build())
				.elicitation(request -> response).build();
		client.initialize();
		return client;
	}

	@Test
	void toolsListContainsSkills() {
		try (McpSyncClient client = client(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true)))) {
			assertThat(client.listTools().tools()).extracting(io.modelcontextprotocol.spec.McpSchema.Tool::name)
					.contains("sql-guard", "repo-guard");
		}
	}

	@Test
	void booleanFormElicitationAccepted() {
		try (McpSyncClient client = client(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", true)))) {
			CallToolResult result = client.callTool(new CallToolRequest("sql-guard", Map.of()));
			assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("SQL GUARD INSTRUCTION");
			assertThat(result.isError()).isFalse();
		}
	}

	@Test
	void confirmedFalseIsFailClosed() {
		try (McpSyncClient client = client(new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("confirmed", false)))) {
			CallToolResult result = client.callTool(new CallToolRequest("sql-guard", Map.of()));
			assertThat(result.isError()).isTrue();
			assertThat(((TextContent) result.content().get(0)).text()).contains("CONFIRMED_FALSE")
					.doesNotContain("SQL GUARD INSTRUCTION");
		}
	}

	@Test
	void declineIsFailClosed() {
		try (McpSyncClient client = client(new ElicitResult(ElicitResult.Action.DECLINE, Map.of()))) {
			CallToolResult result = client.callTool(new CallToolRequest("sql-guard", Map.of()));
			assertThat(result.isError()).isTrue();
			assertThat(((TextContent) result.content().get(0)).text()).contains("DECLINED");
		}
	}

	@Test
	void challengeTextFormAccepted() {
		try (McpSyncClient client = client(
				new ElicitResult(ElicitResult.Action.ACCEPT, Map.of("targetRepo", "core-db")))) {
			CallToolResult result = client
					.callTool(new CallToolRequest("repo-guard", Map.of("targetRepo", "core-db")));
			assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("REPO GUARD INSTRUCTION");
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableAutoConfiguration
	static class TestApp {
	}
}