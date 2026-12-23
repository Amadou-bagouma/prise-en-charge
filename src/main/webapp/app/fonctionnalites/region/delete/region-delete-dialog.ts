import { Component, inject } from '@angular/core';

import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap/modal';

import { ITEM_DELETED_EVENT } from 'app/config';
import { SuppressionReferentiel } from 'app/shared/referentiel';
import { IRegion } from '../region.model';
import { RegionService } from '../service/region.service';

@Component({
  templateUrl: './region-delete-dialog.html',
  imports: [SuppressionReferentiel],
})
export class RegionDeleteDialog {
  region?: IRegion;

  protected readonly regionService = inject(RegionService);
  protected readonly activeModal = inject(NgbActiveModal);

  cancel(): void {
    this.activeModal.dismiss();
  }

  confirmDelete(id: number): void {
    this.regionService.delete(id).subscribe(() => {
      this.activeModal.close(ITEM_DELETED_EVENT);
    });
  }
}
