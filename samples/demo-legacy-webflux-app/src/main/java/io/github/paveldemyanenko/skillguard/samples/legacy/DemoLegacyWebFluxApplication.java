package io.github.paveldemyanenko.skillguard.samples.legacy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Demo-приложение Legacy Async WebFlux (MCP 2025-11-25):
 * fallback-инструменты с Elicitation через McpAsyncServerExchange, без блокировок event loop.
 */
@SpringBootApplication
public class DemoLegacyWebFluxApplication {

	public static void main(String[] args) {
		SpringApplication.run(DemoLegacyWebFluxApplication.class, args);
	}
}