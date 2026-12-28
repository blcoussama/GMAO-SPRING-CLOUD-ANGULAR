package ma.gmao.stock.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.gmao.stock.dto.ParametresCalculRequete;
import ma.gmao.stock.dto.ParametresCalculResultatDto;
import ma.gmao.stock.dto.PieceDto;
import ma.gmao.stock.dto.SeuilsRequete;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.repository.PieceRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Seuils min et max : saisis à la main, ou reçus du calcul mensuel. */
@Service
public class SeuilService {

    private final PieceRepository pieces;
    private final AlerteService alertes;
    private final PieceService catalogue;

    public SeuilService(PieceRepository pieces, AlerteService alertes, PieceService catalogue) {
        this.pieces = pieces;
        this.alertes = alertes;
        this.catalogue = catalogue;
    }

    /** Une pièce verrouillée garde ses seuils au calcul mensuel. */
    @Transactional
    public PieceDto modifier(Long pieceId, SeuilsRequete requete) {
        if (requete.stockMin() > requete.stockMax()) {
            throw MetierException.seuilsIncoherents();
        }
        Piece piece = pieces.findById(pieceId).orElseThrow(() -> MetierException.pieceIntrouvable(pieceId));
        piece.fixerSeuils(requete.stockMin(), requete.stockMax(), requete.verrouilles());
        alertes.verifier(piece);
        return catalogue.lire(pieceId);
    }

    /** Résultats du calcul mensuel, tout ou rien ; l'alerte est ensuite vérifiée pour toutes les pièces. */
    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50)
    @Transactional
    public ParametresCalculResultatDto enregistrerCalcul(ParametresCalculRequete requete) {
        List<Long> ids = requete.pieces().stream().map(ParametresCalculRequete.Ligne::pieceId).toList();
        Map<Long, Piece> connues = pieces.findAllById(ids).stream()
                .collect(Collectors.toMap(Piece::getId, Function.identity()));
        int verrouillees = 0;
        for (ParametresCalculRequete.Ligne ligne : requete.pieces()) {
            Piece piece = connues.get(ligne.pieceId());
            if (piece == null) {
                throw MetierException.pieceIntrouvable(ligne.pieceId());
            }
            piece.classer(ligne.classeAbc(), ligne.criticite(), ligne.etatDormance());
            boolean seuilsCalcules = ligne.stockMin() != null && ligne.stockMax() != null;
            if (seuilsCalcules && piece.isSeuilsVerrouilles()) {
                verrouillees++;
            } else if (seuilsCalcules) {
                if (ligne.stockMin() > ligne.stockMax()) {
                    throw MetierException.seuilsIncoherents();
                }
                piece.fixerSeuils(ligne.stockMin(), ligne.stockMax(), false);
            }
        }
        int emises = (int) pieces.findAll().stream().filter(alertes::verifier).count();
        return new ParametresCalculResultatDto(requete.pieces().size(), verrouillees, emises);
    }
}
