-- Événements Kafka déjà traités : un message reçu deux fois n'a qu'un effet
CREATE TABLE evenement_traite (
    event_id        UUID PRIMARY KEY,
    type            VARCHAR(60) NOT NULL,
    date_traitement TIMESTAMP WITH TIME ZONE NOT NULL
);
