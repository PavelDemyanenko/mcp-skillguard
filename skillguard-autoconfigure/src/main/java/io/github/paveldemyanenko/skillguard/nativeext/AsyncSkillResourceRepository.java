package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.ArrayList;
import java.util.List;

import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.modern.McpSchema.Resource;
import io.modelcontextprotocol.modern.McpSchema.TextResourceContents;
import io.modelcontextprotocol.modern.server.McpAsyncResponse;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.feature.McpAsyncResource;
import io.modelcontextprotocol.modern.server.feature.McpAsyncResourceRepository;
import io.modelcontextprotocol.modern.server.feature.ResourceTemplatesPage;
import io.modelcontextprotocol.modern.server.feature.ResourcesPage;
import reactor.core.publisher.Mono;

/**
 * Async variant of {@link SkillResourceRepository} for {@code spring.ai.mcp.server.type=ASYNC}.
 */
public class AsyncSkillResourceRepository implements McpAsyncResourceRepository {

	private final McpAsyncResourceRepository delegate;

	private final SkillResourceAccess access;

	private final SkillPrincipalResolver principalResolver;

	public AsyncSkillResourceRepository(McpAsyncResourceRepository delegate, SkillResourceAccess access,
			SkillPrincipalResolver principalResolver) {
		this.delegate = delegate;
		this.access = access;
		this.principalResolver = principalResolver;
	}

	@Override
	public Mono<ResourcesPage> list(McpRequestContext ctx, String cursor) {
		return this.delegate.list(ctx, cursor).map(page -> {
			SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
			List<Resource> resources = new ArrayList<>(page.resources());
			resources.addAll(this.access.visibleResources(principal));
			return ResourcesPage.of(resources);
		});
	}

	@Override
	public Mono<ResourceTemplatesPage> listTemplates(McpRequestContext ctx, String cursor) {
		return this.delegate.listTemplates(ctx, cursor);
	}

	@Override
	public Mono<McpAsyncResource> find(McpRequestContext ctx, String uri) {
		if (!SkillResourceAccess.isSkillUri(uri)) {
			return this.delegate.find(ctx, uri);
		}
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		String content = this.access.read(uri, principal)
				.orElseThrow(() -> McpException.invalidParams("Unknown resource: " + uri));
		return Mono.just(McpAsyncResource.of((readCtx, request) -> Mono.just(McpAsyncResponse.result(ReadResourceResult
				.builder(List.of(TextResourceContents.builder(uri, content)
						.mimeType(SkillResourceAccess.mimeType()).build()))
				.build()))));
	}

	@Override
	public boolean supportsSubscribe() {
		return this.delegate.supportsSubscribe();
	}

	@Override
	public boolean supportsCompletion() {
		return this.delegate.supportsCompletion();
	}
}