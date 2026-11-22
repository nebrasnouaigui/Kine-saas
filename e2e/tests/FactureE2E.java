package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.AgendaEncaissementPage;
import pages.AvoirDialogPage;
import pages.EncaissementDialogPage;
import pages.FacturePage;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturationE2EBase;

/**
 * S6a T3 : facture d'une séance hors CNAM en MODE ESSAI (suite séparée E-, filigrane), calculs HT/TVA/TTC, numérotation sans trou, avoir,
 * impression, isolation entre cabinets, confidentialité. Les factures de test sont supprimées par SQL après chaque test et les compteurs
 * recalés (voir {@link FacturationE2EBase}).
 */
class FactureE2E extends FacturationE2EBase {

    private static final String EMETTEUR_IF = "IF-FICTIF-E2E-F";
    private static final String EMETTEUR_ADRESSE = "1 avenue Fictive, Tunis (test e2e)";

    /** Cabinet A : TVA 7 %, tarif par défaut donné, émetteur fictif connu (restauré en fin de test). */
    private void preparerCabinet(long tarifDefaut) {
        ApiClient.Reponse r = FacturationApi.patcher(kine, Map.of("tauxTvaBp", 700, "tarifSeanceDefautMillimes", tarifDefaut,
                "identifiantFiscal", EMETTEUR_IF, "adresse", EMETTEUR_ADRESSE));
        assertThat(r.statut()).isEqualTo(200);
    }

    private long dernierNumeroEssai() {
        return FacturationDb.numeros(cabinetA, true, anneeCourante()).stream().mapToLong(Integer::longValue).max().orElse(0);
    }

    private static String numeroAffiche(long n, int annee) {
        return String.format("E-%04d/%d", n, annee);
    }

    private FacturePage ouvrirDialogueEtEmettre(Patient p, JsonNode rdv, int decalage, boolean secretaire) {
        if (secretaire) secretaireConnectee(); else kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        EncaissementDialogPage d = agenda.encaisser(rdv.path("id").asText());
        d.ouvrirEtAttendreResume();
        return d.emettreFacture();
    }

    private String idDansUrl() {
        String c = chemin();
        return c.substring(c.lastIndexOf('/') + 1);
    }

    private JsonNode encaisserEtFacturer(ApiClient api, UUID patient, int decalage, long tarif) {
        JsonNode rdv = FacturationApi.seanceEffectuee(api, patient, jour(decalage));
        JsonNode enc = FacturationApi.ouvrirOk(api, rdv.path("id").asText(), tarif);
        return FacturationApi.emettreOk(api, enc.path("id").asText());
    }

    @Test
    @DisplayName("S6a-6 / S6b-1 Facture hors CNAM 11,500 DT en mode essai : numéro E-000n/année, filigrane « Facture d'essai, sans valeur fiscale », HT 10,748 + TVA 0,752 = TTC 11,500 à 7 %, émetteur et patient copiés")
    void facture_hors_cnam_en_mode_essai() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        long avant = dernierNumeroEssai();
        long auditFacture = Db.compterAuditAction(cabinetA, "CREATE_FACTURE");
        long auditLecture = Db.compterAuditAction(cabinetA, "READ_FACTURE");

        FacturePage f = ouvrirDialogueEtEmettre(p, rdv, 0, false);
        String id = idDansUrl();

        assertThat(f.type()).isEqualTo("Facture");
        assertThat(f.titreEssaiPresent()).as("titre d'essai").isTrue();
        assertThat(f.titreEssai()).isEqualTo("d'essai");
        assertThat(f.titreComplet()).isEqualTo("Facture d'essai");
        assertThat(f.numero()).contains(numeroAffiche(avant + 1, anneeCourante()));
        assertThat(f.filigraneEssaiPresent()).isTrue();
        assertThat(f.filigraneEssai()).containsIgnoringCase("Facture d'essai, sans valeur fiscale");
        assertThat(f.filigraneAnnuleePresent()).isFalse();
        assertThat(sansEspaces(f.ht())).isEqualTo("10,748DT");
        assertThat(sansEspaces(f.tva())).isEqualTo("0,752DT");
        assertThat(sansEspaces(f.ttc())).isEqualTo("11,500DT");
        assertThat(sansEspaces(f.taux())).isEqualTo("7%");
        assertThat(f.client()).contains(p.nom());
        assertThat(f.emetteurIf()).contains(EMETTEUR_IF);
        assertThat(f.emetteurAdresse()).isEqualTo(EMETTEUR_ADRESSE);
        assertThat(f.emetteurNom()).isNotBlank();
        assertThat(f.dateEmission()).isNotBlank();
        assertThat(f.datePrestation()).isNotBlank();
        assertThat(f.mentionsProvisoires()).containsIgnoringCase("provisoires");
        assertThat(f.motifAvoirPresent()).isFalse();
        assertThat(f.imprimerPresent()).isTrue();
        assertThat(f.avoirPresent()).as("le kiné peut annuler par un avoir").isTrue();

        List<String> l = FacturationDb.ligneFacture(id);
        assertThat(l.subList(0, 3)).containsExactly("FACTURE", "true", "EMISE");
        assertThat(l.subList(3, 7)).containsExactly("11500", "10748", "752", "700");
        assertThat(l.get(7)).isEqualTo(String.valueOf(avant + 1));
        assertThat(l.get(8)).isEqualTo(String.valueOf(anneeCourante()));
        assertThat(l.get(11)).contains(p.nom());
        assertThat(FacturationDb.compterLignesCompteur(cabinetA, "FACTURE")).as("la suite réelle n'est jamais consommée en mode essai").isZero();
        assertThat(Db.compterAuditAction(cabinetA, "CREATE_FACTURE")).isEqualTo(auditFacture + 1);
        assertThat(Db.compterAuditAction(cabinetA, "READ_FACTURE")).as("la lecture de la facture est auditée").isGreaterThan(auditLecture);
    }

    @Test
    @DisplayName("S6a-6 Calculs : 26,500 -> HT 24,766 / TVA 1,734 (écran) ; 115 000, 138 000, 172 500, 11 500, 1 millime : arrondi attendu et HT + TVA = TTC (API)")
    void calculs_et_arrondis_a_7_pour_cent() {
        preparerCabinet(26_500);
        Patient p = patient();
        // écran : 26,500
        JsonNode rdv = seanceHorsCnam(p, 0);
        FacturePage f = ouvrirDialogueEtEmettre(p, rdv, 0, false);
        assertThat(sansEspaces(f.ht())).isEqualTo("24,766DT");
        assertThat(sansEspaces(f.tva())).isEqualTo("1,734DT");
        assertThat(sansEspaces(f.ttc())).isEqualTo("26,500DT");

        // API : autres cas du plan (115 000 -> 107 477 / 7 523 ; 138 000 -> 128 972 / 9 028 ; 172 500 -> 161 215 / 11 285 ; 11 500 -> 10 748 / 752)
        long[][] cas = {{115_000, 107_477, 7_523}, {138_000, 128_972, 9_028}, {172_500, 161_215, 11_285}, {11_500, 10_748, 752}, {1, -1, -1}, {999, -1, -1}};
        for (int i = 0; i < cas.length; i++) {
            JsonNode facture = encaisserEtFacturer(kine, p.id(), i + 1, cas[i][0]);
            long ttc = facture.path("totalTtcMillimes").asLong();
            long ht = facture.path("totalHtMillimes").asLong();
            long tva = facture.path("totalTvaMillimes").asLong();
            assertThat(ttc).isEqualTo(cas[i][0]);
            assertThat(ht + tva).as("HT + TVA = TTC pour " + cas[i][0]).isEqualTo(ttc);
            if (cas[i][1] >= 0) {
                assertThat(ht).as("HT de " + cas[i][0]).isEqualTo(cas[i][1]);
                assertThat(tva).as("TVA de " + cas[i][0]).isEqualTo(cas[i][2]);
            }
            assertThat(facture.path("tauxTvaBp").asInt()).isEqualTo(700);
        }
    }

    @Test
    @DisplayName("S6b-9 Le taux de TVA est mémorisé par facture : à 0 %, une nouvelle facture 11,500 = HT 11,500 / TVA 0 ; la première (7 %) est inchangée (API, écran, SQL)")
    void taux_memorise_par_facture() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode f1 = encaisserEtFacturer(kine, p.id(), 0, 11_500);
        assertThat(FacturationApi.patcher(kine, Map.of("tauxTvaBp", 0)).statut()).isEqualTo(200);
        JsonNode f2 = encaisserEtFacturer(kine, p.id(), 1, 11_500);

        assertThat(f2.path("tauxTvaBp").asInt()).isZero();
        assertThat(f2.path("totalHtMillimes").asLong()).isEqualTo(11_500L);
        assertThat(f2.path("totalTvaMillimes").asLong()).isZero();
        List<String> l1 = FacturationDb.ligneFacture(f1.path("id").asText());
        assertThat(l1.subList(3, 7)).as("première facture inchangée").containsExactly("11500", "10748", "752", "700");

        kineConnecte();
        FacturePage page = new FacturePage(driver).ouvrir(f1.path("id").asText());
        assertThat(sansEspaces(page.taux())).isEqualTo("7%");
        assertThat(sansEspaces(page.ht())).isEqualTo("10,748DT");
        page = new FacturePage(driver).ouvrir(f2.path("id").asText());
        assertThat(sansEspaces(page.taux())).isEqualTo("0%");
        assertThat(sansEspaces(page.tva())).isEqualTo("0,000DT");
    }

    @Test
    @DisplayName("S6b-8 Numérotation sans trou : trois factures de suite = n+1, n+2, n+3 ; un avoir prend n+4 (même suite) ; la suite complète du cabinet reste 1..max ; aucune ligne de la suite réelle")
    void numerotation_sans_trou() {
        preparerCabinet(11_500);
        Patient p = patient();
        long avant = dernierNumeroEssai();
        List<JsonNode> factures = new ArrayList<>();
        for (int i = 0; i < 3; i++) factures.add(encaisserEtFacturer(kine, p.id(), i, 11_500));
        for (int i = 0; i < 3; i++) {
            assertThat(factures.get(i).path("numero").asLong()).isEqualTo(avant + 1 + i);
            assertThat(factures.get(i).path("numeroAffiche").asText()).isEqualTo(numeroAffiche(avant + 1 + i, anneeCourante()));
            assertThat(factures.get(i).path("essai").asBoolean()).isTrue();
        }
        JsonNode avoir = FacturationApi.avoirOk(kine, factures.get(1).path("id").asText(), "ERREUR_MONTANT");
        assertThat(avoir.path("numero").asLong()).as("l'avoir est dans la même suite").isEqualTo(avant + 4);
        assertThat(avoir.path("numeroAffiche").asText()).isEqualTo(numeroAffiche(avant + 4, anneeCourante()));

        List<Integer> numeros = FacturationDb.numeros(cabinetA, true, anneeCourante());
        for (int i = 0; i < numeros.size(); i++) assertThat(numeros.get(i)).as("continuité 1..max, aucun trou").isEqualTo(i + 1);
        assertThat(FacturationDb.dernierNumero(cabinetA, "FACTURE_ESSAI", anneeCourante())).isEqualTo(avant + 4);
        assertThat(FacturationDb.compterLignesCompteur(cabinetA, "FACTURE")).isZero();
    }

    @Test
    @DisplayName("Idempotence : redemander l'émission renvoie la même facture (200, aucun numéro consommé) ; le dialogue rouvert propose « Voir la facture » et plus « Émettre »")
    void emission_idempotente() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();
        String encId = FacturationApi.ouvrirOk(kine, rdvId, 11_500).path("id").asText();
        long avant = dernierNumeroEssai();

        ApiClient.Reponse un = FacturationApi.emettre(kine, encId);
        ApiClient.Reponse deux = FacturationApi.emettre(kine, encId);
        assertThat(un.statut()).isEqualTo(201);
        assertThat(deux.statut()).isEqualTo(200);
        assertThat(deux.json().path("id").asText()).isEqualTo(un.json().path("id").asText());
        assertThat(FacturationDb.compterFacturesPatient(p.id())).isEqualTo(1);
        assertThat(FacturationDb.dernierNumero(cabinetA, "FACTURE_ESSAI", anneeCourante())).as("un seul numéro consommé").isEqualTo(avant + 1);

        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        EncaissementDialogPage d = agenda.encaisser(rdvId);
        d.ouvrirEtAttendreResume();
        assertThat(d.voirFacturePresent()).isTrue();
        assertThat(d.voirFacture()).contains(numeroAffiche(avant + 1, anneeCourante()));
        assertThat(d.emettreFacturePresent()).as("une facture active interdit une seconde émission").isFalse();
        FacturePage f = d.voirLaFacture();
        assertThat(f.numero()).contains(numeroAffiche(avant + 1, anneeCourante()));
        assertThat(FacturationDb.dernierNumero(cabinetA, "FACTURE_ESSAI", anneeCourante())).isEqualTo(avant + 1);
    }

    @Test
    @DisplayName("Séance hors accord : la facture est émise (hors CNAM) ; séance avec PEC : le serveur refuse la facture (409 DOCUMENT_NON_FACTURABLE) et ne consomme aucun numéro")
    void facture_hors_accord_et_refus_avec_pec() {
        preparerCabinet(26_500);
        Patient p = patient();
        String pec = pecAccordee(p, 1, false);
        JsonNode sousAccord = FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);
        JsonNode horsAccord = FacturationApi.seanceEffectuee(kine, p.id(), jour(1), pec, true);
        long avant = dernierNumeroEssai();

        String encPec = FacturationApi.ouvrirOk(kine, sousAccord.path("id").asText(), 26_500).path("id").asText();
        ApiClient.Reponse refus = FacturationApi.emettre(kine, encPec);
        assertThat(refus.statut()).isEqualTo(409);
        assertThat(refus.code()).isEqualTo("DOCUMENT_NON_FACTURABLE");
        assertThat(dernierNumeroEssai()).isEqualTo(avant);

        String encHors = FacturationApi.ouvrirOk(kine, horsAccord.path("id").asText(), 26_500).path("id").asText();
        JsonNode f = FacturationApi.emettreOk(kine, encHors);
        assertThat(f.path("totalTtcMillimes").asLong()).isEqualTo(26_500L);
        assertThat(f.path("numero").asLong()).isEqualTo(avant + 1);
    }

    @Test
    @DisplayName("S6b-4 Avoir (kiné) : motif obligatoire (liste fermée), montants négatifs, propre numéro, lien vers l'origine ; l'origine devient « Annulée » (numéro conservé, plus d'avoir proposé) ; audité")
    void avoir_par_le_kine() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        long avant = dernierNumeroEssai();
        long auditAvoir = Db.compterAuditAction(cabinetA, "CREATE_AVOIR");

        FacturePage origine = ouvrirDialogueEtEmettre(p, rdv, 0, false);
        String idOrigine = idDansUrl();
        String numeroOrigine = numeroAffiche(avant + 1, anneeCourante());
        assertThat(origine.numero()).contains(numeroOrigine);

        AvoirDialogPage dialogue = origine.annulerParAvoir();
        assertThat(dialogue.titre()).isEqualTo("Annuler la facture par un avoir");
        assertThat(dialogue.numero()).contains(numeroOrigine);
        assertThat(dialogue.aide()).contains("Rien n'est supprimé");
        for (String m : List.of("ERREUR_MONTANT", "ERREUR_PATIENT", "SEANCE_NON_REALISEE", "REGULARISATION_CNAM", "AUTRE")) {
            assertThat(dialogue.motifPresent(m)).as("motif " + m).isTrue();
        }
        dialogue.confirmer();
        dialogue.attendreMotifErreur();
        assertThat(FacturationDb.compterFacturesPatient(p.id())).as("sans motif : aucun avoir").isEqualTo(1);

        dialogue.choisirMotif("ERREUR_MONTANT");
        assertThat(dialogue.motifCoche("ERREUR_MONTANT")).isTrue();
        dialogue.confirmer();
        dialogue.attendreFerme();
        FacturePage avoir = new FacturePage(driver).attendreCharge();
        attente().until(d -> avoir.motifAvoirPresent());
        String idAvoir = idDansUrl();
        assertThat(idAvoir).isNotEqualTo(idOrigine);

        assertThat(avoir.type()).isEqualTo("Avoir");
        assertThat(avoir.titreComplet()).isEqualTo("Avoir d'essai");
        assertThat(avoir.numero()).contains(numeroAffiche(avant + 2, anneeCourante()));
        assertThat(sansEspaces(avoir.ttc())).isEqualTo("-11,500DT");
        assertThat(sansEspaces(avoir.ht())).isEqualTo("-10,748DT");
        assertThat(sansEspaces(avoir.tva())).isEqualTo("-0,752DT");
        assertThat(avoir.motifAvoir()).contains("Erreur de montant");
        assertThat(avoir.filigraneEssaiPresent()).as("l'avoir d'un cabinet en essai est aussi d'essai").isTrue();
        assertThat(avoir.avoirPresent()).as("on n'annule pas un avoir").isFalse();
        assertThat(avoir.origineLienPresent()).isTrue();

        FacturePage retour = avoir.suivreOrigine();
        assertThat(idDansUrl()).isEqualTo(idOrigine);
        assertThat(retour.type()).isEqualTo("Facture");
        assertThat(retour.numero()).as("le numéro de la facture annulée est conservé").contains(numeroOrigine);
        assertThat(retour.filigraneAnnuleePresent()).isTrue();
        assertThat(retour.filigraneAnnulee()).containsIgnoringCase("Annulée");
        assertThat(retour.avoirPresent()).as("plus d'avoir proposé sur une facture annulée").isFalse();

        List<String> la = FacturationDb.ligneFacture(idAvoir);
        assertThat(la.subList(0, 3)).containsExactly("AVOIR", "true", "EMISE");
        assertThat(la.subList(3, 7)).containsExactly("-11500", "-10748", "-752", "700");
        assertThat(la.get(9)).as("lien vers l'origine").isEqualTo(idOrigine);
        assertThat(la.get(10)).isEqualTo("ERREUR_MONTANT");
        assertThat(FacturationDb.ligneFacture(idOrigine).get(2)).isEqualTo("ANNULEE");
        assertThat(Db.compterAuditAction(cabinetA, "CREATE_AVOIR")).isEqualTo(auditAvoir + 1);
    }

    @Test
    @DisplayName("Après un avoir, une nouvelle facture pour la même séance reçoit un NOUVEAU numéro (suite_avoir_a_confirmer) ; deuxième avoir, avoir d'un avoir et motif inconnu refusés (409 FACTURE_DEJA_ANNULEE, 400)")
    void nouvelle_facture_apres_avoir_et_refus_d_un_second_avoir_suite_avoir_a_confirmer() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();
        long avant = dernierNumeroEssai();
        String encId = FacturationApi.ouvrirOk(kine, rdvId, 11_500).path("id").asText();
        JsonNode f1 = FacturationApi.emettreOk(kine, encId);
        JsonNode avoir = FacturationApi.avoirOk(kine, f1.path("id").asText(), "SEANCE_NON_REALISEE");

        ApiClient.Reponse deuxieme = FacturationApi.avoir(kine, f1.path("id").asText(), "AUTRE");
        assertThat(deuxieme.statut()).isEqualTo(409);
        assertThat(deuxieme.code()).isEqualTo("FACTURE_DEJA_ANNULEE");
        ApiClient.Reponse surAvoir = FacturationApi.avoir(kine, avoir.path("id").asText(), "AUTRE");
        assertThat(surAvoir.statut()).isEqualTo(409);
        assertThat(surAvoir.code()).isEqualTo("FACTURE_DEJA_ANNULEE");
        ApiClient.Reponse inconnu = FacturationApi.avoir(kine, f1.path("id").asText(), "N_IMPORTE_QUOI");
        assertThat(inconnu.statut()).isEqualTo(400);
        assertThat(FacturationDb.compterFacturesPatient(p.id())).as("facture + avoir seulement").isEqualTo(2);

        // nouvelle facture par l'écran
        FacturePage f2 = ouvrirDialogueEtEmettreApresAvoir(rdvId);
        assertThat(f2.numero()).as("nouveau numéro, jamais celui de la facture annulée").contains(numeroAffiche(avant + 3, anneeCourante()));
        assertThat(f2.filigraneAnnuleePresent()).isFalse();
        assertThat(FacturationDb.compterFacturesPatient(p.id())).isEqualTo(3);
    }

    private FacturePage ouvrirDialogueEtEmettreApresAvoir(String rdvId) {
        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        EncaissementDialogPage d = agenda.encaisser(rdvId);
        d.ouvrirEtAttendreResume();
        assertThat(d.emettreFacturePresent()).as("la facture est annulée : on peut en émettre une nouvelle").isTrue();
        return d.emettreFacture();
    }

    @Test
    @DisplayName("Permissions : la secrétaire encaisse et émet la facture hors CNAM et la lit, mais ne voit pas « Annuler par un avoir » et l'API refuse l'avoir (403, rien d'écrit)")
    void la_secretaire_emet_mais_n_annule_pas() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        FacturePage f = ouvrirDialogueEtEmettre(p, rdv, 0, true);
        String id = idDansUrl();

        assertThat(f.type()).isEqualTo("Facture");
        assertThat(f.imprimerPresent()).isTrue();
        assertThat(f.avoirPresent()).as("l'avoir est réservé au kiné (ENCAISSEMENT_ANNULER)").isFalse();
        assertThat(secretaireApi.get("/api/v1/factures/" + id).statut()).isEqualTo(200);
        ApiClient.Reponse r = FacturationApi.avoir(secretaireApi, id, "ERREUR_MONTANT");
        assertThat(r.statut()).isEqualTo(403);
        assertThat(FacturationDb.compterFacturesPatient(p.id())).isEqualTo(1);
        assertThat(FacturationDb.ligneFacture(id).get(2)).isEqualTo("EMISE");
        assertThat(new ApiClient().demarrer().get("/api/v1/factures/" + id).statut()).as("sans session").isEqualTo(401);
    }

    @Test
    @DisplayName("S6b-2 Impression : bouton « Imprimer » présent et actif ; la feuille imprimable (média print) masque les actions et garde le document et le filigrane ; le clic appelle window.print (remplacé : l'impression réelle n'est pas exerçable en headless)")
    void impression_bouton_et_feuille_imprimable() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode f = encaisserEtFacturer(kine, p.id(), 0, 11_500);
        kineConnecte();
        FacturePage page = new FacturePage(driver).ouvrir(f.path("id").asText());

        assertThat(page.imprimerPresent()).isTrue();
        assertThat(page.imprimerActif()).isTrue();
        assertThat(page.actionsAffichees()).as("à l'écran, les actions sont visibles").isTrue();

        // clic : on remplace window.print par un compteur (une vraie impression ouvrirait un dialogue du navigateur)
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("window.__impressions = 0; window.print = function () { window.__impressions++; };");
        page.cliquerImprimer();
        attente().until(d -> ((Number) ((org.openqa.selenium.JavascriptExecutor) d).executeScript("return window.__impressions")).intValue() == 1);

        // feuille imprimable : le média print est émulé (CDP) ; actions masquées, document et filigrane d'essai conservés
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", "print"));
        attente().until(d -> !page.actionsAffichees());
        assertThat(page.documentVisible()).isTrue();
        assertThat(page.filigraneEssaiAffiche()).as("le filigrane d'essai figure sur l'impression").isTrue();
        assertThat(sansEspaces(page.ttc())).isEqualTo("11,500DT");
        assertThat(page.numero()).contains("E-");

        // facture annulée : le filigrane « Annulée » reste en impression
        FacturationApi.avoirOk(kine, f.path("id").asText(), "AUTRE");
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", ""));
        FacturePage annulee = new FacturePage(driver).ouvrir(f.path("id").asText());
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", "print"));
        assertThat(annulee.filigraneAnnuleePresent()).isTrue();
    }

    @Test
    @DisplayName("Isolation A/B : le kiné de B reçoit un 404 identique à un identifiant inconnu sur la facture, l'encaissement, l'émission, l'avoir et l'ouverture d'une séance du cabinet A ; rien n'est écrit ; l'écran de B n'affiche rien de A")
    void isolation_entre_cabinets() {
        preparerCabinet(11_500);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        String rdvId = rdv.path("id").asText();
        JsonNode enc = FacturationApi.ouvrirOk(kine, rdvId, 11_500);
        JsonNode facture = FacturationApi.emettreOk(kine, enc.path("id").asText());
        String encId = enc.path("id").asText();
        String factureId = facture.path("id").asText();
        String inconnu = UUID.randomUUID().toString();

        ApiClient b = kineB();
        long facturesA = FacturationDb.compterFacturesCabinet(cabinetA);
        long encaissementsA = FacturationDb.compterEncaissementsCabinet(cabinetA);
        long facturesB = FacturationDb.compterFacturesCabinet(cabinetB);
        long encaissementsB = FacturationDb.compterEncaissementsCabinet(cabinetB);

        List<ApiClient.Reponse> deA = List.of(
                FacturationApi.lireEncaissement(b, encId), FacturationApi.lireFacture(b, factureId),
                FacturationApi.emettre(b, encId), FacturationApi.avoir(b, factureId, "ERREUR_MONTANT"),
                FacturationApi.ouvrir(b, rdvId, 11_500L));
        List<ApiClient.Reponse> temoins = List.of(
                FacturationApi.lireEncaissement(b, inconnu), FacturationApi.lireFacture(b, inconnu),
                FacturationApi.emettre(b, inconnu), FacturationApi.avoir(b, inconnu, "ERREUR_MONTANT"),
                FacturationApi.ouvrir(b, inconnu, 11_500L));
        for (int i = 0; i < deA.size(); i++) {
            assertThat(deA.get(i).statut()).as("requête " + i + " depuis B vers A").isEqualTo(404);
            assertThat(temoins.get(i).statut()).isEqualTo(404);
            assertThat(deA.get(i).code()).as("même code qu'un identifiant inconnu").isEqualTo(temoins.get(i).code());
            assertThat(deA.get(i).json().path("message").asText()).isEqualTo(temoins.get(i).json().path("message").asText());
            // « instance » reprend le chemin demandé par l'appelant : on normalise l'identifiant qu'il a lui-même fourni
            String demande = List.of(encId, factureId, encId, factureId, rdvId).get(i);
            assertThat(deA.get(i).corps().replace(demande, "ID")).as("corps identique à celui d'un identifiant inconnu")
                    .isEqualTo(temoins.get(i).corps().replace(inconnu, "ID"));
            assertThat(deA.get(i).corps()).as("aucune donnée de A dans la réponse").doesNotContain(p.nom());
        }
        assertThat(FacturationDb.compterFacturesCabinet(cabinetA)).isEqualTo(facturesA);
        assertThat(FacturationDb.compterEncaissementsCabinet(cabinetA)).isEqualTo(encaissementsA);
        assertThat(FacturationDb.compterFacturesCabinet(cabinetB)).as("rien créé dans B").isEqualTo(facturesB);
        assertThat(FacturationDb.compterEncaissementsCabinet(cabinetB)).isEqualTo(encaissementsB);
        assertThat(FacturationDb.ligneFacture(factureId).get(2)).as("la facture de A n'a pas été annulée par B").isEqualTo("EMISE");

        // écran : le kiné de B ouvre l'adresse de la facture de A
        new pages.ConnexionPage(driver).ouvrir().seConnecter(support.Config.KINE_B, support.Config.MDP_KINE_B);
        FacturePage page = new FacturePage(driver);
        page.ouvrirUrl("/factures/" + factureId);
        page.attendreErreur();
        assertThat(page.documentAffiche()).isFalse();
        assertThat(page.texteComplet()).doesNotContain(p.nom()).doesNotContain(facture.path("numeroAffiche").asText());
        assertThat(page.imprimerPresent()).as("pas d'impression d'un document absent").isFalse();
    }

    @Test
    @DisplayName("Confidentialité : ni téléphone, ni date de naissance, ni adresse, ni pièce du patient dans les réponses d'encaissement, de facture et d'avoir, ni sur l'écran de la facture ; le nom du patient y figure (document légal)")
    void confidentialite_des_reponses() {
        preparerCabinet(11_500);
        Patient p = patientDetaille("Rue Confidentielle 12 Zzadresse", "1980-03-04", "99 123 456");
        JsonNode rdv = seanceHorsCnam(p, 0);
        ApiClient.Reponse ouverture = FacturationApi.ouvrir(kine, rdv.path("id").asText(), 11_500L);
        String encId = ouverture.json().path("id").asText();
        ApiClient.Reponse emission = FacturationApi.emettre(kine, encId);
        String factureId = emission.json().path("id").asText();
        ApiClient.Reponse avoir = FacturationApi.avoir(kine, factureId, "AUTRE");
        List<String> corps = List.of(ouverture.corps(), emission.corps(), avoir.corps(),
                FacturationApi.lireEncaissement(kine, encId).corps(), FacturationApi.lireFacture(kine, factureId).corps());
        for (String c : corps) {
            assertThat(c).doesNotContain("99 123 456").doesNotContain("99123456").doesNotContain("Rue Confidentielle").doesNotContain("Zzadresse")
                    .doesNotContain("1980-03-04").doesNotContain("\"telephone\"").doesNotContain("\"dateNaissance\"").doesNotContain("\"numeroPiece\"")
                    .doesNotContain("affiliation").doesNotContain("\"adresse\"");
        }
        assertThat(corps.get(1)).as("le nom du patient figure sur la facture (instantané)").contains(p.nom());

        kineConnecte();
        FacturePage page = new FacturePage(driver).ouvrir(factureId);
        assertThat(page.texteComplet()).doesNotContain("99 123 456").doesNotContain("Zzadresse").doesNotContain("1980").contains(p.nom());
    }

    @Test
    @DisplayName("S6b-8 Cabinet sans facture : la première facture d'essai porte le numéro E-0001/année (cabinet B, nettoyé ensuite) ; l'adresse de l'émetteur est celle du cabinet émetteur")
    void premiere_facture_d_essai_est_E_0001() {
        Assumptions.assumeTrue(FacturationDb.compterFacturesCabinet(cabinetB) == 0, "le cabinet B doit n'avoir aucune facture");
        Assumptions.assumeTrue(FacturationDb.compterLignesCompteur(cabinetB, "FACTURE_ESSAI") == 0, "le cabinet B ne doit avoir aucun compteur");
        Patient pb = patientB();
        ApiClient b = kineB();
        JsonNode facture = encaisserEtFacturer(b, pb.id(), 0, 11_500);
        assertThat(facture.path("numeroAffiche").asText()).isEqualTo("E-0001/" + anneeCourante());
        assertThat(facture.path("essai").asBoolean()).isTrue();
        assertThat(FacturationDb.dernierNumero(cabinetB, "FACTURE_ESSAI", anneeCourante())).isEqualTo(1);
        assertThat(FacturationDb.compterLignesCompteur(cabinetB, "FACTURE")).isZero();
        assertThat(facture.path("emetteurAdresse").asText()).as("B n'hérite pas de l'adresse de A").doesNotContain(EMETTEUR_ADRESSE);
    }

    @Test
    @Disabled("L'arabe est masqué (arabeActif = false, dette D-41) : facture et avoir en RTL (numéros et montants en dir=ltr) seront testés à l'activation de l'arabe, comme S2 à S4 et S3b")
    @DisplayName("Arabe actif : la facture est en RTL, numéro et montants en dir=ltr")
    void rtl_facture() {
    }
}
