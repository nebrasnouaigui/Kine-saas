package tn.kine.utilisateur.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.kine.audit.AuditAction;
import tn.kine.commun.securite.EncodeurMotsDePasse;
import tn.kine.commun.securite.RevocationSessions;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;
import tn.kine.utilisateur.domain.UtilisateurRepository;
import tn.kine.utilisateur.service.AuthService.ResultatConnexion;

class AuthServiceTest {

    static final Instant T0 = Instant.parse("2026-11-15T10:00:00Z");
    static final String EMAIL = "kine@example.test";
    static final String MDP = "Motdepasse-Test-1";

    UtilisateurRepository repo = mock(UtilisateurRepository.class);
    CabinetService cabinets = mock(CabinetService.class);
    AuditService audit = mock(AuditService.class);
    RevocationSessions revocation = mock(RevocationSessions.class);
    PasswordEncoder encoder = EncodeurMotsDePasse.creer(4);
    UUID cabinetId = UUID.randomUUID();
    Instant maintenant = T0;
    Clock clock = new Clock() {
        public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(java.time.ZoneId z) { return this; }
        public Instant instant() { return maintenant; }
    };
    AuthService service;
    Utilisateur kine;

    @BeforeEach
    void init() {
        service = new AuthService(repo, encoder, cabinets, audit, revocation, clock);
        kine = Utilisateur.creer(cabinetId, EMAIL, "Demo", "Kine", encoder.encode(MDP),
                Role.KINE, false, T0);
        when(repo.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(kine));
        when(cabinets.trouver(cabinetId)).thenReturn(Optional.of(new CabinetInfo(cabinetId, "Cabinet", "Africa/Tunis", true)));
    }

    @Test
    void succes_remet_le_compteur_a_zero_et_journalise_LOGIN() {
        kine.enregistrerEchec(T0);
        ResultatConnexion r = service.connecter(EMAIL, MDP);
        assertThat(r).isInstanceOf(ResultatConnexion.Succes.class);
        assertThat(kine.getTentativesEchec()).isZero();
        verify(audit).enregistrerPour(eq(cabinetId), eq(kine.getId()), eq(AuditAction.LOGIN), any(), eq(kine.getId()), any(), any());
    }

    @Test
    void mauvais_mot_de_passe_incremente_et_journalise_LOGIN_ECHEC() {
        ResultatConnexion r = service.connecter(EMAIL, "faux-mot-de-passe-1");
        assertThat(r).isInstanceOf(ResultatConnexion.Echec.class);
        assertThat(kine.getTentativesEchec()).isEqualTo(1);
        verify(audit).enregistrerPour(eq(cabinetId), eq(kine.getId()), eq(AuditAction.LOGIN_ECHEC), any(), any(), any(), any());
        verify(audit, never()).enregistrerPour(any(), any(), eq(AuditAction.COMPTE_VERROUILLE), any(), any(), any(), any());
    }

    @Test
    void le_cinquieme_echec_verrouille_et_journalise_COMPTE_VERROUILLE() {
        for (int i = 0; i < 5; i++) service.connecter(EMAIL, "faux-mot-de-passe-1");
        assertThat(kine.estVerrouille(maintenant)).isTrue();
        verify(audit).enregistrerPour(eq(cabinetId), eq(kine.getId()), eq(AuditAction.COMPTE_VERROUILLE), any(), any(), any(), any());
        verify(revocation).revoquer(kine.getId());
    }

    @Test
    void compte_verrouille_avec_le_bon_mot_de_passe_est_refuse_puis_accepte_apres_expiration() {
        for (int i = 0; i < 5; i++) service.connecter(EMAIL, "faux-mot-de-passe-1");
        assertThat(service.connecter(EMAIL, MDP)).isInstanceOf(ResultatConnexion.Echec.class);
        maintenant = T0.plus(Duration.ofMinutes(16));
        assertThat(service.connecter(EMAIL, MDP)).isInstanceOf(ResultatConnexion.Succes.class);
    }

    @Test
    void compte_inconnu_est_refuse_sans_ecriture_d_audit() {
        when(repo.findByEmailIgnoreCase("inconnu@example.test")).thenReturn(Optional.empty());
        assertThat(service.connecter("inconnu@example.test", MDP)).isInstanceOf(ResultatConnexion.Echec.class);
        verify(audit, never()).enregistrerPour(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void compte_inactif_ou_cabinet_inactif_est_refuse_meme_avec_le_bon_mot_de_passe() {
        kine.definirActif(false, T0);
        assertThat(service.connecter(EMAIL, MDP)).isInstanceOf(ResultatConnexion.Echec.class);
        kine.definirActif(true, T0);
        when(cabinets.trouver(cabinetId)).thenReturn(Optional.of(new CabinetInfo(cabinetId, "Cabinet", "Africa/Tunis", false)));
        assertThat(service.connecter(EMAIL, MDP)).isInstanceOf(ResultatConnexion.Echec.class);
    }
}
