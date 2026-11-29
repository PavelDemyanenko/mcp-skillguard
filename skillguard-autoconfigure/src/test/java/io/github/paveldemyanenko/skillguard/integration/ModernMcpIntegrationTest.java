package io.github.paveldemyanenko.skillguard.integration;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.elicitation.UrlVerification;
import io.github.paveldemyanenko.skillguard.nativeext.NativeSkillsFeature;
import io.modelcontextprotocol.modern.McpSchema.CallToolOutcome;
import io.modelcontextprotocol.modern.McpSchema.CallToolResult;
import io.modelcontextprotocol.modern.McpSchema.ElicitResult;
import io.modelcontextprotocol.modern.McpSchema.InputRequiredResult;
import io.modelcontextprotocol.modern.McpSchema.TextContent;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.HttpClientMcpTransport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test for the Modern protocol 2026-07-28: a real MCP server on
 * a random port, McpClient from SDK 2.2.0, discover / tools / resources / two-round MRTR
 * for all three strategies and -32021 rejection without client capabilities.
 */
@SpringBootTest(classes = ModernMcpIntegrationTest.TestApp.class,
		webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = {
				"spring.ai.mcp.server.protocol=MODERN",
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"spring.ai.mcp.server.modern.request-state-ttl=5m",
				"mcp.skill.skills[0].name=sql-guard",
				"mcp.skill.skills[0].description=Safe destructive SQL",
				"mcp.skill.skills[0].instruction=SQL GUARD INSTRUCTION",
				"mcp.skill.skills[0].elicitation-strategy=BOOLEAN_FORM",
				"mcp.skill.skills[1].name=repo-guard",
				"mcp.skill.skills[1].description=Repo deletion guard",
				"mcp.skill.skills[1].instruction=REPO GUARD INSTRUCTION",
				"mcp.skill.skills[1].elicitation-strategy=CHALLENGE_TEXT_FORM",
				"mcp.skill.skills[1].challenge-field-name=targetRepo",
				"mcp.skill.skills[2].name=payment-approval",
				"mcp.skill.skills[2].description=Payment approval",
				"mcp.skill.skills[2].instruction=PAYMENT INSTRUCTION",
				"mcp.skill.skills[2].elicitation-strategy=URL_REDIRECT",
				"mcp.skill.skills[2].confirmation-url-template=https://confirm.test/{requestId}" })
class ModernMcpIntegrationTest {

	@LocalServerPort
	private int port;

	private McpSyncClient client(boolean withElicitation) {
		var builder = McpClient.sync(HttpClientMcpTransport.builder(URI.create("http://localhost:" + this.port + "/mcp"))
				.connectTimeout(Duration.ofSeconds(10)).build());
		if (withElicitation) {
			builder.formElicitation(request -> ElicitResult.accept(Map.of("confirmed", true, "targetRepo", "core-db")))
					.urlElicitation(request -> ElicitResult.accept(Map.of()));
		}
		return builder.build();
	}

	@Test
	void discoverDeclaresSkillsExtension() {
		McpSyncClient client = client(true);
		{
			assertThat(client.discover().capabilities().extensions())
					.containsKey(NativeSkillsFeature.EXTENSION_ID);
		}
	}

	@Test
	void toolsListContainsSkillFallbacks() {
		McpSyncClient client = client(true);
		{
			assertThat(client.tools().list().tools()).extracting(io.modelcontextprotocol.modern.McpSchema.Tool::name)
					.contains("sql-guard", "repo-guard", "payment-approval");
		}
	}

	@Test
	void booleanFormMrtrFullCycle() {
		McpSyncClient client = client(true);
		{
			CallToolOutcome first = client.tool("sql-guard").callOnce();
			assertThat(first).isInstanceOf(InputRequiredResult.class);
			assertThat(((InputRequiredResult) first).requestState()).isNotBlank();

			CallToolResult result = client.tool("sql-guard").call();
			assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("SQL GUARD INSTRUCTION");
			assertThat(result.isError()).isFalse();
		}
	}

	@Test
	void challengeFormMrtrFullCycle() {
		McpSyncClient client = client(true);
		{
			CallToolResult result = client.tool("repo-guard").arguments(Map.of("targetRepo", "core-db")).call();
			assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("REPO GUARD INSTRUCTION");
		}
	}

	@Test
	void urlRedirectMrtrFullCycle() {
		McpSyncClient client = client(true);
		{
			CallToolOutcome first = client.tool("payment-approval").callOnce();
			assertThat(first).isInstanceOf(InputRequiredResult.class);
			CallToolResult result = client.tool("payment-approval").call();
			assertThat(((TextContent) result.content().get(0)).text()).isEqualTo("PAYMENT INSTRUCTION");
		}
	}

	@Test
	void confirmedFalseDoesNotReturnInstruction() {
		var transport = HttpClientMcpTransport.builder(URI.create("http://localhost:" + this.port + "/mcp")).build();
		McpSyncClient client = McpClient.sync(transport)
				.formElicitation(request -> ElicitResult.accept(Map.of("confirmed", false))).build();
		{
			CallToolResult result = client.tool("sql-guard").call();
			assertThat(result.isError()).isTrue();
			assertThat(((TextContent) result.content().get(0)).text()).contains("CONFIRMED_FALSE")
					.doesNotContain("SQL GUARD INSTRUCTION");
		}
	}

	@Test
	void clientWithoutElicitationCapabilityRejectedWith32021() {
		McpSyncClient client = client(false);
		{
			assertThatThrownBy(() -> client.tool("sql-guard").callOnce())
					.isInstanceOf(RuntimeException.class)
					.satisfies(ex -> assertThat(ex.getMessage().toLowerCase())
							.contains("missing required client capability"));
		}
	}

	@Test
	void skillResourcesReadableWithManifest() {
		McpSyncClient client = client(true);
		{
			assertThat(client.resources().list().resources())
					.extracting(io.modelcontextprotocol.modern.McpSchema.Resource::uri)
					.contains("skill://sql-guard/SKILL.md");
			var read = client.resource("skill://sql-guard/SKILL.md").read();
			assertThat(((io.modelcontextprotocol.modern.McpSchema.TextResourceContents) read.contents().get(0)).text())
					.isEqualTo("SQL GUARD INSTRUCTION");
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableAutoConfiguration
	static class TestApp {

		@Bean
		UrlElicitationVerifier urlElicitationVerifier() {
			return (requestId, initiator) -> UrlVerification.matched();
		}
	}
}