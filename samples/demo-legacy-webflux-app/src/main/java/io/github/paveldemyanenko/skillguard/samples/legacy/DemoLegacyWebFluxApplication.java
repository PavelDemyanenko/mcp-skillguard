package io.github.paveldemyanenko.skillguard.samples.legacy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Legacy Async WebFlux demo application (MCP 2025-11-25):
 * fallback tools with Elicitation via McpAsyncServerExchange, no event-loop blocking.
 */
@SpringBootApplication
public class DemoLegacyWebFluxApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoLegacyWebFluxApplication.class, args);
	}
}