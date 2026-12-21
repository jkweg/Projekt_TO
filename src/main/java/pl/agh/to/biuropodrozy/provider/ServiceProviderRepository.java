package pl.agh.to.biuropodrozy.provider;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ServiceProviderRepository extends JpaRepository<ServiceProvider, Long> {

    List<ServiceProvider> findAllByOrderByNameAscIdAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /**
     * Nazwy usług realizowanych przez wykonawcę. Zapytanie jest tutaj, aby pakiet provider
     * nie zależał od pakietu catalog (usługa zależy od wykonawcy, nie odwrotnie).
     */
    @Query("select s.name from TravelService s where s.provider.id = :providerId order by s.name")
    List<String> findNamesOfServicesWithProvider(Long providerId);
}
