package pl.agh.to.biuropodrozy.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceListEntryRepository extends JpaRepository<PriceListEntry, Long> {

    @EntityGraph(attributePaths = "service")
    Optional<PriceListEntry> findByServiceId(Long serviceId);

    @EntityGraph(attributePaths = "service")
    List<PriceListEntry> findAllByOrderByServiceNameAscIdAsc();
}
