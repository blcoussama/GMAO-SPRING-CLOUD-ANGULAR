package ma.gmao.maintenance.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import ma.gmao.maintenance.entity.BesoinPiece;
import ma.gmao.maintenance.entity.EtatEnvoi;
import ma.gmao.maintenance.entity.StatutOT;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BesoinPieceRepository extends JpaRepository<BesoinPiece, Long> {

    @EntityGraph(attributePaths = "ordreTravail")
    List<BesoinPiece> findByEtatEnvoiAndDateDemandeBeforeAndOrdreTravailStatutNotInOrderById(
            EtatEnvoi etatEnvoi, Instant avant, Collection<StatutOT> statuts);
}
