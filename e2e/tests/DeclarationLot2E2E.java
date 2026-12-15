package tests;

import static org.assertj.core.api.Assertions.assertThat;
import static support.Affichage.dt;
import static support.Affichage.jour;
import static support.Affichage.norm;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriverException;
import pages.AccesRefusePage;
import pages.AvoirDialogPage;
import pages.ConnexionPage;
import pages.DeclarationDetailPage;
import pages.DeclarationDocumentsPage;
import pages.DeclarationsListePage;
import pages.FacturePecPage;
import pages.GesteDeclarationDialogPage;
import pages.MemoirePage;
import pages.PecDetailPage;
import support.ApiClient;
import support.CabinetReel;
import support.CabinetReel.Facture;
import support.Config;
import support.Db;
import support.DeclarationApi;
import support.E2EBase;
import support.Fixtures;

/**
 * S7a lot 2 (plan 11.4, E2) : Confirmer (code DEC), Déposer (PEC « Déposée à la CNAM »), Terminer (aucun effet sur les PEC), les trois impressions en lot,
 * « Générer fichier » désactivé sans requête ; erreurs (déclaration vide, incomplète avec liste, transitions interdites, jour hors plage, secrétaire) et
 * séparation des cabinets. Chaque test crée son cabinet FICTIF NEUF en facturation RÉELLE (ligne {@code validation_facturation} posée en SQL propriétaire,
 * voir {@link CabinetReel}) ; les trois tests en lecture seule (impressions, fichier, secrétaire) partagent un cabinet préparé UNE fois.
 * Le mobile (390 x 844) est dans {@link DeclarationLot2MobileE2E}.
 */
class DeclarationLot2E2E extends E2EBase {

    /** Un cabinet réel, trois factures du bureau 99 (trois PEC) et une déclaration CONFIRMEE : jamais modifiée par les tests qui s'en servent. */
    private static final class Partage {
        static CabinetReel c;
        static List<Facture> factures;
        static String declId;
        static String code;

        static synchronized void preparer() {
            if (c != null) return;
            CabinetReel cabinet = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Partage");
            List<Facture> fs = new ArrayList<>();
            for (int i = 0; i < 3; i++) fs.add(cabinet.facture("99"));
            String id = DeclarationApi.creerOk(cabinet.kine, "99").path("id").asText();
            DeclarationApi.ajouterOk(cabinet.kine, id, fs.get(0).id(), fs.get(1).id(), fs.get(2).id());
            code = DeclarationApi.confirmerOk(cabinet.kine, id).path("codeAffiche").asText();
            factures = fs;
            declId = id;
            c = cabinet;
        }
    }

    private record Route(String nom, BiFunction<ApiClient, String, ApiClient.Reponse> appel) {}

    /** Les six routes du lot 2, appelées avec l'identifiant d'une déclaration. */
    private static final List<Route> ROUTES = List.of(
            new Route("confirmation", DeclarationApi::confirmer),
            new Route("depot", (a, id) -> DeclarationApi.deposer(a, id, null)),
            new Route("cloture", DeclarationApi::cloturer),
            new Route("factures-imprimables", DeclarationApi::facturesImprimables),
            new Route("memoires-seances", DeclarationApi::memoires),
            new Route("fichier", DeclarationApi::fichier));

    private void connecterKine(CabinetReel c) {
        new ConnexionPage(driver).ouvrir().seConnecter(c.email, c.mdp).attendreCharge();
    }

    private static String codeAttendu(CabinetReel c, int n) {
        LocalDate j = c.aujourdhui();
        return String.format("DEC/%02d/%d/%03d", j.getMonthValue(), j.getYear(), n);
    }

    private static String brouillon(CabinetReel c, String bureau, Facture... fs) {
        String id = DeclarationApi.creerOk(c.kine, bureau).path("id").asText();
        if (fs.length > 0) DeclarationApi.ajouterOk(c.kine, id, java.util.Arrays.stream(fs).map(Facture::id).toArray(String[]::new));
        return id;
    }

    private static void interdit(String texte, String... mots) {
        for (String mot : mots) assertThat(texte.toLowerCase()).as("le mot « " + mot + " » ne doit pas apparaître").doesNotContain(mot.toLowerCase());
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("L2.1 Confirmer : un seul bouton principal, dialogue irréversible (abandon sans effet), code DEC/MM/AAAA/001 attribué, résumé inchangé ; ajout, retrait, bureau et avoir refusés ensuite")
    void l2_1_confirmer_attribue_le_code_dec_et_fige_la_declaration() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Confirmer");
        Facture a = c.facture("99");
        Facture b = c.facture("99");
        Facture autre = c.facture("99");
        String declId = brouillon(c, "99", a, b);
        List<String> avantA = c.ligneFacture(a.id());
        connecterKine(c);

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.codesEtapes()).containsExactly("BROUILLON", "CONFIRMEE", "DEPOSEE", "TERMINEE");
        assertThat(detail.etatEtape("BROUILLON")).isEqualTo("en_cours");
        assertThat(detail.etatEtape("CONFIRMEE")).isEqualTo("a_venir");
        assertThat(detail.titre()).startsWith("Brouillon du ");
        assertThat(detail.boutonsPrincipaux()).as("UN seul bouton principal").isEqualTo(1);
        assertThat(detail.confirmerPresent()).as("brouillon rempli : « Confirmer » est le principal (D-187)").isTrue();
        assertThat(detail.boutonConfirmer().getText()).isEqualTo("Confirmer la déclaration");
        assertThat(detail.ajouterPresent()).as("« Ajouter des factures » devient secondaire mais reste là (bureau)").isTrue();
        assertThat(detail.deposerPresent()).isFalse();
        assertThat(norm(detail.ttc())).isEqualTo(dt(230_000));

        // le dialogue dit ce qui change et ce qui ne se défait plus ; abandonner n'écrit rien
        GesteDeclarationDialogPage dialogue = detail.ouvrirConfirmer();
        assertThat(dialogue.titre()).isEqualTo("Confirmer la déclaration ?");
        assertThat(norm(dialogue.explication())).contains(norm("bureau 99")).contains(norm("2 factures")).contains(dt(230_000)).contains("codeDEC");
        assertThat(dialogue.irreversible()).contains("ne peut pas être annulée").contains("ne peut plus ajouter ni retirer");
        assertThat(dialogue.libelleConfirmer()).as("libellé d'action, jamais « OK »").isEqualTo("Confirmer la déclaration").isNotEqualToIgnoringCase("OK");
        assertThat(dialogue.dateAffichee()).as("pas de jour de dépôt à la confirmation").isFalse();
        dialogue.annuler();
        dialogue.attendreFerme();
        assertThat(DeclarationApi.statut(c.kine, declId)).as("abandon : rien n'est écrit").isEqualTo("BROUILLON");
        assertThat(DeclarationApi.lire(c.kine, declId).json().path("code").isNull()).isTrue();
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isZero();

        // confirmation : le code DEC apparaît (première déclaration de l'année du cabinet : 001)
        detail.ouvrirConfirmer().confirmer();
        detail.attendreStatut("Confirmée (prête à déposer)");
        String code = codeAttendu(c, 1);
        assertThat(detail.titre()).isEqualTo(code);
        attente().until(d -> detail.codeMessagePresent());
        assertThat(detail.codeMessage()).isEqualTo(code);
        assertThat(detail.message()).startsWith("Déclaration confirmée. Son code est");
        assertThat(detail.etatEtape("BROUILLON")).isEqualTo("fait");
        assertThat(detail.etatEtape("CONFIRMEE")).isEqualTo("en_cours");
        assertThat(detail.texteEtape("CONFIRMEE")).contains("Prête, pas encore déposée");
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(detail.deposerPresent()).as("le principal est maintenant « Déposer »").isTrue();
        assertThat(detail.confirmerPresent()).isFalse();

        // le serveur : statut, code, date de confirmation, résumé strictement inchangé
        JsonNode s = DeclarationApi.lire(c.kine, declId).json();
        assertThat(s.path("statut").asText()).isEqualTo("CONFIRMEE");
        assertThat(s.path("codeAffiche").asText()).isEqualTo(code);
        assertThat(s.path("confirmeeLe").isNull()).isFalse();
        assertThat(s.path("resume").path("totalTtcMillimes").asLong()).isEqualTo(230_000);
        assertThat(s.path("resume").path("totalHtMillimes").asLong()).isEqualTo(214_954);
        assertThat(s.path("resume").path("totalTvaMillimes").asLong()).isEqualTo(15_046);
        assertThat(norm(detail.ttc())).isEqualTo(dt(230_000));
        assertThat(norm(detail.ht())).isEqualTo(dt(214_954));
        assertThat(norm(detail.tva())).isEqualTo(dt(15_046));
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isEqualTo(1);

        // figée : l'écran n'offre plus ni ajout, ni retrait, ni changement de bureau ; l'API refuse (DECLARATION_FIGEE) et n'écrit rien
        assertThat(detail.figeeAffichee()).isTrue();
        assertThat(detail.ajouterPresent()).isFalse();
        assertThat(detail.retirerPresent(a.id())).isFalse();
        assertThat(detail.changerBureauPresent()).isFalse();
        ApiClient.Reponse r = DeclarationApi.ajouter(c.kine, declId, List.of(autre.id()));
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("DECLARATION_FIGEE");
        r = DeclarationApi.retirer(c.kine, declId, a.id());
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("DECLARATION_FIGEE");
        r = DeclarationApi.bureau(c.kine, declId, "13");
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("DECLARATION_FIGEE");
        assertThat(c.liensActifs(declId)).isEqualTo(2);
        assertThat(c.liens(declId)).as("aucun lien n'a été créé ni retiré").isEqualTo(2);
        assertThat(c.ligneFacture(a.id())).as("la facture est inchangée").isEqualTo(avantA);
        assertThat(DeclarationApi.aDeclarer(c.kine).json().path("items")).as("la facture ajoutée par erreur n'est pas dans la déclaration").hasSize(1);

        // l'avoir d'une facture de la déclaration reste refusé, cette fois SANS issue (variante FIGEE)
        FacturePecPage facture = new FacturePecPage(driver).ouvrir(a.id());
        AvoirDialogPage avoir = facture.annulerParAvoir();
        avoir.choisirMotif("ERREUR_MONTANT").confirmer();
        avoir.attendreErreur();
        assertThat(avoir.codeErreur()).isEqualTo("FACTURE_DECLAREE");
        assertThat(avoir.raisonErreur()).isEqualTo("FIGEE");
        assertThat(avoir.texteErreur()).contains("déclaration confirmée ou déposée").contains("Aucune correction");
        assertThat(avoir.lienDeblocagePresent()).as("sans issue : aucun lien pour retirer la facture").isFalse();
        assertThat(c.documentsDeLaPec(a.pecId())).as("aucun avoir créé").isEqualTo(1);
    }

    @Test
    @DisplayName("L2.2 Déposer : dialogue « définitif » avec le jour du dépôt (jour choisi dans la fenêtre), statut Déposée le jj/mm/aaaa, PEC « Déposée à la CNAM » sur sa fiche, factures et accord inchangés")
    void l2_2_deposer_avec_une_date_passe_les_pec_a_deposee_a_la_cnam() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Deposer");
        Facture f = c.facture("99");
        String declId = brouillon(c, "99", f);
        DeclarationApi.confirmerOk(c.kine, declId);
        c.reculerConfirmation(declId, 3); // la fenêtre du jour de dépôt s'ouvre : de la confirmation (il y a 3 jours) à aujourd'hui
        LocalDate aujourdhui = c.aujourdhui();
        LocalDate choisi = aujourdhui.minusDays(2);
        List<String> factureAvant = c.ligneFacture(f.id());
        String accordAvant = pec(c, f.pecId()).path("statutAccord").asText();
        connecterKine(c);

        // avant : la PEC est confirmée par le cabinet, son étape « Déclaration » dit que la déclaration est prête
        PecDetailPage pec = new PecDetailPage(driver).ouvrir(f.pecId());
        assertThat(pec.cycle()).isEqualTo("Confirmée (validée par le cabinet)");
        assertThat(pec.etapeDeclarationPresente()).isTrue();
        assertThat(pec.etatEtapeDeclaration()).isEqualTo("en_cours");
        assertThat(pec.texteEtapeDeclaration()).contains("Déclaration prête, pas encore déposée");

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.statut()).isEqualTo("Confirmée (prête à déposer)");
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(detail.boutonDeposer().getText()).isEqualTo("Déposer la déclaration");
        GesteDeclarationDialogPage dialogue = detail.ouvrirDeposer();
        assertThat(dialogue.titre()).isEqualTo("Déposer la déclaration ?");
        assertThat(dialogue.explication()).contains("Déposée à la CNAM");
        assertThat(dialogue.irreversible()).contains("Le dépôt est définitif").contains("Aucune correction");
        assertThat(dialogue.libelleConfirmer()).isEqualTo("Déposer définitivement");
        assertThat(dialogue.dateAffichee()).isTrue();
        assertThat(dialogue.date()).as("par défaut : le jour du cabinet").isEqualTo(aujourdhui.toString());
        assertThat(dialogue.dateMin()).as("borne basse : le jour de la confirmation").isEqualTo(aujourdhui.minusDays(3).toString());
        assertThat(dialogue.dateMax()).as("borne haute : aujourd'hui").isEqualTo(aujourdhui.toString());
        assertThat(dialogue.aideDate()).contains(jour(aujourdhui.minusDays(3))).contains(jour(aujourdhui));

        dialogue.poserDate(choisi.toString()).confirmer();
        dialogue.attendreFerme();
        detail.attendreStatut("Déposée");
        assertThat(detail.etatEtape("DEPOSEE")).isEqualTo("fait");
        assertThat(detail.texteEtape("DEPOSEE")).contains("Déposée le " + jour(choisi));
        assertThat(detail.etatEtape("TERMINEE")).isEqualTo("en_cours");
        attente().until(d -> detail.messageAffiche());
        assertThat(detail.message()).isEqualTo("Déclaration déposée le " + jour(choisi) + ".");
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(detail.terminerPresent()).as("le principal est maintenant « Terminer »").isTrue();
        assertThat(detail.deposerPresent()).isFalse();
        interdit(detail.texteDeLaPage(), "acceptée", "reçue par la cnam", "remboursée");

        // serveur : date enregistrée, PEC déposée, factures et accord inchangés
        JsonNode s = DeclarationApi.lire(c.kine, declId).json();
        assertThat(s.path("statut").asText()).isEqualTo("DEPOSEE");
        assertThat(s.path("dateDepot").asText()).isEqualTo(choisi.toString());
        assertThat(c.cycleDeLaPec(f.pecId())).isEqualTo("DEPOSEE");
        assertThat(pec(c, f.pecId()).path("statutAccord").asText()).isEqualTo(accordAvant);
        assertThat(c.ligneFacture(f.id())).isEqualTo(factureAvant);
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).as("confirmation et dépôt").isEqualTo(2);

        // la fiche PEC dit « Déposée à la CNAM » et l'étape « Déclaration » « Déposée le jj/mm/aaaa »
        PecDetailPage apres = new PecDetailPage(driver).ouvrir(f.pecId());
        apres.attendreCycle("Déposée à la CNAM");
        assertThat(apres.etapeDeclarationPresente()).isTrue();
        assertThat(apres.etatEtapeDeclaration()).isEqualTo("fait");
        assertThat(apres.texteEtapeDeclaration()).contains("Déposée le " + jour(choisi));
        interdit(apres.texteDeLaPage(), "acceptée par la cnam", "reçue par la cnam");
        assertThat(apres.texteDeLaPage()).doesNotContain("Remboursée");
    }

    @Test
    @DisplayName("L2.3 Terminer : clôture manuelle, « Terminée (clôturée par vous) », plus aucun bouton, PEC toujours « Déposée à la CNAM » (jamais remboursée), plus aucune transition")
    void l2_3_terminer_ne_change_pas_les_pec() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Terminer");
        Facture f = c.facture("99");
        String declId = brouillon(c, "99", f);
        DeclarationApi.confirmerOk(c.kine, declId);
        DeclarationApi.deposerOk(c.kine, declId, null);
        List<String> factureAvant = c.ligneFacture(f.id());
        LocalDate aujourdhui = c.aujourdhui();
        connecterKine(c);

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.statut()).isEqualTo("Déposée");
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(detail.boutonTerminer().getText()).isEqualTo("Terminer la déclaration");
        GesteDeclarationDialogPage dialogue = detail.ouvrirTerminer();
        assertThat(dialogue.titre()).isEqualTo("Terminer la déclaration ?");
        assertThat(dialogue.explication()).contains("déposée le " + jour(aujourdhui)).contains("clôture manuelle");
        assertThat(dialogue.irreversible()).contains("ne peut pas être annulée").contains("ne change rien à vos prises en charge ni à vos factures");
        assertThat(dialogue.libelleConfirmer()).isEqualTo("Terminer la déclaration");
        dialogue.confirmer();
        dialogue.attendreFerme();
        detail.attendreStatut("Terminée (clôturée par vous)");
        assertThat(detail.etatEtape("TERMINEE")).isEqualTo("fait");
        assertThat(detail.texteEtape("TERMINEE")).contains("Terminée (clôturée par vous)");
        for (String code : List.of("BROUILLON", "CONFIRMEE", "DEPOSEE")) assertThat(detail.etatEtape(code)).isEqualTo("fait");
        attente().until(d -> detail.messageAffiche());
        assertThat(detail.message()).isEqualTo("Déclaration terminée (clôturée par vous).");
        assertThat(detail.boutonsPrincipaux()).as("terminée : plus aucun bouton principal").isZero();
        assertThat(detail.confirmerPresent() || detail.deposerPresent() || detail.terminerPresent()).isFalse();
        assertThat(detail.figeeAffichee()).isTrue();
        interdit(detail.texteDeLaPage(), "remboursée", "remboursé", "acceptée", "reçue par la cnam");

        // ni les PEC ni les factures n'ont bougé : DEPOSEE, jamais REMBOURSEE
        assertThat(DeclarationApi.statut(c.kine, declId)).isEqualTo("TERMINEE");
        assertThat(c.cycleDeLaPec(f.pecId())).isEqualTo("DEPOSEE");
        assertThat(c.ligneFacture(f.id())).isEqualTo(factureAvant);
        PecDetailPage pec = new PecDetailPage(driver).ouvrir(f.pecId());
        pec.attendreCycle("Déposée à la CNAM");
        assertThat(pec.texteDeLaPage()).doesNotContain("Remboursée");
        assertThat(pec.etatEtapeDeclaration()).isEqualTo("fait");

        // plus aucune transition : les trois gestes sont refusés, rien n'est écrit
        long audits = Db.compterAuditAction(c.id, "TRANSITION_DECLARATION");
        assertThat(audits).as("confirmation, dépôt, clôture").isEqualTo(3);
        for (ApiClient.Reponse r : List.of(DeclarationApi.confirmer(c.kine, declId), DeclarationApi.deposer(c.kine, declId, null), DeclarationApi.cloturer(c.kine, declId))) {
            assertThat(r.statut()).isEqualTo(409);
            assertThat(r.code()).isEqualTo("TRANSITION_INTERDITE");
        }
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isEqualTo(audits);
        assertThat(DeclarationApi.statut(c.kine, declId)).isEqualTo("TERMINEE");
    }

    @Test
    @DisplayName("L2.4 Transitions interdites : saut, répétition, retour refusés (409 TRANSITION_INTERDITE, rien d'écrit ni d'audité) ; page périmée : le refus s'affiche dans le dialogue, la PEC n'est posée qu'une fois")
    void l2_4_transitions_interdites() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Transitions");
        Facture f = c.facture("99");
        String declId = brouillon(c, "99", f);

        // BROUILLON : ni dépôt ni clôture
        assertInterdit(c, declId, "BROUILLON", DeclarationApi.deposer(c.kine, declId, null), DeclarationApi.cloturer(c.kine, declId));
        assertThat(c.cycleDeLaPec(f.pecId())).as("la PEC n'est pas déposée par un refus").isEqualTo("CONFIRMEE");
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isZero();

        // CONFIRMEE : ni nouvelle confirmation ni clôture (saut)
        DeclarationApi.confirmerOk(c.kine, declId);
        assertInterdit(c, declId, "CONFIRMEE", DeclarationApi.confirmer(c.kine, declId), DeclarationApi.cloturer(c.kine, declId));
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isEqualTo(1);

        // page périmée : le navigateur voit CONFIRMEE (« Déposer »), un autre poste dépose entre-temps
        connecterKine(c);
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.deposerPresent()).isTrue();
        GesteDeclarationDialogPage dialogue = detail.ouvrirDeposer();
        DeclarationApi.deposerOk(c.kine, declId, null);
        dialogue.confirmer();
        dialogue.attendreErreur();
        assertThat(dialogue.codeErreur()).isEqualTo("TRANSITION_INTERDITE");
        assertThat(dialogue.texteErreur()).contains("L'état de la déclaration a changé");
        assertThat(dialogue.ouvert()).as("le refus reste dans le dialogue, au plus près du bouton").isTrue();
        assertThat(DeclarationApi.statut(c.kine, declId)).isEqualTo("DEPOSEE");
        assertThat(c.cycleDeLaPec(f.pecId())).isEqualTo("DEPOSEE");
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).as("le second dépôt n'a rien audité").isEqualTo(2);
        dialogue.annuler();
        dialogue.attendreFerme();

        // DEPOSEE : ni confirmation ni nouveau dépôt (répétition, retour)
        assertInterdit(c, declId, "DEPOSEE", DeclarationApi.confirmer(c.kine, declId), DeclarationApi.deposer(c.kine, declId, null));

        // TERMINEE : plus rien
        DeclarationApi.cloturerOk(c.kine, declId);
        assertInterdit(c, declId, "TERMINEE", DeclarationApi.confirmer(c.kine, declId), DeclarationApi.deposer(c.kine, declId, null), DeclarationApi.cloturer(c.kine, declId));
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).as("exactement les trois transitions réussies").isEqualTo(3);
    }

    private static void assertInterdit(CabinetReel c, String declId, String statutAttendu, ApiClient.Reponse... refus) {
        for (ApiClient.Reponse r : refus) {
            assertThat(r.statut()).as("transition depuis " + statutAttendu).isEqualTo(409);
            assertThat(r.code()).isEqualTo("TRANSITION_INTERDITE");
        }
        assertThat(DeclarationApi.statut(c.kine, declId)).as("rien n'a changé").isEqualTo(statutAttendu);
    }

    @Test
    @DisplayName("L2.1 erreurs : déclaration vide (pas de bouton « Confirmer », 409 DECLARATION_VIDE) ; facture devenue non déclarable : 409 DECLARATION_INCOMPLETE avec la liste, aucun numéro consommé")
    void l2_1_confirmation_refusee_vide_ou_incomplete_sans_consommer_de_numero() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Incomplete");
        Facture a = c.facture("99");
        Facture b = c.facture("99");
        String vide = brouillon(c, "99");
        String pleine = brouillon(c, "99", a, b);
        c.annulerParSql(b.id()); // la facture b n'est plus déclarable (état changé hors du chemin normal)
        connecterKine(c);

        // vide : l'écran ne propose que « Ajouter » ; l'API refuse
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(vide);
        assertThat(detail.confirmerPresent()).isFalse();
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(detail.ajouterPresent()).isTrue();
        ApiClient.Reponse r = DeclarationApi.confirmer(c.kine, vide);
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("DECLARATION_VIDE");
        assertThat(DeclarationApi.statut(c.kine, vide)).isEqualTo("BROUILLON");

        // incomplète : le dialogue liste la facture b (et pas a), rien n'est écrit
        DeclarationDetailPage d2 = new DeclarationDetailPage(driver).ouvrir(pleine);
        GesteDeclarationDialogPage dialogue = d2.ouvrirConfirmer();
        dialogue.confirmer();
        dialogue.attendreErreur();
        assertThat(dialogue.codeErreur()).isEqualTo("DECLARATION_INCOMPLETE");
        assertThat(dialogue.texteErreur()).contains("Certaines factures ne peuvent plus être déclarées");
        attente().until(x -> !dialogue.facturesIncompletes().isEmpty());
        assertThat(dialogue.facturesIncompletes()).containsExactly(b.id());
        assertThat(norm(dialogue.texteIncomplete(b.id()))).contains(norm(b.numero()));
        JsonNode s = DeclarationApi.lire(c.kine, pleine).json();
        assertThat(s.path("statut").asText()).isEqualTo("BROUILLON");
        assertThat(s.path("code").isNull()).isTrue();
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isZero();
        dialogue.annuler();
        dialogue.attendreFerme();

        // on retire la facture fautive, on confirme : le code est 001, donc les deux refus n'ont consommé aucun numéro
        d2.retirer(b.id());
        d2.attendreNombre(1);
        d2.ouvrirConfirmer().confirmer();
        d2.attendreStatut("Confirmée (prête à déposer)");
        assertThat(d2.titre()).isEqualTo(codeAttendu(c, 1));
    }

    @Test
    @DisplayName("L2.6 à L2.8 Impressions : déclaration récapitulative (1 page), factures en lot (3 pages, une par facture, identiques aux factures seules), mémoires de séances (3 pages) ; bouton « Imprimer » appelle l'impression")
    void l2_6_a_l2_8_les_trois_impressions_une_page_par_element() {
        Partage.preparer();
        CabinetReel c = Partage.c;
        List<Facture> fs = Partage.factures;
        String declId = Partage.declId;
        JsonNode lignes = DeclarationApi.lire(c.kine, declId).json().path("lignes");
        List<String> ordreServeur = new ArrayList<>();
        lignes.forEach(l -> ordreServeur.add(l.path("factureId").asText()));
        assertThat(ordreServeur).as("lignes triées par numéro de facture : ordre de création").containsExactly(fs.get(0).id(), fs.get(1).id(), fs.get(2).id());
        connecterKine(c);

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.documentsAffiches()).isTrue();

        // 1) déclaration récapitulative
        DeclarationDocumentsPage recap = detail.ouvrirRecap();
        assertThat(recap.chemin()).isEqualTo("/declarations/" + declId + "/imprimer");
        assertThat(recap.recapAffiche()).isTrue();
        assertThat(recap.recapTitre()).isEqualTo("Déclaration récapitulative");
        assertThat(recap.recapCode()).isEqualTo(Partage.code);
        assertThat(recap.recapStatut()).startsWith("Confirmée");
        assertThat(recap.recapBureau()).isEqualTo("99");
        assertThat(recap.recapNb()).isEqualTo("3 factures");
        assertThat(norm(recap.recapTtc())).isEqualTo(dt(345_000));
        assertThat(norm(recap.recapHt())).isEqualTo(dt(322_431));
        assertThat(norm(recap.recapTva())).isEqualTo(dt(22_569));
        assertThat(recap.recapLignes()).as("une ligne par facture, dans l'ordre").containsExactlyElementsOf(ordreServeur);
        String texteRecap = recap.texteDeLaPage();
        interdit(texteRecap, "compatible", "accepté", "acceptée", "remboursé");
        for (Facture f : fs) assertThat(texteRecap).as("le n° d'affiliation n'est pas imprimé").doesNotContain(c.affiliationDeLaPec(f.pecId()));
        assertThat(recap.pagesImprimees()).as("la récapitulative tient sur une page").isEqualTo(1);
        recap.espionnerImpression();
        recap.boutonImprimerRecap().click();
        attente().until(d -> recap.impressionsDemandees() == 1);

        // 2) factures en lot : une par page, mêmes données que la facture seule
        recap.lienRetourRecap().click();
        detail.attendreCharge();
        DeclarationDocumentsPage lot = detail.ouvrirFactures();
        assertThat(lot.chemin()).isEqualTo("/declarations/" + declId + "/factures-imprimables");
        assertThat(lot.facturesDuLot()).as("trois factures dans l'ordre des numéros").containsExactlyElementsOf(ordreServeur);
        assertThat(lot.facturesResume()).isEqualTo("3 factures prêtes à imprimer, une par page.");
        assertThat(norm(lot.facturesTotal())).contains(dt(345_000));
        Facture premiere = fs.get(0);
        for (Facture f : fs) {
            assertThat(norm(lot.texteDansFacture(f.id(), "facture-pec-numero"))).contains(norm(f.numero()));
            assertThat(norm(lot.texteDansFacture(f.id(), "facture-pec-ttc"))).isEqualTo(dt(115_000));
            assertThat(norm(lot.texteDansFacture(f.id(), "facture-pec-ht"))).isEqualTo(dt(107_477));
            assertThat(norm(lot.texteDansFacture(f.id(), "facture-pec-tva"))).isEqualTo(dt(7_523));
            assertThat(lot.texteDansFacture(f.id(), "facture-pec-client").toLowerCase()).contains(f.patientNom().toLowerCase());
        }
        assertThat(lot.pagesImprimees()).as("une page par facture").isEqualTo(3);
        lot.espionnerImpression();
        lot.boutonImprimerFactures().click();
        attente().until(d -> lot.impressionsDemandees() == 1);
        List<String> textesDuLot = new ArrayList<>();
        for (Facture f : fs) textesDuLot.add(lot.conteneurFacture(f.id()).getText());
        FacturePecPage seule = null;
        for (int i = 0; i < fs.size(); i++) {
            seule = new FacturePecPage(driver).ouvrir(fs.get(i).id());
            assertThat(norm(seule.texteDocument())).as("la facture du lot est celle de la facture seule (" + fs.get(i).numero() + ")").isEqualTo(norm(textesDuLot.get(i)));
        }
        assertThat(seule.titreEssaiPresent()).as("aucune facture d'essai dans une déclaration").isFalse();

        // 3) mémoires de séances en lot : un par PEC, une page chacun
        driver.get(Config.FRONT + "/declarations/" + declId);
        detail.attendreCharge();
        DeclarationDocumentsPage memoires = detail.ouvrirMemoires();
        assertThat(memoires.chemin()).isEqualTo("/declarations/" + declId + "/memoires-imprimables");
        assertThat(memoires.memoiresResume()).isEqualTo("3 mémoires de séances prêtes à imprimer, une par page.");
        assertThat(memoires.nombreMemoires()).isEqualTo(3);
        for (int i = 0; i < 3; i++) {
            Facture f = fs.get(i);
            assertThat(memoires.texteDansMemoire(i, "memoire-patient").toLowerCase()).as("mémoire " + i + " : patient de la facture " + i).contains(f.patientNom().toLowerCase());
            assertThat(memoires.texteDansMemoire(i, "memoire-nombre")).isEqualTo("10");
            assertThat(memoires.seancesDuMemoire(i)).isEqualTo(10);
            assertThat(memoires.texteDansMemoire(i, "memoire-pec-code")).isEqualTo(lirePecCode(c, f.pecId()));
        }
        assertThat(memoires.pagesImprimees()).as("une page par mémoire").isEqualTo(3);
        memoires.espionnerImpression();
        memoires.boutonImprimerMemoires().click();
        attente().until(d -> memoires.impressionsDemandees() == 1);
        List<String> textesMemoires = new ArrayList<>();
        for (int i = 0; i < 3; i++) textesMemoires.add(memoires.texteDansMemoire(i, "memoire-patient") + "|" + memoires.texteDansMemoire(i, "memoire-premiere") + "|" + memoires.texteDansMemoire(i, "memoire-derniere"));
        for (int i = 0; i < 3; i++) {
            MemoirePage seul = new MemoirePage(driver).ouvrir(fs.get(i).pecId());
            assertThat(seul.patient() + "|" + seul.premiere() + "|" + seul.derniere()).as("le mémoire du lot est celui de la PEC seule").isEqualTo(textesMemoires.get(i));
            assertThat(seul.dates()).hasSize(10);
        }
    }

    @Test
    @DisplayName("L2.9 « Générer fichier » : présent, désactivé, avec sa raison ; cliquer ne déclenche aucune requête ; la route du fichier répond 404 ; aucun texte « compatible » ni « accepté par la CNAM »")
    void l2_9_generer_fichier_desactive_sans_requete() {
        Partage.preparer();
        CabinetReel c = Partage.c;
        connecterKine(c);
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(Partage.declId);
        assertThat(detail.boutonFichier()).isNotNull();
        assertThat(detail.libelleFichier()).isEqualTo("Générer fichier");
        assertThat(detail.fichierActif()).isFalse();
        assertThat(detail.raisonFichier()).contains("Pas encore disponible");

        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("window.__req = 0;"
                + "const envoyer = XMLHttpRequest.prototype.send; XMLHttpRequest.prototype.send = function () { window.__req++; return envoyer.apply(this, arguments); };"
                + "const chercher = window.fetch; window.fetch = function () { window.__req++; return chercher.apply(this, arguments); };");
        long ressourcesAvant = ((Number) js.executeScript("return performance.getEntriesByType('resource').length")).longValue();
        try {
            detail.boutonFichier().click();
        } catch (WebDriverException refus) {
            // un bouton désactivé peut refuser le clic : le résultat attendu est le même (aucune requête)
        }
        js.executeScript("arguments[0].click()", detail.boutonFichier());
        // attente bornée côté navigateur : une seconde pour laisser partir une requête qui partirait
        js.executeAsyncScript("const fin = arguments[arguments.length - 1]; setTimeout(() => fin(true), 1000);");
        assertThat(((Number) js.executeScript("return window.__req")).longValue()).as("aucune requête XHR ni fetch").isZero();
        assertThat(((Number) js.executeScript("return performance.getEntriesByType('resource').length")).longValue()).as("aucune ressource chargée").isEqualTo(ressourcesAvant);

        ApiClient.Reponse r = DeclarationApi.fichier(c.kine, Partage.declId);
        assertThat(r.statut()).as("le fichier n'est pas livré (S7b)").isEqualTo(404);
        interdit(detail.texteDeLaPage(), "compatible", "accepté par la cnam", "acceptée par la cnam");
    }

    @Test
    @DisplayName("L2.11 Secrétaire : les trois gestes, les deux lots et le fichier refusés par l'API (403, rien d'écrit), sans session 401, et pages « accès réservé » pour chaque écran")
    void l2_11_secretaire_sans_acces_aux_gestes_ni_aux_impressions() {
        Partage.preparer();
        CabinetReel c = Partage.c;
        String declId = Partage.declId;
        Fixtures.Secretaire s = c.secretaire();
        ApiClient secretaire = new ApiClient().connecte(s.email(), s.mdp());
        long audits = Db.compterAuditAction(c.id, "TRANSITION_DECLARATION");
        long lectures = Db.compterAuditAction(c.id, "READ_FACTURE");

        for (Route route : ROUTES) {
            ApiClient.Reponse r = route.appel().apply(secretaire, declId);
            assertThat(r.statut()).as(route.nom() + " par la secrétaire").isEqualTo(403);
            assertThat(r.code()).as(route.nom()).isEqualTo("ACCES_REFUSE");
        }
        assertThat(DeclarationApi.statut(c.kine, declId)).as("rien n'a bougé").isEqualTo("CONFIRMEE");
        assertThat(c.cycleDeLaPec(Partage.factures.get(0).pecId())).isEqualTo("CONFIRMEE");
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).isEqualTo(audits);
        assertThat(Db.compterAuditAction(c.id, "READ_FACTURE")).as("aucune lecture de facture par un refus").isEqualTo(lectures);

        ApiClient anonyme = new ApiClient().demarrer();
        for (Route route : ROUTES) {
            ApiClient.Reponse r = route.appel().apply(anonyme, declId);
            assertThat(r.statut()).as(route.nom() + " sans session").isIn(401, 403);
        }
        assertThat(DeclarationApi.facturesImprimables(anonyme, declId).statut()).isEqualTo(401);
        assertThat(DeclarationApi.statut(c.kine, declId)).isEqualTo("CONFIRMEE");

        // à l'écran : la page « accès réservé » pour chacun des quatre écrans
        new ConnexionPage(driver).ouvrir().seConnecter(s.email(), s.mdp()).attendreCharge();
        for (String chemin : List.of("", "/imprimer", "/factures-imprimables", "/memoires-imprimables")) {
            driver.get(Config.FRONT + "/declarations/" + declId + chemin);
            AccesRefusePage refus = new AccesRefusePage(driver).attendreAffichee();
            assertThat(refus.titre()).as(chemin).isNotBlank();
        }
    }

    @Test
    @DisplayName("L2.11/L1.13 Isolation de deux cabinets : B ne confirme, dépose, clôt ni n'imprime la déclaration de A à aucun état (404 identique à un inconnu, rien d'écrit), et inversement ; suites DEC indépendantes ; écrans « introuvable »")
    void l2_11_isolation_de_deux_cabinets() {
        CabinetReel a = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Isolation A");
        CabinetReel b = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Isolation B");
        Facture fa = a.facture("99");
        Facture fb = b.facture("99");
        String declA = brouillon(a, "99", fa);
        String declB = brouillon(b, "99", fb);
        String inconnu = UUID.randomUUID().toString();

        // A est en BROUILLON : B tente chaque route
        attaquer(b.kine, declA, inconnu);
        assertThat(DeclarationApi.statut(a.kine, declA)).isEqualTo("BROUILLON");
        assertThat(DeclarationApi.lire(a.kine, declA).json().path("code").isNull()).isTrue();

        // A confirme (001), B confirme la sienne (001 aussi : suites indépendantes)
        String codeA = DeclarationApi.confirmerOk(a.kine, declA).path("codeAffiche").asText();
        String codeB = DeclarationApi.confirmerOk(b.kine, declB).path("codeAffiche").asText();
        assertThat(codeA).isEqualTo(codeAttendu(a, 1));
        assertThat(codeB).as("la suite DEC de B ne dépend pas de celle de A").isEqualTo(codeAttendu(b, 1));
        attaquer(b.kine, declA, inconnu);
        assertThat(DeclarationApi.statut(a.kine, declA)).isEqualTo("CONFIRMEE");
        // sens inverse : A tente la déclaration de B (confirmée)
        attaquer(a.kine, declB, inconnu);
        assertThat(DeclarationApi.statut(b.kine, declB)).as("la déclaration de B n'a pas été touchée par A").isEqualTo("CONFIRMEE");
        assertThat(b.cycleDeLaPec(fb.pecId())).isEqualTo("CONFIRMEE");

        // A dépose : B tente encore ; la PEC de A est déposée, celle de B non
        DeclarationApi.deposerOk(a.kine, declA, null);
        attaquer(b.kine, declA, inconnu);
        assertThat(DeclarationApi.statut(a.kine, declA)).isEqualTo("DEPOSEE");
        assertThat(a.cycleDeLaPec(fa.pecId())).isEqualTo("DEPOSEE");
        assertThat(b.cycleDeLaPec(fb.pecId())).isEqualTo("CONFIRMEE");

        // A termine : B tente une dernière fois
        DeclarationApi.cloturerOk(a.kine, declA);
        attaquer(b.kine, declA, inconnu);
        assertThat(DeclarationApi.statut(a.kine, declA)).isEqualTo("TERMINEE");
        assertThat(Db.compterAuditAction(a.id, "TRANSITION_DECLARATION")).as("A : confirmation, dépôt, clôture, rien de B").isEqualTo(3);
        assertThat(Db.compterAuditAction(b.id, "TRANSITION_DECLARATION")).as("B : sa seule confirmation").isEqualTo(1);
        assertThat(Db.auditsAction(b.id, "READ_FACTURE")).as("B n'a lu aucune facture de A").isEmpty();

        // à l'écran : B ouvre les quatre adresses de la déclaration de A, jamais un titre ni un nom de patient de A
        connecterKine(b);
        DeclarationDetailPage detail = new DeclarationDetailPage(driver);
        detail.ouvrirUrl("/declarations/" + declA);
        detail.attendreIntrouvable();
        assertThat(detail.titrePresent()).isFalse();
        assertThat(detail.texteDeLaPage()).doesNotContain(fa.patientNom()).doesNotContain(codeA);
        DeclarationDocumentsPage doc = new DeclarationDocumentsPage(driver);
        doc.ouvrirUrl("/declarations/" + declA + "/imprimer");
        doc.attendreRecap();
        assertThat(doc.recapAffiche()).isFalse();
        assertThat(doc.recapErreur()).isTrue();
        assertThat(doc.texteDeLaPage()).doesNotContain(fa.patientNom()).doesNotContain(codeA);
        doc.ouvrirUrl("/declarations/" + declA + "/factures-imprimables");
        doc.attendreFactures();
        assertThat(doc.facturesAffichees()).isFalse();
        assertThat(doc.facturesErreur()).isTrue();
        assertThat(doc.texteDeLaPage()).doesNotContain(fa.patientNom()).doesNotContain(fa.numero());
        doc.ouvrirUrl("/declarations/" + declA + "/memoires-imprimables");
        doc.attendreMemoires();
        assertThat(doc.memoiresAffiches()).isFalse();
        assertThat(doc.memoiresErreur()).isTrue();
        assertThat(doc.texteDeLaPage()).doesNotContain(fa.patientNom());
        DeclarationsListePage liste = new DeclarationsListePage(driver).ouvrir();
        assertThat(liste.declarations()).as("la liste de B ne contient que sa déclaration").containsExactly(declB);
    }

    /** Les six routes du lot 2 sur la déclaration d'un AUTRE cabinet : 404 identique à celui d'un identifiant inconnu (même type, statut, champs). */
    private static void attaquer(ApiClient intrus, String declarationDeLAutre, String inconnu) {
        for (Route route : ROUTES) {
            ApiClient.Reponse voulu = route.appel().apply(intrus, inconnu);
            ApiClient.Reponse r = route.appel().apply(intrus, declarationDeLAutre);
            assertThat(r.statut()).as(route.nom() + " sur la déclaration d'un autre cabinet").isEqualTo(404);
            assertThat(voulu.statut()).as(route.nom() + " sur un identifiant inconnu").isEqualTo(404);
            assertThat(r.code()).isEqualTo("RESSOURCE_INTROUVABLE").isEqualTo(voulu.code());
            JsonNode x = r.json();
            JsonNode y = voulu.json();
            assertThat(x.path("type").asText()).as(route.nom() + " : même type").isEqualTo(y.path("type").asText());
            assertThat(x.path("title").asText()).isEqualTo(y.path("title").asText());
            assertThat(x.path("status").asInt()).isEqualTo(y.path("status").asInt());
            List<String> champsX = new ArrayList<>();
            List<String> champsY = new ArrayList<>();
            x.fieldNames().forEachRemaining(champsX::add);
            y.fieldNames().forEachRemaining(champsY::add);
            assertThat(champsX).as(route.nom() + " : mêmes champs").containsExactlyInAnyOrderElementsOf(champsY);
        }
    }

    @Test
    @DisplayName("L2.2 erreur : jour de dépôt hors de la fenêtre (futur, avant la confirmation) refusé avec les deux bornes, dans le dialogue et par l'API (400 OUT_OF_RANGE) ; rien d'écrit ; le jour de la confirmation est accepté")
    void l2_2_jour_de_depot_hors_plage_refuse() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Plage");
        Facture f = c.facture("99");
        String declId = brouillon(c, "99", f);
        DeclarationApi.confirmerOk(c.kine, declId);
        c.reculerConfirmation(declId, 3);
        LocalDate aujourdhui = c.aujourdhui();
        LocalDate min = aujourdhui.minusDays(3);
        connecterKine(c);

        // API : futur et avant la confirmation, 400 par champ avec min et max
        for (LocalDate hors : List.of(aujourdhui.plusDays(1), min.minusDays(1))) {
            ApiClient.Reponse r = DeclarationApi.deposer(c.kine, declId, hors.toString());
            assertThat(r.statut()).as("jour " + hors).isEqualTo(400);
            assertThat(r.code()).isEqualTo("VALIDATION_ERROR");
            assertThat(r.json().path("errors").get(0).path("field").asText()).isEqualTo("dateDepot");
            assertThat(r.json().path("errors").get(0).path("code").asText()).isEqualTo("OUT_OF_RANGE");
            assertThat(r.json().path("errors").get(0).path("params").path("min").asText()).isEqualTo(min.toString());
            assertThat(r.json().path("errors").get(0).path("params").path("max").asText()).isEqualTo(aujourdhui.toString());
        }
        assertThat(DeclarationApi.statut(c.kine, declId)).isEqualTo("CONFIRMEE");

        // écran : le même refus, dans le dialogue, avec les bornes du serveur
        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        GesteDeclarationDialogPage dialogue = detail.ouvrirDeposer();
        for (LocalDate hors : List.of(aujourdhui.plusDays(1), min.minusDays(1))) {
            dialogue.poserDate(hors.toString()).confirmer();
            attente().until(d -> dialogue.erreurDateAffichee());
            assertThat(dialogue.erreurDate()).as("jour " + hors).isEqualTo("Le jour du dépôt doit être entre le " + jour(min) + " et le " + jour(aujourdhui) + ".");
            assertThat(dialogue.ouvert()).isTrue();
        }
        assertThat(DeclarationApi.statut(c.kine, declId)).as("rien n'est déposé").isEqualTo("CONFIRMEE");
        assertThat(c.cycleDeLaPec(f.pecId())).isEqualTo("CONFIRMEE");
        assertThat(Db.compterAuditAction(c.id, "TRANSITION_DECLARATION")).as("seule la confirmation est auditée").isEqualTo(1);

        // le jour de la confirmation (borne basse incluse) est accepté
        dialogue.poserDate(min.toString()).confirmer();
        dialogue.attendreFerme();
        detail.attendreStatut("Déposée");
        assertThat(detail.texteEtape("DEPOSEE")).contains("Déposée le " + jour(min));
        assertThat(DeclarationApi.lire(c.kine, declId).json().path("dateDepot").asText()).isEqualTo(min.toString());
        assertThat(c.cycleDeLaPec(f.pecId())).isEqualTo("DEPOSEE");
    }

    // ------------------------------------------------------------------------------------------------------------------------------------------------

    private static JsonNode pec(CabinetReel c, String pecId) {
        return support.PecApi.lire(c.kine, pecId);
    }

    private static String lirePecCode(CabinetReel c, String pecId) {
        return pec(c, pecId).path("code").asText();
    }
}
