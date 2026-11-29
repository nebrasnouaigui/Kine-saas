package tn.kine.cabinet.service;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.FuseauCabinet;
import tn.kine.cabinet.domain.Cabinet;
import tn.kine.cabinet.domain.CabinetRepository;
import tn.kine.commun.duree.ReglesDuree;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.montant.Millimes;

@Service
public class CabinetService implements FuseauCabinet {

    private static final ZoneId FUSEAU_DEFAUT = ZoneId.of("Africa/Tunis");
    static final String CHAMP_DUREE = "dureeSeanceDefautMinutes";
    static final String CHAMP_TVA = "tauxTvaBp";
    static final String CHAMP_TARIF = "tarifSeanceDefautMillimes";
    static final String CHAMP_IDENTIFIANT_FISCAL = "identifiantFiscal";
    static final String CHAMP_ADRESSE = "adresse";
    static final String CHAMP_SEUIL_DECLARATION = "seuilAlerteDeclarationJours";
    static final int SEUIL_DECLARATION_MIN = 1;
    static final int SEUIL_DECLARATION_MAX = 365;
    static final int TVA_MAX_BP = 10_000;
    static final int IDENTIFIANT_FISCAL_MAX = 40;
    static final int ADRESSE_MAX = 200;

    private final CabinetRepository repository;
    private final AuditService audit;
    private final Clock clock;
    private final FacturationReelle facturationReelle;

    public CabinetService(CabinetRepository repository, AuditService audit, Clock clock, FacturationReelle facturationReelle) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
        this.facturationReelle = facturationReelle;
    }

    @Transactional
    public CabinetInfo creer(String nom, String fuseau) {
        try {
            ZoneId.of(fuseau);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("fuseau invalide");
        }
        return versInfo(repository.save(new Cabinet(nom, fuseau, clock.instant())));
    }

    @Transactional(readOnly = true)
    public Optional<CabinetInfo> trouver(UUID id) {
        return repository.findById(id).map(CabinetService::versInfo);
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneId fuseau(UUID cabinetId) {
        return repository.findById(cabinetId).map(c -> ZoneId.of(c.getFuseau())).orElse(FUSEAU_DEFAUT);
    }

    /** Paramètres du cabinet donné (le cabinet du principal : les contrôleurs ne passent jamais un identifiant venu de l'URL). */
    @Transactional(readOnly = true)
    public ParametresCabinet parametres(UUID cabinetId) {
        return repository.findById(cabinetId).map(c -> parametres(c, facturationReelle.reelle(c.getId()))).orElseThrow(RessourceIntrouvable::new);
    }

    /**
     * Paramètres de facturation du jeu de DÉMONSTRATION (profil demo, appelé par le seul chargeur de démo) : sans audit, sans utilisateur authentifié. Ne touche
     * JAMAIS le mode essai (l'API ne peut pas le lever).
     */
    @Transactional
    public void parametrerFacturationPourDemo(UUID cabinetId, long tarifParDefautMillimes, String identifiantFiscal, String adresse) {
        Cabinet cabinet = repository.findById(cabinetId).orElseThrow(RessourceIntrouvable::new);
        cabinet.definirTarifSeanceDefautMillimes(tarifParDefautMillimes);
        cabinet.definirIdentifiantFiscal(identifiantFiscal);
        cabinet.definirAdresse(adresse);
        repository.save(cabinet);
    }

    /**
     * Modifie les paramètres. Les champs nuls sont inchangés ; si rien ne change réellement, ni écriture ni audit. Les bornes sont toutes vérifiées AVANT
     * la moindre écriture et TOUTES les erreurs sont rapportées ensemble (jamais la valeur rejetée). Un changement n'affecte aucune série, aucun rendez-vous
     * ni aucun document déjà émis (la TVA est copiée sur chaque facture). Audit UPDATE_CABINET_PARAMETRES : {@code details = {champ: {ancien, nouveau}}},
     * valeurs du cabinet (jamais de donnée de patient).
     */
    @Transactional
    public ParametresCabinet modifierParametres(UUID cabinetId, ModificationParametres demande) {
        Cabinet cabinet = repository.findById(cabinetId).orElseThrow(RessourceIntrouvable::new);
        List<ErreurChamp> erreurs = new ArrayList<>();
        Integer duree = null;
        if (demande.dureeSeanceDefautMinutes() != null) {
            try {
                duree = ReglesDuree.verifier(demande.dureeSeanceDefautMinutes(), CHAMP_DUREE);
            } catch (ValidationMetier e) {
                erreurs.addAll(e.erreurs());
            }
        }
        Integer taux = demande.tauxTvaBp();
        if (taux != null && (taux < 0 || taux > TVA_MAX_BP)) erreurs.add(new ErreurChamp(CHAMP_TVA, "OUT_OF_RANGE"));
        Long tarif = demande.tarifSeanceDefautMillimes();
        if (tarif != null && (tarif <= 0 || tarif > Millimes.MAX_TARIF)) erreurs.add(new ErreurChamp(CHAMP_TARIF, "OUT_OF_RANGE"));
        if (demande.identifiantFiscal() != null && demande.identifiantFiscal().strip().length() > IDENTIFIANT_FISCAL_MAX) {
            erreurs.add(new ErreurChamp(CHAMP_IDENTIFIANT_FISCAL, "INVALID_LENGTH"));
        }
        if (demande.adresse() != null && demande.adresse().strip().length() > ADRESSE_MAX) erreurs.add(new ErreurChamp(CHAMP_ADRESSE, "INVALID_LENGTH"));
        Integer seuil = demande.seuilAlerteDeclarationJours();
        if (seuil != null && (seuil < SEUIL_DECLARATION_MIN || seuil > SEUIL_DECLARATION_MAX)) erreurs.add(new ErreurChamp(CHAMP_SEUIL_DECLARATION, "OUT_OF_RANGE"));
        if (!erreurs.isEmpty()) throw new ValidationMetier(erreurs);

        Map<String, Object> details = new LinkedHashMap<>();
        if (duree != null && duree != cabinet.getDureeSeanceDefautMinutes()) {
            details.put(CHAMP_DUREE, changement(cabinet.getDureeSeanceDefautMinutes(), duree));
            cabinet.definirDureeSeanceDefautMinutes(duree);
        }
        if (taux != null && taux != cabinet.getTauxTvaBp()) {
            details.put(CHAMP_TVA, changement(cabinet.getTauxTvaBp(), taux));
            cabinet.definirTauxTvaBp(taux);
        }
        if (tarif != null && !tarif.equals(cabinet.getTarifSeanceDefautMillimes())) {
            details.put(CHAMP_TARIF, changement(cabinet.getTarifSeanceDefautMillimes(), tarif));
            cabinet.definirTarifSeanceDefautMillimes(tarif);
        }
        if (demande.identifiantFiscal() != null) {
            String nouveau = nullSiVide(demande.identifiantFiscal());
            if (!Objects.equals(nouveau, cabinet.getIdentifiantFiscal())) {
                details.put(CHAMP_IDENTIFIANT_FISCAL, changement(cabinet.getIdentifiantFiscal(), nouveau));
                cabinet.definirIdentifiantFiscal(nouveau);
            }
        }
        if (demande.adresse() != null) {
            String nouvelle = nullSiVide(demande.adresse());
            if (!Objects.equals(nouvelle, cabinet.getAdresse())) {
                details.put(CHAMP_ADRESSE, changement(cabinet.getAdresse(), nouvelle));
                cabinet.definirAdresse(nouvelle);
            }
        }
        if (seuil != null && seuil != cabinet.getSeuilAlerteDeclarationJours()) {
            details.put(CHAMP_SEUIL_DECLARATION, changement(cabinet.getSeuilAlerteDeclarationJours(), seuil));
            cabinet.definirSeuilAlerteDeclarationJours(seuil);
        }
        if (!details.isEmpty()) {
            repository.save(cabinet);
            audit.enregistrer(AuditAction.UPDATE_CABINET_PARAMETRES, TypeRessource.CABINET, cabinet.getId(), null, details);
        }
        return parametres(cabinet, facturationReelle.reelle(cabinet.getId()));
    }

    private static Map<String, Object> changement(Object ancien, Object nouveau) {
        Map<String, Object> m = new LinkedHashMap<>(); // Map.of refuserait les valeurs nulles (champ jamais renseigné, ou effacé)
        m.put("ancien", ancien);
        m.put("nouveau", nouveau);
        return m;
    }

    private static String nullSiVide(String valeur) {
        String v = valeur.strip();
        return v.isEmpty() ? null : v;
    }

    private static ParametresCabinet parametres(Cabinet c, boolean reelle) {
        return new ParametresCabinet(c.getFuseau(), c.getDureeSeanceDefautMinutes(), c.getTauxTvaBp(), c.getTarifSeanceDefautMillimes(),
                c.getIdentifiantFiscal(), c.getAdresse(), reelle, c.getSeuilAlerteDeclarationJours());
    }

    private static CabinetInfo versInfo(Cabinet c) {
        return new CabinetInfo(c.getId(), c.getNom(), c.getFuseau(), c.isActif());
    }
}
