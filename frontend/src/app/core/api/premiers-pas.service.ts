import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { API, AuthService } from '../auth/auth.service';
import { MasquagePremiersPas, PremiersPas } from './premiers-pas.models';

/**
 * Client du contrat S-UI-4a (`GET /moi/premiers-pas`, `PUT /moi/premiers-pas/masquage`). L'avancement est calculé par le serveur à la lecture ;
 * le front ne stocke rien. ATTENTION : à « faites == total », la PREMIÈRE lecture renvoie `masquee: false` (message de fin) et la mémorise ;
 * une seconde lecture renverrait `true`. Un seul écran lit donc (l'accueil), et jamais deux fois pour le même affichage.
 * Le PUT passe par l'intercepteur CSRF existant (méthode non sûre, même origine).
 */
@Injectable({ providedIn: 'root' })
export class PremiersPasService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly lu = signal<{ pour: string | undefined; donnees: PremiersPas } | null>(null);
  private sequence = 0;

  /** État lu pour l'utilisateur COURANT seulement : celui d'une session précédente n'est jamais montré. */
  readonly etat = computed<PremiersPas | null>(() => {
    const lu = this.lu();
    return lu && lu.pour === this.auth.moi()?.id ? lu.donnees : null;
  });
  readonly erreur = signal(false);

  charger(): void {
    const numero = ++this.sequence;
    const pour = this.auth.moi()?.id;
    this.erreur.set(false);
    this.http.get<PremiersPas>(`${API}/moi/premiers-pas`).subscribe({
      next: (donnees) => {
        if (numero !== this.sequence) return;
        // Réponse mal formée (proxy, page d'erreur 200...) : jamais affichée.
        if (!Array.isArray(donnees?.etapes)) {
          this.lu.set(null);
          this.erreur.set(true);
        } else this.lu.set({ pour, donnees });
      },
      error: () => {
        if (numero !== this.sequence) return;
        this.lu.set(null);
        this.erreur.set(true);
      },
    });
  }

  /** Enregistre le masquage (idempotent) ; l'état local suit la réponse du serveur. */
  masquage(masquee: boolean): Observable<void> {
    return this.http.put<MasquagePremiersPas>(`${API}/moi/premiers-pas/masquage`, { masquee }).pipe(
      tap((r) => this.lu.update((l) => (l ? { ...l, donnees: { ...l.donnees, masquee: r.masquee } } : l))),
      map(() => undefined),
    );
  }
}
