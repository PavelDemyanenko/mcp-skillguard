package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.ArrayList;
import java.util.List;

import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.github.paveldemyanenko.skillguard.core.SkillRegistry;
import io.github.paveldemyanenko.skillguard.elicitation.ModernMrtrElicitationHandler;
import io.modelcontextprotocol.modern.McpSchema.Tool;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.feature.McpAsyncTool;
import io.modelcontextprotocol.modern.server.feature.McpAsyncToolRepository;
import io.modelcontextprotocol.modern.server.feature.ToolsPage;
import reactor.core.publisher.Mono;

/**
 * Async variant of {@link SkillToolRepository} for {@code spring.ai.mcp.server.type=ASYNC}.
 * The MRTR handler performs in-memory operations only — non-blocking (WebFlux NFR).
 */
public class AsyncSkillToolRepository implements McpAsyncToolRepository {

	private final McpAsyncToolRepository delegate;

	private final SkillRegistry registry;

	private final SkillPrincipalResolver principalResolver;

	private final ModernMrtrElicitationHandler handler;

	private final int maxContextLength;

	public AsyncSkillToolRepository(McpAsyncToolRepository delegate, SkillRegistry registry,
			SkillPrincipalResolver principalResolver, ModernMrtrElicitationHandler handler, int maxContextLength) {
		this.delegate = delegate;
		this.registry = registry;
		this.principalResolver = principalResolver;
		this.handler = handler;
		this.maxContextLength = maxContextLength;
	}

	@Override
	public Mono<ToolsPage> list(McpRequestContext ctx, String cursor) {
		return this.delegate.list(ctx, cursor).map(page -> {
			SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
			List<Tool> tools = new ArrayList<>(page.tools());
			this.registry.findVisibleFor(principal).forEach(definition ->
					tools.add(SkillToolDefinitions.tool(definition, this.maxContextLength)));
			return ToolsPage.of(tools);
		});
	}

	@Override
	public Mono<McpAsyncTool> find(McpRequestContext ctx, String name) {
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		return this.registry.getVisible(name, principal)
				.map(skill -> Mono.just(McpAsyncTool.of(
						SkillToolDefinitions.tool(skill.definition(), this.maxContextLength),
						SkillToolDefinitions.requiredCapabilities(skill.definition()),
						(callCtx, request) -> Mono.fromCallable(() -> this.handler.handle(callCtx, request))
								.subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
								.map(McpAsyncResponse::result))))
				.orElseGet(() -> this.delegate.find(ctx, name));
	}
}