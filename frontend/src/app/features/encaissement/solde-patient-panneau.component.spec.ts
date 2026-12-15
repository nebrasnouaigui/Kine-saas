import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach } from 'vitest';
import { SoldePatient } from '../../core/api/encaissement.models';
import { ID_PATIENT_ENC } from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { SoldePatientPanneauComponent } from './solde-patient-panneau.component';

const URL_SOLDE = `/api/v1/patients/${ID_PATIENT_ENC}/solde`;
const solde = (o: Partial<SoldePatient> = {}): SoldePatient => ({
  totalNonPayeMillimes: 5000, encaissementsImpayes: 1, seancesAEncaisser: 2, encaissementsARegulariser: 0, ...o,
});

describe('SoldePatientPanneauComponent (S6a-3, S6a-9 : montant non payé dans la fiche patient)', () => {
  let fixture: ComponentFixture<SoldePatientPanneauComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(s: SoldePatient | null = solde()) {
    await TestBed.configureTestingModule({ imports: [SoldePatientPanneauComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(SoldePatientPanneauComponent);
    fixture.componentRef.setInput('patientId', ID_PATIENT_ENC);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (s) {
      http.expectOne(URL_SOLDE).flush(s);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('affiche le montant non payé (5,000 DT), le nombre d\'impayés et les séances à encaisser ; libellés réels', async () => {
    await monter();
    expect(q('solde-total')?.textContent).toContain('5,000 DT');
    expect(q('solde-impayes')?.textContent).toContain('1');
    expect(q('solde-a-encaisser')?.textContent).toContain('2');
    expect(el.textContent).not.toMatch(/\b(solde|devise|error|common)\.[A-Za-z]/);
  });

  it('le montant est en dir=ltr (classe montant)', async () => {
    await monter();
    expect(q('solde-total')?.className).toContain('montant');
  });

  it('patient sans rien à payer : 0,000 DT et « Rien à payer »', async () => {
    await monter(solde({ totalNonPayeMillimes: 0, encaissementsImpayes: 0, seancesAEncaisser: 0 }));
    expect(q('solde-total')?.textContent).toContain('0,000 DT');
    expect(q('solde-aucun')).toBeTruthy();
    expect(q('solde-voir-impayes')).toBeNull();
  });

  it('impayés : lien vers /impayes filtré sur ce patient', async () => {
    await monter();
    const lien = q<HTMLAnchorElement>('solde-voir-impayes')!;
    expect(lien.getAttribute('href')).toBe(`/impayes?patientId=${ID_PATIENT_ENC}`);
  });

  it('signal « part CNAM à régulariser » seulement si au moins un encaissement est concerné', async () => {
    await monter(solde({ encaissementsARegulariser: 0 }));
    expect(q('solde-a-regulariser')).toBeNull();
    TestBed.resetTestingModule();
    await monter(solde({ encaissementsARegulariser: 1 }));
    expect(q('solde-a-regulariser')?.textContent).toContain('1');
  });

  it('erreur : message traduit sans casser la fiche, Réessayer relit', async () => {
    await monter(null);
    http.expectOne(URL_SOLDE).flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'Server Error' });
    await maj();
    expect(q('solde-erreur')?.textContent).toContain('erreur est survenue');
    q<HTMLButtonElement>('solde-reessayer')!.click();
    http.expectOne(URL_SOLDE).flush(solde());
    await maj();
    expect(q('solde-erreur')).toBeNull();
  });

  it('404 (patient d\'un autre cabinet ou archivé) : message « introuvable », jamais de montant', async () => {
    await monter(null);
    http.expectOne(URL_SOLDE).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
    await maj();
    expect(q('solde-erreur')?.textContent).toContain('introuvable');
    expect(q('solde-total')).toBeNull();
  });
});
