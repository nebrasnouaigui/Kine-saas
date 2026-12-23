import { Component, ElementRef, input, viewChild } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { MemoireSeances } from '../../core/api/memoire.models';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { nomPatient } from '../../shared/nom-patient';

/**
 * Le DOCUMENT d'une mémoire de séances (sans barre d'actions), extrait de `MemoireSeancesImprimableComponent` (S7a lot 2) pour être rendu à l'identique par la mémoire seule ET par
 * l'impression en lot de la déclaration (une mémoire par page). Les `data-testid` sont ceux de la mémoire seule.
 * Les actions de la page (classe `no-print`) restent dans la coquille qui l'entoure.
 */
@Component({
  selector: 'app-memoire-seances-document',
  imports: [ComptagePipe, FormatJourPipe, TranslatePipe],
  template: `
  @let m = memoire();
  <article class="document-imprimable" data-testid="memoire-document">
      <header class="entete">
        <p class="cabinet" data-testid="memoire-cabinet">{{ m.cabinetNom }}</p>
        <h1 #titre tabindex="-1" data-testid="memoire-titre">{{ 'memoire.titre' | translate }}</h1>
        <p data-testid="memoire-date-edition">{{ 'memoire.dateEdition' | translate }} : <bdi dir="ltr">{{ m.dateEdition | formatJour }}</bdi></p>
      </header>

      <dl class="infos">
        <div><dt>{{ 'memoire.patient' | translate }}</dt><dd data-testid="memoire-patient">{{ nom(m.patient) }}</dd></div>
        <div><dt>{{ 'memoire.pec' | translate }}</dt><dd data-testid="memoire-pec-code"><bdi dir="ltr">{{ m.pecCode }}</bdi></dd></div>
        <div><dt>{{ 'memoire.praticien' | translate }}</dt><dd data-testid="memoire-praticien">{{ m.praticienNom }}</dd></div>
        <div>
          <dt>{{ 'memoire.frequence' | translate }}</dt>
          <dd data-testid="memoire-frequence">
            @if (m.frequenceParSemaine) {
              {{ ('memoire.frequenceValeur' | comptage: m.frequenceParSemaine) | translate: { n: m.frequenceParSemaine } }}
            } @else {
              {{ 'memoire.frequenceAbsente' | translate }}
            }
          </dd>
        </div>
        <div><dt>{{ 'memoire.nombre' | translate }}</dt><dd data-testid="memoire-nombre"><bdi dir="ltr">{{ m.nbSeances }}</bdi></dd></div>
        <div><dt>{{ 'memoire.premiere' | translate }}</dt><dd data-testid="memoire-premiere"><bdi dir="ltr">{{ m.premiereSeance | formatJour }}</bdi></dd></div>
        <div><dt>{{ 'memoire.derniere' | translate }}</dt><dd data-testid="memoire-derniere"><bdi dir="ltr">{{ m.derniereSeance | formatJour }}</bdi></dd></div>
      </dl>

      @if (m.seances.length) {
        <table class="lignes">
          <thead>
            <tr>
              <th scope="col" class="num">{{ 'memoire.numero' | translate }}</th>
              <th scope="col">{{ 'memoire.date' | translate }}</th>
            </tr>
          </thead>
          <tbody>
            @for (jour of m.seances; track $index) {
              <tr data-testid="memoire-seance">
                <td class="num"><bdi dir="ltr">{{ $index + 1 }}</bdi></td>
                <td><bdi dir="ltr">{{ jour | formatJour }}</bdi></td>
              </tr>
            }
          </tbody>
        </table>
      } @else {
        <p data-testid="memoire-vide">{{ 'memoire.vide' | translate }}</p>
      }

      <footer class="mentions">
        <p data-testid="memoire-notice">{{ 'memoire.notice' | translate }}</p>
      </footer>
    </article>
  `,
  styles: `
    :host { display: block; }
    .document-imprimable { max-inline-size: 48rem; margin-inline: auto; padding: 1.5rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; background: var(--kine-imprime-fond); color: var(--kine-imprime-texte); }
    .entete { margin-block-end: 1rem; }
    .entete p { margin-block: 0.15rem; }
    .cabinet { font-weight: 700; }
    h1 { margin-block: 0.5rem; font-size: 1.6rem; outline: none; }
    .infos { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: 0.5rem 1.5rem; margin: 0 0 1rem; }
    .infos dt { font-weight: 600; font-size: 0.85rem; }
    .infos dd { margin: 0; overflow-wrap: anywhere; }
    .lignes { inline-size: 100%; border-collapse: collapse; margin-block: 1rem; font-variant-numeric: tabular-nums; }
    .lignes th, .lignes td { padding: 0.35rem 0.5rem; border-block-end: 1px solid var(--kine-neutre-bord); text-align: start; }
    .lignes .num { inline-size: 5rem; }
    .mentions { margin-block-start: 1.5rem; font-size: 0.85rem; font-style: italic; }
    @media print {
      .no-print { display: none !important; }
      .document-imprimable { border: 0; max-inline-size: none; padding: 0; }
      .lignes tr { break-inside: avoid; }
      * { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
    }
  `,
})
export class MemoireSeancesDocumentComponent {
  readonly memoire = input.required<MemoireSeances>();

  protected readonly nom = nomPatient;
  private readonly titre = viewChild<ElementRef<HTMLElement>>('titre');

  /** Le titre prend le focus quand le document apparaît seul (lecteur d'écran, tablette : on sait que c'est prêt). */
  focaliser(): void {
    this.titre()?.nativeElement.focus();
  }
}
