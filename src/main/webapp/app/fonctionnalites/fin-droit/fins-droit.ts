import { NgClass } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { AlertError } from 'app/shared/alert';
import { FormatMediumDatePipe, FormatMediumDatetimePipe } from 'app/shared/date';
import { EtatFinDroit, IFinDroit, libelleEtatFinDroit, tonEtatFinDroit } from 'app/shared/fin-droit/fin-droit.model';
import { FinDroitService } from 'app/shared/fin-droit/fin-droit.service';

type Onglet = 'A_VENIR' | 'HISTORIQUE';

/**
 * Suivi des fins de droit : ce qui arrive (retraites programmées, enfants qui atteignent l'âge
 * limite) et ce qui a été décidé.
 */
@Component({
  selector: 'jhi-fins-droit',
  templateUrl: './fins-droit.html',
  imports: [NgClass, FormsModule, RouterLink, FontAwesomeModule, AlertError, FormatMediumDatePipe, FormatMediumDatetimePipe],
})
export class FinsDroit {
  readonly onglet = signal<Onglet>('A_VENIR');

  readonly jours = signal(90);
  readonly aVenir = signal<IFinDroit[]>([]);

  readonly etat = signal<EtatFinDroit | ''>('APPLIQUEE');
  readonly historique = signal<IFinDroit[]>([]);
  readonly page = signal(0);
  readonly total = signal(0);
  readonly taille = 20;

  readonly chargement = signal(false);

  readonly horizons = [30, 90, 180, 365];

  libelleEtat = libelleEtatFinDroit;
  tonEtat = tonEtatFinDroit;

  private readonly finDroitService = inject(FinDroitService);

  constructor() {
    this.chargerAVenir();
  }

  choisirOnglet(onglet: Onglet): void {
    this.onglet.set(onglet);
    if (onglet === 'A_VENIR') {
      this.chargerAVenir();
    } else {
      this.chargerHistorique(0);
    }
  }

  changerHorizon(jours: number): void {
    this.jours.set(jours);
    this.chargerAVenir();
  }

  changerEtat(etat: EtatFinDroit | ''): void {
    this.etat.set(etat);
    this.chargerHistorique(0);
  }

  chargerAVenir(): void {
    this.chargement.set(true);
    this.finDroitService.aVenir(this.jours()).subscribe({
      next: liste => {
        this.aVenir.set(liste);
        this.chargement.set(false);
      },
      error: () => this.chargement.set(false),
    });
  }

  chargerHistorique(page: number): void {
    this.chargement.set(true);
    this.finDroitService.lister(this.etat() || null, page, this.taille).subscribe({
      next: res => {
        this.historique.set(res.body ?? []);
        this.total.set(Number(res.headers.get('X-Total-Count') ?? 0));
        this.page.set(page);
        this.chargement.set(false);
      },
      error: () => this.chargement.set(false),
    });
  }

  derniere(): boolean {
    return (this.page() + 1) * this.taille >= this.total();
  }

  agent(f: IFinDroit): string {
    return [f.agentNom, f.agentPrenom].filter(Boolean).join(' ');
  }

  concerne(f: IFinDroit): string {
    return f.ayantDroitId ? [f.ayantDroitNom, f.ayantDroitPrenom].filter(Boolean).join(' ') : 'L’agent lui-même';
  }

  joursRestants(f: IFinDroit): number | null {
    if (!f.dateEffet) {
      return null;
    }
    const aujourdhui = new Date();
    aujourdhui.setHours(0, 0, 0, 0);
    return Math.round((f.dateEffet.toDate().getTime() - aujourdhui.getTime()) / 86_400_000);
  }
}
