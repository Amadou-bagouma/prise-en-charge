import { Component, inject } from '@angular/core';

import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { ITEM_DELETED_EVENT } from 'app/config';
import { SuppressionReferentiel } from 'app/shared/referentiel';
import { IGestion } from '../gestion.model';
import { GestionService } from '../service/gestion.service';

@Component({
  templateUrl: './gestion-delete-dialog.html',
  imports: [SuppressionReferentiel],
})
export class GestionDeleteDialog {
  gestion?: IGestion;

  protected readonly gestionService = inject(GestionService);
  protected readonly activeModal = inject(NgbActiveModal);

  cancel(): void {
    this.activeModal.dismiss();
  }

  confirmDelete(id: number): void {
    this.gestionService.delete(id).subscribe(() => {
      this.activeModal.close(ITEM_DELETED_EVENT);
    });
  }
}
