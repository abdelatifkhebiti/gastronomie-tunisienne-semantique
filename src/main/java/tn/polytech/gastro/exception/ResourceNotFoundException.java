package tn.polytech.gastro.exception;

/** Ressource inexistante dans la base de connaissances -> HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
