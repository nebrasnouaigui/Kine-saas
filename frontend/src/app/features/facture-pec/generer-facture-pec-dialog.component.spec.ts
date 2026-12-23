import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { FacturationPec } from '../../core/api/facture-pec.models';
import { ID_PEC } from '../../testing/pec.fixtures';
import { URL_GENERER, facturation, facturePec } from '../../testing/facture-pec.fixtures';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { GenererFacturePecDialogComponent } from './generer-facture-pec-dialog.component';

describe('GenererFacturePecDialogComponent (S6b-1, S6b-2 : confirmer avec l’aperçu, nombre et total)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<GenererFacturePecDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const confirmer = () => q<HTMLButtonElement>('generer-confirmer')!.click();

  async function monter(apercu: FacturationPec = facturation({ generable: true, refus: null })) {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [GenererFacturePecDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { pecId: ID_PEC, apercu } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(GenererFacturePecDialogComponent);
    el = fixture.nativeElement;
    await maj();
  }
  afterEach(() => http.verify());

  it('résume ce qui sera facturé : PEC, nombre de séances, totaux TTC 115,000 / HT 107,477 / TVA 7,523 ; explique qu’une facture se corrige par un avoir', async () => {
    await monter();
    expect(q('generer-pec')?.textContent).toContain('13/2026/0001');
    expect(q('generer-nb')?.textContent).toContain('10');
    expect(q('generer-ttc')?.textContent).toContain('115,000 DT');
    expect(q('generer-ht')?.textContent).toContain('107,477 DT');
    expect(q('generer-tva')?.textContent).toContain('7,523 DT');
    expect(q('generer-aide')?.textContent).toContain('avoir');
    expect(el.textContent).not.toMatch(/\b(facturePec|common|error)\.[A-Za-z]/);
  });

  it('mode essai : la confirmation annonce une facture d’essai sans valeur fiscale ; rien en mode réel', async () => {
    await monter(facturation({ essai: true, generable: true, refus: null }));
    expect(q('generer-mode-essai')?.textContent).toContain("facture d'essai");
    TestBed.resetTestingModule();
    await monter(facturation({ essai: false, generable: true, refus: null }));
    expect(q('generer-mode-essai')).toBeNull();
  });

  it('ACCORD_REQUIS : la raison du 409 est transmise à l’appelant pour l’expliquer', async () => {
    await monter();
    confirmer();
    http.expectOne(URL_GENERER()).flush({ status: 409, code: 'ACCORD_REQUIS', raison: 'EN_ATTENTE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(close).toHaveBeenCalledWith({ relire: 'ACCORD_REQUIS', raison: 'EN_ATTENTE' });
  });

  it('le résumé est annoncé (aria-live) et les montants sont isolés en LTR', async () => {
    await monter();
    expect(q('generer-resume')?.getAttribute('aria-live')).toBe('polite');
    expect(q('generer-ttc')!.querySelector('bdi[dir="ltr"]')).toBeTruthy();
  });

  it('des séances prévues restantes sont signalées (non facturées tant qu’elles ne sont pas effectuées) ; rien sinon', async () => {
    await monter(facturation({ generable: true, refus: null, planifiees: 2 }));
    expect(q('generer-avertissement-restantes')?.textContent).toContain('2 séances prévues');
    TestBed.resetTestingModule();
    await monter();
    expect(q('generer-avertissement-restantes')).toBeNull();
  });

  it('confirmer envoie EXACTEMENT le nombre et le total LUS DE L’APERÇU (jamais recalculés), puis ferme avec la facture', async () => {
    await monter();
    confirmer();
    const r = http.expectOne(URL_GENERER());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ nbSeances: 10, totalTtcMillimes: 115000 });
    r.flush(facturePec(), { status: 201, statusText: 'Created' });
    await maj();
    expect(close).toHaveBeenCalledWith({ facture: facturePec(), dejaGeneree: false });
  });

  it('un nombre et un total différents dans l’aperçu sont envoyés tels quels (9 séances, 103,500)', async () => {
    const a = facturation({ generable: true, refus: null });
    await monter({ ...a, seancesFacturables: a.seancesFacturables.slice(0, 9), totalTtcMillimes: 103500 });
    confirmer();
    expect(http.expectOne(URL_GENERER()).request.body).toEqual({ nbSeances: 9, totalTtcMillimes: 103500 });
  });

  it('redemande idempotente (200) : la même facture est renvoyée et le dialogue se ferme dessus, sans erreur', async () => {
    await monter();
    confirmer();
    http.expectOne(URL_GENERER()).flush(facturePec(), { status: 200, statusText: 'OK' });
    await maj();
    expect(close).toHaveBeenCalledWith({ facture: facturePec(), dejaGeneree: true });
    expect(q('generer-erreur')).toBeNull();
  });

  it('double clic : un seul POST tant que la réponse n’est pas arrivée', async () => {
    await monter();
    confirmer();
    confirmer();
    http.expectOne(URL_GENERER()).flush(facturePec(), { status: 201, statusText: 'Created' });
  });

  it('LISTE_SEANCES_CHANGEE : le dialogue se ferme en demandant de RELIRE l’aperçu (rien n’a été écrit)', async () => {
    await monter();
    confirmer();
    http.expectOne(URL_GENERER()).flush({ status: 409, code: 'LISTE_SEANCES_CHANGEE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(close).toHaveBeenCalledWith({ relire: 'LISTE_SEANCES_CHANGEE' });
  });

  it.each(['PEC_NON_CONFIRMEE', 'ACCORD_REQUIS', 'TARIF_PEC_MANQUANT', 'AUCUNE_SEANCE_FACTURABLE', 'PEC_VERROUILLEE'])(
    'refus %s : le dialogue se ferme en demandant de relire l’aperçu, qui porte la raison',
    async (code) => {
      await monter();
      confirmer();
      http.expectOne(URL_GENERER()).flush({ status: 409, code }, { status: 409, statusText: 'KO' });
      await maj();
      expect(close).toHaveBeenCalledWith({ relire: code });
    },
  );

  it('403 (ou erreur réseau) : message traduit dans le dialogue (alerte), le dialogue reste ouvert et le bouton se réactive', async () => {
    await monter();
    confirmer();
    http.expectOne(URL_GENERER()).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'KO' });
    await maj();
    expect(q('generer-erreur')?.getAttribute('role')).toBe('alert');
    expect(q('generer-erreur')?.textContent).toContain('droit');
    expect(close).not.toHaveBeenCalled();
    expect(q<HTMLButtonElement>('generer-confirmer')!.disabled).toBe(false);
  });

  it('« Ne pas générer » ferme sans valeur et sans appel', async () => {
    await monter();
    q<HTMLButtonElement>('generer-annuler')!.click();
    expect(close).toHaveBeenCalledWith();
    http.expectNone(URL_GENERER());
  });

  it('data-testid uniques', async () => {
    await monter(facturation({ generable: true, refus: null, planifiees: 1, seancesNonFacturables: [{ rendezVousId: 'x', dateSeance: '2026-11-25', raison: 'HORS_ACCORD' }] }));
    const ids = Array.from(el.querySelectorAll('[data-testid]')).map((n) => n.getAttribute('data-testid')!);
    expect(new Set(ids).size).toBe(ids.length);
  });

  /** U3b.5 (tableau 2.7) : chaque séance exclue porte sa raison en mots simples ET ce que cela change pour le patient. */
  describe('S-UI-3b : séances exclues expliquées (U3b.5)', () => {
    const exclues = () => [
      { rendezVousId: '70000000-0000-4000-8000-000000000099', dateSeance: '2026-11-25', raison: 'HORS_ACCORD' },
      { rendezVousId: '70000000-0000-4000-8000-000000000098', dateSeance: '2026-11-26', raison: 'AU_DELA_ACCORD' },
      { rendezVousId: '70000000-0000-4000-8000-000000000097', dateSeance: '2026-11-27', raison: 'ENCAISSEE_HORS_CNAM' },
    ];
    const ligne = (raison: string) => el.querySelector(`[data-testid="generer-exclue"][data-raison="${raison}"]`) as HTMLElement;

    it('les trois exclusions : date, raison en mots simples et conséquence pour le patient', async () => {
      await monter(facturation({ generable: true, refus: null, seancesNonFacturables: exclues() }));
      expect(el.querySelectorAll('[data-testid="generer-exclue"]').length).toBe(3);
      expect(ligne('HORS_ACCORD').textContent).toContain('25/11/2026');
      expect(ligne('HORS_ACCORD').textContent).toContain('Séance hors accord');
      expect(ligne('HORS_ACCORD').textContent).toContain('facturée au patient');
      expect(ligne('AU_DELA_ACCORD').textContent).toContain('au-delà du nombre de séances accordé');
      expect(ligne('AU_DELA_ACCORD').textContent).toContain('la CNAM ne la paie pas');
      expect(ligne('AU_DELA_ACCORD').textContent).toContain('le patient la règle');
      expect(ligne('ENCAISSEE_HORS_CNAM').textContent).toContain('Déjà encaissée hors CNAM');
      expect(ligne('ENCAISSEE_HORS_CNAM').textContent).toContain('doublon');
    });

    it('la nuance suit la gravité pour le patient : hors accord et au-delà en Attention, déjà encaissée en Neutre (jamais Erreur)', async () => {
      await monter(facturation({ generable: true, refus: null, seancesNonFacturables: exclues() }));
      expect(ligne('HORS_ACCORD').getAttribute('data-nuance')).toBe('attention');
      expect(ligne('AU_DELA_ACCORD').getAttribute('data-nuance')).toBe('attention');
      expect(ligne('ENCAISSEE_HORS_CNAM').getAttribute('data-nuance')).toBe('neutre');
    });

    it('une raison inconnue (futur serveur) reste expliquée sans erreur : « Non facturable » avec sa conséquence', async () => {
      await monter(facturation({ generable: true, refus: null, seancesNonFacturables: [{ rendezVousId: 'x', dateSeance: '2026-11-25', raison: 'RAISON_DU_FUTUR' }] }));
      expect(ligne('AUTRE').textContent).toContain('Non facturable');
      expect(el.textContent).not.toContain('RAISON_DU_FUTUR');
    });

    it('aucune exclusion : aucune section', async () => {
      await monter();
      expect(q('generer-exclues')).toBeNull();
    });

    it('le total confirmé reste celui des séances FACTURABLES (les exclues n’y sont pas ajoutées)', async () => {
      await monter(facturation({ generable: true, refus: null, seancesNonFacturables: exclues() }));
      expect(q('generer-nb')?.textContent).toContain('10');
      expect(q('generer-ttc')?.textContent).toContain('115,000 DT');
    });
  });
});
