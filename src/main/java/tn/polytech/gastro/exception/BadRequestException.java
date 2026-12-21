package tn.polytech.gastro.exception;

/** Paramètre invalide -> HTTP 400. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) { super(message); }
}
