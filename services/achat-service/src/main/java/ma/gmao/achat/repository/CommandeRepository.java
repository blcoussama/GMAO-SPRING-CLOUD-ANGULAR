package ma.gmao.achat.repository;

import ma.gmao.achat.entity.Commande;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface CommandeRepository extends JpaRepository<Commande, Long>, JpaSpecificationExecutor<Commande> {

    /** Quantité commandée et pas encore reçue d'une pièce, commandes annulées exclues. */
    @Query("""
            select coalesce(sum(l.quantite - l.quantiteRecue), 0) from LigneCommande l
            where l.pieceId = :pieceId and l.commande.statut <> ma.gmao.achat.entity.StatutCommande.ANNULEE
            """)
    long quantiteAttendue(Long pieceId);
}
