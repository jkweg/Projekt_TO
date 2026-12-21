package pl.agh.to.biuropodrozy.fulfillment;

import java.util.List;
import java.util.stream.Stream;
import pl.agh.to.biuropodrozy.contract.HolidayType;
import pl.agh.to.biuropodrozy.contract.ItemCharge;
import pl.agh.to.biuropodrozy.contract.TravelPeriod;
import pl.agh.to.biuropodrozy.person.Person;

/**
 * Jedna linia listy zamówień dla wykonawcy: kto (klient i uczestnicy), co (usługa, ilość, rozliczenie)
 * i kiedy (termin wyjazdu z umowy). Zawiera tylko dane potrzebne wykonawcy, bez cen i kwot umowy.
 */
public record ProviderOrder(String contractNumber, Person client, List<Person> companions,
                            String serviceName, int quantity, ItemCharge charge,
                            TravelPeriod period, HolidayType holidayType) {

    /** Liczba osób, których dotyczy zamówienie: klient i osoby towarzyszące. */
    public int participants() {
        return 1 + companions.size();
    }

    /** Uczestnicy wyjazdu: klient jako pierwszy, potem osoby towarzyszące. */
    public List<Person> travellers() {
        return Stream.concat(Stream.of(client), companions.stream()).toList();
    }
}
