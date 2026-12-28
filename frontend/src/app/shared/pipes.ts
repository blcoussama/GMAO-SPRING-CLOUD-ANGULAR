import { Pipe, PipeTransform } from '@angular/core';

const FUSEAU = 'Africa/Casablanca';
const JOUR = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'short', timeZone: FUSEAU });
const HEURE = new Intl.DateTimeFormat('fr-FR', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: FUSEAU,
});
const DIRHAMS = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 });
const DIRHAMS_ET_CENTIMES = new Intl.NumberFormat('fr-FR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});
const MOIS = new Intl.DateTimeFormat('fr-FR', { month: 'long', year: 'numeric', timeZone: 'UTC' });
const POURCENT = new Intl.NumberFormat('fr-FR', { style: 'percent', maximumFractionDigits: 1 });

/** Date à l'heure du Maroc ; « jour » pour une date sans heure. */
@Pipe({ name: 'dateMaroc' })
export class DateMarocPipe implements PipeTransform {
  transform(valeur: string | null | undefined, format: 'heure' | 'jour' = 'heure'): string {
    if (!valeur) {
      return '—';
    }
    // Une date simple (AAAA-MM-JJ) ne change pas de jour selon le fuseau
    const date = new Date(valeur.length === 10 ? `${valeur}T12:00:00Z` : valeur);
    return (format === 'jour' ? JOUR : HEURE).format(date);
  }
}

/** Mois AAAA-MM affiché en toutes lettres. */
@Pipe({ name: 'mois' })
export class MoisPipe implements PipeTransform {
  transform(valeur: string): string {
    return MOIS.format(new Date(`${valeur}-01T00:00:00Z`));
  }
}

@Pipe({ name: 'dh' })
export class DirhamsPipe implements PipeTransform {
  transform(valeur: number | null | undefined): string {
    if (valeur == null) {
      return '—';
    }
    const format = Number.isInteger(valeur) ? DIRHAMS : DIRHAMS_ET_CENTIMES;
    return `${format.format(valeur)}\u00a0DH`;
  }
}

@Pipe({ name: 'taux' })
export class TauxPipe implements PipeTransform {
  transform(valeur: number | null | undefined): string {
    return valeur == null ? '—' : POURCENT.format(valeur);
  }
}

/** Durée en minutes affichée en jours, heures et minutes. */
export function formaterDuree(minutes: number | null | undefined): string {
  if (minutes == null) {
    return '—';
  }
  const jours = Math.floor(minutes / 1440);
  const heures = Math.floor((minutes % 1440) / 60);
  const reste = minutes % 60;
  if (jours > 0) {
    return heures > 0 ? `${jours} j ${heures} h` : `${jours} j`;
  }
  if (heures > 0) {
    return reste > 0 ? `${heures} h ${reste} min` : `${heures} h`;
  }
  return `${reste} min`;
}

@Pipe({ name: 'duree' })
export class DureePipe implements PipeTransform {
  transform = formaterDuree;
}
