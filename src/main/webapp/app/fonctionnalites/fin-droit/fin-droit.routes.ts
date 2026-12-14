import { Routes } from '@angular/router';

import { userRouteAccessService } from 'app/core/auth';
import { Action } from 'app/shared/jhipster/actions.constants';
import { Authority } from 'app/shared/jhipster/constants';

const finDroitRoute: Routes = [
  {
    path: '',
    loadComponent: () => import('./fins-droit').then(m => m.FinsDroit),
    data: {
      authorities: [Action.AGENT_CONSULTER, Action.AYANT_DROIT_CONSULTER, Authority.ADMIN],
    },
    canActivate: [userRouteAccessService],
  },
];

export default finDroitRoute;
