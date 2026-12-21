package tn.polytech.gastro.dto;

import java.time.OffsetDateTime;

/** Corps JSON renvoyé en cas d'erreur (4xx / 5xx). */
public record ErrorResponse(OffsetDateTime horodatage, int statut, String erreur, String message, String chemin) {
    public static ErrorResponse of(int statut, String erreur, String message, String chemin) {
        return new ErrorResponse(OffsetDateTime.now(), statut, erreur, message, chemin);
    }
}
