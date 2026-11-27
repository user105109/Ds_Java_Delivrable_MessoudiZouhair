package server;

import dao.ReservationDAO;
import dao.SalleDAO;
import dao.StatistiquesDAO;
import dao.UtilisateurDAO;
import dto.Action;
import dto.Request;
import dto.ReservationDTO;
import dto.Response;
import dto.SalleDTO;
import dto.StatistiquesDTO;
import dto.UtilisateurDTO;
import util.JournalServeur;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.sql.SQLException;
import java.util.List;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private UtilisateurDTO utilisateurConnecte;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try (Socket connexion = socket;
             ObjectOutputStream sortie = new ObjectOutputStream(connexion.getOutputStream())) {
            sortie.flush();
            try (ObjectInputStream entree = new ObjectInputStream(connexion.getInputStream())) {
                traiterRequetes(entree, sortie);
            }
        } catch (EOFException erreur) {
            journaliser("CONNEXION", "Client déconnecté", utilisateurConnecte);
        } catch (IOException erreur) {
            journaliser("CONNEXION", "Erreur réseau : " + erreur.getMessage(), utilisateurConnecte);
        }
    }

    private void traiterRequetes(ObjectInputStream entree, ObjectOutputStream sortie)
            throws IOException {
        while (!socket.isClosed()) {
            try {
                Object objet = entree.readObject();
                if (!(objet instanceof Request)) {
                    envoyer(sortie, new Response(false, "La requête reçue est invalide.", null));
                    continue;
                }

                Request requete = (Request) objet;
                Response reponse;
                try {
                    reponse = executer(requete);
                } catch (SQLException | IllegalArgumentException erreur) {
                    reponse = new Response(false, "Erreur : " + erreur.getMessage(), null);
                }

                envoyer(sortie, reponse);
                journaliser(requete.getAction().name(), reponse.getMessage(), utilisateurConnecte);
            } catch (ClassNotFoundException erreur) {
                envoyer(sortie, new Response(false, "Le type de requête est inconnu.", null));
            } catch (EOFException erreur) {
                return;
            }
        }
    }

    private Response executer(Request requete) throws SQLException {
        Action action = requete.getAction();
        if (action == null) {
            return new Response(false, "L'opération demandée est invalide.", null);
        }
        if (action == Action.LOGIN) {
            return authentifier(requete.getPayload());
        }
        if (utilisateurConnecte == null) {
            return new Response(false, "Veuillez vous authentifier avant cette opération.", null);
        }

        switch (action) {
            case GET_SALLES:
                return succes("Liste des salles chargée.", new SalleDAO().listerToutes());
            case AJOUTER_SALLE:
                exigerAdministrateur();
                return succes("Salle ajoutée.", new SalleDAO().ajouter(exigerType(
                        requete.getPayload(), SalleDTO.class)));
            case MODIFIER_SALLE:
                exigerAdministrateur();
                return resultatModification(
                        new SalleDAO().modifier(exigerType(requete.getPayload(), SalleDTO.class)),
                        "Salle modifiée.", "Salle introuvable.");
            case SUPPRIMER_SALLE:
                exigerAdministrateur();
                return resultatModification(
                        new SalleDAO().supprimer(exigerIdentifiant(requete.getPayload())),
                        "Salle supprimée.", "Salle introuvable ou utilisée par une réservation.");
            case GET_RESERVATIONS:
                return succes("Liste des réservations chargée.",
                        reservationsVisibles());
            case RECHERCHER_RESERVATIONS:
                return rechercherReservations(requete.getPayload());
            case AJOUTER_RESERVATION:
                return ajouterReservation(requete.getPayload());
            case MODIFIER_RESERVATION:
                return modifierReservation(requete.getPayload());
            case ANNULER_RESERVATION:
                return traiterReservationExistante(requete.getPayload(), false);
            case SUPPRIMER_RESERVATION:
                return traiterReservationExistante(requete.getPayload(), true);
            case GET_STATISTIQUES:
                return succes("Statistiques chargées.",
                        new StatistiquesDAO().obtenirStatistiques());
            default:
                return new Response(false, "Cette opération n'est pas prise en charge.", null);
        }
    }

    private Response authentifier(Object payload) throws SQLException {
        UtilisateurDTO identifiants = exigerType(payload, UtilisateurDTO.class);
        if (identifiants.getEmail() == null || identifiants.getMotDePasse() == null) {
            return new Response(false, "Saisissez votre adresse e-mail et votre mot de passe.", null);
        }

        UtilisateurDTO utilisateur = new UtilisateurDAO().authentifier(
                identifiants.getEmail(), identifiants.getMotDePasse());
        if (utilisateur == null) {
            return new Response(false, "Adresse e-mail ou mot de passe incorrect.", null);
        }

        utilisateurConnecte = utilisateur;
        return succes("Authentification réussie.", utilisateur);
    }

    private Response ajouterReservation(Object payload) throws SQLException {
        ReservationDTO reservation = exigerType(payload, ReservationDTO.class);
        reservation.setIdUtilisateur(utilisateurConnecte.getId());
        boolean ajoutee = ReservationDAO.ajouter(reservation);
        if (!ajoutee) {
            return indisponible();
        }
        return succes("Réservation ajoutée.", reservation);
    }

    private Response modifierReservation(Object payload) throws SQLException {
        ReservationDTO reservation = exigerType(payload, ReservationDTO.class);
        if (!estAdministrateur() && !possedeReservation(reservation.getId())) {
            return new Response(false, "Vous ne pouvez modifier que vos réservations.", null);
        }
        if (!estAdministrateur()) {
            reservation.setIdUtilisateur(utilisateurConnecte.getId());
        }
        boolean modifiee = ReservationDAO.modifier(reservation);
        if (!modifiee) {
            return indisponible();
        }
        return succes("Réservation modifiée.", reservation);
    }

    private Response traiterReservationExistante(Object payload, boolean supprimer)
            throws SQLException {
        int id = exigerIdentifiant(payload);
        if (!estAdministrateur() && !possedeReservation(id)) {
            return new Response(false, "Vous ne pouvez agir que sur vos réservations.", null);
        }

        boolean modifiee = supprimer
                ? ReservationDAO.supprimer(id)
                : ReservationDAO.annuler(id);
        return resultatModification(
                modifiee,
                "Réservation " + (supprimer ? "supprimée." : "annulée."),
                "Réservation introuvable ou déjà annulée."
        );
    }

    private Response rechercherReservations(Object payload) throws SQLException {
        if (!(payload instanceof String)) {
            throw new IllegalArgumentException("Le texte de recherche est invalide.");
        }
        List<ReservationDTO> reservations = ReservationDAO.rechercher(
                (String) payload, utilisateurConnecte.getId(), estAdministrateur());
        return succes("Recherche terminée.", reservations);
    }

    private List<ReservationDTO> reservationsVisibles() throws SQLException {
        return estAdministrateur()
                ? ReservationDAO.listerToutes()
                : ReservationDAO.listerParUtilisateur(utilisateurConnecte.getId());
    }

    private boolean possedeReservation(int id) throws SQLException {
        List<ReservationDTO> reservations =
                ReservationDAO.listerParUtilisateur(utilisateurConnecte.getId());
        for (ReservationDTO reservation : reservations) {
            if (reservation.getId() == id) {
                return true;
            }
        }
        return false;
    }

    private void exigerAdministrateur() {
        if (!estAdministrateur()) {
            throw new IllegalArgumentException("Cette opération est réservée à l'administrateur.");
        }
    }

    private boolean estAdministrateur() {
        return "ADMIN".equals(utilisateurConnecte.getRole());
    }

    private static int exigerIdentifiant(Object payload) {
        if (!(payload instanceof Integer) || ((Integer) payload) <= 0) {
            throw new IllegalArgumentException("L'identifiant reçu est invalide.");
        }
        return (Integer) payload;
    }

    private static <T> T exigerType(Object payload, Class<T> type) {
        if (!type.isInstance(payload)) {
            throw new IllegalArgumentException("Les données reçues sont invalides.");
        }
        return type.cast(payload);
    }

    private static Response resultatModification(boolean resultat, String succes, String echec) {
        return new Response(resultat, resultat ? succes : echec, null);
    }

    private static Response succes(String message, Object payload) {
        return new Response(true, message, payload);
    }

    private static Response indisponible() {
        return new Response(false, "Salle indisponible sur ce créneau.", null);
    }

    private static void envoyer(ObjectOutputStream sortie, Response reponse) throws IOException {
        sortie.writeObject(reponse);
        sortie.flush();
        sortie.reset();
    }

    private static void journaliser(String operation, String resultat,
                                    UtilisateurDTO utilisateur) {
        String nom = utilisateur == null ? null : utilisateur.getEmail();
        try {
            JournalServeur.enregistrer(nom, operation, resultat);
        } catch (IOException erreur) {
            System.err.println("Impossible d'écrire dans logs.txt : " + erreur.getMessage());
        }
    }
}
