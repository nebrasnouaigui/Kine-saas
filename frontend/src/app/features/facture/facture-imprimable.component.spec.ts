import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { Facture } from '../../core/api/facture.models';
import { Moi } from '../../core/api/models';
import { ID_AVOIR, ID_FACTURE, URL_FACTURE, avoir, facture } from '../../testing/encaissement.fixtures';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { AvoirDialogComponent } from './avoir-dialog.component';
import { FactureImprimableComponent } from './facture-imprimable.component';
import { MENTIONS_FACTURE_PROVISOIRES } from './facture-mentions';

describe('FactureImprimableComponent (S6a-8, S6b-1 à 4 : facture, avoir, impression par le navigateur)', () => {
  let fixture: ComponentFixture<FactureImprimableComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;
  const dialogOpen = vi.fn();
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(f: Facture | null = facture(), o: { moi?: Moi; id?: string } = {}) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [FactureImprimableComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen, closeAll: vi.fn() } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(o.moi ?? KINE);
    chargerTraductionsFr();
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(FactureImprimableComponent);
    fixture.componentRef.setInput('id', o.id ?? ID_FACTURE);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (f) {
      http.expectOne(URL_FACTURE(o.id ?? ID_FACTURE)).flush(f);
      await maj();
    }
  }
  afterEach(() => http.verify());

  describe('contenu du document', () => {
    it('affiche le numéro tel quel (E-0001/2026) dans un <bdi dir="ltr">, les dates, le client et l\'émetteur', async () => {
      await monter();
      const numero = q('facture-numero')!;
      expect(numero.textContent).toContain('E-0001/2026');
      const bdi = numero.querySelector('bdi');
      expect(bdi?.getAttribute('dir')).toBe('ltr');
      expect(bdi?.textContent?.trim()).toBe('E-0001/2026');
      expect(q('facture-type')?.textContent).toContain('Facture');
      expect(q('facture-date-emission')?.textContent).toContain('07/12/2026');
      expect(q('facture-date-prestation')?.textContent).toContain('07/12/2026');
      expect(q('facture-client')?.textContent).toContain('Amel Fictif');
      expect(q('facture-emetteur-nom')?.textContent).toContain('Cabinet Démo (fictif)');
      expect(q('facture-emetteur-adresse')?.textContent).toContain('1 rue Fictive');
      expect(q('facture-emetteur-if')?.textContent).toContain('0000000/X/A/M/000');
    });

    it('montants en DT, 3 décimales : TTC 26,500 ; HT 24,766 ; TVA 1,734 au taux de 7 % (taux mémorisé)', async () => {
      await monter();
      expect(q('facture-ttc')?.textContent).toContain('26,500 DT');
      expect(q('facture-ht')?.textContent).toContain('24,766 DT');
      expect(q('facture-tva')?.textContent).toContain('1,734 DT');
      expect(q('facture-taux')?.textContent).toContain('7 %');
    });

    it('le taux affiché est CELUI DE LA FACTURE (0 %), pas celui du cabinet', async () => {
      await monter(facture({ tauxTvaBp: 0, totalHtMillimes: 11500, totalTvaMillimes: 0, totalTtcMillimes: 11500 }));
      expect(q('facture-taux')?.textContent).toContain('0 %');
      expect(q('facture-ht')?.textContent).toContain('11,500 DT');
      expect(q('facture-tva')?.textContent).toContain('0,000 DT');
    });

    it('identifiant fiscal et adresse non renseignés : lignes absentes (jamais « null »)', async () => {
      await monter(facture({ emetteurIdentifiantFiscal: null, emetteurAdresse: null }));
      expect(q('facture-emetteur-if')).toBeNull();
      expect(q('facture-emetteur-adresse')).toBeNull();
      expect(el.textContent).not.toContain('null');
    });

    it('aucune clé de traduction brute à l\'écran', async () => {
      await monter();
      expect(el.textContent).not.toMatch(/\b(facture|avoir|devise|common|error|encaissement)\.[A-Za-z]/);
    });

    it('les données de santé sont minimales : aucun téléphone, date de naissance ni adresse du patient', async () => {
      await monter();
      expect(el.textContent).not.toMatch(/téléphone|naissance/i);
    });
  });

  describe('MODE ESSAI', () => {
    it('essai : filigrane « Facture d\'essai, sans valeur fiscale » visible, numéro E- affiché tel quel', async () => {
      await monter(facture({ essai: true }));
      const f = q('facture-filigrane-essai')!;
      expect(f).toBeTruthy();
      expect(f.textContent).toContain('Facture d\'essai, sans valeur fiscale');
      expect(q('facture-numero')?.textContent).toContain('E-0001/2026');
      expect(q('facture-document')!.classList.contains('essai')).toBe(true);
    });

    it("suggestion 1 : le titre h1 porte une ligne TEXTUELLE d'essai (« Facture d'essai »), facture-type reste « Facture », sans aria-hidden sur le filigrane", async () => {
      await monter(facture({ essai: true }));
      const h1 = el.querySelector('h1')!;
      expect(h1.textContent?.replace(/\s+/g, ' ').trim()).toBe("Facture d'essai");
      expect(q('facture-type')?.textContent?.trim()).toBe('Facture');
      expect(q('facture-titre-essai')?.textContent?.trim()).toBe("d'essai");
      expect(q('facture-filigrane-essai')?.hasAttribute('aria-hidden')).toBe(false);
    });

    it("suggestion 1 : un avoir d'essai s'intitule « Avoir d'essai »", async () => {
      await monter(avoir({ essai: true }), { id: ID_AVOIR });
      expect(el.querySelector('h1')!.textContent?.replace(/\s+/g, ' ').trim()).toBe("Avoir d'essai");
    });

    it("suggestion 1 : facturation réelle : aucun libellé d'essai dans le titre", async () => {
      await monter(facture({ essai: false, numeroAffiche: '0001/2026' }));
      expect(q('facture-titre-essai')).toBeNull();
      expect(el.querySelector('h1')!.textContent?.trim()).toBe('Facture');
    });

    it('facturation réelle : aucun filigrane d\'essai, numéro 0001/2026', async () => {
      await monter(facture({ essai: false, numeroAffiche: '0001/2026' }));
      expect(q('facture-filigrane-essai')).toBeNull();
      expect(q('facture-numero')?.textContent).toContain('0001/2026');
      expect(q('facture-numero')?.textContent).not.toContain('E-');
    });

    it('un avoir d\'essai porte aussi le filigrane d\'essai', async () => {
      await monter(avoir({ essai: true }), { id: ID_AVOIR });
      expect(q('facture-filigrane-essai')).toBeTruthy();
    });
  });

  describe('facture annulée et avoir', () => {
    it('facture ANNULEE : filigrane « Annulée », le numéro est conservé', async () => {
      await monter(facture({ statut: 'ANNULEE' }));
      expect(q('facture-filigrane-annulee')?.textContent).toContain('Annulée');
      expect(q('facture-numero')?.textContent).toContain('E-0001/2026');
      expect(q('facture-document')!.classList.contains('annulee')).toBe(true);
    });

    it('facture EMISE : pas de filigrane « Annulée »', async () => {
      await monter();
      expect(q('facture-filigrane-annulee')).toBeNull();
    });

    it('avoir : titre « Avoir », montants NÉGATIFS (opposés), motif en clair et lien vers la facture d\'origine', async () => {
      await monter(avoir(), { id: ID_AVOIR });
      expect(q('facture-type')?.textContent).toContain('Avoir');
      expect(q('facture-ttc')?.textContent).toContain('-26,500 DT');
      expect(q('facture-ht')?.textContent).toContain('-24,766 DT');
      expect(q('facture-tva')?.textContent).toContain('-1,734 DT');
      expect(q('facture-motif-avoir')?.textContent).toContain('Erreur de montant');
      expect(q('facture-origine')?.getAttribute('href')).toBe(`/factures/${ID_FACTURE}`);
      expect(q('facture-numero')?.textContent).toContain('E-0002/2026');
    });

    it('une facture ordinaire n\'affiche ni motif ni origine', async () => {
      await monter();
      expect(q('facture-motif-avoir')).toBeNull();
      expect(q('facture-origine')).toBeNull();
    });
  });

  describe('mentions (PROVISOIRES, QO-42)', () => {
    it('mentions_legales_provisoires_a_confirmer : issues d\'UN seul fichier de clés, avec l\'avertissement « à valider par le comptable »', async () => {
      await monter();
      const clesAttendues = MENTIONS_FACTURE_PROVISOIRES(facture());
      expect(clesAttendues.length).toBeGreaterThan(0);
      expect(q('facture-mentions')!.querySelectorAll('li').length).toBe(clesAttendues.length);
      expect(q('facture-mentions-provisoires')?.textContent).toContain('provisoires');
    });

    it('mentions_avoir_a_confirmer : un avoir porte une mention d\'avoir, pas celle d\'une facture', async () => {
      expect(MENTIONS_FACTURE_PROVISOIRES(avoir())).toContain('facture.mention.avoir');
      expect(MENTIONS_FACTURE_PROVISOIRES(facture())).not.toContain('facture.mention.avoir');
    });
  });

  describe('impression par le navigateur (ADR-023 : aucun PDF serveur)', () => {
    it('le bouton Imprimer appelle l\'impression du navigateur', async () => {
      await monter();
      const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
      q<HTMLButtonElement>('facture-imprimer')!.click();
      expect(print).toHaveBeenCalledTimes(1);
      print.mockRestore();
    });

    it('classes d\'impression : le document est imprimable, la barre d\'actions est masquée à l\'impression', async () => {
      await monter();
      expect(q('facture-document')!.classList.contains('document-imprimable')).toBe(true);
      expect(q('facture-actions')!.classList.contains('no-print')).toBe(true);
    });

    it('aucune route de téléchargement : un seul GET est émis pour afficher le document', async () => {
      await monter();
      http.expectNone((r) => r.url.includes('pdf'));
    });
  });

  describe('annuler par un avoir (ENCAISSEMENT_ANNULER = KINE seulement)', () => {
    it('le KINE voit « Annuler par un avoir » sur une facture EMISE', async () => {
      await monter();
      expect(q('facture-avoir')).toBeTruthy();
    });

    it('S-UI-4a F3 : l’aide « avoir » est posée juste après le bouton, dans la zone qui ne s’imprime pas', async () => {
      await monter();
      expect(q('aide-avoir')?.getAttribute('aria-label')).toBe('Aide : avoir');
      expect(q('facture-avoir')?.nextElementSibling).toBe(q('aide-avoir')!.closest('app-aide-contextuelle'));
      expect(q('aide-avoir')?.closest('.no-print')).toBeTruthy();
    });

    it('la secrétaire (ENCAISSER sans ENCAISSEMENT_ANNULER) lit et imprime mais ne voit PAS le bouton d\'avoir', async () => {
      await monter(facture(), { moi: SECRETAIRE });
      expect(q('facture-document')).toBeTruthy();
      expect(q('facture-imprimer')).toBeTruthy();
      expect(q('facture-avoir')).toBeNull();
      expect(q('aide-avoir')).toBeNull();
    });

    it('pas de bouton d\'avoir sur une facture déjà ANNULEE, ni sur un avoir', async () => {
      await monter(facture({ statut: 'ANNULEE' }));
      expect(q('facture-avoir')).toBeNull();
    });

    it('pas de bouton d\'avoir sur un avoir', async () => {
      await monter(avoir(), { id: ID_AVOIR });
      expect(q('facture-avoir')).toBeNull();
    });

    it('le clic ouvre le dialogue d\'avoir ; son résultat (l\'avoir) ouvre /factures/{avoir.id}', async () => {
      await monter();
      dialogOpen.mockReturnValue({ afterClosed: () => of(avoir()) });
      q<HTMLButtonElement>('facture-avoir')!.click();
      await maj();
      expect(dialogOpen.mock.calls[0][0]).toBe(AvoirDialogComponent);
      expect(dialogOpen.mock.calls[0][1].data.facture.id).toBe(ID_FACTURE);
      expect(navigate).toHaveBeenCalledWith(['/factures', ID_AVOIR]);
    });

    it('dialogue fermé sans avoir : on reste sur la facture', async () => {
      await monter();
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>('facture-avoir')!.click();
      await maj();
      expect(navigate).not.toHaveBeenCalled();
    });
  });

  describe('états', () => {
    it('404 : message « introuvable » et aucun document', async () => {
      await monter(null);
      http.expectOne(URL_FACTURE(ID_FACTURE)).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
      await maj();
      expect(q('facture-erreur')?.textContent).toContain('introuvable');
      expect(q('facture-document')).toBeNull();
    });

    it('403 : message d\'accès refusé ; bouton Réessayer', async () => {
      await monter(null);
      http.expectOne(URL_FACTURE(ID_FACTURE)).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
      await maj();
      expect(q('facture-erreur')?.textContent).toContain('pas le droit');
      q<HTMLButtonElement>('facture-reessayer')!.click();
      http.expectOne(URL_FACTURE(ID_FACTURE)).flush(facture());
      await maj();
      expect(q('facture-document')).toBeTruthy();
    });

    it('chargement : indicateur accessible pendant la lecture', async () => {
      await monter(null);
      expect(q('facture-chargement')).toBeTruthy();
      http.expectOne(URL_FACTURE(ID_FACTURE)).flush(facture());
    });

    it('un retour vers l\'agenda est proposé (hors impression)', async () => {
      await monter();
      expect(q('facture-retour')?.getAttribute('href')).toBe('/agenda');
      expect(q('facture-actions')!.contains(q('facture-retour'))).toBe(true);
    });
  });
});
