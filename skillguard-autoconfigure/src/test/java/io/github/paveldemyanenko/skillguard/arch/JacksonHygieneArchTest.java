package io.github.paveldemyanenko.skillguard.arch;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Гигиена зависимостей (AGENTS.md): Jackson 2 ({@code com.fasterxml.jackson.*}) запрещён
 * в основной ветке — только Jackson 3 ({@code tools.jackson.*}).
 */
@AnalyzeClasses(packages = "io.github.paveldemyanenko.skillguard", importOptions = ImportOption.DoNotIncludeTests.class)
class JacksonHygieneArchTest {

	@ArchTest
	static final ArchRule noJackson2Imports = noClasses().should()
			.dependOnClassesThat().resideInAPackage("com.fasterxml.jackson..")
			.because("Jackson 2 is forbidden; use Jackson 3 (tools.jackson.*)");
}