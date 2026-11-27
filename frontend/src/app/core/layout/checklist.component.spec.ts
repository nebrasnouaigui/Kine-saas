import { HttpTestingController } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Moi } from '../api/models';
import { CODES_ETAPES, EtapePremiersPas, PremiersPas } from '../api/premiers-pas.models';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ChecklistComponent } from './checklist.component';

const DROITS: Record<string, [string, string]> = {
  TARIF_DUREE: ['CABINET_PARAMETRER', '/parametres'],
  PREMIER_PATIENT: ['PATIENT_ECRIRE', '/patients/nouveau'],
  PREMIERE_PLANIFICATION: ['AGENDA_ECRIRE', '/agenda'],
  PREMIERE_PEC: ['PRISE_EN_CHARGE_ECRIRE', '/patients'],
  PREMIER_ENCAISSEMENT: ['ENCAISSER', '/agenda'],
};
/** Réponse du serveur pour un demandeur qui a tous les droits (kiné) ; `faits` = codes faits ; `sans` = codes absents de sa liste. */
const reponse = (faits: readonly string[] = [], o: Partial<PremiersPas> = {}, sans: string[] = []): PremiersPas => {
  const etapes: EtapePremiersPas[] = CODES_ETAPES.filter((c) => !sans.includes(c)).map((code) => ({
    code, fait: faits.includes(code), droitRequis: DROITS[code][0], lienFront: DROITS[code][1],
  }));
  const faites = etapes.filter((e) => e.fait).length;
  return { etapes, faites, total: etapes.length, masquee: false, ...o };
};

/** F1 : checklist de l'accueil (S-UI-4a). Le serveur est l'autorité : « n sur total », étapes, liens nuls. Données inventées. */
describe('ChecklistComponent (F1, U4a.2 à U4a.4)', () => {
  let http: HttpTestingController;
  let f: ComponentFixture<ChecklistComponent>;

  async function monter(moi: Moi, donnees: PremiersPas | 'erreur' = reponse()) {
    await TestBed.configureTestingModule({ imports: [ChecklistComponent], providers: providersTest([], true) }).compileComponents();
    chargerTraductionsFr();
    http = TestBed.inject(HttpTestingController);
    connecterEn(moi);
    f = TestBed.createComponent(ChecklistComponent);
    f.detectChanges();
    const r = http.expectOne('/api/v1/moi/premiers-pas');
    if (donnees === 'erreur') r.flush({ code: 'X' }, { status: 500, statusText: 'KO' });
    else r.flush(donnees);
    await f.whenStable();
    f.detectChanges();
  }
  const q = (id: string) => f.nativeElement.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
  const tous = (prefixe: string) => [...f.nativeElement.querySelectorAll(`[data-testid^="${prefixe}"]`)] as HTMLElement[];
  const texte = (id: string) => q(id)?.textContent?.replace(/\s+/g, ' ').trim();
  afterEach(() => {
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
  });

  it('kiné sans donnée : « 0 sur 5 », cinq étapes dans l’ordre du serveur, chacune un lien vers son écran', async () => {
    await monter(KINE);
    expect(q('checklist')).toBeTruthy();
    expect(texte('checklist-progression')).toBe('0 sur 5');
    expect(tous('checklist-etape-').map((e) => e.getAttribute('data-code'))).toEqual([...CODES_ETAPES]);
    const liens = CODES_ETAPES.map((c) => (q(`checklist-lien-${c}`) as HTMLAnchorElement | null)?.getAttribute('href'));
    expect(liens).toEqual(['/parametres', '/patients/nouveau', '/agenda', '/patients', '/agenda']);
    expect(texte('checklist-lien-PREMIER_PATIENT')).toBe('Ajouter un patient');
    expect(texte('checklist-lien-TARIF_DUREE')).toContain('tarif et la durée par défaut');
  });

  it('la barre de progression suit « faites sur total » (élément progress nommé)', async () => {
    await monter(KINE, reponse(['PREMIER_PATIENT', 'TARIF_DUREE']));
    const p = q('checklist-barre') as HTMLProgressElement;
    expect([p.value, p.max]).toEqual([2, 5]);
    expect(p.getAttribute('aria-label')).toContain('2');
    expect(texte('checklist-progression')).toBe('2 sur 5');
  });

  it('une étape faite n’est plus un lien : état « Fait » en mots, pas seulement en couleur', async () => {
    await monter(KINE, reponse(['PREMIER_PATIENT']));
    expect(q('checklist-lien-PREMIER_PATIENT')).toBeNull();
    expect(q('checklist-etape-PREMIER_PATIENT')?.getAttribute('data-fait')).toBe('true');
    expect(texte('checklist-etape-PREMIER_PATIENT')).toContain('Fait');
    expect(q('checklist-etape-TARIF_DUREE')?.getAttribute('data-fait')).toBe('false');
    expect(q('checklist-lien-TARIF_DUREE')).toBeTruthy();
  });

  it('secrétaire : seulement les étapes de son total (4, sans PEC) ; le total vient du serveur', async () => {
    const serveur = reponse([], {}, ['PREMIERE_PEC']);
    serveur.etapes[0] = { ...serveur.etapes[0], lienFront: null };
    await monter(SECRETAIRE, serveur);
    expect(texte('checklist-progression')).toBe('0 sur 4');
    expect(tous('checklist-etape-').map((e) => e.getAttribute('data-code'))).not.toContain('PREMIERE_PEC');
    expect(tous('checklist-etape-')).toHaveLength(4);
  });

  it('étape non faite à lien nul : « Demandez au kiné… » SANS lien ni bouton', async () => {
    const serveur = reponse([], {}, ['PREMIERE_PEC']);
    serveur.etapes[0] = { ...serveur.etapes[0], lienFront: null };
    await monter(SECRETAIRE, serveur);
    expect(q('checklist-lien-TARIF_DUREE')).toBeNull();
    expect(texte('checklist-demande-TARIF_DUREE')).toBe('Demandez au kiné de renseigner le tarif par défaut dans les paramètres');
    expect(q('checklist-etape-TARIF_DUREE')?.querySelector('a, button')).toBeNull();
    // les autres étapes (droits présents) gardent leur lien
    expect(q('checklist-lien-PREMIER_PATIENT')).toBeTruthy();
    expect(q('checklist-demande-PREMIER_PATIENT')).toBeNull();
  });

  it('étape FAITE à lien nul : pas de « Demandez au kiné » (rien à demander)', async () => {
    const serveur = reponse(['TARIF_DUREE'], {}, ['PREMIERE_PEC']);
    serveur.etapes[0] = { ...serveur.etapes[0], lienFront: null };
    await monter(SECRETAIRE, serveur);
    expect(q('checklist-demande-TARIF_DUREE')).toBeNull();
    expect(q('checklist-lien-TARIF_DUREE')).toBeNull();
    expect(q('checklist-etape-TARIF_DUREE')?.getAttribute('data-fait')).toBe('true');
  });

  it('le serveur fait autorité : le lien suit `lienFront`, pas les droits connus du navigateur', async () => {
    // kiné (tous les droits en local) mais lien nul côté serveur : jamais de lien
    const nul = reponse();
    nul.etapes[1] = { ...nul.etapes[1], lienFront: null };
    await monter(KINE, nul);
    expect(q('checklist-lien-PREMIER_PATIENT')).toBeNull();
    expect(q('checklist-demande-PREMIER_PATIENT')).toBeTruthy();
  });

  it('le serveur fait autorité (sens inverse) : secrétaire sans le droit local mais lien fourni = lien', async () => {
    await monter(SECRETAIRE, reponse([], {}, ['PREMIERE_PEC']));
    expect(q('checklist-lien-TARIF_DUREE')?.getAttribute('href')).toBe('/parametres');
  });

  it('Masquer : PUT {masquee:true} avec le jeton CSRF puis la checklist disparaît', async () => {
    document.cookie = 'XSRF-TOKEN=jeton-fictif; path=/';
    await monter(KINE);
    (q('checklist-masquer') as HTMLButtonElement).click();
    const r = http.expectOne('/api/v1/moi/premiers-pas/masquage');
    expect(r.request.method).toBe('PUT');
    expect(r.request.body).toEqual({ masquee: true });
    expect(r.request.headers.get('X-XSRF-TOKEN')).toBe('jeton-fictif');
    r.flush({ masquee: true });
    f.detectChanges();
    expect(q('checklist')).toBeNull();
  });

  it('Masquer en échec : la checklist reste, un message le dit (rien ne disparaît sans être enregistré)', async () => {
    await monter(KINE);
    (q('checklist-masquer') as HTMLButtonElement).click();
    http.expectOne('/api/v1/moi/premiers-pas/masquage').flush({ code: 'X' }, { status: 500, statusText: 'KO' });
    f.detectChanges();
    expect(q('checklist')).toBeTruthy();
    expect(q('checklist-erreur')?.getAttribute('role')).toBe('alert');
  });

  it('déjà masquée par le serveur : rien n’est affiché', async () => {
    await monter(KINE, reponse([], { masquee: true }));
    expect(q('checklist')).toBeNull();
    expect(q('checklist-fin')).toBeNull();
  });

  it('toutes les étapes faites et non masquée : message de fin (la liste des étapes n’est plus montrée) ; « Fermer » masque', async () => {
    await monter(KINE, reponse([...CODES_ETAPES]));
    expect(texte('checklist-progression')).toBe('5 sur 5');
    expect(q('checklist-fin')).toBeTruthy();
    expect(texte('checklist-fin')).toContain('premiers pas sont faits');
    expect(tous('checklist-etape-')).toHaveLength(0);
    (q('checklist-masquer') as HTMLButtonElement).click();
    const r = http.expectOne('/api/v1/moi/premiers-pas/masquage');
    expect(r.request.body).toEqual({ masquee: true });
    r.flush({ masquee: true });
    f.detectChanges();
    expect(q('checklist')).toBeNull();
  });

  it('pas de message de fin tant qu’il reste une étape', async () => {
    await monter(KINE, reponse(CODES_ETAPES.slice(0, 4)));
    expect(q('checklist-fin')).toBeNull();
    expect(tous('checklist-etape-')).toHaveLength(5);
  });

  it('échec de lecture : rien n’est affiché et rien ne casse (l’accueil reste utilisable)', async () => {
    await monter(KINE, 'erreur');
    expect(q('checklist')).toBeNull();
  });

  it('une seule lecture par affichage (une seconde lirait « masquée » et ferait disparaître le message de fin)', async () => {
    await monter(KINE);
    f.detectChanges();
    http.expectNone('/api/v1/moi/premiers-pas');
  });
});
