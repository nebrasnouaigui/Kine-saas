import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { SerieResume } from '../../core/api/agenda.models';
import { PraticiensService } from '../../core/api/praticiens.service';
import { PRATICIEN_1 } from '../../testing/agenda.fixtures';
import { Moi } from '../../core/api/models';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { ID_PEC, compteurs, pec } from '../../testing/pec.fixtures';
import { RattacherSerieDialogComponent } from './rattacher-serie-dialog.component';

const serie = (id: string, o: Partial<SerieResume> = {}): SerieResume => ({
  id, praticien: PRATICIEN_1, nombre: 4, dureeMinutes: 30, dateDebut: '2026-11-03', pecId: null, nbRendezVous: 4, nbEffectues: 2, nbSansPec: 4, ...o,
});
const URL_SERIES = (r: { url: string }) => r.url === '/api/v1/series';
const URL_RATT = `/api/v1/pec/${ID_PEC}/rattachements`;

describe('RattacherSerieDialogComponent (S4-19 : séances faites avant la PEC)', () => {
  const close = vi.fn();
  const ouvrir = vi.fn();
  let fixture: ComponentFixture<RattacherSerieDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  /** Le rattachement d'une série est du ressort du kiné (PRISE_EN_CHARGE_ECRIRE) : session kiné par défaut. */
  async function monter(series: SerieResume[], moi: Moi = KINE) {
    close.mockClear();
    ouvrir.mockReset();
    await TestBed.configureTestingModule({
      imports: [RattacherSerieDialogComponent],
      providers: [
        ...providersTest(),
        { provide: MAT_DIALOG_DATA, useValue: { pec: pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0 }) } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    })
      // MatDialogModule (importé par le composant) fournit son propre MatDialog : on le remplace au niveau du composant.
      .overrideComponent(RattacherSerieDialogComponent, { add: { providers: [{ provide: MatDialog, useValue: { open: ouvrir } }] } })
      .compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(moi);
    fixture = TestBed.createComponent(RattacherSerieDialogComponent);
    el = fixture.nativeElement;
    await maj();
    const r = http.expectOne(URL_SERIES);
    expect(r.request.params.get('patientId')).toBe(ID_P1);
    r.flush(series);
    http.expectOne('/api/v1/praticiens').flush([PRATICIEN_1]);
    await maj();
  }
  afterEach(() => http.verify());

  it('liste les séries qui ont des rendez-vous SANS PEC, avec séances faites et sans PEC ; la valider est désactivée sans choix', async () => {
    await monter([serie('s1'), serie('s2', { nbSansPec: 0, pecId: ID_PEC }), serie('s3', { nbSansPec: 1, nbEffectues: 0, nombre: 1, nbRendezVous: 1 })]);
    expect(q('rattacher-serie-option-s1')).toBeTruthy();
    expect(q('rattacher-serie-option-s2')).toBeNull();
    expect(q('rattacher-serie-option-s3')).toBeTruthy();
    expect(q('rattacher-serie-option-s1')?.textContent).toContain('faites : 2');
    expect(q('rattacher-serie-option-s1')?.textContent).toContain('sans PEC : 4');
    expect(q<HTMLButtonElement>('rattacher-serie-valider')!.disabled).toBe(true);
  });

  it('accord en attente : rattacher sans dépassement envoie {serieId} seul et ferme avec la PEC à jour', async () => {
    await monter([serie('s1')]);
    q<HTMLInputElement>('rattacher-serie-radio-s1')!.click();
    await maj();
    q('rattacher-serie-valider')!.click();
    const r = http.expectOne(URL_RATT);
    expect(r.request.body).toEqual({ serieId: 's1' });
    const maj1 = pec({ version: 3, compteurs: compteurs({ faites: 2, planifiees: 2, restantes: null, aPlanifier: null }) });
    r.flush(maj1);
    expect(close).toHaveBeenCalledWith(maj1);
    expect(ouvrir).not.toHaveBeenCalled();
  });

  it('409 HORS_ACCORD_CONFIRMATION_REQUISE : dialogue avec nbHorsAccord ; confirmé => même requête avec confirmerHorsAccord', async () => {
    await monter([serie('s1')]);
    ouvrir.mockReturnValue({ afterClosed: () => of(true) });
    q<HTMLInputElement>('rattacher-serie-radio-s1')!.click();
    await maj();
    q('rattacher-serie-valider')!.click();
    http.expectOne(URL_RATT).flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 2 }, { status: 409, statusText: 'KO' });
    await maj();
    expect(ouvrir.mock.calls[0][1].data).toEqual({ nbHorsAccord: 2 });
    const r2 = http.expectOne(URL_RATT);
    expect(r2.request.body).toEqual({ serieId: 's1', confirmerHorsAccord: true });
    const maj2 = pec({ version: 4 });
    r2.flush(maj2);
    expect(close).toHaveBeenCalledWith(maj2);
  });

  it('409 puis annulation du dialogue : aucune seconde requête, rien n’est écrit, la fenêtre reste ouverte', async () => {
    await monter([serie('s1')]);
    ouvrir.mockReturnValue({ afterClosed: () => of(false) });
    q<HTMLInputElement>('rattacher-serie-radio-s1')!.click();
    await maj();
    q('rattacher-serie-valider')!.click();
    http.expectOne(URL_RATT).flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 2 }, { status: 409, statusText: 'KO' });
    await maj();
    http.expectNone(URL_RATT);
    expect(close).not.toHaveBeenCalled();
    expect(q('rattacher-serie-erreur')).toBeNull();
  });

  it('U3a.3 : sans PRISE_EN_CHARGE_ECRIRE, jamais de confirmerHorsAccord envoyé, même si le dialogue renvoyait vrai', async () => {
    await monter([serie('s1')], SECRETAIRE);
    ouvrir.mockReturnValue({ afterClosed: () => of(true) });
    q<HTMLInputElement>('rattacher-serie-radio-s1')!.click();
    await maj();
    q('rattacher-serie-valider')!.click();
    http.expectOne(URL_RATT).flush({ status: 409, code: 'HORS_ACCORD_CONFIRMATION_REQUISE', nbHorsAccord: 2 }, { status: 409, statusText: 'KO' });
    await maj();
    http.expectNone(URL_RATT);
  });

  it('PEC_VERROUILLEE : message traduit dans la fenêtre', async () => {
    await monter([serie('s1')]);
    q<HTMLInputElement>('rattacher-serie-radio-s1')!.click();
    await maj();
    q('rattacher-serie-valider')!.click();
    http.expectOne(URL_RATT).flush({ status: 409, code: 'PEC_VERROUILLEE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('rattacher-serie-erreur')?.textContent).toContain('déposée');
  });

  it('aucune série à rattacher : message explicite, pas de bouton de validation actif', async () => {
    await monter([serie('s2', { nbSansPec: 0, pecId: ID_PEC })]);
    expect(q('rattacher-serie-aucune')).toBeTruthy();
    expect(q<HTMLButtonElement>('rattacher-serie-valider')!.disabled).toBe(true);
  });

  it('plusieurs praticiens : le praticien de chaque série est montré', async () => {
    await monter([serie('s1')]);
    expect(q('rattacher-serie-option-s1')?.textContent).not.toContain('Kiné Démo');
    TestBed.inject(PraticiensService).liste.set([PRATICIEN_1, { id: 'p2', nom: 'Exemple', prenom: 'Sonia' }]);
    await maj();
    expect(q('rattacher-serie-option-s1')?.textContent).toContain('Kiné Démo');
  });
});
