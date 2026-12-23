import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { ID_ENC, URL_ENCAISSEMENTS, encaissementPec } from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { erreur400 } from '../../testing/patients.fixtures';
import { CorrigerDialogComponent } from './corriger-dialog.component';

describe('CorrigerDialogComponent (S6a-12, D-36 : re-figer l\'instantané, ENCAISSEMENT_ANNULER)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<CorrigerDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const URL = `${URL_ENCAISSEMENTS}/${ID_ENC}/corriger`;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = async (v: string) => {
    const i = q<HTMLInputElement>('correction-tarif')!;
    i.value = v;
    i.dispatchEvent(new Event('input'));
    await maj();
  };

  async function monter() {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [CorrigerDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { encaissement: encaissementPec({ version: 5 }) } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(CorrigerDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('sans tarif saisi : le corps ne porte que la version (tarif inchangé) ; fermeture avec l\'encaissement corrigé', async () => {
    await monter();
    expect(el.textContent).not.toMatch(/\b(correction|common|error)\.[A-Za-z]/);
    q<HTMLButtonElement>('correction-confirmer')!.click();
    const r = http.expectOne(URL);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ version: 5 });
    r.flush(encaissementPec({ version: 6 }));
    await maj();
    expect(close).toHaveBeenCalledWith(expect.objectContaining({ version: 6 }));
  });

  it('un tarif saisi (30 DT) part en 30000 millimes entiers', async () => {
    await monter();
    await saisir('30');
    q<HTMLButtonElement>('correction-confirmer')!.click();
    const r = http.expectOne(URL);
    expect(r.request.body).toEqual({ version: 5, tarifTotalMillimes: 30000 });
    r.flush(encaissementPec());
  });

  it('refuse un tarif invalide, nul ou au-delà du plafond sans appeler le serveur', async () => {
    await monter();
    for (const v of ['abc', '0', '100000,001']) {
      await saisir(v);
      q<HTMLButtonElement>('correction-confirmer')!.click();
      await maj();
      expect(q('correction-tarif-erreur'), v).toBeTruthy();
    }
    http.expectNone(URL);
  });

  it('400 OUT_OF_RANGE du serveur : reporté sur le champ tarif', async () => {
    await monter();
    await saisir('30');
    q<HTMLButtonElement>('correction-confirmer')!.click();
    http.expectOne(URL).flush(erreur400(['tarifTotalMillimes', 'OUT_OF_RANGE']), { status: 400, statusText: 'Bad Request' });
    await maj();
    expect(q('correction-tarif-erreur')?.textContent).toContain('hors limites');
  });

  it('409 ENCAISSEMENT_NON_CORRIGEABLE ou VERSION_CONFLICT (écran périmé) : fermeture avec signal de rechargement et clé d erreur', async () => {
    for (const code of ['ENCAISSEMENT_NON_CORRIGEABLE', 'VERSION_CONFLICT']) {
      TestBed.resetTestingModule();
      await monter();
      q<HTMLButtonElement>('correction-confirmer')!.click();
      http.expectOne(URL).flush({ status: 409, code, raison: 'PAIEMENT_ACTIF' }, { status: 409, statusText: 'Conflict' });
      expect(close).toHaveBeenCalledWith({ recharger: true, erreur: expect.objectContaining({ code, raison: 'PAIEMENT_ACTIF' }) });
    }
  });

  it('abandonner : fermeture sans valeur, double clic : une seule requête', async () => {
    await monter();
    q<HTMLButtonElement>('correction-abandonner')!.click();
    expect(close).toHaveBeenCalledWith();
    q<HTMLButtonElement>('correction-confirmer')!.click();
    q<HTMLButtonElement>('correction-confirmer')!.click();
    http.expectOne(URL).flush(encaissementPec());
  });
});
