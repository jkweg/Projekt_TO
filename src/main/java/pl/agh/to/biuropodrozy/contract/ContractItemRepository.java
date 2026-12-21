package pl.agh.to.biuropodrozy.contract;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Odczyt pozycji umów w poprzek umów. Pozycje zmienia się wyłącznie przez umowę (agregat),
 * więc repozytorium służy tylko do zestawień.
 */
public interface ContractItemRepository extends JpaRepository<ContractItem, Long> {

    /**
     * Pozycje usług realizowanych przez wykonawcę, razem z umową, klientem i osobami towarzyszącymi
     * (zestawienie jest wyświetlane poza transakcją), od najwcześniejszego terminu wyjazdu.
     */
    @Query("""
            select distinct i from ContractItem i
              join fetch i.contract c
              join fetch c.client
              left join fetch c.companions
              join fetch i.service s
            where s.provider.id = :providerId
            order by c.startDate, c.number, i.id
            """)
    List<ContractItem> findAllForProvider(Long providerId);
}
