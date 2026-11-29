package tests;

import static org.assertj.core.api.Assertions.assertThat;
import static support.Affichage.dt;
import static support.Affichage.jour;
import static support.Affichage.norm;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ADeclarerPage;
import pages.AccesRefusePage;
import pages.AjouterFacturesDialogPage;
import pages.AvoirDialogPage;
import pages.BureauDeclarationDialogPage;
import pages.ConnexionPage;
import pages.DeclarationDetailPage;
import pages.DeclarationsListePage;
import pages.FacturePecPage;
import pages.SeuilDeclarationPage;
import pages.ShellPage;
import support.ApiClient;
import support.CabinetReel;
import support.CabinetReel.Facture;
import support.Config;
import support.DeclarationApi;
import support.E2EBase;
import support.FacturationApi;
import support.Fixtures;

/**
 * S7a lot 1 (plan 11.4, E1) : déclaration CNAM, BROUILLONS seulement (confirmer, déposer, terminer sont du lot 2). Chaque test crée son cabinet FICTIF NEUF
 * en facturation RÉELLE (ligne {@code validation_facturation} posée en SQL propriétaire, voir {@link CabinetReel}) : la pile de démonstration n'a que des
 * factures d'essai. Un test par critère du lot 1 (L1.1 à L1.14) plus les cas d'erreur (refus 409, 403, 404, seuil invalide) et la séparation entre cabinets.
 * Le mobile (390 x 844) est dans {@link DeclarationLot1MobileE2E}.
 */
class DeclarationLot1E2E extends E2EBase {

    private ShellPage connecter(String email, String mdp) {
        return new ConnexionPage(driver).ouvrir().seConnecter(email, mdp);
    }

    private ShellPage connecterKine(CabinetReel c) {
        return connecter(c.email, c.mdp);
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("L1.2/L1.8/L1.9/L1.10 « À déclarer » : trois factures réelles regroupées par bureau, une en alerte (> 30 jours) ; facture d'essai et facture hors CNAM absentes ; pastille du menu")
    void a_declarer_regroupe_par_bureau_avec_alerte_sans_essai_ni_hors_cnam() {
        CabinetReel c = CabinetReel.neufEnEssai("Cabinet Declaration Fictif A");
        Facture essai = c.facture("13"); // émise en mode essai : numéro E-..., le reste après la levée
        c.leverModeEssai();
        Facture a = c.facture("13");
        Facture b = c.facture("13");
        Facture z = c.facture("99");
        c.vieillir(z.id(), 45);
        String horsCnam = c.factureHorsCnam();

        ShellPage shell = connecterKine(c);
        assertThat(shell.menuDeclarationsPresent()).as("entrée de menu du kiné").isTrue();
        attente().until(d -> shell.pastilleDeclarationsPresente());
        assertThat(shell.pastilleDeclarations()).as("pastille : une seule facture en alerte").isEqualTo("1");

        ADeclarerPage page = new ADeclarerPage(driver).ouvrir();
        assertThat(page.modeEssaiAffiche()).as("cabinet en facturation réelle : pas de bandeau d'essai").isFalse();
        assertThat(page.bureaux()).containsExactly("13", "99");
        assertThat(page.facturesDuBureau("13")).containsExactlyInAnyOrder(a.id(), b.id());
        assertThat(page.facturesDuBureau("99")).containsExactly(z.id());
        assertThat(page.ligneAffichee(essai.id())).as("facture d'essai jamais proposée").isFalse();
        assertThat(page.ligneAffichee(horsCnam)).as("facture hors CNAM jamais proposée").isFalse();
        assertThat(page.toutesLesFactures()).hasSize(3);
        assertThat(page.enAlerte(z.id())).isTrue();
        assertThat(page.enAlerte(a.id())).isFalse();
        assertThat(page.enAlerte(b.id())).isFalse();
        assertThat(page.texteLigne(z.id())).contains("En alerte").contains("il y a 45 jours");
        assertThat(norm(page.texteLigne(a.id()))).contains(norm(a.numero())).contains("115,000DT");
        assertThat(page.texteLigne(a.id())).containsIgnoringCase(a.patientNom());
        assertThat(page.resume()).contains("À déclarer : 3").contains("30 jours").contains("alerte").endsWith("1.");
        assertThat(page.essaiIgnoreesPresent()).isTrue();
        assertThat(page.essaiIgnorees()).startsWith("1 facture d'essai");

        // le serveur dit la même chose que l'écran
        JsonNode api = DeclarationApi.aDeclarer(c.kine).json();
        assertThat(api.path("modeEssai").asBoolean()).isFalse();
        assertThat(api.path("items")).hasSize(3);
        assertThat(api.path("nbEssaiIgnorees").asInt()).isEqualTo(1);
        assertThat(DeclarationApi.resume(c.kine).json().path("nbEnAlerte").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("L1.1/L1.3/L1.6 parcours : création du brouillon (bureau 13), ajout de deux factures (230,000 TTC / 214,954 HT / 15,046 TVA), retrait (facture inchangée, de nouveau à déclarer)")
    void creer_ajouter_deux_factures_resume_retirer_retour_a_declarer() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif B");
        Facture a = c.facture("13");
        Facture b = c.facture("13");
        Facture z = c.facture("99");
        connecterKine(c);

        // création par l'écran : « Nouvelle déclaration », choix du bureau, ouverture immédiate
        DeclarationsListePage liste = new DeclarationsListePage(driver).ouvrir();
        assertThat(liste.videAffiche()).as("aucune déclaration : état vide").isTrue();
        BureauDeclarationDialogPage dialogue = liste.nouvelle();
        assertThat(dialogue.titre()).isEqualTo("Nouvelle déclaration");
        dialogue.choisirDeLaListe("13", "13").confirmer();
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).attendreCharge();
        attente().until(d -> detail.chemin().matches("/declarations/[0-9a-f-]{36}"));
        String declId = detail.idDeLUrl();
        assertThat(detail.titre()).as("un brouillon n'a pas de code DEC").isEqualTo("Brouillon du " + jour(c.aujourdhui()));
        assertThat(detail.statut()).isEqualTo("Brouillon");
        assertThat(detail.bureau()).contains("13");
        assertThat(detail.videAffiche()).isTrue();
        assertThat(norm(detail.ttc())).isEqualTo("0,000DT");
        assertThat(detail.changerBureauPresent()).isTrue();
        assertThat(c.compterDeclarations()).isEqualTo(1);

        // ajout : seules les factures du bureau 13 sont proposées, celle du 99 est comptée à part
        AjouterFacturesDialogPage ajout = detail.ajouter();
        assertThat(ajout.propositions()).containsExactlyInAnyOrder(a.id(), b.id());
        assertThat(ajout.autreBureauAffiche()).isTrue();
        assertThat(ajout.autreBureau()).startsWith("1 autre facture est d'un autre bureau");
        assertThat(ajout.confirmerActif()).as("rien de coché : pas d'ajout possible").isFalse();
        assertThat(ajout.raisonAffichee()).isTrue();
        ajout.toutSelectionner();
        assertThat(ajout.selection()).isEqualTo("2 factures choisies");
        ajout.confirmer();
        ajout.attendreFerme();
        detail.attendreNombre(2);
        assertThat(detail.factures()).containsExactlyInAnyOrder(a.id(), b.id());
        assertThat(detail.nbFactures()).isEqualTo("2 factures");
        assertThat(norm(detail.ttc())).isEqualTo(dt(230_000));
        assertThat(norm(detail.ht())).isEqualTo(dt(214_954));
        assertThat(norm(detail.tva())).isEqualTo(dt(15_046));
        assertThat(detail.compteur()).isEqualTo("2 sur 200 factures");
        assertThat(norm(detail.texteFacture(a.id()))).contains(norm(a.numero())).contains("115,000DT");
        assertThat(c.liensActifs(declId)).isEqualTo(2);
        JsonNode serveur = DeclarationApi.lire(c.kine, declId).json();
        assertThat(serveur.path("resume").path("totalTtcMillimes").asLong()).isEqualTo(230_000);
        assertThat(serveur.path("resume").path("totalHtMillimes").asLong()).isEqualTo(214_954);
        assertThat(serveur.path("resume").path("totalTvaMillimes").asLong()).isEqualTo(15_046);
        assertThat(detail.changerBureauPresent()).as("le bureau ne change plus dès qu'il y a une facture").isFalse();

        // « À déclarer » ne propose plus les deux factures déclarées
        ADeclarerPage aDeclarer = new ADeclarerPage(driver).ouvrir();
        assertThat(aDeclarer.toutesLesFactures()).containsExactly(z.id());

        // retrait : la facture garde son numéro, sa date et ses montants ; le lien est conservé (retiré), aucun numéro consommé
        List<String> avant = c.ligneFacture(b.id());
        driver.get(Config.FRONT + "/declarations/" + declId);
        detail.attendreCharge().attendreNombre(2);
        detail.retirer(b.id());
        detail.attendreNombre(1);
        assertThat(detail.factures()).containsExactly(a.id());
        assertThat(norm(detail.ttc())).isEqualTo(dt(115_000));
        assertThat(norm(detail.ht())).isEqualTo(dt(107_477));
        assertThat(norm(detail.tva())).isEqualTo(dt(7_523));
        assertThat(detail.messageAffiche()).isTrue();
        assertThat(detail.message()).contains("est retirée").contains("de nouveau à déclarer");
        assertThat(c.ligneFacture(b.id())).as("la facture retirée est inchangée").isEqualTo(avant);
        assertThat(c.liens(declId)).as("le lien est conservé").isEqualTo(2);
        assertThat(c.liensActifs(declId)).isEqualTo(1);

        // retour dans « À déclarer », avec le même numéro
        ADeclarerPage retour = new ADeclarerPage(driver).ouvrir();
        assertThat(retour.facturesDuBureau("13")).containsExactly(b.id());
        assertThat(norm(retour.texteLigne(b.id()))).contains(norm(b.numero()));
        // la liste des déclarations montre le brouillon avec une facture
        DeclarationsListePage apres = new DeclarationsListePage(driver).ouvrir();
        assertThat(apres.declarations()).containsExactly(declId);
        assertThat(apres.statutLigne(declId)).isEqualTo("BROUILLON");
        assertThat(apres.texteLigne(declId)).contains("1 facture").contains("Brouillon du " + jour(c.aujourdhui()));
        assertThat(norm(apres.texteLigne(declId))).contains("115,000DT");
    }

    @Test
    @DisplayName("L1.1 « Préparer une déclaration » depuis « À déclarer » : un clic crée le brouillon du bureau et l'ouvre")
    void preparer_une_declaration_en_un_clic() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif C");
        Facture z = c.facture("99");
        connecterKine(c);
        ADeclarerPage page = new ADeclarerPage(driver).ouvrir();
        assertThat(page.boutonPreparerPresent("99")).isTrue();
        DeclarationDetailPage detail = page.preparer("99");
        attente().until(d -> detail.chemin().matches("/declarations/[0-9a-f-]{36}"));
        assertThat(detail.bureau()).contains("99");
        assertThat(detail.avertissementBureauAffiche()).as("bureau hors de la liste : avertissement non bloquant").isTrue();
        assertThat(detail.statut()).isEqualTo("Brouillon");
        assertThat(c.compterDeclarations()).isEqualTo(1);
        AjouterFacturesDialogPage ajout = detail.ajouter();
        assertThat(ajout.propositions()).containsExactly(z.id());
        assertThat(ajout.autreBureauAffiche()).isFalse();
    }

    @Test
    @DisplayName("H7a-8 avoir refusé tant que la facture est dans un brouillon (message de déblocage avec lien vers la déclaration), possible après retrait ; la nouvelle facture est proposée")
    void avoir_refuse_dans_un_brouillon_puis_possible_apres_retrait() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif D");
        Facture f = c.facture("13");
        String declId = DeclarationApi.creerOk(c.kine, "13").path("id").asText();
        DeclarationApi.ajouterOk(c.kine, declId, f.id());
        connecterKine(c);

        FacturePecPage facture = new FacturePecPage(driver).ouvrir(f.id());
        AvoirDialogPage avoir = facture.annulerParAvoir();
        avoir.choisirMotif("ERREUR_MONTANT").confirmer();
        avoir.attendreErreur();
        assertThat(avoir.codeErreur()).isEqualTo("FACTURE_DECLAREE");
        assertThat(avoir.raisonErreur()).isEqualTo("BROUILLON");
        assertThat(avoir.texteErreur()).contains("dans une déclaration en préparation").contains("retirer").contains("avoir");
        assertThat(avoir.lienDeblocagePresent()).as("le kiné a un lien vers la déclaration").isTrue();
        assertThat(c.documentsDeLaPec(f.pecId())).as("aucun avoir créé").isEqualTo(1);
        assertThat(c.ligneFacture(f.id()).get(0)).isEqualTo("EMISE");

        // le lien mène à la déclaration ; on y retire la facture
        avoir.suivreLienDeblocage();
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).attendreCharge();
        assertThat(detail.idDeLUrl()).isEqualTo(declId);
        detail.retirer(f.id());
        detail.attendreNombre(0);

        // l'avoir est maintenant possible
        FacturePecPage retour = new FacturePecPage(driver).ouvrir(f.id());
        AvoirDialogPage avoir2 = retour.annulerParAvoir();
        avoir2.choisirMotif("ERREUR_MONTANT").confirmer();
        avoir2.attendreFerme();
        attente().until(d -> !retour.chemin().endsWith(f.id()));
        retour.attendreCharge();
        assertThat(retour.type()).isEqualTo("Avoir CNAM");
        assertThat(c.documentsDeLaPec(f.pecId())).as("facture et avoir").isEqualTo(2);
        assertThat(c.ligneFacture(f.id()).get(0)).isEqualTo("ANNULEE");

        // la facture émise après l'avoir est proposée ; ni l'annulée ni l'avoir ne le sont
        JsonNode nouvelle = FacturationApi.genererPecOk(c.kine, f.pecId());
        JsonNode items = DeclarationApi.aDeclarer(c.kine).json().path("items");
        List<String> ids = new ArrayList<>();
        items.forEach(i -> ids.add(i.path("factureId").asText()));
        assertThat(ids).containsExactly(nouvelle.path("id").asText());
    }

    @Test
    @DisplayName("L1.4 refus 409 par l'appel direct : facture d'essai, avoir, facture annulée, facture déjà dans un brouillon, bureau différent, changement de bureau d'un brouillon non vide ; tout ou rien ; identifiant inconnu 404")
    void refus_d_ajout_essai_avoir_deja_declaree_et_bureau_different() {
        CabinetReel c = CabinetReel.neufEnEssai("Cabinet Declaration Fictif E");
        Facture essai = c.facture("13");
        c.leverModeEssai();
        Facture f = c.facture("13");
        Facture g = c.facture("13");
        Facture autreBureau = c.facture("99");
        // un avoir : f est annulée par un avoir, l'avoir et l'annulée sont tous deux indéclarables
        JsonNode avoir = FacturationApi.avoirPecOk(c.kine, f.id(), "ERREUR_MONTANT");
        String avoirId = avoir.path("id").asText();
        String declId = DeclarationApi.creerOk(c.kine, "13").path("id").asText();
        String autreDecl = DeclarationApi.creerOk(c.kine, "13").path("id").asText();

        ApiClient.Reponse r = DeclarationApi.ajouter(c.kine, declId, List.of(essai.id()));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("FACTURE_ESSAI_NON_DECLARABLE");

        r = DeclarationApi.ajouter(c.kine, declId, List.of(avoirId));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("FACTURE_NON_DECLARABLE");
        assertThat(r.json().path("raison").asText()).isEqualTo("AVOIR");

        r = DeclarationApi.ajouter(c.kine, declId, List.of(f.id()));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("FACTURE_NON_DECLARABLE");
        assertThat(r.json().path("raison").asText()).isEqualTo("ANNULEE");

        r = DeclarationApi.ajouter(c.kine, declId, List.of(autreBureau.id()));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("BUREAU_DIFFERENT");
        assertThat(r.json().path("bureauDeclaration").asText()).isEqualTo("13");
        assertThat(r.json().path("bureauFacture").asText()).isEqualTo("99");

        // tout ou rien : une bonne facture avec une mauvaise n'ajoute rien
        r = DeclarationApi.ajouter(c.kine, declId, List.of(g.id(), autreBureau.id()));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(DeclarationApi.lire(c.kine, declId).json().path("lignes")).as("rien d'ajouté").isEmpty();
        assertThat(c.liens(declId)).isZero();

        // déjà dans un brouillon : lien vers la déclaration
        DeclarationApi.ajouterOk(c.kine, declId, g.id());
        r = DeclarationApi.ajouter(c.kine, autreDecl, List.of(g.id()));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("FACTURE_DEJA_DECLAREE");
        assertThat(r.json().path("raison").asText()).isEqualTo("BROUILLON");
        assertThat(r.json().path("declarationId").asText()).isEqualTo(declId);

        // bureau d'un brouillon non vide : changement refusé
        r = DeclarationApi.bureau(c.kine, declId, "99");
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("DECLARATION_NON_VIDE");

        // identifiant inconnu : 404 ; liste vide : 400
        r = DeclarationApi.ajouter(c.kine, declId, List.of(UUID.randomUUID().toString()));
        assertThat(r.statut()).isEqualTo(404);
        r = DeclarationApi.ajouter(c.kine, declId, List.of());
        assertThat(r.statut()).isEqualTo(400);
        assertThat(c.liensActifs(declId)).as("un seul lien actif, celui de g").isEqualTo(1);
        assertThat(c.liensActifs(autreDecl)).isZero();

        // à l'écran, la boîte d'ajout ne propose ni l'essai, ni l'avoir, ni l'annulée, ni la facture d'un autre bureau, ni celle d'un autre brouillon
        connecterKine(c);
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(autreDecl);
        AjouterFacturesDialogPage ajout = detail.ajouter();
        assertThat(ajout.propositions()).as("g est dans un autre brouillon, f annulée, essai et avoir exclus, 99 d'un autre bureau").isEmpty();
        assertThat(ajout.videAffiche()).isTrue();
        assertThat(ajout.autreBureauAffiche()).isTrue();
    }

    @Test
    @DisplayName("L1.1 changement de bureau d'un brouillon VIDE par l'écran (avertissement si hors liste) ; non offert dès qu'une facture y est")
    void changement_de_bureau_d_un_brouillon_vide() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif F");
        Facture a = c.facture("13");
        String declId = DeclarationApi.creerOk(c.kine, "13").path("id").asText();
        connecterKine(c);

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.avertissementBureauAffiche()).isFalse();
        BureauDeclarationDialogPage dialogue = detail.changerBureau();
        assertThat(dialogue.titre()).isEqualTo("Changer le bureau");
        dialogue.saisirLibre("99").confirmer();
        dialogue.attendreFerme();
        attente().until(d -> detail.bureau().contains("99"));
        assertThat(detail.avertissementBureauAffiche()).as("99 n'est pas dans la liste : avertissement non bloquant").isTrue();
        assertThat(DeclarationApi.lire(c.kine, declId).json().path("bureauCnam").asText()).isEqualTo("99");

        // retour au bureau 13 par la liste, puis ajout d'une facture : le bouton de changement disparaît
        detail.changerBureau().choisirDeLaListe("13", "13").confirmer();
        attente().until(d -> !detail.avertissementBureauAffiche());
        assertThat(detail.bureau()).contains("13");
        detail.ajouter().cocher(a.id()).confirmer();
        detail.attendreNombre(1);
        assertThat(detail.changerBureauPresent()).isFalse();
    }

    @Test
    @DisplayName("L1.12 seuil d'alerte dans Paramètres (30 par défaut) : à 60 jours, la facture vieille de 45 jours n'est plus en alerte ; valeur hors bornes refusée par l'écran et par l'API")
    void seuil_d_alerte_dans_parametres() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif G");
        Facture z = c.facture("99");
        c.vieillir(z.id(), 45);
        connecterKine(c);
        assertThat(new ADeclarerPage(driver).ouvrir().enAlerte(z.id())).as("45 jours > 30").isTrue();

        SeuilDeclarationPage parametres = new SeuilDeclarationPage(driver).ouvrir();
        assertThat(parametres.seuil()).isEqualTo("30");
        parametres.saisirSeuil(60).enregistrer().attendreEnregistre();
        assertThat(FacturationApi.parametres(c.kine).path("seuilAlerteDeclarationJours").asInt()).isEqualTo(60);
        ADeclarerPage page = new ADeclarerPage(driver).ouvrir();
        assertThat(page.enAlerte(z.id())).as("45 jours <= 60").isFalse();
        assertThat(page.resume()).contains("60 jours");
        assertThat(DeclarationApi.resume(c.kine).json().path("nbEnAlerte").asInt()).isZero();

        // erreurs : 0 refusé à l'écran (rien enregistré), 400 par l'API pour 0 et 366
        SeuilDeclarationPage retour = new SeuilDeclarationPage(driver).ouvrir();
        retour.saisirSeuil(0).enregistrer().attendreErreurChamp();
        assertThat(retour.messageEnregistreAffiche()).isFalse();
        assertThat(FacturationApi.parametres(c.kine).path("seuilAlerteDeclarationJours").asInt()).isEqualTo(60);
        assertThat(FacturationApi.patcher(c.kine, Map.of("seuilAlerteDeclarationJours", 0)).statut()).isEqualTo(400);
        assertThat(FacturationApi.patcher(c.kine, Map.of("seuilAlerteDeclarationJours", 366)).statut()).isEqualTo(400);
        assertThat(FacturationApi.parametres(c.kine).path("seuilAlerteDeclarationJours").asInt()).isEqualTo(60);
    }

    @Test
    @DisplayName("L1.14 secrétaire : pas d'entrée de menu, /declarations et /declarations/a-declarer renvoient « accès réservé », tous les appels de l'API répondent 403 ; sans session 401 ; rien n'est créé")
    void secretaire_sans_acces_a_la_declaration() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif H");
        Facture f = c.facture("13");
        String declId = DeclarationApi.creerOk(c.kine, "13").path("id").asText();
        Fixtures.Secretaire s = c.secretaire();

        ShellPage shell = connecter(s.email(), s.mdp());
        shell.attendreCharge();
        assertThat(shell.menuDeclarationsPresent()).as("la secrétaire n'a pas l'entrée « Déclarations »").isFalse();
        assertThat(shell.pastilleDeclarationsPresente()).isFalse();
        for (String chemin : List.of("/declarations", "/declarations/a-declarer", "/declarations/" + declId)) {
            driver.get(Config.FRONT + chemin);
            AccesRefusePage refus = new AccesRefusePage(driver).attendreAffichee();
            assertThat(refus.affichee()).as(chemin).isTrue();
            assertThat(refus.lienAgendaPresent()).isTrue();
        }

        ApiClient api = new ApiClient().connecte(s.email(), s.mdp());
        assertThat(DeclarationApi.liste(api).statut()).isEqualTo(403);
        assertThat(DeclarationApi.aDeclarer(api).statut()).isEqualTo(403);
        assertThat(DeclarationApi.resume(api).statut()).isEqualTo(403);
        assertThat(DeclarationApi.lire(api, declId).statut()).isEqualTo(403);
        assertThat(DeclarationApi.propositions(api, declId).statut()).isEqualTo(403);
        assertThat(DeclarationApi.creer(api, "13").statut()).isEqualTo(403);
        assertThat(DeclarationApi.bureau(api, declId, "99").statut()).isEqualTo(403);
        assertThat(DeclarationApi.ajouter(api, declId, List.of(f.id())).statut()).isEqualTo(403);
        assertThat(DeclarationApi.retirer(api, declId, f.id()).statut()).isEqualTo(403);
        assertThat(c.compterDeclarations()).as("aucune déclaration créée par la secrétaire").isEqualTo(1);
        assertThat(c.liens(declId)).isZero();

        // sans session : 401
        ApiClient anonyme = new ApiClient().demarrer();
        assertThat(DeclarationApi.liste(anonyme).statut()).isEqualTo(401);
        assertThat(DeclarationApi.aDeclarer(anonyme).statut()).isEqualTo(401);
        assertThat(DeclarationApi.creer(anonyme, "13").statut()).isIn(401, 403);

        // le kiné du même cabinet y accède (témoin : le 403 vient bien du rôle)
        assertThat(DeclarationApi.liste(c.kine).statut()).isEqualTo(200);
        assertThat(DeclarationApi.resume(c.kine).statut()).isEqualTo(200);
    }

    @Test
    @DisplayName("L1.13 séparation des cabinets : une déclaration et une facture du cabinet A sont introuvables (404 identique à un identifiant inconnu) pour le cabinet B, et inversement ; rien n'est écrit")
    void isolation_de_deux_cabinets() {
        CabinetReel a = CabinetReel.neufReel("Cabinet Declaration Fictif Iso A");
        CabinetReel b = CabinetReel.neufReel("Cabinet Declaration Fictif Iso B");
        Facture fa = a.facture("13");
        Facture fb = b.facture("13");
        String da = DeclarationApi.creerOk(a.kine, "13").path("id").asText();
        String db = DeclarationApi.creerOk(b.kine, "13").path("id").asText();
        DeclarationApi.ajouterOk(a.kine, da, fa.id());
        String inconnu = UUID.randomUUID().toString();

        // B contre A : même réponse qu'un identifiant inconnu
        ApiClient.Reponse temoin = DeclarationApi.lire(b.kine, inconnu);
        assertThat(temoin.statut()).isEqualTo(404);
        ApiClient.Reponse lecture = DeclarationApi.lire(b.kine, da);
        assertThat(lecture.statut()).isEqualTo(404);
        assertThat(lecture.code()).isEqualTo(temoin.code());
        assertThat(lecture.json().path("title").asText()).isEqualTo(temoin.json().path("title").asText());
        // « instance » reprend l'URL demandée par B lui-même : ce n'est pas une fuite ; tous les autres champs sont ceux de l'identifiant inconnu
        assertThat(lecture.json().path("type").asText()).isEqualTo(temoin.json().path("type").asText());
        assertThat(lecture.json().path("status").asInt()).isEqualTo(temoin.json().path("status").asInt());
        List<String> champsLecture = new ArrayList<>();
        lecture.json().fieldNames().forEachRemaining(champsLecture::add);
        List<String> champsTemoin = new ArrayList<>();
        temoin.json().fieldNames().forEachRemaining(champsTemoin::add);
        assertThat(champsLecture).as("même forme de réponse qu'un identifiant inconnu").containsExactlyInAnyOrderElementsOf(champsTemoin);
        assertThat(lecture.corps()).as("aucune trace de la facture de A").doesNotContain(fa.id());
        assertThat(DeclarationApi.propositions(b.kine, da).statut()).isEqualTo(404);
        assertThat(DeclarationApi.bureau(b.kine, da, "99").statut()).isEqualTo(404);
        assertThat(DeclarationApi.ajouter(b.kine, da, List.of(fb.id())).statut()).as("B ajoute sa facture à la déclaration de A").isEqualTo(404);
        assertThat(DeclarationApi.ajouter(b.kine, db, List.of(fa.id())).statut()).as("B ajoute la facture de A à sa déclaration").isEqualTo(404);
        assertThat(DeclarationApi.retirer(b.kine, da, fa.id()).statut()).isEqualTo(404);
        assertThat(DeclarationApi.retirer(b.kine, db, fa.id()).statut()).isEqualTo(404);

        // A contre B : de même
        assertThat(DeclarationApi.lire(a.kine, db).statut()).isEqualTo(404);
        assertThat(DeclarationApi.ajouter(a.kine, db, List.of(fa.id())).statut()).isEqualTo(404);
        assertThat(DeclarationApi.ajouter(a.kine, da, List.of(fb.id())).statut()).as("A ajoute la facture de B").isEqualTo(404);
        assertThat(DeclarationApi.retirer(a.kine, da, fb.id()).statut()).isEqualTo(404);
        assertThat(DeclarationApi.bureau(a.kine, db, "99").statut()).isEqualTo(404);

        // rien n'a été écrit
        assertThat(a.liensActifs(da)).isEqualTo(1);
        assertThat(b.liens(db)).isZero();
        assertThat(DeclarationApi.lire(b.kine, db).json().path("lignes")).isEmpty();

        // listes indépendantes
        assertThat(DeclarationApi.liste(a.kine).corps()).contains(da).doesNotContain(db);
        assertThat(DeclarationApi.liste(b.kine).corps()).contains(db).doesNotContain(da);
        assertThat(DeclarationApi.aDeclarer(b.kine).corps()).contains(fb.id()).doesNotContain(fa.id());
        assertThat(DeclarationApi.aDeclarer(a.kine).corps()).doesNotContain(fb.id());

        // à l'écran : le kiné de B ne voit pas la déclaration de A
        connecterKine(b);
        DeclarationDetailPage page = new DeclarationDetailPage(driver);
        driver.get(Config.FRONT + "/declarations/" + da);
        page.attendreIntrouvable();
        assertThat(page.titrePresent()).as("jamais le détail de la déclaration de A").isFalse();
        assertThat(driver.findElement(org.openqa.selenium.By.tagName("body")).getText()).doesNotContain(fa.patientNom());
        DeclarationsListePage liste = new DeclarationsListePage(driver).ouvrir();
        assertThat(liste.declarations()).containsExactly(db);
        ADeclarerPage aDeclarer = new ADeclarerPage(driver).ouvrir();
        assertThat(aDeclarer.toutesLesFactures()).containsExactly(fb.id());
    }
}
