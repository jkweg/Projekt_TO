package pl.agh.to.biuropodrozy.person;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PersonRepository extends JpaRepository<Person, Long> {

    List<Person> findAllByOrderByLastNameAscFirstNameAscIdAsc();

    /**
     * Numery umów, w których osoba jest klientem albo osobą towarzyszącą.
     * Zapytanie jest tutaj, aby pakiet person nie zależał od pakietu umów.
     */
    @Query("""
            select distinct c.number from TravelContract c left join c.companions companion
            where c.client.id = :personId or companion.id = :personId
            order by c.number""")
    List<String> findNumbersOfContractsWithParticipant(Long personId);
}
