package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AgendaEncaissementPage;
import pages.EncaissementDialogPage;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturationE2EBase;
import support.PecApi;

/**
 * S6a T2 : ouvrir l'encaissement d'une séance EFFECTUE depuis l'agenda (dialogue : tarif, part CNAM, reste à charge, document remis).
 * Critères S6a-1, S6a-6 (calcul), S6a-10 (tarif par défaut), S6a-12 (instantané). Séances à 18h00 (créneau que la démo n'occupe pas).
 */
class EncaissementE2E extends FacturationE2EBase {

    private void tarifDefaut(long millimes) {
        assertThat(FacturationApi.patcher(kine, Map.of("tarifSeanceDefautMillimes", millimes)).statut()).isEqualTo(200);
    }

    private EncaissementDialogPage dialogue(boolean secretaire, JsonNode rdv, int decalage) {
        if (secretaire) secretaireConnectee(); else kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        return agenda.encaisser(rdv.path("id").asText());
    }

    @Test
    @DisplayName("S6a-6 / S6a-10 Patient hors CNAM : tarif par défaut du cabinet prérempli (26,500), reste à charge = tarif complet, aucune part CNAM affichée, document = facture, mode essai signalé")
    void s6a6_patient_hors_cnam_tarif_par_defaut() {
        tarifDefaut(26_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        long auditAvant = Db.compterAuditAction(cabinetA, "CREATE_ENCAISSEMENT");

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        assertThat(d.titre()).isEqualTo("Encaisser la séance");
        assertThat(d.patient()).contains(p.nom());
        assertThat(d.tarif()).as("tarif par défaut du cabinet prérempli").isEqualTo("26,500");
        d.ouvrirEtAttendreResume();

        assertThat(sansEspaces(d.tarifTotal())).isEqualTo("26,500DT");
        assertThat(d.partCnamAffichee()).as("S6a-6 : aucune part CNAM affichée hors CNAM").isFalse();
        assertThat(sansEspaces(d.reste())).as("reste à charge = tarif complet").isEqualTo("26,500DT");
        assertThat(d.documentFactureAffiche()).isTrue();
        assertThat(d.documentRecuAffiche()).isFalse();
        assertThat(d.essaiAffiche()).as("mode essai signalé avant l'émission").isTrue();
        assertThat(d.essai()).contains("facture d'essai").contains("sans valeur fiscale");
        assertThat(d.emettreFacturePresent()).isTrue();

        String id = FacturationApi.ouvrir(kine, rdv.path("id").asText(), null).json().path("id").asText();
        List<String> l = FacturationDb.ligneEncaissement(id);
        assertThat(l.get(0)).as("pec_id nul").isEmpty();
        assertThat(l.get(1)).isEqualTo("false");
        assertThat(l.subList(2, 6)).containsExactly("26500", "0", "26500", "OUVERTE");
        assertThat(FacturationDb.compterEncaissementsRdv(rdv.path("id").asText())).isEqualTo(1);
        assertThat(Db.compterAuditAction(cabinetA, "CREATE_ENCAISSEMENT")).isEqualTo(auditAvant + 1);
    }

    @Test
    @DisplayName("S6a-1 Séance avec PEC (tarif CNAM 11,500, séance à 26,500) : part CNAM 11,500, reste 15,000, document = reçu (pas de facture)")
    void s6a1_seance_avec_pec() {
        tarifDefaut(26_500);
        Patient p = patient();
        String pec = pecAccordee(p, 3, false);
        JsonNode rdv = support.FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        d.ouvrirEtAttendreResume();
        assertThat(sansEspaces(d.tarifTotal())).isEqualTo("26,500DT");
        assertThat(d.partCnamAffichee()).isTrue();
        assertThat(sansEspaces(d.partCnam())).isEqualTo("11,500DT");
        assertThat(sansEspaces(d.reste())).isEqualTo("15,000DT");
        assertThat(d.documentRecuAffiche()).as("le patient avec PEC reçoit un reçu").isTrue();
        assertThat(d.documentFactureAffiche()).isFalse();
        assertThat(d.emettreFacturePresent()).as("aucune facture proposée pour une séance avec PEC").isFalse();
        assertThat(d.essaiAffiche()).isFalse();

        JsonNode enc = FacturationApi.ouvrir(kine, rdv.path("id").asText(), null).json();
        assertThat(enc.path("typeDocument").asText()).isEqualTo("RECU");
        assertThat(enc.path("pecId").asText()).isEqualTo(pec);
        assertThat(enc.path("facture").isMissingNode() || enc.path("facture").isNull()).isTrue();
        List<String> l = FacturationDb.ligneEncaissement(enc.path("id").asText());
        assertThat(l.subList(2, 6)).containsExactly("26500", "11500", "15000", "OUVERTE");
        // le serveur refuse de facturer ce document
        ApiClient.Reponse r = FacturationApi.emettre(kine, enc.path("id").asText());
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("DOCUMENT_NON_FACTURABLE");
        assertThat(FacturationDb.compterFacturesPatient(p.id())).isZero();
    }

    @Test
    @DisplayName("Séance hors accord (au-delà de l'accord) : part CNAM 0, reste = tarif complet, document = facture")
    void seance_hors_accord_est_facturee() {
        tarifDefaut(26_500);
        Patient p = patient();
        String pec = pecAccordee(p, 1, false);
        support.FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);
        JsonNode horsAccord = support.FacturationApi.seanceEffectuee(kine, p.id(), jour(1), pec, true);

        EncaissementDialogPage d = dialogue(false, horsAccord, 1);
        d.ouvrirEtAttendreResume();
        assertThat(d.partCnamAffichee()).as("hors accord : la CNAM ne paie pas").isFalse();
        assertThat(sansEspaces(d.reste())).isEqualTo("26,500DT");
        assertThat(d.documentFactureAffiche()).isTrue();
        assertThat(d.documentRecuAffiche()).isFalse();

        JsonNode enc = FacturationApi.ouvrir(kine, horsAccord.path("id").asText(), null).json();
        assertThat(enc.path("horsAccord").asBoolean()).isTrue();
        assertThat(enc.path("typeDocument").asText()).isEqualTo("FACTURE");
        assertThat(enc.path("partCnamMillimes").asLong()).isZero();
        assertThat(enc.path("resteAChargeMillimes").asLong()).isEqualTo(26_500L);
    }

    @Test
    @DisplayName("PEC sans tarif CNAM : avertissement TARIF_PEC_MANQUANT, part 0, document = reçu (jamais « tout au patient » par défaut d'information)")
    void pec_sans_tarif_avertit() {
        tarifDefaut(26_500);
        Patient p = patient();
        String pec = pecAccordee(p, 2, true);
        JsonNode rdv = support.FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        d.ouvrirEtAttendreResume();
        assertThat(d.avertissementTarifPecAffiche()).isTrue();
        assertThat(d.avertissementTarifPec()).contains("tarif CNAM").contains("0");
        assertThat(d.partCnamAffichee()).isFalse();
        assertThat(sansEspaces(d.reste())).isEqualTo("26,500DT");
        assertThat(d.documentRecuAffiche()).isTrue();
        assertThat(d.documentFactureAffiche()).isFalse();

        JsonNode enc = FacturationApi.ouvrir(kine, rdv.path("id").asText(), null).json();
        assertThat(enc.path("avertissements").toString()).contains("TARIF_PEC_MANQUANT");
        assertThat(enc.path("typeDocument").asText()).isEqualTo("RECU");
    }

    @Test
    @DisplayName("Tarif total inférieur ou égal à la part CNAM : reste à charge 0, « rien à payer », aucun document")
    void tarif_inferieur_a_la_part_cnam_rien_a_payer() {
        Patient p = patient();
        String pec = pecAccordee(p, 2, false);
        JsonNode rdv = support.FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        d.saisirTarif("11,500").ouvrirEtAttendreResume();
        assertThat(sansEspaces(d.reste())).isEqualTo("0,000DT");
        assertThat(d.rienAPayerAffiche()).isTrue();
        assertThat(d.documentFactureAffiche()).isFalse();
        assertThat(d.documentRecuAffiche()).isFalse();
        assertThat(d.emettreFacturePresent()).isFalse();
    }

    @Test
    @DisplayName("S6a-10 Sans tarif par défaut : le tarif est obligatoire (erreur par champ, rien d'envoyé) ; texte, zéro refusés ; 400 REQUIRED côté API ; saisie valide acceptée")
    void tarif_obligatoire_sans_defaut() {
        FacturationDb.viderTarifDefaut(cabinetA);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        assertThat(d.tarif()).as("aucun tarif par défaut : champ vide").isEmpty();
        d.ouvrir();
        d.attendreTarifErreur();
        assertThat(d.etape1()).as("le dialogue reste à l'étape du tarif").isTrue();
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).as("aucun appel : rien d'écrit").isZero();

        d.saisirTarif("abc").ouvrir();
        d.attendreTarifErreur();
        d.saisirTarif("0").ouvrir();
        d.attendreTarifErreur();
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isZero();

        ApiClient.Reponse api = FacturationApi.ouvrir(kine, rdvId, null);
        assertThat(api.statut()).isEqualTo(400);
        assertThat(api.json().path("errors").toString()).contains("tarifTotalMillimes").contains("REQUIRED");
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isZero();

        d.saisirTarif("11,5").ouvrirEtAttendreResume();
        assertThat(sansEspaces(d.reste())).isEqualTo("11,500DT");
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isEqualTo(1);
    }

    @Test
    @DisplayName("Idempotence : ouvrir deux fois la même séance (API puis écran, puis dialogue rouvert) = une seule ligne, même identifiant, instantané conservé même avec un autre tarif")
    void ouverture_idempotente() {
        tarifDefaut(26_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();

        ApiClient.Reponse premiere = FacturationApi.ouvrir(kine, rdvId, null);
        assertThat(premiere.statut()).isEqualTo(201);
        String id = premiere.json().path("id").asText();
        ApiClient.Reponse seconde = FacturationApi.ouvrir(kine, rdvId, 20_000L);
        assertThat(seconde.statut()).as("redemande : 200, pas 201").isEqualTo(200);
        assertThat(seconde.json().path("id").asText()).isEqualTo(id);
        assertThat(seconde.json().path("tarifTotalMillimes").asLong()).as("l'instantané n'est pas modifié par la redemande").isEqualTo(26_500L);

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        d.ouvrirEtAttendreResume();
        assertThat(sansEspaces(d.reste())).isEqualTo("26,500DT");
        d.fermer();
        d.attendreFerme();
        new AgendaEncaissementPage(driver).encaisser(rdvId).ouvrirEtAttendreResume();

        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).as("une seule créance").isEqualTo(1);
        assertThat(FacturationApi.ouvrir(kine, rdvId, null).json().path("id").asText()).isEqualTo(id);
    }

    @Test
    @DisplayName("S6a-12 Instantané : changer le tarif par défaut du cabinet ou celui de la PEC après l'ouverture ne change pas la créance (API et SQL)")
    void instantane_non_modifie_par_les_changements_ulterieurs() {
        tarifDefaut(26_500);
        Patient p = patient();
        String pec = pecAccordee(p, 2, false);
        JsonNode rdv = support.FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);
        JsonNode enc = FacturationApi.ouvrirOk(kine, rdv.path("id").asText(), 26_500L);
        String id = enc.path("id").asText();
        List<String> avant = FacturationDb.ligneEncaissement(id);

        tarifDefaut(40_000);
        JsonNode pecJson = PecApi.lire(kine, pec);
        ApiClient.Reponse maj = kine.ecrire("PUT", "/api/v1/pec/" + pec,
                PecApi.remplacement(kine, pec, Map.of("tarifCnamMillimes", 14_000)));
        assertThat(pecJson.path("tarifCnamMillimes").asLong()).isEqualTo(11_500L);
        assertThat(maj.statut()).as("changement du tarif CNAM de la PEC").isIn(200, 409);

        assertThat(FacturationDb.ligneEncaissement(id)).as("créance figée").isEqualTo(avant);
        JsonNode relu = FacturationApi.lireEncaissement(kine, id).json();
        assertThat(relu.path("partCnamMillimes").asLong()).isEqualTo(11_500L);
        assertThat(relu.path("resteAChargeMillimes").asLong()).isEqualTo(15_000L);
    }

    @Test
    @DisplayName("Séance non EFFECTUE : pas de bouton « Encaisser » dans l'agenda ; l'API refuse (409 SEANCE_NON_EFFECTUEE) et n'écrit rien")
    void seance_non_effectuee_ne_s_encaisse_pas() {
        Patient p = patient();
        JsonNode rdv = support.FacturationApi.seancePlanifiee(kine, p.id(), jour(0), null);
        String rdvId = rdv.path("id").asText();

        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        agenda.attendreCarte(rdvId);
        assertThat(agenda.encaisserPresent(rdvId)).isFalse();

        ApiClient.Reponse r = FacturationApi.ouvrir(kine, rdvId, 11_500L);
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("SEANCE_NON_EFFECTUEE");
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isZero();
    }

    @Test
    @DisplayName("Tarif saisi invalide dans le dialogue (virgule ou point acceptés, 4 décimales refusées) ; abandon du dialogue = aucun encaissement")
    void saisie_du_tarif_et_abandon() {
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();
        FacturationDb.viderTarifDefaut(cabinetA);

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        d.saisirTarif("12,3456").ouvrir();
        d.attendreTarifErreur();
        d.annuler();
        d.attendreFerme();
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isZero();

        new AgendaEncaissementPage(driver).encaisser(rdvId).saisirTarif("11.500").ouvrirEtAttendreResume();
        assertThat(FacturationApi.ouvrir(kine, rdvId, null).json().path("tarifTotalMillimes").asLong()).isEqualTo(11_500L);
    }

    @Test
    @DisplayName("La secrétaire encaisse : le bouton et le dialogue lui sont ouverts (permission ENCAISSER), le résumé est le même")
    void la_secretaire_ouvre_l_encaissement() {
        tarifDefaut(26_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);

        EncaissementDialogPage d = dialogue(true, rdv, 0);
        d.ouvrirEtAttendreResume();
        assertThat(sansEspaces(d.reste())).isEqualTo("26,500DT");
        assertThat(d.documentFactureAffiche()).isTrue();
        assertThat(d.emettreFacturePresent()).as("la secrétaire peut remettre la facture hors CNAM").isTrue();
        assertThat(FacturationDb.compterEncaissementsRdv(rdv.path("id").asText())).isEqualTo(1);
    }

    @Test
    @DisplayName("M-2 Plafond : tarif au-dessus de 100 000 DT refusé dans le dialogue (erreur de champ, rien d'écrit) et par l'API (400 OUT_OF_RANGE) ; le plafond exact est accepté")
    void m2_plafond_du_tarif_d_encaissement() {
        FacturationDb.viderTarifDefaut(cabinetA);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();

        EncaissementDialogPage d = dialogue(false, rdv, 0);
        d.saisirTarif("100000,001").ouvrir();
        d.attendreTarifErreur();
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isZero();

        ApiClient.Reponse api = FacturationApi.ouvrir(kine, rdvId, 100_000_001L);
        assertThat(api.statut()).isEqualTo(400);
        assertThat(api.json().path("errors").toString()).contains("tarifTotalMillimes").contains("OUT_OF_RANGE");
        assertThat(FacturationDb.compterEncaissementsRdv(rdvId)).isZero();

        d.saisirTarif("100000").ouvrirEtAttendreResume();
        assertThat(FacturationApi.ouvrir(kine, rdvId, null).json().path("tarifTotalMillimes").asLong()).isEqualTo(100_000_000L);
    }

    @Test
    @Disabled("L'arabe est masqué (arabeActif = false, dette D-41) : le dialogue d'encaissement en RTL sera testé quand l'arabe sera activé, comme S2 à S4 et S3b")
    @DisplayName("Arabe actif : le dialogue d'encaissement est en RTL, montants et numéros en dir=ltr")
    void rtl_dialogue_encaissement() {
    }
}
