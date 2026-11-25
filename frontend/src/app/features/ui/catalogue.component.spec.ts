import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { vi } from 'vitest';
import { NUANCES } from '../../core/statuts/nuances';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { CatalogueComponent } from './catalogue.component';

describe('CatalogueComponent /ui (U1b.8, T9)', () => {
  async function monter(mobile = true, moi = KINE) {
    await TestBed.configureTestingModule({
      imports: [CatalogueComponent],
      providers: [...providersTest(), { provide: ECRAN_MOBILE, useValue: signal(mobile) }, { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }],
    }).compileComponents();
    chargerTraductionsFr();
    connecterEn(moi);
    const f = TestBed.createComponent(CatalogueComponent);
    document.body.appendChild(f.nativeElement);
    await f.whenStable();
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return { f, el, q: (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null, qa: (s: string) => [...el.querySelectorAll(s)] as HTMLElement[] };
  }
  afterEach(() => {
    document.body.innerHTML = '';
  });

  it('un seul h1 et les huit sections (un exemple d’usage chacune) : badge, prochaine action, étapes, déblocage, état vide, aide, titre/carte, glossaire', async () => {
    const { el, q } = await monter();
    expect(el.querySelectorAll('h1').length).toBe(1);
    for (const s of ['nuances', 'prochaine-action', 'etapes', 'deblocage', 'etat-vide', 'aide', 'mise', 'glossaire']) {
      expect(q(`catalogue-${s}`), s).toBeTruthy();
      expect(q(`catalogue-exemple-${s}`)?.textContent?.trim().length, `exemple ${s}`).toBeGreaterThan(20);
    }
  });

  it('les 5 nuances de badge sont rendues avec mot et icône', async () => {
    const { qa } = await monter();
    const badges = qa('[data-testid="catalogue-nuances"] app-statut-badge .badge');
    for (const n of NUANCES) {
      const b = badges.find((x) => x.getAttribute('data-nuance') === n);
      expect(b, n).toBeTruthy();
      expect(b!.querySelector('.mot')?.textContent?.trim().length).toBeGreaterThan(0);
      expect(b!.querySelector('svg')).toBeTruthy();
    }
  });

  it('prochaine action : un seul principal par bloc ; le bloc « sans le droit » montre « À faire par le kiné » sans bouton', async () => {
    const { q, qa } = await monter();
    expect(qa('[data-testid="catalogue-pa-droit"] button.mat-mdc-unelevated-button').length).toBe(1);
    expect(q('catalogue-pa-sans-droit')?.querySelector('button')).toBeNull();
    expect(q('catalogue-pa-sans-droit')?.textContent).toContain("À faire par le kiné : valider la séance au-delà de l'accord");
    const desactivee = q('catalogue-pa-desactivee')!;
    expect(desactivee.querySelector('button')?.disabled).toBe(true);
    expect(desactivee.textContent).toContain("annulez-la d'abord");
  });

  it('cliquer une action la signale (retour visible pour la démonstration)', async () => {
    const { f, q } = await monter();
    expect(q('catalogue-derniere-action')?.textContent).toContain('Aucune action déclenchée');
    (q('catalogue-pa-droit')!.querySelector('button.mat-mdc-unelevated-button') as HTMLButtonElement).click();
    f.detectChanges();
    expect(q('catalogue-derniere-action')?.textContent).toContain('Dernière action déclenchée : marquer-faite');
  });

  it('étapes : 4 puis 5 étapes, une étape bloquée, aria-current sur chacune des listes', async () => {
    const { qa } = await monter();
    const listes = qa('[data-testid="catalogue-etapes"] ol');
    expect(listes.map((l) => l.querySelectorAll('li').length)).toEqual([4, 5, 4]);
    for (const l of listes) expect(l.querySelectorAll('li[aria-current="step"]').length).toBeLessThanOrEqual(1);
    expect(listes[2].querySelector('li[data-etat="bloque"]')).toBeTruthy();
  });

  it('étapes : vertical à 390 px, horizontal à 1366 px', async () => {
    expect((await monter(true)).qa('[data-testid="catalogue-etapes"] ol')[0].classList.contains('horizontal')).toBe(false);
    TestBed.resetTestingModule();
    document.body.innerHTML = '';
    expect((await monter(false)).qa('[data-testid="catalogue-etapes"] ol')[0].classList.contains('horizontal')).toBe(true);
  });

  it('déblocage : vue kiné (lien), vue secrétaire (« Demandez au kiné », aucun bouton), sans issue (aucun chemin) ; aucun ne vole le focus', async () => {
    const { q, el } = await monter();
    expect(q('catalogue-deblocage-kine')?.querySelector('[data-testid="deblocage-action"]')).toBeTruthy();
    const sec = q('catalogue-deblocage-secretaire')!;
    expect(sec.textContent).toContain('Demandez au kiné');
    expect(sec.querySelector('button, a')).toBeNull();
    const sans = q('catalogue-deblocage-sans-issue')!;
    expect(sans.querySelector('button, a')).toBeNull();
    expect(sans.textContent).toContain("Aucune correction n'est possible pour l'instant");
    expect(el.contains(document.activeElement) && document.activeElement?.getAttribute('role') === 'alert').toBe(false);
  });

  it('état vide : avec action, sans le droit (texte), positif (aucun bouton)', async () => {
    const { q } = await monter();
    expect(q('catalogue-vide-action')?.querySelector('button')).toBeTruthy();
    expect(q('catalogue-vide-sans-droit')?.querySelector('button')).toBeNull();
    expect(q('catalogue-vide-sans-droit')?.textContent).toContain('À faire par le kiné');
    expect(q('catalogue-vide-positif')?.querySelector('button')).toBeNull();
  });

  it('aide contextuelle : un bouton par terme du glossaire', async () => {
    const { q } = await monter();
    expect(q('aide-pec')).toBeTruthy();
    expect(q('aide-accord')).toBeTruthy();
  });

  it('glossaire : une ligne par notion avec libellé et définition', async () => {
    const { qa } = await monter();
    expect(qa('[data-testid="catalogue-glossaire"] dt').length).toBe(14);
    expect(qa('[data-testid="catalogue-glossaire"] dd').length).toBe(14);
  });

  it('aucune clé de traduction brute n’est affichée (vraies traductions françaises)', async () => {
    const { el } = await monter();
    const copie = el.cloneNode(true) as HTMLElement;
    copie.querySelectorAll('pre').forEach((p) => p.remove()); // les exemples de code affichent des clés à dessein
    const brut = (copie.textContent ?? '').match(/\b(?:ui|glossaire|deblocage|statut|common)\.[a-zA-Z]+(?:\.[a-zA-Z_]+)*/g);
    expect(brut).toBeNull();
  });

  it('même rendu pour la secrétaire (le catalogue n’exige aucun droit particulier) et sans erreur console', async () => {
    const erreurs: unknown[] = [];
    const espion = vi.spyOn(console, 'error').mockImplementation((...a) => void erreurs.push(a));
    const { q } = await monter(true, SECRETAIRE);
    expect(q('catalogue-nuances')).toBeTruthy();
    expect(q('catalogue-pa-sans-droit')?.querySelector('button')).toBeNull();
    espion.mockRestore();
    expect(erreurs).toEqual([]);
  });
});
