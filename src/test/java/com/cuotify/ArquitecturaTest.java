package com.cuotify;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Las reglas de la arquitectura en capas, verificadas en cada build. Si alguien
 * rompe una, el build falla y el mensaje dice qué clase y qué dependencia.
 */
@AnalyzeClasses(packages = "com.cuotify", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule el_dominio_solo_usa_java_y_a_si_mismo =
            classes().that().resideInAPackage("com.cuotify.dominio..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("com.cuotify.dominio..", "java..")
                    .because("el dominio es el núcleo: sin frameworks ni otras capas, "
                            + "para que cambiar la base de datos o la API no lo toque");

    @ArchTest
    static final ArchRule la_aplicacion_solo_usa_java_y_el_dominio =
            classes().that().resideInAPackage("com.cuotify.aplicacion..")
                    .should().onlyDependOnClassesThat()
                    .resideInAnyPackage("com.cuotify.aplicacion..", "com.cuotify.dominio..", "java..")
                    .because("los casos de uso no conocen la infraestructura ni frameworks: "
                            + "la usan a través de interfaces que la infraestructura implementa");

    @ArchTest
    static final ArchRule nadie_depende_de_la_infraestructura =
            noClasses().that().resideInAnyPackage("com.cuotify.dominio..", "com.cuotify.aplicacion..")
                    .should().dependOnClassesThat().resideInAPackage("com.cuotify.infraestructura..")
                    .because("las dependencias apuntan hacia adentro: infraestructura → aplicación → dominio");

    @ArchTest
    static final ArchRule las_capas_no_tienen_ciclos =
            slices().matching("com.cuotify.(*)..").should().beFreeOfCycles();
}
