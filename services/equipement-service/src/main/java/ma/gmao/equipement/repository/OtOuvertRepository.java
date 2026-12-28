package ma.gmao.equipement.repository;

import ma.gmao.equipement.entity.OtOuvert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OtOuvertRepository extends JpaRepository<OtOuvert, Long> {

    boolean existsByEquipementId(Long equipementId);

    boolean existsByEquipementIdAndAvecArretTrueAndTermineFalse(Long equipementId);
}
