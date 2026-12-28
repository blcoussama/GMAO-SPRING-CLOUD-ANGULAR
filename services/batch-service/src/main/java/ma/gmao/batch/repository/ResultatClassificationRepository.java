package ma.gmao.batch.repository;

import java.util.List;
import java.util.Optional;

import ma.gmao.batch.entity.ResultatClassification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResultatClassificationRepository extends JpaRepository<ResultatClassification, Long> {

    List<ResultatClassification> findByExecutionIdOrderByPieceId(Long executionId);

    Optional<ResultatClassification> findByExecutionIdAndPieceId(Long executionId, Long pieceId);
}
