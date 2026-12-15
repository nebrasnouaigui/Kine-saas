package tn.kine.patient;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tn.kine.support.ClientHttp;

/** Aucune donnée de patient dans les logs (nom, prénom, téléphone, pièce, affiliation, adresse, clinique), succès comme erreurs. FICTIF. */
class LogsPatientSansDonneesTest extends PatientTestBase {

    private static final List<String> SECRETS = List.of("Zorglub", "Quenelle", "00000101", "0000 0101", "00000001", "99000001", "Rue-Imaginaire-42",
            "lombalgie-fictive", "Dr-Introuvable", "XX000006");

    @Test
    void creer_lire_chercher_modifier_consentir_et_provoquer_des_erreurs_ne_journalise_aucune_donnee() throws Exception {
        Logger racine = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        List<String> noms = List.of("tn.kine", "org.springframework.web", "org.springframework.security", "org.springframework.transaction",
                "org.springframework.orm", "org.springframework.data");
        Map<String, Level> niveaux = new HashMap<>();
        for (String n : noms) {
            Logger l = (Logger) LoggerFactory.getLogger(n);
            niveaux.put(n, l.getLevel());
            l.setLevel(Level.DEBUG);
        }
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        racine.addAppender(appender);
        try {
            ClientHttp secretaire = connecte("secretaire.a@a.example.test");
            Map<String, Object> fiche = avec(corps("Zorglub", "Quenelle", "00 000 101"), "adresse", "Rue-Imaginaire-42", "typePiece", "CIN",
                    "numeroPiece", "00000001", "numeroAffiliation", "99000001", "typeAssure", "ASSURE_PRINCIPAL", "pathologie", "lombalgie-fictive",
                    "medecinPrescripteur", "Dr-Introuvable");
            UUID id = creer(secretaire, fiche);
            secretaire.post(API, fiche); // doublon : 409
            secretaire.post(API, avec(corps("", "Quenelle"), "numeroPiece", "XX000006")); // validation : 400
            secretaire.get(API + "/" + id);
            secretaire.get(API + "?q=Zorglub");
            secretaire.get(API + "?numeroPiece=00000001&numeroAffiliation=99000001");
            secretaire.put(API + "/" + id, avec(fiche, "version", 0, "prenom", "Quenelle2"));
            secretaire.put(API + "/" + id, avec(fiche, "version", 0)); // 409 de version
            secretaire.post(API + "/" + id + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON"));
            connecte("kine.a@a.example.test").get("/api/v1/audit-logs?patientId=" + id);

            List<ILoggingEvent> evenements = new ArrayList<>(appender.list);
            assertThat(evenements).isNotEmpty();
            for (ILoggingEvent e : evenements) {
                String tout = e.getFormattedMessage() + " " + e.getMDCPropertyMap() + " "
                        + (e.getThrowableProxy() == null ? "" : e.getThrowableProxy().getMessage());
                for (String secret : SECRETS) {
                    assertThat(tout).as("log %s / %s", e.getLoggerName(), secret).doesNotContain(secret);
                }
                assertThat(tout).doesNotContain("Zorglub").doesNotContain("Quenelle");
            }
        } finally {
            racine.detachAppender(appender);
            niveaux.forEach((n, v) -> ((Logger) LoggerFactory.getLogger(n)).setLevel(v));
        }
    }
}
