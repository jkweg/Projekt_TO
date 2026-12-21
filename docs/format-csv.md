# Format pliku CSV i zasady importu

Eksport i import obejmują wszystkie dane: biura, osoby, wykonawców usług, usługi z kategoriami, cennik,
umowy (z portfelem pasażera), osoby towarzyszące, pozycje umów i wpłaty. Format opisuje klasa `CsvLayout`, zapis wykonuje `CsvExportService`, a odczyt
z walidacją `CsvDataReader` (biblioteka Apache Commons CSV).

## Budowa pliku

- Kodowanie UTF-8 z BOM na początku (arkusz kalkulacyjny poprawnie pokazuje polskie znaki).
  Import przyjmuje plik z BOM i bez BOM; plik w innym kodowaniu (np. Windows-1250) jest odrzucany.
- Separator: przecinek. Wartość zawierająca przecinek, cudzysłów lub znak nowej linii jest w cudzysłowach,
  a cudzysłów w wartości jest podwojony. Koniec wiersza: CRLF.
- Pierwszy wiersz to wspólny nagłówek z 28 kolumnami (w m2 doszło siedem kolumn na końcu; plik w starszym
  formacie m1, z 21 kolumnami, nadal jest przyjmowany). Każdy wiersz danych ma kolumnę `record_type`
  i wypełnia tylko kolumny swojego rodzaju; pozostałe są puste.
- Kwoty: liczba z kropką i dwoma miejscami po przecinku (`2400.00`). Daty: `rrrr-mm-dd`.
  Typ wypoczynku i rozliczenie: nazwy wartości (`CRUISE`, `EXTRA`).
- Identyfikatory w pliku łączą rekordy ze sobą. Po imporcie baza nadaje nowe identyfikatory;
  zachowane są dane i powiązania, a nie techniczne numery.

Nagłówek (kolumny od `provider_id` dodano w m2):

```text
record_type,id,name,first_name,last_name,service_id,unit_price,contract_number,agency_id,client_id,holiday_type,start_date,end_date,place,base_price,contract_id,person_id,service_name,agreed_unit_price,quantity,charge,provider_id,provider_type,category,passenger_wallet,amount,paid_on,description
```

## Rodzaje rekordów

| `record_type` | Wypełniane kolumny | Znaczenie |
|---|---|---|
| `AGENCY` | `id`, `name` | Biuro podróży. |
| `PERSON` | `id`, `first_name`, `last_name` | Osoba (klient lub osoba towarzysząca). |
| `PROVIDER` (m2) | `id`, `name`, `provider_type` | Wykonawca usług (`AIRLINE`, `HOTEL_OR_SHIP`, `RESTAURANT`, `SPA`, `LOCAL_TOURS`, `INSURER`, `SHIP`, `CAR_RENTAL`). |
| `SERVICE` | `id`, `name`; opcjonalnie `category`, `provider_id` (m2) | Usługa z katalogu. Kategoria i wykonawca występują razem albo wcale (usługa z m1 bez kategorii). |
| `PRICE` | `id`, `service_id`, `unit_price` | Bieżąca cena usługi w cenniku. |
| `CONTRACT` | `id`, `contract_number`, `agency_id`, `client_id`, `holiday_type`, `start_date`, `end_date`, `place`, `base_price`; opcjonalnie `passenger_wallet` (m2) | Umowa. Pusty portfel oznacza 0 zł. |
| `COMPANION` | `contract_id`, `person_id` | Osoba towarzysząca w umowie. |
| `ITEM` | `id`, `contract_id`, `service_id`, `service_name`, `agreed_unit_price`, `quantity`, `charge` | Pozycja umowy z nazwą i ceną z chwili wyboru. |
| `PAYMENT` (m2) | `id`, `contract_id`, `amount`, `paid_on`; opcjonalnie `description` | Wpłata klienta zaksięgowana na umowie. |

Rekordy są zapisywane w kolejności `AGENCY`, `PERSON`, `PROVIDER`, `SERVICE`, `PRICE`, `CONTRACT`,
`COMPANION`, `ITEM`, `PAYMENT`: obiekt wskazywany jest przed obiektem, który go wskazuje.

Cena bieżąca (`unit_price` w `PRICE`) i cena uzgodniona w umowie (`agreed_unit_price` w `ITEM`) są
w osobnych kolumnach, dlatego po imporcie umowa zachowuje cenę historyczną, nawet jeśli cennik się zmienił.

## Przykład

Eksport stanu z pokazu: rejs M1/001 z cenami sprzed podwyżki fitnessu i umowa M1/002 zawarta po podwyżce.

```text
record_type,id,name,first_name,last_name,service_id,unit_price,contract_number,agency_id,client_id,holiday_type,start_date,end_date,place,base_price,contract_id,person_id,service_name,agreed_unit_price,quantity,charge
AGENCY,2,"Biuro „Pod Żaglami”, Gdańsk",,,,,,,,,,,,,,,,,,
PERSON,5,,Anna,Kowalska,,,,,,,,,,,,,,,,
PERSON,6,,Jan,Kowalski,,,,,,,,,,,,,,,,
PERSON,7,,Piotr,Nowak,,,,,,,,,,,,,,,,
PERSON,8,,Łucja,Żółkiewska,,,,,,,,,,,,,,,,
SERVICE,4,Wycieczka do Gdańska,,,,,,,,,,,,,,,,,,
SERVICE,5,Fitness,,,,,,,,,,,,,,,,,,
SERVICE,6,Nocleg w porcie,,,,,,,,,,,,,,,,,,
PRICE,3,,,,5,80.00,,,,,,,,,,,,,,
PRICE,4,,,,4,150.00,,,,,,,,,,,,,,
CONTRACT,3,,,,,,M1/001,2,5,CRUISE,2027-07-10,2027-07-17,Gdynia,2400.00,,,,,,
COMPANION,,,,,,,,,,,,,,,3,6,,,,
ITEM,4,,,,5,,,,,,,,,,3,,Fitness,50.00,2,EXTRA
ITEM,5,,,,4,,,,,,,,,,3,,Wycieczka do Gdańska,150.00,1,INCLUDED
CONTRACT,4,,,,,,M1/002,2,7,ALL_INCLUSIVE,2027-08-01,2027-08-08,Hurghada,3000.00,,,,,,
COMPANION,,,,,,,,,,,,,,,4,5,,,,
COMPANION,,,,,,,,,,,,,,,4,6,,,,
ITEM,6,,,,5,,,,,,,,,,4,,Fitness,80.00,1,EXTRA
```

Pełny zestaw w formacie m2 (wykonawcy, kategorie, portfel pasażera, wpłaty) jest w pliku
[przyklad-m2.csv](przyklad-m2.csv): cztery umowy w trzech formach wypoczynku, osiem wykonawców
i pięć wpłat. Import tego pliku to najszybsza droga do danych na pokaz.

Usługa „Nocleg w porcie” nie ma ceny, a Łucja Żółkiewska nie występuje w żadnej umowie: plik zawiera
także obiekty bez powiązań. Fitness kosztuje teraz 80 zł, ale pozycja umowy M1/001 ma 50 zł,
więc należność tej umowy po imporcie nadal wynosi 2500,00 zł.

## Walidacja pliku

`CsvDataReader.read` sprawdza cały plik, zanim cokolwiek trafi do bazy:

- nagłówek, liczbę kolumn w każdym wierszu i zamknięcie cudzysłowów;
- rodzaj rekordu, wymagane kolumny, liczby, kwoty (bez ujemnych i ułamków grosza), daty i wartości enumów;
- duplikaty identyfikatorów, nazw usług, numerów umów (bez względu na wielkość liter) i więcej niż jedną
  cenę dla usługi;
- istnienie wskazanych biur, osób, usług i umów;
- reguły modelu: termin, klient nie jest osobą towarzyszącą, ilość od 1 do 9999, brak powtórzonej pozycji;
- reguły m2: rodzaj wykonawcy zgodny z kategorią usługi, kategoria i wykonawca podane razem, unikalna nazwa
  wykonawcy, dodatnia kwota i poprawna data wpłaty;
- oferta formy wypoczynku (m2): po wczytaniu pozycji każda umowa przechodzi `TravelContract.checkOffer()`,
  czyli tę samą kontrolę co zawarcie umowy w aplikacji (usługa dostępna w danej formie, limity przekąsek
  i drinków w cenie, portfel tylko na wycieczkowcu, dynamiczny pakiet z co najmniej jedną usługą).
  Błąd jest zgłaszany przy wierszu `CONTRACT`.

Kolejność rekordów w pliku nie ma znaczenia, a puste wiersze są pomijane. Każdy błąd zawiera numer wiersza
pliku, rodzaj rekordu i przyczynę, np. `Wiersz 4 (PERSON): brak wartości w kolumnie „last_name”.`
Raport pokazuje najwyżej 50 błędów.

## Zasada importu: zastąpienie wszystkich danych (od m1)

1. Użytkownik wybiera plik na stronie „Import / eksport CSV” i klika „Sprawdź plik”.
2. `CsvImportService.preview` sprawdza plik bez zmian w bazie. Przy błędach strona pokazuje ich listę,
   a dane zostają bez zmian.
3. Dla poprawnego pliku strona pokazuje liczbę rekordów każdego rodzaju i ostrzeżenie, że potwierdzenie
   usunie obecne dane.
4. Po kliknięciu „Zastąp wszystkie dane” `CsvImportService.replaceAllData` w **jednej transakcji** sprawdza
   plik ponownie, usuwa obecne dane i zapisuje dane z pliku. Błąd zapisu wycofuje całą operację.
5. Plik bez żadnego rekordu (sam nagłówek) jest odrzucany, bo jego import usunąłby wszystkie dane.
6. Ponowny import tego samego pliku daje ten sam stan.

Odtworzenie stanu sprawdza test `CsvImportIntegrationTest.exportedDataIsRestoredInEmptyDatabase`:
porównuje dane biznesowe, powiązania i kwoty przed eksportem i po imporcie do pustej bazy.

Odtworzenie danych m2 (wykonawcy, kategorie, portfel i wpłaty) sprawdza `CsvM2IntegrationTest`,
a poprawność pliku `przyklad-m2.csv` — `SampleDataIntegrationTest`. Odczyt i walidację nowych rekordów
pokrywa `CsvDataReaderTest`, w tym przyjęcie pliku w formacie m1.
