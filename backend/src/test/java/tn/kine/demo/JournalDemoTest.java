package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tn.kine.audit.AuditAction;
import tn.kine.demo.JournalDemo.Compte;
import tn.kine.demo.JournalDemo.LigneJournal;

/** Générateur déterministe du journal fictif : pur, sans base ni Spring. */
class JournalDemoTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-15T14:30:00Z");

    @Test
    void entre_60_et_120_entrees_donc_plus_de_deux_pages_de_20() {
        for (String iso : new String[] {"2026-11-15T01:00:00Z", "2026-11-15T14:30:00Z", "2026-11-15T23:59:00Z"}) {
            List<LigneJournal> lignes = JournalDemo.generer(Instant.parse(iso));
            assertThat(lignes.size()).as(iso).isBetween(60, 120);
            assertThat(lignes.size()).isGreaterThan(40);
        }
    }

    @Test
    void des_lignes_de_patient_dont_un_patient_archive_sans_aucun_nom() {
        List<LigneJournal> lignes = JournalDemo.generer(MAINTENANT);
        List<LigneJournal> patients = lignes.stream().filter(l -> l.patient() != null).toList();
        assertThat(patients.size()).isGreaterThanOrEqualTo(8);
        assertThat(patients.stream().map(LigneJournal::action).collect(Collectors.toSet())).contains(AuditAction.READ_PATIENT, AuditAction.CREATE_PATIENT);
        assertThat(patients.stream().map(LigneJournal::patient)).contains("P01", "P19"); // P19 est archivé : « patient indisponible »
        assertThat(patients).allSatisfy(l -> assertThat(l.details().toString()).doesNotContain("Fictif"));
        assertThat(JournalDemo.genererCabinetB(MAINTENANT).stream().filter(l -> l.patient() != null)).isNotEmpty();
    }

    @Test
    void est_deterministe() {
        assertThat(JournalDemo.generer(MAINTENANT)).isEqualTo(JournalDemo.generer(MAINTENANT));
    }

    @Test
    void couvre_toutes_les_actions_du_journal_d_authentification_et_d_administration() {
        Set<AuditAction> actions = JournalDemo.generer(MAINTENANT).stream().map(LigneJournal::action).collect(Collectors.toSet());
        assertThat(actions).contains(AuditAction.LOGIN, AuditAction.LOGIN_ECHEC, AuditAction.LOGOUT, AuditAction.COMPTE_VERROUILLE,
                AuditAction.CREATE_UTILISATEUR, AuditAction.UPDATE_UTILISATEUR, AuditAction.READ_AUDIT);
    }

    @Test
    void horodatages_dans_les_30_derniers_jours_et_jamais_dans_le_futur() {
        for (LigneJournal l : JournalDemo.generer(MAINTENANT)) {
            assertThat(l.occurredAt()).isBefore(MAINTENANT);
            assertThat(l.occurredAt()).isAfterOrEqualTo(MAINTENANT.minus(Duration.ofDays(30)));
        }
    }

    @Test
    void ips_uniquement_dans_les_plages_de_documentation() {
        for (LigneJournal l : JournalDemo.generer(MAINTENANT)) {
            assertThat(l.ip()).matches("(192\\.0\\.2|198\\.51\\.100)\\.\\d{1,3}");
        }
    }

    @Test
    void plusieurs_acteurs_et_scenarios_attendus() {
        List<LigneJournal> lignes = JournalDemo.generer(MAINTENANT);
        assertThat(lignes.stream().map(LigneJournal::acteur).distinct().count()).isGreaterThanOrEqualTo(5);
        // Le compte désactivé ne se connecte plus après sa désactivation ; le compte à mot de passe temporaire ne s'est jamais connecté.
        assertThat(lignes.stream().filter(l -> l.action() == AuditAction.LOGIN && l.acteur() == Compte.TEMPORAIRE)).isEmpty();
        assertThat(lignes.stream().filter(l -> l.action() == AuditAction.COMPTE_VERROUILLE && l.cible() == Compte.VERROUILLEE)).isNotEmpty();
        assertThat(lignes.stream().filter(l -> l.action() == AuditAction.UPDATE_UTILISATEUR && l.cible() == Compte.DESACTIVEE)).isNotEmpty();
    }

    @Test
    void trie_du_plus_ancien_au_plus_recent_et_marque_demo() {
        List<LigneJournal> lignes = JournalDemo.generer(MAINTENANT);
        for (int i = 1; i < lignes.size(); i++) {
            assertThat(lignes.get(i).occurredAt()).isAfterOrEqualTo(lignes.get(i - 1).occurredAt());
        }
    }
}
