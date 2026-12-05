# Instrukcja pokazu M1

Pokaz trwa około 10 minut i przechodzi przez scenariusz z planu M1: zawarcie umowy, naliczenie
należności, zmianę cennika i odtworzenie danych z CSV.

## Przygotowanie

1. Zacznij od pustej bazy: zatrzymaj aplikację i usuń katalog danych.

   ```powershell
   Remove-Item -Recurse -Force .\data
   ```

2. Uruchom aplikację i otwórz <http://localhost:8080>.

   ```powershell
   .\gradlew.bat bootRun
   ```

3. Otwórz w IntelliJ klasy `TravelContract`, `ContractItem` i test `TravelContractTest`, aby pokazać je
   w kroku 3.

## Scenariusz

### 1. Biuro i osoby

1. „Biura” → wpisz `Biuro Pod Żaglami` → „Dodaj biuro”.
   Dla pokazania walidacji kliknij najpierw „Dodaj biuro” z pustym polem: pojawi się komunikat
   „Pole „Nazwa biura” jest wymagane.”.
2. „Osoby” → dodaj `Anna Kowalska` (klientka) i `Jan Kowalski` (osoba towarzysząca).
   Zwróć uwagę, że osoba nie ma roli: rolę wyznacza umowa.

### 2. Usługi, cennik i umowa za 2500 zł

1. „Usługi i cennik” → dodaj `Fitness` i `Wycieczka do Gdańska`.
2. W kolumnie „Ustaw cenę” wpisz 50 dla Fitness i 150 dla wycieczki → „Zapisz cenę”.
3. „Umowy” → „Nowa umowa”:
   - numer `M1/001`, biuro, rodzaj „Wycieczkowiec” (etykieta pola miejsca zmienia się na
     „Port rozpoczęcia rejsu”), klient Anna Kowalska;
   - termin 10.07.2027–17.07.2027, port `Gdynia`, cena bazowa `2400`;
   - zaznacz Jana Kowalskiego jako osobę towarzyszącą;
   - Wycieczka do Gdańska: „W cenie” = 1; Fitness: „Dodatkowo płatna” = 2.
4. „Zawrzyj umowę”. Szczegóły pokazują rozbicie: cena bazowa 2 400,00 zł, fitness 2 × 50,00 zł = 100,00 zł,
   wycieczka „w cenie”, **należność razem 2 500,00 zł**.
5. Opcjonalnie: przed zapisem ustaw datę zakończenia wcześniejszą niż rozpoczęcia. Formularz wróci
   z komunikatem i wpisanymi danymi, a w bazie nic się nie zapisze.

### 3. Podwyżka cennika nie zmienia umowy

1. „Usługi i cennik” → ustaw cenę Fitness na 80 → „Zapisz cenę”.
2. Otwórz ponownie umowę M1/001: należność nadal wynosi **2 500,00 zł**, pozycja fitness ma cenę 50,00 zł.
3. „Edytuj”: wiersz Fitness pokazuje „cennik: 80,00 zł; dodatkowo na umowie: 50,00 zł”.
4. W IntelliJ pokaż:
   - `TravelContract.addItem`: kopiuje bieżącą cenę z `PriceListEntry` do nowej pozycji;
   - `ContractItem.agreedUnitPrice` i `subtotal()`: pozycja liczy kwotę z własnej ceny;
   - `TravelContract.totalAmount()`: cena bazowa + pozycje dodatkowo płatne;
   - test `TravelContractTest.Amounts.catalogPriceRiseDoesNotChangeConcludedContract`.

### 4. Druga umowa i zestawienie

1. Dodaj osobę `Piotr Nowak` i umowę `M1/002`: All Inclusive, klient Piotr Nowak, osoby towarzyszące
   Anna Kowalska i Jan Kowalski, cena bazowa 3000, Fitness „Dodatkowo płatna” = 1 (cena 80 zł).
2. „Umowy”: tabela pokazuje numer, rodzaj wypoczynku, klienta, osoby towarzyszące, termin, miejsce i kwotę
   (2 500,00 zł oraz 3 080,00 zł). Anna jest klientką pierwszej umowy i osobą towarzyszącą w drugiej.
3. „Biura” → „Usuń” przy biurze: aplikacja odmawia i podaje numery umów M1/001, M1/002.

### 5. Eksport i odtworzenie z CSV

1. „Import / eksport CSV” → „Pobierz plik CSV”. Otwórz plik: widać rekordy wszystkich rodzajów, cenę
   bieżącą 80.00 w rekordzie `PRICE` i cenę uzgodnioną 50.00 w rekordzie `ITEM`.
2. Usuń umowę M1/002 (szczegóły → „Usuń umowę”).
3. „Import / eksport CSV” → wybierz pobrany plik → „Sprawdź plik”. Strona pokazuje liczby rekordów;
   baza nie jest jeszcze zmieniona.
4. „Zastąp wszystkie dane”. Lista umów znów zawiera M1/001 (2 500,00 zł, fitness po 50 zł)
   i M1/002 (3 080,00 zł). Uczestnicy i ceny są takie jak przed eksportem.
5. Opcjonalnie: prześlij plik z samym nagłówkiem. Import zostanie zablokowany, bo usunąłby wszystkie dane.

## Testy do pokazania

```powershell
.\gradlew.bat clean test
```

Raport: `build/reports/tests/test/index.html`. Najważniejsze testy dla scenariusza:

| Krok pokazu | Test |
|---|---|
| 2500 zł | `TravelContractTest.Amounts.exampleFromSpecificationCosts2500`, `ContractServiceIntegrationTest.createdContractIsReadBackFromDatabaseWithParticipantsItemsAndTotal` |
| Podwyżka do 80 zł | `TravelContractTest.Amounts.catalogPriceRiseDoesNotChangeConcludedContract` |
| Wspólna osoba w dwóch umowach | `ContractServiceIntegrationTest.personSharedByTwoContractsListsBothNumbers` |
| Odtworzenie z CSV | `CsvImportIntegrationTest.exportedDataIsRestoredInEmptyDatabase` |
| Błędny plik nie zmienia danych | `CsvImportIntegrationTest.invalidFileLeavesPreviousDataUnchanged` |
