# Instrukcja pokazu M2

Pokaz trwa około 12 minut i przechodzi przez nowe funkcje m2 na gotowych danych z pliku
[przyklad-m2.csv](przyklad-m2.csv): wykonawców, reguły oferty, portfel pasażera, zamawianie usług,
księgowość i różne prawa dostępu.

## Przygotowanie

1. Zacznij od pustej bazy i uruchom aplikację (jak w [pokaz.md](pokaz.md)).

   ```powershell
   Remove-Item -Recurse -Force .\data
   .\gradlew.bat bootRun
   ```

2. „Import / eksport CSV” → wybierz `docs/przyklad-m2.csv` → „Sprawdź plik”. Podsumowanie pokaże:
   2 biura, 6 osób, 8 wykonawców, 14 usług, 14 pozycji cennika, 4 umowy, 3 osoby towarzyszące,
   27 pozycji umów i 5 wpłat. Kliknij „Zastąp wszystkie dane”.

## Scenariusz

### 1. Wykonawcy i kategorie usług

1. „Wykonawcy”: osiem firm (LOT, hotel, statek, restauracja, SPA, Egipt Tours, ubezpieczyciel, wypożyczalnia).
2. „Usługi i cennik”: każda usługa ma kategorię i wykonawcę właściwego rodzaju (np. Fitness → SPA Harmonia).
   Spróbuj zmienić wykonawcę Fitnessu na linię lotniczą: aplikacja odrzuci niezgodny rodzaj.
3. „Transfer z lotniska” to usługa z m1 bez kategorii: nadal działa i nie podlega regułom.

### 2. Reguły oferty (tabela z zadania)

1. „Umowy” → M2/001 (All Inclusive): fitness i drinki są w cenie, masaż i wycieczka do Luksoru są dodatkowo płatne.
2. „Nowa umowa” → wybierz rodzaj „Dynamiczne pakietowanie”: formularz pokazuje przy usługach, co jest
   dostępne („W cenie”, „Płatne”, „Można zamówić” albo „Niedostępne”), a zapis bez żadnej usługi jest odrzucany.
3. Rodzaj „Wycieczkowiec”: pole „Portfel pasażera” (podpowiedź 1000 zł); w innych formach pola nie ma.

### 3. Portfel pasażera i zamówienie usługi

1. Umowa M2/002 (rejs): portfel 1000 zł, usługi płatne za 1120 zł, więc klient dopłaca 120 zł,
   a należność wynosi 4800 zł + 120 zł = 4920 zł.
2. W panelu „Zamów usługę dodatkową” dodaj np. masaż: portfel jest już wykorzystany, więc cała kwota
   zwiększa dopłatę i należność. Anulowanie zamówienia przywraca poprzednią kwotę.
3. Pokaż limit w cenie: na rejsie 2 przekąski i 3 drinki dziennie na osobę. Dla 2 osób i 8 dni to 32 i 48 sztuk;
   zwiększenie ilości przekąsek w cenie ponad 32 jest odrzucane z wyjaśnieniem.

### 4. Księgowość

1. W nagłówku wybierz użytkownika „Księgowość”.
2. „Księgowość”: zestawienie czterech umów ze statusami (M2/001 opłacona, M2/002 i M2/003 częściowo,
   M2/004 nieopłacona) i sumami: należność 19 480 zł, wpłacono 11 800 zł, do zapłaty 7 680 zł.
3. Wejdź w M2/004 i zaksięguj wpłatę; status i sumy zmieniają się od razu.
4. Księgowość nie ma dostępu do katalogu, osób ani importu, a umów nie może zmieniać (strona 403).

### 5. Lista zamówień wykonawcy

1. Wybierz użytkownika „Wykonawca: Polskie Linie Lotnicze LOT”.
2. Widać tylko własną listę „kto – co – kiedy”: loty z umów M2/001 i M2/003, bez cen i kwot.
3. „Hotel Aqua Resort” to wykonawca związany z obiektem: widzi tylko zamówienia z dynamicznego pakietowania
   (M2/003), a „Egipt Tours” — wycieczki ze wszystkich trzech umów.
4. Próba wejścia na listę innego wykonawcy lub na `/contracts` kończy się odmową.

### 6. Powrót do biura

Wybierz „Biuro”: pełny dostęp jak w m1, bez rejestracji wpłat (to zadanie księgowości).
Eksport CSV zawiera teraz wykonawców, kategorie, portfel i wpłaty, a import odtwarza ten sam stan.

## Pliki warte otwarcia w IntelliJ

- `OfferRules` i `TravelContract.checkOffer` — reguły oferty w jednym miejscu;
- `TravelContract.walletUsed` i `surcharge` — portfel pasażera;
- `AccessPolicy` — wszystkie prawa dostępu w jednej klasie z testem `AccessPolicyTest`;
- `ProviderOrderService` — lista zamówień wykonawcy.
