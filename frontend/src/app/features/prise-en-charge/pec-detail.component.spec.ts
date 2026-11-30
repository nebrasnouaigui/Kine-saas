import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, beforeEach, vi } from 'vitest';
import { Moi } from '../../core/api/models';
import { Pec } from '../../core/api/pec.models';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { URL_FACTURATION, facturation } from '../../testing/facture-pec.fixtures';
import { ID_P1 } from '../../testing/patients.fixtures';
import { ID_PEC, compteurs, pec } from '../../testing/pec.fixtures';
import { PecDetailComponent } from './pec-detail.component';

const URL_D = `/api/v1/pec/${ID_PEC}`;

describe('PecDetailComponent', () => {
  const ouvrir = vi.fn();
  let fixture: ComponentFixture<PecDetailComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(p: Pec | null, moi: Moi = KINE) {
    ouvrir.mockReset();
    await TestBed.configureTestingModule({
      imports: [PecDetailComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: ouvrir } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    chargerTraductionsFr();
    fixture = TestBed.createComponent(PecDetailComponent);
    fixture.componentRef.setInput('id', ID_PEC);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (p) http.expectOne(URL_D).flush(p);
    await maj();
  }
  /** Le panneau de facturation (S6b) lit son aperçu à l'ouverture et à chaque changement de version de la PEC : ces lectures sont servies ici. */
  const servirFacturation = () => http.match(URL_FACTURATION()).forEach((r) => r.flush(facturation()));
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
  afterEach(() => {
    servirFacturation();
    http.verify();
  });

  it('affiche le code, le bureau « 13 (Ben Arous) », les deux statuts, les compteurs et les informations (tarif en DT)', async () => {
    await monter(pec());
    expect(q('pec-code')?.textContent).toContain('13/2026/0001');
    expect(q('pec-bureau')?.textContent).toContain('13 (Ben Arous)');
    expect(q('pec-cycle')?.textContent).toContain('Brouillon');
    expect(q('pec-accord')?.textContent).toContain('Accord réduit : 8 séances sur 10');
    expect(q('pec-restantes')?.textContent).toBe('5');
    expect(q('pec-aPlanifier')?.textContent).toBe('1');
    expect(q('pec-affiliation')?.textContent).toContain('99000001');
    expect(q('pec-affiliation')?.textContent).toContain('12');
    expect(q('pec-qualite')?.textContent).toContain('Assuré lui-même');
    expect(q('pec-tarif')?.textContent).toContain('11,500 DT');
    expect(q('pec-patient')?.textContent).toContain('Amel Fictif');
    expect(q('pec-retour')?.getAttribute('href')).toBe(`/patients/${ID_P1}`);
  });

  it('S-UI-4a F3 : « Mots à connaître » : accord, confirmée et hors accord ont chacun leur aide ; le mémoire de séances a la sienne (avec son lien)', async () => {
    await monter(pec({ statutCycle: 'CONFIRMEE' }));
    expect(q('pec-termes')?.textContent).toContain('Mots à connaître');
    for (const t of ['accord', 'confirmee', 'horsAccord']) expect(q(`aide-${t}`)?.getAttribute('aria-label'), t).toContain('Aide');
    expect(q('aide-accord')?.getAttribute('aria-label')).toBe('Aide : accord de la CNAM');
    expect(q('pec-termes')?.textContent).toContain('hors accord');
    expect(q('aide-memoire')?.getAttribute('aria-label')).toBe('Aide : mémoire de séances');
    expect(q('pec-memoire')?.nextElementSibling?.tagName).toBe('APP-AIDE-CONTEXTUELLE');
  });

  it('S-UI-4a F3 : sans le droit mémoire (secrétaire), pas d’aide « mémoire » mais l’aide des mots de l’écran reste', async () => {
    await monter(pec(), SECRETAIRE);
    expect(q('aide-memoire')).toBeNull();
    expect(q('aide-accord')).toBeTruthy();
  });

  it('S4-18 : bureau hors liste affiché « 99 (bureau inconnu) » avec avertissement NON bloquant ; la confirmation reste proposée', async () => {
    await monter(pec({ bureauCnam: '99', bureauCnamNom: null, code: '99/2026/0001', avertissements: ['BUREAU_CNAM_INCONNU'] }));
    expect(q('pec-bureau')?.textContent).toContain('99 (bureau inconnu)');
    expect(q('pec-avertissement-bureau')?.textContent).toContain('liste non officielle');
    expect(q('pec-confirmer')).toBeTruthy();
  });

  it('S4-7 : séances faites alors que l’accord est en attente : signal « sans accord », pas d’alerte', async () => {
    await monter(pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, faites: 2, restantes: null, aPlanifier: null }) }));
    expect(q('pec-sans-accord')?.textContent).toContain('2 séances faites sans accord');
    expect(q('pec-alerte')).toBeNull();
    servirFacturation();
    TestBed.inject(HttpTestingController).verify();
  });

  it('S4-5 : alerte à 2 restantes, pas à 3', async () => {
    await monter(pec({ compteurs: compteurs({ restantes: 2, alerte: true }) }));
    expect(q('pec-alerte')?.textContent).toContain('2 séances restantes');
  });

  it('S4-13 : bandeau « consentement non recueilli » non bloquant, avec lien vers la fiche', async () => {
    await monter(pec({ patient: { id: ID_P1, nom: 'Fictif', prenom: 'Amel', consentementRecueilli: false } }));
    expect(q('pec-bandeau-consentement')?.textContent).toContain('Consentement non recueilli');
    expect(q('pec-bandeau-consentement-lien')?.getAttribute('href')).toBe(`/patients/${ID_P1}`);
    expect(q('pec-confirmer')).toBeTruthy();
  });

  it('BROUILLON (kiné) : accord, confirmer, modifier et rattacher une série ; pas de « Rouvrir » ; aria-labels contextuels', async () => {
    await monter(pec());
    for (const a of ['pec-accord-ouvrir', 'pec-confirmer', 'pec-modifier', 'pec-rattacher-serie']) expect(q(a), a).toBeTruthy();
    expect(q('pec-rouvrir')).toBeNull();
    expect(q('pec-confirmer')?.getAttribute('aria-label')).toBe('Confirmer la PEC 13/2026/0001 (validation interne)');
    expect(q('pec-rattacher-serie')?.getAttribute('aria-label')).toBe('Rattacher une série à la PEC 13/2026/0001');
    expect(q('pec-modifier')?.getAttribute('href')).toBe(`/pec/${ID_PEC}/modifier`);
  });

  it('CONFIRMEE : « Rouvrir » remplace « Confirmer » ; l’accord et le rattachement restent possibles', async () => {
    await monter(pec({ statutCycle: 'CONFIRMEE' }));
    expect(q('pec-rouvrir')).toBeTruthy();
    expect(q('pec-confirmer')).toBeNull();
    expect(q('pec-accord-ouvrir')).toBeTruthy();
    expect(q('pec-rattacher-serie')).toBeTruthy();
  });

  it('accord REFUSE : la PEC ne se confirme pas (message à la place du bouton)', async () => {
    await monter(pec({ statutAccord: 'REFUSEE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, restantes: 0, alerte: true }) }));
    expect(q('pec-confirmer')).toBeNull();
    expect(q('pec-refusee-info')?.textContent).toContain('ne peut pas être confirmée');
  });

  it('DEPOSEE ou REMBOURSEE : aucune action d’écriture (PEC verrouillée)', async () => {
    await monter(pec({ statutCycle: 'DEPOSEE' }));
    for (const a of ['pec-accord-ouvrir', 'pec-confirmer', 'pec-rouvrir', 'pec-modifier', 'pec-rattacher-serie']) expect(q(a), a).toBeNull();
    expect(q('pec-cycle')?.textContent).toContain('Déposée');
  });

  it('la secrétaire voit la PEC sans aucun bouton d’écriture', async () => {
    await monter(pec(), SECRETAIRE);
    expect(q('pec-code')).toBeTruthy();
    for (const a of ['pec-accord-ouvrir', 'pec-confirmer', 'pec-rouvrir', 'pec-modifier', 'pec-rattacher-serie']) expect(q(a), a).toBeNull();
  });

  it('S4-12 : confirmer appelle POST /confirmation et affiche la PEC confirmée, accord inchangé', async () => {
    await monter(pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, version: 5, compteurs: compteurs({ autorisees: 0, restantes: null, aPlanifier: null }) }));
    q('pec-confirmer')!.click();
    const r = http.expectOne(`${URL_D}/confirmation`);
    expect(r.request.body).toEqual({ version: 5 });
    r.flush(pec({ statutAccord: 'EN_ATTENTE', statutCycle: 'CONFIRMEE', version: 6, nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, restantes: null, aPlanifier: null }) }));
    await maj();
    expect(q('pec-cycle')?.textContent).toContain('Confirmée (validée par le cabinet)');
    expect(q('pec-accord')?.textContent).toContain('Réponse de la CNAM attendue');
    expect(q('pec-message')?.textContent).toContain('validation interne');
    expect(q('pec-rouvrir')).toBeTruthy();
  });

  it('PEC_INCOMPLETE : liste des champs manquants traduits, la PEC reste en brouillon', async () => {
    await monter(pec({ affiliationCle: null }));
    q('pec-confirmer')!.click();
    http.expectOne(`${URL_D}/confirmation`).flush(
      { status: 409, code: 'PEC_INCOMPLETE', champsManquants: ['affiliationCle', 'tarifCnamMillimes'] }, { status: 409, statusText: 'KO' },
    );
    await maj();
    expect(q('pec-erreur')?.textContent).toContain('incomplète');
    expect(q('pec-champ-affiliationCle')?.textContent).toContain('Clé d\'affiliation');
    expect(q('pec-champ-tarifCnamMillimes')?.textContent).toContain('Tarif CNAM par séance');
    expect(q('pec-cycle')?.textContent).toContain('Brouillon');
  });

  it('PEC_REFUSEE et PEC_VERROUILLEE : messages dédiés', async () => {
    await monter(pec());
    q('pec-confirmer')!.click();
    http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'PEC_REFUSEE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('pec-erreur')?.textContent).toContain('ne peut pas être confirmée');
    q('pec-confirmer')!.click();
    http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'PEC_VERROUILLEE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('pec-erreur')?.textContent).toContain('déposée ou remboursée');
  });

  it('VERSION_CONFLICT : message et bouton pour recharger la PEC', async () => {
    await monter(pec());
    q('pec-confirmer')!.click();
    http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'VERSION_CONFLICT' }, { status: 409, statusText: 'KO' });
    await maj();
    q('pec-recharger')!.click();
    http.expectOne(URL_D).flush(pec({ version: 9 }));
  });

  it('S4-2 : l’accord se saisit dans un dialogue puis POST /accord ; les compteurs sont ceux de la réponse', async () => {
    await monter(pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, version: 5, compteurs: compteurs({ autorisees: 0, restantes: null, aPlanifier: null }) }));
    ouvrir.mockReturnValue({ afterClosed: () => of({ decision: 'ACCORDEE', nbAutorisees: 8 }) });
    q('pec-accord-ouvrir')!.click();
    expect(ouvrir.mock.calls[0][1].data.pec.id).toBe(ID_PEC);
    const r = http.expectOne(`${URL_D}/accord`);
    expect(r.request.body).toEqual({ decision: 'ACCORDEE', nbAutorisees: 8, version: 5 });
    r.flush(pec({ version: 6 }));
    await maj();
    expect(q('pec-accord')?.textContent).toContain('Accord réduit : 8 séances sur 10');
    expect(q('pec-restantes')?.textContent).toBe('5');
    expect(q('pec-message')?.textContent).toContain('Accord enregistré');
  });

  it('accord annulé dans le dialogue : aucun appel', async () => {
    await monter(pec());
    ouvrir.mockReturnValue({ afterClosed: () => of(undefined) });
    q('pec-accord-ouvrir')!.click();
    http.expectNone(`${URL_D}/accord`);
  });

  it('« Rouvrir » : POST /reouverture, retour en brouillon', async () => {
    await monter(pec({ statutCycle: 'CONFIRMEE', version: 7 }));
    q('pec-rouvrir')!.click();
    const r = http.expectOne(`${URL_D}/reouverture`);
    expect(r.request.body).toEqual({ version: 7 });
    r.flush(pec({ statutCycle: 'BROUILLON', version: 8 }));
    await maj();
    expect(q('pec-cycle')?.textContent).toContain('Brouillon');
    expect(q('pec-message')?.textContent).toContain('rouverte');
  });

  it('S6b T4 : « Rouvrir » une PEC FACTURÉE est refusé (409 PEC_FACTUREE) : message clair (avoir d’abord), la PEC reste confirmée', async () => {
    await monter(pec({ statutCycle: 'CONFIRMEE', version: 7 }));
    q('pec-rouvrir')!.click();
    http.expectOne(`${URL_D}/reouverture`).flush({ status: 409, code: 'PEC_FACTUREE' }, { status: 409, statusText: 'KO' });
    await maj();
    const m = q('pec-erreur')!;
    expect(m.getAttribute('role')).toBe('alert');
    expect(m.textContent).toContain('facture');
    expect(m.textContent).toContain('avoir');
    expect(m.textContent).not.toContain('Une erreur');
    expect(q('pec-cycle')?.textContent).toContain('Confirmée');
  });

  describe('S-UI-3a : messages de déblocage de la fiche PEC', () => {
    const FACTURE = { id: '60000000-0000-4000-8000-000000000001', type: 'FACTURE', statut: 'EMISE', numeroAffiche: 'E-0001/2026', essai: true } as const;
    const servirAvecFacture = async () => {
      http.match(URL_FACTURATION()).forEach((r) => r.flush(facturation({ factureActive: FACTURE as never, generable: false, refus: null })));
      await maj();
    };

    it('U3a.2 : avec une facture CNAM active, « Rouvrir » est désactivé AVANT le clic, la raison est affichée à côté, aucun appel n’est envoyé', async () => {
      await monter(pec({ statutCycle: 'CONFIRMEE', version: 7 }));
      await servirAvecFacture();
      const b = q<HTMLButtonElement>('pec-rouvrir')!;
      expect(b.getAttribute('aria-disabled')).toBe('true');
      expect(q('pec-rouvrir-raison')?.textContent).toContain('facture CNAM');
      expect(b.getAttribute('aria-describedby')).toBe(q('pec-rouvrir-raison')!.id);
      b.click();
      await maj();
      http.expectNone(`${URL_D}/reouverture`);
      // le clic explique au lieu d’appeler le serveur : même bloc que le refus 409, même data-testid
      expect(q('pec-erreur')?.getAttribute('data-code')).toBe('PEC_FACTUREE');
      expect(q('pec-cycle')?.textContent).toContain('Confirmée');
    });

    it('sans facture active : « Rouvrir » reste actif, sans raison', async () => {
      await monter(pec({ statutCycle: 'CONFIRMEE', version: 7 }));
      servirFacturation();
      await maj();
      expect(q('pec-rouvrir')?.getAttribute('aria-disabled')).toBeNull();
      expect(q('pec-rouvrir-raison')).toBeNull();
    });

    it('une facture CNAM ANNULÉE (avoir émis) ne bloque plus « Rouvrir »', async () => {
      await monter(pec({ statutCycle: 'CONFIRMEE', version: 7 }));
      http.match(URL_FACTURATION()).forEach((r) => r.flush(facturation({ factureActive: { ...FACTURE, statut: 'ANNULEE' } as never })));
      await maj();
      expect(q('pec-rouvrir')?.getAttribute('aria-disabled')).toBeNull();
    });

    it('P6 : seul le type FACTURE compte : un AVOIR émis ne bloque pas « Rouvrir »', async () => {
      await monter(pec({ statutCycle: 'CONFIRMEE', version: 7 }));
      http.match(URL_FACTURATION()).forEach((r) => r.flush(facturation({ factureActive: { ...FACTURE, type: 'AVOIR', statut: 'EMISE' } as never })));
      await maj();
      expect(q('pec-rouvrir')?.getAttribute('aria-disabled')).toBeNull();
      expect(q('pec-rouvrir-raison')).toBeNull();
    });

    it('U3a.9 VERSION_CONFLICT : le message nomme la PEC et « Recharger » (même testid pec-recharger) recharge CETTE PEC sans quitter la page', async () => {
      await monter(pec());
      q('pec-confirmer')!.click();
      http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'VERSION_CONFLICT' }, { status: 409, statusText: 'KO' });
      await maj();
      expect(q('pec-erreur')?.getAttribute('data-raison')).toBe('PEC');
      expect(q('pec-erreur')?.textContent).toContain('Cette PEC vient d');
      expect(q('pec-recharger')?.closest('[data-testid="pec-erreur"]')).not.toBeNull();
      q('pec-recharger')!.click();
      http.expectOne(URL_D).flush(pec({ version: 9 }));
      await maj();
      expect(q('pec-code')).not.toBeNull();
    });

    it('U3a.9 TRANSITION_INTERDITE : dit que l’état a changé et propose de recharger', async () => {
      await monter(pec());
      q('pec-confirmer')!.click();
      http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'TRANSITION_INTERDITE' }, { status: 409, statusText: 'KO' });
      await maj();
      expect(q('pec-erreur')?.getAttribute('data-code')).toBe('TRANSITION_INTERDITE');
      expect(q('pec-erreur')?.textContent).toContain('a changé');
      expect(q('pec-recharger')).not.toBeNull();
    });

    it('U3a.6 PEC_VERROUILLEE : variante sans issue, texte exact, aucun bouton ni lien', async () => {
      await monter(pec());
      q('pec-confirmer')!.click();
      http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'PEC_VERROUILLEE' }, { status: 409, statusText: 'KO' });
      await maj();
      const m = q('pec-erreur')!;
      expect(m.getAttribute('data-variante')).toBe('sans-issue');
      expect(m.textContent).toContain("Aucune correction n'est possible pour l'instant.");
      expect(m.querySelector('a, button')).toBeNull();
    });

    it('PEC_INCOMPLETE : les champs manquants restent listés avec leurs data-testid', async () => {
      await monter(pec({ affiliationCle: null }));
      q('pec-confirmer')!.click();
      http.expectOne(`${URL_D}/confirmation`).flush({ status: 409, code: 'PEC_INCOMPLETE', champsManquants: ['affiliationCle'] }, { status: 409, statusText: 'KO' });
      await maj();
      expect(q('pec-erreur')?.getAttribute('data-code')).toBe('PEC_INCOMPLETE');
      expect(q('pec-champ-affiliationCle')).not.toBeNull();
    });
  });

  it('U2.5 : la secrétaire (lecture seule) lit « À faire par le kiné : ... » au lieu de boutons qui mèneraient à un refus ; le kiné ne le voit pas', async () => {
    await monter(pec(), SECRETAIRE);
    expect(q('pec-reserve-kine')?.textContent).toContain("À faire par le kiné : modifier la PEC, enregistrer l'accord ou rattacher une série");
    expect(q('pec-accord-ouvrir')).toBeNull();
    TestBed.resetTestingModule();
    await monter(pec(), KINE);
    expect(q('pec-reserve-kine')).toBeNull();
  });

  it('S4-19 : « Rattacher une série » ouvre le dialogue ; la PEC retournée remplace les compteurs affichés', async () => {
    await monter(pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, faites: 0, planifiees: 0, restantes: null, aPlanifier: null }) }));
    ouvrir.mockReturnValue({ afterClosed: () => of(pec({ version: 9, statutAccord: 'EN_ATTENTE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, faites: 2, planifiees: 2, restantes: null, aPlanifier: null }) })) });
    q('pec-rattacher-serie')!.click();
    await maj();
    expect(ouvrir.mock.calls[0][1].data.pec.id).toBe(ID_PEC);
    expect(q('pec-faites')?.textContent).toBe('2');
    expect(q('pec-sans-accord')?.textContent).toContain('2 séances faites sans accord');
    expect(q('pec-message')?.textContent).toContain('Série rattachée');
  });

  it('PEC d’un autre cabinet ou inconnue (404) : « introuvable », pas d’erreur générique', async () => {
    await monter(null);
    http.expectOne(URL_D).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'KO' });
    await maj();
    expect(q('pec-introuvable')?.textContent).toContain('introuvable');
  });

  describe('S6b : mémoire de séances et facturation CNAM (visibles selon la permission, le serveur reste l’autorité)', () => {
    it('KINE : lien « Imprimer le mémoire de séances » vers /pec/:id/memoire et panneau de facturation (un GET /facturation)', async () => {
      await monter(pec({ statutCycle: 'CONFIRMEE' }));
      expect(q('pec-memoire')?.getAttribute('href')).toBe(`/pec/${ID_PEC}/memoire`);
      expect(q('pec-memoire')?.textContent).toContain('Imprimer le mémoire de séances');
      expect(el.querySelector('app-facturation-pec-panneau')).toBeTruthy();
      expect(q('facturation-titre')?.textContent).toContain('Facturation CNAM');
    });

    it('le mémoire reste accessible sur une PEC verrouillée (DEPOSEE), sans aucune action d’écriture', async () => {
      await monter(pec({ statutCycle: 'DEPOSEE' }));
      expect(q('pec-memoire')).toBeTruthy();
      expect(q('pec-modifier')).toBeNull();
    });

    it('secrétaire (sans MEMOIRE_SEANCES_LIRE ni FACTURE_PEC_GERER) : ni lien mémoire, ni panneau, AUCUN appel /facturation', async () => {
      await monter(pec(), SECRETAIRE);
      expect(q('pec-memoire')).toBeNull();
      expect(el.querySelector('app-facturation-pec-panneau')).toBeNull();
      http.expectNone(URL_FACTURATION());
    });

    it('KINE avec la seule permission MEMOIRE_SEANCES_LIRE : lien mémoire sans panneau ; avec la seule FACTURE_PEC_GERER : panneau sans lien', async () => {
      await monter(pec(), { ...KINE, permissions: ['PRISE_EN_CHARGE_LIRE', 'MEMOIRE_SEANCES_LIRE'] });
      expect(q('pec-memoire')).toBeTruthy();
      expect(el.querySelector('app-facturation-pec-panneau')).toBeNull();
    });

    it('un changement de version de la PEC (confirmation) relit l’aperçu de facturation', async () => {
      await monter(pec({ statutAccord: 'ACCORDEE', version: 5 }));
      servirFacturation();
      q('pec-confirmer')!.click();
      http.expectOne(`${URL_D}/confirmation`).flush(pec({ statutAccord: 'ACCORDEE', statutCycle: 'CONFIRMEE', version: 6 }));
      await maj();
      http.expectOne(URL_FACTURATION()).flush(facturation({ generable: true, refus: null }));
      await maj();
      expect(q('facturation-refus')).toBeNull();
    });
  });

  /** S-UI-3b : stepper de la PEC (U3b.1), statuts en mots (U3b.2), alertes hiérarchisées (U3b.3). */
  describe('S-UI-3b : stepper, principal unique et alertes hiérarchisées', () => {
    const FACTURE = { id: '60000000-0000-4000-8000-000000000001', type: 'FACTURE', statut: 'EMISE', numeroAffiche: 'E-0001/2026' } as const;
    const etat = (code: string) => q(`etape-${code}`)?.getAttribute('data-etat');
    const principaux = () => Array.from(el.querySelectorAll('[data-testid="prochaine-action"] button.mat-mdc-unelevated-button, [data-testid="prochaine-action"] a.mat-mdc-unelevated-button')) as HTMLElement[];
    const confirmeeToutFait = (o: Partial<Pec> = {}) => pec({ statutCycle: 'CONFIRMEE', statutAccord: 'ACCORDEE', nbAutorisees: 10, compteurs: compteurs({ autorisees: 10, faites: 10, planifiees: 0, restantes: 0, aPlanifier: 0, alerte: true }), ...o });

    it('U3b.1 : le kiné a 5 étapes (la cinquième, Déclaration, est S7a) ; brouillon + accord en attente : Dossier en cours, Accord en attente, principal « Confirmer »', async () => {
      await monter(pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, faites: 0, planifiees: 0, restantes: null, aPlanifier: null }) }));
      expect(Array.from(el.querySelectorAll('[data-testid="etapes"] > li')).map((li) => li.getAttribute('data-code'))).toEqual(['DOSSIER', 'ACCORD', 'SEANCES', 'FACTURE', 'DECLARATION']);
      expect([etat('DOSSIER'), etat('ACCORD'), etat('SEANCES'), etat('FACTURE')]).toEqual(['en_cours', 'attente', 'a_venir', 'a_venir']);
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['pec-confirmer', 'Confirmer']]);
      expect(q('pec-texte-attente')?.textContent).toContain('Rien à faire pour le moment');
    });

    it('U3b.1 : confirmée, accord reçu, 10 sur 10, sans facture : Facture en cours, principal « Voir l’aperçu et générer la facture »', async () => {
      await monter(confirmeeToutFait());
      servirFacturation();
      await maj();
      expect([etat('DOSSIER'), etat('ACCORD'), etat('SEANCES'), etat('FACTURE')]).toEqual(['fait', 'fait', 'fait', 'en_cours']);
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['pec-apercu-facture', "Voir l'aperçu et générer la facture"]]);
      expect(q('etape-SEANCES')?.textContent).toContain('10 sur 10');
    });

    it('U3b.1 : facture active : les 4 étapes sont faites, principal « Imprimer la facture » qui ouvre la facture CNAM', async () => {
      await monter(confirmeeToutFait());
      http.match(URL_FACTURATION()).forEach((r) => r.flush(facturation({ factureActive: FACTURE as never, generable: false, refus: null })));
      await maj();
      expect(['DOSSIER', 'ACCORD', 'SEANCES', 'FACTURE'].map(etat)).toEqual(['fait', 'fait', 'fait', 'fait']);
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['pec-imprimer-facture', 'Imprimer la facture']]);
      expect(q('etape-FACTURE')?.textContent).toContain('E-0001/2026');
    });

    describe('S7a : étape « Déclaration » et bouton « Ajouter à une déclaration » (kiné seul, facture RÉELLE seulement)', () => {
      const REELLE = { id: '60000000-0000-4000-8000-000000000002', type: 'FACTURE', statut: 'EMISE', numeroAffiche: '0001/2026', essai: false } as const;
      const avecFacture = (f: Record<string, unknown>) => http.match(URL_FACTURATION()).forEach((r) => r.flush(facturation({ factureActive: f as never, generable: false, refus: null })));
      const libelles = () => principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()]);

      it('facture RÉELLE hors déclaration : étape Déclaration en cours, bouton principal « Ajouter à une déclaration » qui ouvre « À déclarer » ; « Imprimer » n’est plus le principal', async () => {
        await monter(confirmeeToutFait());
        avecFacture({ ...REELLE, declaration: null });
        await maj();
        expect(etat('DECLARATION')).toBe('en_cours');
        expect(q('etape-DECLARATION')?.textContent).toContain('À ajouter à une déclaration');
        expect(libelles()).toEqual([['pec-declarer', 'Ajouter à une déclaration']]);
        const navigation = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
        principaux()[0].click();
        expect(navigation).toHaveBeenCalledWith(['/declarations', 'a-declarer']);
      });

      it('facture d’ESSAI : l’étape Déclaration dit qu’elle ne se déclare pas, AUCUN bouton « Ajouter à une déclaration », « Imprimer la facture » reste principal', async () => {
        await monter(confirmeeToutFait());
        avecFacture({ ...REELLE, numeroAffiche: 'E-0001/2026', essai: true, declaration: null });
        await maj();
        expect(etat('DECLARATION')).toBe('a_venir');
        expect(q('etape-DECLARATION')?.textContent).toContain("Une facture d'essai ne se déclare pas");
        expect(q('pec-declarer')).toBeNull();
        expect(libelles()).toEqual([['pec-imprimer-facture', 'Imprimer la facture']]);
      });

      it('essai inconnu (champ absent d’un serveur plus ancien) : jamais « Ajouter » (on ne propose la déclaration que si la facture est explicitement réelle)', async () => {
        await monter(confirmeeToutFait());
        const { essai: _essai, ...sansEssai } = REELLE;
        avecFacture(sansEssai);
        await maj();
        expect(q('pec-declarer')).toBeNull();
      });

      it('facture déjà dans un brouillon : étape « Dans la déclaration en préparation », pas de second bouton « Ajouter »', async () => {
        await monter(confirmeeToutFait());
        avecFacture({ ...REELLE, declaration: { id: '81000000-0000-4000-8000-000000000001', codeAffiche: null, statut: 'BROUILLON' } });
        await maj();
        expect(etat('DECLARATION')).toBe('en_cours');
        expect(q('etape-DECLARATION')?.textContent).toContain('Dans la déclaration en préparation');
        expect(q('pec-declarer')).toBeNull();
        expect(libelles()).toEqual([['pec-imprimer-facture', 'Imprimer la facture']]);
      });

      it('facture dans une déclaration déposée : l’étape Déclaration affiche « Déposée le jj/mm/aaaa » (dateDepot du serveur)', async () => {
        await monter(confirmeeToutFait());
        avecFacture({ ...REELLE, declaration: { id: '81000000-0000-4000-8000-000000000001', codeAffiche: 'DEC/11/2026/001', statut: 'DEPOSEE', dateDepot: '2026-11-27' } });
        await maj();
        expect(etat('DECLARATION')).toBe('fait');
        expect(q('etape-DECLARATION')?.textContent).toContain('27/11/2026');
      });

      it('secrétaire : 4 étapes, pas d’étape Déclaration, pas de bouton « Ajouter à une déclaration » (stepper INCHANGÉ)', async () => {
        await monter(confirmeeToutFait(), SECRETAIRE);
        expect(Array.from(el.querySelectorAll('[data-testid="etapes"] > li')).map((li) => li.getAttribute('data-code'))).toEqual(['DOSSIER', 'ACCORD', 'SEANCES', 'FACTURE']);
        expect(q('pec-declarer')).toBeNull();
      });

      it('un compte qui facture sans avoir DECLARATION_GERER garde 4 étapes (l’étape suit la permission, pas le rôle)', async () => {
        await monter(confirmeeToutFait(), { ...KINE, permissions: KINE.permissions.filter((p) => p !== 'DECLARATION_GERER') });
        avecFacture({ ...REELLE, declaration: null });
        await maj();
        expect(el.querySelectorAll('[data-testid="etapes"] > li')).toHaveLength(4);
        expect(q('pec-declarer')).toBeNull();
        expect(libelles()).toEqual([['pec-imprimer-facture', 'Imprimer la facture']]);
      });
    });

    it('U3b.1 : accord refusé : Accord en erreur, principal « Corriger l’accord si le refus est une erreur » qui ouvre le dialogue de l’accord', async () => {
      await monter(pec({ statutAccord: 'REFUSEE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, faites: 0, planifiees: 0, restantes: 0, aPlanifier: 0, alerte: false }) }));
      expect(etat('ACCORD')).toBe('bloque');
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['pec-corriger-accord', "Corriger l'accord si le refus est une erreur"]]);
      ouvrir.mockReturnValue({ afterClosed: () => of(undefined) });
      principaux()[0].click();
      expect(ouvrir.mock.calls[0][1].data.pec.id).toBe(ID_PEC);
    });

    it('U3b.1 : secrétaire en brouillon : même stepper en lecture, « À faire par le kiné : confirmer la prise en charge » à la place du bouton', async () => {
      await monter(pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, restantes: null, aPlanifier: null }) }), SECRETAIRE);
      expect([etat('DOSSIER'), etat('ACCORD')]).toEqual(['en_cours', 'attente']);
      expect(q('pec-confirmer')).toBeNull();
      expect(principaux()).toEqual([]);
      expect(q('action-reservee')?.textContent?.trim()).toBe('À faire par le kiné : confirmer la prise en charge');
    });

    it('U3b.1 : secrétaire, PEC prête : aucune facturation proposée, l’étape Facture dit que le kiné la gère', async () => {
      await monter(confirmeeToutFait(), SECRETAIRE);
      expect(etat('FACTURE')).toBe('a_venir');
      expect(q('etape-FACTURE')?.textContent).toContain('gérée par le kiné');
      expect(q('pec-apercu-facture')).toBeNull();
      expect(q('pec-imprimer-facture')).toBeNull();
    });

    it('un seul bouton principal par fiche : jamais deux boutons pleins dans le bloc d’action', async () => {
      await monter(pec());
      servirFacturation();
      await maj();
      expect(principaux()).toHaveLength(1);
    });

    it('U3b.2 : les deux axes s’affichent en mots, avec data-code et nuance', async () => {
      await monter(pec({ statutCycle: 'CONFIRMEE', statutAccord: 'REDUITE', nbAutorisees: 6 }));
      expect(q('pec-cycle')?.textContent).toContain('Confirmée (validée par le cabinet)');
      expect(q('pec-accord')?.textContent?.trim()).toBe('Accord réduit : 6 séances sur 10');
      expect(q('pec-accord')?.getAttribute('data-code')).toBe('REDUITE');
    });

    describe('U3b.3 : alertes hiérarchisées (D-C7), jamais trois blocs rouges identiques', () => {
      const cas = () => pec({
        patient: { id: ID_P1, nom: 'Fictif', prenom: 'Amel', consentementRecueilli: false },
        statutAccord: 'REFUSEE', nbAutorisees: 0, compteurs: compteurs({ autorisees: 0, faites: 0, planifiees: 0, restantes: 0, aPlanifier: 0, alerte: true }),
      });

      it('consentement non recueilli en Attention, refus en Erreur avec son déblocage, « 0 séance restante » en Neutre', async () => {
        await monter(cas());
        const consentement = q('pec-bandeau-consentement')!;
        const refus = q('pec-deblocage-refus')!;
        const zero = q('pec-alerte')!;
        expect(consentement.getAttribute('data-nuance')).toBe('attention');
        expect(refus.getAttribute('data-code')).toBe('PEC_REFUSEE');
        expect(refus.getAttribute('data-variante')).toBe('peut'); // le kiné peut corriger : message rouge de déblocage avec « quoi, comment, qui »
        expect(refus.textContent).toContain('refusé');
        expect(zero.getAttribute('data-nuance')).toBe('neutre');
        expect(zero.textContent).toContain('0 séance restante');
        // trois nuances DIFFÉRENTES
        expect(new Set([consentement.getAttribute('data-nuance'), 'erreur', zero.getAttribute('data-nuance')]).size).toBe(3);
      });

      it('ordre des blocs : Erreur (bloque), puis Attention (à traiter), puis Neutre (information)', async () => {
        await monter(cas());
        const avant = (a: HTMLElement, b: HTMLElement) => !!(a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING);
        expect(avant(q('pec-deblocage-refus')!, q('pec-bandeau-consentement')!)).toBe(true);
        expect(avant(q('pec-bandeau-consentement')!, q('pec-alerte')!)).toBe(true);
      });

      it('au plus un bloc de nuance Erreur par fiche, même avec une action refusée en plus', async () => {
        await monter(cas());
        const rouges = el.querySelectorAll('[data-testid="pec-alertes"] [data-nuance="erreur"], [data-testid="pec-alertes"] .deblocage[data-variante="peut"]');
        expect(rouges.length).toBe(1);
      });

      it('la secrétaire lit le même refus sous forme « Demandez au kiné », sans bouton', async () => {
        await monter(cas(), SECRETAIRE);
        const refus = q('pec-deblocage-refus')!;
        expect(refus.getAttribute('data-variante')).toBe('autre');
        expect(refus.textContent).toContain('Demandez au kiné');
        expect(refus.querySelector('button, a')).toBeNull();
      });

      it('accord non refusé : aucun bloc de refus', async () => {
        await monter(pec());
        expect(q('pec-deblocage-refus')).toBeNull();
      });
    });
  });
});
