package ma.gmao.analytics.repository;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import ma.gmao.analytics.entity.FaitStock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FaitStockRepository extends JpaRepository<FaitStock, Long> {

    Optional<FaitStock> findByPieceIdAndMois(Long pieceId, YearMonth mois);

    List<FaitStock> findByMoisLessThanEqualOrderByMois(YearMonth fin);
}
