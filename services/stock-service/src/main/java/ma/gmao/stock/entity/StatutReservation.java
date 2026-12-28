package ma.gmao.stock.entity;

/** PARTIELLE : il manque une quantité ; SORTIE : tout le réservé est sorti ; LIBEREE : OT clôturé ou annulé. */
public enum StatutReservation {
    PARTIELLE, COMPLETE, SORTIE, LIBEREE
}
