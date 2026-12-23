import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatTableModule } from '@angular/material/table';
import { FormatDatePipe } from '../../core/i18n/format-date.pipe';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur } from '../../core/api/erreur.util';
import { ModifierUtilisateur, Utilisateur } from '../../core/api/models';
import { UtilisateurCreationDialogComponent } from './utilisateur-creation-dialog.component';
import { UtilisateursService } from './utilisateurs.service';

@Component({
  selector: 'app-utilisateurs-liste',
  imports: [MatButtonModule, MatTableModule, FormatDatePipe, TranslatePipe],
  template: `
    <section class="entete">
      <h1>{{ 'utilisateurs.titre' | translate }}</h1>
      <button mat-flat-button (click)="creer()" data-testid="utilisateur-creer">{{ 'utilisateurs.creer' | translate }}</button>
    </section>
    @if (erreur(); as cle) {
      <p class="erreur" role="alert" data-testid="utilisateurs-erreur">{{ cle | translate }}</p>
    }
    @if (chargement()) {
      <p data-testid="utilisateurs-chargement">{{ 'common.chargement' | translate }}</p>
    }
    <div class="defile">
      <table mat-table [dataSource]="utilisateurs()" data-testid="utilisateurs-table">
        <ng-container matColumnDef="nom">
          <th mat-header-cell *matHeaderCellDef>{{ 'utilisateurs.nom' | translate }}</th>
          <td mat-cell *matCellDef="let u">{{ u.prenom }} {{ u.nom }}</td>
        </ng-container>
        <ng-container matColumnDef="email">
          <th mat-header-cell *matHeaderCellDef>{{ 'auth.email.label' | translate }}</th>
          <td mat-cell *matCellDef="let u">{{ u.email }}</td>
        </ng-container>
        <ng-container matColumnDef="role">
          <th mat-header-cell *matHeaderCellDef>{{ 'utilisateurs.role' | translate }}</th>
          <td mat-cell *matCellDef="let u">{{ 'role.' + u.role | translate }}</td>
        </ng-container>
        <ng-container matColumnDef="statut">
          <th mat-header-cell *matHeaderCellDef>{{ 'utilisateurs.statut' | translate }}</th>
          <td mat-cell *matCellDef="let u" [attr.data-testid]="'statut-' + u.email">
            {{ (u.actif ? 'utilisateurs.actif' : 'utilisateurs.inactif') | translate }}
            @if (estVerrouille(u)) {
              <span class="verrou">({{ 'utilisateurs.verrouille' | translate }})</span>
            }
          </td>
        </ng-container>
        <ng-container matColumnDef="derniereConnexion">
          <th mat-header-cell *matHeaderCellDef>{{ 'utilisateurs.derniereConnexion' | translate }}</th>
          <td mat-cell *matCellDef="let u">{{ u.derniereConnexion ? (u.derniereConnexion | formatDate) : '-' }}</td>
        </ng-container>
        <ng-container matColumnDef="actions">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let u">
            @if (u.role !== 'KINE') {
              <button mat-button (click)="modifier(u, { actif: !u.actif })" [attr.data-testid]="'toggle-' + u.email">
                {{ (u.actif ? 'utilisateurs.desactiver' : 'utilisateurs.activer') | translate }}
              </button>
            }
            @if (estVerrouille(u)) {
              <button mat-button (click)="modifier(u, { deverrouiller: true })" [attr.data-testid]="'deverrouiller-' + u.email">
                {{ 'utilisateurs.deverrouiller' | translate }}
              </button>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="colonnes"></tr>
        <tr mat-row *matRowDef="let row; columns: colonnes" [attr.data-testid]="'utilisateur-' + row.email"></tr>
      </table>
    </div>
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .entete { display: flex; justify-content: space-between; align-items: center; gap: 1rem; flex-wrap: wrap; }
    .defile { overflow-x: auto; }
    .erreur { color: var(--mat-sys-error); }
    .verrou { margin-inline-start: 0.25rem; }
  `,
})
export class UtilisateursListeComponent {
  private readonly service = inject(UtilisateursService);
  private readonly dialog = inject(MatDialog);
  protected readonly colonnes = ['nom', 'email', 'role', 'statut', 'derniereConnexion', 'actions'];
  protected readonly utilisateurs = signal<Utilisateur[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);

  constructor() {
    this.charger();
  }

  protected charger(): void {
    this.chargement.set(true);
    this.service.lister().subscribe({
      next: (l) => {
        this.utilisateurs.set(l);
        this.chargement.set(false);
      },
      error: (e: unknown) => {
        this.erreur.set(cleErreur(e));
        this.chargement.set(false);
      },
    });
  }

  protected estVerrouille(u: Utilisateur): boolean {
    return !!u.verrouilleJusqua && new Date(u.verrouilleJusqua).getTime() > Date.now();
  }

  protected creer(): void {
    this.dialog
      .open<UtilisateurCreationDialogComponent, void, Utilisateur>(UtilisateurCreationDialogComponent, { width: '32rem', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((u) => {
        if (u) this.utilisateurs.update((l) => [...l, u]);
      });
  }

  protected modifier(u: Utilisateur, patch: ModifierUtilisateur): void {
    this.erreur.set(null);
    this.service.modifier(u.id, patch).subscribe({
      next: (maj) => this.utilisateurs.update((l) => l.map((x) => (x.id === maj.id ? maj : x))),
      error: (e: unknown) => this.erreur.set(cleErreur(e)),
    });
  }
}
