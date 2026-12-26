package ma.gmao.stock.repository;

import ma.gmao.stock.entity.Piece;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PieceRepository extends JpaRepository<Piece, Long>, JpaSpecificationExecutor<Piece> {

    /** Le stock est chargé dans la même requête : ses quantités figurent dans chaque ligne de la liste. */
    @Override
    @EntityGraph(attributePaths = "stock")
    Page<Piece> findAll(Specification<Piece> filtre, Pageable page);

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, Long id);
}
