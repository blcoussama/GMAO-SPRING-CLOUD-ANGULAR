package ma.gmao.stock.dto;

/** Les deux réservations après le transfert. */
public record TransfertResultatDto(ReservationDto source, ReservationDto cible) {
}
