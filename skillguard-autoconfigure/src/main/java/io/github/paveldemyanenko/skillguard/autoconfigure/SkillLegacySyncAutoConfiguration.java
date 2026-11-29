package io.github.paveldemyanenko.skillguard.autoconfigure;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.paveldemyanenko.skillguard.audit.SkillAuditLogger;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.LegacySyncElicitationHandler;
import io.github.paveldemyanenko.skillguard.elicitation.LegacySyncToolSynchronizer;
import io.github.paveldemyanenko.skillguard.elicitation.LegacyToolSpecifications;
import io.github.paveldemyanenko.skillguard.elicitation.OperationContextSanitizer;
import io.github.paveldemyanenko.skillguard.elicitation.UrlElicitationVerifier;
import io.github.paveldemyanenko.skillguard.metrics.SkillMetrics;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServer;
import org.springframework.ai.mcp.customizer.McpSyncServerCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;

/**
 * Auto-configuration for Legacy Sync (MCP 2025-06-18 / 2025-11-25):
 * fallback tools with Elicitation via McpSyncServerExchange, tenant filtering
 * on tools/list and runtime synchronization with notifications/tools/list_changed.
 */
@AutoConfiguration(after = SkillStarterAutoConfiguration.class)
@ConditionalOnClass({ McpSyncServer.class, McpSyncServerCustomizer.class })
@Conditional(LegacyToolFallbackCondition.class)
@ConditionalOnBean(SkillRegistry.class)
@ConditionalOnProperty(prefix = "spring.ai.mcp.server", name = "type", havingValue = "SYNC", matchIfMissing = true)
public class SkillLegacySyncAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public SkillAuditLogger skillAuditLogger() {
		return new SkillAuditLogger();
	}

	@Bean(destroyMethod = "close")
	@ConditionalOnMissingBean
	public LegacySyncElicitationHandler legacySyncElicitationHandler(SkillRegistry registry,
			SkillPrincipalResolver principalResolver, OperationContextSanitizer sanitizer, SkillMetrics metrics,
			SkillAuditLogger auditLogger, ObjectProvider<UrlElicitationVerifier> urlVerifier,
			SkillStarterProperties properties) {
		return new LegacySyncElicitationHandler(registry, principalResolver, sanitizer, metrics, auditLogger,
				urlVerifier.getIfAvailable(), properties.getElicitationTimeout(),
				properties.getOnElicitationUnsupported());
	}

	@Bean
	public List<McpServerFeatures.SyncToolSpecification> skillLegacySyncTools(SkillRegistry registry,
			LegacySyncElicitationHandler handler, SkillStarterProperties properties) {
		return registry.findAll().stream()
				.map(definition -> LegacyToolSpecifications.sync(definition, handler,
						properties.getMaxContextLength()))
				.toList();
	}

	@Bean
	public McpSyncServerCustomizer skillLegacySyncServerCustomizer(SkillRegistry registry,
			SkillPrincipalResolver principalResolver) {
		return specification -> specification.addToolFilter((transportContext, tool) -> {
			Set<String> skillNames = registry.findAll().stream().map(definition -> definition.name())
					.collect(Collectors.toSet());
			if (!skillNames.contains(tool.name())) {
				return true;
			}
			return registry.getVisible(tool.name(), principalResolver.resolve(transportContext)).isPresent();
		});
	}

	@Bean
	public LegacySyncToolSynchronizer legacySyncToolSynchronizer(SkillRegistry registry,
			LegacySyncElicitationHandler handler, ObjectProvider<McpSyncServer> serverProvider,
			SkillStarterProperties properties) {
		return new LegacySyncToolSynchronizer(registry, handler, serverProvider, properties.getMaxContextLength());
	}
}