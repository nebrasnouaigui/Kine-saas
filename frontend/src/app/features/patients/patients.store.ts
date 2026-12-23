import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { cleErreur } from '../../core/api/erreur.util';
import { PatientResume } from '../../core/api/patient.models';
import { CODES_ERREUR_PATIENT, PatientsService } from './patients.service';

export const DELAI_RECHERCHE_MS = 300;
export const TAILLE_PAGE_DEFAUT = 10;

/**
 * État de l'écran liste/recherche (signals, ADR-011). Fourni par le composant liste (une instance par écran) :
 * rien n'est conservé ailleurs, ni dans le stockage du navigateur. La normalisation de la recherche est faite par le serveur (ADR-015).
 */
@Injectable()
export class PatientsStore {
  private readonly service = inject(PatientsService);
  private minuteur: ReturnType<typeof setTimeout> | null = null;
  private appel: Subscription | null = null;

  readonly q = signal('');
  readonly page = signal(0);
  readonly taille = signal(TAILLE_PAGE_DEFAUT);
  readonly resultats = signal<PatientResume[]>([]);
  readonly total = signal(0);
  readonly chargement = signal(false);
  readonly erreur = signal<string | null>(null);
  /** Vrai après la première réponse (évite d'afficher « aucun résultat » avant d'avoir cherché). */
  readonly charge = signal(false);

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.annulerMinuteur();
      this.appel?.unsubscribe();
    });
  }

  /** Saisie au clavier : attend 300 ms sans frappe avant d'interroger le serveur, retour page 0. */
  rechercher(q: string): void {
    this.q.set(q);
    this.annulerMinuteur();
    this.minuteur = setTimeout(() => {
      this.minuteur = null;
      this.page.set(0);
      this.recharger();
    }, DELAI_RECHERCHE_MS);
  }

  /** Validation explicite (Entrée) : sans attente. */
  rechercherMaintenant(): void {
    this.annulerMinuteur();
    this.page.set(0);
    this.recharger();
  }

  allerPage(page: number, taille: number): void {
    this.page.set(page);
    this.taille.set(taille);
    this.recharger();
  }

  recharger(): void {
    this.appel?.unsubscribe();
    this.chargement.set(true);
    this.erreur.set(null);
    this.appel = this.service.rechercher({ q: this.q(), page: this.page(), size: this.taille() }).subscribe({
      next: (p) => {
        this.resultats.set(p.content);
        this.total.set(p.totalElements);
        this.chargement.set(false);
        this.charge.set(true);
      },
      error: (e: unknown) => {
        this.resultats.set([]);
        this.total.set(0);
        this.erreur.set(cleErreur(e, CODES_ERREUR_PATIENT));
        this.chargement.set(false);
        this.charge.set(true);
      },
    });
  }

  private annulerMinuteur(): void {
    if (this.minuteur !== null) clearTimeout(this.minuteur);
    this.minuteur = null;
  }
}
