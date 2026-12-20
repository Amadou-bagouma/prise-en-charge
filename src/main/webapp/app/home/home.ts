import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';

import { AccountService } from 'app/core/auth';
import { voitBeneficiaires, voitReferentiel } from 'app/shared/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority as Role } from 'app/shared/jhipster/constants';

@Component({
  selector: 'jhi-home',
  templateUrl: './home.html',
  styleUrl: './home.scss',
  imports: [RouterLink, FontAwesomeModule],
})
export default class Home {
  private readonly accountService = inject(AccountService);
  // eslint-disable-next-line @typescript-eslint/member-ordering
  public readonly account = this.accountService.account;
  /** Le raccourci vers les établissements est un écran du référentiel. */
  // eslint-disable-next-line @typescript-eslint/member-ordering
  readonly voitReferentiel = computed(() => voitReferentiel(this.accountService));
  // Un raccourci ne s'affiche qu'avec le droit d'ouvrir l'écran : sinon il mènerait à un refus.
  readonly voitBeneficiaires = computed(() => voitBeneficiaires(this.accountService));
  readonly voitDemandes = computed(() => this.accountService.hasAnyAuthority([Action.DEMANDE_CONSULTER, Role.ADMIN]));
  readonly voitTaches = computed(() => this.accountService.hasAnyAuthority([Action.TACHE_CONSULTER, Role.ADMIN]));
  readonly voitPieces = computed(() => this.accountService.hasAnyAuthority([Action.PIECE_CONSULTER, Role.ADMIN]));

  private readonly router = inject(Router);

  login(): void {
    this.router.navigate(['/login']);
  }
}
