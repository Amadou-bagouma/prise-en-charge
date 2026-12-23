import { Component, inject } from '@angular/core';

import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { ITEM_DELETED_EVENT } from 'app/config';
import { SuppressionReferentiel } from 'app/shared/referentiel';
import { IDirection } from '../direction.model';
import { DirectionService } from '../service/direction.service';

@Component({
  templateUrl: './direction-delete-dialog.html',
  imports: [SuppressionReferentiel],
})
export class DirectionDeleteDialog {
  direction?: IDirection;

  protected readonly directionService = inject(DirectionService);
  protected readonly activeModal = inject(NgbActiveModal);

  cancel(): void {
    this.activeModal.dismiss();
  }

  confirmDelete(id: number): void {
    this.directionService.delete(id).subscribe(() => {
      this.activeModal.close(ITEM_DELETED_EVENT);
    });
  }
}
