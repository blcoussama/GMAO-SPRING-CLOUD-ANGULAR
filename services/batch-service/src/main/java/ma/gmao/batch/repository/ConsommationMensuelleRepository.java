package ma.gmao.batch.repository;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import ma.gmao.batch.entity.ConsommationMensuelle;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsommationMensuelleRepository extends JpaRepository<ConsommationMensuelle, Long> {

    Optional<ConsommationMensuelle> findByPieceIdAndMois(Long pieceId, YearMonth mois);

    List<ConsommationMensuelle> findByMoisBetween(YearMonth debut, YearMonth fin);
}
