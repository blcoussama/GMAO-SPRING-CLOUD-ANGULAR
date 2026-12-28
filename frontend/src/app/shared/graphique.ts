import { Component, ElementRef, effect, input, viewChild } from '@angular/core';
import {
  BarController,
  BarElement,
  CategoryScale,
  Chart,
  Legend,
  LinearScale,
  Tooltip,
} from 'chart.js';

Chart.register(BarController, BarElement, CategoryScale, LinearScale, Tooltip, Legend);

/** Couleurs des séries, dans un ordre fixe, distinguables aussi par une personne daltonienne. */
export const COULEURS = ['#257de0', '#f47230', '#00b894', '#f2a600'] as const;

const ENCRE = '#666666';
const GRILLE = '#e4e4e4';

export interface Serie {
  libelle: string;
  valeurs: number[];
}

/**
 * Barres empilées ou simples, sur un seul axe de valeurs. Chaque écran affiche aussi les valeurs dans un tableau :
 * la couleur n'est jamais la seule façon de les lire.
 */
@Component({
  selector: 'app-graphique',
  template: `<div class="graphique" [style.height.px]="hauteur()">
    <canvas #zone role="img" [attr.aria-label]="description()"></canvas>
  </div>`,
})
export class Graphique {
  readonly categories = input.required<string[]>();
  readonly series = input.required<Serie[]>();
  readonly description = input.required<string>();
  readonly horizontal = input(false);
  readonly format = input<(valeur: number) => string>((valeur) => valeur.toLocaleString('fr-FR'));
  protected readonly hauteur = () => (this.horizontal() ? 90 + this.categories().length * 34 : 260);
  private readonly zone = viewChild.required<ElementRef<HTMLCanvasElement>>('zone');

  constructor() {
    effect((nettoyer) => {
      const graphique = this.dessiner();
      nettoyer(() => graphique.destroy());
    });
  }

  private dessiner(): Chart {
    const horizontal = this.horizontal();
    const format = this.format();
    const plusieurs = this.series().length > 1;
    const axeValeurs = {
      stacked: true,
      beginAtZero: true,
      grid: { color: GRILLE },
      border: { display: false },
      ticks: {
        color: ENCRE,
        callback: (valeur: string | number) => format(Number(valeur)),
        maxTicksLimit: 6,
      },
    };
    const axeCategories = { stacked: true, grid: { display: false }, ticks: { color: ENCRE } };
    return new Chart(this.zone().nativeElement, {
      type: 'bar',
      data: {
        labels: this.categories(),
        datasets: this.series().map((serie, i) => ({
          label: serie.libelle,
          data: serie.valeurs,
          backgroundColor: COULEURS[i],
          maxBarThickness: 22,
          borderColor: '#ffffff',
          borderWidth: plusieurs ? 1 : 0,
          borderRadius: plusieurs ? 0 : 4,
        })),
      },
      options: {
        indexAxis: horizontal ? 'y' : 'x',
        responsive: true,
        maintainAspectRatio: false,
        animation: false,
        interaction: { mode: 'index', axis: horizontal ? 'y' : 'x', intersect: false },
        scales: horizontal
          ? { x: axeValeurs, y: axeCategories }
          : { x: axeCategories, y: axeValeurs },
        plugins: {
          legend: {
            display: plusieurs,
            position: 'top',
            align: 'start',
            labels: { boxWidth: 12, color: ENCRE },
          },
          tooltip: {
            callbacks: {
              label: (point) => ` ${point.dataset.label} : ${format(Number(point.raw))}`,
            },
          },
        },
      },
    });
  }
}
