import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { RendezVous } from '../../core/api/agenda.models';
import { PraticiensService } from '../../core/api/praticiens.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ID_PRATICIEN_1, ID_PRATICIEN_2, PARAMETRES, PRATICIEN_1, PRATICIEN_2, rdv } from '../../testing/agenda.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { DeplacerDialogComponent } from './deplacer-dialog.component';
import { DureeDialogComponent } from './duree-dialog.component';

const URL = '/api/v1/rendez-vous/r1';

describe('DureeDialogComponent (S3-13 : durée d\'une seule séance)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<DureeDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = async (valeur: string) => {
    const i = q<HTMLInputElement>('duree-valeur')!;
    i.value = valeur;
    i.dispatchEvent(new Event('input'));
    await maj();
  };

  async function monter(r: RendezVous = rdv('r1', '09:00', 30, { version: 7 }), traductions = false) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [DureeDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { rdv: r } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    if (traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(DureeDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('préremplie avec la durée actuelle ; valider envoie PATCH {dureeMinutes, version} SANS debut', async () => {
    await monter();
    expect(q<HTMLInputElement>('duree-valeur')!.value).toBe('30');
    await saisir('60');
    q('duree-valider')!.click();
    const r = http.expectOne(URL);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ dureeMinutes: 60, version: 7 });
    const maj1 = { ...rdv('r1', '09:00', 60), version: 8 };
    r.flush(maj1);
    expect(close).toHaveBeenCalledWith(maj1);
  });

  it('durées rapides : un geste remplit le champ', async () => {
    await monter();
    q('duree-rapide-45')!.click();
    await maj();
    expect(q<HTMLInputElement>('duree-valeur')!.value).toBe('45');
  });

  it('S3-16 : 0, 4, 481 et non entier refusés avant tout appel ; 5 et 480 acceptés', async () => {
    await monter();
    for (const d of ['0', '4', '481', '45.5']) {
      await saisir(d);
      q('duree-valider')!.click();
      await maj();
      expect(q('duree-valeur-erreur'), d).toBeTruthy();
      http.expectNone(URL);
    }
    await saisir('5');
    q('duree-valider')!.click();
    http.expectOne(URL).flush(rdv('r1', '09:00', 5));
  });

  it('409 CRENEAU_OCCUPE (allongement qui chevauche) : message error.CRENEAU_OCCUPE, dialogue ouvert', async () => {
    await monter(undefined, true);
    await saisir('60');
    q('duree-valider')!.click();
    http.expectOne(URL).flush({ status: 409, code: 'CRENEAU_OCCUPE', conflits: [] }, { status: 409, statusText: 'Conflict' });
    await maj();
    expect(q('duree-erreur')?.textContent).toContain('Ce créneau est déjà occupé');
    expect(close).not.toHaveBeenCalled();
    expect(q<HTMLButtonElement>('duree-valider')!.disabled).toBe(false);
  });

  it('400 OUT_OF_RANGE du serveur : message sur le champ', async () => {
    await monter();
    await saisir('60');
    q('duree-valider')!.click();
    http.expectOne(URL).flush({ status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'dureeMinutes', code: 'OUT_OF_RANGE', params: {} }] }, { status: 400, statusText: 'Bad' });
    await maj();
    expect(q('duree-valeur-erreur')?.textContent).toContain('validation.OUT_OF_RANGE');
  });

  it('textes traduits, sans clé brute', async () => {
    await monter(undefined, true);
    expect(el.textContent).not.toMatch(/\b(duree|agenda|common|validation)\.[A-Za-z]/);
    expect(q('duree-aide')?.textContent).toContain('la série et les autres séances ne sont pas modifiées');
  });
});

describe('DeplacerDialogComponent (S3-4 : déplacer UN rendez-vous)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<DeplacerDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = async (id: string, valeur: string) => {
    const i = q<HTMLInputElement>(id)!;
    i.value = valeur;
    i.dispatchEvent(new Event('input'));
    await maj();
  };

  async function monter(praticiens = [PRATICIEN_1], traductions = false) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [DeplacerDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { rdv: rdv('r1', '09:00', 30, { version: 3 }) } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    const pr = TestBed.inject(PraticiensService);
    pr.liste.set(praticiens);
    pr.charge.set(true);
    if (traductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(DeplacerDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('préremplie avec la date, l\'heure (fuseau du cabinet) et la durée actuelles ; aucun changement : fermeture sans requête', async () => {
    await monter();
    expect(q<HTMLInputElement>('deplacer-date')!.value).toBe('2026-12-07');
    expect(q<HTMLInputElement>('deplacer-heure')!.value).toBe('09:00');
    expect(q<HTMLInputElement>('deplacer-duree')!.value).toBe('30');
    q('deplacer-valider')!.click();
    http.expectNone(URL);
    expect(close).toHaveBeenCalledWith();
  });

  it('nouvelle date et heure : PATCH {debut (UTC), version} sans durée ni praticien', async () => {
    await monter();
    await saisir('deplacer-date', '2026-12-09');
    await saisir('deplacer-heure', '09:30');
    q('deplacer-valider')!.click();
    const r = http.expectOne(URL);
    expect(r.request.method).toBe('PATCH');
    expect(r.request.body).toEqual({ debut: '2026-12-09T08:30:00.000Z', version: 3 });
    const maj1 = { ...rdv('r1', '09:30', 30), version: 4 };
    r.flush(maj1);
    expect(close).toHaveBeenCalledWith(maj1);
  });

  it('durée changée en même temps : dureeMinutes ajoutée au PATCH', async () => {
    await monter();
    await saisir('deplacer-heure', '10:00');
    await saisir('deplacer-duree', '45');
    q('deplacer-valider')!.click();
    expect(http.expectOne(URL).request.body).toEqual({ debut: '2026-12-07T09:00:00.000Z', dureeMinutes: 45, version: 3 });
  });

  it('409 CRENEAU_OCCUPE : message et créneaux en conflit (heure du cabinet), dialogue ouvert', async () => {
    await monter(undefined, true);
    await saisir('deplacer-heure', '09:15');
    q('deplacer-valider')!.click();
    http.expectOne(URL).flush(
      { status: 409, code: 'CRENEAU_OCCUPE', conflits: [{ debut: '2026-12-07T08:00:00Z', fin: '2026-12-07T08:45:00Z', conflit: true }] },
      { status: 409, statusText: 'Conflict' },
    );
    await maj();
    expect(q('deplacer-erreur')?.textContent).toContain('Ce créneau est déjà occupé');
    expect(q('deplacer-conflit')?.textContent).toContain('09:00 - 09:45');
    expect(close).not.toHaveBeenCalled();
  });

  it('un seul praticien : aucun sélecteur', async () => {
    await monter();
    expect(q('deplacer-praticien')).toBeNull();
  });

  it('plusieurs praticiens : sélecteur ; réaffecter envoie praticienId ; PRATICIEN_INVALIDE reporté sur le champ', async () => {
    await monter([PRATICIEN_1, PRATICIEN_2]);
    const select = q<HTMLSelectElement>('deplacer-praticien')!;
    expect(select.value).toBe(ID_PRATICIEN_1);
    select.value = ID_PRATICIEN_2;
    select.dispatchEvent(new Event('change'));
    await maj();
    q('deplacer-valider')!.click();
    const r = http.expectOne(URL);
    expect(r.request.body).toEqual({ praticienId: ID_PRATICIEN_2, version: 3 });
    r.flush({ status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'praticienId', code: 'PRATICIEN_INVALIDE', params: {} }] }, { status: 400, statusText: 'Bad' });
    await maj();
    expect(q('deplacer-praticienId-erreur')?.textContent).toContain('validation.PRATICIEN_INVALIDE');
  });

  it('textes traduits, sans clé brute', async () => {
    await monter([PRATICIEN_1, PRATICIEN_2], true);
    expect(el.textContent).not.toMatch(/\b(deplacer|agenda|praticien|common|validation)\.[A-Za-z]/);
    expect(q('deplacer-titre')?.textContent).toContain('Déplacer le rendez-vous');
  });
});
