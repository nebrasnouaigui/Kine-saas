package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tn.kine.facturation.api.FactureDto;
import tn.kine.facturation.api.PatientNomDto;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.TypeFacture;
import tn.kine.facturation.service.VuesFacturation.FactureVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;

/** Aucun nom, montant nominatif ni identifiant fiscal dans un toString() : une exception loguée ou un débogage ne doit rien révéler (ADR-006). */
class ToStringFacturationSansDonneesTest {

    @Test
    void les_vues_et_dto_du_patient_ne_revelent_ni_nom_ni_prenom() {
        PatientNomVue vue = new PatientNomVue(UUID.randomUUID(), "Zorglub", "Quenelle");
        assertThat(vue.toString()).doesNotContain("Zorglub").doesNotContain("Quenelle");
        assertThat(PatientNomDto.de(vue).toString()).doesNotContain("Zorglub").doesNotContain("Quenelle");
    }

    @Test
    void l_entite_encaissement_ne_revele_ni_montant_ni_patient() {
        UUID patient = UUID.randomUUID();
        Encaissement e = Encaissement.ouvrir(UUID.randomUUID(), UUID.randomUUID(), patient, null, false, 26_517, 0, 26_517, Instant.parse("2026-12-07T09:00:00Z"));
        FacturationTestBase.assertSansMontant(e.toString(), 26_517);
        assertThat(e.toString()).doesNotContain(patient.toString());
    }

    @Test
    void la_vue_et_le_dto_de_facture_ne_revelent_ni_client_ni_emetteur_ni_montant() {
        FactureVue v = new FactureVue(UUID.randomUUID(), TypeFacture.FACTURE, true, 2026, 1, "E-0001/2026", StatutFacture.EMISE, java.time.LocalDate.of(2026, 12, 7),
                java.time.LocalDate.of(2026, 12, 7), UUID.randomUUID(), UUID.randomUUID(), null, null, 700, 26_517, 24_782, 1_735, "Quenelle Zorglub",
                "Cabinet Fictif Rare", "FICTIF-RARE-7", "Adresse Fictive Rare");
        for (String texte : new String[] {v.toString(), FactureDto.de(v).toString()}) {
            assertThat(texte).doesNotContain("Zorglub").doesNotContain("Quenelle").doesNotContain("Cabinet Fictif Rare").doesNotContain("FICTIF-RARE-7")
                    .doesNotContain("Adresse Fictive Rare");
            FacturationTestBase.assertSansMontant(texte, 26_517);
        }
    }
}
