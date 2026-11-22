package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AnnulerPaiementDialogPage;
import pages.EncaissementDetailPage;
import pages.EncaissementDialogPage;
import pages.FacturePage;
import pages.PaiementFormPage;
import pages.RecuPage;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.Lot2E2EBase;

/**
 * S6a T4 et T5 : paiement d'une créance (reçu R- pour un patient avec PEC, facture automatique d'essai au solde nul hors CNAM), paiement partiel,
 * refus du trop-perçu, annulation d'un paiement par le kiné (écriture inverse, reçu ANNULE), la secrétaire n'annule pas.
 */
class PaiementE2E extends Lot2E2EBase {

    @Test
    @DisplayName("S6a-2 / T4 Séance avec PEC : paiement de 15,000 en espèces -> reçu R-n/année (patient, séance, montant, mode), solde 0, aucune facture")
    void pec_15000_especes_donne_un_recu() {
        Creance c = creancePec(0);
        int annee = anneeCourante();
        long avantRecu = FacturationDb.dernierRecu(cabinetA, annee);
        long auditAvant = Db.compterAuditAction(cabinetA, "CREATE_PAIEMENT");

        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        assertThat(sansEspaces(d.reste())).isEqualTo("15,000DT");
        PaiementFormPage f = d.paiement().attendreAffiche();
        assertThat(sansEspaces(f.montant())).as("montant proposé = solde").isEqualTo("15,000");
        assertThat(f.modeCoche("ESPECES")).as("espèces par défaut").isTrue();
        assertThat(f.modePresent("CHEQUE")).isTrue();
        assertThat(f.modePresent("VIREMENT")).isTrue();
        f.enregistrer();
        d.attendreMessagePaiement();

        assertThat(d.messagePaiement()).contains("Soldé");
        assertThat(sansEspaces(d.totalPaye())).isEqualTo("15,000DT");
        assertThat(sansEspaces(d.solde())).isEqualTo("0,000DT");
        assertThat(d.imprimerRecuPresent()).as("le document remis est un reçu").isTrue();
        assertThat(d.imprimerFacturePresent()).isFalse();
        assertThat(f.affiche()).as("plus de formulaire de paiement quand le solde est nul").isFalse();

        RecuPage r = d.imprimerRecu();
        String attendu = String.format("R-%04d/%d", avantRecu + 1, annee);
        assertThat(sansEspaces(r.numero())).contains(attendu);
        assertThat(r.titre()).isEqualTo("Reçu");
        assertThat(r.patient()).contains(c.patient().nom());
        assertThat(r.seance()).isNotBlank();
        assertThat(sansEspaces(r.montant())).isEqualTo("15,000DT");
        assertThat(r.mode()).isEqualTo("Espèces");
        assertThat(r.datePaiement()).isNotBlank();
        assertThat(r.mention()).contains("ne tient pas lieu de facture");
        assertThat(r.filigraneAnnulePresent()).isFalse();
        assertThat(r.imprimerPresent()).isTrue();

        JsonNode enc = relire(c);
        assertThat(enc.path("soldeMillimes").asLong()).isZero();
        assertThat(enc.path("totalPayeMillimes").asLong()).isEqualTo(15_000);
        JsonNode p = enc.path("paiements").get(0);
        assertThat(FacturationDb.lignePaiement(p.path("id").asText()).subList(0, 3)).containsExactly("PAIEMENT", "15000", "ESPECES");
        assertThat(FacturationDb.lignePaiement(p.path("id").asText()).get(3)).as("date_paiement = jour du cabinet").isEqualTo(support.AgendaApi.aujourdhui().toString());
        assertThat(FacturationDb.ligneRecu(p.path("recuId").asText())).containsExactly("EMIS", String.valueOf(annee), String.valueOf(avantRecu + 1));
        assertThat(FacturationDb.dernierCompteurRecu(cabinetA, annee)).as("compteur RECU = dernier numéro").isEqualTo(avantRecu + 1);
        assertThat(FacturationDb.compterFacturesPatient(c.patient().id())).as("aucune facture pour un document RECU").isZero();
        assertThat(Db.compterAuditAction(cabinetA, "CREATE_PAIEMENT")).isEqualTo(auditAvant + 1);
    }

    @Test
    @DisplayName("S6a-3 / T4 Hors CNAM : paiement de 11,500 -> solde 0 ET facture d'essai émise automatiquement, aucun reçu")
    void hors_cnam_11500_facture_automatique_d_essai() {
        Creance c = creanceHorsCnam(0, 11_500);
        int annee = anneeCourante();
        long avantEssai = FacturationDb.dernierNumero(cabinetA, "FACTURE_ESSAI", annee);
        long maxEssai = FacturationDb.numeros(cabinetA, true, annee).stream().mapToLong(Integer::longValue).max().orElse(0);
        long recusAvant = FacturationDb.dernierRecu(cabinetA, annee);

        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        assertThat(d.documentFactureAffiche()).isTrue();
        d.paiement().attendreAffiche().enregistrer();
        d.attendreMessagePaiement();
        assertThat(d.messagePaiement()).contains("Soldé");
        assertThat(d.imprimerRecuPresent()).as("jamais de reçu hors CNAM").isFalse();
        assertThat(d.imprimerFacturePresent()).isTrue();

        FacturePage f = d.imprimerFacture();
        assertThat(f.type()).isEqualTo("Facture");
        assertThat(f.titreEssaiPresent()).as("facture d'essai (mode essai)").isTrue();
        assertThat(f.filigraneEssaiPresent()).isTrue();
        assertThat(f.numero()).contains("E-" + String.format("%04d", Math.max(avantEssai, maxEssai) + 1) + "/" + annee);
        assertThat(sansEspaces(f.ttc())).isEqualTo("11,500DT");
        assertThat(f.client()).contains(c.patient().nom());

        JsonNode enc = relire(c);
        assertThat(enc.path("soldeMillimes").asLong()).isZero();
        assertThat(enc.path("facture").path("type").asText()).isEqualTo("FACTURE");
        List<String> l = FacturationDb.ligneFacture(enc.path("facture").path("id").asText());
        assertThat(l.get(0)).isEqualTo("FACTURE");
        assertThat(l.get(1)).as("essai").isEqualTo("true");
        assertThat(l.get(2)).isEqualTo("EMISE");
        assertThat(l.get(3)).isEqualTo("11500");
        assertThat(FacturationDb.compterRecusPatient(c.patient().id())).isZero();
        assertThat(FacturationDb.dernierRecu(cabinetA, annee)).as("aucun numéro de reçu consommé").isEqualTo(recusAvant);
        assertThat(FacturationDb.compterFacturesPatient(c.patient().id())).isEqualTo(1);
    }

    @Test
    @DisplayName("S6a-3 / T4 Paiement partiel hors CNAM : aucun document ; le solde payé ensuite déclenche la facture")
    void paiement_partiel_hors_cnam_sans_document() {
        Creance c = creanceHorsCnam(0, 11_500);

        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        PaiementFormPage f = d.paiement().attendreAffiche();
        f.saisirMontant("5").enregistrer();
        d.attendreMessagePaiement();
        assertThat(d.messagePaiement()).contains("Paiement partiel");
        assertThat(sansEspaces(d.totalPaye())).isEqualTo("5,000DT");
        assertThat(sansEspaces(d.solde())).isEqualTo("6,500DT");
        assertThat(d.imprimerRecuPresent()).isFalse();
        assertThat(d.imprimerFacturePresent()).isFalse();
        assertThat(FacturationDb.compterFacturesPatient(c.patient().id())).as("aucune facture tant que le solde n'est pas nul").isZero();
        assertThat(FacturationDb.compterRecusPatient(c.patient().id())).isZero();
        assertThat(sansEspaces(f.montant())).as("le montant proposé suit le solde restant").isEqualTo("6,500");

        f.enregistrer();
        attente().until(x -> d.imprimerFacturePresent());
        assertThat(d.messagePaiement()).contains("Soldé");
        assertThat(FacturationDb.compterFacturesPatient(c.patient().id())).isEqualTo(1);
        assertThat(FacturationDb.compterPaiements(c.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("S6a-3 / T4 PEC : paiements 10,000 puis 5,000 -> deux reçus numérotés à la suite, solde 0")
    void pec_deux_paiements_deux_recus() {
        Creance c = creancePec(0);
        int annee = anneeCourante();
        long avant = FacturationDb.dernierRecu(cabinetA, annee);

        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        PaiementFormPage f = d.paiement().attendreAffiche();
        f.saisirMontant("10").enregistrer();
        d.attendreMessagePaiement();
        assertThat(d.messagePaiement()).contains("Paiement partiel");
        assertThat(d.imprimerRecuPresent()).as("un reçu à chaque paiement").isTrue();
        assertThat(sansEspaces(d.solde())).isEqualTo("5,000DT");
        assertThat(sansEspaces(f.montant())).isEqualTo("5,000");
        f.enregistrer();
        attente().until(x -> d.messagePaiement().contains("Soldé"));
        EncaissementDetailPage detail = d.voirDetail();

        detail.attendreLignes(2);
        assertThat(sansEspaces(detail.solde())).isEqualTo("0,000DT");
        RecuPage r1 = detail.voirRecu(detail.idPaiement(0));
        assertThat(sansEspaces(r1.numero())).contains(String.format("R-%04d/%d", avant + 1, annee));
        assertThat(sansEspaces(r1.montant())).isEqualTo("10,000DT");
        driver.navigate().back();
        detail.attendreCharge().attendreLignes(2);
        RecuPage r2 = detail.voirRecu(detail.idPaiement(1));
        assertThat(sansEspaces(r2.numero())).contains(String.format("R-%04d/%d", avant + 2, annee));
        assertThat(sansEspaces(r2.montant())).isEqualTo("5,000DT");
        assertThat(FacturationDb.compterRecusPatient(c.patient().id())).isEqualTo(2);
        assertThat(FacturationDb.dernierCompteurRecu(cabinetA, annee)).isEqualTo(avant + 2);
    }

    @Test
    @DisplayName("S6a-2 / T4 Erreurs : trop-perçu refusé (écran et API 400 OUT_OF_RANGE), montant nul ou non numérique, mode inconnu, double soumission (409 VERSION_CONFLICT)")
    void refus_du_trop_percu_et_erreurs() {
        Creance c = creancePec(0);

        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        PaiementFormPage f = d.paiement().attendreAffiche();
        f.saisirMontant("15,001").enregistrer();
        f.attendreMontantErreur();
        assertThat(f.montantErreur()).contains("ne peut pas dépasser le solde restant");
        f.saisirMontant("0").enregistrer();
        f.attendreMontantErreur();
        f.saisirMontant("abc").enregistrer();
        f.attendreMontantErreur();
        assertThat(FacturationDb.compterPaiements(c.id())).as("rien n'est écrit par un paiement refusé à l'écran").isZero();

        long v = relire(c).path("version").asLong();
        ApiClient.Reponse trop = FacturationApi.payer(kine, c.id(), 15_001, "ESPECES", v);
        assertThat(trop.statut()).isEqualTo(400);
        assertThat(trop.json().path("errors").toString()).contains("montantMillimes").contains("OUT_OF_RANGE");
        assertThat(FacturationApi.payer(kine, c.id(), 0, "ESPECES", v).statut()).isEqualTo(400);
        assertThat(FacturationApi.payer(kine, c.id(), 1_000, "CARTE", v).statut()).as("mode inconnu").isEqualTo(400);
        assertThat(FacturationApi.payer(kine, c.id(), 100_000_001L, "ESPECES", v).statut()).as("au-delà du plafond").isEqualTo(400);
        assertThat(FacturationDb.compterPaiements(c.id())).isZero();

        // modes acceptés (S6a-11) : chèque et virement
        assertThat(FacturationApi.payer(kine, c.id(), 1_000, "CHEQUE", v).statut()).isEqualTo(201);
        // double soumission avec la même version
        ApiClient.Reponse doublon = FacturationApi.payer(kine, c.id(), 1_000, "CHEQUE", v);
        assertThat(doublon.statut()).isEqualTo(409);
        assertThat(doublon.code()).isEqualTo("VERSION_CONFLICT");
        assertThat(FacturationDb.compterPaiements(c.id())).isEqualTo(1);
        long v2 = relire(c).path("version").asLong();
        assertThat(FacturationApi.payer(kine, c.id(), 1_000, "VIREMENT", v2).statut()).isEqualTo(201);
        assertThat(sansEspaces(String.valueOf(relire(c).path("soldeMillimes").asLong()))).isEqualTo("13000");
    }

    @Test
    @DisplayName("S6a-2 Mode de paiement : chèque et virement par l'écran, mode enregistré visible sur le reçu")
    void modes_cheque_et_virement_sur_le_recu() {
        Creance c = creancePec(0);
        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        PaiementFormPage f = d.paiement().attendreAffiche();
        f.saisirMontant("6").choisirMode("CHEQUE").enregistrer();
        d.attendreMessagePaiement();
        f.saisirMontant("9").choisirMode("VIREMENT").enregistrer();
        attente().until(x -> d.messagePaiement().contains("Soldé"));
        EncaissementDetailPage detail = d.voirDetail().attendreLignes(2);
        String id0 = detail.idPaiement(0);
        String id1 = detail.idPaiement(1);
        RecuPage r1 = detail.voirRecu(id0);
        assertThat(r1.mode()).isEqualTo("Chèque");
        driver.navigate().back();
        detail.attendreCharge().attendreLignes(2);
        RecuPage r2 = detail.voirRecu(id1);
        assertThat(r2.mode()).isEqualTo("Virement");
        assertThat(FacturationDb.lignePaiement(id0).get(2)).isEqualTo("CHEQUE");
        assertThat(FacturationDb.lignePaiement(id1).get(2)).isEqualTo("VIREMENT");
    }

    @Test
    @DisplayName("S6a-5 / T5 Le kiné annule un paiement : écriture inverse, reçu ANNULE (numéro conservé), solde remonté, rien supprimé")
    void le_kine_annule_un_paiement() {
        Creance c = creancePec(0);
        int annee = anneeCourante();
        JsonNode emis = FacturationApi.payerOk(kine, c.id(), 15_000, "ESPECES");
        String paiementId = emis.path("paiement").path("id").asText();
        String recuId = emis.path("recu").path("id").asText();
        String numeroAffiche = emis.path("recu").path("numeroAffiche").asText();
        List<String> recuAvant = FacturationDb.ligneRecu(recuId);
        long auditAvant = Db.compterAuditAction(cabinetA, "CANCEL_PAIEMENT");

        kineConnecte();
        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(c.id());
        assertThat(sansEspaces(detail.solde())).isEqualTo("0,000DT");
        assertThat(detail.annulerPresent(paiementId)).isTrue();

        AnnulerPaiementDialogPage a = detail.annuler(paiementId);
        assertThat(sansEspaces(a.montant())).isEqualTo("15,000DT");
        assertThat(a.mode()).isEqualTo("Espèces");
        assertThat(a.aide()).contains("Rien n'est supprimé");
        a.abandonner();
        a.attendreFerme();
        assertThat(FacturationDb.compterPaiements(c.id())).as("abandon : aucune écriture").isEqualTo(1);

        detail.annuler(paiementId).confirmer();
        detail.attendreSolde("15,000DT");
        detail.attendreLignes(2);
        assertThat(detail.message()).contains("Paiement annulé");
        assertThat(detail.annulePresent(paiementId)).isTrue();
        assertThat(detail.annulerPresent(paiementId)).as("plus d'annulation possible sur un paiement déjà annulé").isFalse();
        assertThat(norm(detail.textePaiement(detail.idPaiement(1)))).contains("Annulation").contains("-15,000DT");
        assertThat(detail.aucuneActionAnnuler()).isTrue();

        assertThat(FacturationDb.compterPaiements(c.id())).as("aucune ligne supprimée : paiement + annulation").isEqualTo(2);
        String idAnnul = detail.idPaiement(1);
        List<String> ann = FacturationDb.lignePaiement(idAnnul);
        assertThat(ann.subList(0, 3)).containsExactly("ANNULATION", "15000", "ESPECES");
        assertThat(ann.get(4)).isEqualTo(paiementId);
        List<String> recuApres = FacturationDb.ligneRecu(recuId);
        assertThat(recuApres.get(0)).isEqualTo("ANNULE");
        assertThat(recuApres.subList(1, 3)).as("numéro conservé").isEqualTo(recuAvant.subList(1, 3));
        assertThat(Db.compterAuditAction(cabinetA, "CANCEL_PAIEMENT")).isEqualTo(auditAvant + 1);

        RecuPage r = new RecuPage(driver).ouvrir(recuId);
        assertThat(r.filigraneAnnulePresent()).isTrue();
        assertThat(r.filigraneAnnule()).containsIgnoringCase("annulé");
        assertThat(sansEspaces(r.numero())).contains(numeroAffiche);

        // deuxième annulation et annulation d'une annulation : 409 ; le rôle applicatif ne peut pas modifier un paiement
        ApiClient.Reponse deux = FacturationApi.annulerPaiement(kine, paiementId);
        assertThat(deux.statut()).isEqualTo(409);
        assertThat(deux.code()).isEqualTo("PAIEMENT_DEJA_ANNULE");
        assertThat(FacturationApi.annulerPaiement(kine, idAnnul).statut()).as("annuler une ANNULATION").isEqualTo(409);
        assertThat(FacturationDb.compterPaiements(c.id())).isEqualTo(2);
        assertThat(FacturationDb.tenterModifierPaiementEnRoleApplicatif(paiementId)).as("UPDATE de paiement_patient refusé au rôle applicatif").containsIgnoringCase("permission");
        assertThat(FacturationDb.lignePaiement(paiementId).get(1)).isEqualTo("15000");
        assertThat(FacturationDb.dernierCompteurRecu(cabinetA, annee)).isGreaterThanOrEqualTo(Long.parseLong(recuApres.get(2)));
    }

    @Test
    @DisplayName("S6a-5 / T5 Annuler le paiement d'une facture hors CNAM : la facture reste EMISE, le solde remonte")
    void annulation_laisse_la_facture_emise() {
        Creance c = creanceHorsCnam(0, 11_500);
        JsonNode emis = FacturationApi.payerOk(kine, c.id(), 11_500, "ESPECES");
        String factureId = emis.path("facture").path("id").asText();
        String paiementId = emis.path("paiement").path("id").asText();
        assertThat(emis.path("recu").isMissingNode() || emis.path("recu").isNull()).isTrue();

        kineConnecte();
        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(c.id());
        assertThat(detail.voirFacturePresent()).isTrue();
        detail.annuler(paiementId).confirmer();
        detail.attendreSolde("11,500DT");
        assertThat(FacturationDb.ligneFacture(factureId).get(2)).as("la facture n'est pas touchée").isEqualTo("EMISE");
        assertThat(detail.recuPresent(paiementId)).isFalse();
        FacturePage f = detail.voirFacture();
        assertThat(f.filigraneAnnuleePresent()).isFalse();
        assertThat(FacturationDb.compterFacturesPatient(c.patient().id())).isEqualTo(1);
    }

    @Test
    @DisplayName("S6a-5 / T5 La secrétaire encaisse et lit le reçu mais ne voit aucune action d'annulation ; l'API répond 403")
    void la_secretaire_n_annule_pas() {
        Creance c = creancePec(0);
        EncaissementDialogPage d = dialogue(true, c, 0).ouvrirEtAttendreResume();
        d.paiement().attendreAffiche().enregistrer();
        d.attendreMessagePaiement();
        assertThat(d.imprimerRecuPresent()).as("la secrétaire encaisse (ENCAISSER)").isTrue();
        EncaissementDetailPage detail = d.voirDetail().attendreLignes(1);
        String paiementId = detail.idPaiement(0);
        assertThat(detail.annulerPresent(paiementId)).as("pas d'annulation pour la secrétaire").isFalse();
        assertThat(detail.aucuneActionAnnuler()).isTrue();
        assertThat(detail.corrigerPresent()).isFalse();
        assertThat(detail.recuPresent(paiementId)).isTrue();
        RecuPage r = detail.voirRecu(paiementId);
        assertThat(r.documentAffiche()).isTrue();

        ApiClient.Reponse refus = FacturationApi.annulerPaiement(secretaireApi, paiementId);
        assertThat(refus.statut()).isEqualTo(403);
        assertThat(FacturationDb.compterPaiements(c.id())).as("rien n'est écrit").isEqualTo(1);
        assertThat(FacturationApi.lireEncaissement(secretaireApi, c.id()).statut()).isEqualTo(200);
        assertThat(FacturationApi.annulerPaiement(new ApiClient().demarrer(), paiementId).statut()).as("sans session").isEqualTo(401);
    }
}
