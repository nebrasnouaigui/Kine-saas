import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Permission } from '../api/models';
import { AuthService } from '../auth/auth.service';
import { I18nService } from '../i18n/i18n.service';

interface EntreeMenu {
  chemin: string;
  cle: string;
  permission: Permission;
  testid: string;
}

export const MENU: EntreeMenu[] = [
  { chemin: '/patients', cle: 'menu.patients', permission: 'PATIENT_LIRE', testid: 'menu-patients' },
  { chemin: '/utilisateurs', cle: 'menu.utilisateurs', permission: 'UTILISATEUR_GERER', testid: 'menu-utilisateurs' },
  { chemin: '/audit', cle: 'menu.audit', permission: 'AUDIT_LIRE', testid: 'menu-audit' },
];

@Component({
  selector: 'app-shell',
  imports: [MatButtonModule, MatToolbarModule, RouterOutlet, RouterLink, RouterLinkActive, TranslatePipe],
  template: `
    <mat-toolbar>
      <a routerLink="/" class="marque" data-testid="menu-accueil">{{ 'app.nom' | translate }}</a>
      <nav class="menu" data-testid="menu">
        @for (e of menu(); track e.chemin) {
          <a mat-button [routerLink]="e.chemin" routerLinkActive="actif" [attr.data-testid]="e.testid">{{ e.cle | translate }}</a>
        }
      </nav>
      <span class="espace"></span>
      @if (i18n.arabeActif) {
        <button mat-button type="button" (click)="i18n.utiliser(autreLangue())" data-testid="langue-bascule"
          [attr.lang]="autreLangue()" [attr.aria-label]="('common.langue.' + autreLangue()) | translate">
          {{ autreLangue().toUpperCase() }}
        </button>
      }
      <span class="moi" data-testid="utilisateur-courant">{{ auth.moi()?.prenom }} {{ auth.moi()?.nom }}</span>
      <button mat-button type="button" (click)="deconnecter()" data-testid="deconnexion">{{ 'auth.deconnexion' | translate }}</button>
    </mat-toolbar>
    <main id="contenu"><router-outlet /></main>
  `,
  styles: `
    .marque { font-weight: 600; margin-inline-end: 1rem; color: inherit; text-decoration: none; }
    .menu { display: flex; gap: 0.25rem; }
    .espace { flex: 1; }
    .moi { margin-inline: 0.5rem; }
    .actif { font-weight: 700; }
    mat-toolbar { flex-wrap: wrap; block-size: auto; min-block-size: 56px; }
  `,
})
export class ShellComponent {
  protected readonly auth = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  private readonly router = inject(Router);
  protected readonly autreLangue = computed(() => (this.i18n.langue() === 'fr' ? 'ar' : 'fr'));
  protected readonly menu = computed(() => {
    const moi = this.auth.moi();
    return moi && !moi.doitChangerMotDePasse ? MENU.filter((e) => this.auth.a(e.permission)) : [];
  });

  protected deconnecter(): void {
    const fin = () => void this.router.navigate(['/connexion']);
    this.auth.logout().subscribe({ next: fin, error: fin });
  }
}
