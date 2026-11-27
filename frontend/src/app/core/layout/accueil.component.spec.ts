import { TestBed } from '@angular/core/testing';
import { HttpTestingController, TestRequest } from '@angular/common/http/testing';
import { vi } from 'vitest';
import { RendezVous } from '../api/agenda.models';
import { Moi } from '../api/models';
import { CabinetStore } from '../cabinet/cabinet.store';
import { KINE, LECTEUR, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { AccueilComponent } from './accueil.component';

const rdv = (id: string, debutUtc: string, statut: string, prenom = 'Camille', nom = 'Aubrac'): RendezVous => ({
  id,
  patient: { id: `p-${id}`, nom, prenom, consentementRecueilli: true },
  praticien: { id: 'u1', nom: 'Marchetti', prenom: 'Léa' },
  debut: debutUtc,
  fin: debutUtc,
  dureeMinutes: 30,
  statut,
  horsAccord: false,
  version: 1,
});

/** T15, U1a.7 : accueil (route /accueil). Données inventées. Aucune route d'API nouvelle : la lecture d'agenda existante du jour du cabinet. */
describe('AccueilComponent (U1a.7)', () => {
  let http: HttpTestingController;

  async function monter(moi: Moi, instant = '2026-11-26T08:00:00Z') {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(instant));
    await TestBed.configureTestingModule({ imports: [AccueilComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    const f = TestBed.createComponent(AccueilComponent);
    f.detectChanges();
    return f;
  }
  const agendaDuJour = (): TestRequest => http.expectOne((r) => r.url === '/api/v1/rendez-vous');
  const q = (f: { nativeElement: HTMLElement }, id: string) => f.nativeElement.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
  const tous = (f: { nativeElement: HTMLElement }, prefixe: string) => [...f.nativeElement.querySelectorAll(`[data-testid^="${prefixe}"]`)];
  afterEach(() => vi.useRealTimers());

  it('titre stable accueil-titre : « Bonjour <prénom> »', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([]);
    await f.whenStable();
    f.detectChanges();
    expect(q(f, 'accueil-titre')?.textContent?.trim()).toBe('Bonjour Kine');
  });

  it('sans prénom, le nom sert de repli', async () => {
    const f = await monter({ ...KINE, prenom: null as unknown as string });
    agendaDuJour().flush([]);
    f.detectChanges();
    expect(q(f, 'accueil-titre')?.textContent?.trim()).toBe('Bonjour Demo');
  });

  it('lit l’agenda existant pour le jour DU CABINET (fuseau du cabinet, pas celui du navigateur)', async () => {
    const f = await monter(KINE, '2026-11-25T23:00:00Z'); // Tunis (UTC+1) : déjà le 26
    const r = agendaDuJour();
    expect(r.request.params.get('from')).toBe('2026-11-26');
    expect(r.request.params.get('to')).toBe('2026-11-26');
    r.flush([]);
    f.detectChanges();
    expect(q(f, 'accueil-date')?.textContent?.trim()).toBe('jeudi 26 novembre');
  });

  it('la date et la requête suivent le fuseau du cabinet quand il se charge ensuite (E-7)', async () => {
    const f = await monter(KINE, '2026-11-25T23:00:00Z');
    agendaDuJour().flush([]);
    TestBed.inject(CabinetStore).appliquer({ fuseau: 'America/Los_Angeles', dureeSeanceDefautMinutes: 30 }); // le 25 à 15 h
    f.detectChanges();
    const r = agendaDuJour();
    expect(r.request.params.get('from')).toBe('2026-11-25');
    r.flush([]);
    f.detectChanges();
    expect(q(f, 'accueil-date')?.textContent?.trim()).toBe('mercredi 25 novembre');
  });

  it('liste les séances du jour : heure (fuseau du cabinet), patient « Prénom Nom », statut en mots, lien vers l’agenda', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([rdv('r1', '2026-11-26T08:00:00Z', 'PLANIFIE'), rdv('r2', '2026-11-26T08:45:00Z', 'EFFECTUE', 'Noé', 'Delorme')]);
    f.detectChanges();
    const premiere = q(f, 'accueil-seance-r1')!;
    expect(premiere.textContent).toContain('09:00');
    expect(premiere.textContent).toContain('Camille Aubrac');
    expect(premiere.textContent).toContain('Prévue');
    expect(q(f, 'accueil-statut-r1')?.getAttribute('data-code')).toBe('PLANIFIE');
    expect(q(f, 'accueil-seance-r2')!.textContent).toContain('Noé Delorme');
    expect(q(f, 'accueil-seance-r2')!.textContent).toContain('Faite');
    expect(q(f, 'accueil-seance-lien-r1')?.getAttribute('href')).toBe('/agenda');
    expect(q(f, 'accueil-vide')).toBeNull();
  });

  it('le statut porte un mot ET une icône (la couleur ne suffit jamais)', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([rdv('r1', '2026-11-26T08:00:00Z', 'ABSENT')]);
    f.detectChanges();
    const s = q(f, 'accueil-statut-r1')!;
    expect(s.textContent?.trim()).toBe('Patient absent');
    expect(s.querySelector('svg[aria-hidden="true"]')).toBeTruthy();
  });

  it('5 séances au plus, triées par heure, puis un lien vers toutes les séances', async () => {
    const f = await monter(KINE);
    const sept = Array.from({ length: 7 }, (_, i) => rdv(`s${6 - i}`, `2026-11-26T0${8 + (i % 2)}:${10 + i}:00Z`, 'PLANIFIE'));
    agendaDuJour().flush(sept);
    f.detectChanges();
    const ids = tous(f, 'accueil-seance-s').filter((e) => !e.getAttribute('data-testid')!.startsWith('accueil-seance-lien-')).map((e) => e.getAttribute('data-testid'));
    expect(ids.length).toBe(5);
    expect(q(f, 'accueil-voir-tout')?.getAttribute('href')).toBe('/agenda');
    const heures = ids.map((id) => q(f, id!)!.textContent!.match(/\d\d:\d\d/)![0]);
    expect(heures).toEqual([...heures].sort());
  });

  it('exactement 5 séances : pas de lien « voir tout »', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush(Array.from({ length: 5 }, (_, i) => rdv(`t${i}`, `2026-11-26T08:0${i}:00Z`, 'PLANIFIE')));
    f.detectChanges();
    expect(q(f, 'accueil-voir-tout')).toBeNull();
  });

  it('aucune séance : un texte explique la situation et propose l’action principale du rôle (planifier une séance)', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([]);
    f.detectChanges();
    expect(q(f, 'accueil-vide')?.textContent).toContain('Aucune séance aujourd');
    const action = q(f, 'accueil-vide-action')!;
    expect(action.textContent?.trim()).toBe('Planifier une séance');
    expect(action.getAttribute('href')).toBe('/agenda');
    expect(q(f, 'accueil-seances')).toBeNull();
  });

  it('un patient archivé ou indisponible reste lisible (texte de repli, jamais « undefined »)', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([rdv('r1', '2026-11-26T08:00:00Z', 'PLANIFIE', '', '')]);
    f.detectChanges();
    expect(q(f, 'accueil-seance-r1')!.textContent).toContain('patient indisponible');
    expect(q(f, 'accueil-seance-r1')!.textContent).not.toMatch(/undefined|null/);
  });

  it('échec de lecture de l’agenda : message avec « Réessayer » (la page reste utilisable), un nouvel essai relit', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush({}, { status: 500, statusText: 'x' });
    f.detectChanges();
    expect(q(f, 'accueil-erreur')).toBeTruthy();
    expect(q(f, 'raccourci-agenda')).toBeTruthy();
    q(f, 'accueil-reessayer')!.click();
    agendaDuJour().flush([]);
    f.detectChanges();
    expect(q(f, 'accueil-erreur')).toBeNull();
  });

  it('raccourcis du kiné : Nouveau patient (principal), Agenda, Caisse', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([]);
    f.detectChanges();
    expect(q(f, 'raccourci-nouveau-patient')?.getAttribute('href')).toBe('/patients/nouveau');
    expect(q(f, 'raccourci-agenda')?.getAttribute('href')).toBe('/agenda');
    expect(q(f, 'raccourci-caisse')?.getAttribute('href')).toBe('/caisse');
  });

  it('raccourcis de la secrétaire : selon ses droits (patient, agenda, caisse), jamais plus de 3', async () => {
    const f = await monter(SECRETAIRE);
    agendaDuJour().flush([]);
    f.detectChanges();
    expect(tous(f, 'raccourci-').length).toBeGreaterThanOrEqual(1);
    expect(tous(f, 'raccourci-').length).toBeLessThanOrEqual(3);
  });

  it('sans droit de caisse ni d’écriture : seulement les raccourcis permis (pas de bouton grisé)', async () => {
    const f = await monter({ ...SECRETAIRE, permissions: ['PATIENT_LIRE', 'AGENDA_LIRE'] });
    agendaDuJour().flush([]);
    f.detectChanges();
    expect(q(f, 'raccourci-caisse')).toBeNull();
    expect(q(f, 'raccourci-nouveau-patient')).toBeNull();
    expect(q(f, 'raccourci-agenda')).toBeTruthy();
    expect(q(f, 'accueil-vide-action')?.textContent?.trim()).toBe("Ouvrir l'agenda");
  });

  it('sans AGENDA_LIRE : aucune requête d’agenda, pas de liste, un raccourci vers les patients', async () => {
    const f = await monter(LECTEUR);
    http.expectNone((r) => r.url === '/api/v1/rendez-vous');
    f.detectChanges();
    expect(q(f, 'accueil-seances')).toBeNull();
    expect(q(f, 'accueil-vide')).toBeNull();
    expect(q(f, 'raccourci-patients')?.getAttribute('href')).toBe('/patients');
  });

  describe('checklist des premiers pas (S-UI-4a, F1)', () => {
    const serveur = { etapes: [{ code: 'PREMIER_PATIENT', fait: false, droitRequis: 'PATIENT_ECRIRE', lienFront: '/patients/nouveau' }], faites: 0, total: 1, masquee: false };

    it('l’accueil lit /moi/premiers-pas UNE fois et affiche la checklist avant les séances du jour', async () => {
      const f = await monter(KINE);
      agendaDuJour().flush([]);
      http.expectOne('/api/v1/moi/premiers-pas').flush(serveur);
      f.detectChanges();
      expect(q(f, 'checklist')).toBeTruthy();
      expect(q(f, 'checklist-progression')?.textContent?.trim()).toBe('0 sur 1');
      const ordre = [...f.nativeElement.querySelectorAll('[data-testid="checklist"], [data-testid="accueil-vide"]')].map((e) => (e as HTMLElement).dataset['testid']);
      expect(ordre).toEqual(['checklist', 'accueil-vide']);
    });

    it('une checklist masquée par le serveur laisse l’accueil inchangé', async () => {
      const f = await monter(KINE);
      agendaDuJour().flush([]);
      http.expectOne('/api/v1/moi/premiers-pas').flush({ ...serveur, masquee: true });
      f.detectChanges();
      expect(q(f, 'checklist')).toBeNull();
      expect(q(f, 'accueil-vide')).toBeTruthy();
    });

    it('un échec de la checklist ne casse pas l’accueil (les séances du jour restent affichées)', async () => {
      const f = await monter(KINE);
      agendaDuJour().flush([rdv('r1', '2026-11-26T08:00:00Z', 'PLANIFIE')]);
      http.expectOne('/api/v1/moi/premiers-pas').flush({ code: 'X' }, { status: 500, statusText: 'KO' });
      f.detectChanges();
      expect(q(f, 'checklist')).toBeNull();
      expect(q(f, 'accueil-seance-r1')).toBeTruthy();
    });
  });

  it('tous les textes passent par i18n (aucune clé brute n’apparaît avec les vraies traductions)', async () => {
    const f = await monter(KINE);
    agendaDuJour().flush([rdv('r1', '2026-11-26T08:00:00Z', 'PLANIFIE')]);
    f.detectChanges();
    expect(f.nativeElement.textContent).not.toMatch(/\b(accueil|statut|common|menu)\.[a-zA-Z]/);
  });

  it('rendu avec dir="rtl" posé à la main : aucune erreur de rendu (T17)', async () => {
    document.documentElement.setAttribute('dir', 'rtl');
    try {
      const f = await monter(KINE);
      agendaDuJour().flush([rdv('r1', '2026-11-26T08:00:00Z', 'PLANIFIE')]);
      f.detectChanges();
      expect(q(f, 'accueil-titre')).toBeTruthy();
    } finally {
      document.documentElement.setAttribute('dir', 'ltr');
    }
  });
});
