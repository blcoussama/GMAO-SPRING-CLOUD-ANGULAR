import { Component, Injectable, input, output } from '@angular/core';
import { MatPaginatorIntl, MatPaginatorModule } from '@angular/material/paginator';
import { Page } from './modeles';

@Injectable()
export class PaginationEnFrancais extends MatPaginatorIntl {
  override itemsPerPageLabel = 'Lignes par page';
  override nextPageLabel = 'Page suivante';
  override previousPageLabel = 'Page précédente';
  override getRangeLabel = (page: number, taille: number, total: number) =>
    total === 0
      ? 'Aucun résultat'
      : `${page * taille + 1} – ${Math.min((page + 1) * taille, total)} sur ${total}`;
}

/** Page affichée d'une liste ; masquée quand tout tient sur une page. */
@Component({
  selector: 'app-pagination',
  imports: [MatPaginatorModule],
  providers: [{ provide: MatPaginatorIntl, useClass: PaginationEnFrancais }],
  template: `
    @if (page().totalPages > 1) {
      <mat-paginator
        [length]="page().totalElements"
        [pageIndex]="page().number"
        [pageSize]="page().size"
        [hidePageSize]="true"
        (page)="changer.emit($event.pageIndex)"
      />
    }
  `,
})
export class Pagination {
  readonly page = input.required<Page<unknown>['page']>();
  readonly changer = output<number>();
}
