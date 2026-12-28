package ma.gmao.stock.service;

import java.util.ArrayList;
import java.util.List;

import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.StatutReservation;
import ma.gmao.stock.messaging.EvenementsStock;
import ma.gmao.stock.messaging.EvenementsStock.Cause;
import ma.gmao.stock.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Sert les OT qui attendent une pièce, dès que du stock redevient disponible. */
@Service
public class AttenteService {

    private final ReservationRepository reservations;
    private final EvenementsStock evenements;

    public AttenteService(ReservationRepository reservations, EvenementsStock evenements) {
        this.reservations = reservations;
        this.evenements = evenements;
    }

    /** L'OT de priorité 1 d'abord, puis 2, puis 3 ; à priorité égale, la demande la plus ancienne. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void servir(Piece piece) {
        List<Reservation> servies = new ArrayList<>();
        for (Reservation reservation : reservations.enAttente(piece.getId())) {
            int disponible = piece.getStock().getQuantiteDisponible();
            if (disponible == 0) {
                break;
            }
            reservation.reserver(Math.min(disponible, reservation.getQuantiteManquante()));
            servies.add(reservation);
        }
        servies.forEach(reservation -> publier(reservation, Cause.RECEPTION));
    }

    /** État de l'OT entier après un changement sur une de ses réservations. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void publier(Reservation reservation, Cause cause) {
        evenements.reservation(reservation.getOtId(), null, cause, estComplet(reservation.getOtId()),
                List.of(reservation));
    }

    /** Plus aucune pièce ne manque à l'OT, toutes demandes confondues. */
    boolean estComplet(Long otId) {
        return !reservations.existsByOtIdAndStatut(otId, StatutReservation.PARTIELLE);
    }
}
