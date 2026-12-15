import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { CENTRES, URL_CENTRES } from '../../testing/pec.fixtures';
import { ID_DECLARATION, URL_DECLARATION, URL_DECLARATIONS, declaration } from '../../testing/declaration.fixtures';
import { chargerTraductionsFr, connecterEn, KINE, providersTest } from '../../testing/fixtures';
import { BureauDeclarationDialogComponent, BureauDeclarationDialogData } from './bureau-declaration-dialog.component';

describe('BureauDeclarationDialogComponent (L1.1 création, L1.4 changement de bureau d’un brouillon vide)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<BureauDeclarationDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const saisir = async (texte: string) => {
    const i = q<HTMLInputElement>('bureau-cnam-input')!;
    i.value = texte;
    i.dispatchEvent(new Event('input'));
    await maj();
  };
  const confirmer = () => q<HTMLButtonElement>('bureau-dialog-confirmer')!.click();

  async function monter(data: BureauDeclarationDialogData = { mode: 'creer' }) {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [BureauDeclarationDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: data }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(KINE);
    fixture = TestBed.createComponent(BureauDeclarationDialogComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    await maj();
  }
  afterEach(() => http.verify());

  it('création : titre, aide « un seul bureau », bouton « Créer la déclaration », aucun texte brut de clé', async () => {
    await monter();
    expect(q('bureau-dialog-titre')?.textContent).toContain('Nouvelle déclaration');
    expect(q('bureau-dialog-aide')?.textContent).toContain('un seul bureau');
    expect(q('bureau-dialog-confirmer')?.textContent).toContain('Créer la déclaration');
    expect(el.textContent).not.toMatch(/\b(declaration|common|error|validation)\.[A-Za-z]/);
  });

  it('sans bureau : un message par champ à côté du champ, AUCUN appel', async () => {
    await monter();
    confirmer();
    await maj();
    expect(q('bureau-dialog-erreur')?.textContent).toContain('Champ obligatoire');
    http.expectNone(URL_DECLARATIONS);
    expect(close).not.toHaveBeenCalled();
  });

  it('bureau saisi : POST /declarations {bureauCnam} puis la boîte se ferme avec la déclaration créée', async () => {
    await monter();
    await saisir('99');
    confirmer();
    const r = http.expectOne(URL_DECLARATIONS);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ bureauCnam: '99' });
    r.flush(declaration({ bureauCnam: '99', avertissements: ['BUREAU_CNAM_INCONNU'] }), { status: 201, statusText: 'Created' });
    await maj();
    expect(close).toHaveBeenCalledWith(expect.objectContaining({ id: ID_DECLARATION, bureauCnam: '99' }));
  });

  it('bureau hors liste : avertissement NON bloquant (la création reste possible)', async () => {
    await monter();
    await saisir('99');
    expect(q('bureau-cnam-avertissement')).toBeTruthy();
    expect(q<HTMLButtonElement>('bureau-dialog-confirmer')!.disabled).toBe(false);
  });

  it('400 du serveur sur `bureauCnam` : message par champ, la boîte reste ouverte', async () => {
    await monter();
    await saisir('13');
    confirmer();
    http.expectOne(URL_DECLARATIONS).flush({ status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'bureauCnam', code: 'REQUIRED' }] }, { status: 400, statusText: 'KO' });
    await maj();
    expect(q('bureau-dialog-erreur')?.textContent).toContain('Champ obligatoire');
    expect(close).not.toHaveBeenCalled();
  });

  it('changement : pré-rempli avec le bureau actuel, PUT /declarations/{id}/bureau, ferme avec la déclaration', async () => {
    await monter({ mode: 'changer', declaration: declaration({ bureauCnam: '13' }) });
    expect(q('bureau-dialog-titre')?.textContent).toContain('Changer le bureau');
    expect(q<HTMLInputElement>('bureau-cnam-input')!.value).toContain('13');
    await saisir('25');
    confirmer();
    const r = http.expectOne(`${URL_DECLARATION()}/bureau`);
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ bureauCnam: '25' });
    r.flush(declaration({ bureauCnam: '25' }));
    await maj();
    expect(close).toHaveBeenCalledWith(expect.objectContaining({ bureauCnam: '25' }));
  });

  it('409 DECLARATION_NON_VIDE : message de déblocage (data-code), la boîte reste ouverte et le bouton se réactive', async () => {
    await monter({ mode: 'changer', declaration: declaration({ bureauCnam: '13' }) });
    await saisir('25');
    confirmer();
    http.expectOne(`${URL_DECLARATION()}/bureau`).flush({ status: 409, code: 'DECLARATION_NON_VIDE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('bureau-dialog-erreur-metier')?.getAttribute('data-code')).toBe('DECLARATION_NON_VIDE');
    expect(q('bureau-dialog-erreur-metier')?.textContent).toContain('Retirer toutes les factures');
    expect(q<HTMLButtonElement>('bureau-dialog-confirmer')!.disabled).toBe(false);
    expect(close).not.toHaveBeenCalled();
  });

  it('un double clic n’envoie qu’UNE requête', async () => {
    await monter();
    await saisir('13');
    confirmer();
    confirmer();
    const r = http.expectOne(URL_DECLARATIONS);
    r.flush(declaration({ bureauCnam: '13' }), { status: 201, statusText: 'Created' });
    await maj();
  });

  it('« Annuler » ferme sans valeur et sans appel', async () => {
    await monter();
    q<HTMLButtonElement>('bureau-dialog-abandonner')!.click();
    expect(close).toHaveBeenCalledWith();
    http.expectNone(URL_DECLARATIONS);
  });
});
