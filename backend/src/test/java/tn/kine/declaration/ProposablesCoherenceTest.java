package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.service.AlerteADeclarer;
import tn.kine.declaration.service.ReglesDeclarabilite;
import tn.kine.facturation.service.FacturesPourDeclaration;
import tn.kine.facturation.service.FacturesPourDeclaration.FactureDeclarable;
import tn.kine.support.ClientHttp;

/**
 * S7a T2 (ADR-031 point 3, plan 11.1) : la requête de PROPOSITION (JPQL du port {@code FacturesPourDeclaration}) et la fonction pure {@code ReglesDeclarabilite} rendent le MÊME
 * verdict sur toute une matrice de factures (FACTURE ou AVOIR, émise ou annulée, d'essai ou réelle, CNAM ou hors CNAM, avec ou sans lien actif, avec un lien retiré). Les
 * comptes de l'alerte (JPQL) rendent le même verdict que {@code AlerteADeclarer} pour chaque seuil. Matrice construite en SQL (rôle propriétaire) ; une facture hors CNAM par l'API.
 */
class ProposablesCoherenceTest extends DeclarationTestBase {

    @Autowired FacturesPourDeclaration port;
    @Autowired TransactionTemplate tx;

    private UUID patient;
    private final List<UUID> toutes = new ArrayList<>();

    @BeforeEach
    void construireLaMatrice() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        ClientHttp kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
        int jours = 0;
        for (boolean essai : new boolean[]{false, true}) {
            for (boolean annulee : new boolean[]{false, true}) {
                FactureSql f = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", essai, LocalDate.parse("2026-11-01").plusDays(jours++), 115_000, 107_477, 7_523);
                if (annulee) proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", f.id());
                toutes.add(f.id());
            }
            FactureSql origine = factureCnam(cabinetA.id(), kineA.id(), patient, "Amel", "13", essai, LocalDate.parse("2026-11-01").plusDays(jours++), 115_000, 107_477, 7_523);
            toutes.add(origine.id());
            toutes.add(avoirSql(cabinetA.id(), kineA.id(), origine, essai));
        }
        // facture réelle avec un lien ACTIF, facture réelle avec un lien RETIRÉ (de nouveau proposable), facture réelle libre
        UUID declaration = declarationSql(cabinetA.id(), kineA.id(), "13", "BROUILLON");
        FactureSql liee = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-11-20"));
        lienSql(cabinetA.id(), kineA.id(), declaration, liee);
        FactureSql retiree = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-11-21"));
        UUID lien = lienSql(cabinetA.id(), kineA.id(), declaration, retiree);
        proprietaire().update("update declaration_facture set retiree = true, retiree_le = now(), retiree_par = ? where id = ?", kineA.id(), lien);
        FactureSql libre = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-11-22"));
        toutes.add(liee.id());
        toutes.add(retiree.id());
        toutes.add(libre.id());
        // facture de SÉANCE (hors CNAM) réelle, par l'API
        UUID encaissement = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 26_500);
        emettreFacture(kine, encaissement).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is2xxSuccessful());
        toutes.add(proprietaire().queryForObject("select id from facture where cabinet_id = ? and pec_id is null", UUID.class, cabinetA.id()));
    }

    private <T> T enTantQueCabinetA(java.util.function.Supplier<T> action) {
        return TenantContext.executerPour(cabinetA.id(), () -> tx.execute(s -> action.get()));
    }

    private Set<UUID> attendus(List<FactureDeclarable> lues) {
        Set<UUID> avecLienActif = new HashSet<>(proprietaire().queryForList("select facture_id from declaration_facture where not retiree", UUID.class));
        Set<UUID> attendus = new HashSet<>();
        for (FactureDeclarable f : lues) {
            if (ReglesDeclarabilite.raisonRefus(f).isEmpty() && !avecLienActif.contains(f.id())) attendus.add(f.id());
        }
        return attendus;
    }

    @Test
    void la_requete_de_proposition_et_la_fonction_pure_rendent_le_meme_verdict_sur_toute_la_matrice() {
        List<FactureDeclarable> lues = enTantQueCabinetA(() -> port.lire(toutes));
        assertThat(lues).hasSize(toutes.size());
        Set<UUID> attendus = attendus(lues);
        assertThat(attendus).as("la matrice contient des factures proposables (sinon le test serait vide)").hasSizeGreaterThanOrEqualTo(2);
        assertThat(attendus.size()).as("et des factures refusées").isLessThan(toutes.size());
        Set<UUID> proposees = new HashSet<>();
        enTantQueCabinetA(() -> port.proposables()).forEach(f -> proposees.add(f.id()));
        assertThat(proposees).isEqualTo(attendus);
    }

    @Test
    void les_comptes_de_la_pastille_et_des_factures_d_essai_ignorees_suivent_le_meme_predicat() {
        List<FactureDeclarable> lues = enTantQueCabinetA(() -> port.lire(toutes));
        Set<UUID> attendus = attendus(lues);
        assertThat(enTantQueCabinetA(() -> port.compterProposables())).isEqualTo(attendus.size());
        long essaiIgnorees = lues.stream().filter(f -> f.pecId() != null && !f.avoir() && !f.annulee() && f.essai()).count();
        assertThat(essaiIgnorees).isGreaterThan(0);
        assertThat(enTantQueCabinetA(() -> port.compterEssaiIgnorees())).isEqualTo(essaiIgnorees);
    }

    @Test
    void le_compte_en_alerte_du_jpql_et_la_fonction_pure_d_alerte_rendent_le_meme_verdict_pour_chaque_seuil() {
        LocalDate jour = LocalDate.parse("2026-12-07");
        List<FactureDeclarable> proposees = enTantQueCabinetA(() -> port.proposables());
        assertThat(proposees).isNotEmpty();
        for (int seuil : new int[]{1, 5, 15, 16, 17, 20, 30, 36, 37, 38, 100, 365}) {
            long pur = proposees.stream().filter(f -> AlerteADeclarer.enAlerte(AlerteADeclarer.ancienneteJours(f.dateDerniereSeance(), jour), seuil)).count();
            long jpql = enTantQueCabinetA(() -> port.compterProposablesAvant(jour.minusDays(seuil)));
            assertThat(jpql).as("seuil %d : même verdict que la fonction pure", seuil).isEqualTo(pur);
        }
    }

    @Test
    void la_requete_de_proposition_ne_voit_que_les_factures_du_cabinet_courant() {
        List<FactureDeclarable> proposeesChezB = TenantContext.executerPour(cabinetB.id(), () -> tx.execute(s -> port.proposables()));
        assertThat(proposeesChezB).isEmpty();
        List<FactureDeclarable> luesChezB = TenantContext.executerPour(cabinetB.id(), () -> tx.execute(s -> port.lire(toutes)));
        assertThat(luesChezB).as("lire par identifiant : aucune facture de A chez B").isEmpty();
    }
}
