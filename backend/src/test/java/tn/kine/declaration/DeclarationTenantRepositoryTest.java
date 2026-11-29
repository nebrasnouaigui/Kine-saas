package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.domain.Declaration;
import tn.kine.declaration.domain.DeclarationFacture;
import tn.kine.declaration.domain.DeclarationFactureRepository;
import tn.kine.declaration.domain.DeclarationRepository;
import tn.kine.declaration.domain.StatutDeclaration;

/**
 * S7a (ADR-002, plan 11.2) : les repositories de la déclaration portent le cabinet en PARAMÈTRE ET sont filtrés par {@code @TenantId} (double ceinture). Même avec le
 * cabinet PROPRIÉTAIRE passé en paramètre, une requête faite sous le tenant d'un autre cabinet, ou sous AUCUN tenant, ne rend RIEN. Contrôle positif : sous le bon tenant, la
 * ligne est là.
 */
class DeclarationTenantRepositoryTest extends DeclarationTestBase {

    @Autowired DeclarationRepository declarations;
    @Autowired DeclarationFactureRepository liens;
    @Autowired TransactionTemplate tx;
    @Autowired tn.kine.facturation.domain.FactureRepository factures;

    private UUID declarationA;
    private UUID factureA;

    @BeforeEach
    void preparer() throws Exception {
        UUID patient = patientDe(connecte(KINE_A), "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        declarationA = declarationSql(cabinetA.id(), kineA.id(), "13", "BROUILLON");
        lienSql(cabinetA.id(), kineA.id(), declarationA, f);
        factureA = f.id();
    }

    private <T> T sous(UUID tenant, Supplier<T> requete) {
        return TenantContext.executerPour(tenant, () -> tx.execute(s -> requete.get()));
    }

    private void toutesLesRequetesDeA(UUID tenant, boolean visible) {
        UUID a = cabinetA.id();
        Optional<Declaration> parId = sous(tenant, () -> declarations.findByIdAndCabinetId(declarationA, a));
        Optional<Declaration> verrouillee = sous(tenant, () -> declarations.findByIdForUpdate(declarationA, a));
        List<Declaration> parIds = sous(tenant, () -> declarations.findByCabinetIdAndIdIn(a, List.of(declarationA)));
        long page = sous(tenant, () -> declarations.findByCabinetId(a, PageRequest.of(0, 10)).getTotalElements());
        long pageStatut = sous(tenant, () -> declarations.findByCabinetIdAndStatut(a, StatutDeclaration.BROUILLON, PageRequest.of(0, 10)).getTotalElements());
        List<DeclarationFacture> actifs = sous(tenant, () -> liens.liensActifs(declarationA, a));
        List<DeclarationFacture> actifsDeclarations = sous(tenant, () -> liens.liensActifsDeDeclarations(List.of(declarationA), a));
        List<DeclarationFacture> actifsFactures = sous(tenant, () -> liens.liensActifsDeFactures(List.of(factureA), a));
        Optional<DeclarationFacture> lien = sous(tenant, () -> liens.lienActif(declarationA, factureA, a));
        assertThat(parId.isPresent()).as("findByIdAndCabinetId").isEqualTo(visible);
        assertThat(verrouillee.isPresent()).as("findByIdForUpdate").isEqualTo(visible);
        assertThat(parIds.isEmpty()).as("findByCabinetIdAndIdIn").isEqualTo(!visible);
        assertThat(page).as("findByCabinetId").isEqualTo(visible ? 1 : 0);
        assertThat(pageStatut).as("findByCabinetIdAndStatut").isEqualTo(visible ? 1 : 0);
        assertThat(actifs.isEmpty()).as("liensActifs").isEqualTo(!visible);
        assertThat(actifsDeclarations.isEmpty()).as("liensActifsDeDeclarations").isEqualTo(!visible);
        assertThat(actifsFactures.isEmpty()).as("liensActifsDeFactures").isEqualTo(!visible);
        assertThat(lien.isPresent()).as("lienActif").isEqualTo(visible);
    }

    @Test
    void sous_le_bon_tenant_la_declaration_et_son_lien_sont_visibles_controle_positif() {
        toutesLesRequetesDeA(cabinetA.id(), true);
    }

    @Test
    void sous_le_tenant_de_l_autre_cabinet_rien_n_est_rendu_meme_avec_le_cabinet_proprietaire_en_parametre() {
        toutesLesRequetesDeA(cabinetB.id(), false);
    }

    @Test
    void sous_aucun_tenant_rien_n_est_rendu() {
        toutesLesRequetesDeA(TenantContext.AUCUN, false);
    }

    @Test
    void une_declaration_creee_sous_un_tenant_porte_ce_cabinet_et_pas_un_autre() {
        UUID id = UUID.randomUUID();
        sous(cabinetB.id(), () -> declarations.saveAndFlush(Declaration.creer(id, "13", kineB.id(), java.time.Instant.parse("2026-12-07T10:00:00Z"))));
        assertThat(sql("select cabinet_id::text from declaration where id = ?", id)).isEqualTo(cabinetB.id().toString());
    }

    @org.junit.jupiter.api.RepeatedTest(5)
    void findPecIds_rend_les_pec_distinctes_triees_et_filtrees_par_cabinet() throws Exception {
        UUID patient = patientDe(connecte(KINE_A), "Hela");
        java.util.ArrayList<UUID> ids = new java.util.ArrayList<>();
        java.util.Set<UUID> pecs = new java.util.HashSet<>();
        for (int i = 0; i < 12; i++) {
            FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Hela", "13", LocalDate.parse("2026-12-01").plusDays(i));
            ids.add(f.id());
            pecs.add(f.pec());
        }
        ids.add(factureA);
        ids.add(ids.get(0)); // un doublon d'identifiant ne double pas la PEC
        List<UUID> rendu = sous(cabinetA.id(), () -> factures.findPecIds(ids, cabinetA.id()));
        assertThat(rendu).as("une ligne par PEC").doesNotHaveDuplicates().hasSize(pecs.size() + 1);
        // ordre déterministe, celui de l'index uuid de PostgreSQL (octets, donc ordre des chaînes hexadécimales minuscules) : la lecture ne dépend pas d'un hasard de plan
        assertThat(rendu.stream().map(UUID::toString).toList()).isSorted();
        assertThat(sous(cabinetB.id(), () -> factures.findPecIds(ids, cabinetA.id()))).as("sous le tenant d'un autre cabinet : rien").isEmpty();
    }
}
