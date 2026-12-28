package ma.gmao.analytics.repository;

import java.time.Instant;
import java.util.List;

import ma.gmao.analytics.entity.FaitTempsArret;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FaitTempsArretRepository extends JpaRepository<FaitTempsArret, Long> {

    /** Seules les pannes avec arrêt d'OT correctifs non annulés entrent dans les indicateurs. */
    @Query("""
            select f from FaitTempsArret f
            where f.avecArret = true and f.correctif = true and f.annule = false
              and f.debut >= :debut and f.debut < :fin
            order by f.debut
            """)
    List<FaitTempsArret> mesurables(Instant debut, Instant fin);
}
