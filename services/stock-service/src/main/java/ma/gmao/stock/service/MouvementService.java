package ma.gmao.stock.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.MouvementRequete;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.mapper.StockMapper;
import ma.gmao.stock.repository.FiltresMouvement;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Mouvements du stock physique : chacun met à jour le stock et garde qui l'a fait, quand et pourquoi. */
@Service
public class MouvementService {

    /** Les jours d'une période sont ceux du Maroc ; les dates sont enregistrées en UTC. */
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");

    private final PieceRepository pieces;
    private final MouvementRepository mouvements;

    public MouvementService(PieceRepository pieces, MouvementRepository mouvements) {
        this.pieces = pieces;
        this.mouvements = mouvements;
    }

    /** Du plus récent au plus ancien ; debut et fin sont des jours entiers, inclus tous les deux. */
    @Transactional(readOnly = true)
    public Page<MouvementDto> lister(Long pieceId, Long otId, List<TypeMouvement> types, LocalDate debut,
                                     LocalDate fin, Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by(Sort.Direction.DESC, "date", "id"));
        Instant aPartirDe = debut == null ? null : debut.atStartOfDay(FUSEAU).toInstant();
        Instant avant = fin == null ? null : fin.plusDays(1).atStartOfDay(FUSEAU).toInstant();
        return mouvements.findAll(FiltresMouvement.avec(pieceId, otId, types, aPartirDe, avant), pageTriee)
                .map(StockMapper::versDto);
    }

    /** Stock modifié entre-temps par un autre utilisateur : tout est relancé avec le stock à jour. */
    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50)
    @Transactional
    public MouvementDto enregistrer(MouvementRequete requete, String utilisateurId) {
        controlerChamps(requete);
        Piece piece = pieces.findById(requete.pieceId())
                .orElseThrow(() -> MetierException.pieceIntrouvable(requete.pieceId()));
        Mouvement mouvement = switch (requete.type()) {
            case RETOUR -> rendre(piece, requete, utilisateurId);
            case CORRECTION_INVENTAIRE -> corriger(piece, requete, utilisateurId);
            case RETOUR_FOURNISSEUR, MISE_AU_REBUT ->
                    retirer(piece, requete.type(), requete.quantite(), requete.motif(), utilisateurId);
            case ENTREE, SORTIE_OT -> throw MetierException.typeMouvementInterdit();
        };
        return StockMapper.versDto(mouvement);
    }

    /**
     * Retour fournisseur ou mise au rebut, dans la limite du disponible : une pièce réservée pour un OT n'est
     * jamais retirée. Aussi utilisé par une décision sur une pièce dormante, dans sa transaction.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Mouvement retirer(Piece piece, TypeMouvement type, int quantite, String motif, String utilisateurId) {
        int disponible = piece.getStock().getQuantiteDisponible();
        if (quantite > disponible) {
            throw MetierException.stockInsuffisant(disponible, quantite);
        }
        return appliquer(piece, type, -quantite, null, motif, utilisateurId);
    }

    /** Pièces sorties pour un OT et non utilisées : au plus les sorties, moins les retours déjà faits. */
    private Mouvement rendre(Piece piece, MouvementRequete requete, String utilisateurId) {
        long aRendre = mouvements.quantiteARendre(piece.getId(), requete.otId());
        if (requete.quantite() > aRendre) {
            throw MetierException.retourSuperieurAuxSorties(aRendre, requete.quantite());
        }
        return appliquer(piece, requete.type(), requete.quantite(), requete.otId(), requete.motif(), utilisateurId);
    }

    /** La quantité comptée devient le stock physique ; le mouvement garde l'écart. */
    private Mouvement corriger(Piece piece, MouvementRequete requete, String utilisateurId) {
        int ecart = requete.quantitePhysiqueComptee() - piece.getStock().getQuantitePhysique();
        if (ecart == 0) {
            throw MetierException.champInvalide("quantitePhysiqueComptee",
                    "La quantité comptée est égale au stock actuel : il n'y a rien à corriger.");
        }
        return appliquer(piece, requete.type(), ecart, null, requete.motif(), utilisateurId);
    }

    /** Met à jour le stock et enregistre le mouvement dans la même transaction. */
    private Mouvement appliquer(Piece piece, TypeMouvement type, int variation, Long otId, String motif,
                                String utilisateurId) {
        piece.getStock().appliquer(variation);
        return mouvements.save(new Mouvement(piece, type, variation, otId, motif, utilisateurId, Instant.now()));
    }

    /** Champs exigés par le type de mouvement. */
    private static void controlerChamps(MouvementRequete requete) {
        switch (requete.type()) {
            case ENTREE, SORTIE_OT -> throw MetierException.typeMouvementInterdit();
            case CORRECTION_INVENTAIRE -> exiger(requete.quantitePhysiqueComptee(), "quantitePhysiqueComptee",
                    "La quantité comptée est obligatoire pour une correction d'inventaire.");
            case RETOUR -> {
                exiger(requete.otId(), "otId", "L'ordre de travail est obligatoire pour un retour.");
                exiger(requete.quantite(), "quantite", "La quantité est obligatoire.");
            }
            case RETOUR_FOURNISSEUR, MISE_AU_REBUT ->
                    exiger(requete.quantite(), "quantite", "La quantité est obligatoire.");
        }
    }

    private static void exiger(Object valeur, String champ, String message) {
        if (valeur == null) {
            throw MetierException.champInvalide(champ, message);
        }
    }
}
