package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.FacturationPecPage;
import pages.FacturePecPage;
import pages.GenererFacturePecDialogPage;
import support.ApiClient;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;
import support.PecApi;

/**
 * S6b lot 2 (T3) : génération de la facture CNAM d'une PEC (critères 1, 2, 3, 5, 8, 9, 11, 12), idempotence, liste de séances changée, accord requis,
 * impression. Pile en mode ESSAI : numéros E-xxxx/année, filigrane. Le nettoyage SQL (factures, lignes, compteurs) est celui de FacturationE2EBase.
 */
class FacturePecE2E extends FacturePecE2EBase {

    @Test
    @DisplayName("S6b-1 Génération par l'écran : 10 séances à 11,500 DT = TTC 115,000 / HT 107,477 / TVA 7,523 ; numéro E-xxxx/année (suite d'essai), filigrane et titre « Facture d'essai », 10 lignes, taux mémorisé")
    void s6b1_generation_numero_filigrane_et_montants() {
        PecPrete pec = pecAvecSeances(10, 0);
        long avant = essaiAvant();
        long facturesAvant = FacturationDb.compterFacturesCabinet(cabinetA);
        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(panneau.genererActif()).isTrue();
        assertThat(panneau.modeEssaiPresent()).as("le panneau annonce le mode essai").isTrue();
        assertThat(panneau.refusPresent()).isFalse();

        GenererFacturePecDialogPage dialogue = panneau.generer();
        assertThat(dialogue.titre()).isEqualTo("Générer la facture CNAM");
        assertThat(dialogue.pec()).isEqualTo(pec.code());
        assertThat(dialogue.nb()).isEqualTo("10");
        assertThat(norm(dialogue.ttc())).isEqualTo("115,000DT");
        assertThat(norm(dialogue.ht())).isEqualTo("107,477DT");
        assertThat(norm(dialogue.tva())).isEqualTo("7,523DT");
        assertThat(dialogue.modeEssaiPresent()).isTrue();
        assertThat(dialogue.modeEssai()).contains("facture d'essai").contains("sans valeur fiscale");
        assertThat(FacturationDb.compterFacturesCabinet(cabinetA)).as("l'ouverture du dialogue n'écrit rien").isEqualTo(facturesAvant);

        FacturePecPage f = dialogue.confirmer();
        String id = factureIdDeLUrl();
        assertThat(norm(f.numero())).contains(numeroEssai(avant + 1));
        assertThat(f.type()).isEqualTo("Facture CNAM");
        assertThat(f.titreEssaiPresent()).isTrue();
        assertThat(f.titreComplet()).contains("Facture CNAM").contains("d'essai");
        assertThat(f.filigraneEssaiPresent()).isTrue();
        assertThat(f.filigraneEssai()).containsIgnoringCase("Facture d'essai");
        assertThat(f.lignes()).hasSize(10);
        assertThat(f.lignes().get(0)).contains(jourAffiche(jour(0)));
        assertThat(norm(f.lignes().get(0))).contains("11,500DT");
        assertThat(norm(f.ttc())).isEqualTo("115,000DT");
        assertThat(norm(f.ht())).isEqualTo("107,477DT");
        assertThat(norm(f.tva())).isEqualTo("7,523DT");
        assertThat(norm(f.taux())).isEqualTo("7%");
        assertThat(f.nbSeances()).endsWith("10");
        assertThat(f.pecCode()).endsWith(pec.code());
        assertThat(f.client()).contains(pec.patient().nom());
        assertThat(f.periode()).contains(jourAffiche(jour(0))).contains(jourAffiche(jour(9)));
        assertThat(f.base()).isEqualToIgnoringCase("Base de la facture : part CNAM");
        assertThat(f.mentionsProvisoires()).isNotBlank();
        assertThat(f.avoirPresent()).as("le kiné voit l'avoir sur une facture émise").isTrue();

        List<String> l = FacturationDb.ligneFacture(id);
        assertThat(l.subList(0, 9)).containsExactly("FACTURE", "true", "EMISE", "115000", "107477", "7523", "700", String.valueOf(avant + 1), String.valueOf(anneeCourante()));
        assertThat(FacturationDb.compterLignes(id)).isEqualTo(10);
        assertThat(FacturationDb.sommeLignes(id)).as("total = somme des lignes").isEqualTo(115_000);
        assertThat(FacturationDb.dernierNumero(cabinetA, "FACTURE_ESSAI", anneeCourante())).isEqualTo(avant + 1);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);
        JsonNode api = FacturationApi.lireFacturePec(kine, id).json();
        assertThat(api.path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));
        assertThat(api.path("lignes")).hasSize(10);
        assertThat(api.path("essai").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("S6b-2 Idempotence : redemander la facture d'une PEC (API, corps même faux) renvoie la MÊME facture (200), aucun numéro de plus, aucune ligne de plus (SQL) ; le panneau propose « Ouvrir la facture »")
    void s6b2_deuxieme_demande_meme_facture_aucun_numero() {
        PecPrete pec = pecAvecSeances(10, 0);
        long avant = essaiAvant();
        ApiClient.Reponse r1 = FacturationApi.genererPec(kine, pec.id(), 10, 115_000);
        assertThat(r1.statut()).isEqualTo(201);
        String id = r1.json().path("id").asText();
        long compteur = essaiAvant();
        assertThat(compteur).isEqualTo(avant + 1);

        ApiClient.Reponse r2 = FacturationApi.genererPec(kine, pec.id(), 3, 1);
        assertThat(r2.statut()).as("corps ignoré si la facture existe").isEqualTo(200);
        assertThat(r2.json().path("id").asText()).isEqualTo(id);
        assertThat(r2.json().path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));
        assertThat(FacturationApi.genererPec(kine, pec.id(), 10, 115_000).statut()).isEqualTo(200);

        assertThat(essaiAvant()).as("aucun numéro consommé par la redemande").isEqualTo(compteur);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);
        assertThat(FacturationDb.compterLignes(id)).isEqualTo(10);
        assertThat(FacturationDb.compterLignesPatient(pec.patient().id())).isEqualTo(10);

        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(panneau.ouvrirFacturePresent()).isTrue();
        assertThat(panneau.genererPresent()).as("plus de bouton de génération").isFalse();
        assertThat(norm(panneau.factureActive())).contains(numeroEssai(avant + 1));
        FacturePecPage f = panneau.ouvrirFacture();
        assertThat(factureIdDeLUrl()).isEqualTo(id);
        assertThat(norm(f.numero())).contains(numeroEssai(avant + 1));
        assertThat(essaiAvant()).isEqualTo(compteur);
    }

    @Test
    @DisplayName("S6b-2 Deux générations simultanées (6 requêtes en parallèle) : une seule facture, un seul numéro consommé, une réponse 201 et les autres 200 sur la même facture")
    void s6b2_generations_simultanees_une_seule_facture() throws Exception {
        PecPrete pec = pecAvecSeances(10, 0);
        long avant = essaiAvant();
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(6);
        try {
            java.util.concurrent.CountDownLatch depart = new java.util.concurrent.CountDownLatch(1);
            java.util.List<java.util.concurrent.Future<ApiClient.Reponse>> futurs = new java.util.ArrayList<>();
            for (int i = 0; i < 6; i++) {
                futurs.add(pool.submit(() -> {
                    ApiClient api = new ApiClient().connecte(support.Config.KINE_A, support.Config.MDP_DEMO);
                    depart.await();
                    return FacturationApi.genererPec(api, pec.id(), 10, 115_000);
                }));
            }
            depart.countDown();
            java.util.Set<String> ids = new java.util.HashSet<>();
            int crees = 0;
            for (java.util.concurrent.Future<ApiClient.Reponse> f : futurs) {
                ApiClient.Reponse r = f.get(60, java.util.concurrent.TimeUnit.SECONDS);
                assertThat(r.statut()).as(r.corps()).isIn(200, 201);
                if (r.statut() == 201) crees++;
                ids.add(r.json().path("id").asText());
            }
            assertThat(crees).as("une seule création").isEqualTo(1);
            assertThat(ids).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(essaiAvant()).isEqualTo(avant + 1);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);
        assertThat(FacturationDb.compterLignesPatient(pec.patient().id())).isEqualTo(10);
    }

    @Test
    @DisplayName("S6b-2 Panneau périmé : la facture est générée ailleurs pendant que le dialogue est ouvert ; confirmer ouvre la MÊME facture, sans numéro de plus")
    void s6b2_panneau_perime_ouvre_la_meme_facture() {
        PecPrete pec = pecAvecSeances(10, 0);
        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        GenererFacturePecDialogPage dialogue = panneau.generer();
        long avant = essaiAvant();
        JsonNode existante = FacturationApi.genererPecOk(kine, pec.id());
        assertThat(essaiAvant()).isEqualTo(avant + 1);

        dialogue.confirmer();
        assertThat(factureIdDeLUrl()).isEqualTo(existante.path("id").asText());
        assertThat(essaiAvant()).isEqualTo(avant + 1);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("S6b-3 Liste de séances changée entre l'aperçu et la génération : 409 LISTE_SEANCES_CHANGEE, rien d'écrit ni numéro consommé ; l'aperçu est relu avec l'explication ; une seconde génération passe avec 11 séances")
    void s6b3_liste_changee_409_rien_d_ecrit() {
        PecPrete pec = pecAvecSeances(10, 0);
        assertThat(PecApi.accord(kine, pec.id(), "ACCORDEE", 12).statut()).as("accord relevé à 12").isEqualTo(200);
        long avant = essaiAvant();
        long facturesAvant = FacturationDb.compterFacturesCabinet(cabinetA);

        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        panneau.attendreFacturables(10);
        GenererFacturePecDialogPage dialogue = panneau.generer();
        // une séance de plus est effectuée, dans l'accord, après l'aperçu
        FacturationApi.seanceEffectuee(kine, pec.patient().id(), jour(10), pec.id(), false);
        dialogue.confirmerSansAttendre();
        dialogue.attendreFerme();
        panneau.attendreExplication();
        assertThat(panneau.explication()).contains("La liste des séances a changé");
        panneau.attendreFacturables(11);
        assertThat(norm(panneau.ttc())).isEqualTo("126,500DT");
        assertThat(chemin()).startsWith("/pec/");
        assertThat(FacturationDb.compterFacturesPec(pec.id())).as("rien n'est écrit").isZero();
        assertThat(essaiAvant()).as("aucun numéro consommé").isEqualTo(avant);
        assertThat(FacturationDb.compterFacturesCabinet(cabinetA)).isEqualTo(facturesAvant);

        // l'API refuse aussi un aperçu périmé (nombre ou total)
        ApiClient.Reponse perime = FacturationApi.genererPec(kine, pec.id(), 10, 115_000);
        assertThat(perime.statut()).isEqualTo(409);
        assertThat(perime.code()).isEqualTo("LISTE_SEANCES_CHANGEE");
        ApiClient.Reponse totalPerime = FacturationApi.genererPec(kine, pec.id(), 11, 115_000);
        assertThat(totalPerime.statut()).isEqualTo(409);
        assertThat(totalPerime.code()).isEqualTo("LISTE_SEANCES_CHANGEE");
        assertThat(essaiAvant()).isEqualTo(avant);

        FacturePecPage f = panneau.generer().confirmer();
        assertThat(f.lignes()).hasSize(11);
        assertThat(norm(f.ttc())).isEqualTo("126,500DT");
        assertThat(norm(f.numero())).contains(numeroEssai(avant + 1));
        assertThat(FacturationDb.sommeLignes(factureIdDeLUrl())).isEqualTo(126_500);
    }

    @Test
    @DisplayName("S6b-5 Séance hors accord : non facturée (absente de la facture et du total), listée à part « hors accord » dans le panneau avant et après la génération")
    void s6b5_hors_accord_non_facturee_et_listee() {
        PecPrete pec = pecAvecSeances(10, 1);
        JsonNode horsAccord = rdvDuJour(pec, 10);
        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(panneau.nonFacturables()).hasSize(1);
        assertThat(panneau.nonFacturables().get(0)).contains(jourAffiche(jour(10))).contains("hors accord");

        FacturePecPage f = panneau.generer().confirmer();
        assertThat(f.lignes()).hasSize(10);
        assertThat(f.lignes()).noneMatch(t -> t.contains(jourAffiche(jour(10))));
        assertThat(norm(f.ttc())).isEqualTo("115,000DT");
        assertThat(f.nbSeances()).endsWith("10");
        assertThat(FacturationDb.compterLignesRdv(horsAccord.path("id").asText())).as("la séance hors accord n'est sur aucune facture").isZero();

        FacturationPecPage apres = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(apres.nonFacturables()).hasSize(1);
        assertThat(apres.nonFacturables().get(0)).contains("hors accord");
    }

    @Test
    @DisplayName("S6b-5 Au-delà de l'accord : accord réduit à 8 sur 10 séances faites, la facture porte 8 séances (92,000), les 2 dernières sont listées « au-delà de l'accord » et non facturées")
    void s6b5_au_dela_de_l_accord_non_facture_et_liste() {
        PecPrete pec = pecAvecSeances(10, 0);
        assertThat(PecApi.accord(kine, pec.id(), "ACCORDEE", 8).statut()).isEqualTo(200);
        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(panneau.facturables()).hasSize(8);
        assertThat(panneau.nonFacturables()).hasSize(2);
        assertThat(panneau.nonFacturables().get(0)).contains("au-delà");

        GenererFacturePecDialogPage dialogue = panneau.generer();
        assertThat(dialogue.nb()).isEqualTo("8");
        assertThat(norm(dialogue.ttc())).isEqualTo("92,000DT");
        FacturePecPage f = dialogue.confirmer();
        assertThat(f.lignes()).hasSize(8);
        assertThat(f.lignes()).noneMatch(t -> t.contains(jourAffiche(jour(8)))).noneMatch(t -> t.contains(jourAffiche(jour(9))));
        assertThat(norm(f.ttc())).isEqualTo("92,000DT");
        assertThat(FacturationDb.compterLignesRdv(rdvDuJour(pec, 8).path("id").asText())).isZero();
        assertThat(FacturationDb.compterLignesRdv(rdvDuJour(pec, 9).path("id").asText())).isZero();
    }

    @Test
    @DisplayName("S6b-9 Taux de TVA mémorisé : facture à 7 % puis taux du cabinet à 0 % ne la change pas ; l'avoir et la nouvelle facture : la nouvelle est à 0 % (HT = TTC)")
    void s6b9_taux_memorise_par_facture() {
        PecPrete pec = pecAvecSeances(10, 0);
        JsonNode f1 = FacturationApi.genererPecOk(kine, pec.id());
        assertThat(f1.path("tauxTvaBp").asInt()).isEqualTo(700);
        assertThat(FacturationApi.patcher(kine, Map.of("tauxTvaBp", 0)).statut()).isEqualTo(200);

        kineConnecte();
        FacturePecPage f = new FacturePecPage(driver).ouvrir(f1.path("id").asText());
        assertThat(norm(f.taux())).as("la facture émise garde son taux").isEqualTo("7%");
        assertThat(norm(f.ht())).isEqualTo("107,477DT");
        assertThat(norm(f.tva())).isEqualTo("7,523DT");

        FacturationApi.avoirPecOk(kine, f1.path("id").asText(), "ERREUR_MONTANT");
        JsonNode f2 = FacturationApi.genererPecOk(kine, pec.id());
        assertThat(f2.path("tauxTvaBp").asInt()).isZero();
        FacturePecPage nouvelle = new FacturePecPage(driver).ouvrir(f2.path("id").asText());
        assertThat(norm(nouvelle.taux())).isEqualTo("0%");
        assertThat(norm(nouvelle.ht())).isEqualTo("115,000DT");
        assertThat(norm(nouvelle.tva())).isEqualTo("0,000DT");
    }

    @Test
    @DisplayName("S6b-5 Accord requis : accord EN_ATTENTE ou REFUSEE refuse la génération avec la raison (409 ACCORD_REQUIS + raison, panneau désactivé avec explication) ; rien n'est écrit")
    void s6b5_accord_requis_en_attente_et_refusee() {
        Patient p = patient();
        Map<String, Object> corps = PecApi.corps(p.id(), PecApi.numeroUnique(), 4);
        String id = PecApi.creer(kine, corps).path("id").asText();
        for (int i = 0; i < 3; i++) FacturationApi.seanceEffectuee(kine, p.id(), jour(i), id, true);
        assertThat(PecApi.confirmer(kine, id).statut()).as("PEC confirmable sans accord").isEqualTo(200);
        long avant = essaiAvant();

        // EN_ATTENTE
        ApiClient.Reponse apercu = FacturationApi.apercuPec(kine, id);
        assertThat(apercu.json().path("generable").asBoolean()).isFalse();
        assertThat(apercu.json().path("refus").asText()).isEqualTo("ACCORD_REQUIS");
        ApiClient.Reponse refus = FacturationApi.genererPec(kine, id, 3, 34_500);
        assertThat(refus.statut()).isEqualTo(409);
        assertThat(refus.code()).isEqualTo("ACCORD_REQUIS");
        assertThat(refus.json().path("raison").asText()).isEqualTo("EN_ATTENTE");

        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(id);
        assertThat(panneau.refusPresent()).isTrue();
        assertThat(panneau.refus()).contains("accord de la CNAM");
        assertThat(panneau.genererActif()).as("bouton désactivé").isFalse();

        // REFUSEE (accord posé après la confirmation)
        ApiClient.Reponse refusee = PecApi.accord(kine, id, "REFUSEE", null);
        assertThat(refusee.statut()).as("accord REFUSEE posé sur une PEC confirmée : " + refusee.corps()).isEqualTo(200);
        ApiClient.Reponse refus2 = FacturationApi.genererPec(kine, id, 3, 34_500);
        assertThat(refus2.statut()).isEqualTo(409);
        assertThat(refus2.code()).isEqualTo("ACCORD_REQUIS");
        assertThat(refus2.json().path("raison").asText()).isEqualTo("REFUSEE");
        assertThat(FacturationDb.compterFacturesPec(id)).isZero();
        assertThat(essaiAvant()).isEqualTo(avant);
    }

    @Test
    @DisplayName("S6b-5 Accord refusé pendant que le dialogue est ouvert : le dialogue se ferme, le panneau est relu et explique la raison « L'accord de la CNAM a été refusé » ; rien n'est écrit")
    void s6b5_accord_refuse_pendant_le_dialogue_explique_la_raison() {
        PecPrete pec = pecAvecSeances(5, 0);
        long avant = essaiAvant();
        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        GenererFacturePecDialogPage dialogue = panneau.generer();
        assertThat(PecApi.accord(kine, pec.id(), "REFUSEE", null).statut()).isEqualTo(200);
        dialogue.confirmerSansAttendre();
        dialogue.attendreFerme();
        panneau.attendreExplication();
        assertThat(panneau.explication()).contains("Un accord de la CNAM");
        assertThat(panneau.explicationRaisonPresente()).isTrue();
        assertThat(panneau.explicationRaison()).contains("refusé");
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isZero();
        assertThat(essaiAvant()).isEqualTo(avant);
    }

    @Test
    @DisplayName("S6b-5 PEC sans séance facturable : 409 AUCUNE_SEANCE_FACTURABLE côté API et rien n'est généré ; PEC non confirmée : 409 PEC_NON_CONFIRMEE")
    void s6b5_refus_aucune_facturable_et_non_confirmee() {
        PecPrete vide = pecAvecSeances(0, 0);
        ApiClient.Reponse r = FacturationApi.genererPec(kine, vide.id(), 1, 11_500);
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("AUCUNE_SEANCE_FACTURABLE");
        assertThat(FacturationApi.genererPec(kine, vide.id(), 0, 0).statut()).as("corps hors contrat (minimum 1) : 400").isEqualTo(400);

        Patient p = patient();
        String id = pecAccordee(p, 3, false);
        FacturationApi.seanceEffectuee(kine, p.id(), jour(0), id, false);
        ApiClient.Reponse brouillon = FacturationApi.genererPec(kine, id, 1, 11_500);
        assertThat(brouillon.statut()).isEqualTo(409);
        assertThat(brouillon.code()).isEqualTo("PEC_NON_CONFIRMEE");
        assertThat(FacturationDb.compterFacturesPec(vide.id())).isZero();
        assertThat(FacturationDb.compterFacturesPec(id)).isZero();
    }

    @Test
    @DisplayName("S6b-11 Une seule suite de numéros : facture de séance, facture CNAM puis facture de séance portent trois numéros CONSÉCUTIFS ; la facture CNAM a une PEC, celle de séance n'en a pas")
    void s6b11_une_seule_suite_facture_seance_et_facture_pec() {
        PecPrete pec = pecAvecSeances(3, 0);
        Patient horsCnam = patient();
        long avant = essaiAvant();
        JsonNode e1 = FacturationApi.ouvrirOk(kine, seanceHorsCnam(horsCnam, 20).path("id").asText(), 30_000);
        JsonNode f1 = FacturationApi.emettreOk(kine, e1.path("id").asText());
        JsonNode fp = FacturationApi.genererPecOk(kine, pec.id());
        JsonNode e2 = FacturationApi.ouvrirOk(kine, seanceHorsCnam(horsCnam, 21).path("id").asText(), 30_000);
        JsonNode f2 = FacturationApi.emettreOk(kine, e2.path("id").asText());

        assertThat(f1.path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));
        assertThat(fp.path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 2));
        assertThat(f2.path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 3));
        assertThat(FacturationDb.compter("select count(*) from facture where id = ?::uuid and pec_id is not null", fp.path("id").asText())).isEqualTo(1);
        assertThat(FacturationDb.compter("select count(*) from facture where id in (?::uuid, ?::uuid) and pec_id is null",
                f1.path("id").asText(), f2.path("id").asText())).isEqualTo(2);
        assertThat(FacturationApi.lireFacture(kine, fp.path("id").asText()).statut()).as("une facture CNAM n'est pas lisible par la route des factures de séance").isEqualTo(404);
        assertThat(FacturationApi.lireFacturePec(kine, f1.path("id").asText()).statut()).as("ni l'inverse").isEqualTo(404);
        List<Integer> numeros = FacturationDb.numeros(cabinetA, true, anneeCourante());
        for (int i = 0; i < numeros.size(); i++) assertThat(numeros.get(i)).as("suite sans trou").isEqualTo(i + 1);
    }

    @Test
    @DisplayName("S6b-12 Aucune suppression : pas de route DELETE (404 ou 405, facture intacte), DELETE refusé en SQL au rôle applicatif sur facture et facture_seance, total = somme des lignes")
    void s6b12_aucune_suppression_et_coherence() {
        PecPrete pec = pecAvecSeances(10, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        ApiClient.Reponse suppr = kine.ecrire("DELETE", "/api/v1/factures-pec/" + id, null);
        assertThat(suppr.statut()).isIn(404, 405);
        assertThat(FacturationApi.lireFacturePec(kine, id).statut()).isEqualTo(200);
        assertThat(FacturationDb.tenterSupprimerEnRoleApplicatif("facture", id)).as("DELETE facture refusé").isNotNull();
        String ligne = FacturationDb.texteUn("select id::text from facture_seance where facture_id = ?::uuid limit 1", id);
        assertThat(FacturationDb.tenterSupprimerEnRoleApplicatif("facture_seance", ligne)).as("DELETE ligne refusé").isNotNull();
        assertThat(FacturationDb.compterLignes(id)).isEqualTo(10);
        assertThat(FacturationDb.sommeLignes(id)).isEqualTo(f.path("totalTtcMillimes").asLong());
    }

    @Test
    @DisplayName("S6b-2 Impression : window.print remplacé (aucune fenêtre) ; en média print les actions sont masquées, le document, les lignes et le filigrane d'essai restent ; facture annulée : filigrane « Annulée »")
    void impression_sans_fenetre_et_feuille_imprimable() {
        PecPrete pec = pecAvecSeances(10, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        kineConnecte();
        FacturePecPage page = new FacturePecPage(driver).ouvrir(f.path("id").asText());
        assertThat(page.imprimerPresent()).isTrue();
        assertThat(page.actionsAffichees()).isTrue();
        ((JavascriptExecutor) driver).executeScript("window.__impressions = 0; window.print = function () { window.__impressions++; };");
        page.cliquerImprimer();
        attente().until(d -> ((Number) ((JavascriptExecutor) d).executeScript("return window.__impressions")).intValue() == 1);

        ((ChromeDriver) driver).executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", "print"));
        attente().until(d -> !page.actionsAffichees());
        assertThat(page.documentVisible()).isTrue();
        assertThat(page.filigraneEssaiAffiche()).as("le filigrane d'essai figure sur l'impression").isTrue();
        assertThat(page.lignes()).hasSize(10);
        assertThat(norm(page.ttc())).isEqualTo("115,000DT");

        FacturationApi.avoirPecOk(kine, f.path("id").asText(), "AUTRE");
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", ""));
        FacturePecPage annulee = new FacturePecPage(driver).ouvrir(f.path("id").asText());
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setEmulatedMedia", Map.of("media", "print"));
        assertThat(annulee.filigraneAnnuleePresent()).isTrue();
        assertThat(annulee.filigraneAnnulee()).containsIgnoringCase("annulée");
    }

    @Test
    @DisplayName("Confidentialité : la facture CNAM et sa réponse d'API ne contiennent ni téléphone, ni date de naissance, ni adresse du patient, ni affiliation")
    void facture_sans_donnees_inutiles() {
        Patient p = patientDetaille("9 rue Intime, Tunis", "1980-05-17", "+21620123456");
        String pecId = pecAccordee(p, 3, false);
        for (int i = 0; i < 3; i++) FacturationApi.seanceEffectuee(kine, p.id(), jour(i), pecId, false);
        assertThat(PecApi.confirmer(kine, pecId).statut()).isEqualTo(200);
        String racine = PecApi.lire(kine, pecId).path("affiliationRacine").asText();
        ApiClient.Reponse r = FacturationApi.genererPec(kine, pecId, 3, 34_500);
        assertThat(r.statut()).isEqualTo(201);
        assertThat(r.corps()).doesNotContain("21620123456").doesNotContain("1980-05-17").doesNotContain("Intime");
        if (!racine.isBlank()) assertThat(r.corps()).doesNotContain(racine);
        kineConnecte();
        FacturePecPage page = new FacturePecPage(driver).ouvrir(r.json().path("id").asText());
        assertThat(page.texteComplet()).doesNotContain("20123456").doesNotContain("17/05/1980").doesNotContain("Intime");
    }
}
