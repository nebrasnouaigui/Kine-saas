import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { FacturePec } from '../../core/api/facture-pec.models';
import { Moi } from '../../core/api/models';
import { AvoirDialogComponent } from '../facture/avoir-dialog.component';
import { CLE_MENTIONS_PROVISOIRES, MENTIONS_FACTURE_PEC_PROVISOIRES } from '../facture/facture-mentions';
import { ID_PEC } from '../../testing/pec.fixtures';
import { ID_AVOIR_PEC, ID_FACTURE_PEC, URL_FACTURE_PEC, avoirPec, facturePec } from '../../testing/facture-pec.fixtures';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { FacturePecImprimableComponent } from './facture-pec-imprimable.component';

describe('FacturePecImprimableComponent (S6b-1, 3, 4 : facture CNAM et avoir, impression par le navigateur)', () => {
  let fixture: ComponentFixture<FacturePecImprimableComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;
  const dialogOpen = vi.fn();
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const tous = (id: string) => Array.from(el.querySelectorAll(`[data-testid="${id}"]`));
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(f: FacturePec | null = facturePec(), o: { moi?: Moi; id?: string } = {}) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [FacturePecImprimableComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen, closeAll: vi.fn() } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(o.moi ?? KINE);
    chargerTraductionsFr();
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(FacturePecImprimableComponent);
    fixture.componentRef.setInput('id', o.id ?? ID_FACTURE_PEC);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (f) {
      http.expectOne(URL_FACTURE_PEC(o.id ?? ID_FACTURE_PEC)).flush(f);
      await maj();
    }
  }
  afterEach(() => http.verify());

  describe('contenu du document', () => {
    it('numéro tel quel (E-0001/2026) dans un <bdi dir="ltr">, date, patient, PEC, praticien, période, nombre de séances et base', async () => {
      await monter();
      const numero = q('facture-pec-numero')!;
      expect(numero.querySelector('bdi')?.getAttribute('dir')).toBe('ltr');
      expect(numero.textContent).toContain('E-0001/2026');
      expect(q('facture-pec-type')?.textContent).toContain('Facture CNAM');
      expect(q('facture-pec-date-emission')?.textContent).toContain('24/11/2026');
      expect(q('facture-pec-client')?.textContent).toContain('Amel Fictif');
      expect(q('facture-pec-pec')?.textContent).toContain('13/2026/0001');
      expect(q('facture-pec-pec')!.querySelector('bdi')?.getAttribute('dir')).toBe('ltr');
      expect(q('facture-pec-praticien')?.textContent).toContain('Kiné Démo');
      expect(q('facture-pec-periode')?.textContent).toContain('du 02/11/2026 au 23/11/2026');
      expect(q('facture-pec-nb-seances')?.textContent).toContain('10');
      expect(q('facture-pec-base')?.textContent).toContain('part CNAM');
      expect(q('facture-pec-emetteur-nom')?.textContent).toContain('Cabinet fictif');
    });

    it('liste des 10 séances facturées (date et montant TTC 11,500 DT) ; totaux TTC 115,000 / HT 107,477 / TVA 7,523 à 7 % (taux mémorisé)', async () => {
      await monter();
      const l = tous('facture-pec-ligne');
      expect(l.length).toBe(10);
      expect(l[0].textContent).toContain('02/11/2026');
      expect(l[0].textContent).toContain('11,500 DT');
      expect(q('facture-pec-ttc')?.textContent).toContain('115,000 DT');
      expect(q('facture-pec-ht')?.textContent).toContain('107,477 DT');
      expect(q('facture-pec-tva')?.textContent).toContain('7,523 DT');
      expect(q('facture-pec-taux')?.textContent).toContain('7 %');
    });

    it('le taux affiché est CELUI DE LA FACTURE (0 %), pas un taux courant ; aucun flottant : les montants sont des millimes entiers', async () => {
      await monter(facturePec({ tauxTvaBp: 0, totalHtMillimes: 115000, totalTvaMillimes: 0 }));
      expect(q('facture-pec-taux')?.textContent).toContain('0 %');
      expect(q('facture-pec-ht')?.textContent).toContain('115,000 DT');
      expect(q('facture-pec-tva')?.textContent).toContain('0,000 DT');
    });

    it('identifiant fiscal et adresse non renseignés : lignes absentes (jamais « null »)', async () => {
      await monter();
      expect(q('facture-pec-emetteur-adresse')).toBeNull();
      expect(q('facture-pec-emetteur-if')).toBeNull();
      expect(el.textContent).not.toContain('null');
      TestBed.resetTestingModule();
      await monter(facturePec({ emetteurAdresse: '1 rue Fictive, Tunis', emetteurIdentifiantFiscal: '0000000/X/A/M/000' }));
      expect(q('facture-pec-emetteur-adresse')?.textContent).toContain('1 rue Fictive');
      expect(q('facture-pec-emetteur-if')?.textContent).toContain('0000000/X/A/M/000');
    });

    it('aucune clé de traduction brute ; aucune donnée d’assuré, téléphone ni date de naissance à l’écran', async () => {
      await monter();
      expect(el.textContent).not.toMatch(/\b(facturePec|facture|avoir|common|error)\.[A-Za-z]/);
      expect(el.textContent).not.toMatch(/affiliation|assuré|téléphone|naissance/i);
    });
  });

  describe('mode essai et annulation (filigranes)', () => {
    it('essai : filigrane « Facture d’essai, sans valeur fiscale » visible, titre « Facture CNAM d’essai », numéro E- tel quel', async () => {
      await monter(facturePec({ essai: true }));
      expect(q('facture-pec-filigrane-essai')?.textContent).toContain("Facture d'essai, sans valeur fiscale");
      expect(q('facture-pec-filigrane-essai')?.hasAttribute('aria-hidden')).toBe(false);
      expect(el.querySelector('h1')!.textContent?.replace(/\s+/g, ' ').trim()).toBe("Facture CNAM d'essai");
      expect(q('facture-pec-document')!.classList.contains('essai')).toBe(true);
    });

    it('un avoir d’essai s’intitule « Avoir CNAM d’essai » et porte aussi le filigrane d’essai', async () => {
      await monter(avoirPec({ essai: true }), { id: ID_AVOIR_PEC });
      expect(el.querySelector('h1')!.textContent?.replace(/\s+/g, ' ').trim()).toBe("Avoir CNAM d'essai");
      expect(q('facture-pec-filigrane-essai')).toBeTruthy();
    });

    it('facturation réelle : ni filigrane d’essai ni libellé d’essai, numéro 0001/2026', async () => {
      await monter(facturePec({ essai: false, numeroAffiche: '0001/2026' }));
      expect(q('facture-pec-filigrane-essai')).toBeNull();
      expect(q('facture-pec-titre-essai')).toBeNull();
      expect(q('facture-pec-numero')?.textContent).toContain('0001/2026');
    });

    it('S6b-4 : facture ANNULEE : filigrane « Annulée », numéro conservé, plus de bouton d’avoir, lien pour générer une NOUVELLE facture (vers la PEC)', async () => {
      await monter(facturePec({ statut: 'ANNULEE' }));
      expect(q('facture-pec-filigrane-annulee')?.textContent).toContain('Annulée');
      expect(q('facture-pec-numero')?.textContent).toContain('E-0001/2026');
      expect(q('facture-pec-avoir')).toBeNull();
      expect(q('facture-pec-nouvelle')?.getAttribute('href')).toBe(`/pec/${ID_PEC}`);
    });

    it('facture EMISE : pas de filigrane « Annulée », pas de lien « nouvelle facture »', async () => {
      await monter();
      expect(q('facture-pec-filigrane-annulee')).toBeNull();
      expect(q('facture-pec-nouvelle')).toBeNull();
    });
  });

  describe('avoir', () => {
    it('S6b-4 : titre « Avoir CNAM », montants NÉGATIFS (opposés), aucune ligne de séance, motif en clair, lien vers la facture d’origine', async () => {
      await monter(avoirPec(), { id: ID_AVOIR_PEC });
      expect(q('facture-pec-type')?.textContent).toContain('Avoir CNAM');
      expect(q('facture-pec-ttc')?.textContent).toContain('-115,000 DT');
      expect(q('facture-pec-ht')?.textContent).toContain('-107,477 DT');
      expect(q('facture-pec-tva')?.textContent).toContain('-7,523 DT');
      expect(tous('facture-pec-ligne').length).toBe(0);
      expect(q('facture-pec-sans-ligne')).toBeTruthy();
      expect(q('facture-pec-motif-avoir')?.textContent).toContain('Erreur de montant');
      expect(q('facture-pec-origine')?.textContent).toContain('E-0001/2026');
      expect(q('facture-pec-origine')?.querySelector('a')?.getAttribute('href')).toBe(`/factures-pec/${ID_FACTURE_PEC}`);
    });

    it('une facture ordinaire n’affiche ni motif ni origine', async () => {
      await monter();
      expect(q('facture-pec-motif-avoir')).toBeNull();
      expect(q('facture-pec-origine')).toBeNull();
      expect(q('facture-pec-sans-ligne')).toBeNull();
    });

    it('le KINE (ENCAISSEMENT_ANNULER et FACTURE_PEC_GERER) voit « Annuler par un avoir » sur une facture EMISE', async () => {
      await monter();
      expect(q('facture-pec-avoir')).toBeTruthy();
      expect(q('aide-avoir')?.getAttribute('aria-label')).toBe('Aide : avoir'); // S-UI-4a F3
      expect(q('aide-avoir')?.closest('.no-print')).toBeTruthy();
    });

    it('masqué sans la permission ENCAISSEMENT_ANNULER (le serveur reste l’autorité), même avec FACTURE_PEC_GERER', async () => {
      await monter(facturePec(), { moi: { ...SECRETAIRE, permissions: ['FACTURE_PEC_GERER'] } });
      expect(q('facture-pec-document')).toBeTruthy();
      expect(q('facture-pec-imprimer')).toBeTruthy();
      expect(q('facture-pec-avoir')).toBeNull();
      expect(q('aide-avoir')).toBeNull();
    });

    it('masqué sans la permission FACTURE_PEC_GERER, même avec ENCAISSEMENT_ANNULER (les DEUX sont exigées)', async () => {
      await monter(facturePec(), { moi: { ...KINE, permissions: ['ENCAISSEMENT_ANNULER', 'ENCAISSER'] } });
      expect(q('facture-pec-avoir')).toBeNull();
    });

    it('pas de bouton d’avoir sur un avoir', async () => {
      await monter(avoirPec(), { id: ID_AVOIR_PEC });
      expect(q('facture-pec-avoir')).toBeNull();
    });

    it('le clic ouvre le dialogue d’avoir de la facture CNAM (nature PEC) ; son résultat ouvre /factures-pec/{avoir.id}', async () => {
      await monter();
      dialogOpen.mockReturnValue({ afterClosed: () => of(avoirPec()) });
      q<HTMLButtonElement>('facture-pec-avoir')!.click();
      await maj();
      expect(dialogOpen.mock.calls[0][0]).toBe(AvoirDialogComponent);
      const data = dialogOpen.mock.calls[0][1].data;
      expect(data.facture.id).toBe(ID_FACTURE_PEC);
      expect(data.facture.numeroAffiche).toBe('E-0001/2026');
      expect(data.nature).toBe('PEC');
      expect(navigate).toHaveBeenCalledWith(['/factures-pec', ID_AVOIR_PEC]);
    });

    it('dialogue fermé sans avoir : on reste sur la facture', async () => {
      await monter();
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>('facture-pec-avoir')!.click();
      await maj();
      expect(navigate).not.toHaveBeenCalled();
    });
  });

  describe('mentions PROVISOIRES (QO-42a), isolées dans facture-mentions.ts', () => {
    it('mentions_facture_pec_provisoires_a_confirmer : les mentions affichées viennent de MENTIONS_FACTURE_PEC_PROVISOIRES, avec l’avertissement « à valider par un comptable »', async () => {
      await monter();
      const cles = MENTIONS_FACTURE_PEC_PROVISOIRES(facturePec());
      expect(cles.length).toBeGreaterThan(0);
      expect(q('facture-pec-mentions')!.querySelectorAll('li').length).toBe(cles.length);
      expect(q('facture-pec-mentions-provisoires')?.textContent).toContain('provisoires');
      expect(CLE_MENTIONS_PROVISOIRES).toBe('facture.mention.provisoires');
    });

    it('mentions_facture_pec_base_a_confirmer : la mention de base suit la base de la facture (PART_CNAM ou TOTAL)', () => {
      expect(MENTIONS_FACTURE_PEC_PROVISOIRES(facturePec({ base: 'PART_CNAM' }))).toContain('facturePec.mention.base.PART_CNAM');
      expect(MENTIONS_FACTURE_PEC_PROVISOIRES(facturePec({ base: 'TOTAL' }))).toContain('facturePec.mention.base.TOTAL');
      expect(MENTIONS_FACTURE_PEC_PROVISOIRES(facturePec({ base: 'INCONNUE' }))).toContain('facturePec.mention.base.PART_CNAM');
    });

    it('mentions_avoir_pec_a_confirmer : un avoir porte une mention d’avoir CNAM, pas celle de la base d’une facture', () => {
      const cles = MENTIONS_FACTURE_PEC_PROVISOIRES(avoirPec());
      expect(cles).toContain('facturePec.mention.avoir');
      expect(cles.some((c) => c.startsWith('facturePec.mention.base.'))).toBe(false);
      expect(MENTIONS_FACTURE_PEC_PROVISOIRES(facturePec())).not.toContain('facturePec.mention.avoir');
    });
  });

  describe('impression par le navigateur (ADR-023 : aucun PDF serveur)', () => {
    it('le bouton Imprimer appelle l’impression du navigateur', async () => {
      await monter();
      const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
      q<HTMLButtonElement>('facture-pec-imprimer')!.click();
      expect(print).toHaveBeenCalledTimes(1);
      print.mockRestore();
    });

    it('classes d’impression : document imprimable, barre d’actions masquée à l’impression ; un seul GET, aucune route de téléchargement', async () => {
      await monter();
      expect(q('facture-pec-document')!.classList.contains('document-imprimable')).toBe(true);
      expect(q('facture-pec-actions')!.classList.contains('no-print')).toBe(true);
      http.expectNone((r) => r.url.includes('pdf'));
    });

    it('le retour mène à la PEC de la facture (hors impression)', async () => {
      await monter();
      expect(q('facture-pec-retour')?.getAttribute('href')).toBe(`/pec/${ID_PEC}`);
      expect(q('facture-pec-actions')!.contains(q('facture-pec-retour'))).toBe(true);
    });
  });

  describe('états', () => {
    it('404 : message « introuvable » et aucun document', async () => {
      await monter(null);
      http.expectOne(URL_FACTURE_PEC()).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
      await maj();
      expect(q('facture-pec-erreur')?.textContent).toContain('introuvable');
      expect(q('facture-pec-document')).toBeNull();
    });

    it('403 : message d’accès refusé ; « Réessayer » relit la facture', async () => {
      await monter(null);
      http.expectOne(URL_FACTURE_PEC()).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
      await maj();
      expect(q('facture-pec-erreur')?.textContent).toContain('pas le droit');
      q<HTMLButtonElement>('facture-pec-reessayer')!.click();
      http.expectOne(URL_FACTURE_PEC()).flush(facturePec());
      await maj();
      expect(q('facture-pec-document')).toBeTruthy();
    });

    it('chargement : indicateur accessible pendant la lecture', async () => {
      await monter(null);
      expect(q('facture-pec-chargement')).toBeTruthy();
      http.expectOne(URL_FACTURE_PEC()).flush(facturePec());
    });
  });

  it('data-testid uniques (hors lignes de séances), avec une facture annulée, d’essai', async () => {
    await monter(facturePec({ statut: 'ANNULEE', emetteurAdresse: '1 rue Fictive', emetteurIdentifiantFiscal: '0000000/X/A/M/000' }));
    const ids = Array.from(el.querySelectorAll('[data-testid]')).map((n) => n.getAttribute('data-testid')!).filter((i) => i !== 'facture-pec-ligne');
    expect(new Set(ids).size).toBe(ids.length);
  });

  it('data-testid uniques sur un avoir', async () => {
    await monter(avoirPec(), { id: ID_AVOIR_PEC });
    const ids = Array.from(el.querySelectorAll('[data-testid]')).map((n) => n.getAttribute('data-testid')!);
    expect(new Set(ids).size).toBe(ids.length);
  });

  it("style : à l'écran la marge de 1rem est conservée (aucun :host { padding: 0 } hors @media print) ; elle ne saute qu'à l'impression", () => {
    const styles = (FacturePecImprimableComponent as unknown as { ɵcmp: { styles: string[] } }).ɵcmp.styles.join('\n');
    const enImpression = /@media print\s*\{[\s\S]*\}\s*$/.exec(styles)![0];
    const ecran = styles.replace(enImpression, '');
    expect(ecran).toMatch(/(?::host|\[_nghost-%COMP%\])[^{]*\{[^}]*padding: 1rem/);
    expect(ecran).not.toMatch(/(?::host|\[_nghost-%COMP%\])[^{]*\{[^}]*padding: 0\s*[;}]/);
    expect(enImpression).toMatch(/(?::host|\[_nghost-%COMP%\])\s*\{\s*padding: 0\s*[;}]/);
  });
});
