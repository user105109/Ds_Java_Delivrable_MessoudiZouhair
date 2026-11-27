package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class ReservationServer implements Runnable {
    public static final int PORT_PAR_DEFAUT = 5001;

    private final int port;
    private volatile boolean enCours;
    private volatile ServerSocket serveur;

    public ReservationServer() {
        this(PORT_PAR_DEFAUT);
    }

    public ReservationServer(int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Le numéro de port est invalide.");
        }
        this.port = port;
    }

    @Override
    public void run() {
        enCours = true;
        try (ServerSocket socketServeur = new ServerSocket(port)) {
            serveur = socketServeur;
            System.out.println("Serveur de réservation démarré sur le port " + port + ".");

            while (enCours) {
                try {
                    Socket client = socketServeur.accept();
                    Thread threadClient = new Thread(
                            new ClientHandler(client),
                            "client-" + client.getInetAddress().getHostAddress()
                    );
                    threadClient.start();
                } catch (IOException erreur) {
                    if (enCours) {
                        System.err.println("Erreur lors de l'acceptation d'un client : "
                                + erreur.getMessage());
                    }
                }
            }
        } catch (IOException erreur) {
            if (enCours) {
                System.err.println("Impossible de démarrer le serveur : " + erreur.getMessage());
            }
        } finally {
            enCours = false;
            serveur = null;
        }
    }

    public void arreter() throws IOException {
        enCours = false;
        if (serveur != null) {
            serveur.close();
        }
    }

    public static void main(String[] args) {
        new ReservationServer().run();
    }
}
