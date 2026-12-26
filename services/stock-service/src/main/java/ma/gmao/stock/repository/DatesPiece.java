package ma.gmao.stock.repository;

import java.time.Instant;

/** Dates d'une pièce tirées de ses mouvements, utiles à la dormance ; null si le mouvement n'a jamais eu lieu. */
public record DatesPiece(Long pieceId, Instant premiereEntree, Instant derniereSortieOt) {
}
