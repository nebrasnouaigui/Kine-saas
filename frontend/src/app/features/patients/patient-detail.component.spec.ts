import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { KINE, LECTEUR, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { CONSENTEMENT, ID_P1, patient } from '../../testing/patients.fixtures';
import { resumePec } from '../../testing/pec.fixtures';
import { compteurs } from '../../testing/pec.fixtures';
import { Moi } from '../../core/api/models';
import { Patient } from '../../core/api/patient.models';
import { PatientDetailComponent } from './patient-detail.component';

const URL_P = `/api/v1/patients/${ID_P1}`;
const URL_SOLDE = `${URL_P}/solde`;

describe('PatientDetailComponent', () => {
  let fixture: ComponentFixture<PatientDetailComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const dialogOpen = vi.fn();
  let pecs: unknown[] = [];
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  async function monter(p: Patient | null, moi: Moi = SECRETAIRE, avecTraductions = false, listePec: unknown[] = []) {
    dialogOpen.mockReset();
    pecs = listePec;
    await TestBed.configureTestingModule({
      imports: [PatientDetailComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    if (avecTraductions) chargerTraductionsFr();
    fixture = TestBed.createComponent(PatientDetailComponent);
    fixture.componentRef.setInput('id', ID_P1);
    el = fixture.nativeElement;
    await fixture.whenStable();
    if (p) {
      http.expectOne(URL_P).flush(p);
      await maj();
      // S4 : la liste des PEC du patient se charge avec la fiche (page vide = patient hors CNAM).
      http.match((r) => r.url === '/api/v1/pec').forEach((r) => r.flush({ content: pecs, page: 0, size: 100, totalElements: pecs.length }));
      // S6a T7 : le panneau « montant non payé » se charge avec la fiche pour qui a ENCAISSER.
      http.match(URL_SOLDE).forEach((r) => r.flush({ totalNonPayeMillimes: 5000, encaissementsImpayes: 1, seancesAEncaisser: 0, encaissementsARegulariser: 0 }));
    }
    await maj();
  }
  afterEach(() => http.verify());

  it('S6a T7 : le panneau « montant non payé » est visible avec ENCAISSER (secrétaire, kiné), absent sans (lecteur, aucun appel)', async () => {
    await monter(patient());
    expect(q('solde-panneau')).toBeTruthy();
    expect(q('solde-total')?.textContent).toContain('5,000');
    TestBed.resetTestingModule();
    await monter(patient(), KINE);
    expect(q('solde-panneau')).toBeTruthy();
    TestBed.resetTestingModule();
    await monter(patient(), LECTEUR);
    expect(q('solde-panneau')).toBeNull();
  });

  it('affiche l’identité, la pièce, la clinique et le consentement recueilli (version brouillon signalée)', async () => {
    await monter(patient({ adresse: 'Rue Imaginaire' }));
    expect(q('detail-nom')?.textContent).toContain('Amel Fictif');
    expect(q('detail-dateNaissance')?.textContent).toContain('03/02/1990');
    expect(q('detail-piece')?.textContent).toContain('00000001');
    expect(q('detail-pathologie')?.textContent).toContain('lombalgie');
    expect(q('consentement-etat')?.textContent).toContain('consentement.recueilli');
    expect(q('consentement-brouillon-badge')).toBeTruthy();
    expect(q('bandeau-consentement')).toBeNull();
    expect(q('bandeau-incomplete')).toBeNull();
  });

  it('S4 : la fiche montre les PEC du patient ; sans PEC, seul « Créer une PEC » (kiné) apparaît, sans compteur ni alerte', async () => {
    await monter(patient(), KINE, true);
    expect(q('pec-aucune')).toBeTruthy();
    expect(q('pec-creer')).toBeTruthy();
    expect(q('pec-compteurs')).toBeNull();
    expect(q('pec-alerte')).toBeNull();
  });

  it('S4 : la secrétaire voit les PEC sans « Créer une PEC » ; sans permission PEC, la section est absente', async () => {
    await monter(patient(), SECRETAIRE, true);
    expect(q('pec-liste')).toBeTruthy();
    expect(q('pec-creer')).toBeNull();
    TestBed.resetTestingModule();
    await monter(patient(), LECTEUR, true);
    expect(q('pec-liste')).toBeNull();
  });

  it('S2-4 : bandeau « consentement non recueilli » ; enregistrer le consentement le fait disparaître', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: null }));
    expect(q('bandeau-consentement')?.textContent).toContain('consentement.nonRecueilli');
    dialogOpen.mockReturnValue({ afterClosed: () => of(CONSENTEMENT) });
    q<HTMLButtonElement>('consentement-donner')!.click();
    await maj();
    expect(dialogOpen.mock.calls[0][1].data).toEqual({ patientId: ID_P1, mode: 'donner' });
    expect(q('bandeau-consentement')).toBeNull();
    expect(q('consentement-retirer')).toBeTruthy();
    expect(q('detail-message')?.textContent).toContain('consentement.messageEnregistre');
  });

  it('retirer le consentement ramène le bandeau (S2-4, après retrait)', async () => {
    await monter(patient());
    dialogOpen.mockReturnValue({ afterClosed: () => of(true) });
    q<HTMLButtonElement>('consentement-retirer')!.click();
    await maj();
    // la date de retrait vient du serveur (pas de l'horloge du navigateur) : la fiche est rechargée
    http.expectOne(URL_P).flush(patient({ consentementRecueilli: false, consentement: { ...CONSENTEMENT, retireLe: '2026-11-12T10:00:00Z' } }));
    await maj();
    expect(dialogOpen.mock.calls[0][1].data.mode).toBe('retirer');
    expect(q('bandeau-consentement')).toBeTruthy();
    expect(q('consentement-donner')).toBeTruthy();
    expect(q('consentement-etat')?.textContent).toContain('consentement.retire');
    expect(q('consentement-donner')?.textContent).toContain('consentement.donnerNouveau');
    expect(q('detail-message')?.textContent).toContain('consentement.messageRetire');
  });

  it('409 CONSENTEMENT_DEJA_ACTIF (dialogue fermé en DEJA_ACTIF) : fiche rechargée et message affiché', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: null }));
    dialogOpen.mockReturnValue({ afterClosed: () => of('DEJA_ACTIF') });
    q<HTMLButtonElement>('consentement-donner')!.click();
    await maj();
    http.expectOne(URL_P).flush(patient());
    await maj();
    expect(q('bandeau-consentement')).toBeNull();
    expect(q('consentement-donner')).toBeNull();
    expect(q('detail-message')?.textContent).toContain('consentement.dejaActif');
  });

  it('m-6 : le téléphone est affiché en sens gauche-droite (dir="ltr")', async () => {
    await monter(patient());
    expect(q('detail-telephone')?.getAttribute('dir')).toBe('ltr');
  });

  it('consentement courant : bouton « donner » masqué', async () => {
    await monter(patient());
    expect(q('consentement-donner')).toBeNull();
  });

  it('annuler le dialogue de consentement ne change rien', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: null }));
    dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
    q<HTMLButtonElement>('consentement-donner')!.click();
    await maj();
    expect(q('bandeau-consentement')).toBeTruthy();
  });

  it('consentement retiré (renvoyé avec retireLe) : état « retiré » et bandeau', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: { ...CONSENTEMENT, retireLe: '2026-11-12T10:00:00Z' } }));
    expect(q('bandeau-consentement')).toBeTruthy();
    expect(q('consentement-etat')?.textContent).toContain('consentement.retire');
    expect(q('consentement-etat')?.textContent).not.toContain('nonRecueilli');
    expect(q('consentement-donner')?.textContent).toContain('consentement.donnerNouveau');
  });

  it('jamais recueilli : état « non recueilli », bouton « donner » standard', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: null }));
    expect(q('consentement-etat')?.textContent).toContain('consentement.nonRecueilli');
    expect(q('consentement-donner')?.textContent).toContain('consentement.donner.recueillir');
  });

  it('S2-14 : bandeau « fiche incomplète » listant les champs manquants du serveur (valeur inconnue tolérée)', async () => {
    await monter(patient({ champsManquants: ['PIECE_IDENTITE', 'PRESCRIPTEUR_OU_PATHOLOGIE', 'CHAMP_FUTUR'] }), SECRETAIRE, true);
    const champs = Array.from(el.querySelectorAll('[data-testid="champ-manquant"]')).map((e) => e.textContent?.trim());
    expect(champs).toEqual(["Pièce d'identité", 'Médecin prescripteur ou pathologie', 'CHAMP_FUTUR']);
  });

  it('S2-11 : patient hors CNAM, aucun bloc ni message CNAM', async () => {
    await monter(patient({ numeroAffiliation: null, typeAssure: null }));
    expect(q('detail-cnam')).toBeNull();
    expect(el.textContent).not.toContain('patient.affiliationParDefaut');
  });

  it('S2-8 : avec affiliation, libellé « par défaut » et type d’assuré affichés', async () => {
    await monter(patient({ numeroAffiliation: '99000001', typeAssure: 'AYANT_DROIT' }));
    expect(q('detail-cnam')?.textContent).toContain('patient.affiliationParDefaut');
    expect(q('detail-affiliation')?.textContent).toContain('99000001');
    expect(q('detail-typeAssure')?.textContent).toContain('patient.typeAssure.AYANT_DROIT');
  });

  it('secrétaire : modifier et consentement oui ; journal du dossier non (AUDIT_LIRE)', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: null }), SECRETAIRE);
    expect(q('detail-modifier')).toBeTruthy();
    expect(q('consentement-donner')).toBeTruthy();
    expect(q('detail-journal')).toBeNull();
  });

  it('kiné : lien « qui a consulté ce dossier » vers le journal filtré par patient', async () => {
    await monter(patient(), KINE);
    expect(q<HTMLAnchorElement>('detail-journal')?.getAttribute('href')).toBe(`/audit?patientId=${ID_P1}`);
  });

  it('lecture seule : ni modifier ni boutons de consentement', async () => {
    await monter(patient({ consentementRecueilli: false, consentement: null }), LECTEUR);
    expect(q('detail-modifier')).toBeNull();
    expect(q('consentement-donner')).toBeNull();
    expect(q('bandeau-consentement')).toBeTruthy(); // le bandeau reste visible
  });

  describe('S-UI-2 (U2.8) : en-tête, statuts en mots et UNE prochaine action', () => {
    const principal = () => Array.from(el.querySelectorAll('[data-testid="prochaine-action"] button.mat-mdc-unelevated-button')).map((b) => b.getAttribute('data-testid'));
    const CNAM = { numeroAffiliation: '99000001', typeAssure: 'ASSURE_PRINCIPAL' } as const;

    it('l’en-tête montre « Prénom Nom » et le consentement en mots (badge avec icône)', async () => {
      await monter(patient(), KINE, true);
      expect(q('detail-nom')?.textContent?.trim()).toBe('Amel Fictif');
      const badge = q('detail-consentement-statut')!;
      expect(badge.textContent).toContain('Consentement recueilli');
      expect(badge.querySelector('app-icone svg')).not.toBeNull();
    });

    it('consentement non recueilli : badge Attention + principal « Recueillir le consentement » (même testid consentement-donner)', async () => {
      await monter(patient({ consentementRecueilli: false, consentement: null, ...CNAM }), KINE, true);
      expect(q('detail-consentement-statut')?.textContent).toContain('Consentement non recueilli');
      expect(principal()).toEqual(['consentement-donner']);
      expect(q('consentement-donner')?.textContent?.trim()).toBe('Recueillir le consentement');
    });

    it('consentement recueilli, patient CNAM sans PEC : « Créer la prise en charge »', async () => {
      await monter(patient({ ...CNAM }), KINE, true);
      expect(principal()).toEqual(['detail-creer-pec']);
      expect(q('detail-creer-pec')?.textContent?.trim()).toBe('Créer la prise en charge');
    });

    it('même situation en secrétaire : « À faire par le kiné : créer la prise en charge », aucun bouton principal', async () => {
      await monter(patient({ ...CNAM }), SECRETAIRE, true);
      expect(principal()).toEqual([]);
      expect(q('prochaine-action')?.textContent).toContain('À faire par le kiné : créer la prise en charge');
      expect(q('detail-creer-pec')).toBeNull();
    });

    it('patient hors CNAM (aucune assurance déclarée), sans série connue : « Planifier une série » (même testid detail-nouvelle-serie)', async () => {
      await monter(patient(), SECRETAIRE, true);
      expect(principal()).toEqual(['detail-nouvelle-serie']);
      expect(el.querySelectorAll('[data-testid="detail-nouvelle-serie"]')).toHaveLength(1);
    });

    it('PEC avec des séances déjà planifiées : « Ouvrir l’agenda »', async () => {
      await monter(patient({ ...CNAM }), KINE, true, [resumePec({ compteurs: compteurs({ planifiees: 3 }) })]);
      expect(principal()).toEqual(['detail-ouvrir-agenda']);
      expect(q('detail-ouvrir-agenda')?.textContent?.trim()).toBe("Ouvrir l'agenda");
    });

    it('PEC sans séance planifiée : « Planifier une série »', async () => {
      await monter(patient({ ...CNAM }), KINE, true, [resumePec({ compteurs: compteurs({ planifiees: 0 }) })]);
      expect(principal()).toEqual(['detail-nouvelle-serie']);
    });

    it('les autres actions restent là avec leurs data-testid (modifier, journal) ; jamais deux boutons principaux', async () => {
      await monter(patient({ ...CNAM }), KINE, true, [resumePec({ compteurs: compteurs({ planifiees: 3 }) })]);
      expect(q('detail-modifier')).not.toBeNull();
      expect(q('detail-nouvelle-serie')).not.toBeNull();
      expect(q('detail-journal')).not.toBeNull();
      expect(el.querySelectorAll('button.mat-mdc-unelevated-button[data-testid="consentement-donner"], [data-testid="prochaine-action"] button.mat-mdc-unelevated-button')).toHaveLength(1);
    });

    it('la liste des PEC montre l’aide « PEC » (prise en charge CNAM) à côté du terme', async () => {
      await monter(patient(), KINE, true);
      // S-UI-4a : le terme était « PEC » (clé de glossaire inexistante : le bouton s'appelait « Aide : glossaire.PEC.libelle ») ; c'est « pec ».
      expect(q('aide-pec')).not.toBeNull();
      expect(q('aide-pec')?.getAttribute('aria-label')).toBe('Aide : PEC');
    });

    it('patient sans PEC : état vide qui explique la situation (jamais un message CNAM pour un patient hors CNAM)', async () => {
      await monter(patient(), KINE, true);
      expect(q('pec-aucune')?.textContent).toContain('Aucune prise en charge');
      expect(q('pec-aucune')?.getAttribute('data-code')).toBe('PEC_PATIENT');
      expect(q('pec-aucune')?.querySelector('button')).toBeNull(); // l'action principale de la fiche suffit (un seul bouton principal)
    });
  });

  it('404 : écran « introuvable » identique à un identifiant inexistant', async () => {
    await monter(null);
    http.expectOne(URL_P).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
    await maj();
    expect(q('patient-introuvable')?.textContent).toContain('error.RESSOURCE_INTROUVABLE');
    expect(q('detail-nom')).toBeNull();
  });

  it('erreur serveur : message et bouton réessayer', async () => {
    await monter(null);
    http.expectOne(URL_P).flush({ status: 500, code: 'ERREUR_INTERNE' }, { status: 500, statusText: 'Server Error' });
    await maj();
    expect(q('detail-erreur')?.textContent).toContain('error.UNKNOWN');
    q<HTMLButtonElement>('detail-reessayer')!.click();
    await fixture.whenStable();
    http.expectOne(URL_P).flush(patient());
    await maj();
    http.match((r) => r.url === '/api/v1/pec').forEach((r) => r.flush({ content: [], page: 0, size: 100, totalElements: 0 }));
    http.match(URL_SOLDE).forEach((r) => r.flush({ totalNonPayeMillimes: 0, encaissementsImpayes: 0, seancesAEncaisser: 0, encaissementsARegulariser: 0 }));
    expect(q('detail-nom')).toBeTruthy();
  });

  it('chargement : barre de progression puis contenu', async () => {
    await monter(null);
    fixture.detectChanges();
    expect(q('detail-chargement')).toBeTruthy();
    http.expectOne(URL_P).flush(patient());
    await maj();
    http.match((r) => r.url === '/api/v1/pec').forEach((r) => r.flush({ content: [], page: 0, size: 100, totalElements: 0 }));
    http.match(URL_SOLDE).forEach((r) => r.flush({ totalNonPayeMillimes: 0, encaissementsImpayes: 0, seancesAEncaisser: 0, encaissementsARegulariser: 0 }));
    expect(q('detail-chargement')).toBeNull();
    expect(el.querySelector('main')).toBeNull();
  });
});
