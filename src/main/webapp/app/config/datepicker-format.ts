import { Injectable } from '@angular/core';
import { NgbDateParserFormatter, NgbDateStruct } from '@ng-bootstrap/ng-bootstrap/datepicker';

/** Une annee sur deux chiffres ne peut pas designer plus tard que dans dix ans, borne des calendriers (voir App). */
const ANNEES_A_VENIR = 10;

/**
 * Dates des calendriers au format francais jj-mm-aa.
 *
 * Deux chiffres ne disent pas le siecle : « 26 » vaut 2026, jamais 1926. Une annee que deux
 * chiffres rendraient fausse (une naissance en 1926) s'affiche donc sur quatre, et la saisie
 * accepte toujours jj-mm-aaaa. L'ancien format aaaa-mm-jj reste compris.
 */
@Injectable()
export class DateFrancaiseParserFormatter extends NgbDateParserFormatter {
  parse(value: string): NgbDateStruct | null {
    const texte = value.trim();
    const iso = /^(\d{4})-(\d{1,2})-(\d{1,2})$/.exec(texte);
    if (iso) {
      return { year: Number(iso[1]), month: Number(iso[2]), day: Number(iso[3]) };
    }
    const francaise = /^(\d{1,2})[-/. ](\d{1,2})[-/. ](\d{4}|\d{2})$/.exec(texte);
    if (!francaise) {
      return null;
    }
    const annee = Number(francaise[3]);
    return {
      year: francaise[3].length === 2 ? anneeComplete(annee) : annee,
      month: Number(francaise[2]),
      day: Number(francaise[1]),
    };
  }

  format(date: NgbDateStruct | null): string {
    if (!date) {
      return '';
    }
    const court = date.year % 100;
    const annee = anneeComplete(court) === date.year ? deuxChiffres(court) : String(date.year);
    return `${deuxChiffres(date.day)}-${deuxChiffres(date.month)}-${annee}`;
  }
}

/** L'annee la plus tardive qui finit par ces deux chiffres sans depasser la borne. */
function anneeComplete(deuxDerniersChiffres: number): number {
  const derniere = new Date().getFullYear() + ANNEES_A_VENIR;
  return derniere - ((((derniere - deuxDerniersChiffres) % 100) + 100) % 100);
}

function deuxChiffres(nombre: number): string {
  return String(nombre).padStart(2, '0');
}

/** Borne haute d'une date de naissance : « 35 » saisi pour 1935 donnerait 2035, le champ le refuse. */
export function aujourdhui(): NgbDateStruct {
  const jour = new Date();
  return { year: jour.getFullYear(), month: jour.getMonth() + 1, day: jour.getDate() };
}
