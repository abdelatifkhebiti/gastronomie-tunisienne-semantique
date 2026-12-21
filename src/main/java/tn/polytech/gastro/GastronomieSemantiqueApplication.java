package tn.polytech.gastro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Point d'entrée du web service "Gastronomie tunisienne".
 * Démarrage : mvn spring-boot:run  puis  http://localhost:8088
 */
@SpringBootApplication
public class GastronomieSemantiqueApplication {
    public static void main(String[] args) {
        SpringApplication.run(GastronomieSemantiqueApplication.class, args);
    }
}
