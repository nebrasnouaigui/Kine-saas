package tn.kine.premierspas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.facturation.service.PresencePaiement;
import tn.kine.patient.service.PresencePatient;
import tn.kine.priseencharge.service.PresencePec;
import tn.kine.rendezvous.service.PresenceAgenda;

/**
 * S-UI-4a : le service interroge CHAQUE comptage avec le cabinet de la session (jamais un autre) et décide du masquage côté serveur. Dépôts et services des
 * autres modules simulés (Mockito) ; l'isolation réelle en base est dans IsolationPremiersPasTest.
 */
class PremiersPasServiceTest {

    private static final Set<String> KINE = Set.of("CABINET_PARAMETRER", "PATIENT_ECRIRE", "AGENDA_ECRIRE", "PRISE_EN_CHARGE_ECRIRE", "ENCAISSER");
    private static final Set<String> SECRETAIRE = Set.of("PATIENT_ECRIRE", "AGENDA_ECRIRE", "ENCAISSER");

    private final UUID cabinet = UUID.randomUUID();
    private final UUID autreCabinet = UUID.randomUUID();
    private final UUID utilisateur = UUID.randomUUID();
    private final Instant t0 = Instant.parse("2026-12-01T09:00:00Z");

    private CabinetService cabinets;
    private PresencePatient patients;
    private PresenceAgenda agenda;
    private PresencePec pecs;
    private PresencePaiement paiements;
    private OnboardingUtilisateurRepository repository;
    private PremiersPasService service;
    private OnboardingUtilisateur stocke;

    @BeforeEach
    void preparer() {
        cabinets = mock(CabinetService.class);
        patients = mock(PresencePatient.class);
        agenda = mock(PresenceAgenda.class);
        pecs = mock(PresencePec.class);
        paiements = mock(PresencePaiement.class);
        repository = mock(OnboardingUtilisateurRepository.class);
        stocke = null;
        when(repository.findByCabinetIdAndUtilisateurId(cabinet, utilisateur)).thenAnswer(i -> Optional.ofNullable(stocke));
        when(repository.save(any())).thenAnswer(i -> {
            stocke = i.getArgument(0);
            return stocke;
        });
        tarif(null);
        service = new PremiersPasService(cabinets, patients, agenda, pecs, paiements, repository, Clock.fixed(t0, ZoneOffset.UTC));
    }

    private void tarif(Long millimes) {
        when(cabinets.parametres(cabinet)).thenReturn(new ParametresCabinet("Africa/Tunis", 30, 700, millimes, null, null, false, 30));
    }

    private void toutFait() {
        tarif(25_000L);
        when(patients.auMoinsUnNonArchive(cabinet)).thenReturn(true);
        when(agenda.auMoinsUneSerieOuUnRendezVousPlanifie(cabinet)).thenReturn(true);
        when(pecs.auMoinsUne(cabinet)).thenReturn(true);
        when(paiements.auMoinsUn(cabinet)).thenReturn(true);
    }

    @Test
    void chaque_comptage_est_interroge_avec_le_cabinet_de_la_session_et_aucun_autre() {
        service.lire(cabinet, utilisateur, KINE);
        verify(cabinets).parametres(cabinet);
        verify(patients).auMoinsUnNonArchive(cabinet);
        verify(agenda).auMoinsUneSerieOuUnRendezVousPlanifie(cabinet);
        verify(pecs).auMoinsUne(cabinet);
        verify(paiements).auMoinsUn(cabinet);
        verifyNoMoreInteractions(cabinets, patients, agenda, pecs, paiements);
        verify(patients, never()).auMoinsUnNonArchive(autreCabinet);
    }

    @Test
    void la_secretaire_ne_declenche_aucun_comptage_de_pec() {
        service.lire(cabinet, utilisateur, SECRETAIRE);
        verify(pecs, never()).auMoinsUne(any());
    }

    @Test
    void sans_donnee_0_sur_5_non_masquee_et_aucune_ecriture() {
        PremiersPasService.Vue v = service.lire(cabinet, utilisateur, KINE);
        assertThat(v.faites()).isZero();
        assertThat(v.total()).isEqualTo(5);
        assertThat(v.masquee()).isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void un_tarif_renseigne_fait_l_etape_tarif_et_duree() {
        tarif(25_000L);
        PremiersPasService.Vue v = service.lire(cabinet, utilisateur, KINE);
        assertThat(v.etapes()).filteredOn(e -> e.code().equals("TARIF_DUREE")).singleElement().matches(e -> e.fait());
    }

    @Test
    void masquer_enregistre_l_instant_et_la_lecture_renvoie_masquee() {
        service.masquer(cabinet, utilisateur, true);
        assertThat(stocke.getChecklistMasqueeLe()).isEqualTo(t0);
        assertThat(service.lire(cabinet, utilisateur, KINE).masquee()).isTrue();
    }

    @Test
    void masquer_deux_fois_est_idempotent_et_garde_le_premier_instant() {
        service.masquer(cabinet, utilisateur, true);
        Instant premier = stocke.getChecklistMasqueeLe();
        service.masquer(cabinet, utilisateur, true);
        assertThat(stocke.getChecklistMasqueeLe()).isEqualTo(premier);
    }

    @Test
    void reafficher_sans_ligne_existante_n_ecrit_rien() {
        service.masquer(cabinet, utilisateur, false);
        verify(repository, never()).save(any());
    }

    @Test
    void reafficher_efface_le_masquage_et_la_visite_de_fin() {
        toutFait();
        service.lire(cabinet, utilisateur, KINE);
        service.masquer(cabinet, utilisateur, true);
        service.masquer(cabinet, utilisateur, false);
        assertThat(stocke.getChecklistMasqueeLe()).isNull();
        assertThat(stocke.getFinAfficheeLe()).isNull();
    }

    @Test
    void premiere_lecture_a_5_sur_5_affiche_la_fin_sans_masquer_puis_la_visite_suivante_masque() {
        toutFait();
        PremiersPasService.Vue premiere = service.lire(cabinet, utilisateur, KINE);
        assertThat(premiere.faites()).isEqualTo(5);
        assertThat(premiere.masquee()).as("la visite de fin n'a pas encore été affichée").isFalse();
        assertThat(stocke.getFinAfficheeLe()).isEqualTo(t0);

        PremiersPasService.Vue suivante = service.lire(cabinet, utilisateur, KINE);
        assertThat(suivante.masquee()).as("visite suivante : masquée par le serveur").isTrue();
    }

    @Test
    void reafficher_apres_le_masquage_automatique_remontre_la_fin_une_fois() {
        toutFait();
        service.lire(cabinet, utilisateur, KINE);
        assertThat(service.lire(cabinet, utilisateur, KINE).masquee()).isTrue();
        service.masquer(cabinet, utilisateur, false);
        assertThat(service.lire(cabinet, utilisateur, KINE).masquee()).isFalse();
        assertThat(service.lire(cabinet, utilisateur, KINE).masquee()).isTrue();
    }

    @Test
    void une_checklist_redevenue_incomplete_oublie_la_visite_de_fin() {
        toutFait();
        service.lire(cabinet, utilisateur, KINE);
        when(patients.auMoinsUnNonArchive(cabinet)).thenReturn(false);
        PremiersPasService.Vue v = service.lire(cabinet, utilisateur, KINE);
        assertThat(v.faites()).isEqualTo(4);
        assertThat(v.masquee()).isFalse();
        assertThat(stocke.getFinAfficheeLe()).isNull();
    }
}
