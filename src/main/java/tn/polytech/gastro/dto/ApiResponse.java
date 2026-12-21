package tn.polytech.gastro.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Collection;
import java.util.Map;

/**
 * Enveloppe JSON commune à toutes les réponses de l'API.
 *
 * @param requete    nom de la requête SPARQL exécutée (fichier .rq)
 * @param inference  true si la requête a été exécutée sur le graphe enrichi
 * @param nombre     nombre de résultats
 * @param parametres paramètres effectivement utilisés
 * @param resultats  résultats (liste de lignes, ou objet)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(String requete, boolean inference, Integer nombre,
                             Map<String, Object> parametres, T resultats) {

    public static <T> ApiResponse<T> of(String requete, boolean inference, Map<String, Object> parametres, T resultats) {
        Integer n = (resultats instanceof Collection<?> c) ? c.size() : null;
        return new ApiResponse<>(requete, inference, n, parametres, resultats);
    }
}
