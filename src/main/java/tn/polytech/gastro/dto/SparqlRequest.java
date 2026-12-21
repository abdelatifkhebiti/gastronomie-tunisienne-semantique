package tn.polytech.gastro.dto;

/** Corps de POST /api/sparql : {"requete": "SELECT ...", "inference": true} */
public record SparqlRequest(String requete, Boolean inference) { }
