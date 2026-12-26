package ma.gmao.stock.dto;

/** Quantités d'une pièce à un emplacement du magasin. */
public record EmplacementStockDto(Long stockId, String emplacement, int quantitePhysique, int quantiteReservee) {
}
