package ma.gmao.stock.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.MouvementRequete;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.TypeMouvement;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.mapper.StockMapper;
import ma.gmao.stock.messaging.EvenementsStock;
import ma.gmao.stock.messaging.EvenementsStock.Cause;
import ma.gmao.stock.repository.FiltresMouvement;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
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
    private final ReservationRepository reservations;
    private final AttenteService attente;
    private final AlerteService alertes;
    private final EvenementsStock evenements;

    public MouvementService(PieceRepository pieces, MouvementRepository mouvements,
                            ReservationRepository reservations, AttenteService attente, AlerteService alertes,
                            EvenementsStock evenements) {
        this.pieces = pieces;
        this.mouvements = mouvements;
        this.reservations = reservations;
        this.attente = attente;
        this.alertes = alertes;
        this.evenements = evenements;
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
        return appliquer(piece, type, -quantite, null, null, motif, utilisateurId);
    }

    /** Sortie pour un OT ; la réservation et ses limites sont contrôlées par ReservationService. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Mouvement sortirPourOt(Piece piece, int quantite, Long otId, String motif, String utilisateurId) {
        return appliquer(piece, TypeMouvement.SORTIE_OT, -quantite, otId, null, motif, utilisateurId);
    }

    /** Réception d'une commande. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Mouvement entrer(Piece piece, int quantite, Long commandeId, String utilisateurId) {
        return appliquer(piece, TypeMouvement.ENTREE, quantite, null, commandeId, null, utilisateurId);
    }

    /** Pièces sorties pour un OT et non utilisées : au plus les sorties, moins les retours déjà faits. */
    private Mouvement rendre(Piece piece, MouvementRequete requete, String utilisateurId) {
        long aRendre = mouvements.quantiteARendre(piece.getId(), requete.otId());
        if (requete.quantite() > aRendre) {
            throw MetierException.retourSuperieurAuxSorties(aRendre, requete.quantite());
        }
        return appliquer(piece, requete.type(), requete.quantite(), requete.otId(), null, requete.motif(),
                utilisateurId);
    }

    /** La quantité comptée devient le stock physique ; le mouvement garde l'écart. */
    private Mouvement corriger(Piece piece, MouvementRequete requete, String utilisateurId) {
        int ecart = requete.quantitePhysiqueComptee() - piece.getStock().getQuantitePhysique();
        if (ecart == 0) {
            throw MetierException.champInvalide("quantitePhysiqueComptee",
                    "La quantité comptée est égale au stock actuel : il n'y a rien à corriger.");
        }
        reduireReservations(piece, piece.getStock().getQuantiteReservee() - requete.quantitePhysiqueComptee());
        return appliquer(piece, requete.type(), ecart, null, null, requete.motif(), utilisateurId);
    }

    /** Moins de pièces comptées que de pièces réservées : les OT les moins prioritaires perdent leur réservation. */
    private void reduireReservations(Piece piece, int aReduire) {
        if (aReduire <= 0) {
            return;
        }
        int reste = aReduire;
        List<Reservation> reduites = new ArrayList<>();
        for (Reservation reservation : reservations.aReduire(piece.getId())) {
            int quantite = Math.min(reste, reservation.getQuantiteASortir());
            reservation.reduire(quantite);
            reduites.add(reservation);
            reste -= quantite;
            if (reste == 0) {
                break;
            }
        }
        reduites.forEach(reservation -> attente.publier(reservation, Cause.CORRECTION_INVENTAIRE));
    }

    /**
     * Met à jour le stock et enregistre le mouvement dans la même transaction. Les pièces qui arrivent servent
     * d'abord les OT en attente ; la condition d'alerte est vérifiée à la fin.
     */
    private Mouvement appliquer(Piece piece, TypeMouvement type, int variation, Long otId, Long commandeId,
                                String motif, String utilisateurId) {
        piece.getStock().appliquer(variation);
        Mouvement mouvement = mouvements.save(
                new Mouvement(piece, type, variation, otId, commandeId, motif, utilisateurId, Instant.now()));
        evenements.mouvement(mouvement);
        if (variation > 0) {
            attente.servir(piece);
        }
        alertes.verifier(piece);
        return mouvement;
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
