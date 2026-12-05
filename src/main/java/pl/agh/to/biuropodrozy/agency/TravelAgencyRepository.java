package pl.agh.to.biuropodrozy.agency;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TravelAgencyRepository extends JpaRepository<TravelAgency, Long> {

    List<TravelAgency> findAllByOrderByNameAscIdAsc();

    /**
     * Numery umów zawartych przez biuro. Zapytanie jest tutaj, a nie w pakiecie contract,
     * aby pakiet agency nie zależał od pakietu umów (umowa zależy od biura, nie odwrotnie).
     */
    @Query("select c.number from TravelContract c where c.agency.id = :agencyId order by c.number")
    List<String> findNumbersOfContractsWithAgency(Long agencyId);
}
