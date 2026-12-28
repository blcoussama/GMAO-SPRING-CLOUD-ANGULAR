package ma.gmao.analytics.repository;

import java.time.YearMonth;
import java.util.Optional;

import ma.gmao.analytics.entity.FaitAchat;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FaitAchatRepository extends JpaRepository<FaitAchat, Long> {

    Optional<FaitAchat> findByPieceIdAndMois(Long pieceId, YearMonth mois);
}
