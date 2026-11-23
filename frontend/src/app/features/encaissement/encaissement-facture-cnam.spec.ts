import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialog, MatDialogRef } from '@angular/material/dialog';
import { afterEach, beforeEach, vi } from 'vitest';
import { Encaissement } from '../../core/api/encaissement.models';
import { Moi } from '../../core/api/models';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PARAMETRES, rdv } from '../../testing/agenda.fixtures';
import { ID_ENC, ID_RDV_ENC, URL_ENCAISSEMENTS, encaissementPec } from '../../testing/encaissement.fixtures';
import { ID_FACTURE_PEC } from '../../testing/facture-pec.fixtures';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { EncaissementDetailComponent } from './encaissement-detail.component';
import { EncaissementDialogComponent } from './encaissement-dialog.component';

const CNAM = { id: ID_FACTURE_PEC, numeroAffiche: 'E-0001/2026', statut: 'EMISE', type: 'FACTURE', essai: true } as const;
const surFactureCnam = (o: Partial<Encaissement> = {}): Encaissement => ({ ...encaissementPec(), factureCnam: CNAM, ...o });

describe('D-69 : une séance sur une facture CNAM active est signalée (Encaissement.factureCnam, contrat 0.9.0)', () => {
  let http: HttpTestingController;
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
  afterEach(() => http.verify());

  describe('détail de l’encaissement', () => {
    async function monter(e: Encaissement, moi: Moi = KINE) {
      await TestBed.configureTestingModule({
        imports: [EncaissementDetailComponent],
        providers: [...providersTest(), { provide: MatDialog, useValue: { open: vi.fn(), closeAll: vi.fn() } }],
      }).compileComponents();
      http = TestBed.inject(HttpTestingController);
      connecterEn(moi);
      chargerTraductionsFr();
      const fixture = TestBed.createComponent(EncaissementDetailComponent);
      fixture.componentRef.setInput('id', ID_ENC);
      await fixture.whenStable();
      http.expectOne(`${URL_ENCAISSEMENTS}/${ID_ENC}`).flush(e);
      await fixture.whenStable();
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    it('le KINE voit « sur la facture CNAM n° E-0001/2026 » (numéro en ltr) avec un lien vers /factures-pec/:id', async () => {
      const el = await monter(surFactureCnam());
      const m = el.querySelector('[data-testid="detail-enc-facture-cnam"]')!;
      expect(m.textContent).toContain('facture CNAM');
      expect(m.textContent).toContain('E-0001/2026');
      expect(m.querySelector('bdi[dir="ltr"]')).toBeTruthy();
      expect(el.querySelector('[data-testid="detail-enc-facture-cnam-lien"]')?.getAttribute('href')).toBe(`/factures-pec/${ID_FACTURE_PEC}`);
    });

    it('la secrétaire (ENCAISSER sans FACTURE_PEC_GERER) voit l’indication mais SANS lien (la route lui est interdite)', async () => {
      const el = await monter(surFactureCnam(), SECRETAIRE);
      expect(el.querySelector('[data-testid="detail-enc-facture-cnam"]')?.textContent).toContain('E-0001/2026');
      expect(el.querySelector('[data-testid="detail-enc-facture-cnam-lien"]')).toBeNull();
    });

    it('séance non facturée à la CNAM (null ou absent, y compris après l’avoir) : aucune indication', async () => {
      let el = await monter(surFactureCnam({ factureCnam: null }));
      expect(el.querySelector('[data-testid="detail-enc-facture-cnam"]')).toBeNull();
      TestBed.resetTestingModule();
      el = await monter(encaissementPec());
      expect(el.querySelector('[data-testid="detail-enc-facture-cnam"]')).toBeNull();
    });
  });

  describe('boîte d’encaissement de l’agenda', () => {
    async function monter(e: Encaissement, moi: Moi = KINE) {
      await TestBed.configureTestingModule({
        imports: [EncaissementDialogComponent],
        providers: [
          ...providersTest(),
          { provide: MAT_DIALOG_DATA, useValue: { rdv: rdv(ID_RDV_ENC, '09:00', 30, { statut: 'EFFECTUE' }) } },
          { provide: MatDialogRef, useValue: { close: vi.fn() } },
        ],
      }).compileComponents();
      http = TestBed.inject(HttpTestingController);
      connecterEn(moi);
      TestBed.inject(CabinetStore).appliquer({ ...PARAMETRES, tauxTvaBp: 700, tarifSeanceDefautMillimes: 26500, facturationReelle: false });
      chargerTraductionsFr();
      const fixture = TestBed.createComponent(EncaissementDialogComponent);
      await fixture.whenStable();
      fixture.detectChanges();
      (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('[data-testid="encaissement-ouvrir"]')!.click();
      http.expectOne(URL_ENCAISSEMENTS).flush(e);
      await fixture.whenStable();
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    }

    it('l’indication « facturée à la CNAM » (numéro) apparaît dans la boîte de la séance, avec un lien pour le KINE', async () => {
      const el = await monter(surFactureCnam());
      const m = el.querySelector('[data-testid="encaissement-facture-cnam"]')!;
      expect(m.textContent).toContain('E-0001/2026');
      expect(el.querySelector('[data-testid="encaissement-facture-cnam-lien"]')?.getAttribute('href')).toBe(`/factures-pec/${ID_FACTURE_PEC}`);
    });

    it('pas d’indication sans facture CNAM ; secrétaire : indication sans lien', async () => {
      let el = await monter(encaissementPec());
      expect(el.querySelector('[data-testid="encaissement-facture-cnam"]')).toBeNull();
      TestBed.resetTestingModule();
      el = await monter(surFactureCnam(), SECRETAIRE);
      expect(el.querySelector('[data-testid="encaissement-facture-cnam"]')).toBeTruthy();
      expect(el.querySelector('[data-testid="encaissement-facture-cnam-lien"]')).toBeNull();
    });
  });
});
