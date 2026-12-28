package ma.gmao.maintenance.repository;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import ma.gmao.maintenance.entity.Affectation;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.entity.TypeOT;
import org.springframework.data.jpa.domain.Specification;

/** Filtres facultatifs des OT : un filtre absent (null ou vide) n'est pas appliqué. */
public final class FiltresOt {

    private FiltresOt() {
    }

    public static Specification<OrdreTravail> avec(List<StatutOT> statuts, String technicienId, Long equipementId,
                                                   TypeOT type) {
        return (ot, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (statuts != null && !statuts.isEmpty()) {
                conditions.add(ot.get("statut").in(statuts));
            }
            if (technicienId != null) {
                Subquery<Long> affectes = requete.subquery(Long.class);
                Root<Affectation> affectation = affectes.from(Affectation.class);
                affectes.select(affectation.get("ordreTravail").get("id"))
                        .where(cb.equal(affectation.get("technicienId"), technicienId));
                conditions.add(ot.get("id").in(affectes));
            }
            if (equipementId != null) {
                conditions.add(cb.equal(ot.get("equipementId"), equipementId));
            }
            if (type != null) {
                conditions.add(cb.equal(ot.get("type"), type));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
