import { Component, inject } from '@angular/core';

import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { ITEM_DELETED_EVENT } from 'app/config';
import { SuppressionReferentiel } from 'app/shared/referentiel';
import { IFonction } from '../fonction.model';
import { FonctionService } from '../service/fonction.service';

@Component({
  templateUrl: './fonction-delete-dialog.html',
  imports: [SuppressionReferentiel],
})
export class FonctionDeleteDialog {
  fonction?: IFonction;

  protected readonly fonctionService = inject(FonctionService);
  protected readonly activeModal = inject(NgbActiveModal);

  cancel(): void {
    this.activeModal.dismiss();
  }

  confirmDelete(id: number): void {
    this.fonctionService.delete(id).subscribe(() => {
      this.activeModal.close(ITEM_DELETED_EVENT);
    });
  }
}
