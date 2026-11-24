import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { PatientResume } from '../../core/api/patient.models';
import { AuthService } from '../../core/auth/auth.service';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { PaginatorIntlI18n } from '../../core/i18n/paginator-intl';
import { cleChampManquant } from './completude';
import { PatientsStore } from './patients.store';
@Component({
  selector: 'app-patients-liste',
  providers: [PatientsStore, { provide: MatPaginatorIntl, useClass: PaginatorIntlI18n }], // libellés traduits du paginateur : fournis ici, pas au démarrage (poids initial)
  imports: [
    FormatJourPipe, MatButtonModule, MatFormFieldModule, MatInputModule, MatPaginatorModule, MatProgressBarModule,
    MatTableModule, MatTooltipModule, RouterLink, TranslatePipe,
  ],
  template: `
    <div class="entete">
      <h1>{{ 'patients.titre' | translate }}</h1>
      @if (auth.a('PATIENT_ECRIRE')) {
        <a mat-flat-button routerLink="/patients/nouveau" data-testid="patients-nouveau">{{ 'patients.nouveau' | translate }}</a>
      }
    </div>

    <form class="recherche" (submit)="$event.preventDefault(); store.rechercherMaintenant()" role="search" data-testid="patients-recherche-form">
      <mat-form-field subscriptSizing="dynamic" appearance="outline" class="champ-recherche">
        <mat-label>{{ 'patients.recherche.label' | translate }}</mat-label>
        <input matInput type="search" autocomplete="off" maxlength="100" [value]="store.q()"
          (input)="store.rechercher($any($event.target).value)" data-testid="patients-recherche" />
        <mat-hint>{{ 'patients.recherche.aide' | translate }}</mat-hint>
      </mat-form-field>
    </form>

    @if (store.chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="patients-chargement" />
    }
    <div aria-live="polite">
      @if (store.erreur(); as cle) {
        <p class="erreur" role="alert" data-testid="patients-erreur">
          {{ cle | translate }}
          <button mat-button type="button" (click)="store.recharger()" data-testid="patients-reessayer">{{ 'common.reessayer' | translate }}</button>
        </p>
      }
      @if (store.charge() && !store.chargement() && !store.erreur() && store.resultats().length === 0) {
        <p data-testid="patients-vide">{{ (store.q().trim() ? 'patients.aucunResultat' : 'patients.aucunPatient') | translate }}</p>
      }
    </div>

    <div class="defile">
      <table mat-table [dataSource]="store.resultats()" [attr.aria-label]="'patients.titre' | translate" data-testid="patients-table">
        <ng-container matColumnDef="nom">
          <th mat-header-cell *matHeaderCellDef>{{ 'patient.nom' | translate }}</th>
          <td mat-cell *matCellDef="let p">
            <a class="lien" [routerLink]="['/patients', p.id]" [attr.data-testid]="'patient-lien-' + p.id">{{ p.nom }} {{ p.prenom }}</a>
          </td>
        </ng-container>
        <ng-container matColumnDef="telephone">
          <th mat-header-cell *matHeaderCellDef>{{ 'patient.telephone' | translate }}</th>
          <td mat-cell *matCellDef="let p" dir="ltr">{{ p.telephone }}</td>
        </ng-container>
        <ng-container matColumnDef="naissance">
          <th mat-header-cell *matHeaderCellDef>{{ 'patient.dateNaissance' | translate }}</th>
          <td mat-cell *matCellDef="let p">{{ p.dateNaissance | formatJour }}</td>
        </ng-container>
        <ng-container matColumnDef="etat">
          <th mat-header-cell *matHeaderCellDef>{{ 'patients.col.etat' | translate }}</th>
          <td mat-cell *matCellDef="let p">
            @if (p.champsManquants.length > 0) {
              <span class="pastille incomplete" tabindex="0" [matTooltip]="detailManquants(p)" [attr.aria-label]="detailManquants(p)"
                data-testid="patient-incomplete">{{ 'completude.pastille' | translate }}</span>
            }
            @if (!p.consentementRecueilli) {
              <span class="pastille sans-consentement" data-testid="patient-sans-consentement">{{ 'consentement.pastilleNonRecueilli' | translate }}</span>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="colonnes"></tr>
        <tr mat-row *matRowDef="let row; columns: colonnes" data-testid="patient-ligne"></tr>
      </table>
    </div>
    <mat-paginator
      [length]="store.total()" [pageSize]="store.taille()" [pageIndex]="store.page()" [pageSizeOptions]="[10, 20, 50]"
      (page)="changerPage($event)" data-testid="patients-paginator" />
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    .champ-recherche { inline-size: min(100%, 32rem); }
    .defile { overflow-x: auto; }
    .lien { display: block; padding-block: 0.75rem; font-weight: 600; color: inherit; }
    .pastille { display: inline-block; margin-inline-end: 0.5rem; padding: 0.15rem 0.6rem; border-radius: 1rem; font-size: 0.85rem; }
    .incomplete { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .sans-consentement { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class PatientsListeComponent {
  protected readonly store = inject(PatientsStore);
  protected readonly auth = inject(AuthService);
  private readonly translate = inject(TranslateService);
  protected readonly colonnes = ['nom', 'telephone', 'naissance', 'etat'];

  constructor() {
    this.store.recharger();
  }

  protected changerPage(e: PageEvent): void {
    this.store.allerPage(e.pageIndex, e.pageSize);
  }

  /** Info-bulle et texte accessible : « Fiche incomplète : pièce d'identité, ... » (la liste vient du serveur). */
  protected detailManquants(p: PatientResume): string {
    const champs = p.champsManquants.map((c) => {
      const cle = cleChampManquant(c);
      return cle ? (this.translate.instant(cle) as string) : c;
    }).join(', ');
    return `${this.translate.instant('completude.pastille') as string} : ${champs}`;
  }
}
