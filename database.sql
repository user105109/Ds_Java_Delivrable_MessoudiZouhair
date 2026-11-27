CREATE DATABASE IF NOT EXISTS gestion_reservation_salles
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE gestion_reservation_salles;

CREATE TABLE IF NOT EXISTS utilisateur (
    id INT PRIMARY KEY AUTO_INCREMENT,
    nom VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    mot_de_passe VARCHAR(255) NOT NULL,
    role ENUM('ADMIN', 'UTILISATEUR') NOT NULL DEFAULT 'UTILISATEUR'
);

CREATE TABLE IF NOT EXISTS salle (
    id INT PRIMARY KEY AUTO_INCREMENT,
    nom VARCHAR(100) NOT NULL,
    type VARCHAR(50) NOT NULL,
    capacite INT NOT NULL,
    disponible BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_salle_capacite CHECK (capacite > 0)
);

CREATE TABLE IF NOT EXISTS reservation (
    id INT PRIMARY KEY AUTO_INCREMENT,
    id_utilisateur INT NOT NULL,
    id_salle INT NOT NULL,
    `date` DATE NOT NULL,
    heure_debut TIME NOT NULL,
    heure_fin TIME NOT NULL,
    motif VARCHAR(255) NOT NULL,
    statut ENUM('EN_ATTENTE', 'CONFIRMEE', 'ANNULEE') NOT NULL DEFAULT 'EN_ATTENTE',
    CONSTRAINT fk_reservation_utilisateur
        FOREIGN KEY (id_utilisateur) REFERENCES utilisateur(id),
    CONSTRAINT fk_reservation_salle
        FOREIGN KEY (id_salle) REFERENCES salle(id),
    CONSTRAINT chk_reservation_heures CHECK (heure_fin > heure_debut),
    INDEX idx_reservation_salle_date (id_salle, `date`)
);

INSERT INTO utilisateur (nom, email, mot_de_passe, role) VALUES
    ('Administrateur', 'admin@exemple.fr', 'admin123', 'ADMIN'),
    ('Utilisateur Exemple', 'utilisateur@exemple.fr', 'user123', 'UTILISATEUR');

INSERT INTO salle (nom, type, capacite, disponible) VALUES
    ('Salle Atlas', 'Réunion', 12, TRUE),
    ('Salle Toubkal', 'Formation', 30, TRUE),
    ('Salle Rif', 'Informatique', 20, TRUE);
