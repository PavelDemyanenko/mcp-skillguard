package io.github.paveldemyanenko.skillguard.autoconfigure;

import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.elicitation.UrlVerification;
import io.github.paveldemyanenko.skillguard.nativeext.NativeSkillsServerCustomizer;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import io.modelcontextprotocol.modern.server.feature.McpAsyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.McpChangeFeed;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.server.common.autoconfigure.properties.McpServerModernProperties;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class SkillModernMcpAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(SkillStarterAutoConfiguration.class,
					SkillModernMcpAutoConfiguration.class))
			.withUserConfiguration(ModernInfrastructure.class)
			.withPropertyValues("spring.ai.mcp.server.protocol=MODERN",
					"mcp.skill.skills[0].name=demo", "mcp.skill.skills[0].description=d",
					"mcp.skill.skills[0].instruction=body");

	@Test
	void failsFastWithoutRequestStateSecret() {
		this.runner.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void failsFastWithShortSecret() {
		this.runner.withPropertyValues("spring.ai.mcp.server.modern.request-state-secret=short")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void codecCreatedWithValidSecret() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef")
				.run(context -> assertThat(context).hasSingleBean(RequestStateCodec.class));
	}

	@Test
	void rotationWithPreviousSecrets() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"mcp.skill.modern.request-state-previous-secrets[0]=abcdef0123456789abcdef0123456789")
				.run(context -> assertThat(context).hasSingleBean(RequestStateCodec.class));
	}

	@Test
	void syncRepositoriesByDefault() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef")
				.run(context -> assertThat(context).hasSingleBean(McpSyncToolRepository.class));
	}

	@Test
	void asyncRepositoriesWhenTypeAsync() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"spring.ai.mcp.server.type=ASYNC")
				.run(context -> assertThat(context).hasSingleBean(McpAsyncToolRepository.class));
	}

	@Test
	void nativeOnlySkipsFallbackRepositories() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"mcp.skill.publication-mode=NATIVE_ONLY")
				.run(context -> {
					assertThat(context).doesNotHaveBean(McpSyncToolRepository.class);
					assertThat(context).hasSingleBean(NativeSkillsServerCustomizer.class);
				});
	}

	@Test
	void toolFallbackOnlySkipsNativeCustomizer() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"mcp.skill.publication-mode=TOOL_FALLBACK_ONLY")
				.run(context -> {
					assertThat(context).doesNotHaveBean(NativeSkillsServerCustomizer.class);
					assertThat(context).hasSingleBean(McpSyncToolRepository.class);
				});
	}

	@Test
	void urlSkillWithoutVerifierFailsFast() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"mcp.skill.skills[0].elicitation-strategy=URL_REDIRECT",
				"mcp.skill.skills[0].confirmation-url-template=https://x/{requestId}")
				.run(context -> assertThat(context).hasFailed());
	}

	@Test
	void urlSkillWithVerifierStarts() {
		this.runner.withPropertyValues(
				"spring.ai.mcp.server.modern.request-state-secret=0123456789abcdef0123456789abcdef",
				"mcp.skill.skills[0].elicitation-strategy=URL_REDIRECT",
				"mcp.skill.skills[0].confirmation-url-template=https://x/{requestId}")
				.withBean(UrlElicitationVerifier.class, () -> (requestId, initiator) -> UrlVerification.matched())
				.run(context -> assertThat(context).hasNotFailed());
	}

	@Configuration(proxyBeanMethods = false)
	static class ModernInfrastructure {

		@Bean
		McpServerModernProperties mcpServerModernProperties() {
			return new McpServerModernProperties();
		}

		@Bean
		McpChangeFeed mcpChangeFeed() {
			return new McpChangeFeed();
		}
	}
}