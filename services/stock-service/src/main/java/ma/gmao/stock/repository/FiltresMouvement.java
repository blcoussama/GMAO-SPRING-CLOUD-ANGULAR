package ma.gmao.stock.repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.TypeMouvement;
import org.springframework.data.jpa.domain.Specification;

/** Filtres facultatifs de l'historique des mouvements : un filtre absent (null ou vide) n'est pas appliqué. */
public final class FiltresMouvement {

    private FiltresMouvement() {
    }

    /** Période : à partir de debut inclus, jusqu'à fin exclue. */
    public static Specification<Mouvement> avec(Long pieceId, Long otId, List<TypeMouvement> types,
                                                Instant debut, Instant fin) {
        return (mouvement, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (pieceId != null) {
                conditions.add(cb.equal(mouvement.get("piece").get("id"), pieceId));
            }
            if (otId != null) {
                conditions.add(cb.equal(mouvement.get("otId"), otId));
            }
            if (types != null && !types.isEmpty()) {
                conditions.add(mouvement.get("type").in(types));
            }
            if (debut != null) {
                conditions.add(cb.greaterThanOrEqualTo(mouvement.get("date"), debut));
            }
            if (fin != null) {
                conditions.add(cb.lessThan(mouvement.get("date"), fin));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
