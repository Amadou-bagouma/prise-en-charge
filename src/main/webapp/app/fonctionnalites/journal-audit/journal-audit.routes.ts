import { Routes } from '@angular/router';

import { DESC } from 'app/config';
import { userRouteAccessService } from 'app/core/auth';
import { Authority } from 'app/shared/jhipster/constants';

const journalAuditRoute: Routes = [
  {
    path: '',
    loadComponent: () => import('./list/journal-audit').then(m => m.JournalAudit),
    data: {
      authorities: [Authority.ADMIN],
      defaultSort: `dateAction,${DESC}`,
    },
    canActivate: [userRouteAccessService],
  },
];

export default journalAuditRoute;
