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

    @Test
    void les_vues_et_dto_du_lot_2_ne_revelent_ni_nom_ni_montant() {
        UUID id = UUID.randomUUID();
        PatientNomVue patient = new PatientNomVue(id, "Zorglub", "Quenelle");
        var paiement = new tn.kine.facturation.service.VuesFacturation.PaiementVue(id, "PAIEMENT", 14_123, tn.kine.facturation.domain.ModePaiement.ESPECES,
                java.time.LocalDate.of(2026, 12, 7), null, null, Instant.parse("2026-12-07T09:00:00Z"));
        var recu = new tn.kine.facturation.service.VuesFacturation.RecuVue(id, id, id, 2026, 1, "R-0001/2026", tn.kine.facturation.domain.StatutRecu.EMIS, patient,
                Instant.parse("2026-12-07T09:00:00Z"), 14_123, tn.kine.facturation.domain.ModePaiement.ESPECES, java.time.LocalDate.of(2026, 12, 7), "recu.mention");
        var emis = new tn.kine.facturation.service.VuesFacturation.PaiementEmisVue(paiement, recu, null, null);
        var ligne = new tn.kine.facturation.service.VuesFacturation.LigneCaisseVue(paiement, id, patient);
        var caisse = new tn.kine.facturation.service.VuesFacturation.CaisseVue(java.time.LocalDate.of(2026, 12, 7), 14_123, 0, 0, 14_123, java.util.List.of(ligne));
        var solde = new tn.kine.facturation.service.VuesFacturation.SoldePatientVue(14_123, 1, 0, 0);
        var corps = new tn.kine.facturation.api.PaiementController.PaiementRequest(14_123L, tn.kine.facturation.domain.ModePaiement.ESPECES, 0L);
        for (String texte : new String[] {paiement.toString(), recu.toString(), emis.toString(), ligne.toString(), caisse.toString(), solde.toString(), corps.toString(),
                tn.kine.facturation.api.RecuDto.de(recu).toString()}) {
            assertThat(texte).doesNotContain("Zorglub").doesNotContain("Quenelle");
            FacturationTestBase.assertSansMontant(texte, 14_123);
        }
        var pe = tn.kine.facturation.domain.PaiementPatient.payer(id, id, 14_123, tn.kine.facturation.domain.ModePaiement.ESPECES, java.time.LocalDate.of(2026, 12, 7), id,
                Instant.parse("2026-12-07T09:00:00Z"));
        FacturationTestBase.assertSansMontant(pe.toString(), 14_123);
        assertThat(tn.kine.facturation.domain.Recu.emettre(id, id, 2026, 14123, Instant.now()).toString()).doesNotContain("14123");
    }
}
