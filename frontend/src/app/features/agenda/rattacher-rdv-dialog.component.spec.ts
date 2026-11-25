import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { rdv } from '../../testing/agenda.fixtures';
import { Moi } from '../../core/api/models';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { ID_PEC, ID_PEC_2, page, resumePec } from '../../testing/pec.fixtures';
import { RattacherRdvDialogComponent } from './rattacher-rdv-dialog.component';

const URL_PUT = '/api/v1/rendez-vous/r1/pec';

describe('RattacherRdvDialogComponent (S4-19 : un rendez-vous, après coup)', () => {
  const close = vi.fn();
  const ouvrir = vi.fn();
  let fixture: ComponentFixture<RattacherRdvDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  /** La confirmation « hors accord » est faite par le kiné (D-31, U3a.3) : session kiné par défaut. */
  async function monter(liste: unknown[], moi: Moi = KINE) {
    close.mockClear();
    ouvrir.mockReset();
    await TestBed.configureTestingModule({
      imports: [RattacherRdvDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { rdv: rdv('r1', '09:00', 30, { statut: 'EFFECTUE', version: 7 }) } }, { provide: MatDialogRef, useValue: { close } }],
    })
      .overrideComponent(RattacherRdvDialogComponent, { add: { providers: [{ provide: MatDialog, useValue: { open: ouvrir } }] } })
      .compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(moi);
    fixture = TestBed.createComponent(RattacherRdvDialogComponent);
    el = fixture.nativeElement;
    await maj();
    const r = http.expectOne((x) => x.url === '/api/v1/pec');
    expect(r.request.params.get('patientId')).toBe(ID_P1);
    r.flush(page(liste));
    await maj();
  }
  afterEach(() => http.verify());
  const choisir = async (id: string) => {
    q<HTMLInputElement>(`rattacher-rdv-radio-${id}`)!.click();
    await maj();
  };

  it('propose les PEC du patient sauf déposées ou remboursées ; rien n’est choisi d’office', async () => {
    await monter([resumePec(), resumePec({ id: ID_PEC_2, code: '13/2026/0002', statutCycle: 'DEPOSEE' })]);
    expect(q(`rattacher-rdv-option-${ID_PEC}`)?.textContent).toContain('13/2026/0001');
    expect(q(`rattacher-rdv-option-${ID_PEC_2}`)).toBeNull();
    expect(q<HTMLButtonElement>('rattacher-rdv-valider')!.disabled).toBe(true);
  });

  it('valider envoie PUT {pecId, version} et ferme avec le rendez-vous à jour', async () => {
    await monter([resumePec()]);
    await choisir(ID_PEC);
    q('rattacher-rdv-valider')!.click();
    const r = http.expectOne(URL_PUT);
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ pecId: ID_PEC, version: 7 });
    const maj1 = rdv('r1', '09:00', 30, { version: 8 });
    r.flush(maj1);
    expect(close).toHaveBeenCalledWith(maj1);
  });

  it('409 hors accord : dialogue (nbHorsAccord 1) puis même PUT avec confirmerHorsAccord ; refus = aucune requête', async () => {
    await monter([resumePec()]);
    await choisir(ID_PEC);
    ouvrir.mockReturnValueOnce({ afterClosed: () => of(false) });
    q('rattacher-rdv-valider')!.click();
    http.expectOne(URL_PUT).flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 }, { status: 409, statusText: 'KO' });
    await maj();
    http.expectNone(URL_PUT);
    ouvrir.mockReturnValueOnce({ afterClosed: () => of(true) });
    q('rattacher-rdv-valider')!.click();
    http.expectOne(URL_PUT).flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 }, { status: 409, statusText: 'KO' });
    await maj();
    expect(ouvrir.mock.calls[1][1].data).toEqual({ nbHorsAccord: 1 });
    const r = http.expectOne(URL_PUT);
    expect(r.request.body).toEqual({ pecId: ID_PEC, confirmerHorsAccord: true, version: 7 });
    r.flush(rdv('r1', '09:00', 30, { horsAccord: true }));
    expect(close).toHaveBeenCalled();
  });

  it('U3a.3 : une secrétaire ne renvoie jamais confirmerHorsAccord, même si le dialogue renvoyait vrai', async () => {
    await monter([resumePec()], SECRETAIRE);
    await choisir(ID_PEC);
    ouvrir.mockReturnValueOnce({ afterClosed: () => of(true) });
    q('rattacher-rdv-valider')!.click();
    http.expectOne(URL_PUT).flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 1 }, { status: 409, statusText: 'KO' });
    await maj();
    http.expectNone(URL_PUT);
  });

  it('RDV_DEJA_RATTACHE : message traduit ; aucune PEC : message explicite', async () => {
    await monter([resumePec()]);
    await choisir(ID_PEC);
    q('rattacher-rdv-valider')!.click();
    http.expectOne(URL_PUT).flush({ status: 409, code: 'RDV_DEJA_RATTACHE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('rattacher-rdv-erreur')?.textContent).toContain('déjà rattaché');
    TestBed.resetTestingModule();
    await monter([]);
    expect(q('rattacher-rdv-aucune')).toBeTruthy();
  });
});
