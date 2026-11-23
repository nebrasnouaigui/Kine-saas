import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { ID_AVOIR_PEC, ID_FACTURE_PEC, URL_AVOIR_PEC, avoirPec, facturePec } from '../../testing/facture-pec.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { AvoirDialogComponent } from './avoir-dialog.component';

describe('AvoirDialogComponent, facture CNAM (S6b-4 : avoir de la facture PEC, séances libérées)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<AvoirDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const choisirEtConfirmer = async (motif: string) => {
    q<HTMLInputElement>(`avoir-motif-${motif}`)!.click();
    await maj();
    q<HTMLButtonElement>('avoir-confirmer')!.click();
  };

  async function monter() {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [AvoirDialogComponent],
      providers: [
        ...providersTest(),
        { provide: MAT_DIALOG_DATA, useValue: { facture: facturePec(), nature: 'PEC' } },
        { provide: MatDialogRef, useValue: { close } },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(AvoirDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('explique que les SÉANCES sont libérées et qu’une nouvelle facture aura un nouveau numéro ; cite le numéro de la facture', async () => {
    await monter();
    expect(q('avoir-numero')?.textContent).toContain('E-0001/2026');
    expect(q('avoir-aide')?.textContent).toContain('séances sont libérées');
    expect(q('avoir-aide')?.textContent).toContain('nouveau numéro');
    expect(el.textContent).not.toMatch(/\b(avoir|common|validation|error)\.[A-Za-z]/);
  });

  it('même liste fermée de motifs, aucun texte libre ; aucun motif : erreur de champ, aucun appel', async () => {
    await monter();
    expect(q('avoir-motif-ERREUR_MONTANT')).toBeTruthy();
    expect(el.querySelector('textarea, input[type="text"]')).toBeNull();
    q<HTMLButtonElement>('avoir-confirmer')!.click();
    await maj();
    expect(q('avoir-motif-erreur')).toBeTruthy();
    http.expectNone(URL_AVOIR_PEC());
  });

  it('POST /factures-pec/{id}/avoir {motif} (et NON /factures/{id}/avoir) ; l’avoir créé ferme le dialogue', async () => {
    await monter();
    await choisirEtConfirmer('ERREUR_MONTANT');
    const r = http.expectOne(URL_AVOIR_PEC());
    expect(r.request.method).toBe('POST');
    expect(r.request.url).toContain(`/factures-pec/${ID_FACTURE_PEC}/avoir`);
    expect(r.request.body).toEqual({ motif: 'ERREUR_MONTANT' });
    r.flush(avoirPec(), { status: 201, statusText: 'Created' });
    await maj();
    expect(close).toHaveBeenCalledWith(avoirPec());
    expect(avoirPec().id).toBe(ID_AVOIR_PEC);
  });

  it('double clic : un seul POST', async () => {
    await monter();
    await choisirEtConfirmer('AUTRE');
    q<HTMLButtonElement>('avoir-confirmer')!.click();
    http.expectOne(URL_AVOIR_PEC()).flush(avoirPec(), { status: 201, statusText: 'Created' });
  });

  it.each([
    ['PEC_VERROUILLEE', 'déposée ou remboursée'],
    ['FACTURE_DEJA_ANNULEE', 'déjà annulée'],
    ['ACCES_REFUSE', 'droit'],
  ])('409/403 %s : message traduit dans le dialogue (alerte), le dialogue reste ouvert', async (code, texte) => {
    await monter();
    await choisirEtConfirmer('ERREUR_PATIENT');
    http.expectOne(URL_AVOIR_PEC()).flush({ status: code === 'ACCES_REFUSE' ? 403 : 409, code }, { status: code === 'ACCES_REFUSE' ? 403 : 409, statusText: 'KO' });
    await maj();
    expect(q('avoir-erreur')?.getAttribute('role')).toBe('alert');
    expect(q('avoir-erreur')?.textContent).toContain(texte);
    expect(close).not.toHaveBeenCalled();
    expect(q<HTMLButtonElement>('avoir-confirmer')!.disabled).toBe(false);
  });
});
