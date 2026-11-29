package io.github.paveldemyanenko.skillguard.elicitation;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.modern.server.HmacRequestStateCodec;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpRequestContextTestFactory;
import io.modelcontextprotocol.modern.server.RequestStateCodec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RotatingRequestStateCodecTest {

	private static RequestStateCodec codec(String secret) {
		return HmacRequestStateCodec.builder().key(secret.getBytes(StandardCharsets.UTF_8))
				.ttl(Duration.ofMinutes(5)).jsonMapper(McpJsonDefaults.getMapper()).build();
	}

	@Test
	void opensStateSealedWithPreviousKey() {
		RequestStateCodec oldCodec = codec("old-secret-0123456789abcdef0123456789");
		RequestStateCodec newCodec = codec("new-secret-0123456789abcdef0123456789");
		McpRequestContext ctx = McpRequestContextTestFactory.create("tools/call", "skill", McpTransportContext.EMPTY);

		String sealedByOld = oldCodec.seal(ctx, "payload");
		RotatingRequestStateCodec rotating = new RotatingRequestStateCodec(List.of(newCodec, oldCodec));
		assertThat(rotating.open(ctx, sealedByOld)).isEqualTo("payload");

		String sealedByNew = rotating.seal(ctx, "payload2");
		assertThat(newCodec.open(ctx, sealedByNew)).isEqualTo("payload2");
		assertThat(oldCodec.open(ctx, sealedByNew)).isNull();
	}

	@Test
	void unknownKeyRejected() {
		RequestStateCodec codec = codec("secret-0123456789abcdef0123456789ab");
		McpRequestContext ctx = McpRequestContextTestFactory.create("tools/call", "skill", McpTransportContext.EMPTY);
		String sealed = codec.seal(ctx, "payload");
		RotatingRequestStateCodec rotating = new RotatingRequestStateCodec(
				List.of(codec("another-secret-0123456789abcdef0123")));
		assertThat(rotating.open(ctx, sealed)).isNull();
	}
}