# Model bazy danych (M1 i M2)

Schemat tworzy Hibernate na podstawie encji JPA (`spring.jpa.hibernate.ddl-auto=update` w aplikacji,
`create-drop` w testach). Baza: H2, plik `./data/biuro-podrozy.mv.db` (testy: baza w pamięci).
Identyfikatory są nadawane przez bazę (`IDENTITY`).

## Diagram

```mermaid
erDiagram
    TRAVEL_AGENCY ||--o{ TRAVEL_CONTRACT : "zawiera (agency_id)"
    PERSON ||--o{ TRAVEL_CONTRACT : "podpisuje (client_id)"
    TRAVEL_CONTRACT ||--o{ CONTRACT_COMPANION : "osoby towarzyszące"
    PERSON ||--o{ CONTRACT_COMPANION : "towarzyszy"
    TRAVEL_CONTRACT ||--o{ CONTRACT_ITEM : "pozycje"
    TRAVEL_SERVICE ||--o{ CONTRACT_ITEM : "zamówiona usługa"
    TRAVEL_SERVICE ||--o| PRICE_LIST_ENTRY : "bieżąca cena"

    TRAVEL_AGENCY {
        BIGINT id PK
        VARCHAR_200 name "NOT NULL"
    }
    PERSON {
        BIGINT id PK
        VARCHAR_100 first_name "NOT NULL"
        VARCHAR_100 last_name "NOT NULL"
    }
    TRAVEL_SERVICE {
        BIGINT id PK
        VARCHAR_150 name UK "NOT NULL"
    }
    PRICE_LIST_ENTRY {
        BIGINT id PK
        BIGINT service_id FK,UK "NOT NULL"
        DECIMAL_12_2 unit_price "NOT NULL"
    }
    TRAVEL_CONTRACT {
        BIGINT id PK
        VARCHAR_50 contract_number UK "NOT NULL"
        BIGINT agency_id FK "NOT NULL"
        BIGINT client_id FK "NOT NULL"
        VARCHAR_30 holiday_type "NOT NULL"
        DATE start_date "NOT NULL"
        DATE end_date "NOT NULL, >= start_date"
        VARCHAR_150 place "NOT NULL"
        DECIMAL_12_2 base_price "NOT NULL, >= 0"
    }
    CONTRACT_COMPANION {
        BIGINT contract_id FK "UK razem z person_id"
        BIGINT person_id FK
    }
    CONTRACT_ITEM {
        BIGINT id PK
        BIGINT contract_id FK "NOT NULL"
        BIGINT service_id FK "NOT NULL"
        VARCHAR_150 service_name "NOT NULL"
        DECIMAL_12_2 agreed_unit_price "NOT NULL, >= 0"
        INT quantity "NOT NULL, 1-9999"
        VARCHAR_20 charge "INCLUDED albo EXTRA"
    }
```

## Tabele

| Tabela | Klucz główny | Klucze obce | Ograniczenia |
|---|---|---|---|
| `travel_agency` | `id` | — | `name` NOT NULL |
| `person` | `id` | — | `first_name`, `last_name` NOT NULL |
| `travel_service` | `id` | — | `name` NOT NULL, UNIQUE (dodatkowo aplikacja porównuje nazwy bez względu na wielkość liter) |
| `price_list_entry` | `id` | `service_id` → `travel_service.id` | `service_id` UNIQUE: najwyżej jedna bieżąca cena usługi |
| `travel_contract` | `id` | `agency_id` → `travel_agency.id`, `client_id` → `person.id` | `uk_travel_contract_number` na `contract_number`; `ck_travel_contract_dates`: `end_date >= start_date`; `ck_travel_contract_base_price`: `base_price >= 0` |
| `contract_companion` | — (tabela łącząca) | `contract_id` → `travel_contract.id`, `person_id` → `person.id` | `uk_contract_companion` na parze (`contract_id`, `person_id`) |
| `contract_item` | `id` | `contract_id` → `travel_contract.id`, `service_id` → `travel_service.id` | `ck_contract_item_quantity`: ilość od 1 do 9999; `ck_contract_item_price`: `agreed_unit_price >= 0` |

## Liczności relacji

| Relacja | Liczność | Opis |
|---|---|---|
| biuro – umowa | 1 : 0..* | Każda umowa ma dokładnie jedno biuro. |
| osoba (klient) – umowa | 1 : 0..* | Każda umowa ma dokładnie jednego klienta. |
| umowa – osoba towarzysząca | 0..* : 0..* | Tabela `contract_companion`. Brak wierszy oznacza wyjazd samego klienta. Ta sama osoba może być klientem jednej umowy i osobą towarzyszącą w innej. |
| umowa – pozycja | 1 : 0..* | Pozycje są usuwane razem z umową. |
| usługa – pozycja | 1 : 0..* | Pozycja wskazuje usługę z katalogu, ale przechowuje własną nazwę i cenę z chwili wyboru. |
| usługa – pozycja cennika | 1 : 0..1 | Usługa bez ceny jest w katalogu, ale nie można jej dodać do nowej umowy. |

## Reguły pilnowane w aplikacji

Część reguł wymaga znajomości kilku tabel, więc sprawdzają je model i serwisy (z testami):

- klient nie może być jednocześnie osobą towarzyszącą tej samej umowy;
- ta sama usługa z tym samym sposobem rozliczenia występuje w umowie najwyżej raz;
- numer umowy jest unikalny bez względu na wielkość liter (`existsByNumberIgnoreCase`); baza dodatkowo
  pilnuje dokładnej unikalności;
- biura, osoby ani usługi użytej w umowie nie można usunąć (komunikat podaje numery umów);
- należność nie jest zapisywana: liczy ją `TravelContract.totalAmount()` z ceny bazowej i pozycji.

## Typ wypoczynku i rozliczenie

Kolumny `holiday_type` i `charge` przechowują nazwy wartości enumów (`ALL_INCLUSIVE`, `CRUISE`,
`DYNAMIC_PACKAGE`; `INCLUDED`, `EXTRA`), a nie ich numery, więc zmiana kolejności w kodzie nie zmienia
znaczenia danych.

# Rozszerzenie M2

Zmiany w schemacie m2 są addytywne: dane z m1 pozostają poprawne (`ddl-auto=update` dodaje tabele i kolumny).
Kolumny dodane do istniejących tabel są opcjonalne (`category`, `provider_id`) albo mają wartość domyślną
(`passenger_wallet` = 0), więc baza z m1 otwiera się bez migracji ręcznej.

## Diagram zmian

```mermaid
erDiagram
    SERVICE_PROVIDER ||--o{ TRAVEL_SERVICE : "realizuje (provider_id)"
    TRAVEL_CONTRACT ||--o{ CONTRACT_PAYMENT : "wpłaty"

    SERVICE_PROVIDER {
        BIGINT id PK
        VARCHAR_150 name "NOT NULL"
        VARCHAR_30 provider_type "NOT NULL, nazwa enuma"
    }
    TRAVEL_SERVICE {
        VARCHAR_30 category "nullable, nazwa enuma ServiceCategory"
        BIGINT provider_id FK "nullable"
    }
    TRAVEL_CONTRACT {
        DECIMAL_12_2 passenger_wallet "NOT NULL, domyślnie 0"
    }
    CONTRACT_PAYMENT {
        BIGINT id PK
        BIGINT contract_id FK "NOT NULL"
        DECIMAL_12_2 amount "NOT NULL, > 0"
        DATE paid_on "NOT NULL"
        VARCHAR description "opcjonalny opis"
    }
```

## Nowe i zmienione tabele

| Tabela | Zmiana | Uwagi |
|---|---|---|
| `service_provider` | nowa | Wykonawca usług: nazwa (dziedziczona z `NamedEntity`) i rodzaj (`provider_type`). |
| `travel_service` | kolumny `category`, `provider_id` | Obie puste dla usługi z m1. Aplikacja wymaga kategorii i wykonawcy łącznie oraz zgodności rodzaju wykonawcy z kategorią. |
| `travel_contract` | kolumna `passenger_wallet` | Kwota portfela pasażera (wycieczkowiec); `@ColumnDefault("0")` pozwala dodać kolumnę do istniejących wierszy. |
| `contract_payment` | nowa | Wpłaty klienta; `ck_contract_payment_amount`: `amount > 0`. Umowy z wpłatami nie można usunąć. |

## Liczności relacji (m2)

| Relacja | Liczność | Opis |
|---|---|---|
| wykonawca – usługa | 1 : 0..* | Wykonawcy z przypisanymi usługami nie można usunąć ani zmienić jego rodzaju na niezgodny z kategoriami usług. |
| umowa – wpłata | 1 : 0..* | Saldo = należność − suma wpłat; ujemne saldo to nadpłata. |

## Reguły pilnowane w aplikacji (m2)

- reguły oferty (tabela opcji z zadania) są w jednym miejscu: `OfferRules` w pakiecie `contract`;
  sprawdza je `TravelContract.addItem` przy dodaniu pozycji i `TravelContract.checkOffer()` przy zapisie umowy;
- portfel pasażera pokrywa pozycje dodatkowo płatne; nadwyżkę ponad portfel (`surcharge`) płaci klient,
  a należność = cena bazowa + dopłata. Wartości te nie są zapisywane, tylko liczone;
- status rozliczenia (`PaymentStatus`: nieopłacona, częściowo, opłacona, nadpłata) wynika z salda;
- widoczność i uprawnienia (`access`) nie mają tabel: wybrany użytkownik jest przechowywany w sesji HTTP.
