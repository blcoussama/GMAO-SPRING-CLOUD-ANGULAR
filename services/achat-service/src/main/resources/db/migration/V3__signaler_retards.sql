-- Vrai quand le magasinier a été prévenu du retard : un seul message par commande
ALTER TABLE commande ADD COLUMN retard_signale BOOLEAN DEFAULT FALSE NOT NULL;
