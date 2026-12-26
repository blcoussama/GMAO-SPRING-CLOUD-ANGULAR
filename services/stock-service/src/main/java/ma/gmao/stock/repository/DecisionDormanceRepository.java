package ma.gmao.stock.repository;

import java.util.List;

import ma.gmao.stock.entity.DecisionDormance;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DecisionDormanceRepository extends JpaRepository<DecisionDormance, Long> {

    List<DecisionDormance> findByPieceIdOrderById(Long pieceId);
}
