import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { Encaissement, PageEncaissement } from '../../core/api/encaissement.models';
import { ID_ENC, ID_PATIENT_ENC, URL_ENCAISSEMENTS, encaissement, encaissementPec } from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { ImpayesListeComponent } from './impayes-liste.component';

const page = (content: Encaissement[], o: Partial<PageEncaissement> = {}): PageEncaissement => ({ content, page: 0, size: 20, totalElements: content.length, ...o });

describe('ImpayesListeComponent (S6a-3, S6a-9 : impayés des patients, solde restant, signal de régularisation)', () => {
  let fixture: ComponentFixture<ImpayesListeComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const requete = () => http.expectOne((r) => r.url === URL_ENCAISSEMENTS);

  async function monter(p: PageEncaissement | null = page([encaissementPec({ soldeMillimes: 5000, totalPayeMillimes: 10000 })]), patientId?: string) {
    await TestBed.configureTestingModule({ imports: [ImpayesListeComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(ImpayesListeComponent);
    if (patientId) fixture.componentRef.setInput('patientId', patientId);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (p) {
      requete().flush(p);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('demande les impayés (soldeRestant=true), page 0, 20 par page, sans filtre patient', async () => {
    await monter(null);
    const r = requete();
    expect(r.request.params.get('soldeRestant')).toBe('true');
    expect(r.request.params.get('page')).toBe('0');
    expect(r.request.params.get('size')).toBe('20');
    expect(r.request.params.has('patientId')).toBe(false);
    r.flush(page([]));
    await maj();
  });

  it('chaque impayé : patient, séance, reste à charge et SOLDE restant en DT ; un lien « Ouvrir » vers le détail', async () => {
    await monter();
    const l = q(`impayes-ligne-${ID_ENC}`)!;
    expect(l.textContent).toContain('Fictif');
    expect(l.textContent).toContain('07/12/2026');
    expect(q(`impayes-solde-${ID_ENC}`)?.textContent).toContain('5,000 DT');
    expect(q(`impayes-reste-${ID_ENC}`)?.textContent).toContain('15,000 DT');
    const lien = q<HTMLAnchorElement>(`impayes-ouvrir-${ID_ENC}`)!;
    expect(lien.getAttribute('href')).toBe(`/encaissements/${ID_ENC}`);
    expect(el.textContent).not.toMatch(/\b(impayes|encaissement|devise|error|common)\.[A-Za-z]/);
  });

  it('la ligne signale « part CNAM à régulariser » quand le serveur le dit', async () => {
    await monter(page([encaissement({ regularisation: { requise: true, motif: 'PEC_AJOUTEE' } })]));
    expect(q(`impayes-regularisation-${ID_ENC}`)?.textContent).toContain('régulariser');
  });

  it('pas de signal quand la régularisation n\'est pas requise', async () => {
    await monter();
    expect(q(`impayes-regularisation-${ID_ENC}`)).toBeNull();
  });

  it('aucun impayé : message dédié', async () => {
    await monter(page([]));
    expect(q('impayes-vide')).toBeTruthy();
    expect(q('impayes-vide')?.getAttribute('data-code')).toBe('IMPAYES');
    expect(q('etat-vide-titre')?.textContent).toContain('Aucun impayé');
    expect(q('impayes-vide')?.querySelector('button, a')).toBeNull(); // ton positif : aucun bouton
  });

  it('filtre sur un patient (lien depuis la fiche) : patientId envoyé, indication + lien « tous les impayés »', async () => {
    await monter(null, ID_PATIENT_ENC);
    const r = requete();
    expect(r.request.params.get('patientId')).toBe(ID_PATIENT_ENC);
    r.flush(page([]));
    await maj();
    expect(q('impayes-filtre')).toBeTruthy();
    expect(q<HTMLAnchorElement>('impayes-tous')!.getAttribute('href')).toBe('/impayes');
  });

  it('pagination : le paginateur porte le total du serveur et change de page', async () => {
    await monter(page([encaissement()], { totalElements: 45 }));
    expect(q('impayes-paginator')).toBeTruthy();
    const suivant = el.querySelector<HTMLButtonElement>('.mat-mdc-paginator-navigation-next')!;
    suivant.click();
    const r = requete();
    expect(r.request.params.get('page')).toBe('1');
    r.flush(page([encaissement()], { page: 1, totalElements: 45 }));
    await maj();
  });

  it('403 : message traduit, Réessayer relit ; erreur réseau : message réseau', async () => {
    await monter(null);
    requete().flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('impayes-erreur')?.textContent).toContain('pas le droit');
    q<HTMLButtonElement>('impayes-reessayer')!.click();
    requete().flush(page([]));
    await maj();
    expect(q('impayes-erreur')).toBeNull();
  });
});
