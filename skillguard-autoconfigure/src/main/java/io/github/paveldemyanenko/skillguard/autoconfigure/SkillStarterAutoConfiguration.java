package io.github.paveldemyanenko.skillguard.autoconfigure;

import java.util.LinkedHashSet;

import io.github.paveldemyanenko.skillguard.core.DefaultSkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.DefaultSkillResourceLoader;
import io.github.paveldemyanenko.skillguard.core.SkillAccessAuthorizer;
import io.github.paveldemyanenko.skillguard.core.SkillDefinition;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.core.SkillResourceLoader;
import io.github.paveldemyanenko.skillguard.elicitation.DefaultOperationContextSanitizer;
import io.github.paveldemyanenko.skillguard.elicitation.OperationContextSanitizer;
import io.github.paveldemyanenko.skillguard.metrics.MicrometerSkillMetrics;
import io.github.paveldemyanenko.skillguard.metrics.NoOpSkillMetrics;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.github.paveldemyanenko.skillguard.policy.NoOpSkillPolicyValidator;
import io.github.paveldemyanenko.skillguard.policy.SkillPolicyValidator;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

/**
 * Base starter auto-configuration: registry core, SPI defaults and metrics.
 *
 * <p>Activates when a Spring AI MCP Server is on the classpath and {@code mcp.skill.enabled=true}
 * (default). No {@code @ComponentScan}; every bean is explicit and overridable.
 */
@AutoConfiguration
@ConditionalOnClass({ McpServerCustomizer.class, io.modelcontextprotocol.common.McpTransportContext.class })
@ConditionalOnProperty(prefix = "mcp.skill", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SkillStarterProperties.class)
public class SkillStarterAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public SkillResourceLoader skillResourceLoader(ResourceLoader resourceLoader, SkillStarterProperties properties) {
		return new DefaultSkillResourceLoader(resourceLoader, properties.getMaxSkillSizeBytes());
	}

	@Bean
	@ConditionalOnMissingBean
	public SkillAccessAuthorizer skillAccessAuthorizer() {
		return new DefaultSkillAccessAuthorizer();
	}

	@Bean
	@ConditionalOnMissingBean
	public SkillPrincipalResolver skillPrincipalResolver() {
		return new DefaultSkillPrincipalResolver();
	}

	@Bean
	@ConditionalOnMissingBean
	public SkillPolicyValidator skillPolicyValidator() {
		return new NoOpSkillPolicyValidator();
	}

	@Bean
	@ConditionalOnMissingBean
	public OperationContextSanitizer operationContextSanitizer(SkillStarterProperties properties) {
		return new DefaultOperationContextSanitizer(properties.getMaxContextLength());
	}

	@Bean
	@ConditionalOnMissingBean
	public SkillRegistry skillRegistry(SkillResourceLoader resourceLoader, SkillAccessAuthorizer accessAuthorizer,
			SkillPolicyValidator policyValidator, SkillStarterProperties properties) {
		SkillRegistry registry = new SkillRegistry(resourceLoader, accessAuthorizer, policyValidator,
				properties.getPolicy().getMode());
		for (SkillStarterProperties.Skill skill : properties.getSkills()) {
			registry.register(toDefinition(skill));
		}
		return registry;
	}

	@Bean
	@ConditionalOnMissingBean(SkillMetrics.class)
	public SkillMetrics noOpSkillMetrics() {
		return new NoOpSkillMetrics();
	}

	private static SkillDefinition toDefinition(SkillStarterProperties.Skill skill) {
		return SkillDefinition.builder(skill.getName(), skill.getDescription())
				.instruction(skill.getInstruction())
				.instructionLocation(skill.getInstructionLocation())
				.references(skill.getReferences())
				.allowedTenants(new LinkedHashSet<>(skill.getAllowedTenants()))
				.requiredAuthorities(new LinkedHashSet<>(skill.getRequiredAuthorities()))
				.requireConfirmation(skill.isRequireConfirmation())
				.elicitationStrategy(skill.getElicitationStrategy())
				.challengeFieldName(skill.getChallengeFieldName())
				.challengePrompt(skill.getChallengePrompt())
				.confirmationPrompt(skill.getConfirmationPrompt())
				.confirmationUrlTemplate(skill.getConfirmationUrlTemplate())
				.acceptOperationContext(skill.isAcceptOperationContext())
				.build();
	}

	/** Micrometer metrics when a {@link MeterRegistry} is present. */
	@Configuration(proxyBeanMethods = false)
	@ConditionalOnClass(MeterRegistry.class)
	@ConditionalOnBean(MeterRegistry.class)
	static class MicrometerSkillMetricsConfiguration {

		@Bean
		@ConditionalOnMissingBean(SkillMetrics.class)
		SkillMetrics micrometerSkillMetrics(MeterRegistry meterRegistry) {
			return new MicrometerSkillMetrics(meterRegistry);
		}
	}
}