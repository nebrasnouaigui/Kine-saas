package tn.kine.demo;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import tn.kine.audit.service.AuditAmorcageDemo;
import tn.kine.patient.service.PatientDemo;
import tn.kine.facturation.service.EncaissementDemo;
import tn.kine.priseencharge.service.PecDemo;
import tn.kine.rendezvous.service.AgendaDemo;
import tn.kine.utilisateur.service.UtilisateurDemo;

/** Les chemins d'écriture « historique » du chargeur de démo n'existent et ne sont atteignables que dans le profil demo. */
@AnalyzeClasses(packages = "tn.kine", importOptions = ImportOption.DoNotIncludeTests.class)
class IsolationProfilDemoTest {

    @ArchTest
    static final ArchRule chemins_demo_reserves_au_profil_demo = classes()
            .that().areAssignableTo(AuditAmorcageDemo.class).or().areAssignableTo(UtilisateurDemo.class)
            .or().areAssignableTo(PatientDemo.class).or().areAssignableTo(AgendaDemo.class).or().areAssignableTo(PecDemo.class).or().areAssignableTo(EncaissementDemo.class).or().areAssignableTo(DemoDataLoader.class)
            .should().beAnnotatedWith(org.springframework.context.annotation.Profile.class)
            .andShould(new com.tngtech.archunit.lang.ArchCondition<com.tngtech.archunit.core.domain.JavaClass>("être limités au profil demo") {
                @Override
                public void check(com.tngtech.archunit.core.domain.JavaClass c, com.tngtech.archunit.lang.ConditionEvents ev) {
                    String[] v = c.getAnnotationOfType(org.springframework.context.annotation.Profile.class).value();
                    if (!java.util.Arrays.equals(v, new String[] {"demo"})) {
                        ev.add(com.tngtech.archunit.lang.SimpleConditionEvent.violated(c, c.getName() + " n'est pas @Profile(\"demo\")"));
                    }
                }
            });

    @ArchTest
    static final ArchRule seul_le_package_demo_appelle_les_chemins_demo = noClasses()
            .that().resideOutsideOfPackages("tn.kine.demo..")
            .and().doNotHaveFullyQualifiedName(AuditAmorcageDemo.class.getName())
            .and().doNotHaveFullyQualifiedName(UtilisateurDemo.class.getName())
            .and().doNotHaveFullyQualifiedName(PatientDemo.class.getName())
            .and().doNotHaveFullyQualifiedName(AgendaDemo.class.getName())
            .and().doNotHaveFullyQualifiedName(PecDemo.class.getName())
            .and().doNotHaveFullyQualifiedName(EncaissementDemo.class.getName())
            .should().dependOnClassesThat().haveFullyQualifiedName(AuditAmorcageDemo.class.getName())
            .orShould().dependOnClassesThat().haveFullyQualifiedName(UtilisateurDemo.class.getName())
            .orShould().dependOnClassesThat().haveFullyQualifiedName(PatientDemo.class.getName())
            .orShould().dependOnClassesThat().haveFullyQualifiedName(AgendaDemo.class.getName())
            .orShould().dependOnClassesThat().haveFullyQualifiedName(PecDemo.class.getName())
            .orShould().dependOnClassesThat().haveFullyQualifiedName(EncaissementDemo.class.getName());
}
