/** Dates au format AAAA-MM-JJ et mois au format AAAA-MM, à l'heure du Maroc. */
const JOUR = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Africa/Casablanca',
  dateStyle: 'short',
});

export const aujourdHui = (): string => JOUR.format(new Date());
export const moisCourant = (): string => aujourdHui().slice(0, 7);

/** Du premier jour du mois à aujourd'hui. */
export const ceMois = () => ({ debut: `${moisCourant()}-01`, fin: aujourdHui() });

/** Mois situé n mois avant (AAAA-MM). */
export function moisAvant(mois: string, n: number): string {
  const [annee, numero] = mois.split('-').map(Number);
  const total = annee * 12 + (numero - 1) - n;
  return `${Math.floor(total / 12)}-${String((total % 12) + 1).padStart(2, '0')}`;
}
