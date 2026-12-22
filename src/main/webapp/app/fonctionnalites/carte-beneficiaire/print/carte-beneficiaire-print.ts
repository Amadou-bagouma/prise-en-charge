import { Component, OnInit, computed, inject, input, signal } from '@angular/core';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { IAgent } from 'app/fonctionnalites/agent/agent.model';
import { AgentService } from 'app/fonctionnalites/agent/service/agent.service';
import { IAyantDroit } from 'app/fonctionnalites/ayant-droit/ayant-droit.model';
import { AyantDroitService } from 'app/fonctionnalites/ayant-droit/service/ayant-droit.service';
import { AlertError } from 'app/shared/alert';
import { TranslateDirective } from 'app/shared/language';
import { ICarteBeneficiaire, ICarteImprimable } from '../carte-beneficiaire.model';
import { CarteFaces } from './carte-faces';
import { MENTIONS_VIDES, MentionsCarteService } from './mentions-carte.service';

@Component({
  selector: 'jhi-carte-beneficiaire-print',
  templateUrl: './carte-beneficiaire-print.html',
  styleUrl: './carte-beneficiaire-print.scss',
  imports: [FontAwesomeModule, AlertError, TranslateDirective, CarteFaces],
})
export class CarteBeneficiairePrint implements OnInit {
  readonly carteBeneficiaire = input<ICarteBeneficiaire | null>(null);

  readonly agent = signal<IAgent | null>(null);
  readonly ayantDroit = signal<IAyantDroit | null>(null);
  /** L'agent auquel l'ayant droit est rattache : son telephone est celui de la carte. */
  readonly agentRattache = signal<IAgent | null>(null);

  /** La carte telle qu'elle s'imprime, une fois son titulaire chargé. */
  readonly carteImprimee = computed<ICarteImprimable>(() => {
    const carte = this.carteBeneficiaire();
    const titulaire = this.agent() ?? this.ayantDroit();
    return {
      id: carte?.id ?? 0,
      numeroCarte: carte?.numeroCarte,
      typeBeneficiaire: carte?.typeBeneficiaire,
      dateDebutValidite: carte?.dateDebutValidite,
      dateFinValidite: carte?.dateFinValidite,
      nom: titulaire?.nom,
      prenom: titulaire?.prenom,
      fonction: this.agent()?.fonction?.libelle,
      dateNaissance: titulaire?.dateNaissance,
      telephone: this.agent()?.telephone ?? this.agentRattache()?.telephone,
      photo: titulaire?.photo,
      photoContentType: titulaire?.photoContentType,
    };
  });

  /** Signature, nom du directeur général et téléphones du verso. */
  readonly mentions = signal(MENTIONS_VIDES);

  private readonly agentService = inject(AgentService);
  private readonly mentionsCarteService = inject(MentionsCarteService);
  private readonly ayantDroitService = inject(AyantDroitService);

  ngOnInit(): void {
    const carte = this.carteBeneficiaire();
    if (carte?.statutValidation !== 'VALIDEE') {
      return;
    }
    this.mentionsCarteService.charger().subscribe(mentions => this.mentions.set(mentions));
    const agentId = carte?.agent?.id;
    const ayantDroitId = carte?.ayantDroit?.id;

    // La carte d'un ayant droit porte aussi l'agent auquel il est rattache : le charger comme
    // titulaire imprimerait le nom, la photo et la date de naissance du parent.
    if (ayantDroitId == null && agentId != null) {
      this.agentService.find(agentId).subscribe(agent => this.agent.set(agent));
    }
    if (ayantDroitId != null) {
      this.ayantDroitService.find(ayantDroitId).subscribe(ayantDroit => {
        this.ayantDroit.set(ayantDroit);
        const rattacheId = ayantDroit.agent?.id;
        if (rattacheId != null) {
          this.agentService.find(rattacheId).subscribe(agent => this.agentRattache.set(agent));
        }
      });
    }
  }

  print(): void {
    if (this.carteBeneficiaire()?.statutValidation !== 'VALIDEE') {
      return;
    }
    globalThis.print();
  }

  previousState(): void {
    globalThis.history.back();
  }
}
