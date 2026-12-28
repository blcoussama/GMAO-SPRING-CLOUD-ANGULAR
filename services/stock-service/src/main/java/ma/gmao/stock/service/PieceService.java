package ma.gmao.stock.service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.gmao.stock.dto.PieceCreationRequete;
import ma.gmao.stock.dto.PieceDto;
import ma.gmao.stock.dto.PieceModificationRequete;
import ma.gmao.stock.entity.ClasseAbc;
import ma.gmao.stock.entity.EtatDormance;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.exception.MetierException;
import ma.gmao.stock.mapper.StockMapper;
import ma.gmao.stock.repository.DatesPiece;
import ma.gmao.stock.repository.FiltresPiece;
import ma.gmao.stock.repository.ManquePiece;
import ma.gmao.stock.repository.MouvementRepository;
import ma.gmao.stock.repository.PieceRepository;
import ma.gmao.stock.repository.ReservationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalogue des pièces et consultation de leur stock. */
@Service
public class PieceService {

    private final PieceRepository pieces;
    private final MouvementRepository mouvements;
    private final ReservationRepository reservations;

    public PieceService(PieceRepository pieces, MouvementRepository mouvements,
                        ReservationRepository reservations) {
        this.pieces = pieces;
        this.mouvements = mouvements;
        this.reservations = reservations;
    }

    /** Page de pièces triée par référence : l'ordre reste le même d'une page à l'autre. */
    @Transactional(readOnly = true)
    public Page<PieceDto> lister(String recherche, ClasseAbc classeAbc, Integer criticite, boolean sousSeuilMin,
                                 EtatDormance etatDormance, List<Long> ids, Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(), Sort.by("reference"));
        Page<Piece> trouvees = pieces.findAll(
                FiltresPiece.avec(recherche, classeAbc, criticite, sousSeuilMin, etatDormance, ids), pageTriee);
        List<Long> pieceIds = trouvees.map(Piece::getId).getContent();
        Map<Long, DatesPiece> dates = dates(pieceIds);
        Map<Long, Integer> manques = manques(pieceIds);
        return trouvees.map(piece -> StockMapper.versDto(piece, dates.get(piece.getId()),
                manques.getOrDefault(piece.getId(), 0)));
    }

    @Transactional(readOnly = true)
    public PieceDto lire(Long id) {
        return versDto(trouver(id));
    }

    @Transactional
    public PieceDto creer(PieceCreationRequete requete) {
        if (requete.stockMin() > requete.stockMax()) {
            throw MetierException.champInvalide("stockMax", "Le seuil max doit être supérieur ou égal au seuil min.");
        }
        if (pieces.existsByReference(requete.reference())) {
            throw MetierException.referenceDejaUtilisee(requete.reference());
        }
        Piece piece = new Piece(requete.reference(), requete.designation(), requete.unite(), requete.prixUnitaire(),
                requete.fournisseurId(), requete.delaiAppro(), requete.stockMin(), requete.stockMax(),
                requete.emplacement());
        return StockMapper.versDto(enregistrer(piece), null, 0);
    }

    /** Les seuils et les quantités ne changent pas ; un nouveau délai compte au calcul mensuel suivant. */
    @Transactional
    public PieceDto modifier(Long id, PieceModificationRequete requete) {
        Piece piece = trouver(id);
        if (pieces.existsByReferenceAndIdNot(requete.reference(), id)) {
            throw MetierException.referenceDejaUtilisee(requete.reference());
        }
        piece.modifier(requete.reference(), requete.designation(), requete.unite(), requete.prixUnitaire(),
                requete.fournisseurId(), requete.delaiAppro());
        return versDto(enregistrer(piece));
    }

    private Piece trouver(Long id) {
        return pieces.findById(id).orElseThrow(() -> MetierException.pieceIntrouvable(id));
    }

    private Piece enregistrer(Piece piece) {
        try {
            return pieces.saveAndFlush(piece);
        } catch (DataIntegrityViolationException e) {
            // Deux demandes simultanées avec la même référence : la contrainte d'unicité refuse la seconde
            if (String.valueOf(e.getMessage()).toLowerCase().contains("uk_piece_reference")) {
                throw MetierException.referenceDejaUtilisee(piece.getReference());
            }
            throw e;
        }
    }

    private PieceDto versDto(Piece piece) {
        List<Long> pieceIds = Collections.singletonList(piece.getId());
        return StockMapper.versDto(piece, dates(pieceIds).get(piece.getId()),
                manques(pieceIds).getOrDefault(piece.getId(), 0));
    }

    /** Dates de toutes les pièces d'une page en une seule requête. */
    private Map<Long, DatesPiece> dates(List<Long> pieceIds) {
        if (pieceIds.isEmpty()) {
            return Map.of();
        }
        return mouvements.datesDesPieces(pieceIds).stream()
                .collect(Collectors.toMap(DatesPiece::pieceId, Function.identity()));
    }

    /** Quantités manquantes des OT, pour les seules pièces concernées. */
    private Map<Long, Integer> manques(List<Long> pieceIds) {
        if (pieceIds.isEmpty()) {
            return Map.of();
        }
        return reservations.manques(pieceIds).stream()
                .collect(Collectors.toMap(ManquePiece::pieceId, manque -> Math.toIntExact(manque.quantite())));
    }
}
