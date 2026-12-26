package ma.gmao.stock.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.entity.Piece;
import org.springframework.data.jpa.domain.Specification;

/** Filtres facultatifs du catalogue : un filtre absent (null ou vide) n'est pas appliqué. */
public final class FiltresPiece {

    private static final char ECHAPPEMENT = '\\';

    private FiltresPiece() {
    }

    public static Specification<Piece> avec(String recherche, ClasseAbc classeAbc, Integer criticite,
                                            boolean sousSeuilMin, EtatDormance etatDormance, List<Long> ids) {
        return (piece, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (recherche != null && !recherche.isBlank()) {
                String motif = "%" + echapper(recherche.strip().toLowerCase(Locale.ROOT)) + "%";
                conditions.add(cb.or(
                        cb.like(cb.lower(piece.get("reference")), motif, ECHAPPEMENT),
                        cb.like(cb.lower(piece.get("designation")), motif, ECHAPPEMENT)));
            }
            if (classeAbc != null) {
                conditions.add(cb.equal(piece.get("classeAbc"), classeAbc));
            }
            if (criticite != null) {
                conditions.add(cb.equal(piece.get("criticite"), criticite));
            }
            if (sousSeuilMin) {
                // Même règle que Piece.estSousSeuilMin
                Path<Integer> physique = piece.get("stock").get("quantitePhysique");
                Path<Integer> reservee = piece.get("stock").get("quantiteReservee");
                conditions.add(cb.lessThanOrEqualTo(cb.diff(physique, reservee), piece.<Integer>get("stockMin")));
            }
            if (etatDormance != null) {
                conditions.add(cb.equal(piece.get("etatDormance"), etatDormance));
            }
            if (ids != null && !ids.isEmpty()) {
                conditions.add(piece.get("id").in(ids));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    /** Les caractères spéciaux de LIKE (% et _) sont cherchés tels quels. */
    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
