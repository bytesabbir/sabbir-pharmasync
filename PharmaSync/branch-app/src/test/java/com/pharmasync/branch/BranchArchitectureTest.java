package com.pharmasync.branch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class BranchArchitectureTest {

    private final JavaClasses classes = new ClassFileImporter().importPackages("com.pharmasync");

    @Test
    void sharedDomainMustNotDependOnBranchOrHeadOfficeOrSpring() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.pharmasync.shared..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("com.pharmasync.branch..", "com.pharmasync.headoffice..", "org.springframework..");
        rule.check(classes);
    }

    @Test
    void servicesAndPatternsMustNotDependOnControllers() {
        ArchRule rule = noClasses()
                .that().resideInAnyPackage("com.pharmasync.branch.service..", "com.pharmasync.branch.pattern..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.pharmasync.branch.controller..");
        rule.check(classes);
    }

    @Test
    void branchAppMustNotDependOnHeadOfficeApp() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.pharmasync.branch..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.pharmasync.headoffice..");
        rule.check(classes);
    }
}
