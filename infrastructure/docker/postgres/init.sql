-- Création des bases de la GMAO, exécutée une seule fois par PostgreSQL
-- au premier démarrage du conteneur (volume de données vide).
-- Une base par service : aucun service n'accède à la base d'un autre.
-- Les tables sont créées ensuite par chaque service.

-- Keycloak (authentification)
CREATE DATABASE keycloak_db;

-- Microservices métier
CREATE DATABASE equipement_db;
CREATE DATABASE maintenance_db;
CREATE DATABASE stock_db;
CREATE DATABASE achat_db;
CREATE DATABASE batch_db;
CREATE DATABASE analytics_db;
CREATE DATABASE notification_db;
