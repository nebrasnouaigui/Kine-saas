import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { API } from '../auth/auth.service';
import { PraticienResume } from './agenda.models';

/** « Prénom Nom » d'un praticien (le prénom est facultatif). */
export const nomPraticien = (p: Pick<PraticienResume, 'nom' | 'prenom'>): string => `${p.prenom ?? ''} ${p.nom}`.trim();

/**
 * Praticiens actifs du cabinet (GET /praticiens, AGENDA_LIRE) : cache de session en signal, vidé à la déconnexion.
 * `plusieurs` pilote l'affichage des sélecteurs de praticien : aucun sélecteur tant qu'il n'y a qu'un praticien.
 */
@Injectable({ providedIn: 'root' })
export class PraticiensService {
  private readonly http = inject(HttpClient);
  private enCours = false;

  readonly liste = signal<PraticienResume[]>([]);
  readonly charge = signal(false);
  readonly plusieurs = computed(() => this.liste().length > 1);

  /** Idempotent ; une erreur autorise un nouvel essai. */
  charger(): void {
    if (this.charge() || this.enCours) return;
    this.enCours = true;
    this.http
      .get<PraticienResume[]>(`${API}/praticiens`)
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({
        next: (l) => {
          this.liste.set(l);
          this.charge.set(true);
        },
        error: () => undefined,
      });
  }

  vider(): void {
    this.liste.set([]);
    this.charge.set(false);
  }
}
