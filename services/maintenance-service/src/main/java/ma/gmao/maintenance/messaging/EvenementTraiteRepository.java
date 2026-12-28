package ma.gmao.maintenance.messaging;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvenementTraiteRepository extends JpaRepository<EvenementTraite, UUID> {
}
