package pl.agh.to.biuropodrozy.agency;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TravelAgencyRepository extends JpaRepository<TravelAgency, Long> {

    List<TravelAgency> findAllByOrderByNameAscIdAsc();
}
