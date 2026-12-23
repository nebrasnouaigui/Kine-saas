import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { vi } from 'vitest';
import { providersTest } from '../../testing/fixtures';
import { CONSENTEMENT, ID_P1, ID_P2, resume } from '../../testing/patients.fixtures';
import { ConsentementDialogComponent, ConsentementDialogData } from './consentement-dialog.component';
import { DoublonDialogComponent, DoublonDialogData } from './doublon-dialog.component';

describe('DoublonDialogComponent', () => {
  const close = vi.fn();
  let el: HTMLElement;
  let fixture: ComponentFixture<DoublonDialogComponent>;
  const q = (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;

  async function monter(data: DoublonDialogData) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [DoublonDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: data }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    fixture = TestBed.createComponent(DoublonDialogComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  }

  it('un message par champ en doublon (PIECE et AFFILIATION)', async () => {
    await monter({
      mode: 'creation',
      probleme: { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['PIECE', 'AFFILIATION'], patientsExistants: [resume({ id: ID_P2 })] },
    });
    expect(q('doublon-champ-PIECE')?.textContent).toContain('doublon.champ.PIECE');
    expect(q('doublon-champ-AFFILIATION')?.textContent).toContain('doublon.champ.AFFILIATION');
    expect(q('doublon-champ-generique')).toBeNull();
  });

  it('un seul champ : un seul message', async () => {
    await monter({ mode: 'creation', probleme: { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['AFFILIATION'], patientsExistants: [] } });
    expect(q('doublon-champ-AFFILIATION')).toBeTruthy();
    expect(q('doublon-champ-PIECE')).toBeNull();
  });

  it('champ inconnu ou absent : message générique', async () => {
    await monter({ mode: 'creation', probleme: { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['AUTRE'] } });
    expect(q('doublon-champ-generique')).toBeTruthy();
  });

  it('issue 1 : ouvrir la fiche existante', async () => {
    await monter({ mode: 'creation', probleme: { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['PIECE'], patientsExistants: [resume({ id: ID_P2 })] } });
    (q(`doublon-ouvrir-${ID_P2}`) as HTMLButtonElement).click();
    expect(close).toHaveBeenCalledWith({ action: 'ouvrir', id: ID_P2 });
  });

  it('issue 2 : confirmer (libellé selon le mode)', async () => {
    await monter({ mode: 'modification', probleme: { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['PIECE'] } });
    expect(q('doublon-confirmer')?.textContent).toContain('doublon.enregistrerQuandMeme');
    (q('doublon-confirmer') as HTMLButtonElement).click();
    expect(close).toHaveBeenCalledWith({ action: 'confirmer' });
  });
});

describe('ConsentementDialogComponent', () => {
  const close = vi.fn();
  let el: HTMLElement;
  let http: HttpTestingController;
  let fixture: ComponentFixture<ConsentementDialogComponent>;
  const q = (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;

  async function monter(data: ConsentementDialogData) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [ConsentementDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: data }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ConsentementDialogComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  }
  afterEach(() => http.verify());

  it('affiche le texte BROUILLON comme tel et sa version', async () => {
    await monter({ patientId: ID_P1, mode: 'donner' });
    expect(q('consentement-brouillon')?.textContent).toContain('consentement.brouillon');
    expect(q('consentement-texte')).toBeTruthy();
  });

  it('refuse sans la case « accord » cochée (aucun appel)', async () => {
    await monter({ patientId: ID_P1, mode: 'donner' });
    (q('consentement-valider') as HTMLButtonElement).click();
    await fixture.whenStable();
    fixture.detectChanges();
    http.expectNone(`/api/v1/patients/${ID_P1}/consentements`);
    expect(q('consentement-accord-erreur')).toBeTruthy();
  });

  it('donne le consentement : POST versionTexte 2026-11-BROUILLON puis ferme avec le résultat', async () => {
    await monter({ patientId: ID_P1, mode: 'donner' });
    ((q('consentement-accord') as HTMLElement).querySelector('input') as HTMLInputElement).click();
    (q('consentement-valider') as HTMLButtonElement).click();
    const r = http.expectOne(`/api/v1/patients/${ID_P1}/consentements`);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ versionTexte: '2026-11-BROUILLON' });
    r.flush(CONSENTEMENT, { status: 201, statusText: 'Created' });
    expect(close).toHaveBeenCalledWith(CONSENTEMENT);
  });

  it('retire le consentement : DELETE /consentements/courant puis ferme avec true', async () => {
    await monter({ patientId: ID_P1, mode: 'retirer' });
    (q('consentement-valider') as HTMLButtonElement).click();
    const r = http.expectOne(`/api/v1/patients/${ID_P1}/consentements/courant`);
    expect(r.request.method).toBe('DELETE');
    r.flush(null, { status: 204, statusText: 'No Content' });
    expect(close).toHaveBeenCalledWith(true);
  });

  it('409 CONSENTEMENT_DEJA_ACTIF : ferme avec DEJA_ACTIF pour recharger la fiche', async () => {
    await monter({ patientId: ID_P1, mode: 'donner' });
    ((q('consentement-accord') as HTMLElement).querySelector('input') as HTMLInputElement).click();
    (q('consentement-valider') as HTMLButtonElement).click();
    http.expectOne(`/api/v1/patients/${ID_P1}/consentements`).flush({ status: 409, code: 'CONSENTEMENT_DEJA_ACTIF' }, { status: 409, statusText: 'Conflict' });
    expect(close).toHaveBeenCalledWith('DEJA_ACTIF');
  });

  it('erreur serveur : message i18n, dialogue reste ouvert', async () => {
    await monter({ patientId: ID_P1, mode: 'retirer' });
    (q('consentement-valider') as HTMLButtonElement).click();
    http.expectOne(`/api/v1/patients/${ID_P1}/consentements/courant`).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('consentement-erreur')?.textContent).toContain('error.RESSOURCE_INTROUVABLE');
    expect(close).not.toHaveBeenCalled();
  });
});
