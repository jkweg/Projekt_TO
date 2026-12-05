# Format pliku CSV i zasady importu

Eksport i import obejmują wszystkie dane: biura, osoby, usługi, cennik, umowy, osoby towarzyszące
i pozycje umów. Format opisuje klasa `CsvLayout`, zapis wykonuje `CsvExportService`, a odczyt
z walidacją `CsvDataReader` (biblioteka Apache Commons CSV).

## Budowa pliku

- Kodowanie UTF-8 z BOM na początku (arkusz kalkulacyjny poprawnie pokazuje polskie znaki).
  Import przyjmuje plik z BOM i bez BOM; plik w innym kodowaniu (np. Windows-1250) jest odrzucany.
- Separator: przecinek. Wartość zawierająca przecinek, cudzysłów lub znak nowej linii jest w cudzysłowach,
  a cudzysłów w wartości jest podwojony. Koniec wiersza: CRLF.
- Pierwszy wiersz to wspólny nagłówek z 21 kolumnami. Każdy wiersz danych ma kolumnę `record_type`
  i wypełnia tylko kolumny swojego rodzaju; pozostałe są puste.
- Kwoty: liczba z kropką i dwoma miejscami po przecinku (`2400.00`). Daty: `rrrr-mm-dd`.
  Typ wypoczynku i rozliczenie: nazwy wartości (`CRUISE`, `EXTRA`).
- Identyfikatory w pliku łączą rekordy ze sobą. Po imporcie baza nadaje nowe identyfikatory;
  zachowane są dane i powiązania, a nie techniczne numery.

Nagłówek:

```text
record_type,id,name,first_name,last_name,service_id,unit_price,contract_number,agency_id,client_id,holiday_type,start_date,end_date,place,base_price,contract_id,person_id,service_name,agreed_unit_price,quantity,charge
```

## Rodzaje rekordów

| `record_type` | Wypełniane kolumny | Znaczenie |
|---|---|---|
| `AGENCY` | `id`, `name` | Biuro podróży. |
| `PERSON` | `id`, `first_name`, `last_name` | Osoba (klient lub osoba towarzysząca). |
| `SERVICE` | `id`, `name` | Usługa z katalogu. |
| `PRICE` | `id`, `service_id`, `unit_price` | Bieżąca cena usługi w cenniku. |
| `CONTRACT` | `id`, `contract_number`, `agency_id`, `client_id`, `holiday_type`, `start_date`, `end_date`, `place`, `base_price` | Umowa. |
| `COMPANION` | `contract_id`, `person_id` | Osoba towarzysząca w umowie. |
| `ITEM` | `id`, `contract_id`, `service_id`, `service_name`, `agreed_unit_price`, `quantity`, `charge` | Pozycja umowy z nazwą i ceną z chwili wyboru. |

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
- reguły modelu: termin, klient nie jest osobą towarzyszącą, ilość od 1 do 9999, brak powtórzonej pozycji.

Kolejność rekordów w pliku nie ma znaczenia, a puste wiersze są pomijane. Każdy błąd zawiera numer wiersza
pliku, rodzaj rekordu i przyczynę, np. `Wiersz 4 (PERSON): brak wartości w kolumnie „last_name”.`
Raport pokazuje najwyżej 50 błędów.

## Zasada importu w M1: zastąpienie wszystkich danych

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
