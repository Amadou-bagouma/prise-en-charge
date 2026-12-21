import { Routes } from '@angular/router';

import { beneficiairesVisibleGuard, referentielVisibleGuard } from 'app/shared/auth';

const routes: Routes = [
  {
    path: 'user-management',
    title: 'userManagement.home.title',
    loadChildren: () => import('./admin/user-management/user-management.routes'),
  },
  {
    path: 'authority',
    title: 'peccnssApp.adminAuthority.home.title',
    loadChildren: () => import('./admin/authority/authority.routes'),
  },
  {
    path: 'profil',
    title: 'peccnssApp.profil.home.title',
    loadChildren: () => import('./profil/profil.routes'),
  },
  {
    path: 'gestion',
    canActivate: [referentielVisibleGuard],
    title: 'peccnssApp.gestion.home.title',
    loadChildren: () => import('./gestion/gestion.routes'),
  },
  {
    path: 'fonction',
    canActivate: [referentielVisibleGuard],
    title: 'peccnssApp.fonction.home.title',
    loadChildren: () => import('./fonction/fonction.routes'),
  },
  {
    path: 'type-soin',
    canActivate: [referentielVisibleGuard],
    title: 'peccnssApp.typeSoin.home.title',
    loadChildren: () => import('./type-soin/type-soin.routes'),
  },
  {
    path: 'region',
    canActivate: [referentielVisibleGuard],
    title: 'peccnssApp.region.home.title',
    loadChildren: () => import('./region/region.routes'),
  },
  {
    path: 'direction',
    canActivate: [referentielVisibleGuard],
    title: 'peccnssApp.direction.home.title',
    loadChildren: () => import('./direction/direction.routes'),
  },
  {
    path: 'agent',
    canActivate: [beneficiairesVisibleGuard],
    title: 'peccnssApp.agent.home.title',
    loadChildren: () => import('./agent/agent.routes'),
  },
  {
    path: 'ayant-droit',
    canActivate: [beneficiairesVisibleGuard],
    title: 'peccnssApp.ayantDroit.home.title',
    loadChildren: () => import('./ayant-droit/ayant-droit.routes'),
  },
  {
    path: 'etablissement-sante',
    canActivate: [referentielVisibleGuard],
    title: 'peccnssApp.etablissementSante.home.title',
    loadChildren: () => import('./etablissement-sante/etablissement-sante.routes'),
  },
  {
    path: 'demande-prise-en-charge',
    title: 'peccnssApp.demandePriseEnCharge.home.title',
    loadChildren: () => import('./demande-prise-en-charge/demande-prise-en-charge.routes'),
  },
  {
    path: 'piece-justificative',
    title: 'peccnssApp.pieceJustificative.home.title',
    loadChildren: () => import('./piece-justificative/piece-justificative.routes'),
  },
  {
    path: 'tache',
    title: 'peccnssApp.tache.home.title',
    loadChildren: () => import('./tache/tache.routes'),
  },
  {
    path: 'boite-reception',
    title: 'peccnssApp.boiteReception.home.title',
    loadChildren: () => import('./boite-reception/boite-reception.routes'),
  },
  {
    path: 'notification',
    title: 'peccnssApp.notification.home.title',
    loadChildren: () => import('./notification/notification.routes'),
  },
  {
    path: 'historique-action',
    title: 'peccnssApp.historiqueAction.home.title',
    loadChildren: () => import('./historique-action/historique-action.routes'),
  },
  {
    path: 'journal-audit',
    title: 'Journaux d’audit',
    loadChildren: () => import('./journal-audit/journal-audit.routes'),
  },
  {
    path: 'carte-beneficiaire',
    canActivate: [beneficiairesVisibleGuard],
    title: 'peccnssApp.carteBeneficiaire.home.title',
    loadChildren: () => import('./carte-beneficiaire/carte-beneficiaire.routes'),
  },
  {
    // Le suivi des fins de droit : a venir (retraites, limites d'age) et decisions prises.
    path: 'fins-droit',
    canActivate: [beneficiairesVisibleGuard],
    title: 'peccnssApp.finDroit.home.title',
    loadChildren: () => import('./fin-droit/fin-droit.routes'),
  },
  {
    // L'espace d'un agent : ses dossiers, ses ayants droit, sa carte. Le serveur borne deja ce
    // que les listes lui rapportent ; cet ecran les rassemble en une page.
    path: 'mon-espace',
    title: 'Mon espace',
    loadChildren: () => import('./espace-agent/espace-agent.routes'),
  },
  {
    // Les reglages de l'application : durees de validite, mentions imprimees, signature.
    path: 'parametre',
    canActivate: [referentielVisibleGuard],
    title: 'Paramètres',
    loadChildren: () => import('./parametre/parametre.routes'),
  },
  // jhipster-needle-add-entity-route - JHipster will add entity modules routes here
];

export default routes;
