package com.fhfelipefh.testmcp.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ArchitectureTest {

    private static JavaClasses importedClasses;

    @BeforeAll
    static void setup() {
        importedClasses = new ClassFileImporter()
                .importPath(Path.of("build", "classes", "java", "main"));
    }

    @Test
    void classesMustBeImported() {
        assertFalse(importedClasses.isEmpty());
    }

    @Test
    void commonCodeMustNotDependOnClientOrMinecraft() {
        noClasses()
                .should().dependOnClassesThat().resideInAnyPackage("..client..", "net.minecraft..", "net.fabricmc..")
                .check(importedClasses);
    }

    @Test
    void protocolMustNotDependOnScenarios() {
        noClasses()
                .that().resideInAPackage("..mcp..")
                .should().dependOnClassesThat().resideInAPackage("..scenario..")
                .check(importedClasses);
    }

    @Test
    void securityMustNotDependOnScenariosOrMemory() {
        noClasses()
                .that().resideInAPackage("..security..")
                .should().dependOnClassesThat().resideInAnyPackage("..scenario..", "..memory..")
                .check(importedClasses);
    }
}
