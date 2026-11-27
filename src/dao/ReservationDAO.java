package dao;

import dto.ReservationDTO;
import util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ReservationDAO {

    private static final String COLONNES_RESERVATION =
            "SELECT id, id_utilisateur, id_salle, `date`, heure_debut, heure_fin, motif, statut "
                    + "FROM reservation ";

    public static synchronized boolean ajouter(ReservationDTO reservation) throws SQLException {
        verifierReservation(reservation);
        String sql = "INSERT INTO reservation "
                + "(id_utilisateur, id_salle, `date`, heure_debut, heure_fin, motif, statut) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection connexion = DBConnection.getConnection()) {
            connexion.setAutoCommit(false);
            try {
                if (!verifierCreneauDisponible(connexion, reservation, 0)) {
                    connexion.rollback();
                    return false;
                }

                try (PreparedStatement requete = connexion.prepareStatement(
                        sql, PreparedStatement.RETURN_GENERATED_KEYS)) {
                    remplirParametres(requete, reservation);
                    requete.executeUpdate();
                    try (ResultSet cles = requete.getGeneratedKeys()) {
                        if (!cles.next()) {
                            throw new SQLException(
                                    "La base de données n'a pas renvoyé l'identifiant de la réservation.");
                        }
                        reservation.setId(cles.getInt(1));
                    }
                }
                connexion.commit();
                return true;
            } catch (SQLException | RuntimeException erreur) {
                annulerTransaction(connexion, erreur);
                throw erreur;
            }
        }
    }

    public static synchronized boolean modifier(ReservationDTO reservation) throws SQLException {
        verifierReservation(reservation);
        if (reservation.getId() <= 0) {
            throw new IllegalArgumentException("L'identifiant de la réservation est invalide.");
        }

        String sql = "UPDATE reservation SET id_utilisateur = ?, id_salle = ?, `date` = ?, "
                + "heure_debut = ?, heure_fin = ?, motif = ?, statut = ? WHERE id = ?";

        try (Connection connexion = DBConnection.getConnection()) {
            connexion.setAutoCommit(false);
            try {
                if (!verifierCreneauDisponible(connexion, reservation, reservation.getId())) {
                    connexion.rollback();
                    return false;
                }

                try (PreparedStatement requete = connexion.prepareStatement(sql)) {
                    remplirParametres(requete, reservation);
                    requete.setInt(8, reservation.getId());
                    boolean modifiee = requete.executeUpdate() == 1;
                    connexion.commit();
                    return modifiee;
                }
            } catch (SQLException | RuntimeException erreur) {
                annulerTransaction(connexion, erreur);
                throw erreur;
            }
        }
    }

    public static synchronized boolean annuler(int id) throws SQLException {
        String sql = "UPDATE reservation SET statut = 'ANNULEE' WHERE id = ? "
                + "AND statut <> 'ANNULEE'";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            requete.setInt(1, id);
            return requete.executeUpdate() == 1;
        }
    }

    public static synchronized boolean supprimer(int id) throws SQLException {
        String sql = "DELETE FROM reservation WHERE id = ?";

        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            requete.setInt(1, id);
            return requete.executeUpdate() == 1;
        }
    }

    public static synchronized List<ReservationDTO> listerToutes() throws SQLException {
        return executerListe(COLONNES_RESERVATION + "ORDER BY `date`, heure_debut", null);
    }

    public static synchronized List<ReservationDTO> listerParUtilisateur(int idUtilisateur)
            throws SQLException {
        return executerListe(
                COLONNES_RESERVATION + "WHERE id_utilisateur = ? ORDER BY `date`, heure_debut",
                idUtilisateur
        );
    }

    public static synchronized List<ReservationDTO> rechercher(String terme, int idUtilisateur,
                                                                boolean administrateur)
            throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.id_utilisateur, r.id_salle, r.`date`, r.heure_debut, "
                        + "r.heure_fin, r.motif, r.statut "
                        + "FROM reservation r JOIN salle s ON r.id_salle = s.id "
                        + "WHERE (r.motif LIKE ? OR s.nom LIKE ? OR r.statut LIKE ?)");
        if (!administrateur) {
            sql.append(" AND r.id_utilisateur = ?");
        }
        sql.append(" ORDER BY r.`date`, r.heure_debut");

        String recherche = "%" + terme + "%";
        List<ReservationDTO> reservations = new ArrayList<>();
        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql.toString())) {
            requete.setString(1, recherche);
            requete.setString(2, recherche);
            requete.setString(3, recherche);
            if (!administrateur) {
                requete.setInt(4, idUtilisateur);
            }
            try (ResultSet resultat = requete.executeQuery()) {
                while (resultat.next()) {
                    reservations.add(lireReservation(resultat));
                }
            }
        }
        return reservations;
    }

    private static List<ReservationDTO> executerListe(String sql, Integer idUtilisateur)
            throws SQLException {
        List<ReservationDTO> reservations = new ArrayList<>();
        try (Connection connexion = DBConnection.getConnection();
             PreparedStatement requete = connexion.prepareStatement(sql)) {
            if (idUtilisateur != null) {
                requete.setInt(1, idUtilisateur);
            }
            try (ResultSet resultat = requete.executeQuery()) {
                while (resultat.next()) {
                    reservations.add(lireReservation(resultat));
                }
            }
        }
        return reservations;
    }

    private static boolean verifierCreneauDisponible(Connection connexion,
                                                       ReservationDTO reservation,
                                                       int idReservationIgnoree)
            throws SQLException {
        String sqlSalle = "SELECT disponible FROM salle WHERE id = ? FOR UPDATE";
        try (PreparedStatement requeteSalle = connexion.prepareStatement(sqlSalle)) {
            requeteSalle.setInt(1, reservation.getIdSalle());
            try (ResultSet resultatSalle = requeteSalle.executeQuery()) {
                if (!resultatSalle.next() || !resultatSalle.getBoolean("disponible")) {
                    return false;
                }
            }
        }

        String sqlConflit = "SELECT id FROM reservation WHERE id_salle = ? AND `date` = ? "
                + "AND statut <> 'ANNULEE' AND heure_debut < ? AND heure_fin > ? "
                + "AND id <> ?";
        try (PreparedStatement requeteConflit = connexion.prepareStatement(sqlConflit)) {
            requeteConflit.setInt(1, reservation.getIdSalle());
            requeteConflit.setDate(2, reservation.getDate());
            requeteConflit.setTime(3, reservation.getHeureFin());
            requeteConflit.setTime(4, reservation.getHeureDebut());
            requeteConflit.setInt(5, idReservationIgnoree);
            try (ResultSet resultat = requeteConflit.executeQuery()) {
                return !resultat.next();
            }
        }
    }

    private static void verifierReservation(ReservationDTO reservation) {
        if (reservation == null) {
            throw new IllegalArgumentException("La réservation est obligatoire.");
        }
        if (reservation.getIdUtilisateur() <= 0 || reservation.getIdSalle() <= 0
                || reservation.getDate() == null || reservation.getHeureDebut() == null
                || reservation.getHeureFin() == null || reservation.getMotif() == null
                || reservation.getMotif().trim().isEmpty()) {
            throw new IllegalArgumentException("Les informations de la réservation sont incomplètes.");
        }
        if (!reservation.getHeureFin().after(reservation.getHeureDebut())) {
            throw new IllegalArgumentException("L'heure de fin doit être après l'heure de début.");
        }
        if (reservation.getStatut() == null || reservation.getStatut().trim().isEmpty()) {
            reservation.setStatut("EN_ATTENTE");
        }
    }

    private static void remplirParametres(PreparedStatement requete, ReservationDTO reservation)
            throws SQLException {
        requete.setInt(1, reservation.getIdUtilisateur());
        requete.setInt(2, reservation.getIdSalle());
        requete.setDate(3, reservation.getDate());
        requete.setTime(4, reservation.getHeureDebut());
        requete.setTime(5, reservation.getHeureFin());
        requete.setString(6, reservation.getMotif());
        requete.setString(7, reservation.getStatut());
    }

    private static ReservationDTO lireReservation(ResultSet resultat) throws SQLException {
        return new ReservationDTO(
                resultat.getInt("id"),
                resultat.getInt("id_utilisateur"),
                resultat.getInt("id_salle"),
                resultat.getDate("date"),
                resultat.getTime("heure_debut"),
                resultat.getTime("heure_fin"),
                resultat.getString("motif"),
                resultat.getString("statut")
        );
    }

    private static void annulerTransaction(Connection connexion, Exception erreur) {
        try {
            connexion.rollback();
        } catch (SQLException erreurRollback) {
            erreur.addSuppressed(erreurRollback);
        }
    }
}
