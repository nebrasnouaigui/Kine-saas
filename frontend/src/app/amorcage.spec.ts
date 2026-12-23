import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { vi } from 'vitest';
import { KINE, SECRETAIRE, LECTEUR } from './testing/fixtures';
import { App } from './app';
import { appConfig } from './app.config';

/**
 * Amorçage réel (BUG-1 de S-UI-1a) : les providers de `app.config.ts` sont utilisés TELS QUELS (routeur, stratégie de titre, traducteur,
 * intercepteurs). Seul le réseau est remplacé par le faux backend HTTP. L'application doit démarrer sans dépendance circulaire (NG0200)
 * et afficher le formulaire sur /connexion. Un test qui court-circuite les providers ne voit pas ce genre de défaut.
 */
describe('amorçage de l’application (app.config.ts réel)', () => {
  it('démarre sans NG0200 et rend connexion-form sur /connexion', async () => {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const ctrl = TestBed.inject(HttpTestingController);
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));

    // Résolution des services du démarrage : c'est ici que NG0200 était levé.
    const router = TestBed.inject(Router);
    TestBed.inject(TranslateService);
    const f = TestBed.createComponent(App);

    await router.navigateByUrl('/connexion');
    // Réseau factice : traductions, /config puis /auth/me (401 = pas de session).
    for (let i = 0; i < 20; i++) {
      await new Promise((r) => setTimeout(r, 0));
      for (const r of ctrl.match(() => true)) {
        if (r.request.url.includes('/i18n/')) r.flush({ auth: { connexion: { titre: 'Connexion' } } });
        else if (r.request.url.endsWith('/config')) r.flush({ environnement: 'DEMO', donneesFictives: true });
        else r.flush({}, { status: 401, statusText: 'U' });
      }
      f.detectChanges();
      if (f.nativeElement.querySelector('[data-testid="connexion-form"]')) break;
    }
    espion.mockRestore();
    expect(JSON.stringify(erreurs)).not.toContain('NG0200');
    await vi.waitFor(() => expect(f.nativeElement.querySelector('[data-testid="connexion-form"]')).toBeTruthy());
  });
  // S-UI-1b : le catalogue /ui (chargé à la demande, garde, composants communs, feuille d'aide) traverse lui aussi les providers RÉELS.
  it('session ouverte, environnement DEMO : /ui s’affiche avec les providers réels, sans NG0200 ni erreur console', async () => {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const ctrl = TestBed.inject(HttpTestingController);
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));
    const router = TestBed.inject(Router);
    TestBed.inject(TranslateService);
    const f = TestBed.createComponent(App);

    const fr = { ui: { catalogue: { titre: 'Catalogue des composants' } }, titre: { ui: 'Catalogue' } };
    const repondre = () => {
      for (const r of ctrl.match(() => true)) {
        if (r.request.url.includes('/i18n/')) r.flush(fr);
        else if (r.request.url.endsWith('/config')) r.flush({ environnement: 'DEMO', donneesFictives: true });
        else if (r.request.url.endsWith('/auth/me')) r.flush(KINE);
        else r.flush([]);
      }
    };
    const navigation = router.navigateByUrl('/ui');
    for (let i = 0; i < 40; i++) {
      await new Promise((r) => setTimeout(r, 0));
      repondre();
      f.detectChanges();
      if (f.nativeElement.querySelector('[data-testid="catalogue"]')) break;
    }
    await navigation;
    espion.mockRestore();
    expect(erreurs).toEqual([]);
    expect(JSON.stringify(erreurs)).not.toContain('NG0200');
    await vi.waitFor(() => {
      repondre();
      f.detectChanges();
      expect(f.nativeElement.querySelector('[data-testid="catalogue"]')).toBeTruthy();
    });
    expect(router.url).toBe('/ui');
  });

  /**
   * S-UI-3a et S-UI-2 : les écrans touchés (page « réservée au kiné », agenda avec son magasin et le jeton ECRAN_MOBILE, liste des patients en cartes ou tableau)
   * traversent les providers RÉELS (routeur, garde de permission, traducteur, intercepteurs) : aucun NG0200, aucune erreur console.
   */
  async function ouvrirAvecProvidersReels(moi: typeof KINE, url: string, testid: string): Promise<{ erreurs: unknown[]; url: string; document: HTMLElement }> {
    TestBed.configureTestingModule({ providers: [...appConfig.providers, provideHttpClientTesting()] });
    const ctrl = TestBed.inject(HttpTestingController);
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));
    const router = TestBed.inject(Router);
    TestBed.inject(TranslateService);
    const f = TestBed.createComponent(App);
    const repondre = () => {
      for (const r of ctrl.match(() => true)) {
        const u = r.request.url;
        if (u.includes('/i18n/')) r.flush({});
        else if (u.endsWith('/config')) r.flush({ environnement: 'DEMO', donneesFictives: true });
        else if (u.endsWith('/auth/me')) r.flush(moi);
        else if (u.endsWith('/cabinet/parametres')) r.flush({ fuseau: 'Africa/Tunis', dureeSeanceDefautMinutes: 30 });
        else if (u.endsWith('/moi/premiers-pas')) r.flush(premiersPas(moi));
        else if (u.endsWith('/factures-a-declarer')) r.flush({ seuilJours: 30, modeEssai: true, nbEssaiIgnorees: 0, tronque: false, nbAutreBureau: null, items: [] });
        else if (u.endsWith('/factures-a-declarer/resume')) r.flush({ seuilJours: 30, nbADeclarer: 0, nbEnAlerte: 0, modeEssai: true });
        else if (/\/declarations(\?|$)/.test(u) || /\/encaissements(\?|$)/.test(u)) r.flush({ content: [], page: 0, size: 20, totalElements: 0 });
        else if (u.includes('/caisse')) r.flush({ date: '2026-11-28', totauxParMode: { ESPECES: 0, CHEQUE: 0, VIREMENT: 0 }, totalGeneralMillimes: 0, lignes: [] });
        else if (u.includes('/patients') && !u.includes('/patients/')) r.flush({ content: [], page: 0, size: 10, totalElements: 0 });
        else if (/\/(pec|recus|encaissements|declarations)\/[0-9a-f-]{36}/.test(u)) r.flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
        else r.flush([]);
      }
    };
    const navigation = router.navigateByUrl(url);
    for (let i = 0; i < 60; i++) {
      await new Promise((r) => setTimeout(r, 0));
      repondre();
      f.detectChanges();
      if (f.nativeElement.querySelector(`[data-testid="${testid}"]`)) break;
    }
    await navigation;
    espion.mockRestore();
    await vi.waitFor(() => {
      repondre();
      f.detectChanges();
      expect(f.nativeElement.querySelector(`[data-testid="${testid}"]`), `${testid} sur ${url}`).toBeTruthy();
    });
    return { erreurs, url: router.url, document: f.nativeElement as HTMLElement };
  }

  /** Réponse du serveur livré pour un cabinet neuf : le kiné a 5 étapes ; la secrétaire 4, avec le tarif SANS lien (elle n'a pas le droit de paramétrer). */
  const premiersPas = (moi: typeof KINE) => {
    const kine = moi.role === 'KINE';
    const etapes = [
      { code: 'TARIF_DUREE', fait: false, droitRequis: 'CABINET_PARAMETRER', lienFront: kine ? '/parametres' : null },
      { code: 'PREMIER_PATIENT', fait: false, droitRequis: 'PATIENT_ECRIRE', lienFront: '/patients/nouveau' },
      { code: 'PREMIERE_PLANIFICATION', fait: false, droitRequis: 'AGENDA_ECRIRE', lienFront: '/agenda' },
      ...(kine ? [{ code: 'PREMIERE_PEC', fait: false, droitRequis: 'PRISE_EN_CHARGE_ECRIRE', lienFront: '/patients' }] : []),
      { code: 'PREMIER_ENCAISSEMENT', fait: false, droitRequis: 'ENCAISSER', lienFront: '/agenda' },
    ];
    return { etapes, faites: 0, total: etapes.length, masquee: false };
  };

  /** S-UI-4a : l'accueil (checklist, service des premiers pas, entrée « Aide » de la barre haute) traverse les providers RÉELS. */
  it('S-UI-4a : /accueil du kiné affiche la checklist « 0 sur 5 » et l’entrée « Aide », avec les providers réels, sans NG0200 ni erreur console', async () => {
    const r = await ouvrirAvecProvidersReels(KINE, '/accueil', 'checklist');
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
    const barre = r.document.querySelector('[data-testid="checklist-barre"]') as HTMLProgressElement; // traductions vides dans ce test : on lit la barre, pas le texte
    expect([barre.value, barre.max]).toEqual([0, 5]);
    expect(r.document.querySelector('[data-testid="menu-aide"]')).toBeTruthy();
  });

  it('S-UI-4a : /accueil de la secrétaire : 4 étapes, l’étape tarif sans lien (« Demandez au kiné »), avec les providers réels', async () => {
    const r = await ouvrirAvecProvidersReels(SECRETAIRE, '/accueil', 'checklist');
    expect(r.erreurs).toEqual([]);
    expect(r.document.querySelectorAll('[data-testid^="checklist-etape-"]')).toHaveLength(4);
    expect(r.document.querySelector('[data-testid="checklist-lien-TARIF_DUREE"]')).toBeNull();
    expect(r.document.querySelector('[data-testid="checklist-demande-TARIF_DUREE"]')).toBeTruthy();
    expect(r.document.querySelector('[data-testid="checklist-lien-PREMIER_PATIENT"]')).toBeTruthy();
  });

  it('U3a.7 : une secrétaire qui ouvre /parametres voit la page « réservée au kiné » (providers réels, plus de redirection silencieuse)', async () => {
    const r = await ouvrirAvecProvidersReels(SECRETAIRE, '/parametres', 'acces-refuse');
    expect(r.url).toBe('/acces-refuse');
    expect(r.erreurs).toEqual([]);
  });

  it('S-UI-2 : l’agenda (magasin, cartes, jeton ECRAN_MOBILE réel) s’affiche avec les providers réels, sans NG0200 ni erreur console', async () => {
    const r = await ouvrirAvecProvidersReels(KINE, '/agenda', 'agenda-titre');
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
  });

  it('S-UI-2 : la liste des patients s’affiche avec les providers réels, sans NG0200 ni erreur console', async () => {
    const r = await ouvrirAvecProvidersReels(SECRETAIRE, '/patients', 'patients-recherche-form');
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
  });

  /**
   * S-UI-3b : les écrans touchés (fiche PEC avec stepper et bouton principal, détail d'encaissement, reçu avec cabinet et PEC) traversent les providers RÉELS.
   * Le serveur factice répond 404 : la fiche, le détail et le reçu s'affichent avec leur message sans NG0200 ni erreur console.
   */
  it.each([
    ['/pec/50000000-0000-4000-8000-000000000001', 'pec-introuvable'],
    ['/encaissements/60000000-0000-4000-8000-000000000001', 'detail-enc-titre'],
    ['/recus/63000000-0000-4000-8000-000000000001', 'recu-actions'],
  ])('S-UI-3b : %s s’affiche avec les providers réels, sans NG0200 ni erreur console', async (url, testid) => {
    const r = await ouvrirAvecProvidersReels(KINE, url, testid);
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
  });

  /**
   * S7a lot 1 : les écrans de déclaration (chunk paresseux, garde DECLARATION_GERER, service, menu et pastille) et le regroupement paresseux des routes d'encaissement
   * traversent les providers RÉELS : aucun NG0200, aucune erreur console. La secrétaire est renvoyée vers la page « accès réservé ».
   */
  it.each([
    ['/declarations', 'declarations-titre'],
    ['/declarations/a-declarer', 'a-declarer-titre'],
    ['/declarations/81000000-0000-4000-8000-000000000001', 'declaration-introuvable'],
    ['/declarations/81000000-0000-4000-8000-000000000001/imprimer', 'decl-doc-erreur'],
    ['/declarations/81000000-0000-4000-8000-000000000001/factures-imprimables', 'lot-factures-erreur'],
    ['/declarations/81000000-0000-4000-8000-000000000001/memoires-imprimables', 'lot-memoires-erreur'],
    ['/caisse', 'caisse-titre'],
    ['/impayes', 'impayes-titre'],
  ])('S7a : %s s’affiche avec les providers réels (kiné), sans NG0200 ni erreur console', async (url, testid) => {
    const r = await ouvrirAvecProvidersReels(KINE, url, testid);
    expect(JSON.stringify(r.erreurs)).not.toContain('NG0200');
    expect(r.erreurs).toEqual([]);
    expect(r.url).toBe(url);
  });

  it('S7a : la secrétaire qui ouvre /declarations est renvoyée vers la page « accès réservé » (garde DECLARATION_GERER, providers réels)', async () => {
    const r = await ouvrirAvecProvidersReels(SECRETAIRE, '/declarations', 'acces-refuse');
    expect(r.url).toBe('/acces-refuse');
    expect(r.erreurs).toEqual([]);
  });

  /** REVUE S7a : le profil LECTEUR (PATIENT_LIRE seule, sans ENCAISSER) est renvoyé vers « accès réservé » sur les routes d'encaissement regroupées (garde du groupe { path: '' }). */
  it.each(['/caisse', '/impayes', '/recus/81000000-0000-4000-8000-000000000001', '/encaissements/81000000-0000-4000-8000-000000000001'])(
    'S7a : le lecteur (sans ENCAISSER) sur %s est renvoyé vers /acces-refuse (providers réels)',
    async (url) => {
      const r = await ouvrirAvecProvidersReels(LECTEUR, url, 'acces-refuse');
      expect(r.url).toBe('/acces-refuse');
    },
  );
});
