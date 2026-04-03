package com.ticketwar.backend.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class LayeredArchitectureTest {

  private static final String BASE_PACKAGE = "com.ticketwar.backend..";

  @Test
  void controllers_should_not_depend_on_repositories() {
    var importedClasses =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    noClasses()
        .that()
        .resideInAnyPackage("..controller..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("..repository..")
        .check(importedClasses);
  }

  @Test
  void services_should_not_depend_on_controllers() {
    var importedClasses =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    noClasses()
        .that()
        .resideInAnyPackage("..service..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("..controller..")
        .check(importedClasses);
  }

  @Test
  void repositories_should_not_depend_on_controller_or_service() {
    var importedClasses =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    noClasses()
        .that()
        .resideInAnyPackage("..repository..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("..controller..", "..service..")
        .check(importedClasses);
  }
}
