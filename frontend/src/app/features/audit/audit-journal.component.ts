import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { Router } from '@angular/router';
import { FormatDatePipe } from '../../core/i18n/format-date.pipe';
import { PaginatorIntlI18n } from '../../core/i18n/paginator-intl';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur } from '../../core/api/erreur.util';
import { AUDIT_ACTIONS_DECLARATION, TYPES_RESSOURCE_DECLARATION } from '../../core/api/audit-declaration';
import { AUDIT_ACTIONS, AuditAction, AuditLog, TYPES_RESSOURCE } from '../../core/api/models';
import { AuditService } from './audit.service';

@Component({
  selector: 'app-audit-journal',
  providers: [{ provide: MatPaginatorIntl, useClass: PaginatorIntlI18n }], // libellés traduits du paginateur : fournis ici, pas au démarrage (poids initial)
  imports: [
    ReactiveFormsModule, FormatDatePipe, MatButtonModule, MatFormFieldModule, MatInputModule,
    MatPaginatorModule, MatSelectModule, MatTableModule, TranslatePipe,
  ],
  template: `
    <h1>{{ 'audit.titre' | translate }}</h1>
    <form class="filtres" [formGroup]="filtres" (ngSubmit)="appliquer()" data-testid="audit-filtres">
      <mat-form-field appearance="outline">
        <mat-label>{{ 'audit.du' | translate }}</mat-label>
        <input matInput type="date" formControlName="from" data-testid="audit-from" />
      </mat-form-field>
      <mat-form-field appearance="outline">
        <mat-label>{{ 'audit.au' | translate }}</mat-label>
        <input matInput type="date" formControlName="to" data-testid="audit-to" />
      </mat-form-field>
      <mat-form-field appearance="outline">
        <mat-label>{{ 'audit.action' | translate }}</mat-label>
        <mat-select formControlName="action" data-testid="audit-action">
          <mat-option [value]="''">{{ 'audit.toutes' | translate }}</mat-option>
          @for (a of actions; track a) {
            <mat-option [value]="a">{{ 'audit.actions.' + a | translate }}</mat-option>
          }
        </mat-select>
      </mat-form-field>
      <button mat-flat-button type="submit" data-testid="audit-filtrer">{{ 'audit.filtrer' | translate }}</button>
    </form>
    @if (patientId(); as pid) {
      <p class="filtre-patient" data-testid="audit-patient-filtre">
        {{ 'audit.filtrePatient' | translate }}
        <button mat-button type="button" (click)="retirerFiltrePatient()" data-testid="audit-patient-filtre-retirer">{{ 'audit.retirerFiltrePatient' | translate }}</button>
      </p>
    }
    @if (erreur(); as cle) {
      <p class="erreur" role="alert" data-testid="audit-erreur">{{ cle | translate }}</p>
    }
    <div class="defile">
      <table mat-table [dataSource]="lignes()" data-testid="audit-table">
        <ng-container matColumnDef="date">
          <th mat-header-cell *matHeaderCellDef>{{ 'audit.col.date' | translate }}</th>
          <td mat-cell *matCellDef="let l">{{ l.occurredAt | formatDate: true }}</td>
        </ng-container>
        <ng-container matColumnDef="utilisateur">
          <th mat-header-cell *matHeaderCellDef>{{ 'audit.col.utilisateur' | translate }}</th>
          <td mat-cell *matCellDef="let l">{{ l.utilisateurNom ?? '-' }}</td>
        </ng-container>
        <ng-container matColumnDef="action">
          <th mat-header-cell *matHeaderCellDef>{{ 'audit.col.action' | translate }}</th>
          <td mat-cell *matCellDef="let l">{{ 'audit.actions.' + l.action | translate }}</td>
        </ng-container>
        <ng-container matColumnDef="ressource">
          <th mat-header-cell *matHeaderCellDef>{{ 'audit.col.ressource' | translate }}</th>
          <td mat-cell *matCellDef="let l" data-testid="audit-ressource">
            @if (l.ressourceType) {
              <span>{{ libelleType(l.ressourceType) | translate }}</span>
              @if (l.ressourceLibelle) {
                <span class="libelle" data-testid="audit-ressource-libelle">{{ l.ressourceLibelle }}</span>
              } @else if (l.patientId) {
                <span class="libelle indisponible" data-testid="audit-patient-indisponible">{{ 'audit.patient_indisponible' | translate }}</span>
              }
            } @else if (l.patientId && !l.ressourceLibelle) {
              <span class="libelle indisponible" data-testid="audit-patient-indisponible">{{ 'audit.patient_indisponible' | translate }}</span>
            } @else {
              -
            }
          </td>
        </ng-container>
        <ng-container matColumnDef="ip">
          <th mat-header-cell *matHeaderCellDef>{{ 'audit.col.ip' | translate }}</th>
          <td mat-cell *matCellDef="let l">{{ l.ip ?? '-' }}</td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="colonnes"></tr>
        <tr mat-row *matRowDef="let row; columns: colonnes" data-testid="audit-ligne"></tr>
      </table>
    </div>
    @if (!chargement() && lignes().length === 0) {
      <p data-testid="audit-vide">{{ 'audit.vide' | translate }}</p>
    }
    <mat-paginator
      [length]="total()" [pageSize]="taille" [pageIndex]="page()" [pageSizeOptions]="[20, 50, 100]"
      (page)="changerPage($event)" data-testid="audit-paginator"></mat-paginator>
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .filtres { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: baseline; }
    .defile { overflow-x: auto; }
    .libelle { margin-inline-start: 0.5rem; font-weight: 600; }
    .indisponible { font-style: italic; font-weight: 400; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class AuditJournalComponent {
  /** Query param `patientId` (withComponentInputBinding) : filtre « qui a ouvert ce dossier » (contrat v0.3). */
  readonly patientId = input<string>();
  private readonly service = inject(AuditService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly actions: readonly AuditAction[] = [...AUDIT_ACTIONS, ...AUDIT_ACTIONS_DECLARATION];
  protected readonly colonnes = ['date', 'utilisateur', 'action', 'ressource', 'ip'];
  protected readonly filtres = this.fb.group({ from: '', to: '', action: '' });
  protected readonly lignes = signal<AuditLog[]>([]);
  protected readonly total = signal(0);
  protected readonly page = signal(0);
  protected taille = 20;
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);

  constructor() {
    // Premier chargement, puis rechargement si le filtre patient change (composant réutilisé par le routeur).
    effect(() => {
      this.patientId();
      untracked(() => {
        this.page.set(0);
        this.charger();
      });
    });
  }

  protected retirerFiltrePatient(): void {
    void this.router.navigate(['/audit']);
  }

  /** Clé i18n du type de ressource ; un type inconnu (futur) s'affiche tel quel. */
  protected libelleType(type: string): string {
    return ([...TYPES_RESSOURCE, ...TYPES_RESSOURCE_DECLARATION] as readonly string[]).includes(type) ? `audit.ressource.${type}` : type;
  }

  protected appliquer(): void {
    this.page.set(0);
    this.charger();
  }

  protected changerPage(e: PageEvent): void {
    this.page.set(e.pageIndex);
    this.taille = e.pageSize;
    this.charger();
  }

  private charger(): void {
    const f = this.filtres.getRawValue();
    this.chargement.set(true);
    this.erreur.set(null);
    this.service
      .lister({
        from: f.from || undefined,
        to: f.to || undefined,
        action: (f.action || undefined) as AuditAction | undefined,
        patientId: this.patientId() || undefined,
        page: this.page(),
        size: this.taille,
      })
      .subscribe({
        next: (p) => {
          this.lignes.set(p.content);
          this.total.set(p.totalElements);
          this.chargement.set(false);
        },
        error: (e: unknown) => {
          this.lignes.set([]);
          this.total.set(0);
          this.erreur.set(cleErreur(e));
          this.chargement.set(false);
        },
      });
  }
}
