package io.github.paveldemyanenko.skillguard.nativeext;

import java.util.ArrayList;
import java.util.List;

import io.github.paveldemyanenko.skillguard.core.SkillPrincipal;
import io.github.paveldemyanenko.skillguard.core.SkillPrincipalResolver;
import io.modelcontextprotocol.modern.McpException;
import io.modelcontextprotocol.modern.McpSchema.ReadResourceResult;
import io.modelcontextprotocol.modern.McpSchema.Resource;
import io.modelcontextprotocol.modern.McpSchema.TextResourceContents;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.McpSyncResource;
import io.modelcontextprotocol.modern.server.feature.McpSyncResourceRepository;
import io.modelcontextprotocol.modern.server.feature.ResourceTemplatesPage;
import io.modelcontextprotocol.modern.server.feature.ResourcesPage;

/**
 * Динамический репозиторий ресурсов Modern: файлы скиллов ({@code skill://<name>/<path>})
 * плюс ресурсы хостового приложения. Tenant-фильтрация на resources/list и
 * resources/read ; отказ не раскрывает существование скилла.
 */
public class SkillResourceRepository implements McpSyncResourceRepository {

	private final McpSyncResourceRepository delegate;

	private final SkillResourceAccess access;

	private final SkillPrincipalResolver principalResolver;

	public SkillResourceRepository(McpSyncResourceRepository delegate, SkillResourceAccess access,
			SkillPrincipalResolver principalResolver) {
		this.delegate = delegate;
		this.access = access;
		this.principalResolver = principalResolver;
	}

	@Override
	public ResourcesPage list(McpRequestContext ctx, String cursor) {
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		List<Resource> resources = new ArrayList<>(this.delegate.list(ctx, cursor).resources());
		resources.addAll(this.access.visibleResources(principal));
		return ResourcesPage.of(resources);
	}

	@Override
	public ResourceTemplatesPage listTemplates(McpRequestContext ctx, String cursor) {
		return this.delegate.listTemplates(ctx, cursor);
	}

	@Override
	public McpSyncResource find(McpRequestContext ctx, String uri) {
		if (!SkillResourceAccess.isSkillUri(uri)) {
			return this.delegate.find(ctx, uri);
		}
		SkillPrincipal principal = this.principalResolver.resolve(ctx.transportContext());
		String content = this.access.read(uri, principal)
				.orElseThrow(() -> McpException.invalidParams("Unknown resource: " + uri));
		return McpSyncResource.of((readCtx, request) -> McpSyncResponse.result(ReadResourceResult
				.builder(List.of(TextResourceContents.builder(uri, content)
						.mimeType(SkillResourceAccess.mimeType()).build()))
				.build()));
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