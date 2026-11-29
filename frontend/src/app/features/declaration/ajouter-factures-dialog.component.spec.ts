import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { Declaration } from '../../core/api/declaration.models';
import { ID_DECLARATION, ID_DECLARATION_2, URL_AJOUT, URL_PROPOSEES, aDeclarer, declaration, declarationDeuxFactures, idFacture, item } from '../../testing/declaration.fixtures';
import { chargerTraductionsFr, connecterEn, KINE, providersTest } from '../../testing/fixtures';
import { AjouterFacturesDialogComponent } from './ajouter-factures-dialog.component';

describe('AjouterFacturesDialogComponent (L1.2 sélection, L1.4 bornes et refus, L1.9 mode essai)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<AjouterFacturesDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const case_ = (n: number) => q<HTMLInputElement>(`ajout-facture-${idFacture(n)}`)!;
  const cocher = async (n: number) => {
    case_(n).click();
    await maj();
  };
  const confirmer = () => q<HTMLButtonElement>('ajout-confirmer')!.click();

  async function monter(proposees: ReturnType<typeof aDeclarer> | null = aDeclarer({ items: [item(1), item(3, { enAlerte: true, ancienneteJours: 45 })] }), d: Declaration = declaration()) {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [AjouterFacturesDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { declaration: d } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(KINE);
    fixture = TestBed.createComponent(AjouterFacturesDialogComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    if (proposees) {
      http.expectOne(URL_PROPOSEES(d.id)).flush(proposees);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('liste exactement les factures proposées pour le bureau : patient, code PEC, numéro, date, séances, total ; GET unique', async () => {
    await monter();
    expect(q('ajout-aide')?.textContent).toContain('bureau 99');
    const l = q(`ajout-ligne-${idFacture(1)}`)!;
    expect(l.textContent).toContain('Patient Fictif 1');
    expect(l.textContent).toContain('99/2026/0001');
    expect(l.textContent).toContain('0001/2026');
    expect(l.textContent).toContain('20/11/2026');
    expect(l.textContent).toContain('115,000 DT');
    expect(q(`ajout-ligne-${idFacture(3)}`)).toBeTruthy();
    expect(el.textContent).not.toMatch(/\b(declaration|common|error)\.[A-Za-z]/);
  });

  it('la facture en alerte porte un badge « En alerte » (mot + icône) ; l’autre non', async () => {
    await monter();
    expect(q(`ajout-ligne-${idFacture(3)}`)!.querySelector('[data-code="EN_ALERTE"]')).toBeTruthy();
    expect(q(`ajout-ligne-${idFacture(1)}`)!.querySelector('[data-code="EN_ALERTE"]')).toBeNull();
  });

  it('rien de choisi : « Ajouter » est désactivé ET dit pourquoi (jamais un bouton grisé muet)', async () => {
    await monter();
    expect(q<HTMLButtonElement>('ajout-confirmer')!.disabled).toBe(true);
    expect(q('ajout-raison')?.textContent).toContain('Choisissez au moins une facture');
  });

  it('choisir deux factures : le bouton dit « Ajouter 2 factures » ; POST {factureIds} ; ferme avec la déclaration à jour', async () => {
    await monter();
    await cocher(1);
    expect(q('ajout-confirmer')?.textContent).toContain('Ajouter 1 facture');
    await cocher(3);
    expect(q('ajout-confirmer')?.textContent).toContain('Ajouter 2 factures');
    expect(q('ajout-selection')?.textContent).toContain('2 factures choisies');
    confirmer();
    const r = http.expectOne(URL_AJOUT());
    expect(r.request.method).toBe('POST');
    expect(r.request.body).toEqual({ factureIds: [idFacture(1), idFacture(3)] });
    r.flush(declarationDeuxFactures());
    await maj();
    expect(close).toHaveBeenCalledWith(declarationDeuxFactures());
  });

  it('« Tout sélectionner » coche tout, puis « Tout désélectionner » décoche', async () => {
    await monter();
    q<HTMLButtonElement>('ajout-tout')!.click();
    await maj();
    expect(case_(1).checked && case_(3).checked).toBe(true);
    expect(q('ajout-tout')?.textContent).toContain('Tout désélectionner');
    q<HTMLButtonElement>('ajout-tout')!.click();
    await maj();
    expect(case_(1).checked || case_(3).checked).toBe(false);
  });

  it('borne de 50 par ajout : « Tout sélectionner » s’arrête à 50 ; les suivantes sont désactivées avec la raison', async () => {
    await monter(aDeclarer({ items: Array.from({ length: 60 }, (_, i) => item(i + 1)) }));
    q<HTMLButtonElement>('ajout-tout')!.click();
    await maj();
    expect(el.querySelectorAll('input[type="checkbox"]:checked')).toHaveLength(50);
    expect(case_(51).disabled).toBe(true);
    expect(case_(1).disabled).toBe(false);
    expect(q('ajout-limite')?.textContent).toContain('Au plus 50 factures à la fois');
    confirmer();
    const r = http.expectOne(URL_AJOUT());
    expect(r.request.body.factureIds).toHaveLength(50);
    r.flush(declaration());
  });

  it('borne de 200 par déclaration : une déclaration à 198 factures n’en accepte que 2 de plus', async () => {
    const d = declaration({ resume: { nbFactures: 198, totalTtcMillimes: 0, totalHtMillimes: 0, totalTvaMillimes: 0 } });
    await monter(aDeclarer({ items: [item(1), item(2), item(3)] }), d);
    expect(q('ajout-capacite')?.textContent).toContain('encore recevoir 2 factures');
    q<HTMLButtonElement>('ajout-tout')!.click();
    await maj();
    expect(el.querySelectorAll('input[type="checkbox"]:checked')).toHaveLength(2);
    expect(case_(3).disabled).toBe(true);
  });

  it('des factures d’un autre bureau : le nombre est dit, avec un lien vers « À déclarer »', async () => {
    await monter(aDeclarer({ items: [item(1)], nbAutreBureau: 2 }));
    expect(q('ajout-autre-bureau')?.textContent).toContain('2 autres factures sont d\'un autre bureau');
    expect(q<HTMLAnchorElement>('ajout-voir-a-declarer')?.getAttribute('href')).toBe('/declarations/a-declarer');
  });

  it('aucune facture proposée : message dédié, pas de bouton « Ajouter »', async () => {
    await monter(aDeclarer({ items: [] }));
    expect(q('ajout-vide')?.textContent).toContain('Aucune facture à ajouter pour le bureau 99');
    expect(q('ajout-confirmer')).toBeNull();
  });

  it('mode essai : le message dit que les factures d’essai ne se déclarent pas', async () => {
    await monter(aDeclarer({ items: [], modeEssai: true, nbEssaiIgnorees: 3 }));
    expect(q('ajout-mode-essai')?.textContent).toContain("les factures d'essai ne se déclarent pas");
  });

  it('409 BUREAU_DIFFERENT : message de déblocage avec le lien « Créer une déclaration » ; la boîte reste ouverte, la sélection est conservée', async () => {
    await monter();
    await cocher(1);
    confirmer();
    http.expectOne(URL_AJOUT()).flush({ status: 409, code: 'BUREAU_DIFFERENT', bureauDeclaration: '99', bureauFacture: '13' }, { status: 409, statusText: 'KO' });
    await maj();
    const m = q('ajout-erreur')!;
    expect(m.getAttribute('data-code')).toBe('BUREAU_DIFFERENT');
    expect(m.querySelector('a')?.getAttribute('href')).toBe('/declarations');
    expect(close).not.toHaveBeenCalled();
    expect(case_(1).checked).toBe(true);
    expect(q<HTMLButtonElement>('ajout-confirmer')!.disabled).toBe(false);
  });

  it('409 FACTURE_DEJA_DECLAREE (brouillon) : le lien mène à l’AUTRE déclaration', async () => {
    await monter();
    await cocher(1);
    confirmer();
    http.expectOne(URL_AJOUT()).flush({ status: 409, code: 'FACTURE_DEJA_DECLAREE', raison: 'BROUILLON', declarationId: ID_DECLARATION_2 }, { status: 409, statusText: 'KO' });
    await maj();
    const m = q('ajout-erreur')!;
    expect([m.getAttribute('data-code'), m.getAttribute('data-raison')]).toEqual(['FACTURE_DEJA_DECLAREE', 'BROUILLON']);
    expect(m.querySelector('a')?.getAttribute('href')).toBe(`/declarations/${ID_DECLARATION_2}`);
  });

  it('409 DECLARATION_PLEINE : message de déblocage (créer une seconde déclaration)', async () => {
    await monter();
    await cocher(1);
    confirmer();
    http.expectOne(URL_AJOUT()).flush({ status: 409, code: 'DECLARATION_PLEINE' }, { status: 409, statusText: 'KO' });
    await maj();
    expect(q('ajout-erreur')?.getAttribute('data-code')).toBe('DECLARATION_PLEINE');
    expect(q('ajout-erreur')?.textContent).toContain('seconde déclaration');
  });

  it('un double clic sur « Ajouter » n’envoie qu’UNE requête', async () => {
    await monter();
    await cocher(1);
    confirmer();
    confirmer();
    http.expectOne(URL_AJOUT()).flush(declarationDeuxFactures());
    await maj();
  });

  it('échec du chargement des propositions : message de déblocage et « Réessayer »', async () => {
    await monter(null);
    http.expectOne(URL_PROPOSEES(ID_DECLARATION)).flush({ status: 500, code: 'ERREUR' }, { status: 500, statusText: 'KO' });
    await maj();
    expect(q('ajout-chargement-erreur')).toBeTruthy();
    q<HTMLButtonElement>('ajout-reessayer')!.click();
    http.expectOne(URL_PROPOSEES(ID_DECLARATION)).flush(aDeclarer({ items: [item(1)] }));
    await maj();
    expect(q(`ajout-ligne-${idFacture(1)}`)).toBeTruthy();
  });

  it('« Annuler » ferme sans valeur et sans écrire', async () => {
    await monter();
    q<HTMLButtonElement>('ajout-abandonner')!.click();
    expect(close).toHaveBeenCalledWith();
    http.expectNone(URL_AJOUT());
  });
});
