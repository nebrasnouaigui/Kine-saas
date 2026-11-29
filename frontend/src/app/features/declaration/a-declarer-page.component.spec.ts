import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { afterEach } from 'vitest';
import { ID_DECLARATION, URL_A_DECLARER, URL_DECLARATIONS, aDeclarer, declaration, idFacture, item } from '../../testing/declaration.fixtures';
import { chargerTraductionsFr, connecterEn, KINE, SECRETAIRE, providersTest } from '../../testing/fixtures';
import { CENTRES, URL_CENTRES } from '../../testing/pec.fixtures';
import { Moi } from '../../core/api/models';
import { ADeclarerPageComponent } from './a-declarer-page.component';

@Component({ template: '' })
class Vide {}

describe('ADeclarerPageComponent (L1.9 mode essai, L1.11 alerte « à déclarer », regroupement par bureau)', () => {
  let fixture: ComponentFixture<ADeclarerPageComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const texte = (id: string) => q(id)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  const TROIS = aDeclarer({
    items: [
      item(4, { bureauCnam: '13', pecCode: '13/2026/0002', ancienneteJours: 5 }),
      item(1, { ancienneteJours: 45, enAlerte: true }),
      item(3, { ancienneteJours: 12 }),
    ],
  });

  async function monter(r: ReturnType<typeof aDeclarer> | null = TROIS, moi: Moi = KINE) {
    await TestBed.configureTestingModule({ imports: [ADeclarerPageComponent], providers: providersTest([{ path: '**', component: Vide }]) }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(moi);
    fixture = TestBed.createComponent(ADeclarerPageComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    if (r) {
      http.expectOne(URL_A_DECLARER).flush(r);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('regroupe par bureau (un groupe par bureau, bureau avec son nom) ; les factures du groupe sont dans l’ordre reçu', async () => {
    await monter();
    const groupes = Array.from(el.querySelectorAll('[data-testid^="a-declarer-bureau-"]')).map((g) => g.getAttribute('data-testid'));
    expect(groupes).toEqual(['a-declarer-bureau-13', 'a-declarer-bureau-99']);
    expect(texte('a-declarer-bureau-13')).toContain('13 (Ben Arous)');
    expect(texte('a-declarer-bureau-99')).toContain('99 (bureau inconnu)');
    expect(q('a-declarer-bureau-99')!.querySelectorAll('[data-testid^="a-declarer-ligne-"]')).toHaveLength(2);
    expect(q('a-declarer-bureau-13')!.querySelectorAll('[data-testid^="a-declarer-ligne-"]')).toHaveLength(1);
  });

  it('chaque facture : patient, code PEC, numéro, nombre de séances, total, ancienneté en jours ; aucune donnée de santé', async () => {
    await monter();
    const l = q(`a-declarer-ligne-${idFacture(1)}`)!;
    for (const t of ['Patient Fictif 1', '99/2026/0001', '0001/2026', '10 séances', '115,000 DT', 'Dernière séance il y a 45 jours']) expect(l.textContent, t).toContain(t);
    expect(el.textContent).not.toMatch(/\b(declaration|common|error)\.[A-Za-z]/);
  });

  it('l’alerte (plus de N jours) : badge « En alerte » (mot + icône + data-code) sur la facture en alerte SEULEMENT ; data-alerte pour les e2e', async () => {
    await monter();
    expect(q(`a-declarer-ligne-${idFacture(1)}`)!.querySelector('[data-code="EN_ALERTE"]')).toBeTruthy();
    expect(q(`a-declarer-ligne-${idFacture(1)}`)!.getAttribute('data-alerte')).toBe('true');
    expect(q(`a-declarer-ligne-${idFacture(3)}`)!.querySelector('[data-code="EN_ALERTE"]')).toBeNull();
    expect(q(`a-declarer-ligne-${idFacture(3)}`)!.getAttribute('data-alerte')).toBe('false');
  });

  it('résumé : nombre à déclarer, nombre en alerte et seuil du cabinet ; aucune échéance légale', async () => {
    await monter();
    expect(texte('a-declarer-resume')).toBe('À déclarer : 3. En alerte (dernière séance il y a plus de 30 jours) : 1.');
    expect(el.textContent).not.toMatch(/délai légal|échéance|date limite/i);
  });

  it('ancienneté 0 : « aujourd’hui » ; 1 jour : « il y a 1 jour » (singulier)', async () => {
    await monter(aDeclarer({ items: [item(1, { ancienneteJours: 0 }), item(3, { ancienneteJours: 1 })] }));
    expect(q(`a-declarer-ligne-${idFacture(1)}`)!.textContent).toContain("Dernière séance aujourd'hui");
    expect(q(`a-declarer-ligne-${idFacture(3)}`)!.textContent).toContain('Dernière séance il y a 1 jour');
    expect(q(`a-declarer-ligne-${idFacture(3)}`)!.textContent).not.toContain('1 jours');
  });

  it('mode essai : le message dit que les factures d’essai ne se déclarent pas, avec le nombre de factures d’essai non proposées', async () => {
    await monter(aDeclarer({ modeEssai: true, nbEssaiIgnorees: 2, items: [] }));
    expect(texte('a-declarer-mode-essai')).toContain("les factures d'essai ne se déclarent pas");
    expect(texte('a-declarer-essai-ignorees')).toBe("2 factures d'essai ne sont pas proposées.");
    expect(q('a-declarer-vide')).toBeTruthy();
  });

  it('hors mode essai : pas de message d’essai ; une facture d’essai ignorée est dite au singulier', async () => {
    await monter(aDeclarer({ nbEssaiIgnorees: 1, items: [item(1)] }));
    expect(q('a-declarer-mode-essai')).toBeNull();
    expect(texte('a-declarer-essai-ignorees')).toBe("1 facture d'essai n'est pas proposée.");
  });

  it('rien à déclarer : état vide piloté par la table (data-code A_DECLARER), le résumé est absent', async () => {
    await monter(aDeclarer({ items: [] }));
    expect(q('a-declarer-vide')?.getAttribute('data-code')).toBe('A_DECLARER');
    expect(q('a-declarer-resume')).toBeNull();
  });

  it('liste tronquée à 500 : le message le dit', async () => {
    await monter(aDeclarer({ tronque: true, items: [item(1)] }));
    expect(texte('a-declarer-tronque')).toContain('limitée à 500 factures');
  });

  it('« Préparer une déclaration » (par bureau) : crée le brouillon DU BUREAU du groupe puis l’ouvre : un clic, pas de formulaire', async () => {
    await monter();
    q<HTMLButtonElement>('a-declarer-creer-99')!.click();
    const r = http.expectOne(URL_DECLARATIONS);
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ bureauCnam: '99' });
    r.flush(declaration({ bureauCnam: '99' }), { status: 201, statusText: 'Created' });
    await maj();
    await fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe(`/declarations/${ID_DECLARATION}`);
  });

  it('création refusée : message de déblocage près des groupes, on reste sur la page', async () => {
    await monter();
    q<HTMLButtonElement>('a-declarer-creer-13')!.click();
    http.expectOne(URL_DECLARATIONS).flush({ status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'bureauCnam', code: 'REQUIRED' }] }, { status: 400, statusText: 'KO' });
    await maj();
    expect(q('a-declarer-erreur')).toBeTruthy();
    expect(TestBed.inject(Router).url).toBe('/');
  });

  it('un double clic n’envoie qu’UNE création', async () => {
    await monter();
    const b = q<HTMLButtonElement>('a-declarer-creer-99')!;
    b.click();
    b.click();
    http.expectOne(URL_DECLARATIONS).flush(declaration(), { status: 201, statusText: 'Created' });
    await maj();
  });

  it('sans la permission (secrétaire) : aucun bouton de création, « À faire par le kiné » ; la liste reste lisible', async () => {
    await monter(TROIS, SECRETAIRE);
    expect(q('a-declarer-creer-99')).toBeNull();
    expect(q('a-declarer-bureau-99')!.querySelector('[data-testid="action-reservee"]')?.textContent).toContain('À faire par le kiné');
  });

  it('erreur de chargement : message de déblocage et « Réessayer » qui relit', async () => {
    await monter(null);
    http.expectOne(URL_A_DECLARER).flush({ status: 500, code: 'ERREUR' }, { status: 500, statusText: 'KO' });
    await maj();
    expect(q('a-declarer-erreur')).toBeTruthy();
    q<HTMLButtonElement>('a-declarer-reessayer')!.click();
    http.expectOne(URL_A_DECLARER).flush(aDeclarer({ items: [] }));
    await maj();
    expect(q('a-declarer-erreur')).toBeNull();
  });

  it('un lien mène à la liste des déclarations', async () => {
    await monter();
    expect(q<HTMLAnchorElement>('a-declarer-liste')!.getAttribute('href')).toBe('/declarations');
  });
});
