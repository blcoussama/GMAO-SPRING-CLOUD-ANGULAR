package ma.gmao.stock.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ReservationRepository
        extends JpaRepository<Reservation, Long>, JpaSpecificationExecutor<Reservation> {

    /** La pièce est chargée dans la même requête : sa référence figure dans chaque ligne de la liste. */
    @Override
    @EntityGraph(attributePaths = {"piece", "piece.stock"})
    Page<Reservation> findAll(Specification<Reservation> filtre, Pageable page);

    List<Reservation> findByDemandeIdOrderById(UUID demandeId);

    boolean existsByOtIdAndStatut(Long otId, StatutReservation statut);

    List<Reservation> findByOtIdAndStatutInOrderByPieceId(Long otId, Collection<StatutReservation> statuts);

    /** Réservations incomplètes, dans l'ordre où elles doivent être servies. */
    @Query("""
            select r from Reservation r
            where r.piece.id = :pieceId and r.statut = ma.gmao.stock.entity.StatutReservation.PARTIELLE
            order by r.priorite, r.dateDemande, r.id
            """)
    List<Reservation> enAttente(Long pieceId);

    /** Réservations encore en stock, des moins prioritaires et plus récentes aux plus prioritaires. */
    @Query("""
            select r from Reservation r
            where r.piece.id = :pieceId and r.quantiteReservee > r.quantiteSortie
              and r.statut <> ma.gmao.stock.entity.StatutReservation.LIBEREE
            order by r.priorite desc, r.dateDemande desc, r.id desc
            """)
    List<Reservation> aReduire(Long pieceId);

    @Query("""
            select new ma.gmao.stock.repository.ManquePiece(r.piece.id, sum(r.quantiteDemandee - r.quantiteReservee))
            from Reservation r
            where r.piece.id in :pieceIds and r.statut = ma.gmao.stock.entity.StatutReservation.PARTIELLE
            group by r.piece.id
            """)
    List<ManquePiece> manques(Collection<Long> pieceIds);
}
