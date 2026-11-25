import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { Encaissement } from '../../core/api/encaissement.models';
import { Moi } from '../../core/api/models';
import {
  ID_ENC, ID_FACTURE, ID_PAIEMENT, ID_RECU, URL_ENCAISSEMENTS, URL_PAIEMENTS, annulation, encaissement, encaissementPaye, encaissementPec, facture, paiement, paiementEmis, recu,
} from '../../testing/encaissement.fixtures';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { EncaissementDetailComponent } from './encaissement-detail.component';

const URL_ENC = `${URL_ENCAISSEMENTS}/${ID_ENC}`;
const ACTIVE = { id: ID_FACTURE, numeroAffiche: 'E-0001/2026', statut: 'EMISE', type: 'FACTURE', essai: true } as const;

describe('EncaissementDetailComponent (T4 à T8 : paiements, annulation, signal de régularisation, correction)', () => {
  let fixture: ComponentFixture<EncaissementDetailComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;
  const dialogOpen = vi.fn();
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(e: Encaissement | null = encaissementPaye(), moi: Moi = KINE) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [EncaissementDetailComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen, closeAll: vi.fn() } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    chargerTraductionsFr();
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(EncaissementDetailComponent);
    fixture.componentRef.setInput('id', ID_ENC);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (e) {
      http.expectOne(URL_ENC).flush(e);
      await maj();
    }
  }
  afterEach(() => http.verify());

  describe('lecture', () => {
    it('affiche patient, séance, tarif, part CNAM (seulement si > 0), reste, payé et solde en DT, sans clé brute', async () => {
      await monter();
      expect(q('detail-enc-patient')?.textContent).toContain('Fictif');
      expect(q('detail-enc-tarif')?.textContent).toContain('26,500 DT');
      expect(q('detail-enc-part-cnam')?.textContent).toContain('11,500 DT');
      expect(q('detail-enc-reste')?.textContent).toContain('15,000 DT');
      expect(q('detail-enc-paye')?.textContent).toContain('15,000 DT');
      expect(q('detail-enc-solde')?.textContent).toContain('0,000 DT');
      expect(el.textContent).not.toMatch(/\b(encaissement|mode|devise|error|common)\.[A-Za-z]/);
    });

    it('patient hors CNAM : aucune ligne « part CNAM »', async () => {
      await monter(encaissement());
      expect(q('detail-enc-part-cnam')).toBeNull();
    });

    it('404 : message traduit, bouton Réessayer', async () => {
      await monter(null);
      http.expectOne(URL_ENC).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
      await maj();
      expect(q('detail-enc-erreur')?.textContent).toContain('introuvable');
      q<HTMLButtonElement>('detail-enc-reessayer')!.click();
      http.expectOne(URL_ENC).flush(encaissementPaye());
      await maj();
      expect(q('detail-enc-patient')).toBeTruthy();
    });

    it('avertissement TARIF_PEC_MANQUANT affiché ; un avertissement inconnu est ignoré', async () => {
      await monter(encaissementPec({ avertissements: ['TARIF_PEC_MANQUANT', 'AUTRE_CODE'] }));
      expect(q('detail-enc-avertissement-tarif-pec')).toBeTruthy();
      expect(el.textContent).not.toContain('AUTRE_CODE');
    });
  });

  describe('paiements', () => {
    it('liste les paiements : date, mode, montant ; reçu consultable', async () => {
      await monter();
      const l = q(`paiement-ligne-${ID_PAIEMENT}`)!;
      expect(l.textContent).toContain('Espèces');
      expect(l.textContent).toContain('15,000 DT');
      expect(l.textContent).toContain('07/12/2026');
      q<HTMLButtonElement>(`paiement-recu-${ID_PAIEMENT}`)!.click();
      expect(navigate).toHaveBeenCalledWith(['/recus', ID_RECU]);
    });

    it('aucun paiement : message dédié', async () => {
      await monter(encaissementPec());
      expect(q('detail-enc-aucun-paiement')).toBeTruthy();
    });

    it('les annulations s\'affichent EN NÉGATIF et le paiement annulé est marqué ; plus d\'action d\'annulation dessus', async () => {
      const e = encaissementPec({ version: 2, soldeMillimes: 15000, paiements: [paiement(), annulation()] });
      await monter(e);
      expect(q('paiement-ligne-62000000-0000-4000-8000-000000000002')?.textContent).toContain('-15,000 DT');
      expect(q(`paiement-annule-${ID_PAIEMENT}`)).toBeTruthy();
      expect(q(`paiement-annuler-${ID_PAIEMENT}`)).toBeNull();
      expect(q('paiement-annuler-62000000-0000-4000-8000-000000000002')).toBeNull();
    });

    it('formulaire de paiement seulement s\'il reste un solde sur une créance OUVERTE', async () => {
      await monter(encaissementPaye());
      expect(q('paiement-montant')).toBeNull();
    });

    it('payer depuis la page : l\'encaissement est mis à jour, le reçu proposé à l\'impression, solde annoncé', async () => {
      await monter(encaissementPec());
      expect(q<HTMLInputElement>('paiement-montant')!.value).toBe('15,000');
      q<HTMLButtonElement>('paiement-enregistrer')!.click();
      http.expectOne(URL_PAIEMENTS(ID_ENC)).flush(paiementEmis(), { status: 201, statusText: 'Created' });
      await maj();
      expect(q('detail-enc-message')?.textContent).toContain('Soldé');
      expect(q('paiement-montant')).toBeNull();
      expect(q(`paiement-ligne-${ID_PAIEMENT}`)).toBeTruthy();
      q<HTMLButtonElement>('detail-imprimer-recu')!.click();
      expect(navigate).toHaveBeenCalledWith(['/recus', ID_RECU]);
    });

    it('payer avec facture émise au solde nul : « Imprimer la facture »', async () => {
      await monter(encaissement());
      q<HTMLButtonElement>('paiement-enregistrer')!.click();
      const f = facture();
      const enc = encaissementPaye({ typeDocument: 'FACTURE', pecId: null, partCnamMillimes: 0, facture: ACTIVE });
      http.expectOne(URL_PAIEMENTS(ID_ENC)).flush(paiementEmis({ recu: null, facture: f, encaissement: enc }), { status: 201, statusText: 'Created' });
      await maj();
      q<HTMLButtonElement>('detail-imprimer-facture')!.click();
      expect(navigate).toHaveBeenCalledWith(['/factures', ID_FACTURE]);
    });
  });

  describe('T5 : annuler un paiement (ENCAISSEMENT_ANNULER)', () => {
    it('masqué pour la secrétaire (pas de ENCAISSEMENT_ANNULER)', async () => {
      await monter(encaissementPaye(), SECRETAIRE);
      expect(q(`paiement-annuler-${ID_PAIEMENT}`)).toBeNull();
    });

    it('le KINE voit l\'action ; la confirmation s\'ouvre, puis l\'encaissement mis à jour remplace l\'écran et l\'annonce', async () => {
      await monter(encaissementPaye());
      const maj2 = encaissementPec({ version: 2, soldeMillimes: 15000, totalPayeMillimes: 0, paiements: [paiement(), annulation()] });
      dialogOpen.mockReturnValue({ afterClosed: () => of(paiementEmis({ paiement: annulation(), recu: recu({ statut: 'ANNULE' }), encaissement: maj2 })) });
      q<HTMLButtonElement>(`paiement-annuler-${ID_PAIEMENT}`)!.click();
      await maj();
      expect(dialogOpen).toHaveBeenCalledTimes(1);
      expect(dialogOpen.mock.calls[0][1].data.paiement.id).toBe(ID_PAIEMENT);
      expect(q('detail-enc-message')?.textContent).toContain('Paiement annulé');
      expect(q('detail-enc-solde')?.textContent).toContain('15,000 DT');
      expect(q(`paiement-annule-${ID_PAIEMENT}`)).toBeTruthy();
    });

    it('après annulation, le focus va sur le résumé (région aria-live) pour que le changement soit annoncé', async () => {
      await monter(encaissementPaye());
      dialogOpen.mockReturnValue({ afterClosed: () => of(paiementEmis({ paiement: annulation(), encaissement: encaissementPec({ version: 2, paiements: [paiement(), annulation()] }) })) });
      q<HTMLButtonElement>(`paiement-annuler-${ID_PAIEMENT}`)!.click();
      await maj();
      expect(q('detail-enc-resume')?.getAttribute('aria-live')).toBe('polite');
      expect(document.activeElement).toBe(q('detail-enc-resume'));
    });

    it('annulation refusée car écran périmé : le détail est RELU et l erreur affichée', async () => {
      await monter(encaissementPaye());
      dialogOpen.mockReturnValue({ afterClosed: () => of({ recharger: true, erreur: { code: 'PAIEMENT_DEJA_ANNULE' } }) });
      q<HTMLButtonElement>(`paiement-annuler-${ID_PAIEMENT}`)!.click();
      http.expectOne(URL_ENC).flush(encaissementPec({ version: 2, paiements: [paiement(), annulation()] }));
      await maj();
      expect(q('detail-enc-alerte')?.textContent).toContain('déjà annulé');
      expect(q(`paiement-annule-${ID_PAIEMENT}`)).toBeTruthy();
    });

    it('abandon de la confirmation : rien ne change', async () => {
      await monter(encaissementPaye());
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>(`paiement-annuler-${ID_PAIEMENT}`)!.click();
      await maj();
      expect(q('detail-enc-message')).toBeNull();
    });
  });

  describe('T8 : signal de régularisation et correction', () => {
    const regul = (o: Partial<Encaissement> = {}) =>
      encaissement({ regularisation: { requise: true, motif: 'PEC_AJOUTEE' }, avertissements: ['PART_CNAM_A_REGULARISER'], ...o });

    it('signal « part CNAM à régulariser » avec son motif ; aucun montant modifié ; la secrétaire le voit sans pouvoir corriger', async () => {
      await monter(regul(), SECRETAIRE);
      expect(q('detail-enc-regularisation')?.textContent).toContain('Part CNAM à régulariser');
      expect(q('detail-enc-regularisation-motif')?.textContent).toContain('prise en charge a été ajoutée');
      expect(q('detail-enc-corriger')).toBeNull();
      expect(q('detail-enc-correction-bloquee')).toBeNull();
    });

    it('aucun signal quand la régularisation n\'est pas requise', async () => {
      await monter(encaissement());
      expect(q('detail-enc-regularisation')).toBeNull();
    });

    it('KINE sans paiement actif ni facture active : « Corriger » ouvre le dialogue ; l\'encaissement corrigé remplace l\'écran (signal levé)', async () => {
      await monter(regul());
      const corrige = encaissementPec({ version: 1 });
      dialogOpen.mockReturnValue({ afterClosed: () => of(corrige) });
      q<HTMLButtonElement>('detail-enc-corriger')!.click();
      await maj();
      expect(dialogOpen.mock.calls[0][1].data.encaissement.id).toBe(ID_ENC);
      expect(q('detail-enc-message')?.textContent).toContain('Encaissement corrigé');
      expect(q('detail-enc-part-cnam')?.textContent).toContain('11,500 DT');
      expect(q('detail-enc-regularisation')).toBeNull();
    });

    it('paiement non annulé ou facture active : « Corriger » remplacé par la marche à suivre (annuler d\'abord)', async () => {
      await monter(regul({ totalPayeMillimes: 5000, soldeMillimes: 21500, paiements: [paiement({ montantMillimes: 5000 })] }));
      expect(q('detail-enc-corriger')).toBeNull();
      expect(q('detail-enc-correction-bloquee')?.textContent).toContain('annulez d\'abord');
    });

    it('facture active : corriger bloqué ; facture annulée par avoir : corriger possible', async () => {
      await monter(regul({ facture: ACTIVE }));
      expect(q('detail-enc-corriger')).toBeNull();
      expect(q('detail-enc-correction-bloquee')).toBeTruthy();
      TestBed.resetTestingModule();
      await monter(regul({ facture: { ...ACTIVE, statut: 'ANNULEE' } }));
      expect(q('detail-enc-corriger')).toBeTruthy();
    });

    it('une faute de frappe du tarif se corrige aussi sans signal de régularisation (KINE, créance sans paiement)', async () => {
      await monter(encaissement());
      expect(q('detail-enc-corriger')).toBeTruthy();
    });

    it('lien vers la facture existante (numéro tel quel)', async () => {
      await monter(encaissement({ facture: ACTIVE }));
      expect(q('detail-enc-facture')?.textContent).toContain('E-0001/2026');
      q<HTMLButtonElement>('detail-enc-facture')!.click();
      expect(navigate).toHaveBeenCalledWith(['/factures', ID_FACTURE]);
    });
  });
});
