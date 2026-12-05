package pl.agh.to.biuropodrozy.catalog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TravelServiceRepository extends JpaRepository<TravelService, Long> {

    List<TravelService> findAllByOrderByNameAscIdAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
