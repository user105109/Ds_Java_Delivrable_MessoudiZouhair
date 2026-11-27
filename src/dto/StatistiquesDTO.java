package dto;

import java.io.Serializable;

public class StatistiquesDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int nombreSalles;
    private final int nombreSallesDisponibles;
    private final int nombreReservations;

    public StatistiquesDTO(int nombreSalles, int nombreSallesDisponibles,
                           int nombreReservations) {
        this.nombreSalles = nombreSalles;
        this.nombreSallesDisponibles = nombreSallesDisponibles;
        this.nombreReservations = nombreReservations;
    }

    public int getNombreSalles() {
        return nombreSalles;
    }

    public int getNombreSallesDisponibles() {
        return nombreSallesDisponibles;
    }

    public int getNombreReservations() {
        return nombreReservations;
    }
}
