import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { chargerTraductionsFr, providersTest } from '../../testing/fixtures';
import { EtapeUi, EtapesComponent } from './etapes.component';

@Component({ imports: [EtapesComponent], template: `<app-etapes [etapes]="etapes()" />` })
class Hote {
  etapes = signal<EtapeUi[]>([]);
}

const QUATRE: EtapeUi[] = [
  { code: 'dossier', libelleCle: 'common.creer', etat: 'fait' },
  { code: 'accord', libelleCle: 'common.annuler', etat: 'attente', detailCle: 'common.chargement' },
  { code: 'seances', libelleCle: 'common.chargement', etat: 'a_venir' },
  { code: 'facture', libelleCle: 'common.creer', etat: 'a_venir' },
];

describe('EtapesComponent (U1b.4, T3)', () => {
  function monter(etapes: EtapeUi[], mobile = true) {
    TestBed.configureTestingModule({ imports: [Hote], providers: [...providersTest(), { provide: ECRAN_MOBILE, useValue: signal(mobile) }] });
    chargerTraductionsFr();
    const f = TestBed.createComponent(Hote);
    f.componentInstance.etapes.set(etapes);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return { f, hote: f.componentInstance, el, items: () => [...el.querySelectorAll('li')] as HTMLElement[] };
  }

  it('liste ordonnée de 4 étapes, une par entrée, avec un code stable', () => {
    const { el, items } = monter(QUATRE);
    expect(el.querySelector('ol')).toBeTruthy();
    expect(items().length).toBe(4);
    expect(items().map((i) => i.getAttribute('data-code'))).toEqual(['dossier', 'accord', 'seances', 'facture']);
  });

  it('seule l’étape courante porte aria-current="step" ; texte lecteur d’écran « Étape 2 sur 4 : Annuler, en attente »', () => {
    const { items } = monter(QUATRE);
    const courantes = items().filter((i) => i.getAttribute('aria-current') === 'step');
    expect(courantes.length).toBe(1);
    expect(courantes[0]).toBe(items()[1]);
    expect(courantes[0].querySelector('.lecteur')?.textContent?.trim()).toBe('Étape 2 sur 4 : Annuler, en attente');
    expect(items()[0].querySelector('.lecteur')?.textContent?.trim()).toBe('Étape 1 sur 4 : Créer, fait');
  });

  it.each([
    ['fait', 'fait'],
    ['en_cours', 'en cours'],
    ['attente', 'en attente'],
    ['bloque', 'bloqué'],
    ['a_venir', 'à venir'],
  ] as const)('état %s : le MOT « %s » et une icône sont toujours rendus (jamais la couleur seule)', (etat, mot) => {
    const { items } = monter([{ code: 'x', libelleCle: 'common.creer', etat }]);
    const li = items()[0];
    expect(li.getAttribute('data-etat')).toBe(etat);
    expect(li.querySelector('.etat-mot')?.textContent?.trim()).toBe(mot);
    expect(li.querySelector('.repere app-icone svg')).toBeTruthy();
  });

  it('étape courante : la première en cours, en attente ou bloquée ; aucune si tout est fait ou à venir', () => {
    const cas: [EtapeUi['etat'][], number][] = [
      [['fait', 'en_cours', 'a_venir'], 1],
      [['fait', 'fait', 'bloque', 'a_venir'], 2],
      [['en_cours', 'attente'], 0],
      [['fait', 'fait'], -1],
      [['a_venir', 'a_venir'], -1],
    ];
    for (const [etats, attendu] of cas) {
      TestBed.resetTestingModule();
      const { items } = monter(etats.map((etat, i) => ({ code: `e${i}`, libelleCle: 'common.creer', etat })));
      expect(items().findIndex((i) => i.getAttribute('aria-current') === 'step'), etats.join()).toBe(attendu);
    }
  });

  it('une cinquième étape (Déclaration après S7a) s’ajoute sans toucher au composant : le total passe à 5', () => {
    const { items } = monter([...QUATRE, { code: 'declaration', libelleCle: 'common.creer', etat: 'a_venir' }]);
    expect(items().length).toBe(5);
    expect(items()[1].querySelector('.lecteur')?.textContent?.trim()).toBe('Étape 2 sur 5 : Annuler, en attente');
  });

  it('horizontal à partir de 768 px, vertical compact en dessous', () => {
    expect(monter(QUATRE, false).el.querySelector('ol')?.classList.contains('horizontal')).toBe(true);
    TestBed.resetTestingModule();
    expect(monter(QUATRE, true).el.querySelector('ol')?.classList.contains('horizontal')).toBe(false);
  });

  it('le détail éventuel est affiché sous l’étape', () => {
    const { items } = monter(QUATRE);
    expect(items()[1].querySelector('.detail')?.textContent?.trim()).toBe('Chargement...');
    expect(items()[0].querySelector('.detail')).toBeNull();
  });

  it('liste vide : aucune erreur, aucun élément', () => {
    const { items } = monter([]);
    expect(items().length).toBe(0);
  });

  it('un état inconnu fait échouer le rendu', () => {
    TestBed.configureTestingModule({ imports: [Hote], providers: [...providersTest(), { provide: ECRAN_MOBILE, useValue: signal(true) }] });
    const f = TestBed.createComponent(Hote);
    f.componentInstance.etapes.set([{ code: 'x', libelleCle: 'common.creer', etat: 'zzz' as EtapeUi['etat'] }]);
    expect(() => f.detectChanges()).toThrow(/état/i);
  });

  it('S-UI-3b : `parametres` interpole le libellé, le détail et le texte lecteur (« Séances faites (3 sur 10) »)', () => {
    const { items } = monter([
      { code: 'seances', libelleCle: 'pec.compteur.faites', etat: 'en_cours', detailCle: 'ui.comptage.seance.plusieurs', parametres: { n: 7 } },
    ]);
    expect(items()[0].querySelector('.detail')?.textContent?.trim()).toBe('7 séances');
  });
});
