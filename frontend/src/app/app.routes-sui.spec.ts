import { Component, EnvironmentInjector, runInInjectionContext } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { Route, TitleStrategy, provideRouter, withInMemoryScrolling, withPreloading } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Observable, of } from 'rxjs';
import { vi } from 'vitest';
import { appConfig } from './app.config';
import { routes } from './app.routes';
import { accueilParDefautGuard } from './core/auth/permission.guard';
import { PLANIFIER_IDLE, PrechargementParPermission } from './core/routing/precharge-par-permission';
import { TitreTraduitStrategy } from './core/routing/titre-traduit.strategy';
import { KINE, LECTEUR, SECRETAIRE, connecterEn, providersTest } from './testing/fixtures';
import { AccueilComponent } from './core/layout/accueil.component';
import { readFileSync } from 'node:fs';

const shell = (): Route => routes.find((r) => r.path === '')!;
const enfants = (): Route[] => shell().children!;
const feuilles = (): Route[] => [routes.find((r) => r.path === 'connexion')!, ...enfants().filter((r) => r.path !== '')];

describe('routes S-UI-1a : /accueil explicite (D2), garde par défaut INCHANGÉE (T16)', () => {
  it('/accueil existe sous le shell, chargée à la demande, ouverte à tout utilisateur connecté (aucune permission requise)', async () => {
    const r = enfants().find((x) => x.path === 'accueil')!;
    expect(r).toBeTruthy();
    expect(r.component).toBeUndefined();
    expect(r.canActivate ?? []).not.toContain(accueilParDefautGuard);
    expect(r.data?.['permission']).toBeUndefined();
    expect(await (r.loadComponent as () => Promise<unknown>)()).toBe(AccueilComponent);
  });

  it('la route vide garde accueilParDefautGuard (kiné et secrétaire arrivent toujours sur /agenda)', () => {
    const vide = enfants().find((x) => x.path === '' && x.pathMatch === 'full')!;
    expect(vide.canActivate).toEqual([accueilParDefautGuard]);
  });

  it('accueilParDefautGuard : /agenda avec AGENDA_LIRE, accueil sans (comportement d’origine)', () => {
    TestBed.configureTestingModule({ providers: providersTest() });
    const evaluer = () => runInInjectionContext(TestBed.inject(EnvironmentInjector), () => accueilParDefautGuard({} as never, {} as never));
    connecterEn(KINE);
    expect(String(evaluer())).toBe('/agenda');
    connecterEn({ ...SECRETAIRE, permissions: ['PATIENT_LIRE'] });
    expect(evaluer()).toBe(true);
  });

  it('une route inconnue redirige toujours vers la racine', () => {
    expect(routes.find((r) => r.path === '**')?.redirectTo).toBe('');
  });
});

describe('routes S-UI-1a : titre traduit de chaque route (accessibilité, onglets)', () => {
  const chemins = () => feuilles().map((r) => r.path);

  it('chaque écran déclare un title (clé titre.*), sans donnée personnelle ni identifiant', () => {
    const sans = feuilles().filter((r) => !r.redirectTo && typeof r.title !== 'string').map((r) => r.path);
    expect(sans).toEqual([]);
    for (const r of feuilles()) expect(r.title as string).toMatch(/^titre\.[a-zA-Z]+$/);
  });

  it('les clés de titre existent en fr ET en ar (parité ADR-010)', () => {
    for (const l of ['fr', 'ar']) {
      const j = JSON.parse(readFileSync(`public/i18n/${l}.json`, 'utf8')) as { titre: Record<string, string> };
      for (const r of feuilles()) expect(j.titre[(r.title as string).slice('titre.'.length)], `${l} ${r.title}`).toBeTruthy();
    }
    expect(chemins().length).toBeGreaterThanOrEqual(20); // S7a : quatre routes d'encaissement sont passées dans un chunk paresseux (leurs titres : app.routes-declaration.spec.ts)
  });

  it('la stratégie de titre est enregistrée dans la configuration de l’application', () => {
    const fournisseurs = JSON.stringify((appConfig.providers as unknown[]).map((p) => (p as { provide?: { name?: string } }).provide?.name));
    expect(fournisseurs).toContain('TitleStrategy');
  });

  describe('TitreTraduitStrategy', () => {
    @Component({ template: '' })
    class Vide {}
    async function naviguer(url: string, titre: string) {
      TestBed.configureTestingModule({
        providers: [
          ...providersTest([{ path: 'agenda', component: Vide, title: titre }, { path: 'sans', component: Vide }]),
          { provide: TitleStrategy, useClass: TitreTraduitStrategy },
        ],
      });
      await RouterTestingHarness.create(url);
      await vi.waitFor(() => expect(TestBed.inject(Title).getTitle()).toBeTruthy());
      return TestBed.inject(Title).getTitle();
    }
    it('affiche « <titre de la page> · <nom de l’application> » (la clé est traduite)', async () => {
      expect(await naviguer('/agenda', 'titre.agenda')).toBe('titre.agenda · app.nom');
    });
    it('sans title de route : le nom de l’application seul', async () => {
      expect(await naviguer('/sans', 'titre.agenda')).toBe('app.nom');
    });
  });
});

describe('routes S-UI-1a : préchargement après connexion selon les permissions', () => {
  const auth = (moi: typeof KINE | null) => {
    TestBed.configureTestingModule({
      providers: [...providersTest(), PrechargementParPermission, { provide: PLANIFIER_IDLE, useValue: (t: () => void) => t() }],
    });
    if (moi) connecterEn(moi);
    return TestBed.inject(PrechargementParPermission);
  };
  const charge = () => vi.fn(() => of('ok'));
  const lancer = async (s: PrechargementParPermission, route: Route, load: () => Observable<unknown>) => {
    let sortie: unknown = 'jamais';
    s.preload(route, load).subscribe((v: unknown) => (sortie = v));
    await new Promise((fin) => setTimeout(fin));
    return sortie;
  };
  @Component({ template: '' })
  class VidePrecharge {}
  const route = (path: string, permission?: string): Route => ({ path, data: permission ? { permission } : undefined, loadComponent: async () => VidePrecharge });

  it('avant la connexion : rien n’est préchargé (pas de téléchargement inutile sur l’écran de connexion)', async () => {
    const s = auth(null);
    const load = charge();
    await lancer(s, route('agenda', 'AGENDA_LIRE'), load);
    expect(load).not.toHaveBeenCalled();
  });

  it('connecté avec la permission : la route est préchargée', async () => {
    const s = auth(KINE);
    const load = charge();
    expect(await lancer(s, route('agenda', 'AGENDA_LIRE'), load)).toBe('ok');
    expect(load).toHaveBeenCalledTimes(1);
  });

  it('JAMAIS une route que les permissions refusent (secrétaire : ni Paramètres ni Utilisateurs ni Journal)', async () => {
    const s = auth(SECRETAIRE);
    for (const [p, perm] of [['parametres', 'CABINET_PARAMETRER'], ['utilisateurs', 'UTILISATEUR_GERER'], ['audit', 'AUDIT_LIRE']]) {
      const load = charge();
      await lancer(s, route(p, perm), load);
      expect(load, p).not.toHaveBeenCalled();
    }
    const ok = charge();
    await lancer(s, route('caisse', 'ENCAISSER'), ok);
    expect(ok).toHaveBeenCalled();
  });

  it('un utilisateur en lecture seule ne précharge ni l’agenda ni la caisse', async () => {
    const s = auth(LECTEUR);
    const a = charge();
    const c = charge();
    await lancer(s, route('agenda', 'AGENDA_LIRE'), a);
    await lancer(s, route('caisse', 'ENCAISSER'), c);
    expect(a).not.toHaveBeenCalled();
    expect(c).not.toHaveBeenCalled();
  });

  it('les routes à paramètre (détails, formulaires : ":id") ne sont pas préchargées : seules les destinations de navigation le sont', async () => {
    const s = auth(KINE);
    const load = charge();
    await lancer(s, route('patients/:id', 'PATIENT_LIRE'), load);
    expect(load).not.toHaveBeenCalled();
  });

  it('mot de passe temporaire non changé : rien n’est préchargé', async () => {
    const s = auth({ ...KINE, doitChangerMotDePasse: true });
    const load = charge();
    await lancer(s, route('agenda', 'AGENDA_LIRE'), load);
    expect(load).not.toHaveBeenCalled();
  });

  it('mode économie de données du navigateur (Save-Data) : rien n’est préchargé', async () => {
    const s = auth(KINE);
    const avant = Object.getOwnPropertyDescriptor(globalThis.navigator, 'connection');
    Object.defineProperty(globalThis.navigator, 'connection', { value: { saveData: true }, configurable: true });
    try {
      const load = charge();
      await lancer(s, route('agenda', 'AGENDA_LIRE'), load);
      expect(load).not.toHaveBeenCalled();
    } finally {
      if (avant) Object.defineProperty(globalThis.navigator, 'connection', avant);
      else delete (globalThis.navigator as unknown as Record<string, unknown>)['connection'];
    }
  });

  it('le chargement attend une période d’inactivité (il ne se lance pas avant l’appel du planificateur)', () => {
    let tache: (() => void) | null = null;
    TestBed.configureTestingModule({
      providers: [...providersTest(), PrechargementParPermission, { provide: PLANIFIER_IDLE, useValue: (t: () => void) => (tache = t) }],
    });
    connecterEn(KINE);
    const load = charge();
    TestBed.inject(PrechargementParPermission).preload(route('agenda', 'AGENDA_LIRE'), load).subscribe();
    expect(load).not.toHaveBeenCalled();
    tache!();
    return vi.waitFor(() => expect(load).toHaveBeenCalledTimes(1));
  });

  it('la configuration de l’application branche la stratégie ET le retour en haut de page', () => {
    // Le test lit les fournisseurs réels : la fonction provideRouter(routes, ...) de app.config doit passer ces deux fonctionnalités.
    const src = readFileSync('src/app/app.config.ts', 'utf8');
    expect(src).toMatch(/withPreloading\(\s*PrechargementParPermission\s*\)/);
    expect(src).toMatch(/withInMemoryScrolling\(\{\s*scrollPositionRestoration:\s*'top'\s*\}\)/);
    expect(typeof withPreloading).toBe('function');
    expect(typeof withInMemoryScrolling).toBe('function');
    expect(typeof provideRouter).toBe('function'); // le défilement réel n'est pas testable sous TestBed (le routeur ne l'initialise qu'au démarrage de l'application)
  });
});
