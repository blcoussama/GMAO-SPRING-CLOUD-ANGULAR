package ma.gmao.equipement.repository;

import ma.gmao.equipement.entity.Equipement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EquipementRepository extends JpaRepository<Equipement, Long>, JpaSpecificationExecutor<Equipement> {

    /** L'atelier est chargé dans la même requête : son nom et son site figurent dans chaque ligne de la liste. */
    @Override
    @EntityGraph(attributePaths = "atelier")
    Page<Equipement> findAll(Specification<Equipement> filtre, Pageable page);

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);
}
