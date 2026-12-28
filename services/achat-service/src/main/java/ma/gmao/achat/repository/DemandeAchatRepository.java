package ma.gmao.achat.repository;

import java.util.Optional;

import ma.gmao.achat.entity.DemandeAchat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DemandeAchatRepository
        extends JpaRepository<DemandeAchat, Long>, JpaSpecificationExecutor<DemandeAchat> {

    /** Demande ouverte de la pièce : il y en a une au plus. */
    Optional<DemandeAchat> findByPieceOuverteId(Long pieceId);
}
