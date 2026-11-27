package ui;

import client.ReservationClient;
import dto.Action;
import dto.Request;
import dto.ReservationDTO;
import dto.Response;
import dto.SalleDTO;
import dto.StatistiquesDTO;
import dto.UtilisateurDTO;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Time;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class TableauDeBordFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private final transient ReservationClient client;
    private final UtilisateurDTO utilisateur;

    private final JLabel statistiques = new JLabel("Chargement des statistiques...");
    private final JLabel statut = new JLabel("Prêt");

    private final DefaultTableModel modeleReservations = modele(
            "N°", "Salle", "Date", "Début", "Fin", "Motif", "Statut");
    private final JTable tableauReservations = new JTable(modeleReservations);
    private final transient List<ReservationDTO> reservations = new ArrayList<>();
    private final JComboBox<SalleDTO> choixSalles = new JComboBox<>();
    private final JTextField champDate = new JTextField("2026-01-31", 10);
    private final JTextField champHeureDebut = new JTextField("09:00", 5);
    private final JTextField champHeureFin = new JTextField("10:00", 5);
    private final JTextField champMotif = new JTextField(18);
    private final JTextField champRecherche = new JTextField(18);

    private final DefaultTableModel modeleSalles = modele(
            "N°", "Nom", "Type", "Capacité", "Disponible");
    private final JTable tableauSalles = new JTable(modeleSalles);
    private final transient List<SalleDTO> salles = new ArrayList<>();
    private final JTextField champNomSalle = new JTextField(15);
    private final JTextField champTypeSalle = new JTextField(15);
    private final JSpinner champCapacite = new JSpinner(new SpinnerNumberModel(10, 1, 1000, 1));
    private final JCheckBox caseSalleDisponible = new JCheckBox("Salle disponible", true);

    @SuppressWarnings("this-escape")
    public TableauDeBordFrame(ReservationClient client, UtilisateurDTO utilisateur) {
        super("Gestion de réservation de salles");
        this.client = client;
        this.utilisateur = utilisateur;
        construireInterface();
        actualiserDonnees();
    }

    private void construireInterface() {
        setLayout(new BorderLayout(8, 8));
        JPanel enTete = new JPanel(new BorderLayout());
        enTete.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        enTete.add(new JLabel("Bienvenue, " + utilisateur.getNom()
                + " (" + utilisateur.getRole() + ")"), BorderLayout.WEST);
        enTete.add(statistiques, BorderLayout.EAST);
        add(enTete, BorderLayout.NORTH);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Réservations", construireOngletReservations());
        if ("ADMIN".equals(utilisateur.getRole())) {
            onglets.addTab("Gestion des salles", construireOngletSalles());
        }
        add(onglets, BorderLayout.CENTER);

        JPanel pied = new JPanel(new BorderLayout());
        pied.setBorder(BorderFactory.createEmptyBorder(0, 10, 6, 10));
        pied.add(statut, BorderLayout.WEST);
        JPanel fichiers = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        JButton exporter = new JButton("Exporter CSV");
        JButton sauvegarder = new JButton("Sauvegarder (.dat)");
        JButton charger = new JButton("Charger (.dat)");
        fichiers.add(exporter);
        fichiers.add(sauvegarder);
        fichiers.add(charger);
        pied.add(fichiers, BorderLayout.EAST);
        add(pied, BorderLayout.SOUTH);

        exporter.addActionListener(e -> exporterCsv());
        sauvegarder.addActionListener(e -> sauvegarderReservations());
        charger.addActionListener(e -> chargerReservations());
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent evenement) {
                try {
                    client.close();
                } catch (IOException erreur) {
                    System.err.println("Erreur lors de la fermeture du client : "
                            + erreur.getMessage());
                }
            }
        });
        setSize(1050, 650);
        setLocationRelativeTo(null);
    }

    private JPanel construireOngletReservations() {
        JPanel panneau = new JPanel(new BorderLayout(8, 8));
        panneau.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        tableauReservations.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        panneau.add(new JScrollPane(tableauReservations), BorderLayout.CENTER);

        JPanel commandes = new JPanel(new BorderLayout(8, 8));
        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formulaire.add(new JLabel("Salle :"));
        choixSalles.setPrototypeDisplayValue(new SalleDTO(
                999, "Nom de salle assez long", "Réunion", 100, true));
        formulaire.add(choixSalles);
        formulaire.add(new JLabel("Date (AAAA-MM-JJ) :"));
        formulaire.add(champDate);
        formulaire.add(new JLabel("Début (HH:MM) :"));
        formulaire.add(champHeureDebut);
        formulaire.add(new JLabel("Fin (HH:MM) :"));
        formulaire.add(champHeureFin);
        formulaire.add(new JLabel("Motif :"));
        formulaire.add(champMotif);

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton ajouter = new JButton("Ajouter");
        JButton modifier = new JButton("Modifier");
        JButton annuler = new JButton("Annuler");
        JButton supprimer = new JButton("Supprimer");
        JButton actualiser = new JButton("Actualiser");
        JButton rechercher = new JButton("Rechercher");
        boutons.add(ajouter);
        boutons.add(modifier);
        boutons.add(annuler);
        if ("ADMIN".equals(utilisateur.getRole())) {
            boutons.add(supprimer);
        }
        boutons.add(actualiser);
        boutons.add(champRecherche);
        boutons.add(rechercher);
        commandes.add(formulaire, BorderLayout.CENTER);
        commandes.add(boutons, BorderLayout.SOUTH);
        panneau.add(commandes, BorderLayout.SOUTH);

        ajouter.addActionListener(e -> ajouterReservation());
        modifier.addActionListener(e -> modifierReservation());
        annuler.addActionListener(e -> annulerReservation());
        supprimer.addActionListener(e -> supprimerReservation());
        actualiser.addActionListener(e -> actualiserReservations());
        rechercher.addActionListener(e -> rechercherReservations());
        tableauReservations.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                remplirFormulaireReservation();
            }
        });
        return panneau;
    }

    private JPanel construireOngletSalles() {
        JPanel panneau = new JPanel(new BorderLayout(8, 8));
        panneau.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        tableauSalles.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        panneau.add(new JScrollPane(tableauSalles), BorderLayout.CENTER);

        JPanel formulaire = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formulaire.add(new JLabel("Nom :"));
        formulaire.add(champNomSalle);
        formulaire.add(new JLabel("Type :"));
        formulaire.add(champTypeSalle);
        formulaire.add(new JLabel("Capacité :"));
        formulaire.add(champCapacite);
        formulaire.add(caseSalleDisponible);

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton ajouter = new JButton("Ajouter une salle");
        JButton modifier = new JButton("Modifier la salle");
        JButton supprimer = new JButton("Supprimer la salle");
        JButton actualiser = new JButton("Actualiser");
        boutons.add(ajouter);
        boutons.add(modifier);
        boutons.add(supprimer);
        boutons.add(actualiser);
        JPanel commandes = new JPanel(new BorderLayout());
        commandes.add(formulaire, BorderLayout.CENTER);
        commandes.add(boutons, BorderLayout.SOUTH);
        panneau.add(commandes, BorderLayout.SOUTH);

        ajouter.addActionListener(e -> ajouterSalle());
        modifier.addActionListener(e -> modifierSalle());
        supprimer.addActionListener(e -> supprimerSalle());
        actualiser.addActionListener(e -> actualiserSalles());
        tableauSalles.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                remplirFormulaireSalle();
            }
        });
        return panneau;
    }

    private void actualiserDonnees() {
        actualiserStatistiques();
        actualiserSalles();
        actualiserReservations();
    }

    private void actualiserStatistiques() {
        envoyer(new Request(Action.GET_STATISTIQUES, null), reponse -> {
            if (reponse.getPayload() instanceof StatistiquesDTO) {
                StatistiquesDTO valeur = (StatistiquesDTO) reponse.getPayload();
                statistiques.setText("Salles : " + valeur.getNombreSalles()
                        + " | Disponibles : " + valeur.getNombreSallesDisponibles()
                        + " | Réservations : " + valeur.getNombreReservations());
            }
        });
    }

    private void actualiserSalles() {
        envoyer(new Request(Action.GET_SALLES, null), reponse -> {
            List<SalleDTO> liste = lireListe(reponse.getPayload(), SalleDTO.class);
            salles.clear();
            salles.addAll(liste);
            modeleSalles.setRowCount(0);
            choixSalles.removeAllItems();
            for (SalleDTO salle : salles) {
                modeleSalles.addRow(new Object[]{salle.getId(), salle.getNom(), salle.getType(),
                        salle.getCapacite(), salle.isDisponible() ? "Oui" : "Non"});
                if (salle.isDisponible()) {
                    choixSalles.addItem(salle);
                }
            }
        });
    }

    private void actualiserReservations() {
        envoyer(new Request(Action.GET_RESERVATIONS, null), this::afficherReservations);
    }

    private void rechercherReservations() {
        envoyer(new Request(Action.RECHERCHER_RESERVATIONS, champRecherche.getText().trim()),
                this::afficherReservations);
    }

    private void afficherReservations(Response reponse) {
        List<ReservationDTO> liste = lireListe(reponse.getPayload(), ReservationDTO.class);
        reservations.clear();
        reservations.addAll(liste);
        remplirTableauReservations();
    }

    private void remplirTableauReservations() {
        modeleReservations.setRowCount(0);
        for (ReservationDTO reservation : reservations) {
            modeleReservations.addRow(new Object[]{
                    reservation.getId(),
                    nomSalle(reservation.getIdSalle()),
                    reservation.getDate(),
                    reservation.getHeureDebut(),
                    reservation.getHeureFin(),
                    reservation.getMotif(),
                    reservation.getStatut()
            });
        }
    }

    private String nomSalle(int idSalle) {
        for (SalleDTO salle : salles) {
            if (salle.getId() == idSalle) {
                return salle.getNom();
            }
        }
        return "Salle " + idSalle;
    }

    private void ajouterReservation() {
        ReservationDTO reservation = lireFormulaireReservation();
        if (reservation == null) {
            return;
        }
        envoyer(new Request(Action.AJOUTER_RESERVATION, reservation), reponse -> {
            effacerSelectionReservation();
            actualiserReservations();
            actualiserStatistiques();
        });
    }

    private void modifierReservation() {
        int index = tableauReservations.getSelectedRow();
        if (index < 0 || index >= reservations.size()) {
            avertir("Sélectionnez une réservation à modifier.");
            return;
        }
        ReservationDTO reservation = lireFormulaireReservation();
        if (reservation == null) {
            return;
        }
        reservation.setId(reservations.get(index).getId());
        if ("ADMIN".equals(utilisateur.getRole())) {
            reservation.setIdUtilisateur(reservations.get(index).getIdUtilisateur());
        }
        envoyer(new Request(Action.MODIFIER_RESERVATION, reservation), reponse -> {
            actualiserReservations();
            actualiserStatistiques();
        });
    }

    private void annulerReservation() {
        int index = tableauReservations.getSelectedRow();
        if (index < 0 || index >= reservations.size()) {
            avertir("Sélectionnez une réservation à annuler.");
            return;
        }
        envoyer(new Request(Action.ANNULER_RESERVATION, reservations.get(index).getId()),
                reponse -> {
                    actualiserReservations();
                    actualiserStatistiques();
                });
    }

    private void supprimerReservation() {
        int index = tableauReservations.getSelectedRow();
        if (index < 0 || index >= reservations.size()) {
            avertir("Sélectionnez une réservation à supprimer.");
            return;
        }
        if (!confirmer("Supprimer définitivement cette réservation ?")) {
            return;
        }
        envoyer(new Request(Action.SUPPRIMER_RESERVATION, reservations.get(index).getId()),
                reponse -> {
                    actualiserReservations();
                    actualiserStatistiques();
                });
    }

    private ReservationDTO lireFormulaireReservation() {
        SalleDTO salle = (SalleDTO) choixSalles.getSelectedItem();
        if (salle == null) {
            avertir("Aucune salle disponible. Actualisez la liste des salles.");
            return null;
        }
        String motif = champMotif.getText().trim();
        if (motif.isEmpty()) {
            avertir("Saisissez le motif de la réservation.");
            return null;
        }
        try {
            Date date = Date.valueOf(champDate.getText().trim());
            Time heureDebut = lireHeure(champHeureDebut.getText().trim());
            Time heureFin = lireHeure(champHeureFin.getText().trim());
            if (!heureFin.after(heureDebut)) {
                avertir("L'heure de fin doit être après l'heure de début.");
                return null;
            }
            return new ReservationDTO(0, utilisateur.getId(), salle.getId(), date,
                    heureDebut, heureFin, motif, "EN_ATTENTE");
        } catch (IllegalArgumentException erreur) {
            avertir("Vérifiez la date (AAAA-MM-JJ) et les heures (HH:MM).");
            return null;
        }
    }

    private static Time lireHeure(String texte) {
        return Time.valueOf(texte.length() == 5 ? texte + ":00" : texte);
    }

    private void remplirFormulaireReservation() {
        int index = tableauReservations.getSelectedRow();
        if (index < 0 || index >= reservations.size()) {
            return;
        }
        ReservationDTO reservation = reservations.get(index);
        champDate.setText(reservation.getDate().toString());
        champHeureDebut.setText(reservation.getHeureDebut().toString().substring(0, 5));
        champHeureFin.setText(reservation.getHeureFin().toString().substring(0, 5));
        champMotif.setText(reservation.getMotif());
        for (int i = 0; i < choixSalles.getItemCount(); i++) {
            if (choixSalles.getItemAt(i).getId() == reservation.getIdSalle()) {
                choixSalles.setSelectedIndex(i);
                break;
            }
        }
    }

    private void effacerSelectionReservation() {
        tableauReservations.clearSelection();
        champMotif.setText("");
    }

    private void ajouterSalle() {
        SalleDTO salle = lireFormulaireSalle(0);
        if (salle == null) {
            return;
        }
        envoyer(new Request(Action.AJOUTER_SALLE, salle), reponse -> {
            effacerFormulaireSalle();
            actualiserSalles();
            actualiserStatistiques();
        });
    }

    private void modifierSalle() {
        int index = tableauSalles.getSelectedRow();
        if (index < 0 || index >= salles.size()) {
            avertir("Sélectionnez une salle à modifier.");
            return;
        }
        SalleDTO salle = lireFormulaireSalle(salles.get(index).getId());
        if (salle == null) {
            return;
        }
        envoyer(new Request(Action.MODIFIER_SALLE, salle), reponse -> {
            effacerFormulaireSalle();
            actualiserSalles();
            actualiserStatistiques();
        });
    }

    private void supprimerSalle() {
        int index = tableauSalles.getSelectedRow();
        if (index < 0 || index >= salles.size()) {
            avertir("Sélectionnez une salle à supprimer.");
            return;
        }
        if (!confirmer("Supprimer définitivement cette salle ?")) {
            return;
        }
        envoyer(new Request(Action.SUPPRIMER_SALLE, salles.get(index).getId()), reponse -> {
            effacerFormulaireSalle();
            actualiserSalles();
            actualiserStatistiques();
        });
    }

    private SalleDTO lireFormulaireSalle(int id) {
        String nom = champNomSalle.getText().trim();
        String type = champTypeSalle.getText().trim();
        if (nom.isEmpty() || type.isEmpty()) {
            avertir("Le nom et le type de la salle sont obligatoires.");
            return null;
        }
        return new SalleDTO(id, nom, type, (Integer) champCapacite.getValue(),
                caseSalleDisponible.isSelected());
    }

    private void remplirFormulaireSalle() {
        int index = tableauSalles.getSelectedRow();
        if (index < 0 || index >= salles.size()) {
            return;
        }
        SalleDTO salle = salles.get(index);
        champNomSalle.setText(salle.getNom());
        champTypeSalle.setText(salle.getType());
        champCapacite.setValue(salle.getCapacite());
        caseSalleDisponible.setSelected(salle.isDisponible());
    }

    private void effacerFormulaireSalle() {
        tableauSalles.clearSelection();
        champNomSalle.setText("");
        champTypeSalle.setText("");
        champCapacite.setValue(10);
        caseSalleDisponible.setSelected(true);
    }

    private void exporterCsv() {
        JFileChooser choixFichier = new JFileChooser();
        choixFichier.setDialogTitle("Exporter les réservations");
        choixFichier.setSelectedFile(new File("reservations.csv"));
        if (choixFichier.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        try (BufferedWriter fichier = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(choixFichier.getSelectedFile()), StandardCharsets.UTF_8))) {
            fichier.write("Numero;Salle;Date;Heure debut;Heure fin;Motif;Statut");
            fichier.newLine();
            for (ReservationDTO reservation : reservations) {
                String[] valeurs = {
                        String.valueOf(reservation.getId()),
                        nomSalle(reservation.getIdSalle()),
                        reservation.getDate().toString(),
                        reservation.getHeureDebut().toString(),
                        reservation.getHeureFin().toString(),
                        reservation.getMotif(),
                        reservation.getStatut()
                };
                for (int i = 0; i < valeurs.length; i++) {
                    if (i > 0) {
                        fichier.write(';');
                    }
                    fichier.write(csv(valeurs[i]));
                }
                fichier.newLine();
            }
            statut.setText("Export CSV terminé.");
        } catch (IOException erreur) {
            afficherErreur("Impossible d'exporter le fichier : " + erreur.getMessage());
        }
    }

    private void sauvegarderReservations() {
        JFileChooser choixFichier = new JFileChooser();
        choixFichier.setDialogTitle("Sauvegarder les réservations");
        choixFichier.setSelectedFile(new File("reservations.dat"));
        if (choixFichier.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        try (ObjectOutputStream sortie = new ObjectOutputStream(
                new FileOutputStream(choixFichier.getSelectedFile()))) {
            sortie.writeObject(new ArrayList<>(reservations));
            statut.setText("Sauvegarde binaire terminée.");
        } catch (IOException erreur) {
            afficherErreur("Impossible de sauvegarder les réservations : " + erreur.getMessage());
        }
    }

    private void chargerReservations() {
        JFileChooser choixFichier = new JFileChooser();
        choixFichier.setDialogTitle("Charger une sauvegarde de réservations");
        if (choixFichier.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        try (ObjectInputStream entree = new ObjectInputStream(
                new FileInputStream(choixFichier.getSelectedFile()))) {
            Object objet = entree.readObject();
            if (!(objet instanceof List)) {
                throw new IOException("Le fichier ne contient pas une liste de réservations.");
            }
            List<ReservationDTO> chargees = lireListe(objet, ReservationDTO.class);
            reservations.clear();
            reservations.addAll(chargees);
            remplirTableauReservations();
            statut.setText("Sauvegarde chargée localement. Actualisez pour recharger le serveur.");
        } catch (IOException erreur) {
            afficherErreur("Impossible de charger la sauvegarde : " + erreur.getMessage());
        } catch (ClassNotFoundException erreur) {
            afficherErreur("Le fichier contient un type de données inconnu.");
        } catch (IllegalArgumentException erreur) {
            afficherErreur("Le fichier contient des réservations invalides.");
        }
    }

    private static String csv(String valeur) {
        String texte = valeur == null ? "" : valeur;
        return "\"" + texte.replace("\"", "\"\"") + "\"";
    }

    private <T> List<T> lireListe(Object objet, Class<T> type) {
        if (!(objet instanceof List)) {
            throw new IllegalArgumentException("La réponse du serveur ne contient pas une liste.");
        }
        List<?> elements = (List<?>) objet;
        List<T> resultat = new ArrayList<>();
        for (Object element : elements) {
            if (!type.isInstance(element)) {
                throw new IllegalArgumentException("La liste reçue contient des données invalides.");
            }
            resultat.add(type.cast(element));
        }
        return resultat;
    }

    private void envoyer(Request requete, Consumer<Response> actionSucces) {
        statut.setText("Communication avec le serveur...");
        new SwingWorker<Response, Void>() {
            @Override
            protected Response doInBackground() throws Exception {
                return client.envoyer(requete);
            }

            @Override
            protected void done() {
                try {
                    Response reponse = get();
                    if (!reponse.isSucces()) {
                        statut.setText("Opération refusée.");
                        JOptionPane.showMessageDialog(TableauDeBordFrame.this,
                                reponse.getMessage(), "Opération impossible",
                                JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    statut.setText(reponse.getMessage());
                    actionSucces.accept(reponse);
                } catch (InterruptedException erreur) {
                    Thread.currentThread().interrupt();
                    afficherErreur("La communication avec le serveur a été interrompue.");
                } catch (ExecutionException erreur) {
                    afficherErreur("Le serveur est inaccessible : "
                            + messageErreur(erreur.getCause()));
                } catch (IllegalArgumentException erreur) {
                    afficherErreur("Réponse invalide du serveur : " + erreur.getMessage());
                }
            }
        }.execute();
    }

    private boolean confirmer(String question) {
        return JOptionPane.showConfirmDialog(this, question, "Confirmation",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void avertir(String message) {
        JOptionPane.showMessageDialog(this, message, "Vérification",
                JOptionPane.WARNING_MESSAGE);
    }

    private void afficherErreur(String message) {
        statut.setText("Erreur");
        JOptionPane.showMessageDialog(this, message, "Erreur",
                JOptionPane.ERROR_MESSAGE);
    }

    private static String messageErreur(Throwable erreur) {
        return erreur == null || erreur.getMessage() == null
                ? "erreur réseau inconnue" : erreur.getMessage();
    }

    private static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int ligne, int colonne) {
                return false;
            }
        };
    }
}
