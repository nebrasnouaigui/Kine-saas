package tn.kine;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.data.jpa.repository.Query;

/** Règles ADR-001 et ADR-002 / ADR-008. */
@AnalyzeClasses(packages = "tn.kine", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule commun_ne_depend_pas_des_modules = noClasses().that().resideInAPackage("tn.kine.commun..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.cabinet..", "tn.kine.utilisateur..", "tn.kine.audit..");

    @ArchTest
    static final ArchRule utilisateur_ne_touche_pas_aux_internes_des_autres_modules = noClasses()
            .that().resideInAPackage("tn.kine.utilisateur..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "tn.kine.audit.domain..", "tn.kine.audit.api..", "tn.kine.cabinet.domain..", "tn.kine.cabinet.api..");

    @ArchTest
    static final ArchRule audit_ne_touche_pas_aux_internes_des_autres_modules = noClasses()
            .that().resideInAPackage("tn.kine.audit..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "tn.kine.utilisateur..", "tn.kine.cabinet.domain..", "tn.kine.cabinet.api..");

    @ArchTest
    static final ArchRule cabinet_ne_depend_d_aucun_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.cabinet..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.utilisateur..", "tn.kine.audit..");

    @ArchTest
    static final ArchRule pas_d_entite_dans_les_dto = noClasses().that().resideInAPackage("..api..")
            .should().dependOnClassesThat().areAnnotatedWith(jakarta.persistence.Entity.class);

    @ArchTest
    static final ArchRule repositories_utilisateur_et_audit_sans_findById_ni_findAll = noMethods()
            .that().areDeclaredInClassesThat().resideInAnyPackage("tn.kine.utilisateur.domain..", "tn.kine.audit.domain..")
            .and().areDeclaredInClassesThat().areInterfaces()
            .should().haveNameMatching("findById|findAll|deleteById|getReferenceById").allowEmptyShould(true);

    @ArchTest
    static final ArchRule requetes_natives_interdites = methods().that().areAnnotatedWith(Query.class)
            .should(new com.tngtech.archunit.lang.ArchCondition<com.tngtech.archunit.core.domain.JavaMethod>("ne pas être natives") {
                @Override
                public void check(com.tngtech.archunit.core.domain.JavaMethod m, com.tngtech.archunit.lang.ConditionEvents ev) {
                    boolean natif = m.getAnnotationOfType(Query.class).nativeQuery();
                    if (natif) ev.add(com.tngtech.archunit.lang.SimpleConditionEvent.violated(m, m.getFullName() + " est native (ADR-002)"));
                }
            }).allowEmptyShould(true);
}
