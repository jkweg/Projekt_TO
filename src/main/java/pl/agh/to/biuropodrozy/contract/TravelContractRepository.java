package pl.agh.to.biuropodrozy.contract;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TravelContractRepository extends JpaRepository<TravelContract, Long> {

    /**
     * Umowa z biurem, uczestnikami, pozycjami i usługami pozycji, gotowa do wyświetlenia poza transakcją
     * (osoby, pozycje i wpłaty).
     * Graf wymienia wszystkie potrzebne powiązania, bo pola spoza grafu są pobierane leniwie.
     */
    @EntityGraph(attributePaths = {"agency", "client", "companions", "items", "items.service", "payments"})
    Optional<TravelContract> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"agency", "client", "companions", "items", "items.service", "payments"})
    List<TravelContract> findAllByOrderByNumberAscIdAsc();

    boolean existsByNumberIgnoreCase(String number);

    boolean existsByNumberIgnoreCaseAndIdNot(String number, Long id);
}
