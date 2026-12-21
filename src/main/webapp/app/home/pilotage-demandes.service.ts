import { HttpClient, HttpParams } from '@angular/common/http';
import { Service, computed, inject, signal } from '@angular/core';

import { Subscription } from 'rxjs';

import { serverApiUrl } from 'app/config';
import { StatutDemande } from 'app/fonctionnalites/enumerations/statut-demande.model';

export interface IStatutDemandeCount {
  statut: StatutDemande;
  nombre: number;
}

@Service()
export class PilotageDemandesService {
  readonly statuts = signal<IStatutDemandeCount[]>([]);
  readonly total = computed(() => this.statuts().reduce((somme, statut) => somme + statut.nombre, 0));
  readonly enChargement = signal(false);
  readonly erreur = signal(false);

  private readonly http = inject(HttpClient);
  private requete?: Subscription;

  charger(nombreJours: number): void {
    const dateFin = new Date();
    const dateDebut = new Date(dateFin);
    dateDebut.setUTCDate(dateDebut.getUTCDate() - nombreJours);
    const params = new HttpParams().set('dateDebut', dateDebut.toISOString()).set('dateFin', dateFin.toISOString());

    this.requete?.unsubscribe();
    this.statuts.set([]);
    this.enChargement.set(true);
    this.erreur.set(false);
    this.requete = this.http.get<IStatutDemandeCount[]>(`${serverApiUrl}api/demande-prise-en-charges/pilotage`, { params }).subscribe({
      next: statuts => {
        this.statuts.set(statuts);
        this.enChargement.set(false);
      },
      error: () => {
        this.erreur.set(true);
        this.enChargement.set(false);
      },
    });
  }
}
