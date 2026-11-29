package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.ArrayList;
import java.util.List;

import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.ModernMrtrElicitationHandler;
import io.modelcontextprotocol.modern.McpSchema.Tool;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.McpSyncTool;
import io.modelcontextprotocol.modern.server.feature.McpSyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsPage;

/**
 * Динамический репозиторий fallback-инструментов Modern.
 *
 * <p>Инструменты скиллов строятся из {@link SkillRegistry} на каждый запрос — runtime-регистрация
 * и tenant-фильтрация работают на tools/list и tools/call. Инструменты хостового приложения
 * делегируются базовому репозиторию.
 */
public class SkillToolRepository implements McpSyncToolRepository {

	private final McpSyncToolRepository delegate;

	private final SkillRegistry registry;

	private final SkillPrincipalResolver principalResolver;

	private final ModernMrtrElicitationHandler handler;

	private final int maxContextLength;

	public SkillToolRepository(McpSyncToolRepository delegate, SkillRegistry registry,
			SkillPrincipalResolver principalResolver, ModernMrtrElicitationHandler handler, int maxContextLength) {
		this.delegate = delegate;
		this.registry = registry;
		this.principalResolver = principalResolver;
		this.handler = handler;
		this.maxContextLength = maxContextLength;
	}

	@Override
	public ToolsPage list(McpRequestContext ctx, String cursor) {
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		List<Tool> tools = new ArrayList<>(this.delegate.list(ctx, cursor).tools());
		this.registry.findVisibleFor(principal).forEach(definition ->
				tools.add(SkillToolDefinitions.tool(definition, this.maxContextLength)));
		return ToolsPage.of(tools);
	}

	@Override
	public McpSyncTool find(McpRequestContext ctx, String name) {
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		return this.registry.getVisible(name, principal)
				.map(skill -> McpSyncTool.of(SkillToolDefinitions.tool(skill.definition(), this.maxContextLength),
						SkillToolDefinitions.requiredCapabilities(skill.definition()),
						(callCtx, request) -> McpSyncResponse.result(this.handler.handle(callCtx, request))))
				.orElseGet(() -> this.delegate.find(ctx, name));
	}
}