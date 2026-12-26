package ma.gmao.stock.service;

import java.time.Instant;

import ma.gmao.stock.dto.DecisionDormanceDto;
import ma.gmao.stock.dto.DecisionDormanceRequete;
import ma.gmao.stock.entity.DecisionDormance;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeDecision;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.mapper.StockMapper;
import ma.gmao.stock.repository.DecisionDormanceRepository;
import ma.gmao.stock.repository.PieceRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Décisions du magasinier sur les pièces dormantes. */
@Service
public class DecisionDormanceService {

    private final PieceRepository pieces;
    private final DecisionDormanceRepository decisions;
    private final MouvementService mouvements;

    public DecisionDormanceService(PieceRepository pieces, DecisionDormanceRepository decisions,
                                   MouvementService mouvements) {
        this.pieces = pieces;
        this.decisions = decisions;
        this.mouvements = mouvements;
    }

    /** La décision, ses effets sur les seuils et son mouvement éventuel sont enregistrés ensemble ou pas du tout. */
    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50)
    @Transactional
    public DecisionDormanceDto decider(Long pieceId, DecisionDormanceRequete requete, String auteurId) {
        if (reduitLeStock(requete.decision()) && requete.quantite() == null) {
            throw MetierException.quantiteObligatoire();
        }
        Piece piece = pieces.findById(pieceId).orElseThrow(() -> MetierException.pieceIntrouvable(pieceId));
        if (!piece.estDormante()) {
            throw MetierException.pieceNonDormante();
        }
        Mouvement mouvement = switch (requete.decision()) {
            case CONSERVER -> null;
            case NE_PLUS_RACHETER -> {
                piece.nePlusRacheter();
                yield null;
            }
            case RETOUR_FOURNISSEUR -> retirer(piece, TypeMouvement.RETOUR_FOURNISSEUR, requete, auteurId);
            case MISE_AU_REBUT -> retirer(piece, TypeMouvement.MISE_AU_REBUT, requete, auteurId);
        };
        return StockMapper.versDto(decisions.save(new DecisionDormance(piece, requete.decision(), requete.motif(),
                auteurId, Instant.now(), mouvement)));
    }

    private Mouvement retirer(Piece piece, TypeMouvement type, DecisionDormanceRequete requete, String auteurId) {
        return mouvements.retirer(piece, type, requete.quantite(), requete.motif(), auteurId);
    }

    private static boolean reduitLeStock(TypeDecision decision) {
        return decision == TypeDecision.RETOUR_FOURNISSEUR || decision == TypeDecision.MISE_AU_REBUT;
    }
}
