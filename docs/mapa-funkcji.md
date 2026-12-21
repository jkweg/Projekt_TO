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

# Mapa funkcji M2

Wymaganie z opisu kamienia milowego m2 → klasa i metoda, która je realizuje → test, który to sprawdza.
Testy m1 nadal działają bez zmian (jedyna zmiana: `CsvImportIntegrationTest` używa pustej umowy
All Inclusive zamiast Dynamicznego pakietowania, które teraz wymaga usługi).

## Dostawcy usług i kategorie

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Dostawcy usług (linie lotnicze, hotele, restauracje, SPA, firmy lokalne, ubezpieczyciele, statki) | `ServiceProvider`, `ProviderType`, `ServiceProviderService`, `ProviderController` (`/providers`) | `ServiceProviderTest`, `ServiceProviderServiceIntegrationTest`, `ProviderControllerTest` |
| Usługa ma kategorię i wykonawcę właściwego dla niej rodzaju | `ServiceCategory.providerType`, `TravelService.classify`, `CatalogService.createService`, `classifyService` | `ServiceCategoryTest`, `ServiceClassificationIntegrationTest`, `CatalogControllerTest` |
| Wykonawcy użytego w usłudze nie można usunąć ani zmienić mu rodzaju | `ServiceProviderService.delete`, `update`, `EntityInUseException.usedByServices` | `ServiceClassificationIntegrationTest.providerWithServicesCannotBeDeletedOrChangeType`, `ProviderControllerTest` |

## Opcje wypoczynku (tabela z zadania)

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Tabela opcji All Inclusive / Wycieczkowiec / Dynamiczne pakietowanie | `OfferRules` (macierz), `OfferRule`, `HolidayType.ruleFor`, `availableCategories` | `OfferRulesTest` (np. `snacksAndDrinksHaveDailyLimitOnCruise`, `everyHolidayTypeHasRuleForEveryCategory`) |
| Usługa niedostępna w danej formie jest odrzucana | `TravelContract.addItem` → `OfferRule.allows` | `TravelContractOfferTest.serviceUnavailableInHolidayTypeIsRejected`, `dynamicPackageRejectsServicesItDoesNotOffer` |
| Przekąski i drinki: limit dziennie w cenie na rejsie | `TravelContract.checkOffer`, `OfferRule.includedLimit` | `TravelContractOfferTest.snackLimitOnCruiseIsTwoPerPersonPerDay`, `limitGrowsWithCompanions` |
| Dynamiczne pakietowanie: co najmniej jedna zamówiona opcja | `TravelContract.checkOffer`, `HolidayType.requiresOrderedService` | `TravelContractOfferTest.dynamicPackageNeedsAtLeastOneService`, `ContractOfferIntegrationTest` |
| Formularz podpowiada reguły dla wybranej formy | `ContractController.ServiceHint`, `contracts/form.html` | `ContractOfferControllerTest` |

## Portfel pasażera

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Portfel pasażera (np. 1000 zł) tylko na wycieczkowcu | `TravelContract.passengerWallet`, `HolidayType.hasPassengerWallet`, `changePassengerWallet` | `PassengerWalletTest.walletIsAllowedOnlyOnCruise`, `PassengerWalletIntegrationTest` |
| Płatne usługi z portfela, powyżej płaci klient | `TravelContract.walletUsed`, `surcharge`, `totalAmount` | `PassengerWalletTest.walletCoversExtraServicesFullyWhenLargeEnough`, `customerPaysOnlyAmountAboveWallet`, `servicesIncludedInPriceDoNotUseWallet` |

## Zamawianie usług z cenami

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Zamówienie usługi dodatkowej do umowy z ceną | `ContractService.orderExtra`, `ContractController` (`POST /contracts/{id}/extras`) | `ExtraOrderIntegrationTest.orderedExtraIsAddedAtCurrentPriceAndCoveredByWallet`, `amountAboveWalletRaisesTotal` |
| Anulowanie zamówienia dodatkowego | `ContractService.cancelExtra` | `ExtraOrderIntegrationTest.extraCanBeCancelled`, `includedItemCannotBeCancelledAsExtra` |
| Zamówienie niezgodne z ofertą nic nie zmienia | transakcja w `orderExtra` | `ExtraOrderIntegrationTest.orderAgainstOfferIsRejectedAndNothingChanges` |

## Księgowość

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Księgowość widzi wszystkie zamówienia i należności | `AccountingController` (`/accounting`), `AccountingService.statements`, `totals` | `AccountingControllerTest`, `AccountingTotalsTest` |
| Wpłaty i saldo umowy | `TravelContract.recordPayment`, `totalPaid`, `balance`, `paymentStatus`; `AccountingService.recordPayment` | `ContractPaymentTest`, `ContractPaymentIntegrationTest` |
| Umowy z wpłatami nie można usunąć | `ContractService.delete`, `ContractController.delete` | `ContractPaymentIntegrationTest`, `ContractControllerTest` |

## Wykonawcy: lista zamówień

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Prosta lista „kto – co – kiedy” dla wykonawcy | `ProviderOrderService.ordersFor`, `ProviderOrder`, `ProviderOrdersController` (`/providers/{id}/orders`), `fulfillment/orders.html` | `ProviderOrderServiceIntegrationTest.orderShowsWhoWhatAndWhen`, `ProviderOrdersControllerTest` |
| Wykonawca widzi tylko swoje zamówienia | `ContractItemRepository.findAllForProvider` | `ProviderOrderServiceIntegrationTest.providerDoesNotSeeOrdersOfOtherProviders` |
| W dynamicznym pakietowaniu wszystko realizują firmy zewnętrzne | `ServiceProvider.isExternal`, filtr w `ProviderOrderService` | `ProviderOrderServiceIntegrationTest.nonExternalProviderSeesOnlyDynamicPackageOrders`, `externalProviderSeesItsOrdersFromEveryHolidayType` |

## Role i prawa dostępu

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Przełączanie użytkownika (biuro, księgowość, wykonawca) | `CurrentUser`, `UserSwitchService`, `UserSwitchController`, `CurrentUserAdvice`, przełącznik w `fragments/layout.html` | `CurrentUserTest`, `UserSwitchControllerTest` |
| Biuro widzi i zmienia wszystko; księgowość widzi umowy; wykonawca tylko swoją listę | `AccessPolicy`, `AccessInterceptor`, `WebConfig`, strona `error/forbidden.html` | `AccessPolicyTest`, `AccessControlIntegrationTest` |

## CSV m2

| Wymaganie | Implementacja | Testy |
|---|---|---|
| Wymiana danych m2 (wykonawcy, kategorie, portfel, wpłaty) | `CsvLayout`, `CsvDataReader`, `CsvExportService`, `CsvImportService`, `ImportSummary` | `CsvM2IntegrationTest`, `CsvDataReaderTest`, `CsvLayoutTest` |
| Plik w formacie m1 nadal się importuje | `CsvLayout.LEGACY_HEADER` | `CsvDataReaderTest.fileInTheFormatOfM1IsStillAccepted` |
| Dane przykładowe do pokazu | `docs/przyklad-m2.csv` | `SampleDataIntegrationTest` |
