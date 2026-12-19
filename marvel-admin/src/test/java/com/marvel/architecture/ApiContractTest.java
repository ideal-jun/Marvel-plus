package com.marvel.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.stereotype.Service;

import java.util.stream.Stream;
import static com.marvel.architecture.ProductionClasses.ALL;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.*;

class ApiContractTest {
    private static final String API = "com.marvel.*.api..";

    @Test
    void contractsMustNotReachImplementations() {
        noClasses().that().resideInAPackage(API)
            .should().dependOnClassesThat(resideInAPackage("com.marvel..")
                .and(resideOutsideOfPackages(API, "com.marvel.common.."))).check(ALL);
    }

    @Test
    void contractsContainNoPersistenceOrHttpEndpoints() {
        noClasses().that().resideInAPackage(API)
            .should().haveSimpleNameEndingWith("Mapper")
            .orShould().haveSimpleNameEndingWith("Controller")
            .orShould().dependOnClassesThat().resideInAnyPackage(
                "org.apache.ibatis..", "com.baomidou.mybatisplus..", "org.springframework.web.bind.annotation..")
            .check(ALL);
    }

    static Stream<JavaClass> contracts() {
        return ALL.stream().filter(resideInAPackage("com.marvel.*.api"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("contracts")
    void eachApiHasOneLocalServiceAndImplementation(JavaClass contract) throws Exception {
        assertTrue(contract.isInterface() && contract.getSimpleName().endsWith("Api"), contract.getName());
        String owner = contract.getPackageName().replaceFirst("[.]api$", ".service");
        var services = ALL.stream().filter(type -> type.getPackageName().equals(owner))
            .filter(type -> type.isAssignableTo(contract.getName())).toList();
        assertEquals(1, services.size(), contract.getName());
        JavaClass service = services.getFirst();
        assertEquals(contract.getSimpleName(), service.getSimpleName()
            .replaceFirst("^Sys", "").replaceFirst("Service$", "Api"));
        assertService(service);
    }

    @Test
    void everyLocalServiceHasATraditionalImplementation() throws Exception {
        for (JavaClass service : ALL.that(resideInAPackage("com.marvel.*.service"))) {
            if (service.getSimpleName().endsWith("Service") && !service.getPackageName().startsWith("com.marvel.common.")) {
                assertService(service);
            }
        }
    }

    private void assertService(JavaClass service) throws ClassNotFoundException {
        assertTrue(service.isInterface(), service.getName());
        String name = service.getPackageName() + ".impl." + service.getSimpleName() + "Impl";
        Class<?> impl = Class.forName(name, false, getClass().getClassLoader());
        assertTrue(service.reflect().isAssignableFrom(impl), name);
        assertTrue(impl.isAnnotationPresent(Service.class), name);
    }
}
