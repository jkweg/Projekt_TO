# Biuro Podróży

Aplikacja do obsługi biura podróży realizowana w ramach przedmiotu Technologie obiektowe (AGH).
Biuro oferuje trzy formy wypoczynku: All Inclusive, Wycieczkowiec i Dynamiczne pakietowanie.
Aplikacja przechowuje biura, klientów i osoby towarzyszące, katalog usług z cennikiem oraz umowy
z naliczaną należnością.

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
| Testy | JUnit 5, AssertJ, Spring Boot Test |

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
