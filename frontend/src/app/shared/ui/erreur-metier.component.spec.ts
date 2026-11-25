import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ErreurMetierComponent } from './erreur-metier.component';

@Component({
  imports: [ErreurMetierComponent],
  template: `@if (erreur(); as e) {
    <app-erreur-metier [erreur]="e" testid="agenda-erreur-action" />
  }`,
})
class Hote {
  erreur = signal<ErreurMetier | null>({ code: 'SEANCE_FACTUREE', contexte: { cheminLien: '/factures/f1' } });
}

describe('ErreurMetierComponent (U3a.10) : le conteneur d erreur de l écran affiche un MessageDeblocage', () => {
  function monter(moi: typeof KINE, erreur?: ErreurMetier | null) {
    TestBed.configureTestingModule({ imports: [Hote], providers: providersTest() });
    chargerTraductionsFr();
    connecterEn(moi);
    const f = TestBed.createComponent(Hote);
    if (erreur !== undefined) f.componentInstance.erreur.set(erreur);
    document.body.appendChild(f.nativeElement);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    return { f, el, bloc: el.querySelector('[data-testid="agenda-erreur-action"]') as HTMLElement | null };
  }

  it('le data-testid du conteneur de l écran est conservé et porte un data-code stable qui n affiche rien', () => {
    const { bloc } = monter(KINE);
    expect(bloc).not.toBeNull();
    expect(bloc?.getAttribute('data-code')).toBe('SEANCE_FACTUREE');
    expect(bloc?.getAttribute('role')).toBe('alert');
    expect(bloc?.querySelector('.quoi')?.textContent).not.toContain('SEANCE_FACTUREE');
  });

  it('la raison est exposée dans data-raison (choix de la variante)', () => {
    const { bloc } = monter(KINE, { code: 'ENCAISSEMENT_NON_CORRIGEABLE', raison: 'FACTURE_ACTIVE' });
    expect(bloc?.getAttribute('data-code')).toBe('ENCAISSEMENT_NON_CORRIGEABLE');
    expect(bloc?.getAttribute('data-raison')).toBe('FACTURE_ACTIVE');
    expect(bloc?.textContent).toContain('Cet encaissement a une facture active.');
  });

  it('U3a.2 secrétaire : « Demandez au kiné », aucun bouton d avoir ni lien', () => {
    const { bloc } = monter(SECRETAIRE);
    expect(bloc?.textContent).toContain('Demandez au kiné : annuler la facture par un avoir, puis modifier la séance.');
    expect(bloc?.querySelector('a, button')).toBeNull();
  });

  it('U3a.2 kiné : le même message propose le lien qui ouvre la facture', () => {
    const { bloc } = monter(KINE);
    const lien = bloc?.querySelector('a[data-testid="deblocage-action"]') as HTMLAnchorElement;
    expect(lien.getAttribute('href')).toBe('/factures/f1');
  });

  it('U3a.9 VERSION_CONFLICT : « Recharger » appelle le rechargement de CET objet, sans quitter la page', () => {
    const recharger = vi.fn();
    const { bloc } = monter(KINE, { code: 'VERSION_CONFLICT', raison: 'PEC', contexte: { recharger } });
    expect(bloc?.textContent).toContain('Cette PEC vient d\'être modifiée par une autre personne.');
    (bloc?.querySelector('[data-testid="deblocage-action"]') as HTMLButtonElement).click();
    expect(recharger).toHaveBeenCalledTimes(1);
  });

  it('U3a.9 TRANSITION_INTERDITE : dit que l état a changé et propose de recharger', () => {
    const recharger = vi.fn();
    const { bloc } = monter(SECRETAIRE, { code: 'TRANSITION_INTERDITE', contexte: { recharger } });
    expect(bloc?.textContent).toContain("L'état de la PEC a changé");
    // TRANSITION_INTERDITE : tout le monde peut recharger, même la secrétaire
    (bloc?.querySelector('[data-testid="deblocage-action"]') as HTMLButtonElement).click();
    expect(recharger).toHaveBeenCalled();
  });

  it('U3a.10 le code technique n apparaît que dans « Détails pour le support » (replié)', () => {
    const { bloc } = monter(KINE, { code: 'ERREUR_GENERIQUE', codeBrut: 'CODE_DU_FUTUR' });
    const details = bloc?.querySelector('details') as HTMLDetailsElement;
    expect(details.open).toBe(false);
    expect(details.textContent).toContain('CODE_DU_FUTUR');
    const visible = Array.from(bloc!.querySelectorAll('.quoi, [data-testid="deblocage-comment"], [data-testid="deblocage-qui"]')).map((n) => n.textContent).join(' ');
    expect(visible).not.toContain('CODE_DU_FUTUR');
    expect(visible).not.toContain('ERREUR_GENERIQUE');
  });

  it('D-116 : un code inconnu du catalogue passé par un écran affiche le message générique, sans lever d erreur', () => {
    const { bloc } = monter(KINE, { code: 'ERREUR_GENERIQUE' });
    expect(bloc?.textContent).toContain('Une erreur est survenue.');
  });

  it('le bloc reçoit le focus à l apparition et reste affiché (aucune disparition automatique)', () => {
    vi.useFakeTimers();
    const { f, bloc } = monter(KINE);
    f.detectChanges();
    expect(document.activeElement).toBe(bloc);
    vi.advanceTimersByTime(3_600_000);
    f.detectChanges();
    expect(bloc?.isConnected).toBe(true);
    vi.useRealTimers();
  });
});
