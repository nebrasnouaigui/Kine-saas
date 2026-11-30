package tn.kine.priseencharge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;

/**
 * S7a (ordre global des verrous, plan 6) : {@link PecPourDeclaration#verrouiller} prend les verrous des PEC TRIÉES par identifiant, quel que soit l'ordre reçu, une fois chacune,
 * pour le cabinet courant ; une PEC absente donne 404. Test unitaire déterministe (la course elle-même est couverte par DeclarationConcurrenceTest). Données fictives.
 */
class PecPourDeclarationTest {

    private static final UUID CABINET = UUID.fromString("00000000-0000-0000-0000-00000000cab1");
    private static final UUID P1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID P2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID P3 = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID P4 = UUID.fromString("ffffffff-0000-0000-0000-000000000004");

    private final PriseEnChargeRepository repo = mock(PriseEnChargeRepository.class);
    private final PecPourDeclaration port = new PecPourDeclaration(repo);

    private void toutesPresentes() {
        when(repo.findByIdForUpdate(any(), any())).thenAnswer(i -> Optional.of(mock(PriseEnCharge.class)));
    }

    @Test
    void les_verrous_sont_pris_dans_l_ordre_croissant_des_identifiants_quel_que_soit_l_ordre_recu() {
        toutesPresentes();
        // ordre reçu volontairement non trié, conservé tel quel par LinkedHashSet (un simple HashSet ou une liste ne prouverait rien)
        LinkedHashSet<UUID> recu = new LinkedHashSet<>(List.of(P4, P2, P3, P1));
        TenantContext.executerPour(CABINET, () -> { port.verrouiller(recu); return null; });

        ArgumentCaptor<UUID> ids = ArgumentCaptor.forClass(UUID.class);
        InOrder ordre = Mockito.inOrder(repo);
        ordre.verify(repo, Mockito.times(4)).findByIdForUpdate(ids.capture(), Mockito.eq(CABINET));
        // ordre naturel de UUID (compareTo : les deux moitiés signées ; P4 commence par ffff donc passe en premier) : l'essentiel est UN ordre total identique pour tous les appelants
        assertThat(ids.getAllValues()).containsExactly(P4, P1, P2, P3).isSorted();
        assertThat(recu).as("l'ordre reçu n'était pas trié").containsExactly(P4, P2, P3, P1);
    }

    @Test
    void une_pec_en_double_dans_la_demande_n_est_verrouillee_qu_une_fois() {
        toutesPresentes();
        TenantContext.executerPour(CABINET, () -> { port.verrouiller(List.of(P2, P1, P2)); return null; });
        verify(repo).findByIdForUpdate(P1, CABINET);
        verify(repo).findByIdForUpdate(P2, CABINET);
        verifyNoMoreInteractions(repo);
    }

    @Test
    void une_pec_absente_du_cabinet_donne_404() {
        when(repo.findByIdForUpdate(any(), any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> TenantContext.executerPour(CABINET, () -> { port.verrouiller(List.of(P1)); return null; })).isInstanceOf(RessourceIntrouvable.class);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- marquerDeposees (T5, H7a-2)

    private static final java.time.Instant MAINTENANT = java.time.Instant.parse("2026-12-07T10:00:00Z");

    private PriseEnCharge pec(UUID id, tn.kine.priseencharge.domain.StatutCycle cycle) {
        PriseEnCharge p = mock(PriseEnCharge.class);
        when(p.getId()).thenReturn(id);
        when(p.getStatutCycle()).thenReturn(cycle);
        when(repo.findByIdForUpdate(id, CABINET)).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void marquerDeposees_depose_chaque_pec_confirmee_et_n_en_rend_aucune_refusee() {
        PriseEnCharge p1 = pec(P1, tn.kine.priseencharge.domain.StatutCycle.CONFIRMEE);
        PriseEnCharge p2 = pec(P2, tn.kine.priseencharge.domain.StatutCycle.CONFIRMEE);
        List<UUID> refusees = TenantContext.executerPour(CABINET, () -> port.marquerDeposees(List.of(P2, P1), MAINTENANT));
        assertThat(refusees).isEmpty();
        verify(p1).deposer(MAINTENANT);
        verify(p2).deposer(MAINTENANT);
        verify(repo).saveAndFlush(p1);
        verify(repo).saveAndFlush(p2);
    }

    @Test
    void marquerDeposees_est_tout_ou_rien_une_pec_non_deposable_empeche_toutes_les_ecritures() {
        PriseEnCharge p1 = pec(P1, tn.kine.priseencharge.domain.StatutCycle.CONFIRMEE);
        PriseEnCharge p2 = pec(P2, tn.kine.priseencharge.domain.StatutCycle.BROUILLON);
        PriseEnCharge p3 = pec(P3, tn.kine.priseencharge.domain.StatutCycle.DEPOSEE);
        List<UUID> refusees = TenantContext.executerPour(CABINET, () -> port.marquerDeposees(List.of(P1, P2, P3), MAINTENANT));
        assertThat(refusees).containsExactly(P2, P3);
        verify(p1, Mockito.never()).deposer(any());
        verify(p2, Mockito.never()).deposer(any());
        verify(p3, Mockito.never()).deposer(any());
        verify(repo, Mockito.never()).saveAndFlush(any());
    }

    @Test
    void marquerDeposees_sur_une_pec_absente_du_cabinet_donne_404_sans_ecriture() {
        PriseEnCharge p1 = pec(P1, tn.kine.priseencharge.domain.StatutCycle.CONFIRMEE);
        when(repo.findByIdForUpdate(P2, CABINET)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> TenantContext.executerPour(CABINET, () -> port.marquerDeposees(List.of(P1, P2), MAINTENANT))).isInstanceOf(RessourceIntrouvable.class);
        verify(p1, Mockito.never()).deposer(any());
    }
}
