import { Component, inject, signal } from '@angular/core';

import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { NgbPagination } from '@ng-bootstrap/ng-bootstrap/pagination';

import { TOTAL_COUNT_RESPONSE_HEADER } from 'app/config';
import { FormatMediumDatetimePipe } from 'app/shared/date';
import { ItemCount } from 'app/shared/pagination';
import { IJournalAudit } from '../journal-audit.model';
import { JournalAuditService } from '../service/journal-audit.service';

@Component({
  selector: 'jhi-journal-audit',
  templateUrl: './journal-audit.html',
  imports: [FontAwesomeModule, FormatMediumDatetimePipe, NgbPagination, ItemCount],
})
export class JournalAudit {
  readonly entrees = signal<IJournalAudit[]>([]);
  readonly chargement = signal(false);
  readonly erreur = signal(false);
  readonly page = signal(1);
  readonly totalItems = signal(0);
  readonly itemsPerPage = 20;

  private readonly journalAuditService = inject(JournalAuditService);

  constructor() {
    this.charger();
  }

  charger(page = this.page()): void {
    this.chargement.set(true);
    this.erreur.set(false);
    this.journalAuditService.query(page - 1, this.itemsPerPage).subscribe({
      next: response => {
        this.entrees.set(response.body ?? []);
        this.totalItems.set(Number(response.headers.get(TOTAL_COUNT_RESPONSE_HEADER) ?? 0));
        this.page.set(page);
        this.chargement.set(false);
      },
      error: () => {
        this.entrees.set([]);
        this.totalItems.set(0);
        this.erreur.set(true);
        this.chargement.set(false);
      },
    });
  }

  statutReussi(statut: number | null | undefined): boolean {
    return statut !== null && statut !== undefined && statut >= 200 && statut < 400;
  }
}
