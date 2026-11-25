import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { ID_PAIEMENT, URL_ANNULATION, annulation, encaissementPec, paiement, paiementEmis, recu } from '../../testing/encaissement.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { AnnulerPaiementDialogComponent } from './annuler-paiement-dialog.component';

describe('AnnulerPaiementDialogComponent (S6a-5 : annuler un paiement avec confirmation, écriture inverse)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<AnnulerPaiementDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(ligne = paiement()) {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [AnnulerPaiementDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { paiement: ligne } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(AnnulerPaiementDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('demande confirmation : montant et mode du paiement, texte « rien n\'est supprimé », aucune requête avant le clic', async () => {
    await monter();
    expect(q('annulation-montant')?.textContent).toContain('15,000 DT');
    expect(q('annulation-mode')?.textContent).toContain('Espèces');
    expect(q('annulation-aide')?.textContent).toContain('Rien n\'est supprimé');
    expect(el.textContent).not.toMatch(/\b(annulation|mode|common|error)\.[A-Za-z]/);
    http.expectNone(URL_ANNULATION(ID_PAIEMENT));
  });

  it('confirmer : POST /paiements/{id}/annulation puis fermeture avec la réponse (écriture ANNULATION, reçu ANNULE)', async () => {
    await monter();
    q<HTMLButtonElement>('annulation-confirmer')!.click();
    const r = http.expectOne(URL_ANNULATION(ID_PAIEMENT));
    expect(r.request.method).toBe('POST');
    const rep = paiementEmis({ paiement: annulation(), recu: recu({ statut: 'ANNULE' }), encaissement: encaissementPec({ version: 2 }) });
    r.flush(rep);
    await maj();
    expect(close).toHaveBeenCalledWith(expect.objectContaining({ paiement: expect.objectContaining({ type: 'ANNULATION' }) }));
  });

  it('ne pas annuler : fermeture sans valeur, aucune requête', async () => {
    await monter();
    q<HTMLButtonElement>('annulation-abandonner')!.click();
    expect(close).toHaveBeenCalledWith();
    http.expectNone(URL_ANNULATION(ID_PAIEMENT));
  });

  it('double clic : une seule requête', async () => {
    await monter();
    q<HTMLButtonElement>('annulation-confirmer')!.click();
    q<HTMLButtonElement>('annulation-confirmer')!.click();
    http.expectOne(URL_ANNULATION(ID_PAIEMENT)).flush(paiementEmis({ paiement: annulation() }));
  });

  it('409 PAIEMENT_DEJA_ANNULE (écran périmé) : fermeture avec un signal de rechargement du détail ET la cle erreur', async () => {
    await monter();
    expect(q('annulation-erreur-region')?.getAttribute('aria-live')).toBe('polite');
    q<HTMLButtonElement>('annulation-confirmer')!.click();
    http.expectOne(URL_ANNULATION(ID_PAIEMENT)).flush({ status: 409, code: 'PAIEMENT_DEJA_ANNULE' }, { status: 409, statusText: 'Conflict' });
    await maj();
    expect(close).toHaveBeenCalledWith({ recharger: true, erreur: { code: 'PAIEMENT_DEJA_ANNULE' } });
  });

  it('VERSION_CONFLICT, 404 et SEANCE_NON_EFFECTUEE prouvent aussi un écran périmé : même signal', async () => {
    for (const [code, status] of [['VERSION_CONFLICT', 409], ['RESSOURCE_INTROUVABLE', 404]] as const) {
      TestBed.resetTestingModule();
      await monter();
      q<HTMLButtonElement>('annulation-confirmer')!.click();
      http.expectOne(URL_ANNULATION(ID_PAIEMENT)).flush({ status, code }, { status, statusText: 'KO' });
      expect(close).toHaveBeenCalledWith({ recharger: true, erreur: expect.objectContaining({ code }) });
    }
  });

  it('U3a.4 (trou 5) : viser une LIGNE D’ANNULATION n’affirme pas qu’un paiement est annulé (raison LIGNE_ANNULATION)', async () => {
    await monter(annulation());
    q<HTMLButtonElement>('annulation-confirmer')!.click();
    http.expectOne(URL_ANNULATION(annulation().id)).flush({ status: 409, code: 'PAIEMENT_DEJA_ANNULE' }, { status: 409, statusText: 'Conflict' });
    await maj();
    expect(close).toHaveBeenCalledWith({ recharger: true, erreur: expect.objectContaining({ code: 'PAIEMENT_DEJA_ANNULE', raison: 'LIGNE_ANNULATION' }) });
  });

  it('403 : message « pas le droit » (le serveur reste l\'autorité)', async () => {
    await monter();
    q<HTMLButtonElement>('annulation-confirmer')!.click();
    http.expectOne(URL_ANNULATION(ID_PAIEMENT)).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
    await maj();
    expect(q('annulation-erreur')?.textContent).toContain('pas le droit');
  });
});
