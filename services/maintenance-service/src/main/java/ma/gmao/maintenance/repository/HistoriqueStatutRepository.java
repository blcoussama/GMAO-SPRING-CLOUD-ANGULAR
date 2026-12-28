package ma.gmao.maintenance.repository;

import java.time.Instant;
import java.util.List;

import ma.gmao.maintenance.entity.HistoriqueStatut;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HistoriqueStatutRepository extends JpaRepository<HistoriqueStatut, Long> {

    /** Attentes de pièce en cours, commencées avant la date et pas encore signalées. */
    @Query("""
            select h from HistoriqueStatut h join fetch h.ordreTravail
            where h.statut = ma.gmao.maintenance.entity.StatutOT.EN_ATTENTE_PIECE and h.dateFin is null
              and h.rappelEnvoye = false and h.dateDebut <= :limite
            order by h.dateDebut
            """)
    List<HistoriqueStatut> attentesASignaler(Instant limite);
}
