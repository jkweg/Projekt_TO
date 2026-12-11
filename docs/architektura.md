# Architektura i model obiektowy (M1)

## Warstwy

Aplikacja jest monolitem Spring Boot z kodem pogrupowanym według funkcji (`agency`, `person`, `catalog`,
`contract`, `csv`). W każdym pakiecie występują te same warstwy:

| Warstwa | Przykład | Odpowiedzialność |
|---|---|---|
| Widok | `templates/contracts/list.html` | Szablon Thymeleaf. Pokazuje dane i formularze, nie liczy kwot. |
| Kontroler | `ContractController` | Obsługa żądań HTTP: przyjmuje formularz, wywołuje serwis, wybiera widok, zamienia błąd dziedziny na komunikat w formularzu. |
| Formularz | `ContractForm` | Obiekt pośredni dla danych z przeglądarki (typy wartości, zakres ilości). Zamienia się na `ContractDraft`. |
| Serwis | `ContractService` | Przypadek użycia w jednej transakcji: wczytuje obiekty, wywołuje metody dziedziny, zapisuje wynik. |
| Model dziedziny | `TravelContract`, `ContractItem` | Encje JPA z regułami biznesowymi: walidacja, uczestnicy, pozycje, należność. |
| Repozytorium | `TravelContractRepository` | Interfejs Spring Data JPA. Zapytania, w tym grafy encji do odczytu umowy z powiązaniami. |

Zależności biegną w jedną stronę: widok → kontroler → serwis → model i repozytorium. Pakiet `contract`
korzysta z `agency`, `person` i `catalog`, ale nie odwrotnie. Zapytania „czy obiekt występuje w umowach”
są zapisane w JPQL w repozytoriach biur, osób i usług, aby te pakiety nie zależały od pakietu umów.
Pakiet `web` zawiera elementy wspólne dla widoków (formatowanie kwot i dat, komunikaty, obsługa błędów);
z pakietów funkcji korzysta tylko z rekordu `TravelPeriod`, aby liczba dni terminu była liczona w jednym miejscu.

```mermaid
flowchart LR
    Browser[Przeglądarka] --> C[Kontrolery<br/>*Controller]
    C --> F[Formularze<br/>ContractForm, PersonForm…]
    C --> S[Serwisy<br/>*Service, @Transactional]
    S --> D[Model dziedziny<br/>encje JPA]
    S --> R[Repozytoria<br/>JpaRepository]
    R --> DB[(H2)]
    CSV[CsvController] --> X[CsvExportService<br/>CsvImportService]
    X --> RD[CsvDataReader] --> D
    X --> R
```

## Diagram klas modelu dziedziny

```mermaid
classDiagram
    direction LR

    class TravelAgency {
        +getName() String
        +rename(String)
    }
    class Person {
        -Long id
        -String firstName
        -String lastName
        +changeName(String, String)
        +fullName() String
    }
    class TravelService {
        +getName() String
        +rename(String)
    }
    class PriceListEntry {
        -Long id
        -BigDecimal unitPrice
        +changePrice(BigDecimal)
    }
    class TravelContract {
        -Long id
        -String number
        -HolidayType holidayType
        -LocalDate startDate
        -LocalDate endDate
        -String place
        -BigDecimal basePrice
        +changeParticipants(Person, List~Person~)
        +addCompanion(Person)
        +replaceCompanions(List~Person~)
        +isSolo() boolean
        +addItem(PriceListEntry, int, ItemCharge) ContractItem
        +restoreItem(TravelService, String, BigDecimal, int, ItemCharge) ContractItem
        +changeItemQuantity(ContractItem, int)
        +removeItem(ContractItem)
        +extrasAmount() BigDecimal
        +totalAmount() BigDecimal
        +getPeriod() TravelPeriod
    }
    class ContractItem {
        -Long id
        -String serviceName
        -BigDecimal agreedUnitPrice
        -int quantity
        -ItemCharge charge
        +subtotal() BigDecimal
        +isIncludedInPrice() boolean
    }
    class TravelPeriod {
        <<record>>
        LocalDate startDate
        LocalDate endDate
        +days() long
    }
    class HolidayType {
        <<enumeration>>
        ALL_INCLUSIVE
        CRUISE
        DYNAMIC_PACKAGE
        +displayName() String
        +placeLabel() String
    }
    class ItemCharge {
        <<enumeration>>
        INCLUDED
        EXTRA
        +displayName() String
    }

    TravelContract "0..*" --> "1" TravelAgency : agency
    TravelContract "0..*" --> "1" Person : client
    TravelContract "0..*" --> "0..*" Person : companions
    TravelContract "1" *-- "0..*" ContractItem : items
    ContractItem "0..*" --> "1" TravelService : service
    PriceListEntry "0..1" --> "1" TravelService : service
    TravelContract --> HolidayType
    TravelContract ..> TravelPeriod : getPeriod()
    ContractItem --> ItemCharge
    TravelContract ..> PriceListEntry : addItem() kopiuje cenę
```

`TravelAgency` i `TravelService` dziedziczą identyfikator, nazwę i metody `getName`, `rename` po klasie
`NamedEntity` (diagram dziedziczenia poniżej).

## Dziedziczenie i interfejsy

```mermaid
classDiagram
    class NamedEntity {
        <<abstract>>
        -Long id
        -String name
        +getId() Long
        +getName() String
        +rename(String)
        #nameLabel()* String
        #nameMaxLength()* int
    }
    class TravelAgency {
        #nameLabel() String
        #nameMaxLength() int
    }
    class TravelService {
        #nameLabel() String
        #nameMaxLength() int
    }
    NamedEntity <|-- TravelAgency
    NamedEntity <|-- TravelService

    class JpaRepository {
        <<interface>>
    }
    class TravelAgencyRepository {
        <<interface>>
    }
    class PersonRepository {
        <<interface>>
    }
    class TravelServiceRepository {
        <<interface>>
    }
    class PriceListEntryRepository {
        <<interface>>
    }
    class TravelContractRepository {
        <<interface>>
    }
    JpaRepository <|-- TravelAgencyRepository
    JpaRepository <|-- PersonRepository
    JpaRepository <|-- TravelServiceRepository
    JpaRepository <|-- PriceListEntryRepository
    JpaRepository <|-- TravelContractRepository

    class RuntimeException
    RuntimeException <|-- NotFoundException
    RuntimeException <|-- EntityInUseException
    RuntimeException <|-- CsvImportException
```

`TravelAgency` i `TravelService` dziedziczą po abstrakcyjnej klasie `NamedEntity` (`@MappedSuperclass`):
identyfikator, nazwę i metodę `rename` mają wspólne, a etykietę pola w komunikatach i limit długości podają
same (`nameLabel()`, `nameMaxLength()`). Każda encja ma własną tabelę; ograniczenia kolumny `name` ustawia
`@AttributeOverride` (biuro do 200 znaków, usługa do 150 znaków i unikalna), więc schemat bazy jest taki sam
jak przy osobnych polach.

Repozytoria są interfejsami rozszerzającymi `JpaRepository`; implementację tworzy Spring Data na podstawie
nazw metod (np. `existsByNumberIgnoreCase`) i adnotacji `@Query` lub `@EntityGraph`. Własne wyjątki
dziedziczą po `RuntimeException`, dzięki czemu przerywają transakcję i są obsługiwane w kontrolerach.

## Opis klas

### Model dziedziny

| Klasa | Odpowiedzialność | Powiązania |
|---|---|---|
| `NamedEntity` | Abstrakcyjna klasa bazowa encji opisanych nazwą: identyfikator, nazwa sprawdzana przed każdą zmianą, `rename`. | Dziedziczą po niej `TravelAgency` i `TravelService`. |
| `TravelAgency` | Biuro podróży: nazwa wymagana, do 200 znaków. | Jedno biuro zawiera wiele umów. |
| `Person` | Osoba: imię i nazwisko. Nie ma pola „rola”: to, czy osoba jest klientem, czy osobą towarzyszącą, wynika z jej powiązania z konkretną umową. | Klient umowy (`client`) lub osoba towarzysząca (`companions`). |
| `TravelService` | Usługa z katalogu, np. fitness, nocleg, wycieczka. Nazwa unikalna bez względu na wielkość liter. | Może mieć jedną pozycję cennika. Wskazywana przez pozycje umów. |
| `PriceListEntry` | Bieżąca cena jednostkowa usługi w PLN (`BigDecimal`, 2 miejsca po przecinku, bez wartości ujemnych). | Dokładnie jedna usługa; usługa ma najwyżej jedną cenę. |
| `TravelContract` | Umowa: unikalny numer, biuro, klient, typ wypoczynku, termin, miejsce (dla rejsu: port), cena bazowa. Zarządza uczestnikami i pozycjami oraz liczy należność. | Biuro, klient, osoby towarzyszące (wiele do wielu), pozycje (kompozycja). |
| `ContractItem` | Pozycja umowy: usługa, nazwa i cena uzgodniona w chwili wyboru, ilość (1–9999), sposób rozliczenia. Zmieniana tylko przez metody umowy. | Należy do jednej umowy, wskazuje usługę z katalogu. |
| `TravelPeriod` | Rekord terminu: data od i do (koniec nie wcześniej niż początek), liczba dni łącznie z dniem wyjazdu i powrotu. | Tworzony przez umowę z kolumn `start_date` i `end_date`. |
| `HolidayType` | Typ wypoczynku z polską nazwą i etykietą pola miejsca („Port rozpoczęcia rejsu” dla wycieczkowca). | Zapisywany w bazie jako nazwa wartości. |
| `ItemCharge` | Sposób rozliczenia pozycji: w cenie lub dodatkowo płatna. | Pole pozycji umowy. |

### Serwisy, kontrolery i elementy pomocnicze

| Klasa | Odpowiedzialność |
|---|---|
| `TravelAgencyService`, `PersonService`, `CatalogService` | CRUD biur, osób, usług i cennika. Usunięcie obiektu użytego w umowie kończy się `EntityInUseException` z numerami umów. `PersonService.findAll` sortuje osoby alfabetycznie z polskimi literami (`Collator`). |
| `ContractService` | Zawarcie, zmiana i usunięcie umowy w jednej transakcji. Sprawdza unikalność numeru (bez względu na wielkość liter) przed zmianą encji, ustala ceny nowych pozycji z cennika. |
| `ContractDraft` | Rekord z danymi umowy wskazującymi powiązane obiekty przez identyfikatory; pozycje bez cen (cenę ustala backend). |
| `CsvLayout` | Format pliku: kolumny, typy rekordów, format zapisu. |
| `CsvExportService` | Zapis wszystkich danych do CSV (UTF-8 z BOM). |
| `CsvDataReader` | Odczyt i pełna walidacja pliku bez dostępu do bazy; buduje obiekty dziedziny i ich powiązania. |
| `CsvImportService` | Podgląd importu (`preview`) i transakcyjne zastąpienie danych (`replaceAllData`). |
| `*Controller` | Strony aplikacji. Wzorzec POST → przekierowanie → GET z komunikatem (`FlashMessages`). |
| `ViewFormat` | Formatowanie w widokach: „2 500,00 zł”, „10.07.2027”, termin z liczbą dni (`period(TravelPeriod)` korzysta z `TravelPeriod.days()`). |
| `WebExceptionHandler` | Strona 404 dla nieistniejącego obiektu, komunikat dla zbyt dużego pliku. |
| `TextRules`, `MoneyRules` | Wspólne reguły tekstu (wymagany, przycięty, limit długości) i kwot (nieujemne, grosze, zakres `DECIMAL(12,2)`). |

## Zastosowane mechanizmy obiektowe

- **Hermetyzacja.** Encje nie mają publicznych setterów. Stan zmieniają metody o nazwach biznesowych
  (`rename`, `reschedule`, `changeParticipants`, `addItem`). Każda z nich sprawdza dane, zanim cokolwiek
  zmieni, więc błędne wywołanie zostawia obiekt bez zmian. Kolekcje są zwracane jako kopie tylko do odczytu.
- **Kompozycja.** Pozycje istnieją tylko w umowie (`cascade = ALL`, `orphanRemoval = true`). Konstruktory
  i `changeQuantity` w `ContractItem` są pakietowe, więc pozycję tworzy i zmienia wyłącznie `TravelContract`.
- **Typy wartości.** `TravelPeriod` (rekord) pilnuje poprawności terminu. Enumy z polami i metodami
  (`HolidayType.placeLabel()`) zastępują instrukcje warunkowe w widokach.
- **Dziedziczenie i polimorfizm.** `TravelAgency` i `TravelService` rozszerzają abstrakcyjną klasę
  `NamedEntity`; wspólna metoda `rename` wywołuje metody abstrakcyjne `nameLabel()` i `nameMaxLength()`,
  które każda podklasa implementuje po swojemu (metoda szablonowa). Repozytoria rozszerzają `JpaRepository`,
  a wyjątki dziedziczą po `RuntimeException`.
- **Wstrzykiwanie zależności.** Serwisy i kontrolery dostają zależności przez konstruktor.
- **Tożsamość encji.** Osoby i usługi są porównywane referencją albo identyfikatorem (prywatna metoda
  `TravelContract.sameEntity`), bez nadpisywania `equals` i `hashCode` w encjach, więc ta sama osoba wczytana z bazy jako osobny obiekt jest rozpoznana poprawnie,
  a dwie różne osoby o tym samym imieniu i nazwisku są rozróżniane.

## Źródło cen i należność

**Należność = cena bazowa + Σ (ilość × uzgodniona cena jednostkowa) dla pozycji dodatkowo płatnych.**

1. `TravelContract.addItem(PriceListEntry, ilość, rozliczenie)` kopiuje do nowej pozycji bieżącą cenę
   i nazwę usługi z cennika. Od tej chwili pozycja ma własną, uzgodnioną cenę (`agreedUnitPrice`).
2. Zmiana cennika (`CatalogService.setPrice`) zmienia tylko `PriceListEntry`; zawarte umowy zachowują
   swoje ceny.
3. Przy edycji umowy (`ContractService.update`) pozycja już zapisana zmienia tylko ilość i zachowuje cenę.
   Usługa dodana w edycji dostaje bieżącą cenę z cennika. **Zmiana sposobu rozliczenia** (np. z „w cenie”
   na „dodatkowo płatna”) oznacza nową pozycję po bieżącej cenie, bo para usługa i rozliczenie identyfikuje
   pozycję w umowie.
4. `ContractItem.subtotal()` zwraca 0,00 zł dla pozycji w cenie (jest widoczna na umowie, ale nie zwiększa
   kwoty) oraz ilość × cena dla pozycji płatnej. `TravelContract.totalAmount()` sumuje cenę bazową
   i pozycje płatne. Suma nie jest zapisywana w bazie, więc nie może się rozjechać z pozycjami.
5. Wszystkie kwoty to `BigDecimal` w PLN z dokładnością do grosza; baza przechowuje `DECIMAL(12,2)`.

Przykład z opisu projektu: baza 2400 zł + wycieczka w cenie + 2 × fitness po 50 zł = **2500,00 zł**
(`TravelContractTest.Amounts.exampleFromSpecificationCosts2500`). Po podwyżce fitnessu do 80 zł ta umowa nadal kosztuje 2500,00 zł
(`TravelContractTest.Amounts.catalogPriceRiseDoesNotChangeConcludedContract`).

## Transakcje i odczyt danych

- Serwisy mają `@Transactional(readOnly = true)` na poziomie klasy i `@Transactional` na operacjach
  zapisu. Błąd w dowolnym elemencie zapisu umowy wycofuje całą operację.
- `spring.jpa.open-in-view=false`: widoki dostają dane już wczytane. Umowa jest pobierana grafem encji
  (`@EntityGraph` z biurem, klientem, osobami towarzyszącymi, pozycjami i ich usługami) w jednym zapytaniu.
- Osoby towarzyszące i pozycje są zbiorami (`LinkedHashSet`) z `@OrderBy`, dlatego wczytanie obu kolekcji
  w jednym zapytaniu nie powtarza pozycji. Osoby towarzyszące po odczycie z bazy są w kolejności
  alfabetycznej (nazwisko, imię).
