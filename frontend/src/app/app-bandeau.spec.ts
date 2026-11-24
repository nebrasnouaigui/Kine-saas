import { readFileSync } from 'node:fs';
import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { providersTest } from './testing/fixtures';
import { App } from './app';
import { ConfigService } from './core/config/config.service';

/** T13, U1a.5 : le bandeau DONNÉES FICTIVES reste visible (même testid, même role) mais devient une bande « Attention » de 28 px au plus, plus la bande rouge pleine largeur. */
describe('App : bandeau DONNÉES FICTIVES (U1a.5)', () => {
  const source = readFileSync('src/app/app.ts', 'utf8');
  const regleBandeau = /\.bandeau\s*\{([^}]*)\}/.exec(source)?.[1] ?? '';

  async function monter(donneesFictives: boolean) {
    await TestBed.configureTestingModule({ imports: [App], providers: providersTest() }).compileComponents();
    TestBed.inject(ConfigService).charger().subscribe();
    TestBed.inject(HttpTestingController).expectOne('/api/v1/config').flush({ environnement: 'DEMO', donneesFictives });
    const f = TestBed.createComponent(App);
    await f.whenStable();
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('présent avec le même data-testid et role="status" quand donneesFictives, texte issu de i18n', async () => {
    const b = (await monter(true)).querySelector('[data-testid="bandeau-fictif"]')!;
    expect(b).toBeTruthy();
    expect(b.getAttribute('role')).toBe('status');
    expect(b.textContent?.trim()).toBe('common.donneesFictives');
  });

  it('porte la classe de la nuance Attention', async () => {
    expect((await monter(true)).querySelector('[data-testid="bandeau-fictif"]')!.classList.contains('attention')).toBe(true);
  });

  it('absent du DOM quand donneesFictives est faux', async () => {
    expect((await monter(false)).querySelector('[data-testid="bandeau-fictif"]')).toBeNull();
  });

  it('style : hauteur de 28 px au plus (valeur CSS lue dans le composant), jetons Attention, plus aucun fond rouge plein', () => {
    expect(regleBandeau, 'règle .bandeau introuvable dans app.ts').not.toBe('');
    const hauteur = /block-size:\s*(\d+)px/.exec(regleBandeau);
    expect(hauteur, 'block-size en px attendu').toBeTruthy();
    expect(Number(hauteur![1])).toBeLessThanOrEqual(28);
    expect(regleBandeau).toContain('var(--kine-attention-fond)');
    expect(regleBandeau).toContain('var(--kine-attention-texte)');
    expect(regleBandeau).toContain('var(--kine-attention-bord)');
    expect(regleBandeau).not.toMatch(/#|rgb|erreur|error/i);
  });
});
