package ma.gmao.stock.repository;

/** Quantité manquante d'une pièce, tous OT confondus. */
public record ManquePiece(Long pieceId, long quantite) {
}
