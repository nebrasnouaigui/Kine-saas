package tn.kine.utilisateur.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.kine.audit.AuditAction;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.EncodeurMotsDePasse;
import tn.kine.commun.securite.RevocationSessions;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;
import tn.kine.utilisateur.domain.UtilisateurRepository;

class UtilisateurServiceTest {

    static final Instant T0 = Instant.parse("2026-11-15T10:00:00Z");
    static final String EMAIL = "kine@example.test";
    static final String MDP = "Motdepasse-Test-1";
    static final String NOUVEAU = "Nouveau-mdp-12345";

    UtilisateurRepository repo = mock(UtilisateurRepository.class);
    CabinetService cabinets = mock(CabinetService.class);
    AuditService audit = mock(AuditService.class);
    RevocationSessions revocation = mock(RevocationSessions.class);
    PasswordEncoder encoder = EncodeurMotsDePasse.creer(4);
    Clock clock = Clock.fixed(T0, ZoneOffset.UTC);
    UUID cabinetId = UUID.randomUUID();
    Utilisateur kine;
    UtilisateurPrincipal acteur;
    UtilisateurService service;

    @BeforeEach
    void init() {
        AuthService auth = new AuthService(repo, encoder, cabinets, audit, revocation, clock);
        service = new UtilisateurService(repo, encoder, audit, revocation, auth, clock);
        kine = Utilisateur.creer(cabinetId, EMAIL, "Demo", "Kine", encoder.encode(MDP), Role.KINE, false, T0);
        acteur = UtilisateurPrincipal.depuis(kine);
        when(repo.findByIdAndCabinetId(kine.getId(), cabinetId)).thenReturn(Optional.of(kine));
        when(cabinets.trouver(cabinetId)).thenReturn(Optional.of(new CabinetInfo(cabinetId, "Cabinet", "Africa/Tunis", true)));
    }

    @Test
    void cinq_anciens_mots_de_passe_faux_verrouillent_puis_le_bon_est_refuse() {
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> service.changerMotDePasse(acteur, "faux-ancien-mdp-1", NOUVEAU))
                    .isInstanceOf(ValidationMetier.class);
        }
        assertThat(kine.estVerrouille(T0)).isTrue();
        verify(audit, times(5)).enregistrerPour(eq(cabinetId), eq(kine.getId()), eq(AuditAction.LOGIN_ECHEC), any(), any(), any(), any());
        verify(audit).enregistrerPour(eq(cabinetId), eq(kine.getId()), eq(AuditAction.COMPTE_VERROUILLE), any(), any(), any(), any());
        verify(revocation).revoquer(kine.getId());
        String hashAvant = kine.getMotDePasseHash();

        assertThatThrownBy(() -> service.changerMotDePasse(acteur, MDP, NOUVEAU)).isInstanceOf(ValidationMetier.class);
        assertThat(kine.getMotDePasseHash()).isEqualTo(hashAvant);
        verify(audit, never()).enregistrer(eq(AuditAction.UPDATE_UTILISATEUR), any(), any(), any(), any());
    }

    @Test
    void un_ancien_faux_compte_un_echec_et_le_bon_ancien_reussit_ensuite() {
        assertThatThrownBy(() -> service.changerMotDePasse(acteur, "faux-ancien-mdp-1", NOUVEAU))
                .isInstanceOfSatisfying(ValidationMetier.class, e -> assertThat(e.erreurs().get(0).field()).isEqualTo("ancien"));
        assertThat(kine.getTentativesEchec()).isEqualTo(1);
        verify(revocation, never()).revoquer(any());

        service.changerMotDePasse(acteur, MDP, NOUVEAU);
        assertThat(kine.getTentativesEchec()).isZero();
        assertThat(encoder.matches(NOUVEAU, kine.getMotDePasseHash())).isTrue();
        verify(audit).enregistrer(eq(AuditAction.UPDATE_UTILISATEUR), any(), eq(kine.getId()), any(), any());
    }

    @Test
    void email_deja_pris_en_concurrence_donne_un_conflit() {
        when(repo.existsByEmailIgnoreCase("autre@example.test")).thenReturn(false);
        when(repo.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("ux_utilisateur_email"));
        assertThatThrownBy(() -> service.creerPourAdministration(cabinetId, Role.SECRETAIRE, "autre@example.test", "N", "P", MDP, false))
                .isInstanceOfSatisfying(Conflit.class, e -> assertThat(e.code()).isEqualTo("EMAIL_DEJA_UTILISE"));
    }

    @Test
    void modifier_sans_changement_n_ecrit_pas_d_audit() {
        service.modifier(acteur, kine.getId(), null, null);
        service.modifier(acteur, kine.getId(), true, null); // déjà actif
        service.modifier(acteur, kine.getId(), null, false);
        verify(audit, never()).enregistrer(any(), any(), any(), any(), any());
    }

    @Test
    void modifier_avec_changement_audite_une_fois() {
        kine.enregistrerEchec(T0);
        service.modifier(acteur, kine.getId(), null, true);
        verify(audit, atLeastOnce()).enregistrer(eq(AuditAction.UPDATE_UTILISATEUR), any(), eq(kine.getId()), any(), any());
    }
}
