package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import tn.kine.AbstractIntegrationTest;
import tn.kine.audit.service.AuditAmorcageDemo;
import tn.kine.patient.service.PatientDemo;
import tn.kine.priseencharge.service.PecDemo;
import tn.kine.rendezvous.service.AgendaDemo;
import tn.kine.utilisateur.service.UtilisateurDemo;

/** Hors profil demo (ici : profil test seul), les beans d'écriture « historique » n'existent pas dans le contexte. */
class AucunBeanDemoHorsProfilTest extends AbstractIntegrationTest {

    @Autowired ApplicationContext contexte;

    @Test
    void aucun_bean_demo_hors_profil_demo() {
        assertThat(contexte.getBeanNamesForType(AuditAmorcageDemo.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(UtilisateurDemo.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(PatientDemo.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(AgendaDemo.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(PecDemo.class)).isEmpty();
        assertThat(contexte.getBeanNamesForType(DemoDataLoader.class)).isEmpty();
    }
}
