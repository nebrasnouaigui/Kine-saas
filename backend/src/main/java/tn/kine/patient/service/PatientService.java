package tn.kine.patient.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.NomsUtilisateurs;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.TypePiece;
import tn.kine.patient.domain.Consentement;
import tn.kine.patient.domain.ConsentementRepository;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.domain.PatientRepository;
import tn.kine.patient.domain.ValeursPatient;
import tn.kine.patient.service.DetecteurDoublon.ChampEnDoublon;
import tn.kine.patient.service.DetecteurDoublon.FicheIndexee;

/**
 * Cas d'usage patient (S2). Toutes les lectures sont filtrées par cabinet (ADR-002). Les lectures NE SONT PAS {@code readOnly} :
 * elles écrivent l'audit dans la même transaction (échec fermé : si l'audit échoue, la lecture échoue, ADR-006).
 * Jamais de donnée de patient dans les logs ni dans {@code details} de l'audit.
 */
@Service
public class PatientService {

    private static final ZoneId FUSEAU_DEFAUT = ZoneId.of("Africa/Tunis");

    private final PatientRepository patients;
    private final ConsentementRepository consentements;
    private final AuditService audit;
    private final NomsUtilisateurs nomsUtilisateurs;
    private final CabinetService cabinets;
    private final FabriqueValeurs fabrique;
    private final PolitiquePatient politique;
    private final Clock clock;

    public PatientService(PatientRepository patients, ConsentementRepository consentements, AuditService audit, NomsUtilisateurs nomsUtilisateurs,
                          CabinetService cabinets, Hmac hmac, PolitiquePatient politique, Clock clock) {
        this.patients = patients;
        this.consentements = consentements;
        this.audit = audit;
        this.nomsUtilisateurs = nomsUtilisateurs;
        this.cabinets = cabinets;
        this.fabrique = new FabriqueValeurs(hmac);
        this.politique = politique;
        this.clock = clock;
    }

    private static UtilisateurCourant utilisateur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage patient sans utilisateur authentifié"));
    }

    // ---- création ----

    /** @param confirmerDoublon crée malgré un doublon détecté (409 DOUBLON_PATIENT sinon) */
    @Transactional
    public FichePatient creer(DonneesPatient brut, boolean confirmerDoublon) {
        UUID cabinetId = utilisateur().cabinetId();
        ValeursPatient v = valeurs(cabinetId, valider(cabinetId, brut));
        if (!confirmerDoublon) verifierDoublons(cabinetId, UUID.randomUUID(), v, true, true);
        Patient p = patients.save(Patient.creer(v, clock.instant()));
        audit.enregistrer(AuditAction.CREATE_PATIENT, TypeRessource.PATIENT, p.getId(), p.getId(), Map.of());
        return fiche(cabinetId, p);
    }

    // ---- lecture ----

    @Transactional
    public FichePatient lire(UUID id) {
        UUID cabinetId = utilisateur().cabinetId();
        Patient p = trouver(cabinetId, id);
        audit.enregistrer(AuditAction.READ_PATIENT, TypeRessource.PATIENT, p.getId(), p.getId(), Map.of());
        return fiche(cabinetId, p);
    }

    // ---- modification ----

    @Transactional
    public FichePatient modifier(UUID id, long version, DonneesPatient brut, boolean confirmerDoublon) {
        UUID cabinetId = utilisateur().cabinetId();
        Patient p = trouver(cabinetId, id);
        if (p.getVersion() == null || p.getVersion() != version) {
            throw new Conflit("VERSION_CONFLICT");
        }
        ValeursPatient v = valeurs(cabinetId, valider(cabinetId, brut));
        if (!confirmerDoublon) {
            // même règle qu'à la création, seulement si la pièce, l'affiliation OU le type d'assuré change (et seuls ces champs sont signalés)
            boolean pieceChange = !Objects.equals(p.getPieceBidx(), v.pieceBidx());
            boolean affiliationChange = !Objects.equals(p.getAffiliationBidx(), v.affiliationBidx()) || p.getTypeAssure() != v.typeAssure();
            if (pieceChange || affiliationChange) verifierDoublons(cabinetId, p.getId(), v, pieceChange, affiliationChange);
        }
        List<String> champs = p.appliquer(v, clock.instant());
        if (champs.isEmpty()) {
            return fiche(cabinetId, p); // rien n'a changé : ni écriture, ni nouvelle version, ni audit
        }
        patients.saveAndFlush(p); // flush : la version incrémentée est celle de la réponse ; un verrou concurrent échoue ici
        audit.enregistrer(AuditAction.UPDATE_PATIENT, TypeRessource.PATIENT, p.getId(), p.getId(), Map.of("champs", champs));
        return fiche(cabinetId, p);
    }

    // ---- recherche ----

    @Transactional
    public PagePatients rechercher(String q, String numeroPiece, TypePiece typePiece, String numeroAffiliation, int page, int size) {
        UUID cabinetId = utilisateur().cabinetId();
        List<String> piece = new ArrayList<>();
        String pieceSaisie = DonneesPatient.propre(numeroPiece);
        if (pieceSaisie != null) {
            for (TypePiece t : typePiece == null ? TypePiece.values() : new TypePiece[] {typePiece}) {
                String bidx = fabrique.indexPiece(cabinetId, t, pieceSaisie);
                if (bidx != null) piece.add(bidx);
            }
            if (piece.isEmpty()) return new PagePatients(List.of(), page, size, 0); // valeur sans caractère exploitable : rien ne correspond
        }
        String affiliationSaisie = DonneesPatient.propre(numeroAffiliation);
        String affiliation = null;
        if (affiliationSaisie != null) {
            affiliation = fabrique.indexAffiliation(cabinetId, affiliationSaisie);
            if (affiliation == null) return new PagePatients(List.of(), page, size, 0);
        }
        Page<Patient> resultat = patients.rechercher(cabinetId, NormalisationRecherche.mots(q), piece, affiliation, page, size);
        Set<UUID> avecConsentement = idsAvecConsentement(cabinetId, resultat.getContent());
        List<PatientResume> contenu = resultat.getContent().stream().map(p -> resume(p, avecConsentement.contains(p.getId()))).toList();
        // details : le nombre de résultats seulement, jamais le terme ni les valeurs recherchées.
        audit.enregistrer(AuditAction.SEARCH_PATIENT, TypeRessource.PATIENT, null, null, Map.of("resultats", resultat.getTotalElements()));
        return new PagePatients(contenu, page, size, resultat.getTotalElements());
    }

    // ---- doublons (plan S2 2.3) ----

    /**
     * Compare aux autres patients NON archivés du cabinet (index aveugles : jamais de clair, jamais d'autre cabinet). Seuls les champs
     * qui viennent de changer sont comparés. Lève 409 DOUBLON_PATIENT avec les résumés des fiches existantes et les champs en doublon.
     */
    private void verifierDoublons(UUID cabinetId, UUID idPropre, ValeursPatient v, boolean comparerPiece, boolean comparerAffiliation) {
        Map<UUID, Patient> candidats = new LinkedHashMap<>();
        if (comparerPiece && v.pieceBidx() != null) {
            patients.findAllByCabinetIdAndPieceBidxAndArchiveLeIsNull(cabinetId, v.pieceBidx()).forEach(c -> candidats.put(c.getId(), c));
        }
        if (comparerAffiliation && v.affiliationBidx() != null) {
            patients.findAllByCabinetIdAndAffiliationBidxAndArchiveLeIsNull(cabinetId, v.affiliationBidx()).forEach(c -> candidats.put(c.getId(), c));
        }
        FicheIndexee nouvelle = new FicheIndexee(idPropre, comparerPiece ? v.pieceBidx() : null,
                comparerAffiliation ? v.affiliationBidx() : null, v.typeAssure());
        Set<ChampEnDoublon> champs = EnumSet.noneOf(ChampEnDoublon.class);
        List<Patient> existants = new ArrayList<>();
        for (Patient c : candidats.values()) {
            Set<ChampEnDoublon> communs = DetecteurDoublon.champsEnDoublon(nouvelle,
                    new FicheIndexee(c.getId(), c.getPieceBidx(), c.getAffiliationBidx(), c.getTypeAssure()));
            if (!communs.isEmpty()) {
                champs.addAll(communs);
                existants.add(c);
            }
        }
        if (champs.isEmpty()) return;
        existants.sort(Comparator.comparing((Patient c) -> c.getNom().toLowerCase(Locale.ROOT)).thenComparing(c -> c.getPrenom().toLowerCase(Locale.ROOT))
                .thenComparing(Patient::getId));
        Set<UUID> avecConsentement = idsAvecConsentement(cabinetId, existants);
        throw new ConflitAvecDetails("DOUBLON_PATIENT", Map.of(
                "patientsExistants", existants.stream().map(c -> resume(c, avecConsentement.contains(c.getId()))).toList(),
                "champsEnDoublon", champs.stream().map(Enum::name).toList()));
    }

    // ---- aides ----

    Patient trouver(UUID cabinetId, UUID id) {
        return patients.findByIdAndCabinetIdAndArchiveLeIsNull(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
    }

    /** Valide (politique, formats, date) et renvoie les données nettoyées ; lève 400 VALIDATION_ERROR sinon. */
    DonneesPatient valider(UUID cabinetId, DonneesPatient brut) {
        ZoneId fuseau = cabinets.trouver(cabinetId).map(c -> ZoneId.of(c.fuseau())).orElse(FUSEAU_DEFAUT);
        List<ErreurChamp> erreurs = ValidationPatient.valider(politique, brut, LocalDate.now(clock.withZone(fuseau)));
        if (!erreurs.isEmpty()) throw new ValidationMetier(erreurs);
        return brut.nettoyees();
    }

    ValeursPatient valeurs(UUID cabinetId, DonneesPatient d) {
        return fabrique.valeurs(cabinetId, d);
    }

    Set<UUID> idsAvecConsentement(UUID cabinetId, List<Patient> liste) {
        if (liste.isEmpty()) return Set.of();
        return Set.copyOf(consentements.patientsAvecConsentement(cabinetId, liste.stream().map(Patient::getId).collect(Collectors.toSet())));
    }

    PatientResume resume(Patient p, boolean consentementRecueilli) {
        return Resumes.de(p, consentementRecueilli, politique);
    }

    FichePatient fiche(UUID cabinetId, Patient p) {
        Optional<Consentement> dernier = consentements.findFirstByCabinetIdAndPatientIdOrderByRecueilliLeDescIdAsc(cabinetId, p.getId());
        ConsentementVue vue = dernier.map(c -> vue(cabinetId, c)).orElse(null);
        boolean recueilli = dernier.isPresent() && dernier.get().getRetireLe() == null;
        return new FichePatient(p.getId(), p.getNom(), p.getPrenom(), p.getDateNaissance(), p.getTelephone(), p.getAdresse(), p.getTypePiece(),
                p.getNumeroPiece(), p.getNumeroAffiliation(), p.getTypeAssure(), p.getPathologie(), p.getMedecinPrescripteur(),
                p.getVersion() == null ? 0 : p.getVersion(), p.getCreatedAt(), recueilli, vue, FicheCompletude.champsManquants(p, politique));
    }

    ConsentementVue vue(UUID cabinetId, Consentement c) {
        String nom = nomsUtilisateurs.noms(cabinetId, List.of(c.getRecueilliPar())).get(c.getRecueilliPar());
        return new ConsentementVue(c.getId(), c.getVersionTexte(), c.getRecueilliLe(), c.getRecueilliPar(), nom, c.getRetireLe());
    }
}
