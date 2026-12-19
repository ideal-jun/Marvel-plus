package com.marvel.architecture;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import static com.marvel.architecture.ProductionClasses.ALL;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;

class LayerDependencyTest {

    @Test
    void controllersAndBootstrapNeverAccessBusinessMappers() {
        noClasses().that().areAnnotatedWith(RestController.class)
            .or().resideInAnyPackage("com.marvel", "com.marvel.web..", "com.marvel.*.controller..")
            .should().dependOnClassesThat().resideInAPackage("com.marvel.*.mapper..").check(ALL);
    }

    @Test
    void mappersCannotCallServices() {
        noClasses().that().resideInAPackage("com.marvel.*.mapper..")
            .should().dependOnClassesThat().resideInAPackage("com.marvel.*.service..").check(ALL);
    }

    @Test
    void servicesCannotCallControllers() {
        noClasses().that().resideInAPackage("com.marvel.*.service..").or().areAnnotatedWith(Service.class)
            .should().dependOnClassesThat().resideInAPackage("com.marvel.*.controller..")
            .orShould().dependOnClassesThat().areAnnotatedWith(RestController.class).check(ALL);
    }

    @Test
    void businessClassesUseConstructorInjection() {
        noFields().that().areDeclaredInClassesThat()
            .resideInAnyPackage("com.marvel.auth..", "com.marvel.system..", "com.marvel.resource..", "com.marvel.workflow..")
            .should().beAnnotatedWith(Autowired.class)
            .orShould().beAnnotatedWith(Resource.class)
            .orShould().beAnnotatedWith("jakarta.inject.Inject").check(ALL);
    }

    @Test
    void clientsUseInterfaces() {
        noClasses().that().resideInAnyPackage("com.marvel.*.controller..", "com.marvel.*.listener..")
            .should().dependOnClassesThat().resideInAPackage("com.marvel.*.service.impl..").check(ALL);
    }
}
