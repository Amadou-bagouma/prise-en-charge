import { Component, inject } from '@angular/core';

import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { ITEM_DELETED_EVENT } from 'app/config';
import { SuppressionReferentiel } from 'app/shared/referentiel';
import { ITypeSoin } from '../type-soin.model';
import { TypeSoinService } from '../service/type-soin.service';

@Component({
  templateUrl: './type-soin-delete-dialog.html',
  imports: [SuppressionReferentiel],
})
export class TypeSoinDeleteDialog {
  typeSoin?: ITypeSoin;

  protected readonly typeSoinService = inject(TypeSoinService);
  protected readonly activeModal = inject(NgbActiveModal);

  cancel(): void {
    this.activeModal.dismiss();
  }

  confirmDelete(id: number): void {
    this.typeSoinService.delete(id).subscribe(() => {
      this.activeModal.close(ITEM_DELETED_EVENT);
    });
  }
}
