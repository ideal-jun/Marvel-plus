package com.marvel.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static com.marvel.architecture.ProductionClasses.*;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.*;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

class ModuleDependencyTest {

    @Test
    void applicationMustNotUseTransitiveToolkits() {
        noClasses().should().dependOnClassesThat().resideInAnyPackage("cn.hutool..", "org.dromara.hutool..")
            .check(ALL);
    }

    @Test
    void commonMustNotDependOnBusinessOrContracts() {
        // MapStruct 在业务模块里按源对象包名生成转换类，归属以编译产物为准。
        noClasses().that(DescribedPredicate.describe("来自公共模块", type ->
                type.getSource().orElseThrow().getUri().toString().contains("/marvel-common-")))
            .should().dependOnClassesThat(resideInAPackage("com.marvel..")
                .and(resideOutsideOfPackage("com.marvel.common..")))
            .check(ALL);
    }

    @ParameterizedTest
    @MethodSource("modules")
    void otherModulesAreAccessibleOnlyViaContracts(String module) {
        String own = "com.marvel." + module + "..";
        noClasses().that().resideInAPackage(own)
            .should().dependOnClassesThat(resideInAPackage("com.marvel..")
                .and(resideOutsideOfPackages(own, "com.marvel.common..", "com.marvel.*.api..")))
            .check(ALL);
    }

    static java.util.List<String> modules() {
        return MODULES;
    }

    @Test
    void implementationModulesAreAcyclic() {
        String[] packages = MODULES.stream().map(name -> "com.marvel." + name + "..").toArray(String[]::new);
        slices().matching("com.marvel.(*)..").should().beFreeOfCycles()
            .check(ALL.that(resideInAnyPackage(packages).and(resideOutsideOfPackage("com.marvel.*.api.."))));
    }
}
