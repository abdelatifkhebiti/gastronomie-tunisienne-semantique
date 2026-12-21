package tn.polytech.gastro;

/** Ressource inconnue dans la base -> réponse HTTP 404. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}
