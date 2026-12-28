package ma.gmao.stock.service;

import java.util.function.Consumer;

import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.repository.PieceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Effets des achats sur le stock, dans la transaction qui traite l'événement. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class ApprovisionnementService {

    private static final Logger log = LoggerFactory.getLogger(ApprovisionnementService.class);

    private final PieceRepository pieces;
    private final MouvementService mouvements;
    private final AlerteService alertes;

    public ApprovisionnementService(PieceRepository pieces, MouvementService mouvements, AlerteService alertes) {
        this.pieces = pieces;
        this.mouvements = mouvements;
        this.alertes = alertes;
    }

    /** Demandes d'achat ouvertes et commandes pas encore reçues. */
    public void changerEnCommande(Long pieceId, int variation) {
        pour(pieceId, piece -> piece.getStock().changerEnCommande(variation));
    }

    /** Plus d'alerte pour cette pièce avant son prochain mouvement. */
    public void rejeterDemande(Long pieceId, int quantite) {
        pour(pieceId, piece -> {
            piece.getStock().changerEnCommande(-quantite);
            piece.getStock().suspendreAlertes();
        });
    }

    public void annulerCommande(Long pieceId, int quantiteNonRecue) {
        pour(pieceId, piece -> {
            piece.getStock().changerEnCommande(-quantiteNonRecue);
            alertes.verifier(piece);
        });
    }

    /** Entrée en stock ; les OT en attente sont servis aussitôt. */
    public void recevoir(Long pieceId, Long commandeId, int quantite, String utilisateurId) {
        pour(pieceId, piece -> {
            piece.getStock().changerEnCommande(-quantite);
            mouvements.entrer(piece, quantite, commandeId, utilisateurId);
        });
    }

    private void pour(Long pieceId, Consumer<Piece> effet) {
        pieces.findById(pieceId).ifPresentOrElse(effet,
                () -> log.warn("Achat ignoré : la pièce {} n'existe pas dans le catalogue", pieceId));
    }
}
