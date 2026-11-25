import { TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { AccesRefuseComponent } from './acces-refuse.component';
import { routes } from '../../app.routes';

describe('page « Cette partie est réservée au kiné » (U3a.7)', () => {
  function monter(moi = SECRETAIRE) {
    TestBed.configureTestingModule({ imports: [AccesRefuseComponent], providers: providersTest() });
    chargerTraductionsFr();
    connecterEn(moi);
    const f = TestBed.createComponent(AccesRefuseComponent);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return { el, q: (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null };
  }

  it('affiche le titre « Cette partie est réservée au kiné » et une explication, dans une région annoncée', () => {
    const { q } = monter();
    expect(q('acces-refuse')).not.toBeNull();
    expect(q('acces-refuse-titre')?.textContent?.trim()).toBe('Cette partie est réservée au kiné');
    expect(q('acces-refuse-texte')?.textContent?.trim().length).toBeGreaterThan(20);
    expect(q('acces-refuse')?.getAttribute('role')).toBe('alert');
  });

  it('propose un lien vers l agenda quand l utilisateur peut le lire', () => {
    const { q } = monter();
    const lien = q('acces-refuse-lien-agenda') as HTMLAnchorElement;
    expect(lien.getAttribute('href')).toBe('/agenda');
    expect(lien.textContent?.trim()).toBe("Retourner à l'agenda");
  });

  it('sans droit de lecture de l agenda, le lien mène à l accueil (jamais vers une autre page interdite)', () => {
    const { q } = monter({ ...SECRETAIRE, permissions: ['PATIENT_LIRE'] });
    expect(q('acces-refuse-lien-agenda')).toBeNull();
    expect((q('acces-refuse-lien-accueil') as HTMLAnchorElement).getAttribute('href')).toBe('/accueil');
  });

  it('aucun code technique à l écran', () => {
    const { el } = monter();
    expect(el.textContent).not.toMatch(/ACCES_REFUSE|403/);
  });
});

describe('routes : accès refusé (U3a.7)', () => {
  const enfants = routes.flatMap((r) => r.children ?? []);

  it('la route /acces-refuse existe sous le shell, sans garde de permission, chargée à la demande', () => {
    const r = enfants.find((x) => x.path === 'acces-refuse');
    expect(r).toBeTruthy();
    expect(r!.canActivate ?? []).toHaveLength(0);
    expect(typeof r!.loadComponent).toBe('function');
    expect(r!.title).toBe('titre.accesRefuse');
  });

  it('inchangé : « / » garde sa redirection par défaut et une route inexistante redirige toujours vers « / »', () => {
    expect(routes.find((x) => x.path === '**')?.redirectTo).toBe('');
    expect(enfants.find((x) => x.path === '' && x.pathMatch === 'full')?.canActivate?.length).toBe(1);
  });

  it('le titre de la route existe en français et en arabe (TODO_AR)', () => {
    for (const l of ['fr', 'ar']) {
      const d = JSON.parse(readFileSync(resolve(process.cwd(), `public/i18n/${l}.json`), 'utf8')) as { titre: Record<string, string> };
      expect(d.titre['accesRefuse'], l).toBeTruthy();
    }
  });
});
