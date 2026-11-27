package util;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

public final class JournalServeur {
    private JournalServeur() {
    }

    public static synchronized void enregistrer(String utilisateur, String operation,
                                                 String resultat) throws IOException {
        String dateHeure = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        String nomUtilisateur = utilisateur == null ? "Non authentifié" : utilisateur;

        try (BufferedWriter journal = new BufferedWriter(new FileWriter("logs.txt", true))) {
            journal.write("[" + dateHeure + "] - " + nomUtilisateur + " - "
                    + operation + " - " + resultat);
            journal.newLine();
        }
    }
}
