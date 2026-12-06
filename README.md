# Biuro Podróży

Aplikacja do obsługi biura podróży realizowana w ramach przedmiotu Technologie obiektowe (AGH).
Biuro oferuje trzy formy wypoczynku: All Inclusive, Wycieczkowiec i Dynamiczne pakietowanie.
Aplikacja przechowuje biura, klientów i osoby towarzyszące, katalog usług z cennikiem oraz umowy
z naliczaną należnością.

## Zakres M1

- CRUD biur podróży, osób (klientów i osób towarzyszących), usług, cennika i umów.
- Umowa: unikalny numer, biuro, klient, osoby towarzyszące, typ wypoczynku (All Inclusive, Wycieczkowiec,
  Dynamiczne pakietowanie), termin, miejsce (dla wycieczkowca port rozpoczęcia rejsu), cena bazowa
  i pozycje usług w cenie lub dodatkowo płatnych.
- Należność: cena bazowa + suma pozycji dodatkowo płatnych, liczona w `BigDecimal` w PLN.
- Zestawienie umów: numer, typ wypoczynku, klient, osoby towarzyszące, termin, miejsce i kwota;
  szczegóły umowy z rozbiciem należności.
- Eksport wszystkich danych do jednego pliku CSV i ich odtworzenie z pliku.

## Gałąź m1

Gałąź `m1` służy do przygotowania pierwszego działającego prototypu biura podróży: modelu danych,
CRUD, umów z naliczaniem należności, wymiany CSV i widoku wyników.

## Technologie

| Element | Wersja / opis |
|---|---|
| Java | 21 (toolchain Gradle) |
| Spring Boot | 4.1 (Spring MVC, Spring Data JPA, Bean Validation, Thymeleaf) |
| Gradle | 9.x przez Gradle Wrapper (`gradlew`, `gradlew.bat`), bez globalnej instalacji |
| Baza danych | H2 w trybie plikowym (aplikacja) i w pamięci (testy) |
| CSV | Apache Commons CSV |
| Widoki | Thymeleaf, zwykłe formularze i tabele (frontend nie jest oceniany) |
| Testy | JUnit 5, AssertJ, Spring Boot Test, MockMvc |

## Wymagania

- JDK 17 lub nowszy do uruchomienia Gradle (zmienna `JAVA_HOME` lub JDK wybrany w IntelliJ).
- JDK 21 do kompilacji. Jeśli go brak, Gradle pobierze go automatycznie (wtyczka foojay w `settings.gradle`).
- Dostęp do internetu przy pierwszym budowaniu (pobranie Gradle i zależności).

## Otwarcie w IntelliJ IDEA

1. `File → Open…` i wskaż katalog repozytorium (plik `build.gradle`).
2. Wybierz „Open as Project” i poczekaj na import Gradle.
3. W `Settings → Build, Execution, Deployment → Build Tools → Gradle` jako Gradle JVM ustaw JDK 17+.
4. Uruchom klasę `pl.agh.to.biuropodrozy.BiuroPodrozyApplication` lub zadanie Gradle `bootRun`.

## Uruchomienie z linii poleceń

Windows (PowerShell):

```powershell
.\gradlew.bat clean test
.\gradlew.bat bootRun
```

Linux / macOS:

```bash
./gradlew clean test
./gradlew bootRun
```

Aplikacja działa pod adresem <http://localhost:8080>.

## Baza danych

- Aplikacja zapisuje dane w pliku `./data/biuro-podrozy.mv.db` (katalog roboczy = katalog repozytorium).
  Katalog `data/` jest pomijany przez Git. Usunięcie go daje pustą bazę przy następnym starcie.
- Podgląd bazy: <http://localhost:8080/h2-console>, JDBC URL `jdbc:h2:file:./data/biuro-podrozy`,
  użytkownik `sa`, puste hasło.
- Testy używają osobnej bazy w pamięci (`src/test/resources/application.properties`)
  i nie zmieniają danych aplikacji.

## Struktura projektu

Kod jest pogrupowany według funkcji w pakiecie `pl.agh.to.biuropodrozy`:

| Pakiet | Zakres |
|---|---|
| `agency` | biura podróży |
| `person` | klienci i osoby towarzyszące |
| `catalog` | usługi i cennik |
| `contract` | umowy, uczestnicy, pozycje i należność |
| `csv` | eksport i import wszystkich danych |
| `common` | elementy wspólne modelu: klasa bazowa `NamedEntity` biura i usługi, reguły tekstu i kwot, wyjątki |
| `web` | wspólne elementy widoków: formatowanie kwot i dat, komunikaty, strona 404 |

Szablony stron są w `src/main/resources/templates`, style w `src/main/resources/static/css`.
Testy leżą w tych samych pakietach w `src/test/java`.

## Zasady biznesowe

- **Rola osoby wynika z umowy.** Osoba nie ma pola „rola”: ta sama osoba może podpisać jedną umowę
  i towarzyszyć klientowi w innej. Klient nie może być jednocześnie osobą towarzyszącą tej samej umowy.
  Brak osób towarzyszących oznacza wyjazd samego klienta.
- **Numer umowy** jest unikalny bez względu na wielkość liter: `m1/001` i `M1/001` to ten sam numer.
- **Cena z chwili wyboru.** Nowa pozycja umowy kopiuje bieżącą cenę i nazwę usługi z cennika.
  Późniejsza zmiana cennika nie zmienia zawartych umów. Do umowy można dodać tylko usługę z ceną.
- **Edycja pozycji.** Pozycja już zapisana zmienia tylko ilość i zachowuje uzgodnioną cenę.
  Zmiana sposobu rozliczenia (np. z „w cenie” na „dodatkowo płatna”) tworzy nową pozycję po bieżącej
  cenie z cennika. Ta sama usługa z tym samym rozliczeniem występuje w umowie najwyżej raz.
- **Należność** = cena bazowa + Σ (ilość × uzgodniona cena) pozycji dodatkowo płatnych. Pozycja w cenie
  jest widoczna na umowie, ale dodaje 0 zł. Suma nie jest zapisywana w bazie.
- **Kolejność.** Osoby na liście są w kolejności alfabetycznej z polskimi literami. Osoby towarzyszące
  w umowie są po odczycie z bazy uporządkowane według nazwiska i imienia.
- **Usuwanie.** Biura, osoby ani usługi użytej w umowie nie można usunąć; komunikat podaje numery umów.
  Usunięcie umowy usuwa jej pozycje i powiązania z osobami, a biuro, osoby i usługi zostają.

## Import i eksport CSV

Strona „Import / eksport CSV” (<http://localhost:8080/csv>):

- **Eksport** zapisuje wszystkie dane do jednego pliku UTF-8 z BOM (wspólny nagłówek, kolumna `record_type`).
- **Import zastępuje wszystkie dane** danymi z pliku. Po wybraniu pliku aplikacja sprawdza go w całości
  i pokazuje liczbę rekordów, nie zmieniając bazy. Dane są zastępowane dopiero po potwierdzeniu,
  w jednej transakcji. Plik z błędami pokazuje listę błędów z numerami wierszy i zostawia dane bez zmian.
  Plik z samym nagłówkiem jest odrzucany. Ponowny import tego samego pliku daje ten sam stan.

Pełny opis formatu z przykładem: [docs/format-csv.md](docs/format-csv.md).

## Testy

`.\gradlew.bat clean test` uruchamia 173 testy (78 jednostkowych, 59 integracyjnych, 36 kontrolerów):

- testy jednostkowe modelu bez Springa (np. `TravelContractTest`, przykład 2400 zł + 2 × 50 zł = 2500 zł);
- testy integracyjne serwisów z bazą H2 w pamięci (zapis, ponowny odczyt, transakcje, CSV);
- testy kontrolerów MockMvc (poprawny i błędny formularz, polskie znaki w CSV).

Raport HTML: `build/reports/tests/test/index.html`.

## Dokumentacja

| Dokument | Zawartość |
|---|---|
| [docs/architektura.md](docs/architektura.md) | Warstwy, diagram klas, dziedziczenie, opis klas, mechanizmy obiektowe, źródło cen i należność |
| [docs/model-danych.md](docs/model-danych.md) | Diagram bazy, tabele, klucze, liczności i ograniczenia |
| [docs/format-csv.md](docs/format-csv.md) | Format pliku, rodzaje rekordów, przykład, walidacja i zasada importu |
| [docs/mapa-funkcji.md](docs/mapa-funkcji.md) | Wymaganie → klasa i metoda → test |
| [docs/pokaz.md](docs/pokaz.md) | Scenariusz pokazu krok po kroku |
| [docs/prezentacja](docs/prezentacja) | Prezentacja M1 w formacie `.ppt` |
| [docs/zrzuty](docs/zrzuty) | Zrzuty ekranu działającej aplikacji |
