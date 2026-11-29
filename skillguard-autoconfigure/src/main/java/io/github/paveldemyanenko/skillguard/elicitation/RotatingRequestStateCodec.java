package io.github.paveldemyanenko.skillguard.elicitation;

import java.util.List;

import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import org.jspecify.annotations.Nullable;

/**
 * Ротация ключей requestState: запечатывание активным ключом,
 * открытие — активным, затем предыдущими. Поддержка бесшовной ротации секрета в кластере.
 */
public class RotatingRequestStateCodec implements RequestStateCodec {

	private final List<RequestStateCodec> delegates;

	public RotatingRequestStateCodec(List<RequestStateCodec> delegates) {
		if (delegates.isEmpty()) {
			throw new IllegalArgumentException("At least one request-state key is required");
		}
		this.delegates = List.copyOf(delegates);
	}

	@Override
	public String seal(McpRequestContext ctx, String state) {
		return this.delegates.get(0).seal(ctx, state);
	}

	@Override
	public @Nullable String open(McpRequestContext ctx, String sealed) {
		for (RequestStateCodec delegate : this.delegates) {
			String opened = delegate.open(ctx, sealed);
			if (opened != null) {
				return opened;
			}
		}
		return null;
	}
}