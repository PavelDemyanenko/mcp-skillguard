package io.modelcontextprotocol.modern.server;

import java.util.Map;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.modern.McpSchema.ClientCapabilities;

/**
 * Test-only фабрика {@link McpRequestContext} (конструктор package-private в SDK).
 */
public final class McpRequestContextTestFactory {

	private McpRequestContextTestFactory() {
	}

	public static McpRequestContext create(String method, String primitiveName, McpTransportContext transportContext) {
		return new McpRequestContext("req-1", method, "2026-07-28", ClientCapabilities.NONE, null, null,
				primitiveName, Map.of(), transportContext, false, false);
	}
}