package tn.kine.facturation.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.numerotation.FormatNumeroDocument;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.Facture;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.FactureSeance;
import tn.kine.facturation.domain.FactureSeanceRepository;
import tn.kine.facturation.domain.PaiementPatient;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.Recu;
import tn.kine.facturation.domain.RecuRepository;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.facturation.service.VuesFacturation.EncaissementVue;
import tn.kine.facturation.service.VuesFacturation.FactureRefVue;
import tn.kine.facturation.service.VuesFacturation.PaiementVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Assemble la vue d'une ou de plusieurs créances : paiements, reçus, solde, facture, signal de régularisation et avertissements, tous CALCULÉS (jamais
 * stockés). Les lectures sont GROUPÉES (une requête par type de donnée, jamais une par ligne) pour les listes. Aucun audit : l'appelant audite son propre
 * cas d'usage. Aucune écriture, aucun verrou.
 */
@Component
class VueurEncaissement {

    private final PaiementPatientRepository paiements;
    private final RecuRepository recus;
    private final FactureRepository factures;
    private final FactureSeanceRepository lignesFacture;
    private final RendezVousLecture seances;
    private final PatientResumeLecture patients;
    private final DeclarationDeFacture declarations;

    VueurEncaissement(PaiementPatientRepository paiements, RecuRepository recus, FactureRepository factures, FactureSeanceRepository lignesFacture,
                      RendezVousLecture seances, PatientResumeLecture patients, DeclarationDeFacture declarations) {
        this.paiements = paiements;
        this.recus = recus;
        this.factures = factures;
        this.lignesFacture = lignesFacture;
        this.seances = seances;
        this.patients = patients;
        this.declarations = declarations;
    }

    /** Patient d'une créance, ou 404 si la fiche est archivée ou indisponible (jamais 200 avec un nom vide : minimisation). */
    PatientNomVue patientOu404(UUID patientId) {
        PatientResume r = patients.resumes(List.of(patientId)).get(patientId);
        if (r == null) throw new RessourceIntrouvable();
        return new PatientNomVue(patientId, r.nom(), r.prenom());
    }

    /** Vue d'UNE créance dont la séance courante et le patient sont déjà lus par l'appelant. {@code courante} est nulle si la séance a disparu. */
    EncaissementVue vue(Encaissement e, SeancePourEncaissement courante, PatientNomVue patient) {
        List<PaiementPatient> lignes = paiements.findByEncaissementIdInAndCabinetIdOrderByCreatedAtAscIdAsc(List.of(e.getId()), TenantContext.courant());
        Map<UUID, Recu> recusParPaiement = recusParPaiement(lignes);
        FactureRefVue facture = factures.findFacturesDe(List.of(e.getId()), TenantContext.courant()).stream().findFirst().map(VueurEncaissement::ref).orElse(null);
        FactureRefVue factureCnam = facturesCnamParSeance(List.of(e.getRendezVousId())).get(e.getRendezVousId());
        return assembler(e, courante, patient, lignes, recusParPaiement, facture, factureCnam);
    }

    /**
     * Vues de PLUSIEURS créances (listes : impayés), en UNE requête par type de donnée. Un patient archivé ou indisponible garde sa ligne (le solde du cabinet
     * doit rester complet) avec un nom et un prénom VIDES.
     */
    List<EncaissementVue> vues(List<Encaissement> encaissements) {
        if (encaissements.isEmpty()) return List.of();
        UUID cabinetId = TenantContext.courant();
        List<UUID> ids = encaissements.stream().map(Encaissement::getId).toList();
        Map<UUID, List<PaiementPatient>> lignes = new HashMap<>();
        List<PaiementPatient> toutes = paiements.findByEncaissementIdInAndCabinetIdOrderByCreatedAtAscIdAsc(ids, cabinetId);
        toutes.forEach(p -> lignes.computeIfAbsent(p.getEncaissementId(), k -> new ArrayList<>()).add(p));
        Map<UUID, Recu> recusParPaiement = recusParPaiement(toutes);
        Map<UUID, FactureRefVue> cnamParSeance = facturesCnamParSeance(encaissements.stream().map(Encaissement::getRendezVousId).toList());
        Map<UUID, FactureRefVue> facturesParEncaissement = new HashMap<>();
        for (Facture f : factures.findFacturesDe(ids, cabinetId)) facturesParEncaissement.putIfAbsent(f.getEncaissementId(), ref(f)); // la plus récente d'abord
        Map<UUID, SeancePourEncaissement> courantes = seances.pourEncaissement(new LinkedHashSet<>(encaissements.stream().map(Encaissement::getRendezVousId).toList()));
        Map<UUID, PatientResume> resumes = patients.resumes(new LinkedHashSet<>(encaissements.stream().map(Encaissement::getPatientId).toList()));
        List<EncaissementVue> vues = new ArrayList<>();
        for (Encaissement e : encaissements) {
            PatientResume r = resumes.get(e.getPatientId());
            PatientNomVue patient = r == null ? new PatientNomVue(e.getPatientId(), "", "") : new PatientNomVue(e.getPatientId(), r.nom(), r.prenom());
            vues.add(assembler(e, courantes.get(e.getRendezVousId()), patient, lignes.getOrDefault(e.getId(), List.of()), recusParPaiement,
                    facturesParEncaissement.get(e.getId()), cnamParSeance.get(e.getRendezVousId())));
        }
        return vues;
    }

    /** La facture CNAM ACTIVE de chaque séance qui en a une (D-69) : UNE requête de lignes et UNE de factures, quel que soit le nombre de séances. */
    private Map<UUID, FactureRefVue> facturesCnamParSeance(List<UUID> rendezVousIds) {
        UUID cabinetId = TenantContext.courant();
        List<FactureSeance> actives = lignesFacture.findActivesParRendezVous(new LinkedHashSet<>(rendezVousIds), cabinetId);
        if (actives.isEmpty()) return Map.of();
        Map<UUID, Facture> parId = new HashMap<>();
        factures.findActivesParIds(actives.stream().map(FactureSeance::getFactureId).distinct().toList(), cabinetId).forEach(f -> parId.put(f.getId(), f));
        Map<UUID, DeclarationDeFacture.RefDeclaration> declarees = declarations.actuelles(parId.keySet()); // S7a : UNE requête de liens, quel que soit le nombre de factures
        Map<UUID, FactureRefVue> resultat = new HashMap<>();
        for (FactureSeance l : actives) {
            Facture f = parId.get(l.getFactureId());
            if (f != null) resultat.put(l.getRendezVousId(), ref(f).avecDeclaration(declarees.get(f.getId())));
        }
        return resultat;
    }

    Map<UUID, Recu> recusParPaiement(List<PaiementPatient> lignes) {
        if (lignes.isEmpty()) return Map.of();
        Map<UUID, Recu> resultat = new HashMap<>();
        recus.findByPaiementIdInAndCabinetId(lignes.stream().map(PaiementPatient::getId).toList(), TenantContext.courant())
                .forEach(r -> resultat.put(r.getPaiementId(), r));
        return resultat;
    }

    private EncaissementVue assembler(Encaissement e, SeancePourEncaissement courante, PatientNomVue patient, List<PaiementPatient> lignes,
                                      Map<UUID, Recu> recusParPaiement, FactureRefVue facture, FactureRefVue factureCnam) {
        Regularisation regularisation = courante == null ? Regularisation.AUCUNE
                : RegularisationCalcul.evaluer(e.getPecId(), e.isHorsAccord(), courante.pecId(), courante.horsAccord());
        List<AvertissementEncaissement> avertissements = new ArrayList<>();
        if (e.getPecId() != null && !e.isHorsAccord() && e.getPartCnamMillimes() == 0) avertissements.add(AvertissementEncaissement.TARIF_PEC_MANQUANT);
        if (regularisation.requise()) avertissements.add(AvertissementEncaissement.PART_CNAM_A_REGULARISER);
        Millimes paye = Millimes.ZERO;
        Millimes annule = Millimes.ZERO;
        List<PaiementVue> vuesPaiements = new ArrayList<>();
        for (PaiementPatient p : lignes) {
            if (p.getType() == TypePaiement.PAIEMENT) paye = paye.plus(Millimes.de(p.getMontantMillimes()));
            else annule = annule.plus(Millimes.de(p.getMontantMillimes()));
            Recu recu = recusParPaiement.get(p.getId());
            vuesPaiements.add(vuePaiement(p, recu == null ? null : recu.getId()));
        }
        Millimes reste = Millimes.de(e.getResteAChargeMillimes());
        return new EncaissementVue(e.getId(), e.getVersion() == null ? 0 : e.getVersion(), e.getRendezVousId(), patient, e.getPecId(), e.isHorsAccord(),
                courante == null ? null : courante.debut(), e.getTarifTotalMillimes(), e.getPartCnamMillimes(), e.getResteAChargeMillimes(),
                SoldeCalcul.totalPaye(paye, annule).valeur(), SoldeCalcul.solde(reste, paye, annule).valeur(), e.getStatut(),
                PolitiqueDocumentPatient.typeDocument(e.getPecId(), e.isHorsAccord()), vuesPaiements, facture, factureCnam, regularisation, avertissements);
    }

    static PaiementVue vuePaiement(PaiementPatient p, UUID recuId) {
        return new PaiementVue(p.getId(), p.getType().name(), p.getMontantMillimes(), p.getMode(), p.getDatePaiement(), p.getAnnulePaiementId(), recuId,
                p.getCreatedAt());
    }

    private static FactureRefVue ref(Facture f) {
        return new FactureRefVue(f.getId(), FormatNumeroDocument.facture(f.getAnnee(), f.getNumero(), f.isEssai()), f.getStatut().name(), f.getType().name(),
                f.isEssai());
    }
}
