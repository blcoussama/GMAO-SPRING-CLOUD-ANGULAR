-- Vrai quand le responsable a été prévenu d'une attente de pièce trop longue : un seul rappel par attente
ALTER TABLE historique_statut ADD COLUMN rappel_envoye BOOLEAN DEFAULT FALSE NOT NULL;
