package dto;

import java.io.Serializable;

public class Response implements Serializable {
    private static final long serialVersionUID = 1L;

    private final boolean succes;
    private final String message;
    private final Serializable payload;

    public Response(boolean succes, String message, Object payload) {
        if (payload != null && !(payload instanceof Serializable)) {
            throw new IllegalArgumentException("Les données de la réponse doivent être sérialisables.");
        }
        this.succes = succes;
        this.message = message;
        this.payload = (Serializable) payload;
    }

    public boolean isSucces() {
        return succes;
    }

    public String getMessage() {
        return message;
    }

    public Serializable getPayload() {
        return payload;
    }
}
