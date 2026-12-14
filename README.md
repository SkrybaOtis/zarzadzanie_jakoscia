# ServiceDesk – obsługa zgłoszeń serwisowych

Desktopowa aplikacja (Java + JavaFX) dla firmy serwisowej: dyspozytor przyjmuje zgłoszenia klientów,
przydziela techników i sprzęt z magazynu, technik realizuje zlecenie i składa raport.
Projekt zaliczeniowy z przedmiotu *Zarządzanie jakością* – pełna dokumentacja jakościowa
(wymagania, kryteria akceptacji, rejestr ryzyk, plan i wyniki testów, wnioski) jest w osobnym dokumencie.

## Link do prezentacji

Tutaj wstawiam link do prezentacji, gdyby nie chciała się wyświetlać w github: https://canva.link/e1lufcbci4xbqzl

## Moduły

| Moduł | Zawartość |
|---|---|
| `backend/` | modele, zapis do plików CSV, logika biznesowa (`ServiceDesk`, `SerwisKont`, `SerwisEksportu`), **testy JUnit** |
| `frontend/` | okna JavaFX; nie zawiera żadnych reguł biznesowych, tylko wywołuje backend |
| `docs/scenariusze.feature` | scenariusze biznesowe w Gherkin (wykonywane przez `T11_ScenariuszeBddTest`) |

Jedynym wejściem z interfejsu do backendu jest `Zaplecze.otworz(folderDanych, zegar)`.
Dzięki temu testy podają pusty folder tymczasowy i zamrożony zegar.

## Wymagania

- **JDK 27** (projekt kompiluje się z `maven.compiler.release=27`)
- Maven 3.9+

## Uruchomienie

```powershell
mvn install                       # budowa + wszystkie testy
mvn -pl frontend javafx:run       # aplikacja (dane w folderze "dane" obok miejsca uruchomienia)
```

**Ważne (ryzyko R6):** nie uruchamiaj dwóch okien aplikacji na tym samym folderze danych –
każda instancja trzyma dane w pamięci i ostatni zapis nadpisuje zmiany drugiej.

## Testy

```powershell
mvn -pl backend test                       # wszystkie testy backendu
mvn -pl backend test -Dtest=R_*            # tylko testy regresyjne błędów z przeglądu
mvn -pl backend test -Dgroups=wydajnosc    # tylko testy wydajności (T12)
mvn -pl backend verify -Ppokrycie          # testy + raport pokrycia JaCoCo
```

Raport pokrycia: `backend/target/site/jacoco/index.html`.
Raporty wyników testów: `backend/target/surefire-reports/`.
Jeśli JaCoCo zgłosi `Unsupported class file major version`, podnieś `jacoco.version` w głównym `pom.xml`
do najnowszej wersji (JaCoCo musi znać wersję bajtkodu JDK).

### Co sprawdza który plik (odpowiedniki z wzorcowego projektu TaxLab)

| Plik testu | Technika | Co sprawdzamy |
|---|---|---|
| `SrodowiskoTestowe` | fixture (`conftest.py`) | świeży folder `@TempDir` + zegar zamrożony na 14.05.2030 dla każdego testu |
| `T01_PodstawyTest` | AAA | nowe zgłoszenie, kolejne ID, liczniki statusów, pierwszy start |
| `T02_WartosciGraniczneTest` | `@ParameterizedTest` | godziny 0/1/8/9, suma dnia 7+1/7+2, data wczoraj/dziś, hasło 11/12, login 2/3/20/21, raport 0/1/24/25, stan −1/0 |
| `T03_NegatywneTest` | `assertThrows` + stan po odrzuceniu | niedozwolone operacje i to, że niczego nie zmieniły |
| `T04_RegulyBiznesoweTest` | tabela decyzyjna | typ zgłoszenia × kategoria pozycji, mierniki vs części, magazyn po raporcie, harmonogram |
| `T06_AtrapyIEksportTest` | spy / stub | powiadomienia widoków, eksport raportów z zaślepką nazw |
| `T07_ZegarTest` | wstrzykiwany `Clock` | daty z zegara, upływ czasu, przełom roku |
| `T08_WlasnosciCsvTest`, `T08_WlasnosciHaslaTest` | testy własności | 500 losowych wierszy: odczyt(zapis(x)) == x; własności hashy haseł |
| `T09_TrwaloscDanychTest` | integracja z plikami | zapis → nowa instancja na tym samym folderze → te same dane |
| `T10_KontaTest` | bezpieczeństwo dostępu | logowanie, zmiana/reset hasła, role, brak hasha w `toString` |
| `T11_ScenariuszeBddTest` | Mając/Kiedy/Wtedy | 4 scenariusze z `docs/scenariusze.feature` |
| `T12_NiefunkcjonalneTest` | pomiar czasu (`@Tag("wydajnosc")`) | logowanie < 1 s; 10 000 zgłoszeń: start < 3 s, zmiana < 1 s |
| `R_BledyZPrzegladuTest` | testy regresyjne | błędy R1–R4 znalezione w przeglądzie kodu (przed poprawkami: czerwone) |

`R6` jest oznaczony `@Disabled` – to świadomie **zaakceptowane** ryzyko, a nie zapomniany test
(odpowiednik `SKIPPED` w TaxLab).

Interfejs JavaFX nie jest objęty testami automatycznymi.


> *Uprawnienia ról są wymuszane przez interfejs (zakładki), backend ich nie sprawdza (R5).*
