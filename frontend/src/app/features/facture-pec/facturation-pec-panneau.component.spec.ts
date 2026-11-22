import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { afterEach, beforeEach } from 'vitest';
import { FacturationPec } from '../../core/api/facture-pec.models';
import { ID_PEC } from '../../testing/pec.fixtures';
import { URL_FACTURATION, facturation } from '../../testing/facture-pec.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { FacturationPecPanneauComponent } from './facturation-pec-panneau.component';

describe('FacturationPecPanneauComponent (S6b-5 : aperçu de facturation CNAM, sans génération au lot 1)', () => {
  let fixture: ComponentFixture<FacturationPecPanneauComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const tous = (id: string) => Array.from(el.querySelectorAll(`[data-testid="${id}"]`));
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };

  async function monter(f: FacturationPec | { status: number; code: string } = facturation()) {
    await TestBed.configureTestingModule({ imports: [FacturationPecPanneauComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(KINE);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(FacturationPecPanneauComponent);
    fixture.componentRef.setInput('pecId', ID_PEC);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if ('status' in f) http.expectOne(URL_FACTURATION()).flush(f, { status: f.status, statusText: 'KO' });
    else http.expectOne(URL_FACTURATION()).flush(f);
    await maj();
  }
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
  afterEach(() => http.verify());

  it('critère s6b1 : 10 séances facturables listées avec leur date et le montant, totaux 115,000 TTC / 107,477 HT / 7,523 TVA au taux de 7 %', async () => {
    await monter();
    expect(tous('facturation-facturable').length).toBe(10);
    expect(tous('facturation-facturable')[0].textContent).toContain('02/11/2026');
    expect(tous('facturation-facturable')[0].textContent).toContain('11,500 DT');
    expect(q('facturation-ttc')?.textContent).toContain('115,000 DT');
    expect(q('facturation-ht')?.textContent).toContain('107,477 DT');
    expect(q('facturation-tva')?.textContent).toContain('7,523 DT');
    expect(q('facturation-taux')?.textContent).toContain('7');
    expect(q('facturation-base')?.textContent).toContain('part CNAM');
  });

  it('critère s6b5 : une séance hors accord est listée « non facturable » avec sa raison en clair, hors du total', async () => {
    await monter(facturation({
      seancesFacturables: facturation().seancesFacturables.slice(0, 9), totalTtcMillimes: 103500, totalHtMillimes: 96729, totalTvaMillimes: 6771,
      seancesNonFacturables: [
        { rendezVousId: '70000000-0000-4000-8000-000000000099', dateSeance: '2026-11-25', raison: 'HORS_ACCORD' },
        { rendezVousId: '70000000-0000-4000-8000-000000000098', dateSeance: '2026-11-26', raison: 'AU_DELA_ACCORD' },
        { rendezVousId: '70000000-0000-4000-8000-000000000097', dateSeance: '2026-11-27', raison: 'ENCAISSEE_HORS_CNAM' },
      ],
    }));
    const nf = tous('facturation-non-facturable');
    expect(nf.length).toBe(3);
    expect(nf[0].textContent).toContain('25/11/2026');
    expect(nf[0].textContent).toContain('hors accord');
    expect(nf[1].textContent).toContain('au-delà');
    expect(nf[2].textContent).toContain('hors CNAM');
    expect(tous('facturation-facturable').length).toBe(9);
    expect(q('facturation-ttc')?.textContent).toContain('103,500 DT');
  });

  it('aucune clé i18n brute (traductions françaises réelles) y compris les raisons et refus', async () => {
    await monter(facturation({ seancesNonFacturables: [{ rendezVousId: 'x', dateSeance: '2026-11-25', raison: 'HORS_ACCORD' }] }));
    expect(el.textContent).not.toMatch(/\b(facturePec|raisonNonFacturable|common|error)\.[A-Za-z]/);
  });

  it('le bouton « Générer la facture » est DÉSACTIVÉ au lot 1 (T3 non livré), même quand le serveur dit generable, avec son explication', async () => {
    await monter(facturation({ generable: true, refus: null }));
    const b = q<HTMLButtonElement>('facturation-generer')!;
    expect(b.textContent).toContain('Générer la facture');
    expect(b.disabled).toBe(true);
    expect(q('facturation-generer-aide')?.textContent).toContain('prochaine version');
    expect(b.getAttribute('aria-describedby')).toBe(q('facturation-generer-aide')!.id);
  });

  it('refus du serveur : la raison est affichée en clair (error.<code>) et annoncée', async () => {
    await monter(facturation({ generable: false, refus: 'ACCORD_REQUIS' }));
    expect(q('facturation-refus')?.textContent).toContain('accord');
    expect(q('facturation-refus')?.getAttribute('role')).toBe('status');
  });

  it('generable sans refus : aucun message de refus', async () => {
    await monter(facturation({ generable: true, refus: null }));
    expect(q('facturation-refus')).toBeNull();
  });

  it('séances prévues restantes : avertissement « pas encore facturables » (planifiées > 0), absent sinon', async () => {
    await monter(facturation({ planifiees: 3 }));
    expect(q('facturation-avertissement-restantes')?.textContent).toContain('3 séance(s) prévue(s)');
  });

  it('aucune séance prévue : pas d’avertissement de séances restantes', async () => {
    await monter();
    expect(q('facturation-avertissement-restantes')).toBeNull();
  });

  it('signaux calculés : SEANCES_NON_FACTUREES et ACCORD_REDUIT_APRES_FACTURE affichés en clair ; un signal inconnu est toléré', async () => {
    await monter(facturation({ signaux: ['SEANCES_NON_FACTUREES', 'ACCORD_REDUIT_APRES_FACTURE', 'SIGNAL_FUTUR'] }));
    expect(q('facturation-signal-SEANCES_NON_FACTUREES')?.textContent).toContain('pas sur la facture');
    expect(q('facturation-signal-ACCORD_REDUIT_APRES_FACTURE')?.textContent).toContain('accord');
    expect(q('facturation-signal-SIGNAL_FUTUR')).toBeNull();
  });

  it('facture active : son numéro est affiché tel quel (app-numero-document, bdi ltr), essai signalé', async () => {
    await monter(facturation({ factureActive: { id: 'f1', numeroAffiche: 'E-0001/2026', statut: 'EMISE', type: 'FACTURE', essai: true }, refus: null, generable: true }));
    expect(q('facturation-facture-active')?.textContent).toContain('E-0001/2026');
    expect(q('facturation-facture-active')?.querySelector('app-numero-document bdi[dir="ltr"]')).toBeTruthy();
  });

  it('compteurs de la PEC : faites, planifiées, restantes ; restantes nul (accord en attente) affiché par un tiret', async () => {
    await monter(facturation({ faites: 7, planifiees: 2, restantes: null }));
    expect(q('facturation-faites')?.textContent).toContain('7');
    expect(q('facturation-planifiees')?.textContent).toContain('2');
    expect(q('facturation-restantes')?.textContent).toContain('-');
  });

  it('tarif CNAM non renseigné : indiqué, aucune erreur', async () => {
    await monter(facturation({ tarifCnamMillimes: null, refus: 'TARIF_PEC_MANQUANT', seancesFacturables: [], totalTtcMillimes: 0, totalHtMillimes: 0, totalTvaMillimes: 0 }));
    expect(q('facturation-tarif')?.textContent).toContain('non renseigné');
    expect(tous('facturation-facturable').length).toBe(0);
    expect(q('facturation-aucune-facturable')).toBeTruthy();
  });

  it('montants et numéros en dir="ltr" (<bdi>)', async () => {
    await monter();
    expect(q('facturation-ttc')!.querySelector('bdi[dir="ltr"]') ?? (q('facturation-ttc')!.getAttribute('dir') === 'ltr' ? q('facturation-ttc') : null)).toBeTruthy();
  });

  it('le total est dans une région annoncée (aria-live polite) pour les lecteurs d’écran', async () => {
    await monter();
    expect(q('facturation-resume')?.getAttribute('aria-live')).toBe('polite');
  });

  it('403 : error.ACCES_REFUSE ; « Réessayer » relit l’aperçu (un seul GET par lecture)', async () => {
    await monter({ status: 403, code: 'ACCES_REFUSE' });
    expect(q('facturation-erreur')?.textContent).toContain('droit');
    q<HTMLButtonElement>('facturation-reessayer')!.click();
    http.expectOne(URL_FACTURATION()).flush(facturation());
    await maj();
    expect(q('facturation-erreur')).toBeNull();
    expect(tous('facturation-facturable').length).toBe(10);
  });

  it('changement de PEC : l’aperçu est relu pour la nouvelle PEC', async () => {
    await monter();
    fixture.componentRef.setInput('pecId', 'autre');
    await maj();
    http.expectOne(URL_FACTURATION('autre')).flush(facturation({ pecId: 'autre' }));
    await maj();
    expect(tous('facturation-facturable').length).toBe(10);
  });

  it('data-testid uniques sur le panneau (hors lignes de séances et signaux)', async () => {
    await monter(facturation({ signaux: ['SEANCES_NON_FACTUREES'], planifiees: 1, factureActive: { id: 'f1', numeroAffiche: 'E-0001/2026', statut: 'EMISE', type: 'FACTURE', essai: true }, seancesNonFacturables: [{ rendezVousId: 'x', dateSeance: '2026-11-25', raison: 'HORS_ACCORD' }] }));
    const ids = Array.from(el.querySelectorAll('[data-testid]')).map((n) => n.getAttribute('data-testid')!).filter((i) => !['facturation-facturable', 'facturation-non-facturable'].includes(i));
    expect(new Set(ids).size).toBe(ids.length);
  });
});
