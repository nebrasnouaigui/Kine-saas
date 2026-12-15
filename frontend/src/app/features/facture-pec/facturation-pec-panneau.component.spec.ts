import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, beforeEach, vi } from 'vitest';
import { FacturationPec } from '../../core/api/facture-pec.models';
import { ID_PEC } from '../../testing/pec.fixtures';
import { ID_FACTURE_PEC, URL_FACTURATION, facturation, facturePec } from '../../testing/facture-pec.fixtures';
import { KINE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { FacturationPecPanneauComponent } from './facturation-pec-panneau.component';

describe('FacturationPecPanneauComponent (S6b-5 : aperçu de facturation CNAM ; S6b-1, 2 : génération)', () => {
  const ouvrir = vi.fn();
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
    ouvrir.mockReset();
    await TestBed.configureTestingModule({
      imports: [FacturationPecPanneauComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: ouvrir, closeAll: vi.fn() } }],
    }).compileComponents();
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

  it('T3 : « Générer la facture » est ACTIVÉ quand le serveur dit generable (le client ne recalcule jamais), sans mention de « prochaine version »', async () => {
    await monter(facturation({ generable: true, refus: null }));
    const b = q<HTMLButtonElement>('facturation-generer')!;
    expect(b.textContent).toContain('Générer la facture');
    expect(b.disabled).toBe(false);
    expect(q('facturation-generer-aide')).toBeNull();
    expect(el.textContent).not.toContain('prochaine version');
  });

  it('T3 : non générable (refus du serveur) : bouton désactivé, relié à la raison du refus (aria-describedby)', async () => {
    await monter(facturation({ generable: false, refus: 'ACCORD_REQUIS' }));
    const b = q<HTMLButtonElement>('facturation-generer')!;
    expect(b.disabled).toBe(true);
    expect(b.getAttribute('aria-describedby')).toBe(q('facturation-refus')!.id);
    b.click();
    expect(ouvrir).not.toHaveBeenCalled();
  });

  it('T3 : le clic ouvre le dialogue de confirmation avec la PEC et l’aperçu AFFICHÉ', async () => {
    await monter(facturation({ generable: true, refus: null }));
    ouvrir.mockReturnValue({ afterClosed: () => of(undefined) });
    q<HTMLButtonElement>('facturation-generer')!.click();
    expect(ouvrir).toHaveBeenCalledTimes(1);
    const data = ouvrir.mock.calls[0][1].data;
    expect(data.pecId).toBe(ID_PEC);
    expect(data.apercu.totalTtcMillimes).toBe(115000);
    expect(data.apercu.seancesFacturables.length).toBe(10);
  });

  it('T3 : facture générée (201) ou déjà existante (200) : la facture s’ouvre sur /factures-pec/:id', async () => {
    await monter(facturation({ generable: true, refus: null }));
    const naviguer = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    for (const dejaGeneree of [false, true]) {
      ouvrir.mockReturnValue({ afterClosed: () => of({ facture: facturePec(), dejaGeneree }) });
      q<HTMLButtonElement>('facturation-generer')!.click();
      expect(naviguer).toHaveBeenLastCalledWith(['/factures-pec', ID_FACTURE_PEC]);
    }
    expect(naviguer).toHaveBeenCalledTimes(2);
  });

  it('T3 : LISTE_SEANCES_CHANGEE : l’aperçu est RELU, la raison est expliquée (alerte), le focus va sur l’explication, la facture n’est pas ouverte', async () => {
    await monter(facturation({ generable: true, refus: null }));
    const naviguer = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    ouvrir.mockReturnValue({ afterClosed: () => of({ relire: 'LISTE_SEANCES_CHANGEE' }) });
    q<HTMLButtonElement>('facturation-generer')!.click();
    await maj();
    const nouveau = facturation({ generable: true, refus: null, seancesFacturables: facturation().seancesFacturables.slice(0, 9), totalTtcMillimes: 103500, totalHtMillimes: 96729, totalTvaMillimes: 6771 });
    http.expectOne(URL_FACTURATION()).flush(nouveau);
    await maj();
    const m = q('facturation-explication')!;
    expect(m.getAttribute('role')).toBe('alert');
    expect(m.textContent).toContain('liste des séances a changé');
    expect(tous('facturation-facturable').length).toBe(9);
    expect(q('facturation-ttc')?.textContent).toContain('103,500 DT');
    expect(el.ownerDocument.activeElement).toBe(m);
    expect(naviguer).not.toHaveBeenCalled();
  });

  it('T3 : autre refus (ACCORD_REQUIS) : aperçu relu et explication avec le message du code, sans message générique', async () => {
    await monter(facturation({ generable: true, refus: null }));
    ouvrir.mockReturnValue({ afterClosed: () => of({ relire: 'ACCORD_REQUIS' }) });
    q<HTMLButtonElement>('facturation-generer')!.click();
    await maj();
    http.expectOne(URL_FACTURATION()).flush(facturation({ generable: false, refus: 'ACCORD_REQUIS' }));
    await maj();
    expect(q('facturation-explication')?.textContent).toContain('accord');
    expect(q('facturation-explication')?.textContent).not.toContain('Une erreur');
  });

  it('T3 : une facture ACTIVE existe : pas de bouton de génération, un lien « Ouvrir la facture » vers /factures-pec/:id', async () => {
    await monter(facturation({ factureActive: { id: ID_FACTURE_PEC, numeroAffiche: 'E-0001/2026', statut: 'EMISE', type: 'FACTURE', essai: true }, generable: true, refus: null }));
    expect(q('facturation-generer')).toBeNull();
    expect(q('facturation-ouvrir-facture')?.getAttribute('href')).toBe(`/factures-pec/${ID_FACTURE_PEC}`);
  });

  it('T5 : après un avoir (facture active nulle) la génération est de nouveau proposée', async () => {
    await monter(facturation({ factureActive: null, generable: true, refus: null }));
    expect(q('facturation-generer')).toBeTruthy();
    expect(q('facturation-ouvrir-facture')).toBeNull();
  });

  it('D-79 : l’aperçu est lu à l’ouverture ET relu par « Actualiser » (séance changée dans l’agenda) ; le focus va sur le résumé annoncé', async () => {
    await monter();
    q<HTMLButtonElement>('facturation-actualiser')!.click();
    http.expectOne(URL_FACTURATION()).flush(facturation({ planifiees: 4 }));
    await maj();
    expect(q('facturation-avertissement-restantes')?.textContent).toContain('4 séances prévues');
    expect(q('facturation-resume')?.getAttribute('aria-live')).toBe('polite');
    expect(el.ownerDocument.activeElement).toBe(q('facturation-resume'));
  });

  it('mode essai : annonce « la facture sera une facture d’essai sans valeur fiscale » (statut annoncé) ; rien en mode réel', async () => {
    await monter(facturation({ essai: true, generable: true, refus: null }));
    expect(q('facturation-mode-essai')?.textContent).toContain("facture d'essai");
    expect(q('facturation-mode-essai')?.getAttribute('role')).toBe('status');
    TestBed.resetTestingModule();
    await monter(facturation({ essai: false, generable: true, refus: null }));
    expect(q('facturation-mode-essai')).toBeNull();
  });

  it('ACCORD_REQUIS : la raison (EN_ATTENTE ou REFUSEE) est expliquée après le refus du serveur', async () => {
    await monter(facturation({ generable: true, refus: null }));
    ouvrir.mockReturnValue({ afterClosed: () => of({ relire: 'ACCORD_REQUIS', raison: 'REFUSEE' }) });
    q<HTMLButtonElement>('facturation-generer')!.click();
    await maj();
    http.expectOne(URL_FACTURATION()).flush(facturation({ generable: false, refus: 'ACCORD_REQUIS' }));
    await maj();
    expect(q('facturation-explication-raison')?.textContent).toContain('refusé');
  });

  it('D-79 : « Actualiser » est désactivé pendant la lecture (pas de double lecture)', async () => {
    await monter();
    q<HTMLButtonElement>('facturation-actualiser')!.click();
    await maj();
    expect(q<HTMLButtonElement>('facturation-actualiser')!.disabled).toBe(true);
    http.expectOne(URL_FACTURATION()).flush(facturation());
  });

  it('refus du serveur : la raison est affichée en clair (message de déblocage, U3b.4) et annoncée (role alert)', async () => {
    await monter(facturation({ generable: false, refus: 'ACCORD_REQUIS' }));
    expect(q('facturation-refus')?.textContent).toContain('accord');
    expect(q('facturation-refus-message')?.getAttribute('role')).toBe('alert');
  });

  it('generable sans refus : aucun message de refus', async () => {
    await monter(facturation({ generable: true, refus: null }));
    expect(q('facturation-refus')).toBeNull();
  });

  it('séances prévues restantes : avertissement « pas encore facturables » (planifiées > 0), absent sinon', async () => {
    await monter(facturation({ planifiees: 3 }));
    expect(q('facturation-avertissement-restantes')?.textContent).toContain('3 séances prévues');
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

  /** S-UI-3b, U3b.4 (D-C2) : le panneau parle au présent quand la facture existe ; les motifs de blocage sont des messages de déblocage. */
  describe('S-UI-3b : au bon temps et motifs de blocage en messages de déblocage (U3b.4)', () => {
    const FACTURE = { id: ID_FACTURE_PEC, type: 'FACTURE', statut: 'EMISE', numeroAffiche: 'E-0001/2026', essai: true } as const;

    it('facture déjà générée : « Séances facturées (10) » et « Facture d’essai, sans valeur fiscale » au PRÉSENT, plus aucune phrase au futur', async () => {
      await monter(facturation({ factureActive: FACTURE as never, generable: false, refus: null, essai: true }));
      expect(q('facturation-titre-seances')?.textContent?.trim()).toBe('Séances facturées (10)');
      expect(q('facturation-mode-essai')?.textContent?.trim()).toBe("Facture d'essai, sans valeur fiscale");
      expect(el.textContent).not.toMatch(/sera une facture|sera générée|pourra/);
      expect(q('facturation-generer')).toBeNull();
    });

    it('pas encore de facture : « Séances facturables (10) » et le mode essai reste annoncé au futur (« la facture sera... »)', async () => {
      await monter(facturation({ generable: true, refus: null, essai: true }));
      expect(q('facturation-titre-seances')?.textContent?.trim()).toBe('Séances facturables (10)');
      expect(q('facturation-mode-essai')?.textContent).toContain('sera une facture d');
    });

    it('facture active mais mode réel : ni « Facture d’essai » ni mode essai', async () => {
      await monter(facturation({ factureActive: { ...FACTURE, essai: false } as never, generable: false, refus: null, essai: false }));
      expect(q('facturation-mode-essai')).toBeNull();
    });

    it.each([
      ['PEC_NON_CONFIRMEE', undefined, 'PEC_NON_CONFIRMEE', undefined],
      ['TARIF_PEC_MANQUANT', undefined, 'TARIF_PEC_MANQUANT', undefined],
      ['AUCUNE_SEANCE_FACTURABLE', undefined, 'AUCUNE_SEANCE_FACTURABLE', undefined],
      ['PEC_VERROUILLEE', undefined, 'PEC_VERROUILLEE', undefined],
      ['ACCORD_REQUIS', 'EN_ATTENTE', 'ACCORD_REQUIS', 'EN_ATTENTE'],
      ['ACCORD_REQUIS', 'REFUSEE', 'ACCORD_REQUIS', 'REFUSEE'],
    ])('motif de blocage %s (accord %s) : un message de déblocage (data-code %s, data-raison %s) dans le conteneur facturation-refus', async (refus, accord, code, raison) => {
      ouvrir.mockReset();
      await TestBed.configureTestingModule({
        imports: [FacturationPecPanneauComponent],
        providers: [...providersTest(), { provide: MatDialog, useValue: { open: ouvrir, closeAll: vi.fn() } }],
      }).compileComponents();
      http = TestBed.inject(HttpTestingController);
      connecterEn(KINE);
      chargerTraductionsFr();
      fixture = TestBed.createComponent(FacturationPecPanneauComponent);
      fixture.componentRef.setInput('pecId', ID_PEC);
      if (accord) fixture.componentRef.setInput('accord', accord);
      el = fixture.nativeElement;
      await fixture.whenStable();
      http.expectOne(URL_FACTURATION()).flush(facturation({ generable: false, refus }));
      await maj();
      const m = q('facturation-refus-message')!;
      expect(m.getAttribute('data-code')).toBe(code);
      expect(m.getAttribute('data-raison')).toBe(raison ?? null);
      expect(q('facturation-refus')?.contains(m)).toBe(true);
      expect(m.getAttribute('role')).toBe('alert');
      // le bouton de génération désactivé reste relié à la raison (jamais de bouton grisé muet)
      expect(q<HTMLButtonElement>('facturation-generer')!.getAttribute('aria-describedby')).toBe('facturation-refus');
    });

    it('refus inconnu (futur serveur) : message générique, jamais le code brut dans le texte principal', async () => {
      await monter(facturation({ generable: false, refus: 'REFUS_DU_FUTUR' }));
      expect(q('facturation-refus-message')?.getAttribute('data-code')).toBe('ERREUR_GENERIQUE');
      expect(q('facturation-refus-message')?.querySelector('.quoi')?.textContent).not.toContain('REFUS_DU_FUTUR');
    });

    it('PEC non confirmée : « Confirmer la PEC » est proposé comme première action (le panneau reçoit l’action de la fiche)', async () => {
      const confirmer = vi.fn();
      ouvrir.mockReset();
      await TestBed.configureTestingModule({
        imports: [FacturationPecPanneauComponent],
        providers: [...providersTest(), { provide: MatDialog, useValue: { open: ouvrir, closeAll: vi.fn() } }],
      }).compileComponents();
      http = TestBed.inject(HttpTestingController);
      connecterEn(KINE);
      chargerTraductionsFr();
      fixture = TestBed.createComponent(FacturationPecPanneauComponent);
      fixture.componentRef.setInput('pecId', ID_PEC);
      fixture.componentRef.setInput('actionConfirmer', confirmer);
      el = fixture.nativeElement;
      await fixture.whenStable();
      http.expectOne(URL_FACTURATION()).flush(facturation({ generable: false, refus: 'PEC_NON_CONFIRMEE' }));
      await maj();
      const bouton = q<HTMLButtonElement>('deblocage-action', ) ?? (el.querySelector('[data-testid="facturation-refus-message"] button.action') as HTMLButtonElement);
      expect(bouton.textContent?.trim()).toBe('Confirmer la PEC');
      bouton.click();
      expect(confirmer).toHaveBeenCalledTimes(1);
    });

    it('ouvrirGeneration (principal de la fiche) : générable, ouvre la confirmation avec l’aperçu affiché ; non générable, n’ouvre rien', async () => {
      await monter(facturation({ generable: true, refus: null }));
      ouvrir.mockReturnValue({ afterClosed: () => of(undefined) });
      fixture.componentInstance.ouvrirGeneration();
      expect(ouvrir).toHaveBeenCalledTimes(1);
      expect(ouvrir.mock.calls[0][1].data.apercu.totalTtcMillimes).toBe(115000);
      TestBed.resetTestingModule();
      await monter(facturation({ generable: false, refus: 'PEC_NON_CONFIRMEE' }));
      fixture.componentInstance.ouvrirGeneration();
      expect(ouvrir).not.toHaveBeenCalled();
    });
  });
});
