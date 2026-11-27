package ui;

import client.ReservationClient;
import dto.Action;
import dto.Request;
import dto.Response;
import dto.UtilisateurDTO;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;

public class FenetreConnexion extends JFrame {
    private static final long serialVersionUID = 1L;

    private final transient ReservationClient client = new ReservationClient();
    private final JTextField champEmail = new JTextField(22);
    private final JPasswordField champMotDePasse = new JPasswordField(22);
    private final JButton boutonConnexion = new JButton("Se connecter");

    @SuppressWarnings("this-escape")
    public FenetreConnexion() {
        super("Gestion de réservation de salles - Connexion");
        construireInterface();
    }

    private void construireInterface() {
        JPanel formulaire = new JPanel(new GridLayout(2, 2, 8, 8));
        formulaire.setBorder(BorderFactory.createEmptyBorder(18, 18, 12, 18));
        formulaire.add(new JLabel("Adresse e-mail :"));
        formulaire.add(champEmail);
        formulaire.add(new JLabel("Mot de passe :"));
        formulaire.add(champMotDePasse);

        JPanel pied = new JPanel();
        pied.add(boutonConnexion);

        add(formulaire, BorderLayout.CENTER);
        add(pied, BorderLayout.SOUTH);
        boutonConnexion.addActionListener(e -> seConnecter());
        getRootPane().setDefaultButton(boutonConnexion);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private void seConnecter() {
        String email = champEmail.getText().trim();
        char[] caracteresMotDePasse = champMotDePasse.getPassword();
        if (email.isEmpty() || caracteresMotDePasse.length == 0) {
            JOptionPane.showMessageDialog(this,
                    "Saisissez votre adresse e-mail et votre mot de passe.",
                    "Champs obligatoires", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String motDePasse = new String(caracteresMotDePasse);
        boutonConnexion.setEnabled(false);
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.envoyer(new Request(
                        Action.LOGIN, new UtilisateurDTO(0, null, email, motDePasse, null)));
            }

            @Override
            protected void done() {
                boutonConnexion.setEnabled(true);
                try {
                    Response reponse = get();
                    if (!reponse.isSucces()) {
                        JOptionPane.showMessageDialog(FenetreConnexion.this,
                                reponse.getMessage(), "Connexion refusée",
                                JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    if (!(reponse.getPayload() instanceof UtilisateurDTO)) {
                        afficherErreur("La réponse du serveur est invalide.");
                        return;
                    }
                    TableauDeBordFrame tableau = new TableauDeBordFrame(
                            client, (UtilisateurDTO) reponse.getPayload());
                    tableau.setVisible(true);
                    dispose();
                } catch (InterruptedException erreur) {
                    Thread.currentThread().interrupt();
                    afficherErreur("La connexion a été interrompue.");
                } catch (ExecutionException erreur) {
                    afficherErreur("Impossible de joindre le serveur : "
                            + messageErreur(erreur.getCause()));
                }
            }
        }.execute();
    }

    private void afficherErreur(String message) {
        JOptionPane.showMessageDialog(this, message, "Erreur de connexion",
                JOptionPane.ERROR_MESSAGE);
    }

    private static String messageErreur(Throwable erreur) {
        return erreur == null || erreur.getMessage() == null
                ? "erreur réseau inconnue" : erreur.getMessage();
    }
}
