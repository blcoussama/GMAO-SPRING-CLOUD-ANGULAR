package ma.gmao.equipement.repository;

import java.util.List;
import java.util.Optional;

import ma.gmao.equipement.entity.LigneNomenclature;
import ma.gmao.equipement.entity.StatutEquipement;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LigneNomenclatureRepository extends JpaRepository<LigneNomenclature, Long> {

    List<LigneNomenclature> findByEquipementIdOrderById(Long equipementId);

    /** Ligne cherchée dans la nomenclature de cet équipement seulement. */
    Optional<LigneNomenclature> findByIdAndEquipementId(Long id, Long equipementId);

    /** Lignes de tous les équipements qui n'ont pas ce statut ; l'équipement est chargé dans la même requête. */
    @EntityGraph(attributePaths = "equipement")
    List<LigneNomenclature> findByEquipementStatutNotOrderByPieceIdAscEquipementIdAsc(StatutEquipement statut);

    /** Renvoie le nombre de lignes supprimées : 0 si une autre demande vient de retirer la ligne. */
    @Modifying
    @Query("delete from LigneNomenclature ligne where ligne.id = :id")
    int supprimer(Long id);

    boolean existsByEquipementIdAndPieceId(Long equipementId, Long pieceId);
}
