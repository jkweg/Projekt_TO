# Mapa funkcji M1

Wymaganie z opisu kamienia milowego → klasa i metoda, która je realizuje → test, który to sprawdza.
Testy uruchamia `.\gradlew.bat clean test` (173 testy: 78 jednostkowych, 59 integracyjnych, 36 kontrolerów). Testy jednostkowe modelu działają bez Springa;
testy integracyjne i kontrolerów używają bazy H2 w pamięci.

## Model obiektowy i bazodanowy

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Kompletny model biur, osób, usług, cennika i umów | Encje `TravelAgency`, `Person`, `TravelService`, `PriceListEntry`, `TravelContract`, `ContractItem`; enumy `HolidayType`, `ItemCharge`; rekord `TravelPeriod` | `TravelAgencyTest`, `PersonTest`, `CatalogModelTest`, `TravelContractTest`, `TravelPeriodAndHolidayTypeTest` |
| Ograniczenia bazy (unikalny numer, ilość, ceny, daty) | Adnotacje `@UniqueConstraint`, `@CheckConstraint` w `TravelContract` i `ContractItem` | `ContractServiceIntegrationTest.databaseItselfEnforcesUniqueContractNumber`, `databaseChecksQuantityAndPricesAndDoesNotStoreTotal` |
| Kwoty w PLN z dokładnością do grosza | `MoneyRules.requireNonNegativeAmount` | `MoneyRulesTest` (6 testów) |
| Wspólna nazwa biura i usługi przy osobnych ograniczeniach tabel | `NamedEntity` (`@MappedSuperclass`, `rename`, `nameLabel`, `nameMaxLength`); `@AttributeOverride` w `TravelAgency` i `TravelService` | `NamedEntitySchemaIntegrationTest.agencyNameIsRequiredUpTo200CharactersAndMayRepeat`, `serviceNameIsRequiredUpTo150CharactersAndUnique`, `TravelAgencyTest`, `CatalogModelTest` |
| Mapowanie pozycji bez możliwości zmiany ceny z zewnątrz | `ContractItem` (konstruktory pakietowe, brak setterów) | `ContractItemMappingTest` (4 testy) |

## CRUD

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Biura podróży | `TravelAgencyService.create`, `rename`, `delete`, `findAll`; `TravelAgencyController` | `TravelAgencyServiceIntegrationTest`, `TravelAgencyControllerTest.validFormCreatesAgencyAndRedirectsToList`, `blankNameShowsFormAgainWithMessageAndSavesNothing` |
| Klienci i osoby towarzyszące | `PersonService.create`, `changeName`, `delete`, `findAll` (sortowanie `Collator` pl-PL); `PersonController` | `PersonServiceIntegrationTest.polishLettersAreSortedAlphabeticallyNotByCharacterCode`, `PersonControllerTest.validFormCreatesPersonWithPolishCharacters`, `missingLastNameShowsFormAgainAndKeepsTypedFirstName` |
| Usługi | `CatalogService.createService`, `renameService`, `deleteService`; `CatalogController` | `CatalogServiceIntegrationTest.rejectsDuplicateServiceNameIgnoringCaseAndSpaces`, `deletingServiceAlsoDeletesItsPrice`, `CatalogControllerTest.duplicateServiceNameShowsFormAgain` |
| Cennik | `CatalogService.setPrice`, `removePrice`, `findPriceList`; `CatalogController.setPrice` | `CatalogServiceIntegrationTest.changingPriceUpdatesTheSingleEntryOfService`, `negativePriceIsRejectedAndPreviousPriceStays`, `CatalogControllerTest.priceThatIsNotANumberIsRejectedWithReadableMessage` |
| Umowy: zawarcie, zmiana, usunięcie | `ContractService.create`, `update`, `delete`; `ContractController`; `ContractForm.toDraft` | `ContractServiceIntegrationTest.createdContractIsReadBackFromDatabaseWithParticipantsItemsAndTotal`, `editRemovesItemsAndCompanionsOmittedFromForm`, `deletingContractRemovesItemsAndParticipantLinksButKeepsPeopleServicesAndAgency`, `ContractControllerTest.validFormCreatesContractAndRedirectsToDetails` |
| Unikalny numer umowy z czytelnym błędem | `ContractService.create` i `update` (`existsByNumberIgnoreCase`) | `ContractServiceIntegrationTest.duplicateNumberIsRejectedWithReadableMessage` |
| Blokada usunięcia obiektu użytego w umowie | `TravelAgencyService.delete`, `PersonService.delete`, `CatalogService.deleteService` → `EntityInUseException` | `ContractServiceIntegrationTest.agencyPeopleAndServiceUsedByContractCannotBeDeleted`, `TravelAgencyControllerTest.agencyWithContractIsNotDeletedAndUserSeesContractNumbers` |
| Zapis umowy w jednej transakcji | `@Transactional` w `ContractService` | `ContractServiceIntegrationTest.invalidItemDuringEditRollsBackWholeChangeInDatabase`, `invalidNewContractIsNotSavedAtAll` |

## Uczestnicy umowy

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Klient zawiera umowę dla siebie i osób towarzyszących | `TravelContract.changeParticipants`, `addCompanion`, `replaceCompanions`, `getClient`, `getCompanions` | `TravelContractTest.Participants.groupTripKeepsCompanionsInOrderOfAdding`, `replaceCompanionsIsAllOrNothing` |
| Wyjazd samego klienta | `TravelContract.isSolo` | `TravelContractTest.Participants.soloTripHasOnlyTheClient`, `ContractServiceIntegrationTest.soloContractIsStoredWithoutCompanions` |
| Rola osoby wynika z umowy | `Person` bez pola roli; powiązania `client` i `companions` | `TravelContractTest.Participants.samePersonCanSignOneContractAndAccompanyOnAnother`, `ContractServiceIntegrationTest.personSharedByTwoContractsListsBothNumbers` |
| Klient nie jest jednocześnie osobą towarzyszącą | `TravelContract.addCompanion`, `changeClient` | `TravelContractTest.Participants.clientCannotBeAlsoCompanion`, `ContractControllerTest.clientChosenAsCompanionIsRejected` |
| Rozpoznanie tej samej osoby wczytanej osobno | `TravelContract.sameEntity` (referencja albo identyfikator) | `ContractServiceIntegrationTest.samePersonLoadedFromDatabaseAsSeparateObjectIsRecognizedById`, `TravelContractTest.Participants.namesakesAreDifferentPeople` |

## Typ wypoczynku, termin i miejsce

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Trzy formy wypoczynku | `HolidayType` (`displayName`) | `TravelPeriodAndHolidayTypeTest.holidayTypesHavePolishNamesAndCruisePlaceIsPort`, `TravelContractTest.RequiredData.holidayTypeIsStoredOnContract` |
| Dla wycieczkowca miejsce to port startu | `HolidayType.placeLabel` | `ContractControllerTest.detailsShowItemsAmountsAndCruisePortLabel`, `soloContractShowsNoCompanionsMessage` |
| Termin wypoczynku | `TravelPeriod` (walidacja, `days`) | `TravelPeriodAndHolidayTypeTest.endBeforeStartIsRejected`, `periodCountsDaysInclusive`, `ContractControllerTest.endDateBeforeStartDateShowsFormAgainAndSavesNothing` |

## Cennik i należności

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Usługi w cenie i dodatkowo płatne | `ItemCharge`, `ContractItem.subtotal` | `TravelContractTest.Amounts.includedServiceIsVisibleButAddsZero` |
| Należność umowy (przykład z opisu: 2400 zł + 2 × 50 zł = 2500 zł) | `TravelContract.totalAmount`, `extrasAmount` | `TravelContractTest.Amounts.exampleFromSpecificationCosts2500`, `contractWithoutItemsCostsBasePrice`, `quantityChangeAndRemovalRecalculateTotal`, `ContractServiceIntegrationTest.severalContractsWithManyCompanionsAreListedWithCorrectTotals` |
| Cena z chwili wyboru, niezależna od późniejszego cennika | `TravelContract.addItem` (kopiuje cenę z `PriceListEntry`), `ContractItem.agreedUnitPrice` | `TravelContractTest.Amounts.catalogPriceRiseDoesNotChangeConcludedContract`, `newItemTakesPriceValidAtTheMomentOfChoice`, `ContractServiceIntegrationTest.removingServiceFromPriceListKeepsConcludedContractUnchanged` |
| Edycja zachowuje ceny zapisanych pozycji | `ContractService.update` (`synchronizeItems`) | `ContractServiceIntegrationTest.editKeepsAgreedPricesSwapsRolesAndPricesNewItemsFromCurrentCatalog`, `ContractControllerTest.updateKeepsAgreedPriceAndChangesQuantity` |
| Do umowy trafia tylko usługa z ceną | `ContractService.currentPriceOf` | `ContractServiceIntegrationTest.unpricedServiceOrMissingCompanionDuringEditRollsBackWholeChange`, `ContractControllerTest.newContractFormListsOnlyPricedServices` |

## Output: zestawienie umów

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Umowy z typem wypoczynku, numerem, klientem, osobami towarzyszącymi i kwotą | `ContractController.list`, `ContractService.findAll`, szablon `contracts/list.html` | `ContractControllerTest.listShowsContractSummaryRow`, `ContractServiceIntegrationTest.listContainsAllContractsSortedByNumberWithDetailsReadableOutsideTransaction` |
| Szczegóły z rozbiciem należności | `ContractController.details`, szablon `contracts/details.html` | `ContractControllerTest.detailsShowItemsAmountsAndCruisePortLabel` |
| Czytelne kwoty i daty | `ViewFormat.money`, `date`, `period` (liczba dni z `TravelPeriod.days`) | `CatalogControllerTest.priceIsSavedAndShownInPolishFormat`, `ContractControllerTest.listShowsContractSummaryRow` |

## Zrzut i wczytanie danych z CSV

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Eksport wszystkich danych | `CsvExportService.exportAll`, `CsvController.export` | `CsvExportIntegrationTest.exportContainsAllRecordTypesIncludingRecordsWithoutContracts`, `quotesSeparatorsNewLinesAndPolishCharactersSurviveExport`, `contractRecordsKeepRelationsAndHistoricalPricesSeparateFromCurrentPriceList`, `CsvControllerTest.exportIsDownloadedAsUtf8CsvWithBomAndPolishCharacters` |
| Walidacja pliku z numerami wierszy | `CsvDataReader.read` | `CsvDataReaderTest` (17 testów), np. `missingRequiredFieldIsReportedWithLineAndColumn`, `referencesToMissingRecordsAreRejected`, `lineNumbersAccountForEmptyLines` |
| Odtworzenie stanu w pustej bazie | `CsvImportService.replaceAllData` | `CsvImportIntegrationTest.exportedDataIsRestoredInEmptyDatabase`, `importingTheSameFileTwiceGivesTheSameResult` |
| Błędny plik nie zmienia danych | Walidacja przed usunięciem danych, jedna transakcja | `CsvImportIntegrationTest.invalidFileLeavesPreviousDataUnchanged`, `fileWithWrongHeaderLeavesPreviousDataUnchanged` |
| Podgląd i potwierdzenie zastąpienia danych | `CsvImportService.preview`, `CsvController.preview`, `confirm` | `CsvImportIntegrationTest.previewReportsCountsWithoutChangingDatabase`, `CsvControllerTest.uploadedFileIsPreviewedWithoutChangingDatabase`, `confirmedImportReplacesDataAndKeepsPolishCharacters` |
| Blokada pustego pliku i złego kodowania | `CsvImportService.readNonEmpty`, `CsvController.decodeUtf8` | `CsvImportIntegrationTest.fileWithOnlyHeaderIsRejectedBecauseItWouldDeleteAllData`, `CsvControllerTest.fileWithOnlyHeaderIsBlockedAndDatabaseStaysUnchanged`, `fileInOtherEncodingIsRejectedWithHint` |
