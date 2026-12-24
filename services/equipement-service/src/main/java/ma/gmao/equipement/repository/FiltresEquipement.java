package ma.gmao.equipement.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Predicate;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.StatutEquipement;
import org.springframework.data.jpa.domain.Specification;

/** Filtres facultatifs de la liste des équipements : un filtre absent (null) n'est pas appliqué. */
public final class FiltresEquipement {

    private static final char ECHAPPEMENT = '\\';

    private FiltresEquipement() {
    }

    public static Specification<Equipement> avec(StatutEquipement statut, Long atelierId, Integer criticite,
                                                 String recherche) {
        return (equipement, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (statut != null) {
                conditions.add(cb.equal(equipement.get("statut"), statut));
            }
            if (atelierId != null) {
                conditions.add(cb.equal(equipement.get("atelier").get("id"), atelierId));
            }
            if (criticite != null) {
                conditions.add(cb.equal(equipement.get("criticite"), criticite));
            }
            if (recherche != null && !recherche.isBlank()) {
                String motif = "%" + echapper(recherche.strip().toLowerCase(Locale.ROOT)) + "%";
                conditions.add(cb.or(
                        cb.like(cb.lower(equipement.get("code")), motif, ECHAPPEMENT),
                        cb.like(cb.lower(equipement.get("designation")), motif, ECHAPPEMENT)));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    /** Les caractères spéciaux de LIKE (% et _) sont cherchés tels quels. */
    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
