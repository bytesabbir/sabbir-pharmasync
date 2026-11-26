package com.pharmasync.headoffice;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class HeadOfficeArchitectureTest {

    private final JavaClasses classes = new ClassFileImporter().importPackages("com.pharmasync");

    @Test
    void headOfficeMustNotDependOnBranchModule() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.pharmasync.headoffice..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.pharmasync.branch..");
        rule.check(classes);
    }

    @Test
    void conflictStrategiesAndServicesMustNotDependOnControllers() {
        ArchRule rule = noClasses()
                .that().resideInAnyPackage("com.pharmasync.headoffice.service..", "com.pharmasync.headoffice.conflict..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.pharmasync.headoffice.controller..");
        rule.check(classes);
    }
}
