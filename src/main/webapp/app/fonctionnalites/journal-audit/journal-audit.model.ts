import dayjs from 'dayjs/esm';

export interface IJournalAudit {
  id: number;
  dateAction?: dayjs.Dayjs | null;
  utilisateur?: string | null;
  methodeHttp?: string | null;
  ressource?: string | null;
  identifiantRessource?: string | null;
  statutHttp?: number | null;
  adresseIp?: string | null;
}
