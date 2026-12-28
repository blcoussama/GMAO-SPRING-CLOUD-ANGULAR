package ma.gmao.batch.repository;

import java.util.Collection;
import java.util.List;

import ma.gmao.batch.entity.Parametre;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParametreRepository extends JpaRepository<Parametre, String> {

    List<Parametre> findAllByOrderByOrdre();

    List<Parametre> findByCleInOrderByOrdre(Collection<String> cles);
}
