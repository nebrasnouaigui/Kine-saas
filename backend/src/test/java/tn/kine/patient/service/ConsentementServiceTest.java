package tn.kine.patient.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.NomsUtilisateurs;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.patient.domain.Consentement;
import tn.kine.patient.domain.ConsentementRepository;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.domain.PatientRepository;

/** Course sur le consentement actif : l'index unique en base a le dernier mot (donnée fictive). */
class ConsentementServiceTest {

    private final UUID cabinet = UUID.randomUUID();
    private final UUID utilisateur = UUID.randomUUID();
    private final PatientRepository patients = mock(PatientRepository.class);
    private final ConsentementRepository consentements = mock(ConsentementRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final NomsUtilisateurs noms = mock(NomsUtilisateurs.class);
    private final ConsentementService service = new ConsentementService(patients, consentements, audit, noms,
            Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneOffset.UTC));

    @BeforeEach
    void connecter() {
        UtilisateurCourant u = new UtilisateurCourant() {
            public UUID utilisateurId() { return utilisateur; }
            public UUID cabinetId() { return cabinet; }
            public boolean doitChangerMotDePasse() { return false; }
        };
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u, null, List.of()));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void une_violation_d_unicite_sur_l_index_du_consentement_actif_devient_CONSENTEMENT_DEJA_ACTIF() {
        UUID patientId = UUID.randomUUID();
        when(patients.findByIdAndCabinetIdAndArchiveLeIsNull(patientId, cabinet)).thenReturn(Optional.of(mock(Patient.class)));
        when(consentements.findFirstByCabinetIdAndPatientIdAndRetireLeIsNullOrderByRecueilliLeDescIdAsc(any(), any())).thenReturn(Optional.empty());
        when(consentements.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("x",
                new SQLException("ERROR: duplicate key value violates unique constraint \"ux_consentement_actif\"", "23505")));

        assertThatThrownBy(() -> service.enregistrer(patientId, PatientDemo.VERSION_TEXTE))
                .isInstanceOf(Conflit.class).hasMessage("CONSENTEMENT_DEJA_ACTIF");
    }

    @Test
    void une_autre_violation_d_integrite_n_est_pas_masquee() {
        UUID patientId = UUID.randomUUID();
        when(patients.findByIdAndCabinetIdAndArchiveLeIsNull(patientId, cabinet)).thenReturn(Optional.of(mock(Patient.class)));
        when(consentements.findFirstByCabinetIdAndPatientIdAndRetireLeIsNullOrderByRecueilliLeDescIdAsc(any(), any())).thenReturn(Optional.empty());
        DataIntegrityViolationException autre = new DataIntegrityViolationException("x", new SQLException("autre contrainte", "23505"));
        when(consentements.saveAndFlush(any())).thenThrow(autre);

        assertThatThrownBy(() -> service.enregistrer(patientId, PatientDemo.VERSION_TEXTE)).isSameAs(autre);
    }

    @Test
    void une_version_inconnue_est_refusee_avant_toute_lecture() {
        assertThatThrownBy(() -> service.enregistrer(UUID.randomUUID(), "inconnue-xyz"))
                .isInstanceOf(ValidationMetier.class)
                .satisfies(e -> assertThat(((ValidationMetier) e).erreurs().get(0).code()).isEqualTo("UNKNOWN_VERSION"));
        verifyNoInteractions(patients, consentements);
    }
}
