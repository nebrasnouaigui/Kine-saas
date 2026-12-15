package tn.kine.rendezvous;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tn.kine.support.ClientHttp;

/**
 * Courses réelles (BUG-1 de la recette S3) : des requêtes simultanées sur le même créneau du même praticien. Le perdant doit TOUJOURS
 * recevoir 409 CRENEAU_OCCUPE (jamais 500 : deadlock 40P01 entre deux insertions sur la contrainte d'exclusion), un seul gagne, la série
 * perdante est annulée en entier et l'audit reste cohérent. Chaque tour utilise une période à lui (14 jours d'écart). Données fictives.
 */
class CoursesCreneauTest extends AgendaTestBase {

    private static final int TOURS = 50;
    private static final LocalDate DEPART = LocalDate.parse("2026-12-07"); // un lundi

    private record Reponse(int statut, String corps) {}

    private static LocalDate lundi(int tour) {
        return DEPART.plusDays(14L * tour);
    }

    /** Lance toutes les tâches au même instant (barrière) et rend leurs réponses. */
    private static List<Reponse> course(List<Callable<MvcResult>> taches) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(taches.size());
        try {
            CyclicBarrier depart = new CyclicBarrier(taches.size());
            List<Future<Reponse>> futurs = new ArrayList<>();
            for (Callable<MvcResult> t : taches) {
                futurs.add(pool.submit(() -> {
                    depart.await(10, TimeUnit.SECONDS);
                    MvcResult r = t.call();
                    return new Reponse(r.getResponse().getStatus(), r.getResponse().getContentAsString());
                }));
            }
            List<Reponse> reponses = new ArrayList<>();
            for (Future<Reponse> f : futurs) reponses.add(f.get(60, TimeUnit.SECONDS));
            return reponses;
        } finally {
            pool.shutdownNow();
        }
    }

    private static void verifierUnGagnant(List<Reponse> reponses, int tour, int statutGagnant) {
        long gagnants = reponses.stream().filter(r -> r.statut() == statutGagnant).count();
        assertThat(gagnants).as("tour %d : un seul gagnant, réponses %s", tour, reponses.stream().map(Reponse::statut).toList()).isEqualTo(1);
        for (Reponse r : reponses) {
            if (r.statut() == statutGagnant) continue;
            assertThat(r.statut()).as("tour %d : le perdant reçoit 409, pas 500", tour).isEqualTo(409);
            assertThat((String) JsonPath.read(r.corps(), "$.code")).isEqualTo("CRENEAU_OCCUPE");
            assertThat((List<?>) JsonPath.read(r.corps(), "$.conflits")).as("tour %d : conflits relus", tour).isNotEmpty();
        }
    }

    private List<ClientHttp> clients(int n) throws Exception {
        List<ClientHttp> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(connecte(SECRETAIRE_A));
        return l;
    }

    private Callable<MvcResult> postSerie(ClientHttp c, Map<String, Object> corps) {
        return () -> creerSerie(c, corps).andReturn();
    }

    @Test
    void deux_creations_simultanees_du_meme_creneau_un_seul_201_et_un_409_sur_50_tours() throws Exception {
        List<ClientHttp> cl = clients(2);
        UUID p1 = patient(cl.get(0), "Amel");
        UUID p2 = patient(cl.get(0), "Sami");
        for (int tour = 0; tour < TOURS; tour++) {
            String jour = lundi(tour).toString();
            List<Reponse> r = course(List.of(
                    postSerie(cl.get(0), serie(p1, 1, "MONDAY", "19:00", jour)),
                    postSerie(cl.get(1), serie(p2, 1, "MONDAY", "19:00", jour))));
            verifierUnGagnant(r, tour, 201);
        }
        assertThat(nombreRendezVous()).isEqualTo(TOURS);
        assertThat(nombreSeries()).as("aucune série orpheline").isEqualTo(TOURS);
        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isEqualTo(TOURS);
    }

    @Test
    void quatre_creations_simultanees_du_meme_creneau_un_seul_gagnant_sur_25_tours() throws Exception {
        List<ClientHttp> cl = clients(4);
        UUID p = patient(cl.get(0), "Amel");
        for (int tour = 0; tour < 25; tour++) {
            String jour = lundi(tour).toString();
            List<Callable<MvcResult>> taches = new ArrayList<>();
            for (ClientHttp c : cl) taches.add(postSerie(c, serie(p, 1, "MONDAY", "19:00", jour)));
            verifierUnGagnant(course(taches), tour, 201);
        }
        assertThat(nombreRendezVous()).isEqualTo(25);
        assertThat(nombreSeries()).isEqualTo(25);
    }

    @Test
    void deux_series_qui_se_chevauchent_creees_en_meme_temps_une_seule_passe_et_l_autre_est_annulee_en_entier() throws Exception {
        List<ClientHttp> cl = clients(2);
        UUID p1 = patient(cl.get(0), "Amel");
        UUID p2 = patient(cl.get(0), "Sami");
        for (int tour = 0; tour < TOURS; tour++) {
            String jour = lundi(tour).toString();
            // 6 séances lun/mer/ven ; la seconde série est décalée de 15 min : chaque séance chevauche une séance de l'autre
            List<Reponse> r = course(List.of(
                    postSerie(cl.get(0), serie(p1, 6, LUN_MER_VEN, "09:00", jour)),
                    postSerie(cl.get(1), serie(p2, 6, LUN_MER_VEN, "09:15", jour))));
            verifierUnGagnant(r, tour, 201);
        }
        assertThat(nombreRendezVous()).as("6 séances par tour, aucune de la série perdante").isEqualTo(6 * TOURS);
        assertThat(nombreSeries()).isEqualTo(TOURS);
        assertThat(compterAudit(cabinetA.id(), "CREATE_SERIE")).isEqualTo(TOURS);
        assertThat(compter("select count(*) from rendez_vous r where not exists (select 1 from serie_seances s where s.id = r.serie_id)")).isZero();
    }

    @Test
    void deux_deplacements_simultanes_vers_le_meme_creneau_un_seul_200_et_un_409_sur_50_tours() throws Exception {
        List<ClientHttp> cl = clients(2);
        UUID p1 = patient(cl.get(0), "Amel");
        UUID p2 = patient(cl.get(0), "Sami");
        for (int tour = 0; tour < TOURS; tour++) {
            String jour = lundi(tour).toString();
            UUID a = rendezVousUnique(cl.get(0), p1, jour, "09:00", null);
            UUID b = rendezVousUnique(cl.get(0), p2, jour, "11:00", null);
            String cible = jour + "T13:00:00Z";
            List<Reponse> r = course(List.of(
                    () -> cl.get(0).patch(RDV + "/" + a, modification(cible)).andReturn(),
                    () -> cl.get(1).patch(RDV + "/" + b, modification(cible)).andReturn()));
            verifierUnGagnant(r, tour, 200);
            assertThat(proprietaire().queryForObject("select count(*) from rendez_vous where debut = ?::timestamptz", Integer.class, cible))
                    .as("tour %d : un seul rendez-vous au créneau visé", tour).isEqualTo(1);
        }
    }

    private static Map<String, Object> modification(String debut) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("debut", debut);
        m.put("version", 0);
        return m;
    }
}
