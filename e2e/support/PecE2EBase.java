package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Base des tests S4 : patients FICTIFS uniques, séries futures (lun/mer/ven 18h00, que la démo n'occupe pas), PEC préparées par l'API. */
public abstract class PecE2EBase extends AgendaE2EBase {
    protected static final List<DayOfWeek> LMV = List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    /** Série de n séances de 30 min, lun/mer/ven à 18h00, à partir du lundi de la semaine {@code semaines} (> 0). Retourne le JSON de création. */
    protected JsonNode serie(UUID patient, int n, int semaines) {
        return AgendaApi.creerSerie(kine, AgendaApi.serie(patient, n, LMV, LocalTime.of(18, 0), 30, AgendaApi.lundiDans(semaines)));
    }

    protected LocalDate lundi(int semaines) {
        return AgendaApi.lundiDans(semaines);
    }

    protected JsonNode pec(UUID patient, int prescrites) {
        return PecApi.creerComplete(kine, patient, prescrites);
    }

    /** Chemin de l'URL courante du navigateur. */
    protected String chemin() {
        return java.net.URI.create(driver.getCurrentUrl()).getPath();
    }
}
