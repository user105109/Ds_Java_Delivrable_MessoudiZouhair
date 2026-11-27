package dto;

import java.io.Serializable;

public class Request implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Action action;
    private final Serializable payload;

    public Request(Action action, Object payload) {
        if (action == null) {
            throw new IllegalArgumentException("L'opération est obligatoire.");
        }
        if (payload != null && !(payload instanceof Serializable)) {
            throw new IllegalArgumentException("Les données de la requête doivent être sérialisables.");
        }
        this.action = action;
        this.payload = (Serializable) payload;
    }

    public Action getAction() {
        return action;
    }

    public Serializable getPayload() {
        return payload;
    }
}
