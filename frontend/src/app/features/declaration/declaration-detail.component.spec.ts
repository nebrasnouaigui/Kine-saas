import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { Declaration } from '../../core/api/declaration.models';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ID_DECLARATION, URL_DECLARATION, URL_RETRAIT, declaration, declarationDeuxFactures, idFacture, ligne } from '../../testing/declaration.fixtures';
import { chargerTraductionsFr, connecterEn, KINE, SECRETAIRE, providersTest } from '../../testing/fixtures';
import { CENTRES, URL_CENTRES } from '../../testing/pec.fixtures';
import { Moi } from '../../core/api/models';
import { DeclarationDetailComponent } from './declaration-detail.component';

describe('DeclarationDetailComponent (L1.3 totaux, L1.6 retrait, L1.12 détail, état brouillon contre confirmé)', () => {
  const dialogOpen = vi.fn();
  let fixture: ComponentFixture<DeclarationDetailComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const texte = (id: string) => q(id)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  async function monter(d: Declaration | null = declaration(), opts: { moi?: Moi; mobile?: boolean } = {}) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [DeclarationDetailComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen } }, { provide: ECRAN_MOBILE, useValue: signal(opts.mobile ?? false) }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(opts.moi ?? KINE);
    fixture = TestBed.createComponent(DeclarationDetailComponent);
    fixture.componentRef.setInput('id', ID_DECLARATION);
    el = fixture.nativeElement;
    fixture.detectChanges();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    if (d) {
      http.expectOne(URL_DECLARATION()).flush(d);
      await maj();
    }
  }
  afterEach(() => http.verify());

  describe('brouillon vide', () => {
    it('titre « Brouillon du jj/mm/aaaa », statut « Brouillon » (data-code), bureau avec son nom, résumé à zéro', async () => {
      await monter();
      expect(texte('declaration-titre')).toBe('Brouillon du 25/11/2026');
      expect(q('declaration-statut')!.querySelector('[data-code="BROUILLON"]')).toBeTruthy();
      expect(texte('declaration-statut')).toContain('Brouillon');
      expect(texte('declaration-bureau')).toContain('99 (bureau inconnu)');
      expect(texte('declaration-resume-nb')).toContain('0 facture');
      expect(texte('declaration-resume-ttc')).toContain('0,000 DT');
      expect(texte('declaration-creee')).toContain('Kiné Démo');
      expect(el.textContent).not.toMatch(/\b(declaration|statut|common|error|deblocage)\.[A-Za-z]/);
    });

    it('état vide dans le tableau : « Cette déclaration est vide » et le bouton principal « Ajouter des factures »', async () => {
      await monter();
      expect(texte('declaration-lignes-vide')).toContain('Cette déclaration est vide');
      expect(texte('declaration-lignes-vide')).toContain('bureau 99');
      expect(texte('declaration-ajouter')).toBe('Ajouter des factures');
      expect(q('declaration-tableau')).toBeNull();
    });

    it('bureau modifiable tant que le brouillon est vide : bouton « Changer le bureau » ; la boîte reçoit la déclaration, le résultat remplace la déclaration', async () => {
      await monter();
      dialogOpen.mockReturnValue({ afterClosed: () => of(declaration({ bureauCnam: '13' })) });
      q<HTMLButtonElement>('declaration-changer-bureau')!.click();
      await maj();
      expect(dialogOpen).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ data: { mode: 'changer', declaration: declaration() } }));
      expect(texte('declaration-bureau')).toContain('13 (Ben Arous)');
      expect(texte('declaration-message')).toContain('Le bureau est changé');
    });

    it('avertissement non bloquant quand le bureau n’est pas dans la liste', async () => {
      await monter(declaration({ avertissements: ['BUREAU_CNAM_INCONNU'] }));
      expect(texte('declaration-avertissement-bureau')).toContain('liste non officielle');
    });
  });

  describe('brouillon avec deux factures', () => {
    it('résumé : 2 factures, TTC 230,000, HT 214,954, TVA 15,046 (valeurs du serveur, jamais recalculées)', async () => {
      await monter(declarationDeuxFactures());
      expect(texte('declaration-resume-nb')).toContain('2 factures');
      expect(texte('declaration-resume-ttc')).toContain('230,000 DT');
      expect(texte('declaration-resume-ht')).toContain('214,954 DT');
      expect(texte('declaration-resume-tva')).toContain('15,046 DT');
      expect(texte('declaration-compteur')).toContain('2 sur 200 factures');
      expect(texte('declaration-resume-aide')).toContain('somme des factures');
    });

    it('tableau (bureau) : patient, code PEC, numéro, date, première et dernière séance, séances, fréquence, total ; numéros et montants isolés en LTR', async () => {
      await monter(declarationDeuxFactures({ lignes: [ligne(1), ligne(3, { frequenceParSemaine: null })] }));
      const l = q(`declaration-ligne-${idFacture(1)}`)!;
      for (const t of ['Patient Fictif 1', '99/2026/0001', '0001/2026', '20/11/2026', '01/10/2026', '28/10/2026', '10', '3 par semaine', '115,000 DT']) expect(l.textContent, t).toContain(t);
      expect(l.querySelector('bdi[dir="ltr"]')).toBeTruthy();
      expect(q(`declaration-ligne-${idFacture(3)}`)!.textContent).toContain('-'); // fréquence absente : « - » (L1.12)
      expect(q('declaration-tableau')!.tagName).toBe('TABLE');
      expect(q('declaration-tableau')!.querySelectorAll('thead th').length).toBeGreaterThanOrEqual(9);
      expect(q('declaration-tableau')!.textContent).not.toMatch(/Type\b/); // la colonne « Type » n'existe pas (H7a-12)
    });

    it('mobile 390 px : le tableau devient une liste de cartes (aucun <table>), mêmes informations et mêmes boutons', async () => {
      await monter(declarationDeuxFactures(), { mobile: true });
      expect(q('declaration-tableau')).toBeNull();
      const c = q(`declaration-carte-${idFacture(1)}`)!;
      expect(c.textContent).toContain('Patient Fictif 1');
      expect(c.textContent).toContain('115,000 DT');
      expect(q(`declaration-retirer-${idFacture(1)}`)).toBeTruthy();
    });

    it('retirer : POST …/retrait (aucun DELETE), la déclaration revient à jour, un message dit que la facture est de nouveau à déclarer', async () => {
      await monter(declarationDeuxFactures());
      q<HTMLButtonElement>(`declaration-retirer-${idFacture(1)}`)!.click();
      const r = http.expectOne(URL_RETRAIT(idFacture(1)));
      expect(r.request.method).toBe('POST');
      r.flush(declaration({ resume: { nbFactures: 1, totalTtcMillimes: 115000, totalHtMillimes: 107477, totalTvaMillimes: 7523 }, lignes: [ligne(3)] }));
      await maj();
      expect(q(`declaration-ligne-${idFacture(1)}`)).toBeNull();
      expect(texte('declaration-resume-ttc')).toContain('115,000 DT');
      expect(texte('declaration-message')).toContain('La facture 0001/2026 est retirée');
      expect(texte('declaration-message')).toContain('de nouveau à déclarer');
    });

    it('le bouton « Retirer » dit quelle facture il retire (aria-label) ; un double clic n’envoie qu’UNE requête', async () => {
      await monter(declarationDeuxFactures());
      const b = q<HTMLButtonElement>(`declaration-retirer-${idFacture(1)}`)!;
      expect(b.getAttribute('aria-label')).toContain('0001/2026');
      b.click();
      b.click();
      http.expectOne(URL_RETRAIT(idFacture(1))).flush(declaration());
      await maj();
    });

    it('409 DECLARATION_FIGEE au retrait : message sans issue près de la cause ; la déclaration reste affichée', async () => {
      await monter(declarationDeuxFactures());
      q<HTMLButtonElement>(`declaration-retirer-${idFacture(1)}`)!.click();
      http.expectOne(URL_RETRAIT(idFacture(1))).flush({ status: 409, code: 'DECLARATION_FIGEE', statut: 'CONFIRMEE' }, { status: 409, statusText: 'KO' });
      await maj();
      expect(q('declaration-erreur')?.getAttribute('data-code')).toBe('DECLARATION_FIGEE');
      expect(q('declaration-erreur')?.getAttribute('data-variante')).toBe('sans-issue');
      expect(q(`declaration-ligne-${idFacture(1)}`)).toBeTruthy();
    });

    it('le bureau n’est plus modifiable dès qu’une facture est dedans (L1.4)', async () => {
      await monter(declarationDeuxFactures());
      expect(q('declaration-changer-bureau')).toBeNull();
    });

    it('« Ajouter des factures » ouvre la boîte avec la déclaration ; le résultat remplace la déclaration et le message compte les factures ajoutées', async () => {
      await monter(declaration());
      dialogOpen.mockReturnValue({ afterClosed: () => of(declarationDeuxFactures()) });
      q<HTMLButtonElement>('declaration-ajouter')!.click();
      await maj();
      expect(dialogOpen).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ data: { declaration: declaration() } }));
      expect(texte('declaration-resume-ttc')).toContain('230,000 DT');
      expect(texte('declaration-message')).toContain('2 factures ajoutées');
      expect(q('declaration-lignes-vide')).toBeNull();
    });

    it('boîte fermée sans valeur (abandon) : rien ne change', async () => {
      await monter(declaration());
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      q<HTMLButtonElement>('declaration-ajouter')!.click();
      await maj();
      expect(q('declaration-message')).toBeNull();
      expect(q('declaration-lignes-vide')).toBeTruthy();
    });

    it('borne de 200 : à 200 factures, « Ajouter » est désactivé ET dit pourquoi', async () => {
      await monter(declarationDeuxFactures({ resume: { nbFactures: 200, totalTtcMillimes: 0, totalHtMillimes: 0, totalTvaMillimes: 0 } }));
      expect(q<HTMLButtonElement>('declaration-ajouter')!.disabled).toBe(true);
      expect(texte('declaration-pleine')).toContain('atteint 200 factures');
    });
  });

  describe('état brouillon contre confirmé (la déclaration figée ne se modifie pas)', () => {
    it.each(['CONFIRMEE', 'DEPOSEE', 'TERMINEE'])('%s : ni « Ajouter », ni « Retirer », ni « Changer le bureau » ; une phrase dit que la déclaration est figée ; le statut est lu dans data-code', async (statut) => {
      await monter(declarationDeuxFactures({ statut, code: { annee: 2026, mois: 11, numero: 1 }, codeAffiche: 'DEC/11/2026/001' }));
      expect(q('declaration-ajouter')).toBeNull();
      expect(q('declaration-changer-bureau')).toBeNull();
      expect(q(`declaration-retirer-${idFacture(1)}`)).toBeNull();
      expect(q('declaration-statut')!.querySelector(`[data-code="${statut}"]`)).toBeTruthy();
      expect(texte('declaration-figee')).toContain("n'est plus un brouillon");
      expect(texte('declaration-titre')).toBe('DEC/11/2026/001');
    });

    it.each(['CONFIRMEE', 'DEPOSEE', 'TERMINEE'])('mobile (cartes) %s : aucun « Retirer » hors brouillon', async (statut) => {
      await monter(declarationDeuxFactures({ statut, code: { annee: 2026, mois: 11, numero: 1 }, codeAffiche: 'DEC/11/2026/001' }), { mobile: true });
      expect(q(`declaration-carte-${idFacture(1)}`)).toBeTruthy();
      expect(q(`declaration-retirer-${idFacture(1)}`)).toBeNull();
      expect(q(`declaration-retirer-${idFacture(3)}`)).toBeNull();
    });

    it('un statut inconnu (futur serveur) est traité comme figé : aucune écriture proposée', async () => {
      await monter(declarationDeuxFactures({ statut: 'ARCHIVEE' }));
      expect(q('declaration-ajouter')).toBeNull();
      expect(q(`declaration-retirer-${idFacture(1)}`)).toBeNull();
      expect(q('declaration-statut')!.querySelector('[data-code="INCONNU"]')).toBeTruthy();
    });

    it('le code DEC est affiché tel quel en LTR', async () => {
      await monter(declarationDeuxFactures({ statut: 'CONFIRMEE', codeAffiche: 'DEC/11/2026/001' }));
      expect(q('declaration-titre')!.querySelector('bdi[dir="ltr"], [dir="ltr"]')).toBeTruthy();
    });
  });

  describe('permissions, 404 et erreurs de chargement', () => {
    it('sans DECLARATION_GERER (secrétaire), le détail ne propose aucune écriture (« À faire par le kiné »), le serveur reste l’autorité', async () => {
      await monter(declarationDeuxFactures(), { moi: SECRETAIRE });
      expect(q(`declaration-retirer-${idFacture(1)}`)).toBeNull();
      expect(q('declaration-changer-bureau')).toBeNull();
      expect(q('declaration-ajouter')).toBeNull();
      expect(q('action-reservee')?.textContent).toContain('À faire par le kiné');
    });

    it('mobile (cartes) : la secrétaire (sans DECLARATION_GERER) n’a aucun « Retirer »', async () => {
      await monter(declarationDeuxFactures(), { moi: SECRETAIRE, mobile: true });
      expect(q(`declaration-carte-${idFacture(1)}`)).toBeTruthy();
      expect(q(`declaration-retirer-${idFacture(1)}`)).toBeNull();
      expect(q(`declaration-retirer-${idFacture(3)}`)).toBeNull();
    });

    it('404 : « introuvable » et un lien de retour, sans détail', async () => {
      await monter(null);
      http.expectOne(URL_DECLARATION()).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'KO' });
      await maj();
      expect(q('declaration-introuvable')).toBeTruthy();
      expect(q<HTMLAnchorElement>('declaration-retour-liste')!.getAttribute('href')).toBe('/declarations');
      expect(q('declaration-titre')).toBeNull();
    });

    it('autre erreur : message de déblocage et « Réessayer » qui relit la déclaration', async () => {
      await monter(null);
      http.expectOne(URL_DECLARATION()).flush({ status: 500, code: 'ERREUR' }, { status: 500, statusText: 'KO' });
      await maj();
      expect(q('declaration-chargement-erreur')).toBeTruthy();
      q<HTMLButtonElement>('declaration-reessayer')!.click();
      http.expectOne(URL_DECLARATION()).flush(declaration());
      await maj();
      expect(q('declaration-titre')).toBeTruthy();
    });

    it('lien de retour vers la liste des déclarations', async () => {
      await monter();
      expect(q<HTMLAnchorElement>('declaration-retour')!.getAttribute('href')).toBe('/declarations');
    });
  });
});
