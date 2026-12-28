package ma.gmao.achat.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Predicate;
import ma.gmao.achat.entity.Commande;
import ma.gmao.achat.entity.DemandeAchat;
import ma.gmao.achat.entity.StatutCommande;
import ma.gmao.achat.entity.StatutDA;
import org.springframework.data.jpa.domain.Specification;

/** Filtres facultatifs : un filtre absent (null ou vide) n'est pas appliqué. */
public final class Filtres {

    private Filtres() {
    }

    public static Specification<DemandeAchat> demandes(List<StatutDA> statuts, Boolean urgente, Long pieceId,
                                                       Long fournisseurId) {
        return (demande, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (statuts != null && !statuts.isEmpty()) {
                conditions.add(demande.get("statut").in(statuts));
            }
            if (urgente != null) {
                conditions.add(cb.equal(demande.get("urgente"), urgente));
            }
            if (pieceId != null) {
                conditions.add(cb.equal(demande.get("pieceId"), pieceId));
            }
            if (fournisseurId != null) {
                conditions.add(cb.equal(demande.get("fournisseurId"), fournisseurId));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    /** enRetard suit la même règle que Commande.estEnRetard. */
    public static Specification<Commande> commandes(List<StatutCommande> statuts, Long fournisseurId,
                                                    Boolean enRetard, LocalDate aujourdHui) {
        return (commande, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (statuts != null && !statuts.isEmpty()) {
                conditions.add(commande.get("statut").in(statuts));
            }
            if (fournisseurId != null) {
                conditions.add(cb.equal(commande.get("fournisseurId"), fournisseurId));
            }
            if (enRetard != null) {
                Predicate retard = cb.and(
                        cb.isNotNull(commande.get("dateLivraisonPrevue")),
                        cb.lessThan(commande.<LocalDate>get("dateLivraisonPrevue"), aujourdHui),
                        cb.not(commande.get("statut").in(StatutCommande.RECUE, StatutCommande.ANNULEE)));
                conditions.add(enRetard ? retard : cb.not(retard));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
