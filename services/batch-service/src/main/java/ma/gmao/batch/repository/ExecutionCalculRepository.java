package ma.gmao.batch.repository;

import java.util.List;

import ma.gmao.batch.entity.ExecutionCalcul;
import ma.gmao.batch.entity.StatutExecution;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionCalculRepository extends JpaRepository<ExecutionCalcul, Long> {

    boolean existsByStatut(StatutExecution statut);

    List<ExecutionCalcul> findByStatut(StatutExecution statut);
}
