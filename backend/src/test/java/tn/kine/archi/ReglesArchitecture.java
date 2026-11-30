package tn.kine.archi;

import static com.tngtech.archunit.lang.SimpleConditionEvent.violated;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.members;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMember;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.properties.HasAnnotations;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.hibernate.annotations.TenantId;
import org.springframework.data.jpa.repository.Query;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fabriques des règles d'architecture (ADR-001, ADR-002, ADR-008, ADR-021, dette B1 / M-7). Elles sont paramétrées pour que
 * {@code ReglesArchitectureNegativesTest} prouve, sur des classes fictives, que chacune détecte réellement une violation.
 */
public final class ReglesArchitecture {

    /** Modules métier de l'ADR-001 (dont ceux à venir : les règles les couvrent dès leur création). */
    public static final Set<String> MODULES = Set.of("cabinet", "utilisateur", "audit", "patient", "rendezvous", "priseencharge",
            "seance", "facturation", "referentiel", "premierspas", "declaration");

    private static final Set<String> SOUS_PAQUETS_INTERNES = Set.of("domain", "api");

    private static final List<String> SUPPORTS_SPRING_DATA_GENERIQUES = List.of(
            "org.springframework.data.repository.CrudRepository",
            "org.springframework.data.repository.ListCrudRepository",
            "org.springframework.data.repository.PagingAndSortingRepository",
            "org.springframework.data.repository.ListPagingAndSortingRepository",
            "org.springframework.data.jpa.repository.JpaRepository",
            "org.springframework.data.jpa.repository.JpaSpecificationExecutor",
            "org.springframework.data.repository.query.QueryByExampleExecutor",
            "org.springframework.data.querydsl.QuerydslPredicateExecutor");

    private static final Pattern METHODES_GENERIQUES = Pattern.compile(
            "findAll|findById|findOne|getById|getOne|getReferenceById|existsById|count|delete.*");

    private ReglesArchitecture() {}

    /** R1 : toute méthode publique d'un @RestController (hors exemptions listées) porte @PreAuthorize, sur la méthode ou la classe. */
    public static ArchRule preAuthorizeSurControleurs(Set<String> controleursExemptes) {
        return classes().that().areAnnotatedWith(RestController.class)
                .and(new DescribedPredicate<JavaClass>("ne sont pas dans la liste d'exemptions") {
                    @Override public boolean test(JavaClass c) { return !controleursExemptes.contains(c.getName()); }
                })
                .should(new ArchCondition<JavaClass>("porter @PreAuthorize sur chaque méthode publique (méthode ou classe)") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        for (JavaMethod m : c.getMethods()) {
                            if (!m.getModifiers().contains(JavaModifier.PUBLIC) || m.getModifiers().contains(JavaModifier.SYNTHETIC)) continue;
                            if (!m.isAnnotatedWith(PreAuthorize.class) && !c.isAnnotatedWith(PreAuthorize.class)) {
                                ev.add(violated(m, m.getFullName() + " n'a pas de @PreAuthorize"));
                            }
                        }
                    }
                })
                .allowEmptyShould(true);
    }

    /** R2 : toute @Entity (hors exceptions justifiées) porte un champ @TenantId. */
    public static ArchRule tenantIdSurEntites(Set<String> exceptions) {
        return tenantIdSurEntites(exceptions, Set.of());
    }

    /**
     * R2 amendée (ADR-026) : en plus des classes d'exceptions, les entités d'un PAQUET dispensé (référentiels globaux, hors cabinet) n'ont
     * pas à porter @TenantId ; ce paquet est protégé par R10 (lecture seule). Les paquets s'écrivent au format ArchUnit ({@code "a.b.."}).
     */
    public static ArchRule tenantIdSurEntites(Set<String> exceptions, Set<String> paquetsDispenses) {
        String[] paquets = paquetsDispenses.toArray(String[]::new);
        return classes().that().areAnnotatedWith(jakarta.persistence.Entity.class)
                .and(new DescribedPredicate<JavaClass>("ne sont pas dans la liste d'exceptions") {
                    @Override public boolean test(JavaClass c) { return !exceptions.contains(c.getName()); }
                })
                .and(new DescribedPredicate<JavaClass>("ne sont pas dans un paquet de référentiel dispensé") {
                    @Override public boolean test(JavaClass c) {
                        return paquets.length == 0 || !JavaClass.Predicates.resideInAnyPackage(paquets).test(c);
                    }
                })
                .should(new ArchCondition<JavaClass>("porter un champ @TenantId") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        boolean ok = c.getAllFields().stream().anyMatch(f -> f.isAnnotatedWith(TenantId.class));
                        if (!ok) ev.add(violated(c, c.getName() + " est une @Entity sans champ @TenantId"));
                    }
                })
                .allowEmptyShould(true); // vide tant que S2 n'a pas créé d'entité métier ; ArchitectureTest vérifie les exceptions
    }

    /**
     * R10 (ADR-026, plan S4) : le paquet des référentiels est en lecture seule. Entités {@code @Immutable} ; repositories qui étendent
     * {@code Repository} (jamais CrudRepository ni JpaRepository, ni aucun support générique) ; méthodes {@code find*} seulement ; aucun
     * {@code @Modifying}. R3 (aucune requête native) s'applique par ailleurs.
     */
    public static ArchRule referentielEnLectureSeule(String... paquets) {
        return classes().that().resideInAnyPackage(paquets)
                .and(new DescribedPredicate<JavaClass>("sont une entité ou une interface") {
                    @Override public boolean test(JavaClass c) { return c.isAnnotatedWith(jakarta.persistence.Entity.class) || c.isInterface(); }
                })
                .should(new ArchCondition<JavaClass>("être en lecture seule") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        if (c.isAnnotatedWith(jakarta.persistence.Entity.class) && !c.isAnnotatedWith(org.hibernate.annotations.Immutable.class)) {
                            ev.add(violated(c, c.getName() + " est une @Entity de référentiel sans @Immutable"));
                        }
                        if (!c.isInterface()) return;
                        if (!c.isAssignableTo(org.springframework.data.repository.Repository.class)) {
                            ev.add(violated(c, c.getName() + " est une interface qui n'étend pas Repository"));
                        }
                        for (String interdit : SUPPORTS_SPRING_DATA_GENERIQUES) {
                            if (c.isAssignableTo(interdit)) ev.add(violated(c, c.getName() + " hérite de " + interdit));
                        }
                        for (JavaMethod m : c.getMethods()) {
                            if (!m.getName().startsWith("find")) ev.add(violated(m, m.getFullName() + " n'est pas une méthode find* (lecture seule)"));
                            if (m.isAnnotatedWith(org.springframework.data.jpa.repository.Modifying.class)) {
                                ev.add(violated(m, m.getFullName() + " porte @Modifying"));
                            }
                        }
                    }
                })
                .allowEmptyShould(true);
    }

    /**
     * R3 : aucune requête native (@Query(nativeQuery), @NamedNativeQuery, createNativeQuery) ni appel à JdbcTemplate / JdbcClient,
     * hors le paquet autorisé (futur {@code tn.kine.commun.numerotation}, ADR-016).
     */
    public static ArchRule aucuneRequeteNative(String paquetAutorise) {
        return classes().that().resideOutsideOfPackage(paquetAutorise)
                .should(new ArchCondition<JavaClass>("ne faire aucune requête SQL native ni appel JDBC direct") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        for (JavaMethod m : c.getMethods()) {
                            if (m.isAnnotatedWith(Query.class) && m.getAnnotationOfType(Query.class).nativeQuery()) {
                                ev.add(violated(m, m.getFullName() + " est une requête native"));
                            }
                        }
                        if (c.isAnnotatedWith("jakarta.persistence.NamedNativeQuery") || c.isAnnotatedWith("jakarta.persistence.NamedNativeQueries")) {
                            ev.add(violated(c, c.getName() + " déclare un @NamedNativeQuery"));
                        }
                        for (JavaMethodCall call : c.getMethodCallsFromSelf()) {
                            JavaClass proprietaire = call.getTargetOwner();
                            String nom = call.getTarget().getName();
                            boolean native_ = ("createNativeQuery".equals(nom) || "createSQLQuery".equals(nom))
                                    && (proprietaire.isAssignableTo("jakarta.persistence.EntityManager")
                                    || proprietaire.isAssignableTo("org.hibernate.Session"));
                            boolean jdbc = proprietaire.isAssignableTo("org.springframework.jdbc.core.JdbcOperations")
                                    || proprietaire.isAssignableTo("org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations")
                                    || proprietaire.isAssignableTo("org.springframework.jdbc.core.simple.JdbcClient");
                            if (native_ || jdbc) {
                                ev.add(violated(call, call.getDescription() + " : SQL natif ou JDBC direct interdit"));
                            }
                        }
                    }
                })
                .allowEmptyShould(true);
    }

    /** Vrai si la classe appelle une méthode de JdbcOperations ou de JdbcClient (SQL direct). */
    public static boolean utiliseJdbc(JavaClass c) {
        return c.getMethodCallsFromSelf().stream().anyMatch(a -> a.getTargetOwner().isAssignableTo("org.springframework.jdbc.core.JdbcOperations")
                || a.getTargetOwner().isAssignableTo("org.springframework.jdbc.core.simple.JdbcClient"));
    }

    /** ADR-016 : seule la classe autorisée parle SQL directement (JdbcOperations, JdbcClient). Vide permis : la présence de la classe est vérifiée à part. */
    public static ArchRule seuleClasseUtilisantJdbc(String classeAutorisee) {
        return classes().that().doNotHaveFullyQualifiedName(classeAutorisee)
                .should(new ArchCondition<JavaClass>("ne pas utiliser JDBC directement") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        if (utiliseJdbc(c)) ev.add(violated(c, c.getName() + " utilise JDBC directement"));
                    }
                })
                .allowEmptyShould(true);
    }

    /** R5 : un @Convert ne vise qu'une sous-classe de ChampChiffreConverter ; un @Converter en est une, sans autoApply. */
    public static ArchRule convertLimiteAuxChampsChiffres(String classeDeBase) {
        return members().that().areAnnotatedWith(jakarta.persistence.Convert.class)
                .should(new ArchCondition<JavaMember>("viser une sous-classe de " + classeDeBase) {
                    @Override public void check(JavaMember m, ConditionEvents ev) { verifierConvert(m, m.getFullName(), classeDeBase, ev); }
                })
                .allowEmptyShould(true);
    }

    public static ArchRule convertDeClasseLimiteAuxChampsChiffres(String classeDeBase) {
        return classes().that().areAnnotatedWith(jakarta.persistence.Convert.class)
                .should(new ArchCondition<JavaClass>("viser une sous-classe de " + classeDeBase) {
                    @Override public void check(JavaClass c, ConditionEvents ev) { verifierConvert(c, c.getName(), classeDeBase, ev); }
                })
                .allowEmptyShould(true);
    }

    private static void verifierConvert(HasAnnotations<?> element, String nom, String classeDeBase, ConditionEvents ev) {
        JavaAnnotation<?> a = element.getAnnotationOfType(jakarta.persistence.Convert.class.getName());
        Object converter = a.tryGetExplicitlyDeclaredProperty("converter").orElse(null);
        if (!(converter instanceof JavaClass cible) || !cible.isAssignableTo(classeDeBase) || cible.getName().equals(classeDeBase)) {
            ev.add(violated(element, nom + " : @Convert ne vise pas une sous-classe de " + classeDeBase));
        }
    }

    /** R5 (suite) : tout @Converter est une sous-classe de la base et n'est jamais appliqué automatiquement. */
    public static ArchRule convertersSontDesChampsChiffres(String classeDeBase) {
        return classes().that().areAnnotatedWith(jakarta.persistence.Converter.class)
                .should(new ArchCondition<JavaClass>("être une sous-classe de " + classeDeBase + " sans autoApply") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        if (!c.isAssignableTo(classeDeBase) || c.getName().equals(classeDeBase)) {
                            ev.add(violated(c, c.getName() + " est un @Converter hors " + classeDeBase));
                        }
                        Object auto = c.getAnnotationOfType(jakarta.persistence.Converter.class.getName())
                                .tryGetExplicitlyDeclaredProperty("autoApply").orElse(Boolean.FALSE);
                        if (Boolean.TRUE.equals(auto)) ev.add(violated(c, c.getName() + " : autoApply interdit"));
                    }
                })
                .allowEmptyShould(true);
    }

    /** R4a : le paquet commun ne dépend d'aucun module. */
    public static ArchRule communIndependantDesModules(String racine, Set<String> modules) {
        return noClasses().that().resideInAPackage(racine + ".commun..")
                .should().dependOnClassesThat().resideInAnyPackage(modules.stream().map(m -> racine + "." + m + "..").toArray(String[]::new))
                .allowEmptyShould(true);
    }

    /**
     * R4b (ADR-001) : un module n'accède ni au {@code domain} ni à l'{@code api} d'un autre module, seulement à son {@code service}
     * (et aux types de son paquet racine, énumérations partagées). Les paquets hors liste (demo, onboarding : racines de composition)
     * ne sont pas des modules.
     */
    public static ArchRule modulesSansAccesAuxInternesDesAutres(String racine, Set<String> modules) {
        return modulesSansAccesAuxInternesDesAutres(racine, modules, Set.of());
    }

    /**
     * Idem avec une liste NOMMÉE de classes cibles tolérées (nom complet, classes imbriquées comprises) : chaque exception est une décision écrite (ADR-031, amendement v0.3 :
     * la déclaration réutilise TELS QUELS les DTO de document de la facturation pour que l'impression en lot soit identique à la lecture individuelle).
     */
    public static ArchRule modulesSansAccesAuxInternesDesAutres(String racine, Set<String> modules, Set<String> classesTolerees) {
        return modulesSansAccesAuxInternesDesAutres(racine, modules, classesTolerees, null);
    }

    /**
     * Idem, la tolérance n'étant accordée que si la classe ORIGINE réside dans {@code paquetOrigineTolere} (ce paquet et ses sous-paquets ; {@code null} = origine quelconque) :
     * un autre module qui utiliserait la même classe cible reste refusé.
     */
    public static ArchRule modulesSansAccesAuxInternesDesAutres(String racine, Set<String> modules, Set<String> classesTolerees, String paquetOrigineTolere) {
        Pattern p = Pattern.compile("^" + Pattern.quote(racine) + "\\.([a-z]+)(?:\\.([a-z]+))?.*$");
        return classes().that(new DescribedPredicate<JavaClass>("appartiennent à un module") {
                    @Override public boolean test(JavaClass c) {
                        var m = p.matcher(c.getPackageName());
                        return m.matches() && modules.contains(m.group(1));
                    }
                })
                .should(new ArchCondition<JavaClass>("n'utiliser que le service des autres modules") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        String origine = p.matcher(c.getPackageName()).replaceFirst("$1");
                        for (Dependency d : c.getDirectDependenciesFromSelf()) {
                            var m = p.matcher(d.getTargetClass().getPackageName());
                            if (!m.matches() || !modules.contains(m.group(1)) || m.group(1).equals(origine)) continue;
                            if (classesTolerees.contains(d.getTargetClass().getName().split("[$]")[0])
                                    && (paquetOrigineTolere == null || c.getPackageName().equals(paquetOrigineTolere) || c.getPackageName().startsWith(paquetOrigineTolere + "."))) continue;
                            if (m.group(2) != null && SOUS_PAQUETS_INTERNES.contains(m.group(2))) {
                                ev.add(violated(d, d.getDescription() + " : accès aux internes d'un autre module (passer par son service)"));
                            }
                        }
                    }
                })
                .allowEmptyShould(true);
    }

    /** R4c : pas de cycle entre les paquets de premier niveau. */
    public static ArchRule paquetsSansCycle(String racine) {
        return slices().matching(racine + ".(*)..").should().beFreeOfCycles();
    }

    /** R6 (A-6b) : dans ces paquets, un repository n'est ni un CrudRepository/JpaRepository/JpaSpecificationExecutor ni n'expose findAll/findById/delete... */
    public static ArchRule repositoriesSansAccesGenerique(String... paquets) {
        return classes().that().resideInAnyPackage(paquets).and().areInterfaces()
                .should(new ArchCondition<JavaClass>("ne pas exposer d'accès générique non filtré par cabinet") {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        for (String interdit : SUPPORTS_SPRING_DATA_GENERIQUES) {
                            if (c.isAssignableTo(interdit)) ev.add(violated(c, c.getName() + " hérite de " + interdit));
                        }
                        for (JavaMethod m : c.getMethods()) {
                            if (METHODES_GENERIQUES.matcher(m.getName()).matches()) {
                                ev.add(violated(m, m.getFullName() + " est un accès générique (filtrer par cabinet_id)"));
                            }
                        }
                    }
                })
                .allowEmptyShould(true);
    }

    /**
     * Les classes du paquet source n'utilisent, dans le paquet cible, QUE les classes autorisées (ex. la facturation n'utilise de {@code priseencharge} que
     * {@code PecLecture}, qui seule verrouille une PEC dans le bon ordre).
     */
    public static ArchRule uniquementCesClassesDuPaquet(String paquetSource, String paquetCible, String... classesAutorisees) {
        Set<String> autorisees = Set.of(classesAutorisees);
        return noClasses().that().resideInAPackage(paquetSource)
                .should().dependOnClassesThat(new DescribedPredicate<JavaClass>("sont dans " + paquetCible + " hors " + autorisees) {
                    @Override public boolean test(JavaClass c) {
                        return c.getPackage().getName().startsWith(paquetCible.replace("..", "")) && !autorisees.contains(c.getName().split("[$]")[0]);
                    }
                })
                .allowEmptyShould(true);
    }

    private static final Set<String> TYPES_DECIMAUX = Set.of("double", "float", "java.math.BigDecimal", "java.lang.Double", "java.lang.Float");

    /**
     * Montants (ADR-009) : aucun champ, paramètre, retour, appel ni accès de champ de type double, float, BigDecimal (ni leurs enveloppes) dans ces
     * paquets. Une sélection VIDE fait échouer la règle (un paquet renommé ne la rend pas muette). Règle sur le bytecode ; {@code SourcesSansDecimalTest} la complète pour les variables locales, que le bytecode ne type pas.
     */
    public static ArchRule aucunTypeDecimal(String... paquets) {
        return classes().that().resideInAnyPackage(paquets)
                .should(new ArchCondition<JavaClass>("n'utiliser ni double, float ni BigDecimal") {
                    private void verifier(String contexte, JavaClass type, Object source, ConditionEvents ev) {
                        if (TYPES_DECIMAUX.contains(type.getName())) ev.add(violated(source, contexte + " : type décimal " + type.getName()));
                    }

                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        c.getFields().forEach(f -> verifier(f.getFullName(), f.getRawType(), f, ev));
                        c.getCodeUnits().forEach(m -> {
                            m.getRawParameterTypes().forEach(t -> verifier(m.getFullName() + " (paramètre)", t, m, ev));
                            if (m instanceof JavaMethod jm) verifier(m.getFullName() + " (retour)", jm.getRawReturnType(), m, ev);
                        });
                        c.getMethodCallsFromSelf().forEach(a -> {
                            verifier(a.getDescription() + " (retour de l'appel)", a.getTarget().getRawReturnType(), a, ev);
                            a.getTarget().getRawParameterTypes().forEach(t -> verifier(a.getDescription() + " (argument)", t, a, ev));
                            verifier(a.getDescription() + " (classe appelée)", a.getTargetOwner(), a, ev);
                        });
                        c.getFieldAccessesFromSelf().forEach(a -> verifier(a.getDescription(), a.getTarget().getRawType(), a, ev));
                    }
                });
    }

    /** R7 : les chemins d'écriture réservés au chargeur de démo ne sont utilisables que depuis le paquet demo. */
    public static ArchRule cheminsDemoReserves(String paquetDemo, String... classesReservees) {
        return noClasses().that().resideOutsideOfPackage(paquetDemo)
                .and(new DescribedPredicate<JavaClass>("ne sont pas elles-mêmes réservées") {
                    @Override public boolean test(JavaClass c) {
                        for (String n : classesReservees) if (c.isAssignableTo(n)) return false;
                        return true;
                    }
                })
                .should().dependOnClassesThat(new DescribedPredicate<JavaClass>("sont réservées au profil demo") {
                    @Override public boolean test(JavaClass c) {
                        for (String n : classesReservees) if (c.isAssignableTo(n)) return true;
                        return false;
                    }
                })
                .allowEmptyShould(true);
    }

    /** R8 (ADR-021) : seul le paquet autorisé (commun.crypto) utilise la classe protégée (AesGcmCipher) ; les autres passent par les convertisseurs. */
    public static ArchRule seulCePaquetUtilise(String paquetAutorise, String classeProtegee) {
        return noClasses().that().resideOutsideOfPackage(paquetAutorise)
                .should().dependOnClassesThat().haveFullyQualifiedName(classeProtegee)
                .allowEmptyShould(true);
    }

    /** R9 : un port (interface) n'a qu'une implémentation de production (évite deux beans et une résolution ambiguë, ex. NomsPatients). */
    public static ArchRule uneSeuleImplementation(String port, String implementation) {
        return classes().that().implement(port).and().areNotInterfaces()
                .should().haveFullyQualifiedName(implementation)
                .allowEmptyShould(true);
    }

    /** S4-17 : seules les méthodes de l'énumération elle-même peuvent référencer ces constantes (ex. DEPOSEE et REMBOURSEE de StatutCycle). */
    /**
     * Aucune classe du paquet n'appelle DIRECTEMENT {@code classe#methode(types)}. Règle NON transitive : un appel par une classe intermédiaire
     * située hors du paquet n'est pas vu ; l'ordre des verrous est donc aussi prouvé par des tests déterministes (VerrouPecPraticienTest).
     */
    public static ArchRule jamaisAppeler(String paquet, String classe, String methode, String... typesParametres) {
        return noClasses().that().resideInAPackage(paquet).should().callMethod(classe, methode, typesParametres);
    }

    public static ArchRule constantesReservees(String enumeration, Set<String> constantes) {
        return classes().that().doNotHaveFullyQualifiedName(enumeration)
                .should(new ArchCondition<JavaClass>("ne pas référencer " + constantes + " de " + enumeration) {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        c.getFieldAccessesFromSelf().forEach(a -> {
                            if (a.getTargetOwner().getName().equals(enumeration) && constantes.contains(a.getTarget().getName())) {
                                ev.add(violated(a, a.getDescription() + " : constante réservée"));
                            }
                        });
                    }
                })
                .allowEmptyShould(true);
    }

    /**
     * Comme {@link #constantesReservees(String, Set)}, avec des ORIGINES autorisées (« classe.méthode ») : seules ces méthodes peuvent référencer les constantes
     * (S7a : {@code PriseEnCharge.deposer} est la seule à poser {@code StatutCycle.DEPOSEE}).
     */
    public static ArchRule constantesReservees(String enumeration, Set<String> constantes, Set<String> originesAutorisees) {
        return classes().that().doNotHaveFullyQualifiedName(enumeration)
                .should(new ArchCondition<JavaClass>("ne référencer " + constantes + " de " + enumeration + " que depuis " + originesAutorisees) {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        c.getFieldAccessesFromSelf().forEach(a -> {
                            String origine = a.getOrigin().getOwner().getName() + "." + a.getOrigin().getName();
                            if (a.getTargetOwner().getName().equals(enumeration) && constantes.contains(a.getTarget().getName()) && !originesAutorisees.contains(origine)) {
                                ev.add(violated(a, a.getDescription() + " : constante réservée, origine non autorisée"));
                            }
                        });
                    }
                })
                .allowEmptyShould(true);
    }

    /** Seules les classes autorisées appellent {@code classeCible.methode} (n'importe quels paramètres) : la violation nomme l'appelant. */
    public static ArchRule seulsAppelants(String classeCible, String methode, Set<String> classesAutorisees) {
        return classes().that().doNotHaveFullyQualifiedName(classeCible)
                .should(new ArchCondition<JavaClass>("n'appeler " + classeCible + "." + methode + " que depuis " + classesAutorisees) {
                    @Override public void check(JavaClass c, ConditionEvents ev) {
                        if (classesAutorisees.contains(c.getName())) return;
                        c.getMethodCallsFromSelf().forEach(a -> {
                            if (a.getTargetOwner().getName().equals(classeCible) && a.getTarget().getName().equals(methode)) {
                                ev.add(violated(a, a.getDescription() + " : appel non autorisé"));
                            }
                        });
                    }
                })
                .allowEmptyShould(true);
    }
}
