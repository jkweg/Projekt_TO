package pl.agh.to.biuropodrozy;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punkt startowy aplikacji Biuro Podróży.
 * Klasy domenowe są pogrupowane w podpakietach według funkcji: agency, person, catalog, contract, csv.
 */
@SpringBootApplication
public class BiuroPodrozyApplication {

    public static void main(String[] args) {
        SpringApplication.run(BiuroPodrozyApplication.class, args);
    }
}
