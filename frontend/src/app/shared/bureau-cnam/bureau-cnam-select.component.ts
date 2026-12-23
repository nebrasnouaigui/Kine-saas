import { Component, computed, effect, forwardRef, inject, signal, untracked } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { CentreCnam } from '../../core/api/referentiel.models';
import { ReferentielStore } from '../../core/referentiel/referentiel.store';
import { filtrerBureaux, libelleBureau } from './recherche-bureau';

/**
 * Sélecteur de bureau CNAM (S4-18, ADR-026), générique (réutilisé en S7a) : liste de référence en lecture seule, recherche insensible à la
 * casse et aux accents par code OU par nom (« ben » propose « 13 – Ben Arous »), seuls les bureaux actifs sont proposés. La valeur du
 * formulaire est le CODE. Un code absent de la liste est ACCEPTÉ avec un avertissement non bloquant (liste non officielle) : le composant
 * ne produit jamais d'erreur de formulaire. Le référentiel est chargé une fois par session (ReferentielStore).
 */
@Component({
  selector: 'app-bureau-cnam-select',
  imports: [MatAutocompleteModule, MatFormFieldModule, MatInputModule, TranslatePipe],
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => BureauCnamSelectComponent), multi: true }],
  template: `
    <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic">
      <mat-label>{{ 'bureauCnam.label' | translate }}</mat-label>
      <input matInput type="text" autocomplete="off" [matAutocomplete]="auto" [value]="texte()" [disabled]="desactive()"
        (input)="saisir($any($event.target).value)" (blur)="quitter()" data-testid="bureau-cnam-input" />
      <mat-hint>{{ 'bureauCnam.aide' | translate }}</mat-hint>
      <mat-autocomplete #auto="matAutocomplete" [displayWith]="afficher" (optionSelected)="choisir($event.option.value)">
        @for (c of options(); track c.code) {
          <mat-option [value]="c.code" [attr.data-testid]="'bureau-cnam-option-' + c.code">{{ libelle(c) }}</mat-option>
        }
      </mat-autocomplete>
    </mat-form-field>
    @if (inconnu()) {
      <p class="avertissement" role="status" data-testid="bureau-cnam-avertissement">{{ 'avertissement.BUREAU_CNAM_INCONNU' | translate }}</p>
    }
  `,
  styles: `
    :host { display: block; }
    .champ { inline-size: 100%; }
    .avertissement { margin: 0 0 0.75rem; padding: 0.4rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
  `,
})
export class BureauCnamSelectComponent implements ControlValueAccessor {
  private readonly referentiel = inject(ReferentielStore);

  protected readonly texte = signal('');
  protected readonly valeur = signal('');
  protected readonly desactive = signal(false);
  protected readonly libelle = libelleBureau;

  /** Options : bureaux actifs filtrés par la saisie (la saisie « 13 – Ben Arous » d'une option choisie la garde seule). */
  protected readonly options = computed<CentreCnam[]>(() => {
    const actifs = this.referentiel.actifs();
    const choisi = actifs.find((c) => libelleBureau(c) === this.texte());
    return filtrerBureaux(actifs, choisi ? choisi.code : this.texte());
  });

  /** Vrai pour un code saisi absent de la liste (une fois la liste chargée) ; jamais bloquant. */
  protected readonly inconnu = computed(() => {
    const code = this.valeur().trim();
    return this.referentiel.charge() && code !== '' && this.referentiel.nomDuBureau(code) === null;
  });

  private surChangement: (v: string) => void = () => undefined;
  private surTouche: () => void = () => undefined;

  constructor() {
    this.referentiel.charger();
    // Liste chargée après l'affichage d'une valeur : un code connu passe en « 13 – Ben Arous » (sans toucher à une saisie en cours).
    effect(() => {
      this.referentiel.centres();
      untracked(() => {
        if (this.texte() === this.valeur()) this.texte.set(this.libelleDe(this.valeur()));
      });
    });
  }

  protected afficher = (code: string | null): string => this.libelleDe(code ?? '');

  protected saisir(texte: string): void {
    this.texte.set(texte);
    const exact = this.referentiel.centres().find((c) => libelleBureau(c) === texte);
    this.emettre(exact ? exact.code : texte.trim());
  }

  protected choisir(code: string): void {
    this.texte.set(this.libelleDe(code));
    this.emettre(code);
  }

  /** À la sortie du champ, un code connu s'affiche en « 13 – Ben Arous ». */
  protected quitter(): void {
    this.texte.set(this.libelleDe(this.valeur()));
    this.surTouche();
  }

  writeValue(v: string | null): void {
    const code = v ?? '';
    this.valeur.set(code);
    this.texte.set(this.libelleDe(code));
  }

  registerOnChange(fn: (v: string) => void): void {
    this.surChangement = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.surTouche = fn;
  }

  setDisabledState(d: boolean): void {
    this.desactive.set(d);
  }

  private emettre(code: string): void {
    this.valeur.set(code);
    this.surChangement(code);
  }

  /** « 13 – Ben Arous » pour un code connu (actif ou non) ; le texte tel quel sinon. */
  private libelleDe(code: string): string {
    const nom = this.referentiel.nomDuBureau(code);
    return nom === null ? code : libelleBureau({ code, nom });
  }
}
