package ma.gmao.stock.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import ma.gmao.stock.dto.ReservationDemandeRequete;
import ma.gmao.stock.dto.ReservationDto;
import ma.gmao.stock.dto.ReservationResultatDto;
import ma.gmao.stock.dto.SortieRequete;
import ma.gmao.stock.dto.TransfertRequete;
import ma.gmao.stock.dto.TransfertResultatDto;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.mapper.StockMapper;
import ma.gmao.stock.repository.FiltresReservation;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Réservations des pièces pour les OT : demande, transfert et sortie. */
@Service
public class ReservationService {

    private final ReservationRepository reservations;
    private final PieceRepository pieces;
    private final MouvementService mouvements;

    public ReservationService(ReservationRepository reservations, PieceRepository pieces,
                              MouvementService mouvements) {
        this.reservations = reservations;
        this.pieces = pieces;
        this.mouvements = mouvements;
    }

    /** OT le plus prioritaire d'abord ; à priorité égale, la demande la plus ancienne. */
    @Transactional(readOnly = true)
    public Page<ReservationDto> lister(Long otId, Long pieceId, List<StatutReservation> statuts, boolean aPreparer,
                                       Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by("priorite", "dateDemande", "id"));
        return reservations.findAll(FiltresReservation.avec(otId, pieceId, statuts, aPreparer), pageTriee)
                .map(StockMapper::versDto);
    }

    /**
     * Réserve ce qui est disponible pour chaque pièce ; le reste est manquant. Une demande déjà traitée renvoie son
     * résultat sans rien réserver de plus. Stock modifié entre-temps, ou même demande reçue deux fois au même
     * moment : tout est relancé avec les données à jour.
     */
    @Retryable(includes = {OptimisticLockingFailureException.class, DataIntegrityViolationException.class},
            maxRetries = 3, delay = 50)
    @Transactional
    public ReservationResultatDto reserver(ReservationDemandeRequete demande) {
        List<Reservation> lignes = reservations.findByDemandeIdOrderById(demande.demandeId());
        if (lignes.isEmpty()) {
            lignes = creer(demande);
        }
        boolean complete = !reservations.existsByOtIdAndStatut(demande.otId(), StatutReservation.PARTIELLE);
        return StockMapper.versResultat(demande.demandeId(), demande.otId(), complete, lignes);
    }

    private List<Reservation> creer(ReservationDemandeRequete demande) {
        // Une pièce demandée deux fois donne une seule réservation ; l'ordre fixe évite un blocage mutuel
        Map<Long, Integer> quantites = demande.lignes().stream().collect(Collectors.toMap(
                ReservationDemandeRequete.Ligne::pieceId, ReservationDemandeRequete.Ligne::quantite,
                Integer::sum, TreeMap::new));
        // Toutes les pièces sont lues avant de réserver : une pièce inconnue refuse la demande entière
        List<Piece> demandees = quantites.keySet().stream().map(this::trouverPiece).toList();
        Instant maintenant = Instant.now();
        List<Reservation> nouvelles = demandees.stream()
                .map(piece -> new Reservation(piece, demande.otId(), demande.demandeId(), demande.priorite(),
                        quantites.get(piece.getId()), maintenant))
                .toList();
        return reservations.saveAllAndFlush(nouvelles);
    }

    /** Déplace une quantité réservée vers un OT plus prioritaire qui attend la même pièce. */
    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50)
    @Transactional
    public TransfertResultatDto transferer(Long sourceId, TransfertRequete requete) {
        Reservation source = trouver(sourceId);
        Reservation cible = trouver(requete.reservationCibleId());
        if (!source.estActive() || !cible.estActive()) {
            throw MetierException.reservationNonActive();
        }
        if (!source.getPiece().getId().equals(cible.getPiece().getId())) {
            throw MetierException.piecesDifferentes();
        }
        if (cible.getPriorite() >= source.getPriorite()) {
            throw MetierException.transfertNonPrioritaire();
        }
        int maximum = Math.min(source.getQuantiteASortir(), cible.getQuantiteManquante());
        if (requete.quantite() > maximum) {
            throw MetierException.quantiteTransfertInvalide(maximum, requete.quantite());
        }
        source.reduire(requete.quantite());
        cible.reserver(requete.quantite());
        return new TransfertResultatDto(StockMapper.versDto(source), StockMapper.versDto(cible));
    }

    /**
     * Pièces remises au technicien. Au-delà du réservé, un motif est obligatoire et l'excédent est limité au
     * disponible : une pièce réservée pour un autre OT n'est jamais prise.
     */
    @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 3, delay = 50)
    @Transactional
    public ReservationDto sortir(Long id, SortieRequete requete, String utilisateurId) {
        Reservation reservation = trouver(id);
        if (reservation.getStatut() == StatutReservation.LIBEREE) {
            throw MetierException.reservationNonActive();
        }
        String motif = requete.motif() == null || requete.motif().isBlank() ? null : requete.motif().strip();
        int excedent = requete.quantite() - reservation.getQuantiteASortir();
        if (excedent > 0) {
            if (motif == null) {
                throw MetierException.motifObligatoire();
            }
            int disponible = reservation.getPiece().getStock().getQuantiteDisponible();
            if (excedent > disponible) {
                throw MetierException.stockInsuffisant(disponible, excedent);
            }
        }
        reservation.sortir(requete.quantite());
        mouvements.sortirPourOt(reservation.getPiece(), requete.quantite(), reservation.getOtId(), motif,
                utilisateurId);
        return StockMapper.versDto(reservation);
    }

    private Reservation trouver(Long id) {
        return reservations.findById(id).orElseThrow(() -> MetierException.reservationIntrouvable(id));
    }

    private Piece trouverPiece(Long id) {
        return pieces.findById(id).orElseThrow(() -> MetierException.pieceIntrouvable(id));
    }
}
