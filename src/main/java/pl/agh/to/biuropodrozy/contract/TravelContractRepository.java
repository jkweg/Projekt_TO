package pl.agh.to.biuropodrozy.contract;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TravelContractRepository extends JpaRepository<TravelContract, Long> {

    /** Umowa z biurem, uczestnikami i pozycjami, gotowa do wyświetlenia poza transakcją. */
    @EntityGraph(attributePaths = {"agency", "client", "companions", "items"})
    Optional<TravelContract> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"agency", "client", "companions", "items"})
    List<TravelContract> findAllByOrderByNumberAscIdAsc();

    boolean existsByNumberIgnoreCase(String number);

    boolean existsByNumberIgnoreCaseAndIdNot(String number, Long id);
}
