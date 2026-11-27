import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ActionUi } from './action-ui';
import { ProchaineActionComponent, verifierActions } from './prochaine-action.component';

const action = (id: string, extra: Partial<ActionUi> = {}): ActionUi => ({ id, libelleCle: 'common.annuler', testid: `act-${id}`, declencher: vi.fn(), ...extra });

@Component({
  imports: [ProchaineActionComponent],
  template: `<app-prochaine-action [principale]="principale()" [secondaires]="secondaires()" [compact]="compact()" />`,
})
class Hote {
  compact = signal(false);
  principale = signal<ActionUi | null>(null);
  secondaires = signal<ActionUi[]>([]);
}

describe('ProchaineActionComponent (U1b.2, T2)', () => {
  function monter(mobile = false) {
    TestBed.configureTestingModule({ imports: [Hote], providers: [...providersTest(), { provide: ECRAN_MOBILE, useValue: signal(mobile) }] });
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    const el = f.nativeElement as HTMLElement;
    return { f, hote: f.componentInstance, el, q: (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null };
  }

  it('une seule action en style principal (plein), les autres en style secondaire (contour)', () => {
    const { f, hote, el } = monter();
    hote.principale.set(action('a'));
    hote.secondaires.set([action('b'), action('c')]);
    f.detectChanges();
    expect(el.querySelectorAll('button.mat-mdc-unelevated-button').length).toBe(1);
    expect(el.querySelector('button.mat-mdc-unelevated-button')?.getAttribute('data-testid')).toBe('act-a');
    expect(el.querySelectorAll('button.mat-mdc-outlined-button').length).toBe(2);
  });

  it('S-UI-2 compact : l’action principale et les secondaires restent TOUTES dans le DOM, marquées compactes pour tenir dans une carte de la vue Semaine', () => {
    const { f, hote, el, q } = monter(false);
    hote.principale.set(action('a'));
    hote.secondaires.set([action('b'), action('c')]);
    hote.compact.set(true);
    f.detectChanges();
    expect(q('prochaine-action')?.getAttribute('data-compact')).toBe('true');
    expect(q('act-a') && q('act-b') && q('act-c')).toBeTruthy();
    expect(el.querySelectorAll('button').length).toBe(3);
    hote.compact.set(false);
    f.detectChanges();
    expect(q('prochaine-action')?.getAttribute('data-compact')).toBeNull();
  });

  it('>= 768 px : les secondaires sont dans le DOM, dans un groupe « Autres actions » toujours déplié (aucun details à ouvrir)', () => {
    const { f, hote, el, q } = monter(false);
    hote.principale.set(action('a'));
    hote.secondaires.set([action('b'), action('c')]);
    f.detectChanges();
    expect(el.querySelector('details')).toBeNull();
    expect(q('autres-actions')?.getAttribute('aria-label')).toBe('Autres actions');
    expect(q('autres-actions')?.contains(q('act-b'))).toBe(true);
    expect(q('act-c')).toBeTruthy();
  });

  it('mobile : les secondaires sont repliées sous « Autres actions » mais leurs data-testid restent dans le DOM', () => {
    const { f, hote, el, q } = monter(true);
    hote.principale.set(action('a'));
    hote.secondaires.set([action('b')]);
    f.detectChanges();
    const d = el.querySelector('details') as HTMLDetailsElement;
    expect(d).toBeTruthy();
    expect(d.open).toBe(false);
    expect(d.querySelector('summary')?.textContent?.trim()).toBe('Autres actions');
    expect(d.contains(q('act-b'))).toBe(true);
  });

  it('clic : déclenche l’action', () => {
    const { f, hote, q } = monter();
    const a = action('a');
    hote.principale.set(a);
    f.detectChanges();
    q('act-a')!.click();
    expect(a.declencher).toHaveBeenCalledTimes(1);
  });

  it('deux actions marquées principales : erreur de développement', () => {
    const { f, hote } = monter();
    hote.principale.set(action('a', { principale: true }));
    hote.secondaires.set([action('b', { principale: true })]);
    expect(() => f.detectChanges()).toThrow(/principale/i);
  });

  it('verifierActions : lève en développement, ne fait rien en production', () => {
    const deux = [action('a', { principale: true }), action('b', { principale: true })];
    expect(() => verifierActions(deux[0], [deux[1]], true)).toThrow(/principale/i);
    expect(() => verifierActions(deux[0], [deux[1]], false)).not.toThrow();
    expect(() => verifierActions(action('a'), [action('b', { desactivee: true })], true)).toThrow(/raison/i);
    expect(() => verifierActions(action('a'), [action('b', { desactivee: true })], false)).not.toThrow();
  });

  it('plusieurs secondaires marquées principales alors qu’aucune principale n’est donnée : erreur', () => {
    expect(() => verifierActions(null, [action('a', { principale: true }), action('b', { principale: true })], true)).toThrow(/principale/i);
  });

  it('droit manquant : le texte « À faire par le kiné : ... » remplace le bouton, sans aucun bouton grisé muet', () => {
    const { f, hote, el, q } = monter();
    connecterEn(SECRETAIRE);
    hote.principale.set(action('valider', { libelleCle: 'common.creer', permission: 'PRISE_EN_CHARGE_ECRIRE', roleLibelleCle: 'common.annuler' }));
    f.detectChanges();
    expect(q('act-valider')).toBeNull();
    expect(el.querySelector('button')).toBeNull();
    const t = q('action-reservee');
    expect(t?.textContent?.trim()).toBe('À faire par le kiné : annuler');
    expect(t?.getAttribute('data-action')).toBe('valider');
  });

  it('le texte de rôle retombe sur le libellé de l’action (première lettre en minuscule) sans roleLibelleCle', () => {
    const { f, hote, q } = monter();
    connecterEn(SECRETAIRE);
    hote.principale.set(action('x', { libelleCle: 'common.creer', permission: 'PRISE_EN_CHARGE_ECRIRE' }));
    f.detectChanges();
    expect(q('action-reservee')?.textContent?.trim()).toBe('À faire par le kiné : créer');
  });

  it('rôle explicite : « À faire par la secrétaire : ... »', () => {
    const { f, hote, q } = monter();
    connecterEn(KINE);
    hote.principale.set(action('x', { libelleCle: 'common.creer', permission: 'PERMISSION_INCONNUE', roleQuiPeut: 'SECRETAIRE' }));
    f.detectChanges();
    expect(q('action-reservee')?.textContent?.trim()).toBe('À faire par la secrétaire : créer');
  });

  /** D-128 : la garde de permission est appliquée ICI et nulle part ailleurs (la carte de l'agenda ne filtre plus elle-même). */
  it('D-128 : une action SECONDAIRE sans droit est omise (ni bouton, ni texte « À faire par »)', () => {
    const { f, hote, el, q } = monter();
    connecterEn(SECRETAIRE);
    hote.principale.set(action('a'));
    hote.secondaires.set([action('b', { permission: 'PRISE_EN_CHARGE_ECRIRE' }), action('c')]);
    f.detectChanges();
    expect(q('act-b')).toBeNull();
    expect(q('action-reservee')).toBeNull();
    expect(q('act-c')).toBeTruthy();
    expect(el.textContent).not.toContain('À faire par');
  });

  it('D-128 : principale sans droit et `texteSansDroit: false` : rien n’est rendu (ni bouton ni texte), les secondaires restent', () => {
    const { f, hote, el, q } = monter();
    connecterEn(SECRETAIRE);
    hote.principale.set(action('a', { permission: 'PRISE_EN_CHARGE_ECRIRE', texteSansDroit: false }));
    hote.secondaires.set([action('c')]);
    f.detectChanges();
    expect(q('act-a')).toBeNull();
    expect(q('action-reservee')).toBeNull();
    expect(el.textContent).not.toContain('À faire par');
    expect(q('act-c')).toBeTruthy();
  });

  it('D-128 : le même `texteSansDroit: false` avec le droit : le bouton reste', () => {
    const { f, hote, q } = monter();
    connecterEn(KINE);
    hote.principale.set(action('a', { permission: 'PRISE_EN_CHARGE_ECRIRE', texteSansDroit: false }));
    f.detectChanges();
    expect(q('act-a')).toBeTruthy();
  });

  it('droit présent (kiné) : le bouton est rendu, pas le texte', () => {
    const { f, hote, q } = monter();
    connecterEn(KINE);
    hote.principale.set(action('valider', { permission: 'PRISE_EN_CHARGE_ECRIRE' }));
    f.detectChanges();
    expect(q('act-valider')).toBeTruthy();
    expect(q('action-reservee')).toBeNull();
  });

  it('action désactivée : bouton désactivé ET raison affichée à côté, reliée par aria-describedby (D-C2)', () => {
    const { f, hote, q, el } = monter();
    hote.principale.set(action('rouvrir', { desactivee: true, raisonCle: 'common.chargement' }));
    f.detectChanges();
    const b = q('act-rouvrir') as HTMLButtonElement;
    expect(b.disabled).toBe(true);
    const id = b.getAttribute('aria-describedby')!;
    expect(el.querySelector(`#${id}`)?.textContent?.trim()).toBe('Chargement...');
  });

  it('action désactivée sans raison : erreur de développement', () => {
    const { f, hote } = monter();
    hote.principale.set(action('x', { desactivee: true }));
    expect(() => f.detectChanges()).toThrow(/raison/i);
  });

  it('aucune action : rien n’est rendu', () => {
    const { f, el } = monter();
    f.detectChanges();
    expect(el.querySelector('button')).toBeNull();
    expect(el.querySelector('[data-testid="autres-actions"]')).toBeNull();
  });
});
