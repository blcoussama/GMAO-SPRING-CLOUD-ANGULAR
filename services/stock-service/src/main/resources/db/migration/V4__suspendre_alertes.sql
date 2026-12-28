-- Vrai après le rejet d'une demande d'achat, jusqu'au prochain mouvement de la pièce
ALTER TABLE stock ADD COLUMN alertes_suspendues BOOLEAN DEFAULT FALSE NOT NULL;
