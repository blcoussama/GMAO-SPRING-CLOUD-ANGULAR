package ma.gmao.achat.dto;

import java.math.BigDecimal;
import java.time.Instant;

import ma.gmao.achat.entity.OrigineDA;
import ma.gmao.achat.entity.StatutDA;

public record DemandeAchatDto(
        Long id,
        Long pieceId,
        Long fournisseurId,
        Long otId,
        int quantite,
        BigDecimal prixUnitaire,
        int delaiApproJours,
        boolean urgente,
        OrigineDA origine,
        StatutDA statut,
        String motifRejet,
        Instant dateCreation,
        String decideurId,
        Instant dateDecision,
        Long commandeId) {
}
