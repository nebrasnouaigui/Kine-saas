package tn.kine.commun.numerotation;

import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.tenant.TenantContext;

/**
 * Allocation de numéros SANS TROU (ADR-016 amendé) : une ligne de compteur par (cabinet, type, clé), incrémentée dans la MÊME transaction que
 * l'insertion du document. Le verrou de ligne pris par l'UPSERT sérialise les allocations concurrentes ; un rollback annule l'incrément, donc le
 * numéro est réattribué : aucun trou. Une séquence SQL ne ferait pas cela (non transactionnelle).
 * C'est la SEULE requête SQL directe du code (exception à l'ADR-002, règle ArchUnit R3) : elle est entièrement paramétrée, porte le cabinet en
 * paramètre, et refuse un cabinet différent de celui de la session (échec fermé). Ordre des verrous : le compteur est le DERNIER verrou pris
 * (après praticien, PEC, rendez-vous, encaissement : ADR-024 v0.3).
 */
@Component
public class Numerotation {

    private static final Pattern CLE_VALIDE = Pattern.compile("[0-9A-Za-z_-]{1,40}");

    private static final String ALLOCATION = "insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, ?, ?, 1)"
            + " on conflict (cabinet_id, type, cle) do update set dernier_numero = compteur_numerotation.dernier_numero + 1"
            + " returning dernier_numero";

    private final JdbcTemplate jdbc;

    public Numerotation(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Alloue le numéro suivant. Exige une transaction ouverte (sinon le verrou serait relâché avant l'insertion du document).
     *
     * @throws IllegalStateException si le cabinet demandé n'est pas celui de la session
     * @throws IllegalArgumentException si la clé est vide ou hors format
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int allouer(UUID cabinetId, TypeNumero type, String cle) {
        if (cabinetId == null || !cabinetId.equals(TenantContext.courant())) {
            throw new IllegalStateException("allocation de numéro hors du cabinet courant");
        }
        if (type == null || cle == null || !CLE_VALIDE.matcher(cle).matches()) {
            throw new IllegalArgumentException("clé de numérotation invalide");
        }
        Integer numero = jdbc.queryForObject(ALLOCATION, Integer.class, cabinetId, type.name(), cle);
        if (numero == null) throw new IllegalStateException("allocation sans résultat");
        return numero;
    }
}
