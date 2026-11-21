package tn.kine.utilisateur.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/** Règles d'ADR-020 point 4 : le port Praticiens (KINE actifs du cabinet) est simulé. */
class PraticienResolverTest {

    private static final UUID CABINET = UUID.randomUUID();
    private static final PraticienResume K1 = new PraticienResume(UUID.randomUUID(), "Fictif", "Amel");
    private static final PraticienResume K2 = new PraticienResume(UUID.randomUUID(), "Imaginaire", "Sami");
    private static final UUID SECRETAIRE = UUID.randomUUID();

    private final Praticiens praticiens = mock(Praticiens.class);
    private final PraticienResolver resolver = new PraticienResolver(praticiens);

    private void actifs(PraticienResume... kines) {
        when(praticiens.actifs(CABINET)).thenReturn(List.of(kines));
    }

    private static void assertErreur(Throwable e, String code) {
        assertThat(e).isInstanceOfSatisfying(ValidationMetier.class, v -> {
            assertThat(v.erreurs()).hasSize(1);
            assertThat(v.erreurs().get(0).field()).isEqualTo("praticienId");
            assertThat(v.erreurs().get(0).code()).isEqualTo(code);
        });
    }

    @Test
    void un_seul_kine_actif_sans_id_donne_ce_kine_meme_pour_une_secretaire() {
        actifs(K1);
        assertThat(resolver.resoudre(CABINET, null, SECRETAIRE)).isEqualTo(K1.id());
    }

    @Test
    void un_id_valide_est_retenu() {
        actifs(K1, K2);
        assertThat(resolver.resoudre(CABINET, K2.id(), SECRETAIRE)).isEqualTo(K2.id());
    }

    @Test
    void l_id_d_une_secretaire_d_un_kine_inactif_ou_d_un_autre_cabinet_est_invalide() {
        actifs(K1, K2); // seuls les KINE actifs du cabinet figurent dans la liste
        assertThatThrownBy(() -> resolver.resoudre(CABINET, SECRETAIRE, K1.id())).satisfies(e -> assertErreur(e, "PRATICIEN_INVALIDE"));
        assertThatThrownBy(() -> resolver.resoudre(CABINET, UUID.randomUUID(), K1.id())).satisfies(e -> assertErreur(e, "PRATICIEN_INVALIDE"));
    }

    @Test
    void deux_kines_et_acteur_kine_sans_id_donne_l_acteur() {
        actifs(K1, K2);
        assertThat(resolver.resoudre(CABINET, null, K2.id())).isEqualTo(K2.id());
    }

    @Test
    void deux_kines_et_secretaire_sans_id_est_REQUIRED() {
        actifs(K1, K2);
        assertThatThrownBy(() -> resolver.resoudre(CABINET, null, SECRETAIRE)).satisfies(e -> assertErreur(e, "REQUIRED"));
    }

    @Test
    void zero_kine_actif_est_PRATICIEN_INVALIDE() {
        actifs();
        assertThatThrownBy(() -> resolver.resoudre(CABINET, null, SECRETAIRE)).satisfies(e -> assertErreur(e, "PRATICIEN_INVALIDE"));
        assertThatThrownBy(() -> resolver.resoudre(CABINET, K1.id(), SECRETAIRE)).satisfies(e -> assertErreur(e, "PRATICIEN_INVALIDE"));
    }

    @Test
    void le_nom_du_champ_d_erreur_est_parametrable_pour_le_responsable_de_pec() {
        actifs(K1, K2);
        assertThatThrownBy(() -> resolver.resoudre(CABINET, UUID.randomUUID(), K1.id(), "responsableId")).satisfies(e ->
                assertThat(e).isInstanceOfSatisfying(ValidationMetier.class, v -> {
                    assertThat(v.erreurs().get(0).field()).isEqualTo("responsableId");
                    assertThat(v.erreurs().get(0).code()).isEqualTo("PRATICIEN_INVALIDE");
                }));
        assertThatThrownBy(() -> resolver.resoudre(CABINET, null, SECRETAIRE, "responsableId")).satisfies(e ->
                assertThat(e).isInstanceOfSatisfying(ValidationMetier.class, v -> {
                    assertThat(v.erreurs().get(0).field()).isEqualTo("responsableId");
                    assertThat(v.erreurs().get(0).code()).isEqualTo("REQUIRED");
                }));
        assertThat(resolver.resoudre(CABINET, K2.id(), SECRETAIRE, "responsableId")).isEqualTo(K2.id());
    }
}
