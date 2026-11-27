package dao;

import dto.UtilisateurDTO;
import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UtilisateurDAO {

    public UtilisateurDTO authentifier(String email, String motDePasse) throws SQLException {
        String sql = "SELECT id, nom, email, role FROM utilisateur "
                + "WHERE email = ? AND mot_de_passe = ?";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            requete.setString(1, email);
            requete.setString(2, motDePasse);

            try (ResultSet resultat = requete.executeQuery()) {
                if (!resultat.next()) {
                    return null;
                }

                return new UtilisateurDTO(
                        resultat.getInt("id"),
                        resultat.getString("nom"),
                        resultat.getString("email"),
                        null,
                        resultat.getString("role")
                );
            }
        }
    }
}
