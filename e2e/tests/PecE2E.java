package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.PecDetailPage;
import pages.PecFormulairePage;
import pages.PecListePage;
import support.ApiClient;
import support.Db;
import support.Config;
import support.Fixtures;
import support.PecApi;
import support.PecE2EBase;

/**
 * S4 (kiné) : création de la PEC (critères 1, 10, 11, 13, 14, 15, 16, 18, 20). Les patients de démonstration P02, P03, P10, P11 ne sont qu'OUVERTS
 * (jamais modifiés) ; P12 reçoit une PEC (c'est la démo prévue par le plan) ; les autres écritures utilisent des patients fictifs uniques.
 */
class PecE2E extends PecE2EBase {

    private static final UUID P12 = Fixtures.idDemo("P12");

    @Test
    @DisplayName("Critères 1, 10, 14, 15, 18 : créer une PEC pour P12 (pré-saisie, bureau choisi par recherche « ben »), elle est BROUILLON, 0 autorisée, accord en attente, fiche inchangée")
    void critere1_creer_une_pec_pour_un_patient_avec_cnam() {
        String affiliationAvant = Db.numeroAffiliationChiffre(P12);
        long creationsAvant = Db.compterAuditPatient("CREATE_PEC", P12);
        long lecturesAvant = Db.compterAuditPatient("READ_PEC", P12);
        kineConnecte();

        PecFormulairePage form = new PecListePage(driver).ouvrir(P12).creer();
        assertThat(form.titre()).isEqualTo("Nouvelle prise en charge");
        // S4-10 : n° d'affiliation et qualité pré-remplis (assuré principal : « Assuré lui-même » suggéré), tous modifiables
        assertThat(form.racineValeur()).isNotBlank();
        assertThat(form.cleValeur()).isNotNull();
        assertThat(form.qualiteValeur()).isEqualTo("ASSURE");
        assertThat(form.actif("pec-affiliationRacine")).isTrue();
        // S4-14 : un seul kiné : aucun champ responsable à saisir
        assertThat(form.selecteurResponsablePresent()).isFalse();
        // consentement donné : pas de bandeau
        assertThat(form.bandeauConsentementPresent()).isFalse();
        String racinePreSaisie = form.racineValeur();

        // S4-18 : la recherche « ben » propose « 13 – Ben Arous »
        form.rechercherBureau("ben", "13");
        assertThat(form.libelleOption("13")).isEqualTo("13 – Ben Arous");
        form.choisirOptionBureau("13");
        assertThat(form.avertissementBureauPresent()).as("un bureau de la liste n'avertit pas").isFalse();

        int numero = PecApi.numeroUnique();
        form.numeroOrdre(numero).prescrites(10).tarifDt("11.5").cle("17");
        form.enregistrer();

        PecDetailPage detail = form.attendreDetail();
        assertThat(detail.code()).isEqualTo(PecApi.code("13", PecApi.annee(), numero));
        assertThat(detail.bureau()).as("S4-18 : affichage « 13 (Ben Arous) »").isEqualTo("13 (Ben Arous)");
        assertThat(detail.cycle()).isEqualTo("Brouillon");
        assertThat(detail.accord()).as("S4-1 : « accord en attente »").isEqualToIgnoringCase("Réponse de la CNAM attendue");
        assertThat(detail.prescrites()).isEqualTo("10");
        assertThat(detail.autorisees()).isEqualTo("0");
        assertThat(detail.faites()).isEqualTo("0");
        assertThat(detail.tarif()).isEqualTo("11,500 DT");
        assertThat(detail.affiliation()).contains(racinePreSaisie).contains("17");
        assertThat(detail.responsable()).as("S4-14 : responsable renseigné sans saisie").isNotBlank();
        assertThat(detail.patient()).contains("Bilel");
        assertThat(detail.bandeauConsentementPresent()).isFalse();

        // S4-10 : la fiche patient n'est pas modifiée ; S4-15 : création et lecture auditées
        assertThat(Db.numeroAffiliationChiffre(P12)).isEqualTo(affiliationAvant);
        assertThat(Db.compterAuditPatient("CREATE_PEC", P12)).isEqualTo(creationsAvant + 1);
        assertThat(Db.compterAuditPatient("READ_PEC", P12)).isGreaterThan(lecturesAvant);
        // S4-15 : ni le n° d'assuré ni la racine pré-saisie ne sont dans le journal
        assertThat(String.valueOf(Db.detailsAudit(Config.KINE_A, "CREATE_PEC"))).doesNotContain(racinePreSaisie);
        assertThat(String.valueOf(Db.detailsAudit(Config.KINE_A, "READ_PEC"))).doesNotContain(racinePreSaisie);
    }

    @Test
    @DisplayName("Critère 10 : un patient ayant droit a le n° pré-rempli sans qualité suggérée ; un patient SANS affiliation par défaut a des champs vides")
    void critere10_pre_saisie_ayant_droit_et_sans_affiliation() {
        kineConnecte();
        PecFormulairePage ayantDroit = new PecFormulairePage(driver).ouvrirCreation(Fixtures.idDemo("P02"));
        assertThat(ayantDroit.racineValeur()).as("P02 : racine de la fiche").isNotBlank();
        assertThat(ayantDroit.qualiteValeur()).as("ayant droit : aucune suggestion").isEmpty();
        assertThat(ayantDroit.actif("pec-affiliationRacine")).isTrue();

        PecFormulairePage sans = new PecFormulairePage(driver).ouvrirCreation(Fixtures.idDemo("P11"));
        assertThat(sans.racineValeur()).as("P11 : aucune affiliation par défaut").isEmpty();
        assertThat(sans.cleValeur()).isEmpty();
        assertThat(sans.qualiteValeur()).isEmpty();
    }

    @Test
    @DisplayName("Critère 13 : patient sans consentement : avertissement non bloquant avec lien vers la fiche (formulaire puis PEC enregistrée)")
    void critere13_bandeau_consentement_non_bloquant() {
        kineConnecte();
        // P03 : consentement non recueilli (démo), formulaire seulement ouvert
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(Fixtures.idDemo("P03"));
        assertThat(form.bandeauConsentementPresent()).isTrue();
        assertThat(form.texteBandeauConsentement()).containsIgnoringCase("consentement non recueilli");
        form.ouvrirFicheDepuisBandeau();
        attente().until(d -> chemin().equals("/patients/" + Fixtures.idDemo("P03")));

        // non bloquant : une PEC se crée pour un patient sans consentement
        Patient p = patientUnique();
        PecFormulairePage f2 = new PecFormulairePage(driver).ouvrirCreation(p.id());
        assertThat(f2.bandeauConsentementPresent()).isTrue();
        f2.rechercherBureau("13", "13").choisirOptionBureau("13");
        f2.numeroOrdre(PecApi.numeroUnique()).prescrites(6).enregistrer();
        PecDetailPage detail = f2.attendreDetail();
        assertThat(detail.bandeauConsentementPresent()).as("le bandeau reste sur la PEC").isTrue();
    }

    @Test
    @DisplayName("Critère 18 : la recherche de bureau ne tient compte ni de la casse ni des accents, par code ou par nom")
    void critere18_recherche_de_bureau_insensible_casse_et_accents() {
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(P12);
        form.rechercherBureau("BEN", "13");
        assertThat(form.libelleOption("13")).isEqualTo("13 – Ben Arous");
        form.rechercherBureau("13", "13");
        assertThat(form.libelleOption("13")).startsWith("13");
        form.rechercherBureau("beja", "25"); // « Béja » sans accent
        assertThat(form.libelleOption("25")).contains("Béja");
        form.rechercherBureau("BÉJA", "25");
        assertThat(form.optionBureauPresente("13")).as("la liste est filtrée").isFalse();
    }

    @Test
    @DisplayName("Critère 18 : le référentiel compte 57 bureaux actifs, identiques pour les deux cabinets, en lecture seule (aucune écriture possible)")
    void critere18_referentiel_de_57_bureaux_identique_et_en_lecture_seule() {
        ApiClient b = Fixtures.kineB();
        JsonNode a = kine.get("/api/v1/referentiels/centres-cnam").json();
        JsonNode deB = b.get("/api/v1/referentiels/centres-cnam").json();
        assertThat(a).hasSize(57);
        assertThat(deB.toString()).as("même liste pour tous les cabinets").isEqualTo(a.toString());
        assertThat(a.toString()).contains("Ben Arous").contains("Elmourouj");
        assertThat(secretaireApi.get("/api/v1/referentiels/centres-cnam").statut()).isEqualTo(200);
        for (String methode : List.of("POST", "PUT", "PATCH", "DELETE")) {
            assertThat(kine.ecrire(methode, "/api/v1/referentiels/centres-cnam", java.util.Map.of("code", "98", "nom", "Fictif")).statut())
                    .as(methode + " refusé").isIn(403, 404, 405);
        }
        assertThat(kine.get("/api/v1/referentiels/centres-cnam").json()).hasSize(57);
    }

    @Test
    @DisplayName("Critère 18 : un bureau absent de la liste (99) avertit sans bloquer ; la PEC est enregistrée, affiche l'avertissement et se confirme")
    void critere18_bureau_inconnu_avertissement_non_bloquant() {
        Patient p = patientUnique();
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(p.id());
        form.saisirBureauLibre("99");
        form.attendreAvertissementBureau();
        assertThat(form.avertissementBureau()).contains("n'est pas dans la liste").contains("liste non officielle").contains("vérifiez le code");

        int numero = PecApi.numeroUnique();
        form.numeroOrdre(numero).prescrites(10).racine(PecApi.racineUnique()).cle("18").tarifDt("11.5");
        form.enregistrer();
        PecDetailPage detail = form.attendreDetail();
        assertThat(detail.code()).isEqualTo(PecApi.code("99", PecApi.annee(), numero));
        assertThat(detail.avertissementBureauPresent()).isTrue();
        assertThat(detail.avertissementBureau()).contains("liste non officielle");
        assertThat(detail.bureau()).as("pas de nom pour un bureau inconnu : le code seul compte").contains("99").doesNotContain("Ben Arous");

        detail.confirmer().attendreCycle("Confirmée (validée par le cabinet)");
        assertThat(detail.erreurPresente()).isFalse();
    }

    @Test
    @DisplayName("Critère 11 : un code déjà utilisé dans le cabinet est refusé avec UN SEUL message (pec-code-erreur, correction S6b lot 1) ; aucune PEC créée")
    void critere11_code_en_double_refuse_avec_un_seul_message() {
        Patient premier = patientUnique();
        int numero = PecApi.numeroUnique();
        PecApi.creer(kine, PecApi.corps(premier.id(), numero, 10));

        Patient second = patientUnique();
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(second.id());
        form.rechercherBureau("13", "13").choisirOptionBureau("13");
        form.numeroOrdre(numero).prescrites(5);
        form.enregistrer();

        form.attendreCodeErreur();
        assertThat(form.nombreCodeErreur()).as("un seul message").isEqualTo(1);
        assertThat(form.codeErreur()).isEqualTo("Une PEC avec ce bureau, cette année et ce n° d'ordre existe déjà dans le cabinet.");
        for (String champ : List.of("bureauCnam", "annee", "numeroOrdre")) {
            assertThat(form.erreurChampPresente(champ)).as("aucun message répété sur le champ " + champ).isFalse();
        }
        assertThat(driver.findElement(org.openqa.selenium.By.tagName("body")).getText().split("existe déjà dans le cabinet", -1).length - 1).as("occurrences du message dans la page").isEqualTo(1);
        assertThat(chemin()).as("on reste sur le formulaire").endsWith("/pec/nouveau");
        assertThat(PecApi.pecsDuPatient(kine, second.id())).as("aucune PEC créée").isEmpty();

    }

    @Test
    @DisplayName("Critère 11 (correction) : après un refus pour code en double, corriger seulement le n° d'ordre permet d'enregistrer")
    void critere11_corriger_le_numero_apres_un_doublon_permet_d_enregistrer() {
        Patient premier = patientUnique();
        int numero = PecApi.numeroUnique();
        PecApi.creer(kine, PecApi.corps(premier.id(), numero, 10));
        Patient second = patientUnique();
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(second.id());
        form.rechercherBureau("13", "13").choisirOptionBureau("13");
        form.numeroOrdre(numero).prescrites(5);
        form.enregistrer();
        form.attendreCodeErreur();

        form.numeroOrdre(PecApi.numeroUnique());
        form.enregistrer();
        try {
            attente().until(d -> chemin().matches("/pec/[0-9a-f-]{36}"));
        } catch (org.openqa.selenium.TimeoutException e) {
            throw new AssertionError("Enregistrement impossible après correction du n° d'ordre : on est toujours sur " + chemin()
                    + ", erreur bureau affichée = " + form.erreurChampPresente("bureauCnam") + ", erreur année affichée = " + form.erreurChampPresente("annee")
                    + ", PEC créées = " + PecApi.pecsDuPatient(kine, second.id()).size(), e);
        }
        assertThat(PecApi.pecsDuPatient(kine, second.id())).hasSize(1);
    }

    @Test
    @DisplayName("Critère 20 : la liste Qualité propose Assuré lui-même, Conjoint(e), Autre ; le champ est facultatif ; la valeur choisie est affichée")
    void critere20_liste_qualite_facultative() {
        Patient p = patientUnique();
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(p.id());
        assertThat(form.valeursQualite()).containsExactly("", "ASSURE", "CONJOINT", "AUTRE");
        assertThat(form.libellesQualite()).containsExactly("Non précisée", "Assuré lui-même", "Conjoint(e)", "Autre");
        assertThat(form.qualiteValeur()).as("patient sans fiche CNAM : aucune suggestion").isEmpty();

        form.rechercherBureau("13", "13").choisirOptionBureau("13");
        form.numeroOrdre(PecApi.numeroUnique()).prescrites(4).choisirQualite("CONJOINT");
        form.enregistrer();
        assertThat(form.attendreDetail().qualite()).isEqualTo("Conjoint(e)");

        // facultatif : sans qualité, l'enregistrement réussit
        Patient q = patientUnique();
        PecFormulairePage f2 = new PecFormulairePage(driver).ouvrirCreation(q.id());
        f2.rechercherBureau("13", "13").choisirOptionBureau("13");
        f2.numeroOrdre(PecApi.numeroUnique()).prescrites(4).enregistrer();
        assertThat(f2.attendreDetail().qualite()).isEqualTo("Non précisée");
    }

    @Test
    @DisplayName("Cas d'erreur : un formulaire vide est refusé avec des messages par champ, sans appel qui crée une PEC")
    void erreur_formulaire_incomplet_refuse() {
        Patient p = patientUnique();
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(p.id());
        form.enregistrer();
        form.attendreErreurChamp("numeroOrdre");
        assertThat(form.erreurChampPresente("bureauCnam")).isTrue();
        assertThat(form.erreurChampPresente("nbPrescrites")).isTrue();
        assertThat(chemin()).endsWith("/pec/nouveau");
        assertThat(PecApi.pecsDuPatient(kine, p.id())).isEmpty();

        // tarif négatif ou nul refusé côté écran
        form.rechercherBureau("13", "13").choisirOptionBureau("13");
        form.numeroOrdre(PecApi.numeroUnique()).prescrites(3).tarifDt("0");
        form.enregistrer();
        form.attendreErreurChamp("tarif");
        assertThat(PecApi.pecsDuPatient(kine, p.id())).isEmpty();
    }

    @Test
    @DisplayName("Critère 16 : un patient hors CNAM (sans PEC) n'a ni compteur ni alerte ni erreur, et « Créer une PEC » reste disponible")
    void critere16_patient_hors_cnam_sans_pec() {
        kineConnecte();
        for (String code : List.of("P10", "P11", "P13")) {
            UUID id = Fixtures.idDemo(code);
            assertThat(PecApi.pecsDuPatient(kine, id)).as(code + " n'a pas de PEC").isEmpty();
            PecListePage liste = new PecListePage(driver).ouvrir(id);
            assertThat(liste.aucune()).as(code + " : message « aucune PEC »").isTrue();
            assertThat(liste.erreurAffichee()).isFalse();
            assertThat(liste.nombreCompteursEtAlertes()).as(code + " : aucun compteur ni alerte").isZero();
            assertThat(liste.creerDisponible()).as(code + " : Créer une PEC disponible").isTrue();
        }
        PecFormulairePage form = new PecListePage(driver).ouvrir(Fixtures.idDemo("P10")).creer();
        assertThat(form.titre()).isEqualTo("Nouvelle prise en charge");
    }

    @Test
    @DisplayName("Critère 9 : deux PEC d'un même patient (démo P07 : E5 et E6) ont chacune leurs compteurs et leur n° d'assuré, sans mélange")
    void critere9_deux_pec_sans_melange() {
        kineConnecte();
        UUID p07 = Fixtures.idDemo("P07");
        List<JsonNode> pecs = PecApi.pecsDuPatient(kine, p07);
        assertThat(pecs).hasSize(2);
        PecListePage liste = new PecListePage(driver).ouvrir(p07);
        assertThat(liste.lignes()).hasSize(2);
        String e5 = pecs.stream().filter(n -> n.path("code").asText().startsWith("85/")).findFirst().orElseThrow().path("id").asText();
        String e6 = pecs.stream().filter(n -> n.path("code").asText().startsWith("99/")).findFirst().orElseThrow().path("id").asText();
        assertThat(liste.bureau(e5)).isEqualTo("85 (Tunis 3)");
        assertThat(liste.faites(e5)).as("E5 : séances faites de la série SA6").isNotEqualTo("0");
        assertThat(liste.faites(e6)).as("E6 : aucune séance rattachée").isEqualTo("0");
        assertThat(liste.planifiees(e6)).isEqualTo("0");

        PecDetailPage d5 = liste.ouvrir(e5);
        String aff5 = d5.affiliation();
        PecDetailPage d6 = new PecDetailPage(driver).ouvrir(e6);
        assertThat(d6.affiliation()).as("n° d'assuré différent de E5").isNotEqualTo(aff5);
        assertThat(d6.faites()).isEqualTo("0");
        assertThat(d6.bureau()).startsWith("99");
        assertThat(d6.avertissementBureauPresent()).as("E6 : bureau inconnu").isTrue();
    }

    @Test
    @DisplayName("Critère 14 : cabinet à un seul kiné : le responsable est ce kiné et le champ n'est pas proposé ; l'API refuse un responsable étranger au cabinet")
    void critere14_responsable_automatique() {
        Patient p = patientUnique();
        JsonNode pec = pec(p.id(), 6);
        assertThat(pec.path("responsable").path("id").asText()).isEqualTo(Db.idUtilisateur(Config.KINE_A));
        ApiClient b = Fixtures.kineB();
        String kineB = Db.idUtilisateur(Config.KINE_B);
        var corps = PecApi.corps(p.id(), PecApi.numeroUnique(), 3);
        corps.put("responsableId", kineB);
        ApiClient.Reponse r = kine.ecrire("POST", "/api/v1/pec", corps);
        assertThat(r.statut()).as("un responsable d'un autre cabinet est refusé").isBetween(400, 404);
        assertThat(b.get("/api/v1/pec?patientId=" + p.id()).json().path("content")).isEmpty();
    }
}
