package pl.agh.to.biuropodrozy.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TravelServiceRepository extends JpaRepository<TravelService, Long> {

    @EntityGraph(attributePaths = "provider")
    List<TravelService> findAllByOrderByNameAscIdAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /**
     * Numery umów, które mają pozycję z tą usługą.
     * Zapytanie jest tutaj, aby pakiet catalog nie zależał od pakietu umów.
     */
    @Query("""
            select distinct i.contract.number from ContractItem i
            where i.service.id = :serviceId
            order by i.contract.number""")
    List<String> findNumbersOfContractsWithService(Long serviceId);
}
