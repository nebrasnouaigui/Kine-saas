package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.patient.service.PatientResume;
import tn.kine.rendezvous.api.AgendaDtos.RendezVousDto;
import tn.kine.rendezvous.api.AgendaDtos.SerieRequest;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.SerieSeances;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.rendezvous.service.DemandeSerie;
import tn.kine.rendezvous.service.RendezVousVue;
import tn.kine.utilisateur.service.PraticienResume;

/** Aucun nom de patient dans les journaux : les {@code toString()} des objets de l'agenda ne révèlent que des identifiants techniques. */
class ToStringAgendaSansDonneesTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Instant DEBUT = Instant.parse("2026-12-07T08:00:00Z");
    private static final PatientResume PATIENT = new PatientResume(ID, "Nomfictif", "Prenomfictif", "00 000 999", LocalDate.of(1970, 1, 1), true, List.of());
    private static final PraticienResume PRATICIEN = new PraticienResume(UUID.randomUUID(), "Nomkine", "Prenomkine");

    private static void sansDonnees(Object o) {
        assertThat(o.toString()).doesNotContain("Nomfictif").doesNotContain("Prenomfictif").doesNotContain("00 000 999").doesNotContain("1970")
                .doesNotContain("Nomkine");
    }

    @Test
    void les_vues_les_dto_et_les_entites_ne_revelent_ni_nom_ni_telephone_ni_naissance() {
        RendezVousVue vue = new RendezVousVue(ID, null, PATIENT, PRATICIEN, DEBUT, DEBUT.plusSeconds(1800), 30, StatutRendezVous.PLANIFIE, null, false, 0, null);
        sansDonnees(vue);
        sansDonnees(RendezVousDto.de(vue));
        sansDonnees(new tn.kine.commun.api.PatientRefDto(ID, "Nomfictif", "Prenomfictif", true));
        sansDonnees(new DemandeSerie(ID, null, 3, List.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), 30, LocalDate.of(2026, 12, 7)));
        sansDonnees(new SerieRequest(ID, null, 3, List.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), 30, LocalDate.of(2026, 12, 7), null, null));
        sansDonnees(RendezVous.planifier(ID, UUID.randomUUID(), null, DEBUT, DEBUT.plusSeconds(1800), DEBUT));
        sansDonnees(new SerieSeances(ID, UUID.randomUUID(), 3, java.util.Set.of(DayOfWeek.MONDAY), LocalTime.of(9, 0), 30, LocalDate.of(2026, 12, 7), ID, DEBUT));
        assertThat(vue.toString()).contains(ID.toString());
    }

    /** S3b (plan test 15) : le libellé d'un jour férié n'est pas une donnée de santé, mais le principe est commun : toString = identifiant seulement. */
    @Test
    void un_jour_ferie_ne_revele_ni_libelle_ni_date_dans_son_toString() {
        tn.kine.cabinet.domain.JourFerie j = new tn.kine.cabinet.domain.JourFerie(LocalDate.of(2026, 12, 16), "Libelle fictif secret", ID, DEBUT);
        assertThat(j.toString()).doesNotContain("Libelle").doesNotContain("2026").contains(j.getId().toString());
    }
}
