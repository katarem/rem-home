package io.github.katarem.remhome;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Guards the hexagonal layering: dependencies only point inwards (infrastructure, application, domain). */
class ArchitectureTest {

    private static final String BASE_PACKAGE = "io.github.katarem.remhome";

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE_PACKAGE);
    }

    @Test
    void should_keep_domain_free_of_frameworks() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        "javax.persistence..",
                        "org.hibernate..",
                        "com.fasterxml.jackson..",
                        "tools.jackson..")
                .check(productionClasses);
    }

    @Test
    void should_not_depend_on_outer_layers_from_domain() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..application..", "..infrastructure..", BASE_PACKAGE + ".web..")
                .check(productionClasses);
    }

    @Test
    void should_not_depend_on_infrastructure_from_application() {
        noClasses()
                .that()
                .resideInAPackage("..application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..infrastructure..", BASE_PACKAGE + ".web..")
                .allowEmptyShould(true)
                .check(productionClasses);
    }

    @Test
    void should_not_depend_on_identity_infrastructure_from_other_business_contexts() {
        noClasses()
                .that()
                .resideInAnyPackage(
                        BASE_PACKAGE + ".catalog..", BASE_PACKAGE + ".settings..", BASE_PACKAGE + ".media..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage(BASE_PACKAGE + ".identity.infrastructure..")
                .check(productionClasses);
    }

    @Test
    void should_access_ldap_directory_only_from_avatar_infrastructure() {
        noClasses()
                .that()
                .resideOutsideOfPackage(BASE_PACKAGE + ".identity.infrastructure.avatar..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("javax.naming..")
                .check(productionClasses);
    }
}
