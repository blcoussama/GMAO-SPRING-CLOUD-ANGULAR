package ma.gmao.maintenance.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.StatutOT;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrdreTravailRepository
        extends JpaRepository<OrdreTravail, Long>, JpaSpecificationExecutor<OrdreTravail> {

    /** OT le plus récent de l'équipement qui n'a aucun des statuts donnés. */
    Optional<OrdreTravail> findFirstByEquipementIdAndStatutNotInOrderByIdDesc(Long equipementId,
                                                                             Collection<StatutOT> statuts);

    @EntityGraph(attributePaths = "panne")
    List<OrdreTravail> findByEquipementIdAndPanneIsNotNullOrderByPanneDateDeclarationDescIdDesc(Long equipementId);
}
