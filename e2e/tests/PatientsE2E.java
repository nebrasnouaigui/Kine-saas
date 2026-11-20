package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebDriver;
import pages.ConnexionPage;
import pages.PatientDetailPage;
import pages.PatientFormulairePage;
import pages.PatientsListePage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.E2EBase;
import support.Fixtures;

/**
 * S2 : fiche patient et consentement, cabinet A (profil demo : P01 à P20), en secrétaire sauf mention contraire.
 * Un test par critère d'acceptation de docs/produit/stories.md (section S2), plus les cas d'erreur.
 */
class PatientsE2E extends E2EBase {

    private void connecterSecretaire() {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
    }

    private void connecterKine() {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
    }

    /** Crée par l'écran (3 champs obligatoires) un patient au nom unique et retourne sa fiche. */
    private PatientDetailPage creerPatientParEcran(String nom, String prenom) {
        return new PatientFormulairePage(driver).ouvrirCreation().nom(nom).prenom(prenom).telephone("00 000 998").enregistrerEtAttendreFiche();
    }

    // ---------------------------------------------------------------- critère 1, 11, 14

    @Test
    @DisplayName("Critère 1 et 11 : la secrétaire crée une fiche avec nom, prénom, téléphone ; la fiche est dans son cabinet, CREATE_PATIENT est audité, aucun avertissement CNAM")
    void critere1_creation_minimale_et_critere11_hors_cnam() {
        connecterSecretaire();
        String nom = Fixtures.nomUnique();
        PatientDetailPage fiche = creerPatientParEcran(nom, "Creation");

        assertThat(fiche.nomComplet()).isEqualTo(nom + " Creation");
        assertThat(fiche.telephone()).isEqualTo("00 000 998");
        UUID id = fiche.id();
        assertThat(Db.patientDe(Config.SECRETAIRE_A, nom, "Creation")).as("fiche dans le cabinet A").isEqualTo(id);
        assertThat(Db.compterAuditPatient("CREATE_PATIENT", id)).isEqualTo(1);
        // critère 11 : pas de bloc CNAM, pas de dialogue de doublon, pas d'erreur
        assertThat(fiche.blocCnamAffiche()).as("aucun bloc CNAM pour un patient hors CNAM").isFalse();
        assertThat(Db.numeroAffiliationChiffre(id)).isNull();
        // critère 14 (proposition du PO) : indicateur non bloquant listant les champs manquants
        assertThat(fiche.bandeauIncompleteAffiche()).isTrue();
        assertThat(fiche.champsManquants()).containsExactlyInAnyOrder("Pièce d'identité", "Médecin prescripteur ou pathologie");
        // la fiche apparaît dans la liste, avec sa pastille
        PatientsListePage liste = new PatientsListePage(driver).ouvrir().rechercher(nom).attendreNombreLignes(1);
        assertThat(liste.noms()).containsExactly(nom + " Creation");
    }

    // ---------------------------------------------------------------- critère 2 (erreur)

    @Test
    @DisplayName("Critère 2 : champs obligatoires manquants, enregistrement refusé avec un message par champ traduit")
    void critere2_champs_obligatoires_manquants() {
        connecterSecretaire();
        long avant = Db.compterAudit(Config.SECRETAIRE_A, "CREATE_PATIENT");
        PatientFormulairePage form = new PatientFormulairePage(driver).ouvrirCreation();
        form.enregistrer();

        for (String champ : List.of("nom", "prenom", "telephone")) {
            attente().until(d -> form.erreurChampAffichee(champ));
            assertThat(form.erreurChamp(champ)).as("message du champ " + champ).isEqualTo("Champ obligatoire");
        }
        assertThat(form.chemin()).isEqualTo("/patients/nouveau");
        assertThat(Db.compterAudit(Config.SECRETAIRE_A, "CREATE_PATIENT")).as("rien n'a été créé").isEqualTo(avant);
        // un champ rempli voit son message disparaître
        form.nom("Zz-seulement-nom");
        form.enregistrer();
        attente().until(d -> !form.erreurChampAffichee("nom") && form.erreurChampAffichee("prenom"));
    }

    @Test
    @DisplayName("Critère 2 (API, hors interface) : nom vide ou pièce sans type refusés en 400 par champ, aucune fiche créée")
    void critere2_api_refus_400() {
        ApiClient api = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        ApiClient.Reponse r = api.ecrire("POST", "/api/v1/patients", Map.of("nom", "", "prenom", "X", "telephone", "00 000 997"));
        assertThat(r.statut()).isEqualTo(400);
        assertThat(r.corps()).contains("nom");
        ApiClient.Reponse sansType = api.ecrire("POST", "/api/v1/patients",
                Map.of("nom", Fixtures.nomUnique(), "prenom", "X", "telephone", "00 000 997", "numeroPiece", "12345678"));
        assertThat(sansType.statut()).isEqualTo(400);
    }

    // ---------------------------------------------------------------- critère 3

    @Test
    @DisplayName("Critère 3 : « ben sal » ne remonte que « Ben Salah », insensible à la casse et aux accents ; cas sans résultat")
    void critere3_recherche_partielle_casse_accents() {
        connecterSecretaire();
        PatientsListePage liste = new PatientsListePage(driver).ouvrir();

        liste.rechercher("ben sal").attendreNoms("Ben Salah Exemple");
        assertThat(liste.noms()).containsExactly("Ben Salah Exemple");
        liste.rechercher("BEN SAL").attendreNoms("Ben Salah Exemple");
        assertThat(liste.noms()).containsExactly("Ben Salah Exemple");
        // accents : « simule » trouve « Simulé » (P09, P10) ; « temoin » trouve « Témoin » (P11, P12)
        liste.rechercher("simule").attendreNoms("Simulé Mariem", "Simulé Tarek");
        assertThat(liste.noms()).containsExactlyInAnyOrder("Simulé Mariem", "Simulé Tarek");
        liste.rechercher("TEMOIN").attendreNoms("Témoin Salma", "Témoin Bilel");
        assertThat(liste.noms()).containsExactlyInAnyOrder("Témoin Salma", "Témoin Bilel");
        // accent saisi alors que la donnée est sans accent : « Faradj » n'existe pas, « Bouazza » trouvé avec « Bouàzza »
        liste.rechercher("Bouàzza").attendreNoms("Bouazza Hédi");
        // nom arabe
        liste.rechercher("تجريبي").attendreNoms("تجريبي سلمى");
        assertThat(liste.noms()).containsExactly("تجريبي سلمى");
        // cas sans résultat : message dédié
        liste.rechercher("zzzinexistantzzz").attendreNombreLignes(0);
        assertThat(liste.messageVideAffiche()).isTrue();
        assertThat(liste.messageVide()).isEqualTo("Aucun patient ne correspond à cette recherche.");
    }

    // ---------------------------------------------------------------- critère 4 : consentement

    @Test
    @DisplayName("Critère 4 : bandeau « consentement non recueilli » ; l'enregistrement stocke date, version du texte et utilisateur, et le bandeau disparaît")
    void critere4_consentement_enregistre_et_bandeau_disparait() {
        connecterSecretaire();
        String nom = Fixtures.nomUnique();
        PatientDetailPage fiche = creerPatientParEcran(nom, "Consent");
        UUID id = fiche.id();

        assertThat(fiche.bandeauConsentementAffiche()).isTrue();
        assertThat(fiche.etatConsentement()).isEqualTo("Consentement non recueilli");
        // avertissement NON bloquant : la fiche reste modifiable tant que le consentement manque
        assertThat(fiche.boutonModifierPresent()).isTrue();

        fiche.ouvrirDialogueConsentement();
        assertThat(fiche.brouillonAffiche()).as("le texte est présenté comme brouillon").isTrue();
        // sans la case cochée : refusé
        fiche.validerConsentement();
        attente().until(d -> fiche.erreurAccordAffichee());
        assertThat(Db.consentementCourant(id)).as("rien n'est stocké sans accord").isNull();

        fiche.cocherAccord();
        fiche.validerConsentement();
        fiche.attendreConsentementRecueilli();

        assertThat(fiche.bandeauConsentementAffiche()).isFalse();
        assertThat(fiche.etatConsentement()).startsWith("Consentement recueilli le ").contains("par Secrétaire Démo");
        // stockage : version du texte, utilisateur, pas de retrait
        String ligne = Db.consentementCourant(id);
        assertThat(ligne).isEqualTo("2026-11-BROUILLON|" + Db.idUtilisateur(Config.SECRETAIRE_A) + "|false");
        // la liste n'affiche plus la pastille « sans consentement » pour cette fiche
        new PatientsListePage(driver).ouvrir().rechercher(nom).attendreNombreLignes(1);
        assertThat(new PatientsListePage(driver).nombrePastillesSansConsentement()).isZero();
    }

    @Test
    @DisplayName("Critère 4 (retrait) : retirer le consentement le marque retiré (historique conservé) et le bandeau réapparaît ; un patient au consentement déjà retiré (P14) l'affiche")
    void critere4_retrait_du_consentement() {
        connecterKine();
        PatientDetailPage p14 = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P14"));
        assertThat(p14.bandeauConsentementAffiche()).as("P14 a un consentement retiré : le bandeau est affiché").isTrue();
        assertThat(p14.boutonRetirerConsentementPresent()).isFalse();

        String nom = Fixtures.nomUnique();
        PatientDetailPage fiche = creerPatientParEcran(nom, "Retrait");
        UUID id = fiche.id();
        fiche.ouvrirDialogueConsentement().cocherAccord();
        fiche.validerConsentement();
        fiche.attendreConsentementRecueilli();

        fiche.ouvrirDialogueRetrait();
        fiche.validerConsentement(); // même bouton « valider » du dialogue
        fiche.attendreConsentementRetire();
        assertThat(Db.consentementCourant(id)).endsWith("|true");
        // on peut ré-enregistrer un consentement : nouvelle ligne, l'ancienne reste
        fiche.ouvrirDialogueConsentement().cocherAccord();
        fiche.validerConsentement();
        fiche.attendreConsentementRecueilli();
        assertThat(Db.consentementCourant(id)).endsWith("|false");
    }

    @Test
    @DisplayName("Critère 4 (retrait, libellé) : après retrait, la fiche indique « Consentement retiré le <date> » (et non « non recueilli »)")
    void critere4_retrait_libelle_retire_le() {
        connecterKine();
        PatientDetailPage p14 = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P14"));
        assertThat(p14.etatConsentement()).startsWith("Consentement retiré le ");
    }

    // ---------------------------------------------------------------- critère 5 et 9 : doublons

    @Test
    @DisplayName("Critère 5 : numéro de pièce déjà présent, avertissement proposant d'ouvrir la fiche existante ; « créer quand même » possible")
    void critere5_doublon_piece_avertissement() {
        connecterSecretaire();
        // pièce de la démo : P01 a le CIN 00000001
        PatientFormulairePage form = new PatientFormulairePage(driver).ouvrirCreation()
                .nom(Fixtures.nomUnique()).prenom("Doublon").telephone("00 000 996").typePiece("CIN").numeroPiece("00000001");
        form.enregistrer();
        form.attendreDoublon();
        assertThat(form.doublonChampAffiche("PIECE")).isTrue();
        assertThat(form.doublonChampAffiche("AFFILIATION")).isFalse();
        assertThat(form.nombreFichesExistantes()).isEqualTo(1);
        PatientDetailPage existante = form.ouvrirFicheExistante(Fixtures.idDemo("P01"));
        assertThat(existante.nomComplet()).isEqualTo("Fictif Amel");

        // créer quand même avec une pièce neuve : d'abord un premier patient, puis un doublon confirmé
        String piece = Fixtures.pieceUnique();
        String nom1 = Fixtures.nomUnique();
        new PatientFormulairePage(driver).ouvrirCreation().nom(nom1).prenom("Un").telephone("00 000 995").typePiece("CIN").numeroPiece(piece)
                .enregistrerEtAttendreFiche();
        PatientFormulairePage second = new PatientFormulairePage(driver).ouvrirCreation()
                .nom(Fixtures.nomUnique()).prenom("Deux").telephone("00 000 994").typePiece("CIN").numeroPiece(piece);
        second.enregistrer();
        second.attendreDoublon();
        assertThat(second.doublonChampAffiche("PIECE")).isTrue();
        PatientDetailPage cree = second.confirmerDoublon();
        assertThat(cree.nomComplet()).endsWith(" Deux");
    }

    @Test
    @DisplayName("Critère 5 (cas de contrôle) : un CIN et un passeport de même valeur ne sont pas des doublons")
    void critere5_cin_et_passeport_meme_valeur_pas_doublon() {
        connecterSecretaire();
        String valeur = Fixtures.pieceUnique();
        new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Cin").telephone("00 000 993")
                .typePiece("CIN").numeroPiece(valeur).enregistrerEtAttendreFiche();
        PatientDetailPage p = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Passeport")
                .telephone("00 000 992").typePiece("PASSEPORT").numeroPiece(valeur).enregistrerEtAttendreFiche();
        assertThat(p.ficheAffichee()).isTrue();
    }

    @Test
    @DisplayName("Critère 9 : deux ayants droit de même affiliation, pas d'avertissement d'affiliation ; il reste pour un assuré principal et pour la pièce")
    void critere9_ayants_droit_meme_affiliation() {
        connecterSecretaire();
        // P01, P02, P03 partagent l'affiliation 99000001
        PatientDetailPage ayantDroit = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Ayant")
                .telephone("00 000 991").affiliation("99000001").typeAssure("AYANT_DROIT").enregistrerEtAttendreFiche();
        assertThat(ayantDroit.blocCnamAffiche()).isTrue();
        assertThat(ayantDroit.affiliation()).isEqualTo("99000001");

        // assuré principal avec la même affiliation : l'avertissement AFFILIATION reste affiché
        PatientFormulairePage principal = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Principal")
                .telephone("00 000 990").affiliation("99000001").typeAssure("ASSURE_PRINCIPAL");
        principal.enregistrer();
        principal.attendreDoublon();
        assertThat(principal.doublonChampAffiche("AFFILIATION")).isTrue();
        principal.annulerDoublon();

        // ayant droit avec la même PIÈCE que P01 : l'avertissement PIECE reste, pas AFFILIATION
        PatientFormulairePage meme = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Piece")
                .telephone("00 000 989").typePiece("CIN").numeroPiece("00000001").affiliation("99000001").typeAssure("AYANT_DROIT");
        meme.enregistrer();
        meme.attendreDoublon();
        assertThat(meme.doublonChampAffiche("PIECE")).isTrue();
        assertThat(meme.doublonChampAffiche("AFFILIATION")).isFalse();
    }

    // ---------------------------------------------------------------- critère 6 : audit

    @Test
    @DisplayName("Critère 6 : consulter une fiche journalise READ_PATIENT, la modifier journalise UPDATE_PATIENT")
    void critere6_audit_lecture_et_modification() {
        connecterSecretaire();
        String nom = Fixtures.nomUnique();
        PatientDetailPage fiche = creerPatientParEcran(nom, "Audit");
        UUID id = fiche.id();

        long lecturesAvant = Db.compterAuditPatient("READ_PATIENT", id);
        new PatientDetailPage(driver).ouvrir(id);
        attente().until(d -> Db.compterAuditPatient("READ_PATIENT", id) > lecturesAvant);

        PatientFormulairePage form = new PatientDetailPage(driver).modifier();
        form.telephone("00 000 123").enregistrerEtAttendreFiche();
        assertThat(Db.compterAuditPatient("UPDATE_PATIENT", id)).isEqualTo(1);
    }

    // ---------------------------------------------------------------- critère 7 : chiffrement

    @Test
    @DisplayName("Critère 7 : numéro de pièce et d'affiliation chiffrés au repos ; affiliation absente = colonne vide sans erreur")
    void critere7_chiffrement_au_repos() {
        connecterSecretaire();
        String piece = Fixtures.pieceUnique();
        String affiliation = "98" + Fixtures.pieceUnique().substring(2); // unique : rejouable sans avertissement de doublon
        String nom = Fixtures.nomUnique();
        PatientDetailPage avec = new PatientFormulairePage(driver).ouvrirCreation().nom(nom).prenom("Chiffre").telephone("00 000 988")
                .typePiece("CIN").numeroPiece(piece).affiliation(affiliation).typeAssure("ASSURE_PRINCIPAL").enregistrerEtAttendreFiche();
        UUID id = avec.id();
        assertThat(avec.piece()).contains(piece); // l'écran déchiffre
        assertThat(Db.numeroPieceChiffre(id)).isNotBlank().doesNotContain(piece);
        assertThat(Db.numeroAffiliationChiffre(id)).isNotBlank().doesNotContain(affiliation);

        PatientDetailPage sans = creerPatientParEcran(Fixtures.nomUnique(), "SansAffiliation");
        assertThat(Db.numeroAffiliationChiffre(sans.id())).isNull();
        assertThat(sans.ficheAffichee()).isTrue();
    }

    // ---------------------------------------------------------------- critère 8

    @Test
    @DisplayName("Critère 8 : fiche ayant droit avec affiliation, le libellé indique « par défaut (repris dans les nouvelles PEC) »")
    void critere8_libelle_affiliation_par_defaut() {
        connecterSecretaire();
        PatientDetailPage p02 = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P02"));
        assertThat(p02.libelleAffiliationParDefaut()).contains("par défaut (repris dans les nouvelles PEC)");
        assertThat(p02.affiliation()).isEqualTo("99000001");
    }

    // ---------------------------------------------------------------- critères 12, 13

    @Test
    @DisplayName("Critère 12 : type de pièce « passeport » et numéro enregistrés ; sans type ni numéro l'enregistrement reste possible")
    void critere12_passeport_et_absence_de_piece() {
        connecterSecretaire();
        String piece = "XQ" + Fixtures.pieceUnique().substring(2);
        PatientDetailPage p = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Passeport")
                .telephone("00 000 987").typePiece("PASSEPORT").numeroPiece(piece).enregistrerEtAttendreFiche();
        assertThat(p.piece()).contains("Passeport").contains(piece);
        // le « sans pièce » est couvert par la création minimale du critère 1 ; ici : type choisi sans numéro est refusé (erreur)
        PatientFormulairePage form = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("TypeSeul")
                .telephone("00 000 986").typePiece("CIN");
        form.enregistrer();
        attente().until(d -> form.erreurChampAffichee("numeroPiece") || form.erreurGeneraleAffichee() || form.erreurChampAffichee("typePiece"));
        assertThat(form.chemin()).isEqualTo("/patients/nouveau");
    }

    @Test
    @DisplayName("Critère 13 : médecin prescripteur et pathologie enregistrés et affichés ; l'indicateur « incomplet » disparaît quand pièce et prescripteur/pathologie sont là")
    void critere13_prescripteur_pathologie() {
        connecterSecretaire();
        PatientDetailPage p = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("Clinique")
                .telephone("00 000 985").medecin("Dr Imaginaire").pathologie("lombalgie (exemple)").enregistrerEtAttendreFiche();
        assertThat(p.medecin()).isEqualTo("Dr Imaginaire");
        assertThat(p.pathologie()).isEqualTo("lombalgie (exemple)");
        assertThat(p.champsManquants()).containsExactly("Pièce d'identité");

        PatientFormulairePage form = p.modifier();
        PatientDetailPage complet = form.typePiece("CIN").numeroPiece(Fixtures.pieceUnique()).enregistrerEtAttendreFiche();
        assertThat(complet.bandeauIncompleteAffiche()).as("fiche complète : plus d'indicateur").isFalse();
    }

    // ---------------------------------------------------------------- modification

    @Test
    @DisplayName("Modification : le formulaire est prérempli et les changements sont affichés ; une modification concurrente est refusée (conflit de version)")
    void modification_et_conflit_de_version() {
        connecterSecretaire();
        String nom = Fixtures.nomUnique();
        PatientDetailPage fiche = creerPatientParEcran(nom, "Modif");
        UUID id = fiche.id();

        PatientFormulairePage form = fiche.modifier();
        assertThat(form.valeurNom()).isEqualTo(nom);
        assertThat(form.titre()).isEqualTo("Modifier la fiche patient");

        // second utilisateur (autre navigateur) ouvre la même fiche en modification
        WebDriver autre = nouveauNavigateur();
        new ConnexionPage(autre).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        PatientFormulairePage formAutre = new PatientDetailPage(autre).ouvrir(id).modifier();

        PatientDetailPage apres = form.telephone("00 000 321").adresse("12 rue Imaginaire").enregistrerEtAttendreFiche();
        assertThat(apres.telephone()).isEqualTo("00 000 321");

        formAutre.telephone("00 000 654");
        formAutre.enregistrer();
        attente(autre).until(d -> formAutre.erreurGeneraleAffichee() || !autre.findElements(org.openqa.selenium.By.cssSelector("[data-testid='formulaire-conflit']")).isEmpty());
        assertThat(autre.findElements(org.openqa.selenium.By.cssSelector("[data-testid='formulaire-conflit']"))).as("message de conflit").isNotEmpty();
        assertThat(new PatientDetailPage(driver).ouvrir(id).telephone()).as("la première modification est conservée").isEqualTo("00 000 321");
    }

    // ---------------------------------------------------------------- archivage

    @Test
    @DisplayName("Archivage : un patient archivé disparaît de la recherche et sa fiche devient introuvable (pas d'endpoint d'archivage en S2 : archive_le posé en SQL) ; P19 de la démo est archivé")
    void archivage_patient_archive_introuvable() {
        connecterSecretaire();
        String nom = Fixtures.nomUnique();
        UUID id = creerPatientParEcran(nom, "Archive").id();
        new PatientsListePage(driver).ouvrir().rechercher(nom).attendreNombreLignes(1);

        Db.archiverPatient(id);

        new PatientsListePage(driver).ouvrir().rechercher(nom).attendreNombreLignes(0);
        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(id);
        assertThat(fiche.introuvableAffiche()).isTrue();
        assertThat(fiche.messageIntrouvable()).isEqualTo("Élément introuvable.");

        // P19 (Fictif Rafik) est archivé dans le jeu de démonstration
        assertThat(new PatientsListePage(driver).ouvrir().rechercher("Rafik").attendreNombreLignes(0).messageVideAffiche()).isTrue();
        assertThat(new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P19")).introuvableAffiche()).isTrue();
        // le consentement d'un archivé n'est plus modifiable
        ApiClient api = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        assertThat(api.ecrire("POST", "/api/v1/patients/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).statut()).isEqualTo(404);
    }

    // ---------------------------------------------------------------- rôles : secrétaire et kiné

    @Test
    @DisplayName("Droits : la secrétaire écrit patients et consentements (H11) mais n'a ni le journal d'accès ni le lien « Qui a consulté ce dossier » ; le kiné les a")
    void droits_secretaire_versus_kine() {
        connecterSecretaire();
        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P01"));
        assertThat(fiche.boutonModifierPresent()).isTrue();
        assertThat(fiche.lienJournalPresent()).as("lien journal pour la secrétaire").isFalse();
        // accès direct à /audit : retour à la page d'arrivée (l'agenda depuis S3)
        fiche.ouvrirUrl("/audit");
        attente().until(d -> fiche.chemin().equals("/") || fiche.chemin().startsWith("/agenda"));
        // API : 403 sur le journal, nom du patient jamais divulgué
        ApiClient sec = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        ApiClient.Reponse r = sec.get("/api/v1/audit-logs");
        assertThat(r.statut()).isEqualTo(403);
        assertThat(r.corps()).doesNotContain("Fictif");
        assertThat(sec.get("/api/v1/patients/" + Fixtures.idDemo("P01")).statut()).isEqualTo(200);

        // le kiné voit le lien du journal
        WebDriver autre = nouveauNavigateur();
        new ConnexionPage(autre).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        assertThat(new PatientDetailPage(autre).ouvrir(Fixtures.idDemo("P01")).lienJournalPresent()).isTrue();
    }

    @Test
    @DisplayName("Sans session : /patients redirige vers la connexion et l'API répond 401")
    void sans_session_acces_refuse() {
        new PatientsListePage(driver).ouvrirUrl("/patients");
        attente().until(d -> new PatientsListePage(driver).chemin().startsWith("/connexion"));
        assertThat(new ApiClient().get("/api/v1/patients").statut()).isEqualTo(401);
    }
}
