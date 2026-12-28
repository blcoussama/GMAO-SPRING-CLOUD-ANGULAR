package ma.gmao.batch.repository;

import java.util.List;

import ma.gmao.batch.entity.DonneesPiece;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface DonneesPieceRepository extends JpaRepository<DonneesPiece, Long> {

    List<DonneesPiece> findByExecutionIdOrderByPieceId(Long executionId);

    @Modifying
    @Query("delete from DonneesPiece d where d.executionId = :executionId")
    void supprimer(Long executionId);
}
