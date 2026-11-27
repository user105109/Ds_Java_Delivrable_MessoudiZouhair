package dao;

import dto.StatistiquesDTO;
import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class StatistiquesDAO {

    public StatistiquesDTO obtenirStatistiques() throws SQLException {
        String sqlSalles = "SELECT COUNT(*) AS total, "
                + "COALESCE(SUM(CASE WHEN disponible = TRUE THEN 1 ELSE 0 END), 0) AS disponibles "
                + "FROM salle";
        String sqlReservations = "SELECT COUNT(*) AS total FROM reservation";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requeteSalles = connexion.prepareStatement(sqlSalles);
             ResultSet resultatSalles = requeteSalles.executeQuery()) {
            if (!resultatSalles.next()) {
                throw new SQLException("Impossible de lire les statistiques des salles.");
            }

            int nombreSalles = resultatSalles.getInt("total");
            int nombreSallesDisponibles = resultatSalles.getInt("disponibles");
            try (PreparedStatement requeteReservations =
                         connexion.prepareStatement(sqlReservations);
                 ResultSet resultatReservations = requeteReservations.executeQuery()) {
                if (!resultatReservations.next()) {
                    throw new SQLException("Impossible de lire le nombre de réservations.");
                }
                return new StatistiquesDTO(
                        nombreSalles,
                        nombreSallesDisponibles,
                        resultatReservations.getInt("total")
                );
            }
        }
    }
}
