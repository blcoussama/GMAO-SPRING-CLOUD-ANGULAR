package ma.gmao.stock.repository;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import org.springframework.data.jpa.domain.Specification;

/** Filtres facultatifs des réservations : un filtre absent (null ou vide) n'est pas appliqué. */
public final class FiltresReservation {

    private FiltresReservation() {
    }

    public static Specification<Reservation> avec(Long otId, Long pieceId, List<StatutReservation> statuts,
                                                  boolean aPreparer) {
        return (reservation, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (otId != null) {
                conditions.add(cb.equal(reservation.get("otId"), otId));
            }
            if (pieceId != null) {
                conditions.add(cb.equal(reservation.get("piece").get("id"), pieceId));
            }
            if (statuts != null && !statuts.isEmpty()) {
                conditions.add(reservation.get("statut").in(statuts));
            }
            if (aPreparer) {
                conditions.add(reservation.get("statut").in(StatutReservation.PARTIELLE, StatutReservation.COMPLETE));
                conditions.add(cb.greaterThan(reservation.<Integer>get("quantiteReservee"),
                        reservation.<Integer>get("quantiteSortie")));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
