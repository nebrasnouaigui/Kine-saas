import { Component, computed, effect, inject, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Permission } from '../api/models';
import { PraticiensService } from '../api/praticiens.service';
import { AuthService } from '../auth/auth.service';
import { CabinetStore } from '../cabinet/cabinet.store';
import { I18nService } from '../i18n/i18n.service';

interface EntreeMenu {
  chemin: string;
  cle: string;
  permission: Permission;
  testid: string;
}

export const MENU: EntreeMenu[] = [
  { chemin: '/agenda', cle: 'menu.agenda', permission: 'AGENDA_LIRE', testid: 'menu-agenda' },
  { chemin: '/patients', cle: 'menu.patients', permission: 'PATIENT_LIRE', testid: 'menu-patients' },
  { chemin: '/caisse', cle: 'menu.caisse', permission: 'ENCAISSER', testid: 'menu-caisse' },
  { chemin: '/impayes', cle: 'menu.impayes', permission: 'ENCAISSER', testid: 'menu-impayes' },
  { chemin: '/utilisateurs', cle: 'menu.utilisateurs', permission: 'UTILISATEUR_GERER', testid: 'menu-utilisateurs' },
  { chemin: '/audit', cle: 'menu.audit', permission: 'AUDIT_LIRE', testid: 'menu-audit' },
  { chemin: '/parametres', cle: 'menu.parametres', permission: 'CABINET_PARAMETRER', testid: 'menu-parametres' },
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
  private readonly cabinet = inject(CabinetStore);
  private readonly praticiens = inject(PraticiensService);
  protected readonly autreLangue = computed(() => (this.i18n.langue() === 'fr' ? 'ar' : 'fr'));
  protected readonly menu = computed(() => {
    const moi = this.auth.moi();
    return moi && !moi.doitChangerMotDePasse ? MENU.filter((e) => this.auth.a(e.permission)) : [];
  });

  constructor() {
    // E-7 : après la connexion, fuseau et durée par défaut du cabinet, puis praticiens ; tout est vidé à la déconnexion (session purgée comprise).
    effect(() => {
      const moi = this.auth.moi();
      untracked(() => {
        if (moi && !moi.doitChangerMotDePasse && this.auth.a('AGENDA_LIRE')) {
          this.cabinet.charger();
          this.praticiens.charger();
        } else if (!moi) {
          this.cabinet.vider();
          this.praticiens.vider();
        }
      });
    });
  }

  protected deconnecter(): void {
    const fin = () => void this.router.navigate(['/connexion']);
    this.auth.logout().subscribe({ next: fin, error: fin });
  }
}
