package tn.kine.patient.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;
import tn.kine.patient.domain.Consentement;
import tn.kine.patient.domain.ConsentementRepository;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.domain.PatientRepository;

/**
 * Jeu de démonstration FICTIF des patients (profil demo, ADR-013, plan S2 section 6). Réservé au chargeur de démo ({@code tn.kine.demo},
 * règle ArchUnit R7) ; n'existe pas hors du profil demo. Noms inventés (« nom » = qualificatif irréel), pièces {@code 0000xxxx} ou
 * {@code XX000xxx}, affiliations {@code 9900xxxx}, téléphones {@code 00 000 xxx} : aucun lien avec une personne réelle, rien n'est tiré de
 * données réelles.
 *
 * <p>Déterministe (mêmes valeurs à chaque chargement, identifiants dérivés du code P01 à P20 : {@link #idDe(String)}, réutilisés par les
 * démos de S3, S4 et S6a) et idempotent (rien n'est écrit si le cabinet a déjà des patients). Écrit par le même code que les cas d'usage
 * (chiffrement et index aveugles réels), sans ligne d'audit automatique : le journal de démo reste maîtrisé par {@code AuditAmorcageDemo}.
 * Le tenant est fixé par {@link TenantContext#executerPour} AVANT l'ouverture de la transaction (la session Hibernate le résout à l'ouverture).
 */
@Service
@Profile("demo")
public class PatientDemo {

    public static final String VERSION_TEXTE = VersionsTexteConsentement.COURANTE;

    private enum Consent { DONNE, NON_RECUEILLI, RETIRE }

    private record Fiche(String code, String nom, String prenom, TypePiece typePiece, String piece, String affiliation, TypeAssure type,
                         String medecin, String pathologie, Consent consentement, boolean archive, boolean sansNaissance) {}

    private static final String MEDECIN = "Dr Imaginaire";
    private static final String CERVICALGIE = "cervicalgie (exemple)";
    private static final String LOMBALGIE = "lombalgie (exemple)";
    private static final TypeAssure PRINCIPAL = TypeAssure.ASSURE_PRINCIPAL;

    /** Cabinet A : P01 à P20 (le tableau du plan S2 section 6 fait foi). */
    private static final List<Fiche> CABINET_A = List.of(
            new Fiche("P01", "Fictif", "Amel", TypePiece.CIN, "00000001", "99000001", PRINCIPAL, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P02", "Fictif", "Karim", TypePiece.CIN, "00000002", "99000001", TypeAssure.AYANT_DROIT, MEDECIN, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("P03", "Fictif", "Nour", null, null, "99000001", TypeAssure.AYANT_DROIT, null, CERVICALGIE, Consent.NON_RECUEILLI, false, false),
            new Fiche("P04", "Imaginaire", "Sami", TypePiece.CIN, "00000004", "99000004", PRINCIPAL, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P05", "Imaginaire", "Leila", TypePiece.CIN, "00000005", "99000005", PRINCIPAL, MEDECIN, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("P06", "Inventé", "Walid", TypePiece.PASSEPORT, "XX000006", "99000006", PRINCIPAL, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P07", "Inventée", "Hana", TypePiece.CIN, "00000007", "99000007", PRINCIPAL, MEDECIN, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("P08", "Ben Salah", "Exemple", TypePiece.CIN, "00000008", null, null, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P09", "Simulé", "Mariem", TypePiece.CIN, "00000009", null, null, null, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P10", "Simulé", "Tarek", TypePiece.PASSEPORT, "XX000010", null, null, MEDECIN, CERVICALGIE, Consent.NON_RECUEILLI, false, false),
            new Fiche("P11", "Témoin", "Salma", null, null, null, null, null, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("P12", "Témoin", "Bilel", TypePiece.CIN, "00000012", "99000012", PRINCIPAL, null, null, Consent.DONNE, false, false),
            new Fiche("P13", "Modèle", "Ines", null, null, null, null, null, null, Consent.DONNE, false, false),
            new Fiche("P14", "Modèle", "Fares", TypePiece.CIN, "00000014", "99000014", PRINCIPAL, MEDECIN, LOMBALGIE, Consent.RETIRE, false, false),
            new Fiche("P15", "Bouazza", "Hédi", TypePiece.CIN, "00000015", null, null, MEDECIN, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("P16", "تجريبي", "سلمى", TypePiece.CIN, "00000016", null, null, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P17", "Anonyme", "Moez", TypePiece.CIN, "00000017", "99000017", PRINCIPAL, MEDECIN, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("P18", "Anonyme", "Dorra", TypePiece.CIN, "00000018", "99000018", PRINCIPAL, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("P19", "Fictif", "Rafik", TypePiece.CIN, "00000019", "99000019", PRINCIPAL, MEDECIN, CERVICALGIE, Consent.DONNE, true, false),
            new Fiche("P20", "Fictif", "Sarra", TypePiece.CIN, "00000020", null, null, MEDECIN, LOMBALGIE, Consent.DONNE, false, true));

    /** Cabinet B (démo d'isolation) : B01 a la MÊME pièce 00000008 que P08, sans aucun avertissement entre cabinets. */
    private static final List<Fiche> CABINET_B = List.of(
            new Fiche("B01", "Ben Salah", "Exemple", TypePiece.CIN, "00000008", null, null, MEDECIN, LOMBALGIE, Consent.DONNE, false, false),
            new Fiche("B02", "Factice", "Wafa", TypePiece.CIN, "00000102", "99000102", PRINCIPAL, MEDECIN, CERVICALGIE, Consent.DONNE, false, false),
            new Fiche("B03", "Simulé", "Yassine", null, null, null, null, null, LOMBALGIE, Consent.NON_RECUEILLI, false, false));

    private final PatientRepository patients;
    private final ConsentementRepository consentements;
    private final FabriqueValeurs fabrique;
    private final PlatformTransactionManager transactions;
    private final Clock clock;

    public PatientDemo(PatientRepository patients, ConsentementRepository consentements, Hmac hmac, PlatformTransactionManager transactions, Clock clock) {
        this.patients = patients;
        this.consentements = consentements;
        this.fabrique = new FabriqueValeurs(hmac);
        this.transactions = transactions;
        this.clock = clock;
    }

    /** Identifiant déterministe d'un patient de démonstration (P01 à P20, B01 à B03) : le même dans toutes les bases de démo. */
    public static UUID idDe(String code) {
        return UUID.nameUUIDFromBytes(("kine-demo-patient:" + code).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Charge les patients du cabinet A puis du cabinet B, chacun dans sa propre transaction et sous son propre tenant. À appeler HORS
     * de toute transaction ouverte (le tenant d'une session est fixé à son ouverture).
     *
     * @param auteurA identifiant d'un utilisateur du cabinet A (recueille et retire les consentements)
     * @param auteurB identifiant d'un utilisateur du cabinet B
     */
    public void charger(UUID cabinetA, UUID auteurA, UUID cabinetB, UUID auteurB) {
        chargerCabinet(cabinetA, auteurA, CABINET_A);
        chargerCabinet(cabinetB, auteurB, CABINET_B);
    }

    private void chargerCabinet(UUID cabinetId, UUID auteur, List<Fiche> fiches) {
        TenantContext.executerPour(cabinetId, () -> new TransactionTemplate(transactions).execute(statut -> {
            if (patients.existsByCabinetId(cabinetId)) return null; // idempotent : le jeu est déjà là
            Instant maintenant = clock.instant();
            List<Fiche> ordre = new ArrayList<>(fiches);
            for (int i = 0; i < ordre.size(); i++) {
                Fiche f = ordre.get(i);
                Patient p = Patient.creer(idDe(f.code()), fabrique.valeurs(cabinetId, donnees(f, i + 1)), maintenant.minus(Duration.ofDays(30 - i)));
                if (f.archive()) p.archiver(maintenant.minus(Duration.ofDays(2)));
                patients.saveAndFlush(p);
                consentement(f, p.getId(), auteur, maintenant, i);
            }
            return null;
        }));
    }

    private void consentement(Fiche f, UUID patientId, UUID auteur, Instant maintenant, int rang) {
        if (f.consentement() == Consent.NON_RECUEILLI) return;
        Consentement c = Consentement.recueillir(patientId, VERSION_TEXTE, auteur, maintenant.minus(Duration.ofDays(28 - rang)));
        if (f.consentement() == Consent.RETIRE) c.retirer(maintenant.minus(Duration.ofDays(5)), auteur);
        consentements.save(c);
    }

    private static DonneesPatient donnees(Fiche f, int rang) {
        String telephone = String.format("00 000 %03d", f.code().startsWith("B") ? 100 + rang : rang);
        LocalDate naissance = f.sansNaissance() ? null : LocalDate.of(1960 + rang, 1 + rang % 12, 1 + rang % 28);
        String adresse = rang % 2 == 1 ? rang + " rue Imaginaire, Ville Fictive" : null;
        return new DonneesPatient(f.nom(), f.prenom(), naissance, telephone, adresse, f.typePiece(), f.piece(), f.affiliation(), f.type(),
                f.pathologie(), f.medecin());
    }
}
