import { HttpErrorResponse } from '@angular/common/http';
import { HttpTestingController } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { afterEach, vi } from 'vitest';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { aujourdhuiCabinet } from '../../core/i18n/dates-cabinet';
import {
  URL_CLOTURE, URL_CONFIRMATION, URL_DEPOT, declaration, declarationConfirmee, declarationDeposee, declarationTerminee, idFacture,
} from '../../testing/declaration.fixtures';
import { chargerTraductionsFr, connecterEn, KINE, providersTest } from '../../testing/fixtures';
import { GesteDeclaration, GesteDeclarationDialogComponent } from './geste-declaration-dialog.component';

/**
 * T4 et T5 : les trois dialogues IRRÉVERSIBLES (confirmer, déposer, terminer). Libellés d'ACTION (jamais « OK »), l'irréversibilité dite clairement, le dépôt dit « définitif »,
 * la clôture ne parle jamais de remboursement, le jour du dépôt par défaut = le jour du cabinet.
 */
describe('GesteDeclarationDialogComponent (U3b.7 : gestes irréversibles)', () => {
  const close = vi.fn();
  let fixture: ComponentFixture<GesteDeclarationDialogComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const texte = (id: string) => q(id)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const jourCabinet = () => aujourdhuiCabinet(TestBed.inject(CabinetStore).fuseau());
  const fr = (iso: string) => iso.split('-').reverse().join('/');

  async function monter(geste: GesteDeclaration, d = geste === 'confirmer' ? declaration({ resume: declarationConfirmee().resume, lignes: declarationConfirmee().lignes }) : geste === 'deposer' ? declarationConfirmee() : declarationDeposee()) {
    close.mockReset();
    await TestBed.configureTestingModule({
      imports: [GesteDeclarationDialogComponent],
      providers: [...providersTest(), { provide: MAT_DIALOG_DATA, useValue: { geste, declaration: d } }, { provide: MatDialogRef, useValue: { close } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(KINE);
    fixture = TestBed.createComponent(GesteDeclarationDialogComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    await maj();
  }
  const cliquer = async (id: string) => {
    q<HTMLButtonElement>(id)!.click();
    await maj();
  };
  const refuser = async (req: ReturnType<HttpTestingController['expectOne']>, status: number, corps: Record<string, unknown>) => {
    req.flush(corps, { status, statusText: 'x' });
    await maj();
  };
  afterEach(() => http.verify());

  describe('libellés d’action, jamais « OK » (U3b.7)', () => {
    it.each([
      ['confirmer', 'Confirmer la déclaration'],
      ['deposer', 'Déposer définitivement'],
      ['terminer', 'Terminer la déclaration'],
    ] as const)('%s : le bouton dit l’action (« %s »), l’autre bouton dit « Annuler » ; ni « OK », ni « Oui », ni « Valider »', async (geste, libelle) => {
      await monter(geste);
      expect(texte('geste-confirmer')).toBe(libelle);
      expect(texte('geste-annuler')).toBe('Annuler');
      const boutons = [...el.querySelectorAll('button')].map((b) => b.textContent!.trim());
      for (const b of boutons) expect(b).not.toMatch(/^(ok|oui|non|valider|confirmer)$/i);
      expect(el.textContent).not.toMatch(/\b(declaration|common|error|validation)\.[A-Za-z]/);
    });

    it.each(['confirmer', 'deposer', 'terminer'] as const)('%s : l’irréversibilité est DITE (« ne peut pas être annulé ») dans un bloc d’attention', async (geste) => {
      await monter(geste);
      expect(texte('geste-irreversible')).toMatch(/ne peu(t|vent) pas être annulé/i);
      expect(q('geste-irreversible')!.getAttribute('data-nuance')).toBe('attention');
    });

    it('déposer : le texte dit « définitif » et que les prises en charge ne pourront plus être modifiées', async () => {
      await monter('deposer');
      expect(texte('geste-irreversible')).toMatch(/définitif/i);
      expect(texte('geste-irreversible')).toMatch(/ne pourront plus être modifiées/i);
    });

    it('terminer : jamais « remboursée » ni « acceptée » ; dit que la clôture ne change rien aux prises en charge', async () => {
      await monter('terminer');
      expect(el.textContent).not.toMatch(/rembours|accept/i);
      expect(texte('geste-irreversible')).toMatch(/ne change rien/i);
    });

    it('déposer : ne dit jamais « acceptée » ni « validée par la CNAM »', async () => {
      await monter('deposer');
      expect(el.textContent).not.toMatch(/accept|valid[ée]e? par/i);
    });

    it('l’explication rappelle ce qu’on engage : nombre de factures, total TTC et bureau', async () => {
      await monter('confirmer');
      expect(texte('geste-explication')).toContain('2 factures');
      expect(texte('geste-explication')).toContain('230,000 DT');
      expect(texte('geste-explication')).toContain('99');
    });
  });

  describe('annuler et double clic', () => {
    it('« Annuler » ferme sans valeur et n’envoie AUCUNE requête', async () => {
      await monter('confirmer');
      await cliquer('geste-annuler');
      expect(close).toHaveBeenCalledWith();
      http.expectNone(URL_CONFIRMATION());
    });

    it('un double clic n’envoie qu’UNE requête', async () => {
      await monter('confirmer');
      q<HTMLButtonElement>('geste-confirmer')!.click();
      q<HTMLButtonElement>('geste-confirmer')!.click();
      await maj();
      http.expectOne(URL_CONFIRMATION()).flush(declarationConfirmee());
    });
  });

  describe('T4 confirmer', () => {
    it('POST …/confirmation sans corps ; la déclaration confirmée (code DEC) est rendue au parent', async () => {
      await monter('confirmer');
      await cliquer('geste-confirmer');
      const r = http.expectOne(URL_CONFIRMATION());
      expect(r.request.method).toBe('POST');
      expect(r.request.body).toBeNull();
      r.flush(declarationConfirmee());
      await maj();
      expect(close).toHaveBeenCalledWith({ declaration: declarationConfirmee() });
    });

    it('409 DECLARATION_VIDE : message de déblocage, le dialogue reste ouvert ; le lien « Ajouter des factures » ferme avec la suite « ajouter »', async () => {
      await monter('confirmer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_CONFIRMATION()), 409, { status: 409, code: 'DECLARATION_VIDE' });
      expect(q('geste-erreur')!.getAttribute('data-code')).toBe('DECLARATION_VIDE');
      expect(close).not.toHaveBeenCalled();
      q<HTMLElement>('deblocage-action')!.click();
      expect(close).toHaveBeenCalledWith({ suite: 'ajouter' });
    });

    it('409 DECLARATION_INCOMPLETE : la liste des factures concernées (numéro, patient, raison en mots), rien ne ferme, le bouton redevient actif', async () => {
      await monter('confirmer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_CONFIRMATION()), 409, {
        status: 409, code: 'DECLARATION_INCOMPLETE', factures: [{ factureId: idFacture(1), raison: 'ANNULEE' }, { factureId: idFacture(3), raison: 'BUREAU_DIFFERENT' }, { factureId: idFacture(9), raison: 'RAISON_FUTURE' }],
      });
      expect(q('geste-erreur')!.getAttribute('data-code')).toBe('DECLARATION_INCOMPLETE');
      expect(q('geste-erreur')!.getAttribute('data-raison')).toBeNull();
      const lignes = [...el.querySelectorAll('[data-testid^="geste-incomplete-"]')].map((l) => l.textContent!.replace(/\s+/g, ' ').trim());
      expect(lignes).toHaveLength(3);
      expect(lignes[0]).toContain('0001/2026');
      // Le numéro (chiffres et barres obliques) reste lisible dans une phrase en arabe : isolé en LTR.
      const bdi = el.querySelector('[data-testid^="geste-incomplete-"] bdi')!;
      expect(bdi.getAttribute('dir')).toBe('ltr');
      expect(bdi.textContent!.trim()).toBe('0001/2026');
      expect(lignes[0]).toContain('Patient Fictif 1');
      expect(lignes[0]).toMatch(/annulée/i);
      expect(lignes[1]).toMatch(/autre bureau|bureau/i);
      expect(lignes[2]).not.toMatch(/\bdeclaration\./); // raison inconnue : texte générique, jamais une clé brute
      expect(lignes[2]).toContain(idFacture(9).slice(0, 8)); // facture absente de l'écran : repère abrégé
      expect(close).not.toHaveBeenCalled();
      expect(q<HTMLButtonElement>('geste-confirmer')!.disabled).toBe(false);
    });

    it('409 TRANSITION_INTERDITE (état périmé) : message PROPRE À LA DÉCLARATION et « Recharger » qui ferme avec la suite « recharger »', async () => {
      await monter('confirmer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_CONFIRMATION()), 409, { status: 409, code: 'TRANSITION_INTERDITE' });
      expect(q('geste-erreur')!.getAttribute('data-code')).toBe('TRANSITION_INTERDITE');
      expect(q('geste-erreur')!.getAttribute('data-raison')).toBe('DECLARATION');
      expect(texte('geste-erreur')).not.toMatch(/PEC a changé/);
      el.querySelector<HTMLElement>('[data-action="deblocage-recharger"]')!.click();
      expect(close).toHaveBeenCalledWith({ suite: 'recharger' });
    });

    it('erreur réseau : message de déblocage, le bouton redevient actif (on peut réessayer)', async () => {
      await monter('confirmer');
      await cliquer('geste-confirmer');
      http.expectOne(URL_CONFIRMATION()).error(new ProgressEvent('error'), { status: 0 });
      await maj();
      expect(q('geste-erreur')!.getAttribute('data-code')).toBe('NETWORK');
      expect(q<HTMLButtonElement>('geste-confirmer')!.disabled).toBe(false);
    });
  });

  describe('T5 déposer', () => {
    it('le jour du dépôt vaut par défaut le JOUR DU CABINET ; la requête l’envoie tel quel', async () => {
      await monter('deposer');
      expect(q<HTMLInputElement>('geste-date')!.value).toBe(jourCabinet());
      await cliquer('geste-confirmer');
      const r = http.expectOne(URL_DEPOT());
      expect(r.request.method).toBe('POST');
      expect(r.request.body).toEqual({ dateDepot: jourCabinet() });
      r.flush(declarationDeposee());
      await maj();
      expect(close).toHaveBeenCalledWith({ declaration: declarationDeposee() });
    });

    it('un jour choisi est envoyé ; la fenêtre native est bornée par le jour de la confirmation et par aujourd’hui', async () => {
      await monter('deposer');
      const i = q<HTMLInputElement>('geste-date')!;
      expect(i.min).toBe('2026-11-26');
      expect(i.max).toBe(jourCabinet());
      i.value = '2026-11-27';
      i.dispatchEvent(new Event('input'));
      await cliquer('geste-confirmer');
      expect(http.expectOne(URL_DEPOT()).request.body).toEqual({ dateDepot: '2026-11-27' });
    });

    it('jour effacé : message « Indiquez le jour du dépôt », AUCUN appel', async () => {
      await monter('deposer');
      const i = q<HTMLInputElement>('geste-date')!;
      i.value = '';
      i.dispatchEvent(new Event('input'));
      await cliquer('geste-confirmer');
      expect(texte('geste-date-erreur')).toContain('Indiquez le jour du dépôt');
      http.expectNone(URL_DEPOT());
    });

    it('400 dateDepot OUT_OF_RANGE : message à côté du champ avec les bornes du serveur (jj/mm/aaaa), le dialogue reste ouvert', async () => {
      await monter('deposer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_DEPOT()), 400, {
        status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'dateDepot', code: 'OUT_OF_RANGE', params: { min: '2026-11-26', max: '2026-11-29' } }],
      });
      expect(texte('geste-date-erreur')).toContain(`${fr('2026-11-26')}`);
      expect(texte('geste-date-erreur')).toContain(`${fr('2026-11-29')}`);
      // Ordre exact : min puis max (des bornes inversées affichent « entre le 29 et le 26 »).
      expect(texte('geste-date-erreur')).toContain(`entre le ${fr('2026-11-26')} et le ${fr('2026-11-29')}`);
      expect(close).not.toHaveBeenCalled();
      expect(q<HTMLButtonElement>('geste-confirmer')!.disabled).toBe(false);
    });

    it('400 sans bornes exploitables : message générique de champ, jamais une clé brute', async () => {
      await monter('deposer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_DEPOT()), 400, { status: 400, code: 'VALIDATION_ERROR', errors: [{ field: 'dateDepot', code: 'INVALID_FORMAT' }] });
      expect(texte('geste-date-erreur').length).toBeGreaterThan(5);
      expect(texte('geste-date-erreur')).not.toMatch(/\b(validation|declaration)\.[A-Za-z]/);
    });

    it('409 DECLARATION_INCOMPLETE au dépôt (PEC non déposable) : variante SANS ISSUE (raison DEPOT), liste des factures, aucun « retirer » proposé', async () => {
      await monter('deposer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_DEPOT()), 409, { status: 409, code: 'DECLARATION_INCOMPLETE', factures: [{ factureId: idFacture(1), raison: 'PEC_NON_DEPOSABLE' }] });
      expect(q('geste-erreur')!.getAttribute('data-raison')).toBe('DEPOT');
      expect(texte('geste-incomplete-' + idFacture(1))).toMatch(/prise en charge/i);
      expect(el.textContent).not.toMatch(/retirer/i);
    });

    it('409 TRANSITION_INTERDITE (déjà déposée par un autre onglet) : message de la déclaration et « Recharger »', async () => {
      await monter('deposer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_DEPOT()), 409, { status: 409, code: 'TRANSITION_INTERDITE' });
      expect(q('geste-erreur')!.getAttribute('data-raison')).toBe('DECLARATION');
      el.querySelector<HTMLElement>('[data-action="deblocage-recharger"]')!.click();
      expect(close).toHaveBeenCalledWith({ suite: 'recharger' });
    });
  });

  describe('T5 terminer', () => {
    it('POST …/cloture sans corps ; la déclaration terminée est rendue au parent ; aucun champ de saisie', async () => {
      await monter('terminer');
      expect(q('geste-date')).toBeNull();
      await cliquer('geste-confirmer');
      const r = http.expectOne(URL_CLOTURE());
      expect(r.request.method).toBe('POST');
      expect(r.request.body).toBeNull();
      r.flush(declarationTerminee());
      await maj();
      expect(close).toHaveBeenCalledWith({ declaration: declarationTerminee() });
    });

    it('409 TRANSITION_INTERDITE : message de la déclaration', async () => {
      await monter('terminer');
      await cliquer('geste-confirmer');
      await refuser(http.expectOne(URL_CLOTURE()), 409, { status: 409, code: 'TRANSITION_INTERDITE' });
      expect(q('geste-erreur')!.getAttribute('data-raison')).toBe('DECLARATION');
    });

    it('l’erreur HTTP brute n’est jamais montrée', async () => {
      await monter('terminer');
      await cliquer('geste-confirmer');
      http.expectOne(URL_CLOTURE()).flush('boom', { status: 500, statusText: 'Server Error' });
      await maj();
      expect(el.textContent).not.toContain('boom');
      expect(new HttpErrorResponse({ status: 500 }).status).toBe(500);
    });
  });
});
