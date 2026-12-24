package ma.gmao.equipement.repository;

import java.util.List;

import ma.gmao.equipement.entity.HistoriqueEquipement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriqueEquipementRepository extends JpaRepository<HistoriqueEquipement, Long> {

    List<HistoriqueEquipement> findByEquipementIdOrderById(Long equipementId);
}
