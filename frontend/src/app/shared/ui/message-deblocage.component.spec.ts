import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { CATALOGUE_DEBLOCAGE, EntreeDeblocage, cleDeblocage, resoudreEntree } from '../../core/erreurs/catalogue-deblocage';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { MessageDeblocageComponent } from './message-deblocage.component';

@Component({
  imports: [MessageDeblocageComponent],
  template: `@if (affiche()) {
    <app-message-deblocage [code]="code()" [raison]="raison()" [contexte]="contexte()" [role]="role()" [focus]="focus()" [testid]="testid()" />
  }`,
})
class Hote {
  affiche = signal(true);
  code = signal('SEANCE_FACTUREE');
  raison = signal<string | undefined>(undefined);
  contexte = signal<Record<string, unknown>>({ cheminLien: '/ui' });
  role = signal<'KINE' | 'SECRETAIRE' | null>(null);
  focus = signal(true);
  testid = signal<string | undefined>(undefined);
}

describe('MessageDeblocageComponent (U1b.5, T4)', () => {
  function monter(init: Partial<Record<keyof Hote, unknown>> = {}) {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    document.body.appendChild(f.nativeElement);
    Object.entries(init).forEach(([k, v]) => ((f.componentInstance as unknown as Record<string, { set(v: unknown): void }>)[k]).set(v));
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    const q = (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
    return { f, hote: f.componentInstance, el, q, bloc: () => q('message-deblocage') as HTMLElement };
  }
  afterEach(() => vi.useRealTimers());

  it('rôle qui peut (kiné) : le moyen est un lien qui mène à l’action, avec « Vous pouvez le faire »', () => {
    const { q } = monter({ role: 'KINE' });
    expect(q('deblocage-quoi')?.textContent?.trim()).toBe('Cette séance est sur une facture.');
    expect(q('deblocage-comment')?.textContent?.trim()).toBe('Annuler la facture par un avoir, puis modifier la séance.');
    const a = q('deblocage-action') as HTMLAnchorElement;
    expect(a.tagName).toBe('A');
    expect(a.getAttribute('href')).toBe('/ui');
    expect(a.textContent?.trim()).toBe('Ouvrir la facture');
    expect(q('deblocage-qui')?.textContent?.trim()).toBe('Vous pouvez le faire.');
  });

  it('autre rôle (secrétaire) : « Demandez au kiné : ... » SANS aucun bouton ni lien', () => {
    const { el, q } = monter({ role: 'SECRETAIRE' });
    expect(q('deblocage-comment')?.textContent?.trim()).toBe('Demandez au kiné : annuler la facture par un avoir, puis modifier la séance.');
    expect(q('deblocage-qui')?.textContent?.trim()).toBe('À faire par le kiné.');
    expect(q('deblocage-action')).toBeNull();
    expect(el.querySelector('button, a')).toBeNull();
  });

  it('le rôle vient de la session quand il n’est pas imposé (kiné puis secrétaire)', () => {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    connecterEn(SECRETAIRE);
    const f = TestBed.createComponent(Hote);
    f.detectChanges();
    expect(f.nativeElement.querySelector('[data-testid="deblocage-action"]')).toBeNull();
    expect(f.nativeElement.querySelector('[data-testid="deblocage-comment"]').textContent).toContain('Demandez au kiné');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    connecterEn(KINE);
    const g = TestBed.createComponent(Hote);
    g.detectChanges();
    expect(g.nativeElement.querySelector('[data-testid="deblocage-action"]')).toBeTruthy();
  });

  it('variante « sans issue » (PEC_VERROUILLEE, trou 7) : dit la vérité, aucun chemin inventé, aucun bouton, aucun « Demandez »', () => {
    for (const role of ['KINE', 'SECRETAIRE'] as const) {
      TestBed.resetTestingModule();
      const { el, q } = monter({ code: 'PEC_VERROUILLEE', role });
      expect(q('deblocage-quoi')?.textContent?.trim()).toBe('Cette PEC est déposée ou remboursée : elle ne peut plus être modifiée.');
      expect(q('deblocage-comment')?.textContent?.trim()).toBe("Aucune correction n'est possible pour l'instant.");
      expect(el.querySelector('button, a')).toBeNull();
      expect(el.textContent).not.toContain('Demandez');
      expect(el.querySelector('[data-variante]')?.getAttribute('data-variante')).toBe('sans-issue');
    }
  });

  it('role="alert", data-code stable, data-testid conteneur par défaut et personnalisable', () => {
    const { bloc, hote, f, el } = monter();
    expect(bloc().getAttribute('role')).toBe('alert');
    expect(bloc().getAttribute('data-code')).toBe('SEANCE_FACTUREE');
    hote.testid.set('seance-erreur');
    f.detectChanges();
    expect(el.querySelector('[data-testid="seance-erreur"]')?.getAttribute('data-code')).toBe('SEANCE_FACTUREE');
  });

  it('l’icône est rendue (cadenas pour « sans issue », croix sinon), décorative', () => {
    for (const [code, role] of [['SEANCE_FACTUREE', 'KINE'], ['SEANCE_FACTUREE', 'SECRETAIRE'], ['PEC_VERROUILLEE', 'KINE']] as const) {
      TestBed.resetTestingModule();
      const { bloc } = monter({ code, role });
      const svg = bloc().querySelector('app-icone svg');
      expect(svg, `${code} ${role}`).toBeTruthy();
      expect(svg!.getAttribute('aria-hidden')).toBe('true');
    }
  });

  it('reçoit le focus à l’apparition', async () => {
    const { f, bloc, hote } = monter({ affiche: false });
    expect(document.activeElement).not.toBe(bloc());
    hote.affiche.set(true);
    f.detectChanges();
    await f.whenStable();
    expect(document.activeElement).toBe(bloc());
    expect(bloc().getAttribute('tabindex')).toBe('-1');
  });

  it('focus=false (catalogue) : pas de vol de focus', async () => {
    const { f, bloc } = monter({ focus: false });
    await f.whenStable();
    expect(document.activeElement).not.toBe(bloc());
  });

  it('reste affiché : aucune disparition automatique, même après une heure', async () => {
    vi.useFakeTimers();
    const { f, q } = monter();
    await vi.advanceTimersByTimeAsync(60 * 60 * 1000);
    f.detectChanges();
    expect(q('message-deblocage')).toBeTruthy();
    expect(q('deblocage-quoi')).toBeTruthy();
  });

  it('le code technique n’apparaît que dans « Détails pour le support », replié', () => {
    const { q, el } = monter();
    const d = q('deblocage-details') as HTMLDetailsElement;
    expect(d.open).toBe(false);
    expect(d.querySelector('summary')?.textContent?.trim()).toBe('Détails pour le support');
    expect(d.textContent).toContain('SEANCE_FACTUREE');
    const copie = el.cloneNode(true) as HTMLElement;
    copie.querySelector('details')?.remove();
    expect(copie.textContent).not.toContain('SEANCE_FACTUREE');
  });

  it('le lien peut être une action (declencher) plutôt qu’une route', () => {
    const declencher = vi.fn();
    const entree: EntreeDeblocage = { roleQuiPeut: 'TOUS', lien: () => ({ libelleCle: 'common.creer', testid: 'x', declencher }) };
    CATALOGUE_DEBLOCAGE['TEST_BOUTON'] = entree;
    try {
      const { q } = monter({ code: 'TEST_BOUTON', role: 'SECRETAIRE' });
      const b = q('deblocage-action') as HTMLButtonElement;
      expect(b.tagName).toBe('BUTTON');
      b.click();
      expect(declencher).toHaveBeenCalledTimes(1);
    } finally {
      delete CATALOGUE_DEBLOCAGE['TEST_BOUTON'];
    }
  });

  it('code inconnu : erreur de développement', () => {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    const f = TestBed.createComponent(Hote);
    f.componentInstance.code.set('CODE_QUI_N_EXISTE_PAS');
    expect(() => f.detectChanges()).toThrow(/CODE_QUI_N_EXISTE_PAS/);
  });

  describe('catalogue : résolution code[.raison]', () => {
    const cat: Record<string, EntreeDeblocage> = { A: { roleQuiPeut: 'KINE' }, 'A.R1': { roleQuiPeut: 'SECRETAIRE' } };
    it('la raison choisit l’entrée et la clé des textes ; sans entrée de raison, repli sur le code seul', () => {
      expect(resoudreEntree('A', 'R1', cat)).toEqual({ cle: 'A.R1', entree: cat['A.R1'] });
      expect(resoudreEntree('A', 'R2', cat)).toEqual({ cle: 'A', entree: cat['A'] });
      expect(resoudreEntree('A', undefined, cat)).toEqual({ cle: 'A', entree: cat['A'] });
      expect(resoudreEntree('Z', undefined, cat)).toBeNull();
      expect(cleDeblocage('A.R1', 'quoi')).toBe('deblocage.A.R1.quoi');
    });
  });
});
