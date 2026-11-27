package client;

import dto.Request;
import dto.Response;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class ReservationClient implements AutoCloseable {
    private final String hote;
    private final int port;

    private Socket socket;
    private ObjectOutputStream sortie;
    private ObjectInputStream entree;

    public ReservationClient() {
        this("localhost", 5001);
    }

    public ReservationClient(String hote, int port) {
        if (hote == null || hote.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom d'hôte est obligatoire.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Le numéro de port est invalide.");
        }
        this.hote = hote;
        this.port = port;
    }

    public synchronized Response envoyer(Request requete)
            throws IOException, ClassNotFoundException {
        if (requete == null) {
            throw new IllegalArgumentException("La requête est obligatoire.");
        }
        connecterSiNecessaire();

        try {
            sortie.writeObject(requete);
            sortie.flush();
            sortie.reset();
            Object objet = entree.readObject();
            if (!(objet instanceof Response)) {
                throw new IOException("Le serveur a envoyé une réponse invalide.");
            }
            return (Response) objet;
        } catch (IOException | ClassNotFoundException erreur) {
            fermer();
            throw erreur;
        }
    }

    public synchronized void connecter() throws IOException {
        connecterSiNecessaire();
    }

    private void connecterSiNecessaire() throws IOException {
        if (socket != null && socket.isConnected() && !socket.isClosed()) {
            return;
        }

        socket = new Socket(hote, port);
        sortie = new ObjectOutputStream(socket.getOutputStream());
        sortie.flush();
        entree = new ObjectInputStream(socket.getInputStream());
    }

    @Override
    public synchronized void close() throws IOException {
        try {
            if (socket != null) {
                socket.close();
            }
        } finally {
            entree = null;
            sortie = null;
            socket = null;
        }
    }

    private synchronized void fermer() throws IOException {
        close();
    }
}
