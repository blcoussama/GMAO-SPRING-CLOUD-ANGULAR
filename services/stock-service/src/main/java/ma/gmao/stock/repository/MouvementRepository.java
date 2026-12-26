package ma.gmao.stock.repository;

import java.util.Collection;
import java.util.List;

import ma.gmao.stock.entity.Mouvement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface MouvementRepository extends JpaRepository<Mouvement, Long>, JpaSpecificationExecutor<Mouvement> {

    /** Sorties de la pièce pour l'OT, moins les retours déjà faits. */
    @Query("""
            select coalesce(sum(-m.variation), 0) from Mouvement m
            where m.piece.id = :pieceId and m.otId = :otId
              and m.type in (ma.gmao.stock.entity.TypeMouvement.SORTIE_OT, ma.gmao.stock.entity.TypeMouvement.RETOUR)
            """)
    long quantiteARendre(Long pieceId, Long otId);

    /** Première hausse du stock (quel que soit le type) et dernière sortie pour un OT de chaque pièce. */
    @Query("""
            select new ma.gmao.stock.repository.DatesPiece(
                m.piece.id,
                min(case when m.variation > 0 then m.date end),
                max(case when m.type = ma.gmao.stock.entity.TypeMouvement.SORTIE_OT then m.date end))
            from Mouvement m
            where m.piece.id in :pieceIds
            group by m.piece.id
            """)
    List<DatesPiece> datesDesPieces(Collection<Long> pieceIds);
}
