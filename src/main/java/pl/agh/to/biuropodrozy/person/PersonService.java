package pl.agh.to.biuropodrozy.person;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Operacje na osobach (klientach i osobach towarzyszących).
 */
@Service
@Transactional(readOnly = true)
public class PersonService {

    private final PersonRepository people;

    public PersonService(PersonRepository people) {
        this.people = people;
    }

    public List<Person> findAll() {
        return people.findAllByOrderByLastNameAscFirstNameAscIdAsc();
    }

    public Person get(Long id) {
        return people.findById(id)
                .orElseThrow(() -> new NotFoundException("Osoba", id));
    }

    @Transactional
    public Person create(String firstName, String lastName) {
        return people.save(new Person(firstName, lastName));
    }

    @Transactional
    public Person changeName(Long id, String firstName, String lastName) {
        Person person = get(id);
        person.changeName(firstName, lastName);
        return person;
    }

    /**
     * Usuwa osobę, jeśli nie uczestniczy w żadnej umowie (ani jako klient, ani jako osoba towarzysząca).
     */
    @Transactional
    public void delete(Long id) {
        Person person = get(id);
        List<String> contractNumbers = people.findNumbersOfContractsWithParticipant(id);
        if (!contractNumbers.isEmpty()) {
            throw new EntityInUseException("osoba „" + person.fullName() + "”", contractNumbers);
        }
        people.delete(person);
    }
}
