-- Une base par microservice (Database-per-Service), sur le même serveur MySQL
CREATE DATABASE IF NOT EXISTS odontogramme_actes;
CREATE DATABASE IF NOT EXISTS suivi_postoperatoire;
GRANT ALL PRIVILEGES ON odontogramme_actes.* TO 'dentalcare'@'%';
GRANT ALL PRIVILEGES ON suivi_postoperatoire.* TO 'dentalcare'@'%';
FLUSH PRIVILEGES;
