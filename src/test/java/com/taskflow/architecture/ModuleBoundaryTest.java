package com.taskflow.architecture;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.Architectures;
import org.junit.jupiter.api.Test;

/**
 * Enforceable version of "the modules are independently extractable".
 * If this fails, a module has reached into another module's internals and extracting it
 * would need a rewrite instead of a configuration change. Runs as part of `mvn test`.
 *
 * Notification is no longer a module of Core: it is a separate service that Core talks to only
 * through published events, so there is nothing left to check on that side.
 */
class ModuleBoundaryTest {

    private static final com.tngtech.archunit.core.domain.JavaClasses CLASSES =
            new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages("com.taskflow");

    @Test
    void modulesOnlyDependOnEachOthersPublicApi() {
        ArchRule rule = Architectures.layeredArchitecture()
                .consideringAllDependencies()
                .layer("UserInternal").definedBy("com.taskflow.user.domain..", "com.taskflow.user.repository..", "com.taskflow.user.service..")
                .layer("UserWeb").definedBy("com.taskflow.user.web..")
                .layer("UserApi").definedBy("com.taskflow.user")
                .layer("WorkspaceInternal").definedBy("com.taskflow.workspace.project..", "com.taskflow.workspace.task..", "com.taskflow.workspace.service..")
                .layer("WorkspaceWeb").definedBy("com.taskflow.workspace.web..")
                .layer("WorkspaceApi").definedBy("com.taskflow.workspace")

                // A module's internals are reachable only from that same module (its web layer,
                // its public API class, or itself). Other modules must go through the *ModuleApi.
                .whereLayer("UserInternal").mayOnlyBeAccessedByLayers("UserApi", "UserWeb", "UserInternal")
                .whereLayer("WorkspaceInternal").mayOnlyBeAccessedByLayers("WorkspaceApi", "WorkspaceWeb", "WorkspaceInternal");

        rule.check(CLASSES);
    }
}
