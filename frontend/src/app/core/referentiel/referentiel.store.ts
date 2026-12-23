import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { CentreCnam } from '../api/referentiel.models';
import { API } from '../auth/auth.service';

/**
 * Référentiel des bureaux CNAM (ADR-026), identique pour tous les cabinets : chargé UNE fois par session, au premier besoin
 * (GET /referentiels/centres-cnam, PRISE_EN_CHARGE_LIRE). Une erreur n'empêche jamais la saisie (un code hors liste est accepté).
 */
@Injectable({ providedIn: 'root' })
export class ReferentielStore {
  private readonly http = inject(HttpClient);
  private enCours = false;

  readonly centres = signal<CentreCnam[]>([]);
  readonly charge = signal(false);
  readonly erreur = signal(false);
  /** Seuls les bureaux actifs sont proposés à la saisie. */
  readonly actifs = computed(() => this.centres().filter((c) => c.actif));

  /** Idempotent ; une erreur autorise un nouvel essai. */
  charger(): void {
    if (this.charge() || this.enCours) return;
    this.enCours = true;
    this.http
      .get<CentreCnam[]>(`${API}/referentiels/centres-cnam`)
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({
        next: (l) => {
          this.centres.set(l);
          this.charge.set(true);
          this.erreur.set(false);
        },
        error: () => this.erreur.set(true),
      });
  }

  /** Nom d'un bureau, actif ou non (un bureau désactivé garde son nom) ; null si le code n'est pas dans la liste. */
  nomDuBureau(code: string): string | null {
    return this.centres().find((c) => c.code === code)?.nom ?? null;
  }

  vider(): void {
    this.centres.set([]);
    this.charge.set(false);
    this.erreur.set(false);
  }
}
