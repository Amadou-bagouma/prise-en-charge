import { Component, computed, input } from '@angular/core';

/** Largeurs des traits, en pourcentage : irrégulières comme du texte, mais les mêmes à chaque affichage. */
const LARGEURS = [82, 58, 91, 66, 74, 48, 87];

/**
 * La forme de ce qui arrive, pendant qu'on l'attend.
 *
 * Un mot « Chargement… » laisse l'écran vide puis le fait sauter quand les données tombent. Le
 * squelette tient leur place : le regard sait déjà où elles seront. Il n'apparaît qu'après un court
 * délai, pour qu'une réponse rapide ne clignote pas, et le mot reste dit aux lecteurs d'écran.
 */
@Component({
  selector: 'jhi-squelette',
  template: `
    <span class="visually-hidden" role="status">{{ libelle() }}</span>
    @if (forme() === 'lignes') {
      @for (largeurs of rangs(); track $index) {
        <span class="pec-squelette__rang" aria-hidden="true">
          @for (largeur of largeurs; track $index) {
            <span class="pec-squelette__trait" [style.width.%]="largeur"></span>
          }
        </span>
      }
    } @else {
      <span class="pec-squelette__trait" [class]="'pec-squelette__trait--' + forme()" aria-hidden="true"></span>
    }
  `,
  host: { class: 'pec-squelette', '[class.pec-squelette--nombre]': "forme() === 'nombre'" },
})
export class Squelette {
  /** `lignes` pour un tableau ou une liste, `nombre` pour un compteur, `image` pour un aperçu. */
  readonly forme = input<'lignes' | 'nombre' | 'image'>('lignes');
  readonly lignes = input(8);
  readonly colonnes = input(1);
  readonly libelle = input('Chargement…');

  protected readonly rangs = computed(() =>
    Array.from({ length: this.lignes() }, (_ligne, ligne) =>
      Array.from({ length: this.colonnes() }, (_colonne, colonne) => LARGEURS[(ligne * 3 + colonne) % LARGEURS.length]),
    ),
  );
}
