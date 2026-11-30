package tn.kine.archi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import archfictif.audit.domain.FixturesRepos;
import archfictif.commun.numerotation.AutoriseJdbc;
import archfictif.cyc.a.ClasseA;
import archfictif.cyc.b.ClasseB;
import archfictif.demo.ReserveAuDemo;
import archfictif.demo.UsageDemo;
import archfictif.horsdemo.UsageFautif;
import archfictif.enumres.Etat;
import archfictif.jpa.FixturesJpa;
import archfictif.jpa.FixturesJpaAutrePaquet;
import archfictif.jpa.FixturesNatif;
import archfictif.mod.alpha.service.AlphaServiceConforme;
import archfictif.mod.alpha.service.AlphaServiceFautif;
import archfictif.mod.beta.service.BetaService;
import archfictif.mod.commun.CommunConforme;
import archfictif.mod.commun.CommunFautif;
import archfictif.referentiel.FixturesReferentiel;
import archfictif.web.FixturesControleurs;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Preuve que chaque règle de {@link ReglesArchitecture} PEUT ÉCHOUER : classes fictives en violation (paquet {@code archfictif},
 * hors de {@code tn.kine} donc jamais chargées par Spring ni par JPA) et classes conformes qui doivent passer.
 */
class ReglesArchitectureNegativesTest {

    private static JavaClasses importer(Class<?>... classes) {
        return new ClassFileImporter().importClasses(classes);
    }

    private static void doitEchouer(ArchRule regle, JavaClasses classes, String... fragments) {
        assertThatThrownBy(() -> regle.check(classes)).isInstanceOf(AssertionError.class).satisfies(e -> {
            for (String f : fragments) assertThat(e.getMessage()).contains(f);
        });
    }

    private static void doitPasser(ArchRule regle, JavaClasses classes) {
        assertThatCode(() -> regle.check(classes)).doesNotThrowAnyException();
    }

    // R1

    @Test
    void r1_detecte_un_controleur_sans_preauthorize() {
        ArchRule regle = ReglesArchitecture.preAuthorizeSurControleurs(Set.of());
        doitEchouer(regle, importer(FixturesControleurs.SansPreAuthorize.class), "SansPreAuthorize.lire", "@PreAuthorize");
    }

    @Test
    void r1_detecte_une_seule_methode_oubliee() {
        ArchRule regle = ReglesArchitecture.preAuthorizeSurControleurs(Set.of());
        doitEchouer(regle, importer(FixturesControleurs.UneMethodeOubliee.class), "UneMethodeOubliee.b");
        assertThatThrownBy(() -> regle.check(importer(FixturesControleurs.UneMethodeOubliee.class)))
                .satisfies(e -> assertThat(e.getMessage()).doesNotContain("UneMethodeOubliee.a"));
    }

    @Test
    void r1_accepte_preauthorize_sur_methode_ou_sur_classe_et_les_exemptions_listees() {
        doitPasser(ReglesArchitecture.preAuthorizeSurControleurs(Set.of()),
                importer(FixturesControleurs.PreAuthorizeSurMethode.class, FixturesControleurs.PreAuthorizeSurClasse.class));
        doitPasser(ReglesArchitecture.preAuthorizeSurControleurs(Set.of(FixturesControleurs.Exemptee.class.getName())),
                importer(FixturesControleurs.Exemptee.class));
    }

    // R2

    @Test
    void r2_detecte_une_entite_sans_tenantid() {
        doitEchouer(ReglesArchitecture.tenantIdSurEntites(Set.of()), importer(FixturesJpa.SansTenant.class), "SansTenant", "@TenantId");
    }

    @Test
    void r2_accepte_une_entite_avec_tenantid_et_une_exception_listee() {
        doitPasser(ReglesArchitecture.tenantIdSurEntites(Set.of()), importer(FixturesJpa.AvecTenant.class));
        doitPasser(ReglesArchitecture.tenantIdSurEntites(Set.of(FixturesJpa.Exceptee.class.getName())), importer(FixturesJpa.Exceptee.class));
    }


    @Test
    void r2_amendee_accepte_une_entite_sans_tenantid_dans_un_paquet_dispense_et_la_refuse_ailleurs() {
        ArchRule regle = ReglesArchitecture.tenantIdSurEntites(Set.of(), Set.of("archfictif.referentiel.."));
        doitPasser(regle, importer(FixturesReferentiel.Conforme.class));
        doitEchouer(regle, importer(FixturesJpaAutrePaquet.HorsReferentiel.class), "HorsReferentiel", "@TenantId");
        doitEchouer(regle, importer(FixturesJpa.SansTenant.class), "SansTenant");
    }

    // R10 (ADR-026) : référentiel en lecture seule

    @Test
    void r10_accepte_une_entite_immutable_et_un_repository_en_lecture_seule() {
        ArchRule regle = ReglesArchitecture.referentielEnLectureSeule("archfictif.referentiel..");
        doitPasser(regle, importer(FixturesReferentiel.Conforme.class, FixturesReferentiel.RepoConforme.class));
    }

    @Test
    void r10_detecte_une_entite_non_immutable() {
        ArchRule regle = ReglesArchitecture.referentielEnLectureSeule("archfictif.referentiel..");
        doitEchouer(regle, importer(FixturesReferentiel.ModifiableFautive.class), "ModifiableFautive", "@Immutable");
    }

    @Test
    void r10_detecte_crudrepository_save_delete_modifying_et_methode_hors_find() {
        ArchRule regle = ReglesArchitecture.referentielEnLectureSeule("archfictif.referentiel..");
        doitEchouer(regle, importer(FixturesReferentiel.RepoCrud.class), "CrudRepository");
        doitEchouer(regle, importer(FixturesReferentiel.RepoAvecSave.class), "save");
        doitEchouer(regle, importer(FixturesReferentiel.RepoAvecDelete.class), "deleteByCode");
        doitEchouer(regle, importer(FixturesReferentiel.RepoAvecModifying.class), "findEtModifie", "@Modifying");
        doitEchouer(regle, importer(FixturesReferentiel.RepoMethodeNonFind.class), "compterTout");
    }

    // R3

    @Test
    void r3_detecte_une_requete_native_en_annotation() {
        doitEchouer(ReglesArchitecture.aucuneRequeteNative("archfictif.commun.numerotation.."), importer(FixturesNatif.RepoNatif.class),
                "RepoNatif.un", "native");
    }

    @Test
    void r3_detecte_createNativeQuery() {
        doitEchouer(ReglesArchitecture.aucuneRequeteNative("archfictif.commun.numerotation.."), importer(FixturesNatif.ServiceNativeQuery.class),
                "createNativeQuery");
    }

    @Test
    void r3_detecte_un_appel_a_jdbctemplate() {
        doitEchouer(ReglesArchitecture.aucuneRequeteNative("archfictif.commun.numerotation.."), importer(FixturesNatif.ServiceJdbc.class),
                "queryForList");
    }

    @Test
    void r3_accepte_jpql_le_simple_cablage_et_le_paquet_numerotation() {
        ArchRule regle = ReglesArchitecture.aucuneRequeteNative("archfictif.commun.numerotation..");
        doitPasser(regle, importer(FixturesNatif.RepoJpql.class, FixturesNatif.CablageSansAppel.class, FixturesNatif.Sobre.class));
        doitPasser(regle, importer(AutoriseJdbc.class));
    }

    @Test
    void r3_le_meme_code_hors_du_paquet_autorise_est_refuse() {
        doitEchouer(ReglesArchitecture.aucuneRequeteNative("tn.kine.commun.numerotation.."), importer(AutoriseJdbc.class), "queryForList");
    }

    // R4

    @Test
    void r4b_detecte_l_acces_au_domaine_d_un_autre_module() {
        ArchRule regle = ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"));
        doitEchouer(regle, importer(AlphaServiceFautif.class), "AlphaServiceFautif", "BetaEntite");
    }

    @Test
    void r4b_accepte_son_propre_domaine_et_le_service_des_autres() {
        ArchRule regle = ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"));
        doitPasser(regle, importer(AlphaServiceConforme.class, BetaService.class));
    }

    @Test
    void r4b_tolere_seulement_les_classes_nommees_et_toujours_pas_les_autres_internes() {
        String entite = archfictif.mod.beta.domain.BetaEntite.class.getName();
        ArchRule avecException = ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"), Set.of(entite));
        doitPasser(avecException, importer(AlphaServiceFautif.class, archfictif.mod.beta.domain.BetaEntite.class));
        ArchRule autreException = ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"), Set.of("archfictif.mod.beta.domain.Autre"));
        doitEchouer(autreException, importer(AlphaServiceFautif.class, archfictif.mod.beta.domain.BetaEntite.class), "AlphaServiceFautif", "BetaEntite");
    }

    @Test
    void r4b_la_tolerance_est_limitee_a_l_origine_nommee_un_autre_module_qui_utilise_la_meme_classe_est_refuse() {
        String entite = archfictif.mod.beta.domain.BetaEntite.class.getName();
        JavaClasses classes = importer(AlphaServiceFautif.class, archfictif.mod.beta.domain.BetaEntite.class);
        // origine nommée = le paquet de la classe fautive : toléré
        doitPasser(ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"), Set.of(entite), "archfictif.mod.alpha.service"), classes);
        // même classe cible, autre origine nommée (comme tn.kine.declaration.api face à un autre module) : refusé
        doitEchouer(ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"), Set.of(entite), "archfictif.mod.gamma.api"), classes,
                "AlphaServiceFautif", "BetaEntite");
        // un préfixe de nom de paquet n'est pas un sous-paquet
        doitEchouer(ReglesArchitecture.modulesSansAccesAuxInternesDesAutres("archfictif.mod", Set.of("alpha", "beta"), Set.of(entite), "archfictif.mod.alpha.serv"), classes, "BetaEntite");
    }

    @Test
    void r4a_detecte_une_dependance_de_commun_vers_un_module() {
        ArchRule regle = ReglesArchitecture.communIndependantDesModules("archfictif.mod", Set.of("alpha", "beta"));
        doitEchouer(regle, importer(CommunFautif.class, AlphaServiceConforme.class), "CommunFautif");
        doitPasser(regle, importer(CommunConforme.class));
    }

    @Test
    void r4c_detecte_un_cycle_entre_paquets() {
        ArchRule regle = ReglesArchitecture.paquetsSansCycle("archfictif.cyc");
        doitEchouer(regle, importer(ClasseA.class, ClasseB.class), "cycle");
        doitPasser(regle, importer(ClasseA.class));
    }

    // R5

    @Test
    void r5_detecte_un_convert_vers_un_convertisseur_quelconque() {
        ArchRule regle = ReglesArchitecture.convertLimiteAuxChampsChiffres("tn.kine.commun.crypto.ChampChiffreConverter");
        doitEchouer(regle, importer(FixturesJpa.ConvertMauvais.class, FixturesJpa.MauvaisConverter.class), "ConvertMauvais");
    }

    @Test
    void r5_detecte_un_convert_sans_convertisseur() {
        ArchRule regle = ReglesArchitecture.convertLimiteAuxChampsChiffres("tn.kine.commun.crypto.ChampChiffreConverter");
        doitEchouer(regle, importer(FixturesJpa.ConvertSansConverter.class), "ConvertSansConverter");
    }

    @Test
    void r5_accepte_un_convert_vers_une_sous_classe() {
        ArchRule regle = ReglesArchitecture.convertLimiteAuxChampsChiffres("tn.kine.commun.crypto.ChampChiffreConverter");
        doitPasser(regle, importer(FixturesJpa.ConvertBon.class, FixturesJpa.BonConverter.class));
    }

    @Test
    void r5_detecte_un_converter_hors_hierarchie_ou_en_autoapply() {
        ArchRule regle = ReglesArchitecture.convertersSontDesChampsChiffres("tn.kine.commun.crypto.ChampChiffreConverter");
        doitEchouer(regle, importer(FixturesJpa.MauvaisConverter.class), "MauvaisConverter");
        doitEchouer(regle, importer(FixturesJpa.AutoApplyConverter.class), "autoApply");
        doitPasser(regle, importer(FixturesJpa.BonConverter.class));
    }

    // R6

    @Test
    void r6_detecte_jpaspecificationexecutor_crudrepository_findall_et_delete() {
        ArchRule regle = ReglesArchitecture.repositoriesSansAccesGenerique("archfictif.audit.domain..");
        doitEchouer(regle, importer(FixturesRepos.AvecSpecification.class), "JpaSpecificationExecutor");
        doitEchouer(regle, importer(FixturesRepos.AvecCrud.class), "CrudRepository");
        doitEchouer(regle, importer(FixturesRepos.AvecFindAll.class), "findAll");
        doitEchouer(regle, importer(FixturesRepos.AvecDeleteById.class), "deleteById");
    }

    @Test
    void r6_accepte_un_depot_sobre_filtre_par_cabinet() {
        doitPasser(ReglesArchitecture.repositoriesSansAccesGenerique("archfictif.audit.domain.."), importer(FixturesRepos.Sobre.class));
    }

    // R7

    @Test
    void r7_detecte_un_usage_hors_du_paquet_demo_et_accepte_celui_du_paquet_demo() {
        ArchRule regle = ReglesArchitecture.cheminsDemoReserves("archfictif.demo..", ReserveAuDemo.class.getName());
        doitEchouer(regle, importer(UsageFautif.class, ReserveAuDemo.class), "UsageFautif");
        doitPasser(regle, importer(UsageDemo.class, ReserveAuDemo.class));
    }

    // R8

    @Test
    void r8_detecte_l_usage_de_la_classe_protegee_hors_du_paquet_autorise() {
        ArchRule regle = ReglesArchitecture.seulCePaquetUtilise("archfictif.secret.autorise..", "archfictif.secret.ClasseProtegee");
        doitEchouer(regle, importer(archfictif.secret.UsageFautif.class, archfictif.secret.ClasseProtegee.class), "UsageFautif");
        doitPasser(regle, importer(archfictif.secret.autorise.UsageAutorise.class, archfictif.secret.ClasseProtegee.class));
    }

    // R9

    @Test
    void r9_detecte_une_seconde_implementation_du_port_et_accepte_l_unique() {
        ArchRule regle = ReglesArchitecture.uneSeuleImplementation("archfictif.port.Port", "archfictif.port.PortImplConforme");
        doitEchouer(regle, importer(archfictif.port.PortImplFautive.class, archfictif.port.Port.class), "PortImplFautive");
        doitPasser(regle, importer(archfictif.port.PortImplConforme.class, archfictif.port.Port.class));
    }

    // S4-17

    @Test
    void constantes_reservees_detecte_la_reference_a_une_constante_interdite() {
        ArchRule regle = ReglesArchitecture.constantesReservees(Etat.class.getName(), Set.of("B"));
        doitEchouer(regle, importer(archfictif.enumres.UsageFautif.class, Etat.class), "UsageFautif", "constante réservée");
        doitPasser(regle, importer(archfictif.enumres.UsageConforme.class, Etat.class));
    }

    // S7a : seule une méthode pose DEPOSEE, seul un appelant déclenche le dépôt

    @Test
    void constantes_reservees_avec_origines_detecte_une_origine_non_autorisee_et_accepte_l_origine_autorisee() {
        ArchRule regle = ReglesArchitecture.constantesReservees(archfictif.depot.Cible.Etat.class.getName(), Set.of("DEPOSEE"), Set.of(archfictif.depot.Cible.class.getName() + ".poser"));
        doitEchouer(regle, importer(archfictif.depot.AppelantFautif.class, archfictif.depot.Cible.Etat.class, archfictif.depot.Cible.class), "AppelantFautif", "origine non autorisée");
        doitPasser(regle, importer(archfictif.depot.Cible.class, archfictif.depot.Cible.Etat.class, archfictif.depot.AppelantAutorise.class));
        // sans origine autorisée, la méthode « poser » elle-même est une violation
        doitEchouer(ReglesArchitecture.constantesReservees(archfictif.depot.Cible.Etat.class.getName(), Set.of("DEPOSEE"), Set.of()),
                importer(archfictif.depot.Cible.class, archfictif.depot.Cible.Etat.class), "poser");
    }

    @Test
    void seuls_appelants_detecte_un_appel_hors_liste_et_accepte_l_appelant_autorise() {
        ArchRule regle = ReglesArchitecture.seulsAppelants(archfictif.depot.Cible.class.getName(), "deposer", Set.of(archfictif.depot.AppelantAutorise.class.getName()));
        doitEchouer(regle, importer(archfictif.depot.AppelantFautif.class, archfictif.depot.Cible.class), "AppelantFautif", "appel non autorisé");
        doitPasser(regle, importer(archfictif.depot.AppelantAutorise.class, archfictif.depot.Cible.class));
    }

    // Ordre des verrous : la PEC ne prend jamais le verrou praticien

    private static final String FAUX_PRATICIENS = "archfictif.verrou.FauxPraticiens";

    @Test
    void jamais_appeler_detecte_un_appel_direct_et_accepte_une_classe_sans_appel() {
        ArchRule regle = ReglesArchitecture.jamaisAppeler("archfictif.verrou.pec..", FAUX_PRATICIENS, "verrouiller", "java.util.UUID", "java.util.UUID");
        doitEchouer(regle, importer(archfictif.verrou.pec.Fautif.class, archfictif.verrou.FauxPraticiens.class), "Fautif", "verrouiller");
        doitPasser(regle, importer(archfictif.verrou.pec.Conforme.class, archfictif.verrou.FauxPraticiens.class));
    }

    /** Limite connue et assumée : la règle ne suit PAS les appels transitifs. Les tests de verrou déterministes (VerrouPecPraticienTest) les couvrent. */
    @Test
    void jamais_appeler_n_est_pas_transitive_un_intermediaire_hors_du_paquet_n_est_pas_vu() {
        ArchRule regle = ReglesArchitecture.jamaisAppeler("archfictif.verrou.pec..", FAUX_PRATICIENS, "verrouiller", "java.util.UUID", "java.util.UUID");
        doitPasser(regle, importer(archfictif.verrou.pec.Transitif.class, archfictif.verrou.Intermediaire.class, archfictif.verrou.FauxPraticiens.class));
    }

    // Montants (ADR-009) : aucun type décimal

    @Test
    void aucun_type_decimal_detecte_un_champ_un_retour_un_parametre_et_un_appel_decimaux() {
        ArchRule regle = ReglesArchitecture.aucunTypeDecimal("archfictif.montant..");
        doitEchouer(regle, importer(archfictif.montant.FixturesMontant.ChampDouble.class), "ChampDouble", "double");
        doitEchouer(regle, importer(archfictif.montant.FixturesMontant.ChampDoubleObjet.class), "ChampDoubleObjet", "java.lang.Double");
        doitEchouer(regle, importer(archfictif.montant.FixturesMontant.RetourFloat.class), "RetourFloat", "float");
        doitEchouer(regle, importer(archfictif.montant.FixturesMontant.ParametreBigDecimal.class), "ParametreBigDecimal", "BigDecimal");
        doitEchouer(regle, importer(archfictif.montant.FixturesMontant.AppelMathDouble.class), "AppelMathDouble", "double");
    }

    @Test
    void aucun_type_decimal_accepte_un_montant_entier() {
        doitPasser(ReglesArchitecture.aucunTypeDecimal("archfictif.montant.."), importer(archfictif.montant.FixturesMontant.Conforme.class));
    }

    @Test
    void aucun_type_decimal_echoue_quand_aucune_classe_n_est_analysee() {
        doitEchouer(ReglesArchitecture.aucunTypeDecimal("archfictif.paquet.inexistant.."), importer(archfictif.montant.FixturesMontant.Conforme.class),
                "failed to check any classes");
    }

    // JDBC direct : une seule classe autorisée (ADR-016)

    @Test
    void seule_classe_utilisant_jdbc_detecte_une_autre_classe_et_accepte_la_classe_autorisee() {
        ArchRule regle = ReglesArchitecture.seuleClasseUtilisantJdbc("archfictif.commun.numerotation.AutoriseJdbc");
        doitEchouer(regle, importer(archfictif.jpa.FixturesNatif.ServiceJdbc.class, AutoriseJdbc.class), "ServiceJdbc", "utilise JDBC directement");
        doitPasser(regle, importer(AutoriseJdbc.class, archfictif.montant.FixturesMontant.Conforme.class));
    }

    // Un seul point d'entrée dans un autre module (facturation vers priseencharge : PecLecture)

    @Test
    void uniquement_ces_classes_detecte_l_usage_d_une_autre_classe_du_paquet_cible_et_accepte_la_classe_autorisee() {
        ArchRule regle = ReglesArchitecture.uniquementCesClassesDuPaquet("archfictif.seul.source..", "archfictif.seul.cible..", "archfictif.seul.cible.Autorisee");
        doitEchouer(regle, importer(archfictif.seul.source.UsageInterdit.class, archfictif.seul.cible.Interdite.class), "UsageInterdit", "Interdite");
        doitPasser(regle, importer(archfictif.seul.source.UsageAutorise.class, archfictif.seul.cible.Autorisee.class));
    }
}
