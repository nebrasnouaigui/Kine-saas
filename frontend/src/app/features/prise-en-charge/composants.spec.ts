import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { Moi } from '../../core/api/models';
import { compteurs, pec } from '../../testing/pec.fixtures';
import { AccordDialogComponent } from './accord-dialog.component';
import { HorsAccordDialogComponent } from './hors-accord-dialog.component';
import { PecCompteursComponent } from './pec-compteurs.component';
import { PecPastilleComponent } from './pec-pastille.component';
import { PecStatutsComponent } from './pec-statuts.component';

const texte = (el: HTMLElement, id: string) => el.querySelector(`[data-testid="${id}"]`)?.textContent?.trim();

describe('PecCompteursComponent (S4-3, S4-4, S4-5)', () => {
  async function monter(c = compteurs()) {
    await TestBed.configureTestingModule({ imports: [PecCompteursComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(PecCompteursComponent);
    f.componentRef.setInput('compteurs', c);
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('8 autorisées, 3 faites, 4 planifiées : restantes 5 et à planifier 1, sans alerte', async () => {
    const el = await monter();
    expect(texte(el, 'pec-faites')).toBe('3');
    expect(texte(el, 'pec-planifiees')).toBe('4');
    expect(texte(el, 'pec-restantes')).toBe('5');
    expect(texte(el, 'pec-aPlanifier')).toBe('1');
    expect(el.querySelector('[data-testid="pec-alerte"]')).toBeNull();
  });

  it('S4-5 : alerte « 2 séances restantes » à 2 (et à 0), pas à 3', async () => {
    expect(texte(await monter(compteurs({ restantes: 2, alerte: true })), 'pec-alerte')).toBe('2 séances restantes');
    TestBed.resetTestingModule();
    expect(texte(await monter(compteurs({ restantes: 0, alerte: true })), 'pec-alerte')).toContain('0 séance restante');
    TestBed.resetTestingModule();
    expect(await monter(compteurs({ restantes: 3, alerte: false })).then((e) => e.querySelector('[data-testid="pec-alerte"]'))).toBeNull();
  });

  it('S4-7 : accord en attente : restantes « en attente de l’accord », ni « à planifier » ni alerte', async () => {
    const el = await monter(compteurs({ autorisees: 0, restantes: null, aPlanifier: null, alerte: false }));
    expect(texte(el, 'pec-restantes')).toBe('en attente de l\'accord');
    expect(el.querySelector('[data-testid="pec-aPlanifier"]')).toBeNull();
    expect(el.querySelector('[data-testid="pec-alerte"]')).toBeNull();
  });

  it('hors accord compté à part ; dépassement signalé', async () => {
    const el = await monter(compteurs({ horsAccord: 2, depassement: 1, restantes: 0, alerte: true }));
    expect(texte(el, 'pec-horsAccord')).toBe('2');
    expect(texte(el, 'pec-depassement')).toContain('1 séance faite au-delà');
  });
});

describe('PecStatutsComponent : deux statuts distincts', () => {
  it('badge principal = cycle (Confirmée = validation interne), pastille = accord CNAM', async () => {
    await TestBed.configureTestingModule({ imports: [PecStatutsComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(PecStatutsComponent);
    f.componentRef.setInput('cycle', 'CONFIRMEE');
    f.componentRef.setInput('accord', 'EN_ATTENTE');
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    expect(texte(el, 'pec-cycle')).toBe('Confirmée (validée par le cabinet)');
    expect(texte(el, 'pec-accord')).toBe('Réponse de la CNAM attendue');
    f.componentRef.setInput('cycle', 'BROUILLON');
    f.componentRef.setInput('accord', 'REDUITE');
    f.componentRef.setInput('autorisees', 6);
    f.componentRef.setInput('prescrites', 10);
    f.detectChanges();
    expect(texte(el, 'pec-cycle')).toBe('Brouillon');
    expect(texte(el, 'pec-accord')).toBe('Accord réduit : 6 séances sur 10');
  });

  it('U3b.2 : chaque statut est un StatutBadge (mot, icône, nuance, data-code) ; « Accord reçu » ajoute « X séances accordées » hors du mot testé', async () => {
    await TestBed.configureTestingModule({ imports: [PecStatutsComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(PecStatutsComponent);
    f.componentRef.setInput('cycle', 'CONFIRMEE');
    f.componentRef.setInput('accord', 'ACCORDEE');
    f.componentRef.setInput('autorisees', 10);
    f.componentRef.setInput('prescrites', 10);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    expect(texte(el, 'pec-accord')).toBe('Accord reçu');
    expect(el.querySelector('[data-testid="pec-accord"] [data-code]')?.getAttribute('data-code')).toBe('ACCORDEE');
    expect(el.querySelector('[data-testid="pec-accord"] [data-nuance]')?.getAttribute('data-nuance')).toBe('succes');
    expect(el.querySelector('[data-testid="pec-cycle"] [data-nuance]')?.getAttribute('data-nuance')).toBe('cours');
    expect(el.querySelector('[data-testid="pec-cycle"] app-icone')).not.toBeNull();
    expect(texte(el, 'pec-accord-detail')).toBe('10 séances accordées');
  });

  it('un statut inconnu (futur serveur) ne casse pas l’écran', async () => {
    await TestBed.configureTestingModule({ imports: [PecStatutsComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(PecStatutsComponent);
    f.componentRef.setInput('cycle', 'ABANDONNEE');
    f.componentRef.setInput('accord', 'X');
    f.detectChanges();
    expect(texte(f.nativeElement, 'pec-cycle')).toBe('Statut inconnu');
  });
});

describe('PecPastilleComponent (agenda)', () => {
  async function monter(p: unknown) {
    await TestBed.configureTestingModule({ imports: [PecPastilleComponent], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(PecPastilleComponent);
    f.componentRef.setInput('pec', p);
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }

  it('S4-16 : absente quand le rendez-vous n’a pas de PEC (aucun compteur ni alerte)', async () => {
    const el = await monter(null);
    expect(el.querySelector('[data-testid="pec-pastille"]')).toBeNull();
  });

  it('code court et restantes ; classe d’alerte seulement si le serveur la signale', async () => {
    const el = await monter({ id: 'x', code: '13/2026/0001', statutAccord: 'REDUITE', restantes: 2, alerte: true });
    expect(texte(el, 'pec-pastille-code')).toBe('13/2026/0001');
    expect(texte(el, 'pec-pastille-restantes')).toBe('2 rest.');
    expect(el.querySelector('.pastille.alerte')).toBeTruthy();
    expect(el.querySelector('[data-testid="pec-pastille"]')?.getAttribute('aria-label')).toBe('PEC 13/2026/0001 : 2 séances restantes');
  });

  it('accord en attente : « sans accord », jamais d’alerte', async () => {
    const el = await monter({ id: 'x', code: '14/2026/0001', statutAccord: 'EN_ATTENTE', restantes: null, alerte: false });
    expect(texte(el, 'pec-pastille-restantes')).toBe('sans accord');
    expect(el.querySelector('.pastille.alerte')).toBeNull();
  });
});

describe('HorsAccordDialogComponent (S4-6, U3a.3)', () => {
  const close = vi.fn();
  /** Le dialogue de confirmation est celui du kiné (seul à pouvoir confirmer, D-31) ; la secrétaire a son propre cas plus bas. */
  async function monter(data: object, moi: Moi = KINE) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [HorsAccordDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: data }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    chargerTraductionsFr();
    connecterEn(moi);
    const f: ComponentFixture<HorsAccordDialogComponent> = TestBed.createComponent(HorsAccordDialogComponent);
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }
  afterEach(() => TestBed.resetTestingModule());

  it('affiche le nombre de séances hors accord ; confirmer ferme avec vrai, annuler avec faux', async () => {
    const el = await monter({ nbHorsAccord: 2 });
    expect(texte(el, 'hors-accord-message')).toContain('2 séances dépasseraient');
    (el.querySelector('[data-testid="hors-accord-confirmer"]') as HTMLElement).click();
    expect(close).toHaveBeenLastCalledWith(true);
    (el.querySelector('[data-testid="hors-accord-annuler"]') as HTMLElement).click();
    expect(close).toHaveBeenLastCalledWith(false);
  });

  it('sans nombre communiqué : message générique', async () => {
    const el = await monter({});
    expect(texte(el, 'hors-accord-message')).toContain('Cette séance dépasserait');
  });

  it('U3a.3 kiné : le dialogue actuel est conservé, sans message de déblocage', async () => {
    const el = await monter({ nbHorsAccord: 1 });
    expect(el.querySelector('[data-testid="hors-accord-confirmer"]')).not.toBeNull();
    expect(el.querySelector('[data-testid="hors-accord-deblocage"]')).toBeNull();
  });

  it('U3a.3 secrétaire : explique que seul le kiné peut valider, SANS bouton « Confirmer » ; fermer renvoie faux', async () => {
    const el = await monter({ nbHorsAccord: 1 }, SECRETAIRE);
    expect(el.querySelector('[data-testid="hors-accord-confirmer"]')).toBeNull();
    const bloc = el.querySelector('[data-testid="hors-accord-deblocage"]') as HTMLElement;
    expect(bloc.getAttribute('data-code')).toBe('HORS_ACCORD_CONFIRMATION_REQUISE');
    expect(bloc.textContent).toContain("Demandez au kiné : valider la séance au-delà de l'accord");
    expect(bloc.querySelector('button, a')).toBeNull();
    (el.querySelector('[data-testid="hors-accord-annuler"]') as HTMLElement).click();
    expect(close).toHaveBeenLastCalledWith(false);
    expect(close).not.toHaveBeenCalledWith(true);
  });
});

describe('AccordDialogComponent (S4-2)', () => {
  const close = vi.fn();
  let el: HTMLElement;
  let fixture: ComponentFixture<AccordDialogComponent>;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  async function monter(p = pec({ statutAccord: 'EN_ATTENTE', nbAutorisees: 0, nbPrescrites: 10 })) {
    close.mockClear();
    await TestBed.configureTestingModule({
      imports: [AccordDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { pec: p } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    chargerTraductionsFr();
    fixture = TestBed.createComponent(AccordDialogComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    await fixture.whenStable();
  }
  const saisir = async (v: string) => {
    const i = q<HTMLInputElement>('accord-nb')!;
    i.value = v;
    i.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  };
  afterEach(() => TestBed.resetTestingModule());

  it('prérempli avec les séances prescrites ; accord réduit à 8 : ferme avec {ACCORDEE, 8}', async () => {
    await monter();
    expect(q<HTMLInputElement>('accord-nb')!.value).toBe('10');
    await saisir('8');
    q('accord-valider')!.click();
    expect(close).toHaveBeenCalledWith({ decision: 'ACCORDEE', nbAutorisees: 8 });
  });

  it('0, 201 et décimal refusés sans fermer ; message par champ', async () => {
    await monter();
    for (const v of ['0', '201', '2.5', '']) {
      await saisir(v);
      q('accord-valider')!.click();
      fixture.detectChanges();
      expect(q('accord-nb-erreur'), v).toBeTruthy();
    }
    expect(close).not.toHaveBeenCalled();
  });

  it('refusée : pas de nombre, ferme avec {REFUSEE, null}', async () => {
    await monter();
    q<HTMLInputElement>('accord-decision-REFUSEE')!.click();
    fixture.detectChanges();
    expect(q('accord-nb')).toBeNull();
    q('accord-valider')!.click();
    expect(close).toHaveBeenCalledWith({ decision: 'REFUSEE', nbAutorisees: null });
  });

  it('un accord déjà enregistré (8) est repris pour correction', async () => {
    await monter(pec({ nbAutorisees: 8 }));
    expect(q<HTMLInputElement>('accord-nb')!.value).toBe('8');
  });
});

/** U2.6 et D-C7 : « 0 séance restante » est l'état NORMAL d'une PEC entièrement consommée : information de nuance Attention, jamais Erreur. */
describe('alertes de PEC : nuance Attention, jamais Erreur (D-C7)', () => {
  async function monter<C>(type: new () => C, entrees: Record<string, unknown>): Promise<HTMLElement> {
    await TestBed.configureTestingModule({ imports: [type as never], providers: providersTest() }).compileComponents();
    chargerTraductionsFr();
    const f = TestBed.createComponent(type as never) as ComponentFixture<unknown>;
    for (const [k, v] of Object.entries(entrees)) f.componentRef.setInput(k, v);
    f.detectChanges();
    return f.nativeElement as HTMLElement;
  }
  afterEach(() => TestBed.resetTestingModule());

  it('compteurs : le dépassement et « 2 séances restantes » portent data-nuance="attention"', async () => {
    const el = await monter(PecCompteursComponent, { compteurs: compteurs({ restantes: 2, alerte: true, depassement: 1 }) });
    expect(el.querySelector('[data-testid="pec-alerte"]')?.getAttribute('data-nuance')).toBe('attention');
    expect(el.querySelector('[data-testid="pec-depassement"]')?.getAttribute('data-nuance')).toBe('attention');
  });

  /** U3b.3 (D-C7), qui précise U2.6 sur la fiche PEC : « 0 séance restante » est une INFORMATION neutre (hiérarchie Erreur, Attention, Neutre). */
  it('U3b.3 compteurs : « 0 séance restante » est une information de nuance NEUTRE (l’alerte de 1 ou 2 reste en Attention)', async () => {
    const el = await monter(PecCompteursComponent, { compteurs: compteurs({ restantes: 0, alerte: true }) });
    expect(el.querySelector('[data-testid="pec-alerte"]')?.getAttribute('data-nuance')).toBe('neutre');
  });

  it('pastille de l’agenda : une alerte (0 ou 2 séances restantes) est de nuance Attention', async () => {
    const el = await monter(PecPastilleComponent, { pec: { id: 'x', code: '13/2026/0001', statutAccord: 'REDUITE', restantes: 0, alerte: true } });
    expect(el.querySelector('.pastille.alerte')?.getAttribute('data-nuance')).toBe('attention');
  });

  it('la mise en forme des alertes n’utilise aucun jeton d’erreur (ni --mat-sys-error ni --kine-erreur)', async () => {
    const { readFileSync } = await import('node:fs');
    for (const f of ['pec-compteurs.component.ts', 'pec-pastille.component.ts']) {
      const source = readFileSync(`src/app/features/prise-en-charge/${f}`, 'utf8');
      expect(source, f).not.toMatch(/mat-sys-error|kine-erreur/);
    }
  });
});
