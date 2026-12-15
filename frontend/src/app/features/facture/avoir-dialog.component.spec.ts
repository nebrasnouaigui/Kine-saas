import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { MOTIFS_AVOIR } from '../../core/api/facture.models';
import { ID_AVOIR, ID_FACTURE, URL_FACTURE, avoir, facture } from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { erreur400 } from '../../testing/patients.fixtures';
import { AvoirDialogComponent } from './avoir-dialog.component';

describe('AvoirDialogComponent (S6b-4 : annuler une facture par un avoir, motif par liste)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<AvoirDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const choisir = async (motif: string) => {
    q<HTMLInputElement>(`avoir-motif-${motif}`)!.click();
    await maj();
  };
  const confirmer = () => q<HTMLButtonElement>('avoir-confirmer')!.click();
  const URL_AVOIR = `${URL_FACTURE(ID_FACTURE)}/avoir`;

  async function monter() {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [AvoirDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { facture: facture() } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(AvoirDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('explique les conséquences : numéro conservé, avoir émis, paiements non annulés ; cite le numéro de la facture', async () => {
    await monter();
    expect(q('avoir-numero')?.textContent).toContain('E-0001/2026');
    expect(q('avoir-aide')?.textContent).toContain('numéro reste utilisé');
    expect(q('avoir-aide')?.textContent).toContain('paiements ne sont pas annulés');
    expect(el.textContent).not.toMatch(/\b(avoir|common|validation|error)\.[A-Za-z]/);
  });

  it('propose TOUS les motifs de la liste fermée du contrat, aucune saisie libre', async () => {
    await monter();
    for (const m of MOTIFS_AVOIR) expect(q(`avoir-motif-${m}`), m).toBeTruthy();
    expect(MOTIFS_AVOIR).toEqual(['ERREUR_MONTANT', 'ERREUR_PATIENT', 'SEANCE_NON_REALISEE', 'REGULARISATION_CNAM', 'AUTRE']);
    expect(el.querySelector('textarea, input[type="text"]')).toBeNull();
    expect(q('avoir-motif-ERREUR_MONTANT')!.closest('label')?.textContent).toContain('Erreur de montant');
  });

  it('aucun motif choisi : erreur de champ, aucun appel', async () => {
    await monter();
    confirmer();
    await maj();
    expect(q('avoir-motif-erreur')?.textContent).toContain("Choisissez un motif d'annulation");
    http.expectNone(URL_AVOIR);
  });

  it('motif choisi : POST /factures/{id}/avoir {motif} puis fermeture avec l\'avoir', async () => {
    await monter();
    await choisir('SEANCE_NON_REALISEE');
    confirmer();
    const r = http.expectOne(URL_AVOIR);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ motif: 'SEANCE_NON_REALISEE' });
    r.flush(avoir(), { status: 201, statusText: 'Created' });
    expect(close).toHaveBeenCalledWith(expect.objectContaining({ id: ID_AVOIR, type: 'AVOIR' }));
  });

  it('double clic : une seule requête', async () => {
    await monter();
    await choisir('AUTRE');
    confirmer();
    confirmer();
    http.expectOne(URL_AVOIR).flush(avoir());
  });

  it('409 FACTURE_DEJA_ANNULEE : message clair, dialogue ouvert', async () => {
    await monter();
    await choisir('ERREUR_MONTANT');
    confirmer();
    http.expectOne(URL_AVOIR).flush({ status: 409, code: 'FACTURE_DEJA_ANNULEE' }, { status: 409, statusText: 'Conflict' });
    await maj();
    expect(q('avoir-erreur')?.textContent).toContain('déjà annulée');
    expect(close).not.toHaveBeenCalled();
  });

  it('403 : « pas le droit » ; 400 sur motif : message sur le champ', async () => {
    await monter();
    await choisir('ERREUR_MONTANT');
    confirmer();
    http.expectOne(URL_AVOIR).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('avoir-erreur')?.textContent).toContain('pas le droit');
    confirmer();
    http.expectOne(URL_AVOIR).flush(erreur400(['motif', 'INVALID']), { status: 400, statusText: 'Bad' });
    await maj();
    expect(q('avoir-motif-erreur')?.textContent).toContain('Valeur invalide');
  });

  it('abandonner : fermeture sans valeur, aucun appel', async () => {
    await monter();
    q<HTMLButtonElement>('avoir-annuler')!.click();
    expect(close).toHaveBeenCalledWith();
    http.expectNone(URL_AVOIR);
  });

  /** S-UI-3b, U3b.7 : même exigence pour l'avoir d'une facture de séance (hors CNAM). */
  describe('S-UI-3b : confirmation du geste irréversible (U3b.7)', () => {
    it('libellé d’action « Annuler la facture par un avoir », jamais « OK »', async () => {
      await monter();
      expect(q('avoir-confirmer')?.textContent?.trim()).toBe('Annuler la facture par un avoir');
    });

    it('ce qui change, ce qui ne se défait plus, qui peut agir ensuite ; la séance est libérée (pas « annulée »)', async () => {
      await monter();
      const t = q('avoir-aide')?.textContent ?? '';
      expect(t).toContain('Un avoir annule la facture');
      expect(t).toContain('ne se défait pas');
      expect(t).toContain('Seul le kiné');
      expect(t).toContain('libérée');
      expect(t).not.toMatch(/séances? (est |sont )?annulées?/i);
    });
  });
});
