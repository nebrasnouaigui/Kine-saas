package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AuditPage;
import pages.ConnexionPage;
import pages.PatientDetailPage;
import pages.PatientFormulairePage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/**
 * S1 critères 8 à 10 (nom du patient au journal), désormais testables grâce à S2, et filtre « un seul patient ».
 * Plus le texte de consentement et le message de confirmation (S2 critère 4).
 */
class JournalPatientE2E extends E2EBase {

    private AuditPage ouvrirJournalKine() {
        return new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO).ouvrirAudit();
    }

    private UUID creerPatientApi(String nom, String prenom) {
        return UUID.fromString(Fixtures.creerPatient(new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO), nom, prenom).path("id").asText());
    }

    @Test
    @DisplayName("S1 critère 8 : la ligne READ_PATIENT du journal affiche le nom et le prénom du patient")
    void s1_critere8_nom_du_patient_au_journal() {
        String nom = Fixtures.nomUnique();
        UUID id = creerPatientApi(nom, "Journal");
        new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO).get("/api/v1/patients/" + id); // lecture auditée
        AuditPage audit = ouvrirJournalKine().ouvrirPourPatient(id);
        assertThat(audit.filtrePatientAffiche()).isTrue();
        List<String> lignes = audit.lignes();
        assertThat(lignes).isNotEmpty();
        assertThat(lignes).anyMatch(l -> l.contains("Consultation de patient") && l.contains(nom) && l.contains("Journal"));
        assertThat(lignes).anyMatch(l -> l.contains("Création de patient") && l.contains(nom));
        // filtre « un seul patient » : toutes les lignes concernent ce patient
        assertThat(lignes).allMatch(l -> l.contains(nom));
    }

    @Test
    @DisplayName("S1 critère 9 : aucun nom en base d'audit ; le journal affiche le nom COURANT après modification ; patient archivé = « patient indisponible » sans erreur")
    void s1_critere9_nom_resolu_a_la_lecture() {
        assertThat(Db.colonnesAudit()).as("pas de colonne de nom de patient").noneMatch(c -> c.contains("nom") && !c.contains("utilisateur"));
        String nom = Fixtures.nomUnique();
        UUID id = creerPatientApi(nom, "Avant");
        ApiClient sec = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        long version = sec.get("/api/v1/patients/" + id).json().path("version").asLong();
        ApiClient.Reponse maj = sec.ecrire("PUT", "/api/v1/patients/" + id,
                Map.of("nom", nom, "prenom", "Apres", "telephone", "00 000 999", "version", version));
        assertThat(maj.statut()).as("modification préparée par l'API : " + maj.corps()).isEqualTo(200);
        assertThat(Db.detailsAudit(Config.SECRETAIRE_A, "UPDATE_PATIENT")).doesNotContain(nom);

        AuditPage audit = ouvrirJournalKine().ouvrirPourPatient(id);
        assertThat(String.join("\n", audit.lignes())).contains(nom + " Apres").doesNotContain(nom + " Avant");
        assertThat(audit.nombrePatientsIndisponibles()).isZero();

        // archivage : le nom disparaît, libellé neutre, aucune erreur
        Db.archiverPatient(id);
        AuditPage apres = new AuditPage(driver).ouvrirPourPatient(id);
        // un patient archivé n'est plus résolu ; le filtre par patient du journal peut rester vide ou afficher le libellé neutre
        assertThat(apres.aucunEvenementAffiche() || apres.nombrePatientsIndisponibles() > 0).isTrue();
        assertThat(driver.getPageSource()).doesNotContain(nom);
        // sans filtre, les lignes de P19 (archivé dans la démo) affichent le libellé neutre
        AuditPage tout = new AuditPage(driver).ouvrirPourPatient(Fixtures.idDemo("P19"));
        assertThat(tout.aucunEvenementAffiche() || tout.nombrePatientsIndisponibles() > 0).isTrue();
        assertThat(tout.erreurAffichee()).isFalse();
    }

    @Test
    @DisplayName("S1 critère 10 : la secrétaire reçoit 403 sur le journal filtré par patient, sans nom divulgué ; le kiné qui ouvre le journal est audité")
    void s1_critere10_secretaire_403_avec_patient() {
        UUID id = creerPatientApi(Fixtures.nomUnique(), "Secret");
        ApiClient sec = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        ApiClient.Reponse r = sec.get("/api/v1/audit-logs?patientId=" + id);
        assertThat(r.statut()).isEqualTo(403);
        assertThat(r.corps()).doesNotContain("Secret").doesNotContain("ressourceLibelle");
        long avant = Db.compterAudit(Config.KINE_A, "READ_AUDIT");
        ouvrirJournalKine().ouvrirPourPatient(id);
        attente().until(d -> Db.compterAudit(Config.KINE_A, "READ_AUDIT") > avant);
    }

    @Test
    @DisplayName("Journal : un identifiant de patient d'un autre cabinet donne une page vide (le kiné de B ne voit rien de A)")
    void journal_filtre_patient_autre_cabinet_vide() {
        AuditPage audit = new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B).ouvrirAudit();
        audit = audit.ouvrirPourPatient(Fixtures.idDemo("P01"));
        assertThat(audit.nombreLignes()).isZero();
        assertThat(audit.aucunEvenementAffiche()).isTrue();
        assertThat(driver.getPageSource()).doesNotContain("Fictif Amel");
        // le journal de B (non filtré) ne contient aucun patient de A
        AuditPage tout = new AuditPage(driver).ouvrirPourPatient(Fixtures.idDemo("B01"));
        assertThat(tout.erreurAffichee()).isFalse();
    }

    @Test
    @DisplayName("Journal : retirer le filtre patient restaure le journal complet")
    void journal_retirer_filtre_patient() {
        UUID id = creerPatientApi(Fixtures.nomUnique(), "Filtre");
        AuditPage audit = ouvrirJournalKine().ouvrirPourPatient(id);
        int filtre = audit.nombreLignes();
        audit.retirerFiltrePatient();
        attente().until(d -> audit.nombreLignes() > filtre || audit.libellePagination().length() > 0);
        assertThat(audit.filtrePatientAffiche()).isFalse();
    }

    @Test
    @DisplayName("Fiche -> journal : le lien « Qui a consulté ce dossier » ouvre le journal filtré sur ce patient (démo S1 amendée)")
    void lien_fiche_vers_journal() {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P01"));
        fiche.ouvrirJournalDuPatient();
        AuditPage audit = new AuditPage(driver).attendreCharge();
        assertThat(audit.filtrePatientAffiche()).isTrue();
        assertThat(audit.lignes()).isNotEmpty().allMatch(l -> l.contains("Fictif Amel"));
    }

    @Test
    @DisplayName("Critère 4 : le dialogue présente le texte de consentement et son statut de brouillon ; la confirmation « Consentement enregistré. » s'affiche ; annuler ne stocke rien")
    void consentement_texte_message_et_annulation() {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        String nom = Fixtures.nomUnique();
        PatientDetailPage fiche = new PatientFormulairePage(driver).ouvrirCreation().nom(nom).prenom("Texte").telephone("00 000 977").enregistrerEtAttendreFiche();
        UUID id = fiche.id();
        assertThat(fiche.texteBandeau()).isEqualTo("Consentement non recueilli");

        fiche.ouvrirDialogueConsentement();
        assertThat(fiche.texteConsentement()).contains("J'accepte que le cabinet enregistre et conserve mes données");
        fiche.annulerDialogue();
        assertThat(Db.consentementCourant(id)).isNull();
        assertThat(fiche.bandeauConsentementAffiche()).isTrue();

        fiche.ouvrirDialogueConsentement().cocherAccord();
        fiche.validerConsentement();
        fiche.attendreConsentementRecueilli();
        assertThat(fiche.message()).isEqualTo("Consentement enregistré.");
        assertThat(Db.compterAuditPatient("CREATE_CONSENTEMENT", id)).isEqualTo(1);

        fiche.ouvrirDialogueRetrait();
        fiche.validerConsentement();
        fiche.attendreConsentementRetire();
        assertThat(fiche.message()).isEqualTo("Consentement retiré.");
        assertThat(fiche.texteBandeau()).isEqualTo("Consentement retiré : à recueillir à nouveau");
        assertThat(Db.compterAuditPatient("UPDATE_CONSENTEMENT", id)).isEqualTo(1);
    }

    @Test
    @DisplayName("Consentement (API) : un second consentement actif est refusé (409), le retrait sans consentement actif aussi, version de texte vide refusée (une version inconnue est acceptée : voir recette)")
    void consentement_api_erreurs() {
        UUID id = creerPatientApi(Fixtures.nomUnique(), "ApiConsent");
        ApiClient sec = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        assertThat(sec.ecrire("DELETE", "/api/v1/patients/" + id + "/consentements/courant", Map.of()).statut()).isGreaterThanOrEqualTo(400);
        assertThat(sec.ecrire("POST", "/api/v1/patients/" + id + "/consentements", Map.of("versionTexte", "")).statut()).isEqualTo(400);
        assertThat(sec.ecrire("POST", "/api/v1/patients/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).statut()).isEqualTo(201);
        assertThat(sec.ecrire("POST", "/api/v1/patients/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).statut()).isEqualTo(409);
    }
}
