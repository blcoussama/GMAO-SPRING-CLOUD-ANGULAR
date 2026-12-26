package ma.gmao.stock.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;

/** Pièce du catalogue avec l'état de son stock. */
public record PieceDto(
        Long id,
        String reference,
        String designation,
        String unite,
        BigDecimal prixUnitaire,
        Long fournisseurId,
        int delaiAppro,
        ClasseAbc classeAbc,
        int criticite,
        int stockMin,
        int stockMax,
        boolean seuilsVerrouilles,
        EtatDormance etatDormance,
        int quantitePhysique,
        int quantiteReservee,
        int quantiteDisponible,
        int quantiteEnCommande,
        int quantiteManquante,
        boolean sousSeuilMin,
        BigDecimal valeurStock,
        Instant datePremiereEntree,
        Instant dateDerniereSortieOt,
        List<EmplacementStockDto> emplacements) {
}
