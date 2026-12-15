package tn.kine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import tn.kine.patient.ChampManquant;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;
import tn.kine.patient.service.DetecteurDoublon.ChampEnDoublon;
import tn.kine.support.AbstractApiTest;

/**
 * Test de contrat (ADR-008) : springdoc contre docs/architecture/openapi.yaml (v0.7). Périmètre S1 (config, auth, utilisateurs, audit), S2
 * (patients, consentements) et S3 (séries, rendez-vous, praticiens, paramètres du cabinet) : chemins, méthodes, paramètres de requête,
 * propriétés, required, nullable, énumérations. Les allOf du contrat sont aplatis avant comparaison (springdoc génère des schémas à plat).
 * S3b (jours fériés du cabinet) : chemins /cabinet/jours-feries, schémas JourFerie, JourFerieEcriture, JourFerieSaute, et dans SerieRequest,
 * SimulationSerie, SerieCreee les champs sauterJoursFeries et joursFeriesSautes (SCHEMAS_S3).
 * Les propriétés des stories pas encore codées (S4 : pecId, pec, horsAccord, confirmerHorsAccord ; S6a : tauxTvaBp, tarifSeanceDefautMillimes)
 * sont écartées de la comparaison : le contrat les décrit, le code ne les a pas encore.
 */
class ContratOpenApiTest extends AbstractApiTest {

    static final List<String> SCHEMAS_S1 = List.of("LoginRequest", "ChangerMotDePasse", "Moi", "Utilisateur",
            "CreerUtilisateur", "ModifierUtilisateur", "AuditLog", "PageAuditLog", "ConfigPublique");

    static final List<String> SCHEMAS_S2 = List.of("PatientEcriture", "PatientModification", "PatientResume", "Patient", "PagePatientResume",
            "ConsentementRequest", "Consentement");

    static final List<String> SCHEMAS_S3 = List.of("PraticienResume", "ParametresCabinet", "ModifierParametresCabinet", "SerieRequest", "Occurrence",
            "SimulationSerie", "SerieCreee", "RendezVous", "ModifierRendezVous", "ChangerStatut");

    /** S4 (PEC, référentiel, rattachement rétroactif, PatientRef). PecEcriture n'est pas un schéma généré (allOf) : voir pec_ecriture_est_le_socle_de_creation_et_modification. */
    static final List<String> SCHEMAS_S4 = List.of("Pec", "PecResume", "PagePecResume", "PecCreation", "PecModification", "AccordRequest", "VersionRequest",
            "Compteurs", "PecPreSaisie", "CentreCnam", "PatientRef", "SerieResume", "RattacherRendezVous", "RattacherSerie", "ResumePec");

    static final Set<String> CHEMINS_S4 = Set.of("/pec/pre-saisie", "/pec", "/pec/{id}", "/pec/{id}/accord", "/pec/{id}/confirmation",
            "/pec/{id}/reouverture", "/pec/{id}/rattachements", "/referentiels/centres-cnam", "/rendez-vous/{id}/pec");

    /** S3b (jours fériés du cabinet). */
    static final List<String> SCHEMAS_S3B = List.of("JourFerie", "JourFerieEcriture", "JourFerieSaute");

    static final Set<String> CHEMINS_S3B = Set.of("/cabinet/jours-feries", "/cabinet/jours-feries/{id}");

    /** Propriétés du contrat qui appartiennent à une tranche pas encore codée, par schéma (S6a T1 a livré les paramètres de facturation : plus aucune). */
    static final Map<String, Set<String>> PROPRIETES_HORS_S3 = Map.of();

    /** S6a, tranches T1 à T8 livrées : chemins et MÉTHODES livrés (seul /encaissements/a-ouvrir, P2, reste marqué x-livraison, hors de ce test). */
    static final Map<String, Set<String>> CHEMINS_S6A_LIVRES = Map.ofEntries(
            Map.entry("/encaissements", Set.of("post", "get")),
            Map.entry("/encaissements/{id}", Set.of("get")),
            Map.entry("/encaissements/{id}/facture", Set.of("post")),
            Map.entry("/factures/{id}", Set.of("get")),
            Map.entry("/factures/{id}/avoir", Set.of("post")),
            Map.entry("/encaissements/{id}/paiements", Set.of("post")),
            Map.entry("/recus/{id}", Set.of("get")),
            Map.entry("/paiements/{id}/annulation", Set.of("post")),
            Map.entry("/encaissements/{id}/corriger", Set.of("post")),
            Map.entry("/caisse", Set.of("get")),
            Map.entry("/patients/{id}/solde", Set.of("get")));

    static final List<String> SCHEMAS_S6A_LIVRES = List.of("OuvrirEncaissement", "PatientNom", "Regularisation", "FactureRef", "Encaissement",
            "AvoirRequest", "Facture", "Paiement", "PaiementRequest", "Recu", "PaiementEmis", "PageEncaissement", "CorrigerRequest", "LigneCaisse", "TotauxParMode", "Caisse", "SoldePatient");

    /** Chemins S3 explicites (les chemins de S4 sont dans CHEMINS_S4). */
    static final Set<String> CHEMINS_S3 = Set.of("/series/simulation", "/series", "/rendez-vous", "/rendez-vous/{id}", "/rendez-vous/{id}/statut",
            "/praticiens", "/cabinet/parametres");

    /** Chemins S2 explicites : /patients/{id}/solde est S6a, pas encore codé. */
    static final Set<String> CHEMINS_S2 = Set.of("/patients", "/patients/{id}", "/patients/{id}/consentements", "/patients/{id}/consentements/courant");

    static Set<String> noms(JsonNode n) {
        Set<String> r = new TreeSet<>();
        if (n != null) n.fieldNames().forEachRemaining(r::add);
        return r;
    }

    static Set<String> valeurs(JsonNode tableau) {
        Set<String> r = new TreeSet<>();
        if (tableau != null) tableau.forEach(n -> r.add(n.asText()));
        return r;
    }

    static Set<String> nullables(JsonNode proprietes) {
        Set<String> r = new TreeSet<>();
        if (proprietes != null) {
            proprietes.fields().forEachRemaining(e -> {
                if (e.getValue().path("nullable").asBoolean(false)) r.add(e.getKey());
            });
        }
        return r;
    }

    private static Set<String> noms(Enum<?>[] valeurs) {
        Set<String> r = new TreeSet<>();
        for (Enum<?> e : valeurs) r.add(e.name());
        return r;
    }

    private static JsonNode contrat() throws Exception {
        return new YAMLMapper().readTree(Files.readString(Path.of("../docs/architecture/openapi.yaml")));
    }

    private JsonNode genere() throws Exception {
        String corps = connecte("kine.a@a.example.test").get("/v3/api-docs").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new ObjectMapper().readTree(corps);
    }

    /** Schéma du contrat aplati : $ref résolus, allOf fusionnés (propriétés et required cumulés). */
    static ObjectNode aplatir(JsonNode contrat, JsonNode schema) {
        ObjectNode resultat = JsonNodeFactory.instance.objectNode();
        ObjectNode proprietes = resultat.putObject("properties");
        ArrayNode requis = resultat.putArray("required");
        fusionner(contrat, schema, proprietes, requis);
        return resultat;
    }

    private static String nomRef(JsonNode ref) {
        String texte = ref.asText();
        return texte.substring(texte.lastIndexOf('/') + 1);
    }

    private static void fusionner(JsonNode contrat, JsonNode schema, ObjectNode proprietes, ArrayNode requis) {
        if (schema == null) return;
        if (schema.has("$ref")) {
            fusionner(contrat, contrat.get("components").get("schemas").get(nomRef(schema.get("$ref"))), proprietes, requis);
            return;
        }
        if (schema.has("allOf")) schema.get("allOf").forEach(part -> fusionner(contrat, part, proprietes, requis));
        if (schema.has("properties")) schema.get("properties").fields().forEachRemaining(e -> proprietes.set(e.getKey(), e.getValue()));
        if (schema.has("required")) {
            schema.get("required").forEach(r -> {
                boolean present = false;
                for (JsonNode x : requis) present |= x.asText().equals(r.asText());
                if (!present) requis.add(r.asText());
            });
        }
    }

    /** Noms des paramètres d'une opération : ceux du chemin (niveau chemin) et ceux de l'opération, $ref résolus. */
    static Set<String> parametres(JsonNode contrat, JsonNode chemin, JsonNode operation) {
        Set<String> r = new TreeSet<>();
        for (JsonNode liste : new JsonNode[] {chemin.get("parameters"), operation.get("parameters")}) {
            if (liste == null) continue;
            for (JsonNode p : liste) {
                if (p.has("$ref")) r.add(contrat.get("components").get("parameters").get(nomRef(p.get("$ref"))).get("name").asText());
                else r.add(p.get("name").asText());
            }
        }
        return r;
    }

    private static void comparerChemins(JsonNode contrat, JsonNode genere, Predicate<String> perimetre, boolean avecParametres, List<String> ecarts) {
        comparerChemins(contrat, genere, perimetre, null, avecParametres, ecarts);
    }

    /** {@code methodesLivrees} (facultatif) restreint la comparaison aux méthodes déjà codées d'un chemin dont le contrat décrit aussi des tranches à venir. */
    private static void comparerChemins(JsonNode contrat, JsonNode genere, Predicate<String> perimetre, Map<String, Set<String>> methodesLivrees,
                                        boolean avecParametres, List<String> ecarts) {
        for (String chemin : noms(contrat.get("paths"))) {
            if (!perimetre.test(chemin)) continue;
            JsonNode attendu = contrat.get("paths").get(chemin);
            JsonNode reel = genere.get("paths").get("/api/v1" + chemin);
            if (reel == null) { ecarts.add("chemin manquant " + chemin); continue; }
            Set<String> methodesAttendues = noms(attendu);
            methodesAttendues.removeIf(m -> m.equals("parameters"));
            if (methodesLivrees != null) methodesAttendues.retainAll(methodesLivrees.get(chemin));
            Set<String> methodesReelles = noms(reel);
            if (!methodesAttendues.equals(methodesReelles)) ecarts.add(chemin + " méthodes " + methodesReelles + " au lieu de " + methodesAttendues);
            for (String m : methodesAttendues) {
                if (reel.get(m) == null) continue;
                for (String code : noms(attendu.get(m).get("responses"))) {
                    if (List.of("401", "403", "429").contains(code)) continue; // posés par la sécurité ou le reverse proxy (429), pas par le contrôleur
                    if (reel.get(m).get("responses").get(code) == null) {
                        // les codes d'erreur de validation/404/409 sont gérés par le handler global, non déclarés par springdoc
                        if (!List.of("400", "404", "409").contains(code)) ecarts.add(chemin + " " + m + " réponse " + code + " absente");
                    }
                }
                if (avecParametres) {
                    Set<String> attendus = parametres(contrat, attendu, attendu.get(m));
                    Set<String> reels = new TreeSet<>();
                    if (reel.get(m).has("parameters")) reel.get(m).get("parameters").forEach(p -> reels.add(p.get("name").asText()));
                    if (!attendus.equals(reels)) ecarts.add(chemin + " " + m + " paramètres " + reels + " au lieu de " + attendus);
                }
            }
        }
    }

    private static void comparerSchemas(JsonNode contrat, JsonNode genere, List<String> schemas, List<String> ecarts) {
        comparerSchemas(contrat, genere, schemas, Map.of(), ecarts);
    }

    private static void comparerSchemas(JsonNode contrat, JsonNode genere, List<String> schemas, Map<String, Set<String>> ignorees, List<String> ecarts) {
        for (String schema : schemas) {
            JsonNode brut = contrat.get("components").get("schemas").get(schema);
            JsonNode reel = genere.get("components").get("schemas").get(schema);
            if (reel == null) { ecarts.add("schéma manquant " + schema); continue; }
            ObjectNode attendu = aplatir(contrat, brut);
            for (String ignoree : ignorees.getOrDefault(schema, Set.of())) {
                ((ObjectNode) attendu.get("properties")).remove(ignoree);
                ArrayNode requisFiltres = JsonNodeFactory.instance.arrayNode();
                attendu.get("required").forEach(n -> { if (!n.asText().equals(ignoree)) requisFiltres.add(n); });
                attendu.set("required", requisFiltres);
            }
            if (!noms(attendu.get("properties")).equals(noms(reel.get("properties")))) {
                ecarts.add("schéma " + schema + " propriétés " + noms(reel.get("properties")) + " au lieu de " + noms(attendu.get("properties")));
            }
            Set<String> requisAttendus = valeurs(attendu.get("required"));
            Set<String> requisReels = valeurs(reel.get("required"));
            if (!requisAttendus.equals(requisReels)) {
                ecarts.add("schéma " + schema + " required " + requisReels + " au lieu de " + requisAttendus);
            }
            // nullable : seulement les propriétés déclarées directement (une propriété $ref ne peut pas porter nullable en OAS 3.0)
            Set<String> nullablesAttendus = nullables(attendu.get("properties"));
            Set<String> nullablesReels = nullables(reel.get("properties"));
            // une propriété du contrat écrite « allOf: [$ref] + nullable » (référence nullable) s'exprime en $ref côté springdoc (OAS 3.0 : pas de nullable sur un $ref)
            attendu.get("properties").fields().forEachRemaining(e -> {
                if (e.getValue().has("allOf") && reel.get("properties").has(e.getKey()) && reel.get("properties").get(e.getKey()).has("$ref")) {
                    nullablesAttendus.remove(e.getKey());
                }
            });
            if (!nullablesReels.containsAll(nullablesAttendus)) {
                Set<String> manquants = new TreeSet<>(nullablesAttendus);
                manquants.removeAll(nullablesReels);
                ecarts.add("schéma " + schema + " propriétés non nullable alors que le contrat dit nullable : " + manquants);
            }
            for (String propriete : nullablesReels) {
                if (!nullablesAttendus.contains(propriete) && attendu.get("properties").has(propriete)
                        && !attendu.get("properties").get(propriete).has("$ref")) {
                    ecarts.add("schéma " + schema + "." + propriete + " nullable dans le code mais pas dans le contrat");
                }
            }
        }
    }

    @Test
    void chemins_methodes_et_schemas_S1_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere,
                c -> c.startsWith("/config") || c.startsWith("/auth") || c.startsWith("/utilisateurs") || c.startsWith("/audit-logs"), false, ecarts);
        // paramètre patientId du journal (amendement S1 livré avec S2) : les paramètres de /audit-logs sont comparés
        comparerChemins(contrat, genere, c -> c.equals("/audit-logs"), true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S1, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void chemins_methodes_parametres_et_schemas_S2_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S2::contains, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S2, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void chemins_methodes_parametres_et_schemas_S3_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S3::contains, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S3, PROPRIETES_HORS_S3, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void chemins_methodes_parametres_et_schemas_S3b_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S3B::contains, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S3B, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void s3b_les_jours_feries_sautes_sont_obligatoires_dans_les_deux_reponses_et_le_saut_est_facultatif_avec_defaut_vrai() throws Exception {
        JsonNode contrat = contrat().get("components").get("schemas");
        JsonNode genere = genere().get("components").get("schemas");
        for (String schema : List.of("SimulationSerie", "SerieCreee")) {
            assertThat(valeurs(contrat.get(schema).get("required"))).as("contrat " + schema).contains("joursFeriesSautes");
            assertThat(valeurs(genere.get(schema).get("required"))).as("code " + schema).contains("joursFeriesSautes");
            assertThat(genere.get(schema).get("properties").get("joursFeriesSautes").get("items").get("$ref").asText()).endsWith("/JourFerieSaute");
        }
        JsonNode attendu = contrat.get("SerieRequest").get("properties").get("sauterJoursFeries");
        assertThat(attendu.get("default").asBoolean()).isTrue();
        assertThat(valeurs(contrat.get("SerieRequest").get("required"))).doesNotContain("sauterJoursFeries");
        JsonNode reel = genere.get("SerieRequest").get("properties").get("sauterJoursFeries");
        assertThat(reel.get("default").asBoolean()).isTrue();
        assertThat(valeurs(genere.get("SerieRequest").get("required"))).doesNotContain("sauterJoursFeries");
        // la requête de création (allOf du contrat, schéma CreerSerie du code) porte aussi le champ
        assertThat(noms(genere.get("CreerSerie").get("properties"))).contains("sauterJoursFeries", "surConflit");
        // le contrat fixe le nombre de séances créées, pas de séances « perdues » : datesSautees reste réservé aux conflits
        assertThat(contrat.get("SerieCreee").get("properties").get("datesSautees").get("description").asText()).contains("Conflits");
    }

    @Test
    void s3b_codes_d_erreur_et_actions_d_audit_du_contrat_correspondent_au_code() throws Exception {
        JsonNode schemas = contrat().get("components").get("schemas");
        assertThat(valeurs(schemas.get("CodeErreur").get("enum"))).contains("JOUR_FERIE_DEJA_EXISTANT");
        assertThat(valeurs(schemas.get("CodeErreurChamp").get("enum"))).contains("TROP_DE_JOURS_FERIES");
        assertThat(valeurs(schemas.get("AuditAction").get("enum"))).contains("CREATE_JOUR_FERIE", "DELETE_JOUR_FERIE");
        assertThat(valeurs(schemas.get("TypeRessource").get("enum"))).contains("JOUR_FERIE");
        assertThat(contrat().get("info").get("version").asText()).isEqualTo("0.13.0");
    }

    @Test
    void chemins_methodes_parametres_et_schemas_S6a_T1_a_T8_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S6A_LIVRES::containsKey, CHEMINS_S6A_LIVRES, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S6A_LIVRES, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    /** S6b lots 1 et 2 : chemins et méthodes livrés (T1 mémoire, T2 aperçu, T3 génération et lecture, T5 avoir). Plus aucun chemin S6b ne garde x-livraison. */
    static final Map<String, Set<String>> CHEMINS_S6B_LIVRES = Map.ofEntries(
            Map.entry("/pec/{id}/memoire-seances", Set.of("get")),
            Map.entry("/pec/{id}/facturation", Set.of("get")),
            Map.entry("/pec/{id}/facture", Set.of("post")),
            Map.entry("/factures-pec/{id}", Set.of("get")),
            Map.entry("/factures-pec/{id}/avoir", Set.of("post")));

    static final List<String> SCHEMAS_S6B_LIVRES = List.of("MemoireSeances", "FacturationPec", "LigneFacturePec", "SeanceNonFacturable", "FacturePec",
            "GenererFacturePecRequest");

    @Test
    void chemins_methodes_parametres_et_schemas_S6b_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S6B_LIVRES::containsKey, CHEMINS_S6B_LIVRES, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S6B_LIVRES, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    /** S-UI-4a (contrat 0.11.0) : premiers pas de l'utilisateur connecté. */
    static final Map<String, Set<String>> CHEMINS_SUI4A = Map.ofEntries(
            Map.entry("/moi/premiers-pas", Set.of("get")),
            Map.entry("/moi/premiers-pas/masquage", Set.of("put")));

    static final List<String> SCHEMAS_SUI4A = List.of("PremiersPas", "EtapePremiersPas", "MasquagePremiersPas");

    @Test
    void chemins_methodes_et_schemas_S_UI_4a_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_SUI4A::containsKey, CHEMINS_SUI4A, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_SUI4A, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void s6b_plus_aucun_chemin_ni_schema_de_la_facturation_cnam_ne_garde_x_livraison_sauf_les_ajouts_de_s6a_a_ouvrir() throws Exception {
        JsonNode contrat = contrat();
        for (String chemin : CHEMINS_S6B_LIVRES.keySet()) {
            JsonNode attendu = contrat.get("paths").get(chemin);
            assertThat(attendu).as("contrat " + chemin).isNotNull();
            for (String methode : noms(attendu)) {
                if (methode.equals("parameters")) continue;
                assertThat(attendu.get(methode).has("x-livraison")).as(chemin + " " + methode + " est livré : plus de x-livraison").isFalse();
            }
        }
        JsonNode schemas = contrat.get("components").get("schemas");
        for (String schema : List.of("FacturePec", "GenererFacturePecRequest", "SignalFacturation")) {
            assertThat(schemas.get(schema).has("x-livraison")).as("schéma " + schema + " livré : plus de x-livraison").isFalse();
        }
    }

    @Test
    void s6b_encaissement_porte_facture_cnam_nullable_d69() throws Exception {
        JsonNode encaissement = contrat().get("components").get("schemas").get("Encaissement");
        assertThat(encaissement.get("properties").has("factureCnam")).isTrue();
        assertThat(valeurs(encaissement.get("required"))).doesNotContain("factureCnam");
    }

    @Test
    void s6b_aucune_route_delete_ni_put_sur_la_facturation_cnam_et_les_enumerations_correspondent() throws Exception {
        JsonNode contrat = contrat();
        for (String chemin : noms(contrat.get("paths"))) {
            if (chemin.startsWith("/pec/{id}/facturation") || chemin.startsWith("/pec/{id}/facture") || chemin.startsWith("/pec/{id}/memoire-seances")
                    || chemin.startsWith("/factures-pec")) {
                assertThat(noms(contrat.get("paths").get(chemin))).as("contrat " + chemin).doesNotContain("delete", "put", "patch");
            }
        }
        JsonNode schemas = contrat.get("components").get("schemas");
        assertThat(valeurs(schemas.get("BaseFacturation").get("enum"))).isEqualTo(noms(tn.kine.facturation.service.BaseFacturation.values()));
        assertThat(valeurs(schemas.get("RaisonNonFacturable").get("enum"))).isEqualTo(noms(tn.kine.facturation.service.RaisonNonFacturable.values()));
        assertThat(valeurs(schemas.get("RefusFacturation").get("enum"))).isEqualTo(noms(tn.kine.facturation.service.RefusFacturation.values()));
        assertThat(valeurs(schemas.get("CodeErreur").get("enum"))).contains("PEC_NON_CONFIRMEE", "ACCORD_REQUIS", "TARIF_PEC_MANQUANT",
                "AUCUNE_SEANCE_FACTURABLE", "LISTE_SEANCES_CHANGEE", "PEC_FACTUREE");
        assertThat(valeurs(schemas.get("AuditAction").get("enum"))).contains("READ_FACTURATION_PEC", "READ_MEMOIRE_SEANCES");
        assertThat(valeurs(schemas.get("Permission").get("enum"))).contains("FACTURE_PEC_GERER", "MEMOIRE_SEANCES_LIRE");
    }

    @Test
    void s6a_aucune_route_delete_ni_put_sur_les_ressources_d_encaissement_et_les_enumerations_correspondent() throws Exception {
        JsonNode contrat = contrat();
        for (String chemin : noms(contrat.get("paths"))) {
            if (chemin.startsWith("/encaissements") || chemin.startsWith("/paiements") || chemin.startsWith("/factures") || chemin.startsWith("/recus")
                    || chemin.startsWith("/caisse")) {
                assertThat(noms(contrat.get("paths").get(chemin))).as("contrat " + chemin).doesNotContain("delete", "put");
            }
        }
        for (var e : genere().get("paths").properties()) {
            String chemin = e.getKey();
            if (chemin.startsWith("/api/v1/encaissements") || chemin.startsWith("/api/v1/paiements") || chemin.startsWith("/api/v1/factures")
                    || chemin.startsWith("/api/v1/recus") || chemin.startsWith("/api/v1/caisse")) {
                assertThat(noms(e.getValue())).as("code " + chemin).doesNotContain("delete", "put");
            }
        }
        JsonNode schemas = contrat.get("components").get("schemas");
        assertThat(valeurs(schemas.get("MotifAvoir").get("enum"))).isEqualTo(noms(tn.kine.facturation.domain.MotifAvoir.values()));
        assertThat(valeurs(schemas.get("TypeDocument").get("enum"))).isEqualTo(noms(tn.kine.facturation.service.TypeDocument.values()));
        assertThat(valeurs(schemas.get("CodeErreur").get("enum"))).contains("SEANCE_NON_EFFECTUEE", "SEANCE_FACTUREE", "ENCAISSEMENT_ABANDONNE",
                "DOCUMENT_NON_FACTURABLE", "FACTURE_DEJA_ANNULEE", "ENCAISSEMENT_NON_CORRIGEABLE");
        assertThat(valeurs(schemas.get("AuditAction").get("enum"))).contains("CREATE_FACTURE", "READ_FACTURE", "CREATE_AVOIR", "UPDATE_ENCAISSEMENT",
                "CREATE_PAIEMENT", "CANCEL_PAIEMENT", "READ_RECU", "READ_CAISSE", "LIST_IMPAYES");
        assertThat(valeurs(schemas.get("TypeRessource").get("enum"))).contains("FACTURE", "PAIEMENT", "RECU", "CAISSE");
    }

    @Test
    void chemins_methodes_parametres_et_schemas_S4_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S4::contains, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S4, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void pec_ecriture_est_le_socle_de_creation_et_modification_et_les_enumerations_de_la_pec_correspondent() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere().get("components").get("schemas");
        Set<String> socle = noms(aplatir(contrat, contrat.get("components").get("schemas").get("PecEcriture")).get("properties"));
        Set<String> creation = noms(genere.get("PecCreation").get("properties"));
        Set<String> modification = noms(genere.get("PecModification").get("properties"));
        Set<String> attenduCreation = new TreeSet<>(socle);
        attenduCreation.add("patientId");
        Set<String> attenduModification = new TreeSet<>(socle);
        attenduModification.add("version");
        assertThat(creation).isEqualTo(attenduCreation);
        assertThat(modification).isEqualTo(attenduModification);
        JsonNode schemas = contrat.get("components").get("schemas");
        assertThat(valeurs(schemas.get("StatutAccord").get("enum"))).isEqualTo(noms(tn.kine.priseencharge.domain.StatutAccord.values()));
        assertThat(valeurs(schemas.get("StatutCycle").get("enum"))).isEqualTo(noms(tn.kine.priseencharge.domain.StatutCycle.values()));
        assertThat(valeurs(schemas.get("QualitePec").get("enum"))).isEqualTo(noms(tn.kine.priseencharge.domain.QualitePec.values()));
        assertThat(valeurs(schemas.get("DecisionAccord").get("enum"))).isEqualTo(noms(tn.kine.priseencharge.domain.DecisionAccord.values()));
        assertThat(valeurs(schemas.get("AvertissementPec").get("enum"))).isEqualTo(noms(tn.kine.priseencharge.domain.AvertissementPec.values()));
    }

    @Test
    void duree_minutes_figure_dans_les_schemas_agenda_du_contrat_et_du_code() throws Exception {
        JsonNode contrat = contrat().get("components").get("schemas");
        JsonNode genere = genere().get("components").get("schemas");
        for (String schema : List.of("RendezVous", "ModifierRendezVous", "ParametresCabinet", "SerieRequest")) {
            String propriete = schema.equals("ParametresCabinet") ? "dureeSeanceDefautMinutes" : "dureeMinutes";
            assertThat(noms(contrat.get(schema).get("properties"))).as("contrat " + schema).contains(propriete);
            assertThat(noms(genere.get(schema).get("properties"))).as("code " + schema).contains(propriete);
        }
        // les bornes de durée du contrat (5 à 480) sont celles de la règle unique du code
        JsonNode borne = contrat.get("ModifierRendezVous").get("properties").get("dureeMinutes");
        assertThat(borne.get("minimum").asInt()).isEqualTo(tn.kine.commun.duree.ReglesDuree.MIN_MINUTES);
        assertThat(borne.get("maximum").asInt()).isEqualTo(tn.kine.commun.duree.ReglesDuree.MAX_MINUTES);
    }

    @Test
    void le_plafond_des_tarifs_du_contrat_est_la_constante_unique_du_code_et_les_deux_cotes_l_annoncent() throws Exception {
        for (String[] p : new String[][] {{"OuvrirEncaissement", "tarifTotalMillimes"}, {"ParametresCabinet", "tarifSeanceDefautMillimes"},
                {"ModifierParametresCabinet", "tarifSeanceDefautMillimes"}}) {
            for (JsonNode racine : List.of(contrat(), genere())) {
                assertThat(racine.get("components").get("schemas").get(p[0]).get("properties").get(p[1]).get("maximum").asLong())
                        .as(p[0] + "." + p[1]).isEqualTo(tn.kine.commun.montant.Millimes.MAX_TARIF);
            }
        }
    }

    @Test
    void enumerations_de_l_agenda_et_catalogues_du_contrat_correspondent_au_code() throws Exception {
        JsonNode schemas = contrat().get("components").get("schemas");
        assertThat(valeurs(schemas.get("StatutRendezVous").get("enum"))).isEqualTo(noms(tn.kine.rendezvous.domain.StatutRendezVous.values()));
        assertThat(valeurs(schemas.get("SerieRequest").get("properties").get("joursSemaine").get("items").get("enum")))
                .isEqualTo(noms(java.time.DayOfWeek.values()));
        // permissions : le contrat liste exactement celles du code
        assertThat(valeurs(schemas.get("Permission").get("enum"))).isEqualTo(noms(tn.kine.utilisateur.domain.Permission.values()));
        // catalogues extensibles : tout ce que le code produit est au contrat
        assertThat(valeurs(schemas.get("AuditAction").get("enum"))).containsAll(noms(tn.kine.audit.AuditAction.values()));
        assertThat(valeurs(schemas.get("TypeRessource").get("enum"))).containsAll(noms(tn.kine.audit.TypeRessource.values()));
        assertThat(valeurs(schemas.get("CodeErreur").get("enum"))).contains("CRENEAU_OCCUPE", "VERSION_CONFLICT");
        assertThat(valeurs(schemas.get("CodeErreurChamp").get("enum"))).contains("PRATICIEN_INVALIDE", "OUT_OF_RANGE", "REQUIRED");
    }

    @Test
    void enumerations_et_probleme_de_doublon_du_contrat_correspondent_au_code() throws Exception {
        JsonNode schemas = contrat().get("components").get("schemas");
        assertThat(valeurs(schemas.get("TypePiece").get("enum"))).isEqualTo(noms(TypePiece.values()));
        assertThat(valeurs(schemas.get("TypeAssure").get("enum"))).isEqualTo(noms(TypeAssure.values()));
        assertThat(valeurs(schemas.get("ChampManquant").get("enum"))).isEqualTo(noms(ChampManquant.values()));
        // ProblemeDoublon n'est pas un schéma généré (le 409 est écrit par le handler d'erreurs) : on compare le contrat au code
        JsonNode doublon = schemas.get("ProblemeDoublon").get("allOf").get(1).get("properties");
        assertThat(noms(doublon)).containsExactly("champsEnDoublon", "patientsExistants");
        assertThat(valeurs(doublon.get("champsEnDoublon").get("items").get("enum"))).isEqualTo(noms(ChampEnDoublon.values()));
        assertThat(doublon.get("patientsExistants").get("items").get("$ref").asText()).endsWith("/PatientResume");
        assertThat(schemas.get("CodeErreur").get("enum").toString()).contains("DOUBLON_PATIENT", "VERSION_CONFLICT");
    }

    /** S7a lots 1 et 2 (contrat 0.13.0) : chemins et méthodes livrés (le lot 2 : confirmation, dépôt, clôture, impressions en lot, fichier). */
    static final Map<String, Set<String>> CHEMINS_S7A_LOT1 = Map.ofEntries(
            Map.entry("/declarations", Set.of("post", "get")),
            Map.entry("/declarations/{id}", Set.of("get")),
            Map.entry("/declarations/{id}/bureau", Set.of("put")),
            Map.entry("/factures-a-declarer", Set.of("get")),
            Map.entry("/factures-a-declarer/resume", Set.of("get")),
            Map.entry("/declarations/{id}/factures-proposees", Set.of("get")),
            Map.entry("/declarations/{id}/factures", Set.of("post")),
            Map.entry("/declarations/{id}/factures/{factureId}/retrait", Set.of("post")),
            Map.entry("/declarations/{id}/confirmation", Set.of("post")),
            Map.entry("/declarations/{id}/depot", Set.of("post")),
            Map.entry("/declarations/{id}/cloture", Set.of("post")),
            Map.entry("/declarations/{id}/factures-imprimables", Set.of("get")),
            Map.entry("/declarations/{id}/memoires-seances", Set.of("get")),
            Map.entry("/declarations/{id}/fichier", Set.of("get")));

    static final Set<String> CHEMINS_S7A_LOT2 = Set.of("/declarations/{id}/confirmation", "/declarations/{id}/depot", "/declarations/{id}/cloture",
            "/declarations/{id}/factures-imprimables", "/declarations/{id}/memoires-seances", "/declarations/{id}/fichier");

    static final List<String> SCHEMAS_S7A_LOT1 = List.of("Declaration", "DeclarationResume", "PageDeclarations", "LigneDeclaration", "ADeclarerItem", "ADeclarer",
            "ADeclarerResume", "BureauDeclarationRequest", "AjouterFacturesDeclaration", "ResumeDeclaration", "CodeDeclaration", "RefDeclaration", "FactureRef",
            "ParametresCabinet", "ModifierParametresCabinet", "DepotDeclarationRequest", "FacturesImprimablesDeclaration", "MemoiresImprimablesDeclaration");

    @Test
    void chemins_methodes_parametres_et_schemas_S7a_lot1_conformes_au_contrat() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        List<String> ecarts = new ArrayList<>();
        comparerChemins(contrat, genere, CHEMINS_S7A_LOT1::containsKey, CHEMINS_S7A_LOT1, true, ecarts);
        comparerSchemas(contrat, genere, SCHEMAS_S7A_LOT1, ecarts);
        assertThat(ecarts).as("écarts avec openapi.yaml").isEmpty();
    }

    @Test
    void s7a_le_lot2_est_au_contrat_marque_livre_et_present_dans_le_code() throws Exception {
        JsonNode contrat = contrat();
        JsonNode genere = genere();
        for (String chemin : CHEMINS_S7A_LOT2) {
            JsonNode attendu = contrat.get("paths").get(chemin);
            assertThat(attendu).as("contrat " + chemin).isNotNull();
            for (String methode : noms(attendu)) {
                if (methode.equals("parameters")) continue;
                assertThat(attendu.get(methode).get("x-livraison").asText()).as(chemin).contains("lot 2").contains("(livré)").doesNotContain("NON livré");
            }
            assertThat(genere.get("paths").get("/api/v1" + chemin)).as("le lot 2 est codé : " + chemin).isNotNull();
        }
    }

    /** D-161 : `autreBureau` (toujours faux) est retiré du contrat ET du code ; D-168 : `RefDeclaration.dateDepot` est au contrat et dans le code. */
    @Test
    void s7a_autre_bureau_est_retire_et_la_date_de_depot_est_exposee_d161_d168() throws Exception {
        JsonNode contrat = contrat().get("components").get("schemas");
        JsonNode genere = genere().get("components").get("schemas");
        assertThat(noms(contrat.get("ADeclarerItem").get("properties"))).doesNotContain("autreBureau");
        assertThat(valeurs(contrat.get("ADeclarerItem").get("required"))).doesNotContain("autreBureau");
        assertThat(noms(genere.get("ADeclarerItem").get("properties"))).doesNotContain("autreBureau");
        assertThat(noms(contrat.get("RefDeclaration").get("properties"))).contains("dateDepot");
        assertThat(noms(genere.get("RefDeclaration").get("properties"))).contains("dateDepot");
        assertThat(contrat.get("RefDeclaration").get("properties").get("dateDepot").get("nullable").asBoolean()).isTrue();
        assertThat(valeurs(contrat.get("RefDeclaration").get("required"))).doesNotContain("dateDepot");
        assertThat(noms(contrat.get("ProblemeDeclarationIncomplete").get("allOf").get(1).get("properties"))).containsExactly("factures");
        assertThat(valeurs(contrat.get("ProblemeDeclarationIncomplete").get("allOf").get(1).get("properties").get("factures").get("items").get("properties").get("raison").get("enum")))
                .containsExactlyInAnyOrder("HORS_CNAM", "AVOIR", "ANNULEE", "ESSAI", "BUREAU_DIFFERENT", "PEC_NON_DEPOSABLE");
    }

    @Test
    void s7a_aucune_route_delete_et_les_enumerations_et_codes_d_erreur_correspondent_au_code() throws Exception {
        JsonNode contrat = contrat();
        for (String chemin : noms(contrat.get("paths"))) {
            if (chemin.startsWith("/declarations") || chemin.startsWith("/factures-a-declarer")) {
                assertThat(noms(contrat.get("paths").get(chemin))).as("contrat " + chemin).doesNotContain("delete", "patch");
            }
        }
        for (var e : genere().get("paths").properties()) {
            if (e.getKey().startsWith("/api/v1/declarations") || e.getKey().startsWith("/api/v1/factures-a-declarer")) {
                assertThat(noms(e.getValue())).as("code " + e.getKey()).doesNotContain("delete", "patch");
            }
        }
        JsonNode schemas = contrat.get("components").get("schemas");
        assertThat(valeurs(schemas.get("StatutDeclaration").get("enum"))).isEqualTo(noms(tn.kine.declaration.domain.StatutDeclaration.values()));
        assertThat(valeurs(schemas.get("Permission").get("enum"))).contains("DECLARATION_GERER");
        assertThat(valeurs(schemas.get("AuditAction").get("enum"))).contains("CREATE_DECLARATION", "LIST_DECLARATION", "READ_DECLARATION", "UPDATE_DECLARATION",
                "TRANSITION_DECLARATION", "LIST_A_DECLARER");
        assertThat(valeurs(schemas.get("TypeRessource").get("enum"))).contains("DECLARATION");
        assertThat(valeurs(schemas.get("CodeErreur").get("enum"))).contains("BUREAU_DIFFERENT", "FACTURE_DEJA_DECLAREE", "FACTURE_NON_DECLARABLE",
                "FACTURE_ESSAI_NON_DECLARABLE", "FACTURE_HORS_CNAM", "FACTURE_DECLAREE", "DECLARATION_FIGEE", "DECLARATION_VIDE", "DECLARATION_NON_VIDE",
                "DECLARATION_INCOMPLETE", "DECLARATION_PLEINE");
        assertThat(valeurs(schemas.get("AvertissementDeclaration").get("enum"))).containsExactly("BUREAU_CNAM_INCONNU");
    }

    /** L1.16 : aucune donnée de santé inutile dans le contrat d'une déclaration (téléphone, naissance, adresse, pièce, affiliation, assuré). */
    @Test
    void s7a_aucun_schema_de_declaration_ne_porte_une_donnee_de_sante_inutile() throws Exception {
        JsonNode schemas = contrat().get("components").get("schemas");
        List<String> interdits = List.of("telephone", "dateNaissance", "adresse", "typePiece", "numeroPiece", "numeroAffiliation", "affiliationRacine",
                "affiliationCle", "nomAssure", "qualite", "patientId", "prenom");
        for (String schema : List.of("Declaration", "DeclarationResume", "LigneDeclaration", "ADeclarerItem", "ADeclarer", "ADeclarerResume", "ResumeDeclaration")) {
            assertThat(noms(schemas.get(schema).get("properties"))).as(schema).doesNotContainAnyElementsOf(interdits);
        }
        JsonNode genere = genere().get("components").get("schemas");
        for (String schema : List.of("Declaration", "DeclarationResume", "LigneDeclaration", "ADeclarerItem", "ADeclarer", "ADeclarerResume")) {
            assertThat(noms(genere.get(schema).get("properties"))).as("code " + schema).doesNotContainAnyElementsOf(interdits);
        }
    }

    @Test
    void s7a_la_version_du_contrat_est_0_12_1_et_le_seuil_par_defaut_du_contrat_est_la_constante_du_code() throws Exception {
        JsonNode contrat = contrat();
        assertThat(contrat.get("info").get("version").asText()).isEqualTo("0.13.0");
        JsonNode seuil = contrat.get("components").get("schemas").get("ParametresCabinet").get("properties").get("seuilAlerteDeclarationJours");
        assertThat(seuil.get("example").asInt()).isEqualTo(tn.kine.cabinet.domain.Cabinet.SEUIL_DECLARATION_DEFAUT_JOURS);
        assertThat(seuil.get("minimum").asInt()).isEqualTo(1);
        assertThat(seuil.get("maximum").asInt()).isEqualTo(365);
    }
}
