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

    /**
     * R2 amendée (ADR-026) : les entités du paquet {@code referentiel} (référentiels globaux publics, hors cabinet) sont dispensées de
     * {@code @TenantId} ; elles sont protégées par R10 (lecture seule : @Immutable, repository Repository + find*, SELECT seul en SQL).
     */
    static final Set<String> PAQUETS_REFERENTIELS_DISPENSES = Set.of("tn.kine.referentiel..");

    static final String PAQUET_SQL_AUTORISE = "tn.kine.commun.numerotation..";
    static final String BASE_CONVERTERS = "tn.kine.commun.crypto.ChampChiffreConverter";

    @ArchTest static final ArchRule r1_preauthorize_sur_chaque_methode_publique_de_controleur =
            ReglesArchitecture.preAuthorizeSurControleurs(CONTROLEURS_EXEMPTES);

    @ArchTest static final ArchRule r2_tenantid_sur_chaque_entite_metier =
            ReglesArchitecture.tenantIdSurEntites(ENTITES_SANS_TENANT, PAQUETS_REFERENTIELS_DISPENSES);

    @ArchTest static final ArchRule r3_aucune_requete_native_ni_jdbc_direct =
            ReglesArchitecture.aucuneRequeteNative(PAQUET_SQL_AUTORISE);

    @ArchTest static final ArchRule r4a_commun_ne_depend_d_aucun_module =
            ReglesArchitecture.communIndependantDesModules("tn.kine", ReglesArchitecture.MODULES);

    @ArchTest static final ArchRule r4b_un_module_n_utilise_que_le_service_des_autres =
            ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("tn.kine", ReglesArchitecture.MODULES,
                    // ADR-031 amendement v0.3 (S7a T6) : la déclaration réutilise TELS QUELS les deux DTO de document de la facturation (facture CNAM et mémoire de séances) : l'impression
                    // en lot est ainsi identique, champ pour champ, à la lecture individuelle. Aucune autre classe interne d'un autre module n'est tolérée.
                    Set.of("tn.kine.facturation.api.FacturePecDto", "tn.kine.facturation.api.MemoireSeancesDto"),
                    // la tolérance ne vaut QUE pour l'origine nommée : un autre module qui utilise ces DTO reste refusé
                    "tn.kine.declaration.api");

    @ArchTest static final ArchRule r4c_pas_de_cycle_entre_paquets = ReglesArchitecture.paquetsSansCycle("tn.kine");

    @ArchTest static final ArchRule r5a_convert_sur_membre_vise_un_champ_chiffre =
            ReglesArchitecture.convertLimiteAuxChampsChiffres(BASE_CONVERTERS);

    @ArchTest static final ArchRule r5b_convert_sur_classe_vise_un_champ_chiffre =
            ReglesArchitecture.convertDeClasseLimiteAuxChampsChiffres(BASE_CONVERTERS);

    @ArchTest static final ArchRule r5c_tout_converter_est_un_champ_chiffre_sans_autoapply =
            ReglesArchitecture.convertersSontDesChampsChiffres(BASE_CONVERTERS);

    @ArchTest static final ArchRule r6_repositories_sans_acces_generique =
            ReglesArchitecture.repositoriesSansAccesGenerique("tn.kine.utilisateur.domain..", "tn.kine.audit.domain..", "tn.kine.patient.domain..",
                    "tn.kine.rendezvous.domain..", "tn.kine.referentiel.domain..", "tn.kine.priseencharge.domain..", "tn.kine.facturation.domain..", "tn.kine.premierspas..", "tn.kine.declaration.domain..");

    /** R10 (ADR-026, plan S4) : le référentiel est en lecture seule (entités @Immutable, Repository + find*, aucun @Modifying). */
    @ArchTest static final ArchRule r10_referentiel_en_lecture_seule = ReglesArchitecture.referentielEnLectureSeule("tn.kine.referentiel..");

    @ArchTest static final ArchRule r7_chemins_d_ecriture_de_demo_reserves_au_paquet_demo =
            ReglesArchitecture.cheminsDemoReserves("tn.kine.demo..", "tn.kine.audit.service.AuditAmorcageDemo",
                    "tn.kine.utilisateur.service.UtilisateurDemo", "tn.kine.patient.service.PatientDemo", "tn.kine.rendezvous.service.AgendaDemo", "tn.kine.priseencharge.service.PecDemo",
                    "tn.kine.facturation.service.EncaissementDemo");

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

    // Règles propres à S4 (plan S4 test 26)

    /** S4 : rendez-vous ne dépend ni de la PEC ni du référentiel (les ports ControleAccord et ResumesPec sont définis côté rendez-vous). */
    @ArchTest static final ArchRule rendezvous_ne_depend_ni_de_priseencharge_ni_de_referentiel = noClasses()
            .that().resideInAPackage("tn.kine.rendezvous..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.priseencharge..", "tn.kine.referentiel..");

    /** S4 : la PEC ne touche ni repository ni entité de rendez-vous, patient ou référentiel : seulement leurs services (ports). */
    @ArchTest static final ArchRule priseencharge_ne_touche_aucun_repository_ni_entite_d_un_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.priseencharge..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.rendezvous.domain..", "tn.kine.patient.domain..", "tn.kine.referentiel.domain..",
                    "tn.kine.utilisateur.domain..", "tn.kine.audit.domain..", "tn.kine.cabinet.domain..");

    /**
     * S4-17 (amendé par S7a T5, ADR-032 H7a-2) : REMBOURSEE n'est référencé que par l'énumération StatutCycle elle-même (S7a ne marque JAMAIS REMBOURSEE : H7a-3, lot 3) ; DEPOSEE n'est
     * référencé que par StatutCycle et par la méthode de domaine {@code PriseEnCharge.deposer}, la SEULE qui le pose (la migration SQL mise à part).
     */
    @ArchTest static final ArchRule remboursee_n_est_reference_que_par_statutcycle =
            ReglesArchitecture.constantesReservees("tn.kine.priseencharge.domain.StatutCycle", Set.of("REMBOURSEE"));

    @ArchTest static final ArchRule deposee_n_est_reference_que_par_statutcycle_et_priseencharge_deposer =
            ReglesArchitecture.constantesReservees("tn.kine.priseencharge.domain.StatutCycle", Set.of("DEPOSEE"), Set.of("tn.kine.priseencharge.domain.PriseEnCharge.deposer"));

    /** S7a T5 : {@code PriseEnCharge.deposer} n'est appelée que par {@code PecPourDeclaration} ; {@code marquerDeposees} que par le service des transitions de la déclaration. */
    @ArchTest static final ArchRule s7a_priseencharge_deposer_n_est_appelee_que_par_pecpourdeclaration =
            ReglesArchitecture.seulsAppelants("tn.kine.priseencharge.domain.PriseEnCharge", "deposer", Set.of("tn.kine.priseencharge.service.PecPourDeclaration"));

    @ArchTest static final ArchRule s7a_marquerdeposees_n_est_appelee_que_par_transitionsdeclarationservice =
            ReglesArchitecture.seulsAppelants("tn.kine.priseencharge.service.PecPourDeclaration", "marquerDeposees",
                    Set.of("tn.kine.declaration.service.TransitionsDeclarationService"));

    /** Ordre des verrous (ADR-024 amendé) : praticien, PEC, rendez-vous. La PEC ne prend JAMAIS le verrou praticien. Règle directe, NON transitive (voir jamaisAppeler) : VerrouPecPraticienTest la complète. */
    @ArchTest static final ArchRule priseencharge_n_appelle_jamais_praticiens_verrouiller = ReglesArchitecture.jamaisAppeler("tn.kine.priseencharge..",
            "tn.kine.utilisateur.service.Praticiens", "verrouiller", "java.util.UUID", "java.util.UUID");

    @ArchTest static final ArchRule r9_controleaccord_n_est_implemente_que_par_controleaccordpec =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.rendezvous.service.ControleAccord", "tn.kine.priseencharge.service.ControleAccordPec");

    @ArchTest static final ArchRule r9_resumespec_n_est_implemente_que_par_resumespecagenda =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.rendezvous.service.ResumesPec", "tn.kine.priseencharge.service.ResumesPecAgenda");

    @ArchTest static final ArchRule r9_encaissementsseances_n_est_implemente_que_par_encaissementsseancesfacturation =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.rendezvous.service.EncaissementsSeances", "tn.kine.facturation.service.EncaissementsSeancesFacturation");

    @ArchTest static final ArchRule r9_gardestatutseance_n_est_implemente_que_par_gardestatutseancefacturation =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.rendezvous.service.GardeStatutSeance", "tn.kine.facturation.service.GardeStatutSeanceFacturation");

    /**
     * S6b (ADR-029 point 6, plan 3.3) : la génération et l'avoir d'une facture CNAM ne prennent NI le verrou d'une créance NI celui d'un praticien : le verrou de la PEC
     * est LE point de sérialisation (praticien, PEC, rendez-vous, facture, compteur). Règle directe, non transitive : les courses de GardeFacturePecConcurrenceTest la complètent.
     */
    @ArchTest static final ArchRule s6b_facturepecservice_ne_prend_aucun_verrou_de_creance = noClasses()
            .that().haveFullyQualifiedName("tn.kine.facturation.service.FacturePecService")
            .should().callMethod(tn.kine.facturation.domain.EncaissementRepository.class, "findByIdForUpdate", java.util.UUID.class, java.util.UUID.class);

    /** S6b T4 (ADR-029 point 6) : le port de réouverture d'une PEC facturée n'a qu'UNE implémentation, dans la facturation. */
    @ArchTest static final ArchRule r9_gardepecfacturee_n_est_implemente_que_par_gardepecfactureefacturation =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.priseencharge.service.GardePecFacturee", "tn.kine.facturation.service.GardePecFactureeFacturation");

    /** S6b (ADR-029 point 1) : la base de la facture CNAM est un port à UNE implémentation (BaseFacturePartCnam, choisie par un seul @Bean). */
    @ArchTest static final ArchRule r9_basefacturepec_n_est_implemente_que_par_basefacturepartcnam =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.facturation.service.BaseFacturePec", "tn.kine.facturation.service.BaseFacturePartCnam");


    // Règles propres à S7a (plan S7a 6 : modules, ports, ordre des verrous)

    /** S7a : la facturation et la PEC ne connaissent PAS la déclaration : elles définissent des ports (DeclarationDeFacture, FacturesPourDeclaration, PecPourDeclaration) que la déclaration implémente ou consomme. */
    @ArchTest static final ArchRule s7a_facturation_et_priseencharge_n_importent_rien_de_declaration = noClasses()
            .that().resideInAnyPackage("tn.kine.facturation..", "tn.kine.priseencharge..")
            .should().dependOnClassesThat().resideInAPackage("tn.kine.declaration..");

    /** S7a (ADR-031 point 7, R9) : le port de garde d'avoir n'a qu'UNE implémentation. */
    @ArchTest static final ArchRule r9_declarationdefacture_n_est_implemente_que_par_declarationdefactureimpl =
            ReglesArchitecture.uneSeuleImplementation("tn.kine.facturation.service.DeclarationDeFacture", "tn.kine.declaration.service.DeclarationDeFactureImpl");

    /** S7a (plan 6) : la déclaration n'utilise de la facturation que ses deux ports (lecture et garde), de la PEC que son port de lecture et de verrou. */
    @ArchTest static final ArchRule s7a_declaration_n_utilise_de_facturation_que_ses_deux_ports = ReglesArchitecture.uniquementCesClassesDuPaquet(
            "tn.kine.declaration..", "tn.kine.facturation..", "tn.kine.facturation.service.FacturesPourDeclaration", "tn.kine.facturation.service.DeclarationDeFacture",
            // T6 : les types de DOCUMENT (vues publiques et DTO de la facture CNAM et du mémoire) que les ports rendent et que la route d'impression en lot réutilise tels quels
            "tn.kine.facturation.service.VuesFacturePec", "tn.kine.facturation.api.FacturePecDto", "tn.kine.facturation.api.MemoireSeancesDto");

    @ArchTest static final ArchRule s7a_declaration_n_utilise_de_priseencharge_que_pecpourdeclaration = ReglesArchitecture.uniquementCesClassesDuPaquet(
            "tn.kine.declaration..", "tn.kine.priseencharge..", "tn.kine.priseencharge.service.PecPourDeclaration");

    /** S7a (plan 6) : PecPourDeclaration (verrou de PEC par lot) n'est utilisée que par le service de la déclaration. */
    @ArchTest static final ArchRule s7a_pecpourdeclaration_n_est_utilisee_que_par_declaration_service = noClasses()
            .that().resideOutsideOfPackages("tn.kine.declaration.service..", "tn.kine.priseencharge.service..")
            .should().dependOnClassesThat().haveFullyQualifiedName("tn.kine.priseencharge.service.PecPourDeclaration");

    /** S7a : la déclaration ne prend JAMAIS le verrou praticien (ordre global : praticien, PEC, rendez-vous, encaissement, déclaration, compteur). */
    @ArchTest static final ArchRule s7a_declaration_n_appelle_jamais_praticiens_verrouiller = ReglesArchitecture.jamaisAppeler("tn.kine.declaration..",
            "tn.kine.utilisateur.service.Praticiens", "verrouiller", "java.util.UUID", "java.util.UUID");

    /** S7a : la déclaration ne touche aucun repository ni entité d'un autre module (R4b l'impose aussi) : seulement les services et ports. */
    @ArchTest static final ArchRule s7a_declaration_ne_touche_aucun_domaine_d_un_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.declaration..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.facturation.domain..", "tn.kine.priseencharge.domain..", "tn.kine.patient..",
                    "tn.kine.rendezvous..", "tn.kine.cabinet.domain..", "tn.kine.utilisateur.domain..", "tn.kine.audit.domain..", "tn.kine.referentiel.domain..");

    // Règles propres à S3b (plan test 5, ADR-027)

    /** S3b : le repository des jours fériés autorise un delete ciblé (cabinet.domain n'est pas sous R6) mais jamais l'accès générique (findById, findAll, deleteAll). */
    @ArchTest static final ArchRule jourferierepository_n_etend_ni_crudrepository_ni_jparepository = noClasses()
            .that().haveFullyQualifiedName("tn.kine.cabinet.domain.JourFerieRepository")
            .should().beAssignableTo(org.springframework.data.repository.CrudRepository.class)
            .orShould().beAssignableTo(org.springframework.data.jpa.repository.JpaRepository.class);

    // Règles propres à S6a (plan v0.2 : T1)

    /** ADR-009 : aucun double, float ni BigDecimal dans la facturation, les montants et la numérotation. */
    @ArchTest static final ArchRule s6a_aucun_type_decimal_dans_facturation_montant_et_numerotation =
            ReglesArchitecture.aucunTypeDecimal("tn.kine.facturation..", "tn.kine.commun.montant..", "tn.kine.commun.numerotation..", "tn.kine.declaration..");

    /** ADR-016 : Numerotation est la SEULE classe du code qui parle SQL directement (requête paramétrée avec cabinet_id). */
    @Test
    void s6a_la_seule_classe_de_production_qui_utilise_jdbc_est_numerotation() {
        var classes = new com.tngtech.archunit.core.importer.ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("tn.kine");
        ReglesArchitecture.seuleClasseUtilisantJdbc("tn.kine.commun.numerotation.Numerotation").check(classes);
        var utilisatrices = classes.stream().filter(ReglesArchitecture::utiliseJdbc).map(com.tngtech.archunit.core.domain.JavaClass::getName).toList();
        assertThat(utilisatrices).containsExactly("tn.kine.commun.numerotation.Numerotation");
    }

    /** Ordre des verrous (plan S6a 3.7) : la facturation ne prend JAMAIS le verrou praticien (règle directe, non transitive : EncaissementConcurrenceTest la complète). */
    @ArchTest static final ArchRule s6a_facturation_n_appelle_jamais_praticiens_verrouiller = ReglesArchitecture.jamaisAppeler("tn.kine.facturation..",
            "tn.kine.utilisateur.service.Praticiens", "verrouiller", "java.util.UUID", "java.util.UUID");

    /** Ordre des verrous : seul PecLecture verrouille une PEC depuis la facturation ; rien d'autre du module priseencharge n'est utilisé (PecLecture ne prend jamais le verrou praticien). */
    @ArchTest static final ArchRule s6a_facturation_n_utilise_du_module_priseencharge_que_peclecture = ReglesArchitecture.uniquementCesClassesDuPaquet(
            "tn.kine.facturation..", "tn.kine.priseencharge..", "tn.kine.priseencharge.service.PecLecture", "tn.kine.priseencharge.service.GardePecFacturee");

    /** La PEC n'appelle jamais la facturation (le sens des dépendances va de facturation vers priseencharge). */
    @ArchTest static final ArchRule s6a_priseencharge_ne_depend_pas_de_facturation = noClasses()
            .that().resideInAPackage("tn.kine.priseencharge..").should().dependOnClassesThat().resideInAPackage("tn.kine.facturation..");

    /** Le rendez-vous ne dépend pas de la facturation : il définit des ports (GardeStatutSeance) que la facturation implémente. */
    @ArchTest static final ArchRule s6a_rendezvous_ne_depend_pas_de_facturation = noClasses()
            .that().resideInAPackage("tn.kine.rendezvous..").should().dependOnClassesThat().resideInAPackage("tn.kine.facturation..");

    /** La part CNAM d'un encaissement est un instantané : aucune écriture sur le rendez-vous ni sur la PEC depuis la facturation (ports de lecture seulement). */
    @ArchTest static final ArchRule s6a_facturation_ne_touche_aucun_domaine_d_un_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.facturation..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.rendezvous.domain..", "tn.kine.priseencharge.domain..", "tn.kine.patient.domain..",
                    "tn.kine.cabinet.domain..", "tn.kine.utilisateur.domain..", "tn.kine.audit.domain..");

    // Règles propres à S-UI-4a (plan S-UI section 7)

    /** Premiers pas : module de lecture transversale, tout en haut du graphe. Il ne comptabilise que par les services des autres modules (R4b) et personne ne dépend de lui. */
    @ArchTest static final ArchRule suia_personne_ne_depend_de_premierspas = noClasses()
            .that().resideOutsideOfPackage("tn.kine.premierspas..")
            .should().dependOnClassesThat().resideInAPackage("tn.kine.premierspas..");

    /** Premiers pas : jamais de repository ni d'entité d'un autre module, seulement les petits services de présence (une question booléenne par module). */
    @ArchTest static final ArchRule suia_premierspas_ne_touche_aucun_domaine_d_un_autre_module = noClasses()
            .that().resideInAPackage("tn.kine.premierspas..")
            .should().dependOnClassesThat().resideInAnyPackage("tn.kine.patient.domain..", "tn.kine.rendezvous.domain..", "tn.kine.priseencharge.domain..",
                    "tn.kine.facturation.domain..", "tn.kine.cabinet.domain..", "tn.kine.utilisateur.domain..");

    /** Premiers pas : le masquage est une préférence d'affichage, jamais au journal d'audit (décision à confirmer par le reviewer). */
    @ArchTest static final ArchRule suia_premierspas_n_utilise_pas_le_journal = noClasses()
            .that().resideInAPackage("tn.kine.premierspas..").should().dependOnClassesThat().resideInAPackage("tn.kine.audit..");

    @ArchTest static final ArchRule pas_d_entite_dans_les_dto = noClasses().that().resideInAPackage("..api..")
            .should().dependOnClassesThat().areAnnotatedWith(jakarta.persistence.Entity.class);

    /** Garde contre une règle vide par erreur (mauvais paquet analysé) : les contrôleurs de production sont bien vus. */
    @Test
    void les_controleurs_de_production_sont_bien_analyses() {
        var classes = new com.tngtech.archunit.core.importer.ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("tn.kine");
        long n = classes.stream().filter(c -> c.isAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)).count();
        assertThat(n).isGreaterThanOrEqualTo(12); // + Referentiel, Pec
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
