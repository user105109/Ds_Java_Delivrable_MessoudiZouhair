package dao;

import dto.SalleDTO;
import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class SalleDAO {

    public SalleDTO ajouter(SalleDTO salle) throws SQLException {
        String sql = "INSERT INTO salle (nom, type, capacite, disponible) VALUES (?, ?, ?, ?)";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            remplirParametres(requete, salle);
            requete.executeUpdate();

            try (ResultSet cles = requete.getGeneratedKeys()) {
                if (!cles.next()) {
                    throw new SQLException("La base de données n'a pas renvoyé l'identifiant de la salle.");
                }
                salle.setId(cles.getInt(1));
            }
        }
        return salle;
    }

    public boolean modifier(SalleDTO salle) throws SQLException {
        String sql = "UPDATE salle SET nom = ?, type = ?, capacite = ?, disponible = ? WHERE id = ?";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            remplirParametres(requete, salle);
            requete.setInt(5, salle.getId());
            return requete.executeUpdate() == 1;
        }
    }

    public boolean supprimer(int id) throws SQLException {
        String sql = "DELETE FROM salle WHERE id = ?";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            requete.setInt(1, id);
            return requete.executeUpdate() == 1;
        }
    }

    public SalleDTO trouverParId(int id) throws SQLException {
        String sql = "SELECT id, nom, type, capacite, disponible FROM salle WHERE id = ?";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            requete.setInt(1, id);
            try (ResultSet resultat = requete.executeQuery()) {
                return resultat.next() ? lireSalle(resultat) : null;
            }
        }
    }

    public List<SalleDTO> listerToutes() throws SQLException {
        String sql = "SELECT id, nom, type, capacite, disponible FROM salle ORDER BY nom";
        List<SalleDTO> salles = new ArrayList<>();

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql);
             ResultSet resultat = requete.executeQuery()) {
            while (resultat.next()) {
                salles.add(lireSalle(resultat));
            }
        }
        return salles;
    }

    private void remplirParametres(PreparedStatement requete, SalleDTO salle) throws SQLException {
        requete.setString(1, salle.getNom());
        requete.setString(2, salle.getType());
        requete.setInt(3, salle.getCapacite());
        requete.setBoolean(4, salle.isDisponible());
    }

    private SalleDTO lireSalle(ResultSet resultat) throws SQLException {
        return new SalleDTO(
                resultat.getInt("id"),
                resultat.getString("nom"),
                resultat.getString("type"),
                resultat.getInt("capacite"),
                resultat.getBoolean("disponible")
        );
    }
}
