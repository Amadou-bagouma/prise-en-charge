import { Routes } from '@angular/router';

import { impressionRegionGuard } from 'app/shared/auth';
import { ASC } from 'app/config';
import { userRouteAccessService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';

import CarteBeneficiaireResolve from './route/carte-beneficiaire-routing-resolve.service';

const carteBeneficiaireRoute: Routes = [
  {
    path: '',
    loadComponent: () => import('./list/carte-beneficiaire').then(m => m.CarteBeneficiaire),
    data: {
      defaultSort: `id,${ASC}`,
      authorities: [Action.CARTE_CONSULTER, Action.CARTE_VALIDER_DRH_1, Action.CARTE_VALIDER_DRH_2, Authority.ADMIN],
    },
    canActivate: [userRouteAccessService],
  },
  {
    path: 'impression-region',
    loadComponent: () => import('./print/cartes-region-print').then(m => m.CartesRegionPrint),
    data: {
      authorities: [Action.CARTE_IMPRIMER, Authority.ADMIN],
    },
    canActivate: [userRouteAccessService, impressionRegionGuard],
  },
  {
    path: 'visas-region',
    loadComponent: () => import('./visas/visas-region').then(m => m.VisasRegion),
    data: {
      authorities: [Action.CARTE_VALIDER_DRH_1, Action.CARTE_VALIDER_DRH_2],
    },
    canActivate: [userRouteAccessService],
  },
  {
    path: 'premieres-cartes',
    loadComponent: () => import('./premieres/premieres-cartes').then(m => m.PremieresCartes),
    data: {
      authorities: [Action.CARTE_CREER, Authority.ADMIN],
      // Établir une carte demande les deux : le droit, et la qualité de validateur DRH.
      authoriteRequise: Authority.VALIDATEUR_DRH,
    },
    canActivate: [userRouteAccessService],
  },
  {
    path: ':id/view',
    loadComponent: () => import('./detail/carte-beneficiaire-detail').then(m => m.CarteBeneficiaireDetail),
    resolve: {
      carteBeneficiaire: CarteBeneficiaireResolve,
    },
    data: {
      authorities: [Action.CARTE_CONSULTER, Action.CARTE_VALIDER_DRH_1, Action.CARTE_VALIDER_DRH_2, Authority.ADMIN],
    },
    canActivate: [userRouteAccessService],
  },
  {
    path: ':id/print',
    loadComponent: () => import('./print/carte-beneficiaire-print').then(m => m.CarteBeneficiairePrint),
    resolve: {
      carteBeneficiaire: CarteBeneficiaireResolve,
    },
    data: {
      authorities: [Action.CARTE_IMPRIMER, Authority.ADMIN],
    },
    canActivate: [userRouteAccessService],
  },
  {
    path: 'new',
    loadComponent: () => import('./update/carte-beneficiaire-update').then(m => m.CarteBeneficiaireUpdate),
    resolve: {
      carteBeneficiaire: CarteBeneficiaireResolve,
    },
    data: {
      authorities: [Action.CARTE_CREER, Authority.ADMIN],
      // Établir une carte demande les deux : le droit, et la qualité de validateur DRH.
      authoriteRequise: Authority.VALIDATEUR_DRH,
    },
    canActivate: [userRouteAccessService],
  },
  {
    path: ':id/edit',
    loadComponent: () => import('./update/carte-beneficiaire-update').then(m => m.CarteBeneficiaireUpdate),
    resolve: {
      carteBeneficiaire: CarteBeneficiaireResolve,
    },
    data: {
      authorities: [Action.CARTE_MODIFIER, Authority.ADMIN],
    },
    canActivate: [userRouteAccessService],
  },
];

export default carteBeneficiaireRoute;
