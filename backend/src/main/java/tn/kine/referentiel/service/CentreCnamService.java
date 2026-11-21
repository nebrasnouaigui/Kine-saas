package tn.kine.referentiel.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.referentiel.domain.CentreCnam;
import tn.kine.referentiel.domain.CentreCnamRepository;

/**
 * Seul point d'entrée du référentiel des centres CNAM (ADR-026) : lecture seule, sans cache applicatif, jamais audité (donnée publique
 * hors cabinet). Les autres modules n'importent ni l'entité ni le repository. Un code inconnu n'est jamais une erreur ici : l'appelant
 * avertit (plan S4).
 */
@Service
public class CentreCnamService {

    private final CentreCnamRepository centres;

    public CentreCnamService(CentreCnamRepository centres) {
        this.centres = centres;
    }

    @Transactional(readOnly = true)
    public List<CentreCnamVue> lister() {
        return centres.findAllByOrderByCodeAsc().stream().map(CentreCnamService::vue).toList();
    }

    /** Noms par code, ACTIFS OU NON, en UNE requête ; les codes absents du référentiel n'apparaissent pas dans la carte. */
    @Transactional(readOnly = true)
    public Map<String, String> nomsParCodes(Collection<String> codes) {
        Set<String> utiles = codes.stream().filter(c -> c != null && !c.isBlank()).map(String::trim).collect(Collectors.toSet());
        if (utiles.isEmpty()) return Map.of();
        Map<String, String> noms = new HashMap<>();
        centres.findByCodeIn(utiles).forEach(c -> noms.put(c.getCode().trim(), c.getNom()));
        return noms;
    }

    @Transactional(readOnly = true)
    public boolean existe(String code) {
        return code != null && !code.isBlank() && centres.findByCode(code.trim()).isPresent();
    }

    private static CentreCnamVue vue(CentreCnam c) {
        return new CentreCnamVue(c.getCode().trim(), c.getNom(), c.getCodePostal(), c.isActif());
    }
}
