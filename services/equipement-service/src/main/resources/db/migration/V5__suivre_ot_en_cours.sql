-- OT ouverts de chaque équipement, tenus à jour par les événements du Maintenance Service
CREATE TABLE ot_ouvert (
    ot_id         BIGINT PRIMARY KEY,
    equipement_id BIGINT  NOT NULL,
    -- La panne arrête l'équipement
    avec_arret    BOOLEAN NOT NULL,
    -- Terminé mais pas encore clôturé : l'équipement est de nouveau en service
    termine       BOOLEAN NOT NULL,
    CONSTRAINT fk_ot_ouvert_equipement FOREIGN KEY (equipement_id) REFERENCES equipement (id)
);

CREATE INDEX idx_ot_ouvert_equipement ON ot_ouvert (equipement_id);
