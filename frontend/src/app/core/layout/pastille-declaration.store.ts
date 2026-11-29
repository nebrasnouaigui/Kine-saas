import { Injectable, inject, signal } from '@angular/core';
import { DeclarationService } from '../../features/declaration/declaration.service';

/**
 * Pastille du menu « Déclarations » (S7a) : nombre de factures en alerte (`GET /factures-a-declarer/resume`, des nombres seuls, non audité). Chargée par la coquille SEULEMENT
 * pour un compte qui a DECLARATION_GERER. Une erreur n'affiche rien (jamais un message dans le menu) ; en mémoire seulement, vidée à la déconnexion.
 */
@Injectable({ providedIn: 'root' })
export class PastilleDeclarationStore {
  private readonly service = inject(DeclarationService);
  private sequence = 0;

  readonly nbEnAlerte = signal(0);

  charger(): void {
    const numero = ++this.sequence;
    this.service.resume().subscribe({
      next: (r) => {
        if (numero === this.sequence) this.nbEnAlerte.set(r.nbEnAlerte);
      },
      error: () => {
        if (numero === this.sequence) this.nbEnAlerte.set(0);
      },
    });
  }

  vider(): void {
    this.sequence++;
    this.nbEnAlerte.set(0);
  }
}
