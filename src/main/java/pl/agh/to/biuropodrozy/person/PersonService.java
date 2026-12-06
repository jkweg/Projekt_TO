package pl.agh.to.biuropodrozy.person;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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

    /**
     * Osoby w kolejności alfabetycznej według nazwiska i imienia z uwzględnieniem polskich liter
     * (np. „Łukasik” po „Lis”, a przed „Mazur”). Baza porównuje znaki według kodów, dlatego sortujemy tutaj.
     */
    public List<Person> findAll() {
        Collator polish = Collator.getInstance(Locale.of("pl", "PL"));
        Comparator<Person> alphabetical = Comparator
                .comparing(Person::getLastName, polish)
                .thenComparing(Person::getFirstName, polish)
                .thenComparing(Person::getId);
        return people.findAll().stream().sorted(alphabetical).toList();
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
