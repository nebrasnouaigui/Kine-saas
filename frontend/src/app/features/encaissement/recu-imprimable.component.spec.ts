import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, vi } from 'vitest';
import { Recu } from '../../core/api/encaissement.models';
import { ID_ENC, ID_RECU, URL_ENCAISSEMENTS, URL_RECU, encaissement, encaissementPec, recu } from '../../testing/encaissement.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { pec } from '../../testing/pec.fixtures';
import { RecuImprimableComponent } from './recu-imprimable.component';

describe('RecuImprimableComponent (S6a-2, S6a-5 : reçu R- d\'un patient avec PEC, impression par le navigateur)', () => {
  let fixture: ComponentFixture<RecuImprimableComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(r: Recu | null = recu()) {
    await TestBed.configureTestingModule({ imports: [RecuImprimableComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(RecuImprimableComponent);
    fixture.componentRef.setInput('id', ID_RECU);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (r) {
      http.expectOne(URL_RECU(ID_RECU)).flush(r);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('affiche le numéro tel quel (R-0001/2026) dans un <bdi dir="ltr">, le patient, la séance, le montant et le mode', async () => {
    await monter();
    const numero = q('recu-numero')!;
    expect(numero.textContent).toContain('R-0001/2026');
    expect(numero.querySelector('bdi')?.getAttribute('dir')).toBe('ltr');
    expect(q('recu-patient')?.textContent).toContain('Amel');
    expect(q('recu-patient')?.textContent).toContain('Fictif');
    expect(q('recu-seance')?.textContent).toContain('07/12/2026');
    expect(q('recu-date-paiement')?.textContent).toContain('07/12/2026');
    expect(q('recu-montant')?.textContent).toContain('15,000 DT');
    expect(q('recu-mode')?.textContent).toContain('Espèces');
    expect(el.textContent).not.toMatch(/\b(recu|mode|devise|error)\.[A-Za-z]/);
  });

  it('le montant est isolé en dir=ltr (classe montant) et aucune TVA n\'apparaît : un reçu n\'est pas un document fiscal', async () => {
    await monter();
    expect(q('recu-montant')?.className).toContain('montant');
    expect(el.textContent).not.toMatch(/TVA|HT\b/);
  });

  it('mention « ne tient pas lieu de facture » (clé du serveur, PROVISOIRE)', async () => {
    await monter();
    expect(q('recu-mention')?.textContent).toContain('ne tient pas lieu de facture');
  });

  it('une clé de mention inattendue du serveur ne s\'affiche jamais brute (repli sur la mention connue)', async () => {
    await monter(recu({ mentionCle: 'autre.cle.inconnue' }));
    expect(q('recu-mention')?.textContent).toContain('ne tient pas lieu de facture');
    expect(el.textContent).not.toContain('autre.cle');
  });

  it('reçu EMIS : aucun filigrane', async () => {
    await monter();
    expect(q('recu-filigrane-annule')).toBeNull();
  });

  it('reçu ANNULE : filigrane « Annulé » à l\'écran et à l\'impression, numéro conservé', async () => {
    await monter(recu({ statut: 'ANNULE' }));
    expect(q('recu-filigrane-annule')?.textContent).toContain('Annulé');
    expect(q('recu-document')?.classList).toContain('annule');
    expect(q('recu-numero')?.textContent).toContain('R-0001/2026');
  });

  it('« Imprimer » appelle l\'impression du navigateur ; les actions sont masquées à l\'impression (no-print)', async () => {
    await monter();
    const print = vi.spyOn(window, 'print').mockImplementation(() => undefined);
    q<HTMLButtonElement>('recu-imprimer')!.click();
    expect(print).toHaveBeenCalledTimes(1);
    expect(q('recu-actions')?.classList).toContain('no-print');
    print.mockRestore();
  });

  it('404 : message traduit et bouton Réessayer qui relit le reçu', async () => {
    await monter(null);
    http.expectOne(URL_RECU(ID_RECU)).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
    await maj();
    expect(q('recu-erreur')?.textContent).toContain('introuvable');
    expect(q('recu-document')).toBeNull();
    q<HTMLButtonElement>('recu-reessayer')!.click();
    http.expectOne(URL_RECU(ID_RECU)).flush(recu());
    await maj();
    expect(q('recu-document')).toBeTruthy();
  });

  /** S-UI-3b, U3b.8 (D-C9) : le reçu affiche le nom du cabinet et la PEC. Aucun autre texte du document ne change (QO-42, D-57). */
  describe('S-UI-3b : cabinet et PEC sur le reçu (D-C9)', () => {
    const URL_ENC = `${URL_ENCAISSEMENTS}/${ID_ENC}`;

    async function monterAvec(r: Recu) {
      await TestBed.configureTestingModule({ imports: [RecuImprimableComponent], providers: providersTest() }).compileComponents();
      http = TestBed.inject(HttpTestingController);
      connecterEn({ ...KINE, cabinetNom: 'Cabinet Horizon (fictif)' });
      chargerTraductionsFr();
      fixture = TestBed.createComponent(RecuImprimableComponent);
      fixture.componentRef.setInput('id', ID_RECU);
      el = fixture.nativeElement;
      await fixture.whenStable();
      http.expectOne(URL_RECU(ID_RECU)).flush(r);
      await maj();
    }

    it('le nom du cabinet (celui de la session) s’affiche en tête du document, avant le titre', async () => {
      await monterAvec(recu());
      const cabinet = q('recu-cabinet')!;
      expect(cabinet.textContent?.trim()).toBe('Cabinet Horizon (fictif)');
      expect(cabinet.compareDocumentPosition(q('recu-titre')!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('la PEC de la séance s’affiche (« PEC : 13/2026/0001 ») : encaissement lu, puis PEC lue ; code isolé en dir=ltr', async () => {
      await monterAvec(recu({ encaissementId: ID_ENC }));
      http.expectOne(URL_ENC).flush(encaissementPec());
      await maj();
      http.expectOne(`/api/v1/pec/${encaissementPec().pecId}`).flush(pec({ id: encaissementPec().pecId!, code: '13/2026/0001' }));
      await maj();
      const l = q('recu-pec')!;
      expect(l.textContent).toContain('PEC');
      expect(l.textContent).toContain('13/2026/0001');
      expect(l.querySelector('bdi')?.getAttribute('dir')).toBe('ltr');
    });

    it('encaissement sans PEC : aucune lecture de PEC, aucune ligne vide', async () => {
      await monterAvec(recu({ encaissementId: ID_ENC }));
      http.expectOne(URL_ENC).flush(encaissement({ pecId: null }));
      await maj();
      expect(q('recu-pec')).toBeNull();
    });

    it('lecture de la PEC refusée ou en échec : le document reste intact, sans message d’erreur sur le reçu', async () => {
      await monterAvec(recu({ encaissementId: ID_ENC }));
      http.expectOne(URL_ENC).flush(encaissementPec());
      await maj();
      http.expectOne(`/api/v1/pec/${encaissementPec().pecId}`).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
      await maj();
      expect(q('recu-pec')).toBeNull();
      expect(q('recu-erreur')).toBeNull();
      expect(q('recu-numero')?.textContent).toContain('R-0001/2026');
    });

    it('reçu sans identifiant d’encaissement (serveur plus ancien) : aucune lecture supplémentaire', async () => {
      await monterAvec(recu());
      http.expectNone(URL_ENC);
      expect(q('recu-pec')).toBeNull();
      expect(q('recu-cabinet')).not.toBeNull();
    });

    it('les textes existants du reçu sont inchangés (titre, mention provisoire, libellés)', async () => {
      await monterAvec(recu());
      expect(q('recu-titre')?.textContent).toBe('Reçu');
      expect(q('recu-mention')?.textContent).toContain('Ce reçu ne tient pas lieu de facture. Mention provisoire.');
    });
  });
});
