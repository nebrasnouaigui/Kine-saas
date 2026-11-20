package tn.kine;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tn.kine.archi.ReglesArchitecture;

/**
 * Règles ADR-001, ADR-002, ADR-008, ADR-021 (dette B1 / M-7, A-6b) appliquées au code de production. Chaque fabrique de règle est
 * prouvée capable d'échouer par {@code tn.kine.archi.ReglesArchitectureNegativesTest} (classes fictives en violation).
 */
@AnalyzeClasses(packages = "tn.kine", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    /** R1 : contrôleurs dispensés de @PreAuthorize. AuthController : connexion publique ; déconnexion, moi et changement de mot de passe s'appuient sur l'authentification (SecurityConfig). ConfigController : GET /config public (ADR-008). */
    static final Set<String> CONTROLEURS_EXEMPTES = Set.of("tn.kine.utilisateur.api.AuthController", "tn.kine.commun.config.ConfigController");

    /**
     * R2 : entités sans @TenantId, justifiées (ADR-002). Cabinet : c'est le tenant lui-même. Utilisateur : la recherche par e-mail à la
     * connexion précède la connaissance du tenant ; tous ses accès passent par des méthodes filtrées par cabinet_id. AuditLog : cabinet_id
     * explicite imposé par la signature de AuditLogRecherche, journal en ajout seul (lecture hors requête pour le chargeur de démo).
     * Toute nouvelle entité métier DOIT porter @TenantId : ajouter une exception ici exige une justification et un ADR.
     */
    static final Set<String> ENTITES_SANS_TENANT = Set.of("tn.kine.cabinet.domain.Cabinet", "tn.kine.utilisateur.domain.Utilisateur",
            "tn.kine.audit.domain.AuditLog");

    static final String PAQUET_SQL_AUTORISE = "tn.kine.commun.numerotation..";
    static final String BASE_CONVERTERS = "tn.kine.commun.crypto.ChampChiffreConverter";

    @ArchTest static final ArchRule r1_preauthorize_sur_chaque_methode_publique_de_controleur =
            ReglesArchitecture.preAuthorizeSurControleurs(CONTROLEURS_EXEMPTES);

    @ArchTest static final ArchRule r2_tenantid_sur_chaque_entite_metier =
            ReglesArchitecture.tenantIdSurEntites(ENTITES_SANS_TENANT);

    @ArchTest static final ArchRule r3_aucune_requete_native_ni_jdbc_direct =
            ReglesArchitecture.aucuneRequeteNative(PAQUET_SQL_AUTORISE);

    @ArchTest static final ArchRule r4a_commun_ne_depend_d_aucun_module =
            ReglesArchitecture.communIndependantDesModules("tn.kine", ReglesArchitecture.MODULES);

    @ArchTest static final ArchRule r4b_un_module_n_utilise_que_le_service_des_autres =
            ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("tn.kine", ReglesArchitecture.MODULES);

    @ArchTest static final ArchRule r4c_pas_de_cycle_entre_paquets = ReglesArchitecture.paquetsSansCycle("tn.kine");

    @ArchTest static final ArchRule r5a_convert_sur_membre_vise_un_champ_chiffre =
            ReglesArchitecture.convertLimiteAuxChampsChiffres(BASE_CONVERTERS);

    @ArchTest static final ArchRule r5b_convert_sur_classe_vise_un_champ_chiffre =
            ReglesArchitecture.convertDeClasseLimiteAuxChampsChiffres(BASE_CONVERTERS);

    @ArchTest static final ArchRule r5c_tout_converter_est_un_champ_chiffre_sans_autoapply =
            ReglesArchitecture.convertersSontDesChampsChiffres(BASE_CONVERTERS);

    @ArchTest static final ArchRule r6_repositories_utilisateur_audit_patient_et_rendezvous_sans_acces_generique =
            ReglesArchitecture.repositoriesSansAccesGenerique("tn.kine.utilisateur.domain..", "tn.kine.audit.domain..", "tn.kine.patient.domain..",
                    "tn.kine.rendezvous.domain..");

    @ArchTest static final ArchRule r7_chemins_d_ecriture_de_demo_reserves_au_paquet_demo =
            ReglesArchitecture.cheminsDemoReserves("tn.kine.demo..", "tn.kine.audit.service.AuditAmorcageDemo",
                    "tn.kine.utilisateur.service.UtilisateurDemo", "tn.kine.patient.service.PatientDemo", "tn.kine.rendezvous.service.AgendaDemo");

    /** R8 (ADR-021) : seul commun.crypto touche AesGcmCipher ; tout le reste chiffre par un convertisseur de colonne. */
    @ArchTest static final ArchRule r8_seul_commun_crypto_utilise_aesgcmcipher =
            ReglesArchitecture.seulCePaquetUtilise("tn.kine.commun.crypto..", "tn.kine.commun.crypto.AesGcmCipher");

    /** R9 : le port NomsPatients du journal n'a qu'une implémentation, PatientNoms (l'ancienne implémentation par défaut est supprimée). */
    @ArchTest static final ArchRule r9_nomspatients_n_est_implemente_que_par_patientnoms =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.audit.service.NomsPatients", "tn.kine.patient.service.PatientNoms");

    // Règles propres à S1 (ADR-001) : dépendances précises entre les trois modules livrés.

    /** S3 : le port FuseauCabinet (implémenté par cabinet) supprime la dépendance audit -> cabinet ; cabinet -> audit.service devient possible. */
    @ArchTest static final ArchRule audit_ne_depend_ni_de_utilisateur_ni_de_cabinet = noClasses()
            .that().resideInAPackage("tn.kine.audit..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.utilisateur..", "tn.kine.cabinet..");

    /** S3 : cabinet ne dépend que de commun et du service d'audit (audit de UPDATE_CABINET_PARAMETRES) ; rien d'autre. */
    @ArchTest static final ArchRule cabinet_ne_depend_que_de_commun_et_de_audit_service = noClasses()
            .that().resideInAPackage("tn.kine.cabinet..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.utilisateur..", "tn.kine.patient..", "tn.kine.rendezvous..",
                    "tn.kine.audit.domain..", "tn.kine.audit.api..");

    /** S3 : le module rendez-vous ne lit aucune table ni aucun repository d'un autre module ; il passe par leurs services. */
    @ArchTest static final ArchRule rendezvous_ne_depend_d_aucun_repository_ni_domaine_d_un_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.rendezvous..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.utilisateur.domain..", "tn.kine.audit.domain..", "tn.kine.cabinet.domain..",
                    "tn.kine.patient.domain..");

    /** S3 : le port FuseauCabinet n'a qu'une implémentation (CabinetService), comme NomsPatients (R9). */
    @ArchTest static final ArchRule r9_fuseaucabinet_n_est_implemente_que_par_cabinetservice =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.audit.service.FuseauCabinet", "tn.kine.cabinet.service.CabinetService");

    @ArchTest static final ArchRule r9_praticiens_n_est_implemente_que_par_praticienservice =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.utilisateur.service.Praticiens", "tn.kine.utilisateur.service.PraticienService");

    /** S2 : le module patient ne lit aucune table d'un autre module ; il passe par leurs services (identité, audit, cabinet). */
    @ArchTest static final ArchRule patient_ne_depend_d_aucun_repository_ni_domaine_d_un_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.patient..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.utilisateur.domain..", "tn.kine.audit.domain..", "tn.kine.cabinet.domain..");

    @ArchTest static final ArchRule pas_d_entite_dans_les_dto = noClasses().that().resideInAPackage("..api..")
            .should().dependOnClassesThat().areAnnotatedWith(jakarta.persistence.Entity.class);

    /** Garde contre une règle vide par erreur (mauvais paquet analysé) : les contrôleurs de production sont bien vus. */
    @Test
    void les_controleurs_de_production_sont_bien_analyses() {
        var classes = new com.tngtech.archunit.core.importer.ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("tn.kine");
        long n = classes.stream().filter(c -> c.isAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)).count();
        assertThat(n).isGreaterThanOrEqualTo(10); // Audit, Auth, Config, Utilisateur, Patient, Consentement, Cabinet, Praticien, Serie, RendezVous
    }

    /** Une exception qui ne désigne plus rien est une règle affaiblie sans que personne le sache. */
    @Test
    void les_listes_d_exceptions_designent_des_classes_existantes() throws Exception {
        for (String nom : CONTROLEURS_EXEMPTES) assertThat(Class.forName(nom)).isNotNull();
        for (String nom : ENTITES_SANS_TENANT) {
            assertThat(Class.forName(nom).isAnnotationPresent(jakarta.persistence.Entity.class)).as(nom).isTrue();
        }
    }
}
