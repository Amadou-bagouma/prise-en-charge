import { HttpResponse } from '@angular/common/http';
import { ApplicationRef, Component, WritableSignal, computed, inject, input, signal } from '@angular/core';

import { NgbDropdown, NgbDropdownItem, NgbDropdownMenu, NgbDropdownToggle } from '@ng-bootstrap/ng-bootstrap/dropdown';
import { EMPTY, Observable, defer, expand, finalize, map, reduce } from 'rxjs';

import { AlertService } from 'app/core/util';

import { LigneTableau, TableauExportService } from './tableau-export.service';

/** Assez pour aller vite, assez peu pour que le serveur et l'écran suivent. */
const LIGNES_PAR_APPEL = 500;

/** Au-delà, le navigateur peine à composer le document, et personne ne lit un tel relevé. */
export const LIGNES_MAX = 10_000;

type Format = 'excel' | 'pdf';

/**
 * Le menu « Exporter » d'une liste : tous les résultats des filtres en cours, ou la page affichée.
 *
 * Pour tout exporter, chaque page est demandée au serveur, posée un instant dans le tableau de
 * l'écran, lue, puis retirée avant que le navigateur ne redessine. L'export dit donc exactement ce
 * que dit la liste, sans qu'il faille décrire une seconde fois les colonnes de chacune.
 */
@Component({
  selector: 'jhi-export-tableau',
  templateUrl: './export-tableau.html',
  imports: [NgbDropdown, NgbDropdownItem, NgbDropdownMenu, NgbDropdownToggle],
})
export class ExportTableau<T> {
  readonly titre = input.required<string>();
  readonly total = input.required<number>();
  /** Les lignes affichées par la liste. */
  readonly lignes = input.required<WritableSignal<T[]>>();
  /** Les critères de la liste en cours : filtres, recherche et tri. */
  readonly criteres = input.required<Record<string, unknown> | undefined>();
  readonly charger = input.required<(criteres: Record<string, unknown>) => Observable<HttpResponse<T[]>>>();

  readonly enCours = signal(false);
  readonly plusieursPages = computed(() => this.total() > this.lignes()().length);

  private readonly application = inject(ApplicationRef);
  private readonly tableauExport = inject(TableauExportService);
  private readonly alertService = inject(AlertService);

  exporterTout(format: Format): void {
    const total = this.total();
    if (total > LIGNES_MAX) {
      this.alertService.addAlert({
        type: 'warning',
        message: `L’export est limité à ${LIGNES_MAX.toLocaleString('fr-FR')} lignes, et cette liste en compte ${total.toLocaleString('fr-FR')}. Ajoutez un filtre, puis recommencez.`,
      });
      return;
    }
    this.executer(format, 'tous les résultats des filtres actifs', this.toutesLesLignes());
  }

  exporterPage(format: Format): void {
    this.executer(
      format,
      'page affichée et filtres actifs',
      new Observable(abonne => {
        abonne.next(this.tableauExport.lireTableau(this.tableau()));
        abonne.complete();
      }),
    );
  }

  private executer(format: Format, perimetre: string, lecture: Observable<LigneTableau[]>): void {
    if (this.enCours()) {
      return;
    }
    const fenetre = format === 'pdf' ? this.tableauExport.ouvrirFenetre() : null;
    if (format === 'pdf' && !fenetre) {
      this.alertService.addAlert({
        type: 'warning',
        message: 'Votre navigateur a bloqué la fenêtre du PDF. Autorisez-la, puis recommencez.',
      });
      return;
    }
    this.enCours.set(true);
    lecture.pipe(finalize(() => this.enCours.set(false))).subscribe({
      next: tableau => {
        if (tableau.length < 2) {
          fenetre?.close();
          this.alertService.addAlert({ type: 'info', message: 'Il n’y a aucune ligne à exporter.' });
        } else if (fenetre) {
          this.tableauExport.imprimerPdf(tableau, this.titre(), perimetre, fenetre);
        } else {
          this.tableauExport.exporterExcel(tableau, this.titre());
        }
      },
      // Un relevé incomplet passerait pour complet : rien n'est produit. L'erreur, elle, est déjà affichée.
      error: () => fenetre?.close(),
    });
  }

  private toutesLesLignes(): Observable<LigneTableau[]> {
    const page = (numero: number): Observable<{ numero: number; recues: number; tableau: LigneTableau[] }> =>
      this.charger()({ ...this.criteresStables(), page: numero, size: LIGNES_PAR_APPEL }).pipe(
        map(reponse => {
          const recues = reponse.body ?? [];
          return { numero, recues: recues.length, tableau: this.lireAvec(recues) };
        }),
      );
    // `defer` : rien ne part au serveur tant que la fenêtre du PDF n'est pas ouverte.
    return defer(() => page(0)).pipe(
      expand(({ numero, recues }) =>
        recues === LIGNES_PAR_APPEL && (numero + 1) * LIGNES_PAR_APPEL < LIGNES_MAX ? page(numero + 1) : EMPTY,
      ),
      // Les en-têtes reviennent avec chaque page : seuls les premiers comptent.
      reduce<{ tableau: LigneTableau[] }, LigneTableau[]>((tout, { tableau }) => tout.concat(tout.length ? tableau.slice(1) : tableau), []),
    );
  }

  /** Sans départage, deux lignes à égalité pourraient changer de page entre deux appels : l'une manquerait, l'autre doublerait. */
  private criteresStables(): Record<string, unknown> {
    const { sort, ...criteres } = this.criteres() ?? {};
    const tris = [sort ?? []].flat() as string[];
    return { ...criteres, sort: tris.some(tri => tri.startsWith('id,')) ? tris : [...tris, 'id,asc'] };
  }

  /** Pose des lignes dans le tableau, le lit, et remet les siennes : tout se passe avant le prochain affichage. */
  private lireAvec(lignes: T[]): LigneTableau[] {
    const affichees = this.lignes()();
    try {
      this.lignes().set(lignes);
      this.application.tick();
      return this.tableauExport.lireTableau(this.tableau());
    } finally {
      this.lignes().set(affichees);
      this.application.tick();
    }
  }

  private tableau(): HTMLTableElement | null {
    return document.querySelector('#entities table');
  }
}
