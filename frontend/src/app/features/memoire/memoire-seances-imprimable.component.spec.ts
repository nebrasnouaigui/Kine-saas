import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach, vi } from 'vitest';
import { MemoireSeances } from '../../core/api/memoire.models';
import { ID_PEC } from '../../testing/pec.fixtures';
import { JOURS_SEANCES, URL_MEMOIRE, memoire } from '../../testing/facture-pec.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { MemoireSeancesImprimableComponent } from './memoire-seances-imprimable.component';

describe('MemoireSeancesImprimableComponent (S6b-6, S6b-7 : mémoire de séances imprimable)', () => {
  let fixture: ComponentFixture<MemoireSeancesImprimableComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };

  async function monter(m: MemoireSeances | { status: number; code: string } | null = memoire()) {
    await TestBed.configureTestingModule({ imports: [MemoireSeancesImprimableComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(KINE);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(MemoireSeancesImprimableComponent);
    document.body.appendChild(fixture.nativeElement);
    fixture.componentRef.setInput('id', ID_PEC);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (m && 'status' in m) http.expectOne(URL_MEMOIRE()).flush(m, { status: m.status, statusText: 'KO' });
    else if (m) http.expectOne(URL_MEMOIRE()).flush(m);
    await maj();
  }
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
  afterEach(() => {
    http.verify();
    el?.remove();
  });

  it('critère s6b6 : liste datée (jj/mm/aaaa, numérotée 1..n), nombre, première et dernière séance, fréquence prescrite, patient, PEC, praticien, cabinet', async () => {
    await monter();
    expect(q('memoire-patient')?.textContent).toContain('Amel Fictif');
    expect(q('memoire-pec-code')?.textContent).toContain('13/2026/0001');
    expect(q('memoire-praticien')?.textContent).toContain('Kiné Démo');
    expect(q('memoire-cabinet')?.textContent).toContain('Cabinet fictif');
    expect(q('memoire-date-edition')?.textContent).toContain('24/11/2026');
    expect(q('memoire-nombre')?.textContent).toContain('10');
    expect(q('memoire-premiere')?.textContent).toContain('02/11/2026');
    expect(q('memoire-derniere')?.textContent).toContain('23/11/2026');
    expect(q('memoire-frequence')?.textContent).toContain('3 séances par semaine');
    const lignes = Array.from(el.querySelectorAll('[data-testid="memoire-seance"]'));
    expect(lignes.length).toBe(JOURS_SEANCES.length);
    expect(lignes[0].textContent).toContain('1');
    expect(lignes[0].textContent).toContain('02/11/2026');
    expect(lignes[9].textContent).toContain('10');
    expect(lignes[9].textContent).toContain('23/11/2026');
  });

  it('aucune clé i18n brute à l’écran (traductions françaises réelles)', async () => {
    await monter();
    expect(el.textContent).not.toMatch(/\b(memoire|common|error)\.[A-Za-z]/);
  });

  it('numéros (code de PEC, dates, nombres) dans un <bdi dir="ltr"> pour rester lisibles en arabe', async () => {
    await monter();
    for (const id of ['memoire-pec-code', 'memoire-nombre', 'memoire-premiere', 'memoire-derniere']) {
      expect(q(id)!.querySelector('bdi[dir="ltr"]'), id).toBeTruthy();
    }
    expect(el.querySelector('[data-testid="memoire-seance"] bdi[dir="ltr"]')).toBeTruthy();
  });

  it('fréquence non renseignée : mention « non renseignée », aucune erreur', async () => {
    await monter(memoire({ frequenceParSemaine: null }));
    expect(q('memoire-frequence')?.textContent).toContain('non renseignée');
  });

  it('liste vide : message « aucune séance », pas de ligne, première et dernière séance en tiret', async () => {
    await monter(memoire({ seances: [], nbSeances: 0, premiereSeance: null, derniereSeance: null }));
    expect(q('memoire-vide')?.textContent).toContain('Aucune séance');
    expect(el.querySelector('[data-testid="memoire-seance"]')).toBeNull();
    expect(q('memoire-premiere')?.textContent).toContain('-');
  });

  it('séances hors accord non incluses : information à l’écran seulement (classe no-print), absente si zéro', async () => {
    await monter(memoire({ nbHorsAccordNonInclues: 2 }));
    expect(q('memoire-hors-accord')?.textContent).toContain('2 séances hors accord non incluses');
    expect(q('memoire-hors-accord')!.classList.contains('no-print')).toBe(true);
  });

  it('pas de ligne hors accord quand il y en a zéro', async () => {
    await monter();
    expect(q('memoire-hors-accord')).toBeNull();
  });

  it('impression : « Imprimer » appelle window.print() ; actions masquées à l’impression (no-print) ; retour vers la PEC', async () => {
    await monter();
    const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
    q<HTMLButtonElement>('memoire-imprimer')!.click();
    expect(print).toHaveBeenCalledTimes(1);
    print.mockRestore();
    expect(q('memoire-actions')!.classList.contains('no-print')).toBe(true);
    expect(q('memoire-retour')?.getAttribute('href')).toBe(`/pec/${ID_PEC}`);
    expect(q('memoire-document')).toBeTruthy();
  });

  it('le mémoire n’a pas de valeur de facture : notice sur le document, aucun numéro de document', async () => {
    await monter();
    expect(q('memoire-notice')?.textContent).toContain('ne remplace pas une facture');
    expect(el.querySelector('app-numero-document')).toBeNull();
  });

  it('le titre reçoit le focus à l’ouverture et un résumé est annoncé (aria-live)', async () => {
    await monter();
    expect(document.activeElement).toBe(q('memoire-titre'));
    expect(q('memoire-annonce')?.getAttribute('aria-live')).toBe('polite');
  });

  it('403 : message error.ACCES_REFUSE traduit, pas de document ; « Réessayer » relit', async () => {
    await monter({ status: 403, code: 'ACCES_REFUSE' });
    expect(q('memoire-erreur')?.textContent).toContain('droit');
    expect(q('memoire-document')).toBeNull();
    q<HTMLButtonElement>('memoire-reessayer')!.click();
    http.expectOne(URL_MEMOIRE()).flush(memoire());
    await maj();
    expect(q('memoire-document')).toBeTruthy();
    expect(q('memoire-erreur')).toBeNull();
  });

  it('data-testid uniques sur l’écran (hors lignes de la liste)', async () => {
    await monter();
    const ids = Array.from(el.querySelectorAll('[data-testid]')).map((n) => n.getAttribute('data-testid')!).filter((i) => i !== 'memoire-seance');
    expect(new Set(ids).size).toBe(ids.length);
  });

  it("style : à l'écran la marge de 1rem est conservée (aucun :host { padding: 0 } hors @media print) ; elle ne saute qu'à l'impression", () => {
    const styles = (MemoireSeancesImprimableComponent as unknown as { ɵcmp: { styles: string[] } }).ɵcmp.styles.join('\n');
    const enImpression = /@media print\s*\{[\s\S]*\}\s*$/.exec(styles)![0];
    const ecran = styles.replace(enImpression, '');
    expect(ecran).toMatch(/(?::host|\[_nghost-%COMP%\])[^{]*\{[^}]*padding: 1rem/);
    expect(ecran).not.toMatch(/(?::host|\[_nghost-%COMP%\])[^{]*\{[^}]*padding: 0\s*[;}]/);
    expect(enImpression).toMatch(/(?::host|\[_nghost-%COMP%\])\s*\{\s*padding: 0\s*[;}]/);
  });
});
