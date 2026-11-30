package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.facturation.FacturePecTestBase;
import tn.kine.support.ClientHttp;

/**
 * Outils communs des tests de la déclaration CNAM (S7a). Données FICTIVES : patients « Fictif », PEC 13/2026/000n ou 99/2026/000n, montants 115 000 / 107 477 / 7 523
 * (dix séances au tarif CNAM fictif de 11 500), e-mails en {@code @example.test}. Les factures « SQL » sont insérées par le rôle PROPRIÉTAIRE (comme l'exploitant ou
 * un test de migration) : elles donnent la maîtrise des dates, des montants, du bureau et du caractère d'essai que l'API de facturation n'offre pas.
 */
public abstract class DeclarationTestBase extends FacturePecTestBase {

    protected static final String DECLARATIONS = "/api/v1/declarations";
    protected static final String A_DECLARER = "/api/v1/factures-a-declarer";

    /** Une facture CNAM insérée en SQL : sa PEC, son patient et son numéro affiché (par exemple {@code 0001/2026}, ou {@code E-0001/2026} pour un essai). */
    protected record FactureSql(UUID id, UUID pec, UUID patient, String numeroAffiche) {}

    private int sequencePec = 0;
    private int sequencePatient = 0;

    // ---------------------------------------------------------------------------------------------------------------------------------------- API

    protected ResultActions creerDeclaration(ClientHttp c, String bureau) throws Exception {
        Map<String, Object> corps = new LinkedHashMap<>();
        if (bureau != null) corps.put("bureauCnam", bureau);
        return c.post(DECLARATIONS, corps);
    }

    protected UUID declarationCreee(ClientHttp c, String bureau) throws Exception {
        return UUID.fromString(lire(creerDeclaration(c, bureau).andExpect(status().isCreated()), "$.id"));
    }

    protected ResultActions detail(ClientHttp c, UUID declaration) throws Exception {
        return c.get(DECLARATIONS + "/" + declaration);
    }

    protected ResultActions changerBureau(ClientHttp c, UUID declaration, String bureau) throws Exception {
        return c.put(DECLARATIONS + "/" + declaration + "/bureau", Map.of("bureauCnam", bureau));
    }

    protected ResultActions ajouter(ClientHttp c, UUID declaration, UUID... factures) throws Exception {
        return ajouter(c, declaration, List.of(factures));
    }

    protected ResultActions ajouter(ClientHttp c, UUID declaration, List<UUID> factures) throws Exception {
        List<String> ids = new ArrayList<>();
        factures.forEach(f -> ids.add(f.toString()));
        return c.post(DECLARATIONS + "/" + declaration + "/factures", Map.of("factureIds", ids));
    }

    protected ResultActions retirer(ClientHttp c, UUID declaration, UUID facture) throws Exception {
        return c.post(DECLARATIONS + "/" + declaration + "/factures/" + facture + "/retrait", Map.of());
    }

    protected ResultActions confirmerDeclaration(ClientHttp c, UUID declaration) throws Exception {
        return c.post(DECLARATIONS + "/" + declaration + "/confirmation", Map.of());
    }

    /** Dépôt ; {@code dateDepot} nul = corps vide (défaut : le jour du cabinet). */
    protected ResultActions deposer(ClientHttp c, UUID declaration, String dateDepot) throws Exception {
        return c.post(DECLARATIONS + "/" + declaration + "/depot", dateDepot == null ? Map.of() : Map.of("dateDepot", dateDepot));
    }

    protected ResultActions cloturer(ClientHttp c, UUID declaration) throws Exception {
        return c.post(DECLARATIONS + "/" + declaration + "/cloture", Map.of());
    }

    protected ResultActions facturesImprimables(ClientHttp c, UUID declaration) throws Exception {
        return c.get(DECLARATIONS + "/" + declaration + "/factures-imprimables");
    }

    protected ResultActions memoiresSeances(ClientHttp c, UUID declaration) throws Exception {
        return c.get(DECLARATIONS + "/" + declaration + "/memoires-seances");
    }

    protected ResultActions fichier(ClientHttp c, UUID declaration) throws Exception {
        return c.get(DECLARATIONS + "/" + declaration + "/fichier");
    }

    /** Une déclaration du bureau, avec ces factures, confirmée par l'API (le code DEC est alloué). */
    protected UUID declarationConfirmee(ClientHttp c, String bureau, FactureSql... factures) throws Exception {
        UUID d = declarationCreee(c, bureau);
        List<UUID> ids = new ArrayList<>();
        for (FactureSql f : factures) ids.add(f.id());
        ajouter(c, d, ids).andExpect(status().isOk());
        confirmerDeclaration(c, d).andExpect(status().isOk());
        return d;
    }

    /**
     * Empreinte de TOUT ce qu'un geste pourrait écrire : déclarations, liens, PEC (statut, version, mise à jour), factures, lignes d'audit métier (hors connexions), compteurs.
     * Deux empreintes égales = rien n'a été écrit entre les deux (ne pas lire par l'API entre les deux : une lecture écrit une ligne d'audit).
     */
    protected String empreinte() {
        return proprietaire().queryForObject("select md5(concat_ws('|',"
                + " (select coalesce(string_agg(d::text, ',' order by d.id), '') from declaration d),"
                + " (select coalesce(string_agg(l::text, ',' order by l.id), '') from declaration_facture l),"
                + " (select coalesce(string_agg(p.id || p.statut_cycle || p.version || p.updated_at, ',' order by p.id), '') from prise_en_charge p),"
                + " (select coalesce(string_agg(f::text, ',' order by f.id), '') from facture f),"
                + " (select count(*) from audit_log a where a.action not in ('LOGIN', 'LOGOUT')),"
                + " (select coalesce(string_agg(c::text, ',' order by c.cabinet_id, c.type, c.cle), '') from compteur_numerotation c)))", String.class);
    }

    /** Les colonnes d'une PEC que le dépôt NE DOIT PAS changer (tout sauf statut_cycle, mise à jour et version). */
    protected String pecSaufCycle(UUID pec) {
        return proprietaire().queryForObject("select concat_ws('|', patient_id, responsable_id, bureau_cnam, annee, numero_ordre, nb_prescrites, nb_autorisees, statut_accord,"
                + " tarif_cnam_millimes, frequence_par_semaine, confirmee_le, confirmee_par, created_at) from prise_en_charge where id = ?", String.class, pec);
    }

    protected ResultActions proposees(ClientHttp c, UUID declaration) throws Exception {
        return c.get(DECLARATIONS + "/" + declaration + "/factures-proposees");
    }

    protected ResultActions aDeclarer(ClientHttp c) throws Exception {
        return c.get(A_DECLARER);
    }

    protected ResultActions resumeADeclarer(ClientHttp c) throws Exception {
        return c.get(A_DECLARER + "/resume");
    }

    // ---------------------------------------------------------------------------------------------------------------------------------------- SQL

    /** Un patient (par l'API, donc chiffré comme en production) ; le nom copié sur les factures SQL est « Fictif {prenom} ». */
    protected UUID patientDe(ClientHttp c, String prenom) throws Exception {
        return patientCnam(c, prenom + (++sequencePatient));
    }

    /**
     * Facture CNAM (FACTURE EMISE) d'une PEC nouvelle (bureau donné, CONFIRMEE), insérée par le propriétaire. {@code derniere} est la date de la dernière séance
     * (ancienneté de l'alerte). Numéro = suivant de la suite (cabinet, essai) de l'année 2026.
     */
    protected FactureSql factureCnam(UUID cabinet, UUID kine, UUID patient, String prenom, String bureau, boolean essai, LocalDate derniere, long ttc, long ht, long tva) {
        UUID pec = UUID.randomUUID();
        int ordre = 100 + (++sequencePec); // numéros d'ordre 101, 102... : jamais ceux des PEC créées par l'API des tests (1, 2...) dans le même bureau
        proprietaire().update("insert into prise_en_charge (id, cabinet_id, patient_id, responsable_id, bureau_cnam, annee, numero_ordre, nb_prescrites,"
                + " frequence_par_semaine, statut_cycle) values (?, ?, ?, ?, ?, 2026, ?, 10, 3, 'CONFIRMEE')", pec, cabinet, patient, kine, bureau, ordre);
        Integer numero = proprietaire().queryForObject("select coalesce(max(numero), 0) + 1 from facture where cabinet_id = ? and essai = ? and annee = 2026",
                Integer.class, cabinet, essai);
        UUID id = UUID.randomUUID();
        insererFacture(id, cabinet, kine, patient, pec, "FACTURE", essai, numero, null, null, "EMISE", ttc, ht, tva, prenom, bureau, ordre, derniere);
        return new FactureSql(id, pec, patient, (essai ? "E-" : "") + String.format("%04d/2026", numero));
    }

    /** Facture réelle de 115 000 millimes (HT 107 477, TVA 7 523) : dix séances à 11 500, TVA 7 % calculée sur le total. */
    protected FactureSql factureReelle(UUID cabinet, UUID kine, UUID patient, String prenom, String bureau, LocalDate derniere) {
        return factureCnam(cabinet, kine, patient, prenom, bureau, false, derniere, 115_000, 107_477, 7_523);
    }

    /** L'AVOIR d'une facture SQL (montants opposés, même PEC) : l'origine passe à ANNULEE, comme le fait l'avoir de l'API. */
    protected UUID avoirSql(UUID cabinet, UUID kine, FactureSql origine, boolean essai) {
        Integer numero = proprietaire().queryForObject("select coalesce(max(numero), 0) + 1 from facture where cabinet_id = ? and essai = ? and annee = 2026",
                Integer.class, cabinet, essai);
        UUID id = UUID.randomUUID();
        insererFacture(id, cabinet, kine, origine.patient(), origine.pec(), "AVOIR", essai, numero, origine.id(), "AUTRE", "EMISE", -115_000, -107_477, -7_523,
                "Avoir", "13", 1, LocalDate.parse("2026-12-11"));
        proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", origine.id());
        return id;
    }

    private void insererFacture(UUID id, UUID cabinet, UUID kine, UUID patient, UUID pec, String type, boolean essai, int numero, UUID origine, String motif,
                                String statut, long ttc, long ht, long tva, String prenom, String bureau, int ordrePec, LocalDate derniere) {
        proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id, facture_origine_id,"
                + " statut, motif_avoir, taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation, client_nom, emetteur_nom, cree_par,"
                + " pec_id, praticien_id, praticien_nom, pec_code, base, nb_seances, date_premiere_seance, date_derniere_seance)"
                + " values (?, ?, ?, ?, 2026, ?, DATE '2026-12-07', ?, NULL, ?, ?, ?, 700, ?, ?, ?, NULL, ?, 'Cabinet fictif', ?,"
                + " ?, ?, 'Kine A', ?, 'PART_CNAM', 10, ?, ?)",
                id, cabinet, type, essai, numero, patient, origine, statut, motif, ttc, ht, tva, "Fictif " + prenom, kine, pec, kine,
                bureau + "/2026/" + String.format("%04d", ordrePec), derniere.minusDays(20), derniere);
        // le compteur de numérotation suit : une facture émise ensuite par l'API reçoit le numéro SUIVANT (jamais un doublon)
        proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, ?, '2026', ?)"
                + " on conflict (cabinet_id, type, cle) do update set dernier_numero = greatest(compteur_numerotation.dernier_numero, excluded.dernier_numero)",
                cabinet, essai ? "FACTURE_ESSAI" : "FACTURE", numero);
    }

    /** Une déclaration insérée par le propriétaire dans l'état donné (BROUILLON, ou CONFIRMEE avec son code : l'API du lot 1 ne sait pas confirmer). */
    protected UUID declarationSql(UUID cabinet, UUID kine, String bureau, String statut) {
        UUID id = UUID.randomUUID();
        if ("BROUILLON".equals(statut)) {
            proprietaire().update("insert into declaration (id, cabinet_id, bureau_cnam, statut, creee_le, cree_par) values (?, ?, ?, 'BROUILLON', now(), ?)",
                    id, cabinet, bureau, kine);
        } else {
            proprietaire().update("insert into declaration (id, cabinet_id, bureau_cnam, statut, code_annee, code_mois, code_numero, creee_le, cree_par, confirmee_le)"
                    + " values (?, ?, ?, 'CONFIRMEE', 2026, 12, 1, now(), ?, now())", id, cabinet, bureau, kine);
        }
        return id;
    }

    /** Un lien actif inséré par le propriétaire (la facture doit être une facture CNAM réelle de ce cabinet). */
    protected UUID lienSql(UUID cabinet, UUID kine, UUID declaration, FactureSql facture) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into declaration_facture (id, cabinet_id, declaration_id, facture_id, pec_id, type_facture, essai, ajoutee_le, ajoutee_par)"
                + " values (?, ?, ?, ?, ?, 'FACTURE', false, now(), ?)", id, cabinet, declaration, facture.id(), facture.pec(), kine);
        return id;
    }

    protected int liensActifs(UUID declaration) {
        return compter("select count(*) from declaration_facture where declaration_id = ? and not retiree", declaration);
    }

    /** Contrôle de cohérence (alerte du runbook, jamais de correction) : par déclaration, la somme SQL des TTC des liens actifs. */
    protected long sommeTtcSql(UUID declaration) {
        Long n = proprietaire().queryForObject("select coalesce(sum(f.total_ttc_millimes), 0) from declaration_facture l join facture f on f.id = l.facture_id"
                + " where l.declaration_id = ? and not l.retiree", Long.class, declaration);
        return n == null ? 0 : n;
    }

    /** Exécute un ordre SQL avec le rôle APPLICATIF (kine_app) : c'est ce que fait l'application, avec ses seuls droits. */
    protected static void enTantQueApplication(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    protected static void refuseParLesDroits(String sql) {
        assertThatThrownBy(() -> enTantQueApplication(sql)).isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).as(sql).isEqualTo("42501"));
    }

    /** La BASE refuse l'ordre : SQLSTATE et NOM de la contrainte violée (jamais le texte du message). */
    protected static void refuseParLaBase(String sqlState, String contrainte, Runnable ordre) {
        assertThatThrownBy(ordre::run).satisfies(e -> {
            SQLException s = Contraintes.sql(e).orElseThrow(() -> new AssertionError("pas de SQLException dans " + e));
            assertThat(s.getSQLState()).as("SQLSTATE").isEqualTo(sqlState);
            assertThat(Contraintes.nom(s)).as("contrainte").isEqualTo(contrainte);
        });
    }
}
