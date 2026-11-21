package tn.kine.demo;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;

/**
 * Scénario FICTIF du journal d'accès du profil demo (ADR-013). Générateur pur et déterministe : graine fixe, aucune
 * horloge lue ici (l'instant de référence est fourni). Adresses IP dans les plages de documentation uniquement
 * (192.0.2.0/24 et 198.51.100.0/24, RFC 5737) ; aucun nom ni donnée de santé dans {@code details}.
 */
final class JournalDemo {

    /** Comptes du scénario ; la correspondance avec les e-mails est faite par {@link DemoDataLoader}. */
    enum Compte {
        KINE("192.0.2.10"), SECRETAIRE("192.0.2.21"), SANA("192.0.2.22"), RIM("198.51.100.23"), DESACTIVEE("198.51.100.24"),
        VERROUILLEE("198.51.100.25"), TEMPORAIRE("192.0.2.26"), KINE_B("192.0.2.60");

        final String ip;

        Compte(String ip) {
            this.ip = ip;
        }
    }

    /** {@code patient} : code du patient de démonstration (P01...) pour les lignes liées à une fiche ; l'identifiant est résolu par le chargeur. */
    record LigneJournal(Instant occurredAt, AuditAction action, Compte acteur, Compte cible, TypeRessource type, String ip,
                        Map<String, Object> details, String patient) {
        LigneJournal(Instant occurredAt, AuditAction action, Compte acteur, Compte cible, TypeRessource type, String ip,
                     Map<String, Object> details) {
            this(occurredAt, action, acteur, cible, type, ip, details, null);
        }
    }

    private static final String IP_INCONNUE = "198.51.100.77";
    private static final long GRAINE = 2026L;
    private static final int JOURS = 30;

    private JournalDemo() {}

    /** Journal du cabinet A : ~90 entrées sur les 30 derniers jours, du plus ancien au plus récent. */
    static List<LigneJournal> generer(Instant maintenant) {
        Instant j0 = maintenant.truncatedTo(ChronoUnit.DAYS);
        Instant limite = maintenant.minus(30, ChronoUnit.MINUTES); // les entrées « de routine » du jour restent dans le passé
        Random alea = new Random(GRAINE);
        List<LigneJournal> l = new ArrayList<>();

        // Création des comptes par le kiné, puis premier changement de mot de passe (sauf compte à mot de passe temporaire).
        Compte[] crees = {Compte.SECRETAIRE, Compte.SANA, Compte.RIM, Compte.DESACTIVEE, Compte.VERROUILLEE, Compte.TEMPORAIRE};
        int[] jourCreation = {29, 27, 25, 24, 20, 2};
        Set<Integer> joursForces = Set.of(29, 27, 25, 24, 20, 2);
        for (int i = 0; i < crees.length; i++) {
            l.add(ligne(j0, jourCreation[i], 9, 10 + i, AuditAction.CREATE_UTILISATEUR, Compte.KINE, crees[i], Compte.KINE.ip,
                    Map.of("role", "SECRETAIRE")));
        }
        int[][] changementsMdp = {{28, 0}, {26, 1}, {24, 2}, {23, 3}, {19, 4}};
        for (int[] c : changementsMdp) {
            Compte qui = crees[c[1]];
            l.add(ligne(j0, c[0], 10, 15 + c[1], AuditAction.UPDATE_UTILISATEUR, qui, qui, qui.ip, Map.of("champs", List.of("motDePasse"))));
        }

        // Désactivation d'un compte, puis tentatives de connexion refusées (compte inactif).
        l.add(ligne(j0, 10, 11, 0, AuditAction.UPDATE_UTILISATEUR, Compte.KINE, Compte.DESACTIVEE, Compte.KINE.ip, Map.of("champs", List.of("actif"))));
        for (int jour : new int[] {8, 5}) {
            l.add(ligne(j0, jour, 9, 3, AuditAction.LOGIN_ECHEC, Compte.DESACTIVEE, Compte.DESACTIVEE, Compte.DESACTIVEE.ip, Map.of("motif", "COMPTE_INACTIF")));
        }

        // Premier verrouillage (il y a 12 jours), levé par le kiné, puis reconnexion.
        for (int i = 0; i < 5; i++) {
            l.add(ligne(j0, 12, 14, 10 + i, AuditAction.LOGIN_ECHEC, Compte.VERROUILLEE, Compte.VERROUILLEE, IP_INCONNUE, Map.of("motif", "MOT_DE_PASSE")));
        }
        l.add(ligne(j0, 12, 14, 15, AuditAction.COMPTE_VERROUILLE, Compte.VERROUILLEE, Compte.VERROUILLEE, IP_INCONNUE, Map.of("dureeMinutes", 15)));
        l.add(ligne(j0, 12, 14, 40, AuditAction.UPDATE_UTILISATEUR, Compte.KINE, Compte.VERROUILLEE, Compte.KINE.ip, Map.of("champs", List.of("verrouillage"))));
        l.add(ligne(j0, 12, 14, 45, AuditAction.LOGIN, Compte.VERROUILLEE, Compte.VERROUILLEE, Compte.VERROUILLEE.ip, Map.of()));

        // Verrouillage en cours (relatif à maintenant : il correspond au verrou posé par le chargeur).
        for (int i = 0; i < 5; i++) {
            l.add(new LigneJournal(maintenant.minus(14 - i, ChronoUnit.MINUTES), AuditAction.LOGIN_ECHEC, Compte.VERROUILLEE,
                    Compte.VERROUILLEE, TypeRessource.UTILISATEUR, IP_INCONNUE, Map.of("motif", "MOT_DE_PASSE")));
        }
        l.add(new LigneJournal(maintenant.minus(10, ChronoUnit.MINUTES).plusSeconds(1), AuditAction.COMPTE_VERROUILLE, Compte.VERROUILLEE,
                Compte.VERROUILLEE, TypeRessource.UTILISATEUR, IP_INCONNUE, Map.of("dureeMinutes", 15)));

        // Quelques mots de passe erronés isolés, suivis d'une connexion réussie.
        Object[][] erreurs = {{18, Compte.RIM}, {15, Compte.SANA}, {7, Compte.SECRETAIRE}, {4, Compte.KINE}};
        for (Object[] e : erreurs) {
            Compte qui = (Compte) e[1];
            int jour = (Integer) e[0];
            l.add(ligne(j0, jour, 18, 5, AuditAction.LOGIN_ECHEC, qui, qui, qui.ip, Map.of("motif", "MOT_DE_PASSE")));
            l.add(ligne(j0, jour, 18, 6, AuditAction.LOGIN, qui, qui, qui.ip, Map.of()));
        }

        // Consultations du journal par le kiné (elles sont elles-mêmes auditées).
        for (int jour : new int[] {21, 14, 9, 6, 3, 1}) {
            l.add(new LigneJournal(j0.minus(jour, ChronoUnit.DAYS).plus(16 * 60 + jour, ChronoUnit.MINUTES), AuditAction.READ_AUDIT,
                    Compte.KINE, null, TypeRessource.AUDIT, Compte.KINE.ip, Map.of("page", 0)));
        }

        // Fiches patient (S2) : créations par la secrétaire, lectures et une modification ; P19 est archivé (« patient indisponible » au journal).
        String[] fiches = {"P01", "P02", "P03", "P04", "P05"};
        int[] jourFiche = {28, 28, 27, 26, 26};
        for (int i = 0; i < fiches.length; i++) {
            l.add(lignePatient(j0, jourFiche[i], 10, 5 * i, AuditAction.CREATE_PATIENT, Compte.SECRETAIRE, fiches[i], Map.of()));
        }
        l.add(lignePatient(j0, 19, 9, 40, AuditAction.CREATE_PATIENT, Compte.SANA, "P19", Map.of()));
        l.add(lignePatient(j0, 9, 11, 5, AuditAction.READ_PATIENT, Compte.SANA, "P19", Map.of()));
        l.add(lignePatient(j0, 5, 9, 15, AuditAction.READ_PATIENT, Compte.KINE, "P01", Map.of()));
        l.add(lignePatient(j0, 4, 14, 20, AuditAction.READ_PATIENT, Compte.KINE, "P19", Map.of()));
        l.add(lignePatient(j0, 3, 9, 30, AuditAction.READ_PATIENT, Compte.KINE, "P05", Map.of()));
        l.add(lignePatient(j0, 2, 10, 10, AuditAction.READ_PATIENT, Compte.KINE, "P08", Map.of()));
        l.add(lignePatient(j0, 6, 15, 0, AuditAction.UPDATE_PATIENT, Compte.SECRETAIRE, "P16", Map.of("champs", List.of("telephone"))));
        l.add(lignePatient(j0, 1, 9, 45, AuditAction.READ_PATIENT, Compte.SECRETAIRE, "P01", Map.of()));
        // S4 : quelques accès aux PEC (identifiants et statuts seulement, jamais de n° d'assuré)
        l.add(lignePec(j0, 4, 9, 50, AuditAction.CREATE_PEC, Compte.KINE, "P01", Map.of("nbPrescrites", 10)));
        l.add(lignePec(j0, 2, 10, 20, AuditAction.READ_PEC, Compte.KINE, "P01", Map.of()));
        l.add(lignePec(j0, 1, 11, 5, AuditAction.READ_PEC, Compte.SECRETAIRE, "P04", Map.of()));

        // Routine quotidienne : connexions et déconnexions. Fenêtres d'activité = [création, désactivation / verrouillage].
        Compte[] actifs = {Compte.SECRETAIRE, Compte.SANA, Compte.RIM, Compte.DESACTIVEE, Compte.VERROUILLEE};
        int[] premierJour = {29, 27, 25, 24, 20};
        int[] dernierJour = {0, 0, 0, 11, 1};
        for (int jour = JOURS - 1; jour >= 0; jour--) {
            if (jour % 3 == 1 || joursForces.contains(jour)) {
                routine(l, j0, jour, 8, alea.nextInt(40), AuditAction.LOGIN, Compte.KINE, limite);
            }
            if (jour % 6 == 0) {
                routine(l, j0, jour, 17, 30 + alea.nextInt(30), AuditAction.LOGOUT, Compte.KINE, limite);
            }
            for (int i = 0; i < actifs.length; i++) {
                if (jour > premierJour[i] || jour < dernierJour[i]) continue;
                if ((jour + i) % 7 == 0) routine(l, j0, jour, 8, 30 + alea.nextInt(25), AuditAction.LOGIN, actifs[i], limite);
                if (jour % 4 == 0 && (jour + i) % 2 == 0) routine(l, j0, jour, 17, alea.nextInt(30), AuditAction.LOGOUT, actifs[i], limite);
            }
        }

        l.removeIf(x -> !x.occurredAt().isBefore(maintenant));
        l.sort(Comparator.comparing(LigneJournal::occurredAt));
        return List.copyOf(l);
    }

    /** Journal du cabinet B : quelques entrées, juste de quoi montrer que rien ne traverse la frontière entre cabinets. */
    static List<LigneJournal> genererCabinetB(Instant maintenant) {
        Instant j0 = maintenant.truncatedTo(ChronoUnit.DAYS);
        List<LigneJournal> l = new ArrayList<>();
        for (int jour : new int[] {20, 13, 6}) {
            l.add(ligne(j0, jour, 8, 15, AuditAction.LOGIN, Compte.KINE_B, Compte.KINE_B, Compte.KINE_B.ip, Map.of()));
            l.add(ligne(j0, jour, 17, 45, AuditAction.LOGOUT, Compte.KINE_B, Compte.KINE_B, Compte.KINE_B.ip, Map.of()));
        }
        l.add(ligne(j0, 6, 12, 0, AuditAction.READ_AUDIT, Compte.KINE_B, null, Compte.KINE_B.ip, Map.of("page", 0)));
        l.add(lignePatient(j0, 5, 9, 30, AuditAction.READ_PATIENT, Compte.KINE_B, "B01", Map.of()));
        l.removeIf(x -> !x.occurredAt().isBefore(maintenant));
        l.sort(Comparator.comparing(LigneJournal::occurredAt));
        return List.copyOf(l);
    }

    private static void routine(List<LigneJournal> l, Instant j0, int jour, int heure, int minute, AuditAction action, Compte qui,
                                Instant limite) {
        LigneJournal x = ligne(j0, jour, heure, minute, action, qui, qui, qui.ip, Map.of());
        if (x.occurredAt().isBefore(limite)) l.add(x);
    }

    private static LigneJournal lignePatient(Instant j0, int jour, int heure, int minute, AuditAction action, Compte acteur, String patient,
                                             Map<String, Object> details) {
        Instant t = j0.minus(jour, ChronoUnit.DAYS).plus(heure * 60L + minute, ChronoUnit.MINUTES);
        return new LigneJournal(t, action, acteur, null, TypeRessource.PATIENT, acteur.ip, details, patient);
    }

    private static LigneJournal lignePec(Instant j0, int jour, int heure, int minute, AuditAction action, Compte acteur, String patient,
                                         Map<String, Object> details) {
        Instant t = j0.minus(jour, ChronoUnit.DAYS).plus(heure * 60L + minute, ChronoUnit.MINUTES);
        return new LigneJournal(t, action, acteur, null, TypeRessource.PEC, acteur.ip, details, patient);
    }

    private static LigneJournal ligne(Instant j0, int jour, int heure, int minute, AuditAction action, Compte acteur, Compte cible,
                                      String ip, Map<String, Object> details) {
        Instant t = j0.minus(jour, ChronoUnit.DAYS).plus(heure * 60L + minute, ChronoUnit.MINUTES);
        TypeRessource type = cible == null ? TypeRessource.AUDIT : TypeRessource.UTILISATEUR;
        return new LigneJournal(t, action, acteur, cible, type, ip, details);
    }
}
