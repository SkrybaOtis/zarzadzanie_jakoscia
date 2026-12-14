# Zarządzanie jakością - projekt ServiceDesk - sprawozdanie

Projekt zaliczeniowy: Zarządzanie jakością · Dec 12, 2026 · Bartosz Iwański

## 1. Opis systemu

ServiceDesk to desktopowa aplikacja (Java 27, JavaFX) dla małej firmy serwisowej. Prowadzi zgłoszenie od telefonu klienta do raportu technika i pilnuje, żeby ani technik, ani sprzęt z magazynu nie zostali zaplanowani podwójnie.

### Cel systemu

- Jedna lista zgłoszeń zamiast notatek i arkuszy: kto, gdzie, kiedy, z jakim sprzętem.
- Automatyczne pilnowanie reguł planowania: maks. 8 h pracy technika dziennie, dostępność mierników i części.
- Aktualny stan magazynu po każdej naprawie oraz raporty tekstowe do archiwum lub dla klienta.

### Główni użytkownicy

| Rola | Co robi w systemie |
| --- | --- |
| Administrator | zakłada konta (min. 12 znaków hasła), resetuje hasła, zarządza listą pracowników |
| Dyspozytor | przyjmuje zgłoszenia, przydziela technika, termin, godziny i pozycje z magazynu, poprawia raporty |
| Technik | widzi swój harmonogram, rozpoczyna pracę i składa raport z użytymi częściami |

### Podstawowy sposób działania

1. Dyspozytor zapisuje zgłoszenie (typ: awaria, diagnostyka lub konserwacja) – status NOWE.
2. Dyspozytor przydziela technika, datę, liczbę godzin i pozycje z magazynu – status PRZYDZIELONE. System odrzuca przydział, jeśli łamie którąkolwiek z 6 reguł (m.in. data w przeszłości, ponad 8 h dziennie, pozycja niedozwolona dla typu zgłoszenia lub niedostępna tego dnia).
3. Technik na miejscu klika „Rozpocznij pracę” – status W TOKU.
4. Technik składa raport – status ZAKOŃCZONE. Zużyte części i materiały schodzą ze stanu magazynu, mierniki wracają.

Architektura: moduł `backend` zawiera całą logikę i zapis danych (4 pliki CSV), moduł `frontend` tylko okna JavaFX. Jedynym wejściem do backendu jest `Zaplecze.otworz(folder, zegar)`, dzięki czemu reguły biznesowe da się testować zwykłym JUnit, bez uruchamiania okien.

## 2. Wymagania jakościowe

Najważniejsze są cztery cechy z ISO/IEC 25010:2023: odpowiedniość funkcjonalna, niezawodność, bezpieczeństwo i utrzymywalność. Błąd w regułach planowania albo utrata danych zatrzymuje pracę całej firmy, a wydajność przy kilkuset zgłoszeniach miesięcznie nie jest problemem.

| Cecha (ISO/IEC 25010:2023) | Dlaczego ważna w tym systemie | Wymaganie |
| --- | --- | --- |
| Functional suitability – odpowiedniość funkcjonalna | błędny przydział to technik u dwóch klientów naraz albo brak części na miejscu | reguły przydziału, raportu i magazynu działają dokładnie tak, jak opisano w sekcji 1 |
| Reliability – niezawodność (integralność danych) | dane są jedynym zapisem zleceń i stanu magazynu; nie ma kopii w innym systemie | żadna operacja nie zostawia danych w stanie połowicznym, nawet przy awarii zapisu |
| Security – bezpieczeństwo dostępu | w plikach są dane klientów i konta pracowników | hasła tylko jako hash z solą; konto nie może przejąć cudzej tożsamości; logowanie nie zdradza, które konta istnieją |
| Maintainability – utrzymywalność (testowalność) | projekt będzie rozwijany (planowana baza danych, ewentualnie API) | logika niezależna od JavaFX, dane i zegar wstrzykiwane, regresje wykrywane automatycznie |

Wydajność (Performance efficiency) jest cechą drugorzędną: aplikacja ma jednego użytkownika naraz, więc wystarcza sprawdzenie czasu logowania i pracy na dużym pliku.

**Konflikt (trade-off): bezpieczeństwo kontra wydajność.** PBKDF2 jest celowo wolny (100 000 iteracji), żeby utrudnić łamanie haseł. Każde podniesienie liczby iteracji wydłuża logowanie, dlatego próg czasu logowania (K-P1) i liczba iteracji (ryzyko R8) muszą być ustalane razem.

**Metryki pomocnicze:**

- metryka produktu: odsetek reguł biznesowych z co najmniej jednym testem pozytywnym i negatywnym (cel 100%);
- metryka procesu: liczba defektów wykrytych przez testy przed oddaniem w stosunku do znalezionych później (cel: wszystkie znane defekty mają test regresyjny).

## 3. Kryteria akceptacji

Każde wymaganie z sekcji 2 ma mierzalny próg i wskazany test, który go sprawdza. Progi są decyzją projektu (ISO/IEC 25023 mówi, co mierzyć, ale nie narzuca wartości). Wynik każdego kryterium jest w sekcji 6.

| ID | Cecha | Kryterium (miara i próg) | Jak sprawdzane |
| --- | --- | --- | --- |
| K-F1 | Functional suitability | 100% reguł (6 reguł przydziału, 3 raportu, 6 kont, 4 magazynu) ma test pozytywny i negatywny | T02, T03, T04, T10 |
| K-F2 | Functional suitability | 9 z 9 kombinacji typ zgłoszenia × kategoria pozycji daje oczekiwaną decyzję | T04 (tabela decyzyjna) |
| K-F3 | Functional suitability | 0 przypadków: ujemny stan magazynu, miernik u dwóch klientów tego samego dnia, technik ponad 8 h dziennie | T02, T04, T11 |
| K-F4 | Functional suitability | odrzucona operacja nie zmienia żadnych danych (status, rezerwacje, magazyn) | T03, T06 |
| K-R1 | Reliability | po restarcie aplikacji 100% zapisanych pól jest identycznych, także z ; \\ i nową linią w tekście | T09, T08 (500 losowych wierszy) |
| K-R2 | Reliability | przy awarii zapisu 0 zmian w pamięci i 0 zmian w plikach | R3, R3b |
| K-R3 | Reliability | uszkodzony plik danych: aplikacja odmawia startu z komunikatem, nie gubi danych po cichu | T09 |
| K-S1 | Security | żaden plik nie zawiera hasła jawnym tekstem; to samo hasło daje różne hashe | T09, T08 |
| K-S2 | Security | login nie zależy od wielkości liter; 0 duplikatów typu „Jan”/„jan” | R1a–R1c |
| K-S3 | Security | zły login i złe hasło dają identyczny komunikat | T03 |
| K-S4 | Security | konto nie może zostać przypisane innej osobie po usunięciu pracownika | R2a, R2b |
| K-P1 | Performance efficiency | logowanie: mediana z 5 prób < 1 s | T12 |
| K-P2 | Performance efficiency | 10 000 zgłoszeń: start < 3 s, jedna zmiana z pełnym zapisem plików < 1 s | T12 |
| K-M1 | Maintainability | `mvn test`: 0 niepowodzeń; każdy pominięty test ma uzasadnienie w rejestrze ryzyk | wszystkie testy |
| K-M2 | Maintainability | pokrycie linii pakietu `serwis` ≥ 80% | JaCoCo: `mvn -pl backend verify -Ppokrycie` |

## 4. Rejestr ryzyk

Największe ryzyka dotyczyły kont (R1, R2) i spójności danych (R3); wszystkie trzy zostały wykryte w przeglądzie kodu, potwierdzone testami i usunięte. Ocena: P (prawdopodobieństwo) i I (skutek) w skali 1–5, Score = P × I; priorytet wysoki ≥ 12, średni 6–11, niski ≤ 5. Tabela jest posortowana od najwyższego wyniku.

| ID | Ryzyko | P | I | Score | Priorytet | Reakcja | Działanie | Status |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| R1 | Konto założone jako „Admin” nie może się zalogować, a „Jan” i „jan” są dwoma kontami | 4 | 4 | 16 | wysoki | Mitigate | nazwa zapisywana zawsze małymi literami (także przy odczycie starych plików) | zamknięte, test R1a–c |
| R2 | Po usunięciu pracownika nowa osoba dostaje jego ID i przejmuje konto oraz historię zgłoszeń | 3 | 5 | 15 | wysoki | Avoid | blokada usunięcia pracownika z kontem; ID nie są używane ponownie | zamknięte, test R2a–b |
| R3 | Awaria zapisu w trakcie operacji zostawia pliki i pamięć w stanie połowicznym (np. magazyn pomniejszony bez raportu) | 3 | 4 | 12 | wysoki | Mitigate | zapis dwufazowy (najpierw wszystkie pliki .tmp, potem podmiana) i wycofanie zmian w pamięci | zamknięte, test R3, R3b; ryzyko resztkowe opisane w sekcji 7 |
| R5 | Uprawnienia ról sprawdza tylko interfejs; backend wykona np. reset hasła dla każdego wywołującego | 2 | 5 | 10 | średni | Accept | akceptowalne w aplikacji jednoprocesowej; obowiązkowe Mitigate przed wystawieniem API | otwarte |
| R9 | Brak testów automatycznych interfejsu JavaFX: błąd w oknie nie zostanie wykryty | 3 | 3 | 9 | średni | Mitigate | ręczny test według scenariuszy z sekcji 5; w przyszłości TestFX | otwarte |
| R10 | Dane klientów (nazwy, adresy, telefony) w nieszyfrowanych plikach CSV | 3 | 3 | 9 | średni | Transfer | szyfrowanie dysku i kopie zapasowe po stronie IT firmy (wpisane do README) | otwarte |
| R6 | Dwa okna aplikacji na jednym folderze danych: ostatni zapis nadpisuje zmiany drugiego | 2 | 4 | 8 | średni | Accept | jedno stanowisko w biurze, ostrzeżenie w README; test R6 oznaczony jako pominięty | zaakceptowane |
| R8 | PBKDF2 ma 100 000 iteracji, a OWASP zaleca 600 000 dla HMAC-SHA256 | 2 | 4 | 8 | średni | Accept | atak wymaga kopii pliku kont; plan: zapisywać liczbę iteracji w hashu i podnosić ją przy logowaniu | zaakceptowane |
| R4 | Uszkodzona linia w pliku kont powoduje wyjątek zamiast komunikatu „błędne hasło” | 2 | 3 | 6 | średni | Mitigate | niepoprawny Base64 traktowany jak niepasujące hasło | zamknięte, test R4a–b |
| R7 | Zmiana technika w zgłoszeniu W TOKU pozwala nowemu technikowi zamknąć je bez „Rozpocznij pracę” | 2 | 2 | 4 | niski | Accept | do decyzji biznesowej (czy zmiana technika ma cofać status) | zaakceptowane |

Uzasadnienie najwyższych ocen: R2 ma I = 5, bo prowadzi do zalogowania się jako inna osoba i przypisania jej cudzych zleceń. R1 ma P = 4, bo nazwy pisane wielką literą (np. imię) są naturalnym wyborem użytkownika. R5 mimo I = 5 ma P = 2, bo wymaga zmiany kodu klienta, a aplikacja działa w jednym procesie.


## 5. Plan testów

Testowany jest moduł `backend` (cała logika biznesowa, konta i zapis danych) przez publiczne metody `ServiceDesk`, `SerwisKont` i `SerwisEksportu`: 89 metod testowych, 634 przypadki w JUnit. Interfejs JavaFX jest sprawdzany ręcznie według scenariuszy (ryzyko R9).

**Zakres:** zgłoszenia i ich statusy, przydział (6 reguł), raporty, magazyn, konta i logowanie, trwałość plików CSV, eksport raportów, wydajność logowania i dużego pliku.

**Poza zakresem:** wygląd i obsługa okien, praca wielu instancji jednocześnie (R6), odporność na celowy atak na pliki.

**Środowisko:** JUnit 6 (`mvn -pl backend test`); każdy test dostaje własny pusty folder `@TempDir` i zegar zamrożony na 14.05.2030 (`Clock.fixed`), więc wyniki nie zależą od daty uruchomienia ani od prawdziwych danych.

### Rodzaje testów

| Rodzaj testu | Klasa testowa | Technika | Przypadki |
| --- | --- | --- | --- |
| Jednostkowe (AAA) | `T01_PodstawyTest` | Arrange / Act / Assert | 4 |
| Wartości graniczne | `T02_WartosciGraniczneTest` | `@ParameterizedTest`, wartość tuż przed i tuż za granicą | 36 |
| Negatywne | `T03_NegatywneTest` | `assertThrows` i sprawdzenie, że stan się nie zmienił | 18 |
| Reguły biznesowe | `T04_RegulyBiznesoweTest` | tabela decyzyjna typ × kategoria, przepływ statusów | 17 |
| Atrapy (spy, stub) | `T06_AtrapyIEksportTest` | szpieg liczący powiadomienia, zaślepka nazw pozycji | 8 |
| Sterowanie czasem | `T07_ZegarTest` | wstrzykiwany `Clock` | 3 |
| Testy własności | `T08_WlasnosciCsvTest`, `T08_WlasnosciHaslaTest` | 500 losowych wierszy z ustalonym ziarnem, własności hashy | 518 |
| Integracyjne (pliki) | `T09_TrwaloscDanychTest` | zapis, potem nowa instancja na tym samym folderze | 7 |
| Bezpieczeństwo dostępu | `T10_KontaTest` | logowanie, zmiana i reset hasła, role | 7 |
| Akceptacyjne (BDD) | `T11_ScenariuszeBddTest` | Mając / Kiedy / Wtedy, treść w `docs/scenariusze.feature` | 4 |
| Niefunkcjonalne | `T12_NiefunkcjonalneTest` | pomiar czasu, `@Tag("wydajnosc")` | 2 |
| Regresyjne | `R_BledyZPrzegladuTest` | testy błędów z przeglądu kodu, wstrzykiwanie awarii zapisu | 10 |

### Przykładowe przypadki testowe

| ID | Przypadek | Dane wejściowe | Oczekiwany wynik |
| --- | --- | --- | --- |
| TC-01 | Suma godzin technika w dniu | 7 h zaplanowane, przydział kolejnych 1 h / 2 h | 1 h przyjęte; 2 h odrzucone z komunikatem „Wolne: 1 h” |
| TC-02 | Data przydziału | dziś − 1 dzień / dziś / dziś + 1 | odrzucone / przyjęte / przyjęte |
| TC-03 | Długość hasła | 11 / 12 znaków | odrzucone / przyjęte |
| TC-04 | Typ zgłoszenia a kategoria | diagnostyka + część zamienna | odrzucone; zgłoszenie pozostaje NOWE |
| TC-05 | Jedyny miernik | ten sam miernik dla dwóch zgłoszeń tego samego dnia, potem następnego dnia | drugi przydział odrzucony; następnego dnia przyjęty |
| TC-06 | Raport zużywa części | 5 grzałek, przydzielone 3, użyte 2 | stan 3, rezerwacje 0, status ZAKOŃCZONE |
| TC-07 | Trwałość z trudnymi znakami | opis „Linia 1\\nLinia 2; średnik”, adres z „\\” | po restarcie teksty identyczne co do znaku |
| TC-08 | Awaria zapisu (R3) | zapis `zgloszenia.csv` zablokowany w trakcie składania raportu | wyjątek z komunikatem; status W TOKU i stan magazynu jak przed operacją, w pamięci i w plikach |
| TC-09 | Login z wielką literą (R1) | konto „Admin”, logowanie „Admin” i „admin” | oba logowania udane |
| TC-10 | Ponowne użycie ID (R2) | usunięty pracownik nr 2 z zamkniętym zgłoszeniem, dodany nowy | nowy dostaje nr 3; jego harmonogram jest pusty |

**Kryterium wyjścia:** wszystkie testy zielone (K-M1), każdy znaleziony defekt ma test regresyjny, a każdy pominięty test wiąże się z zaakceptowanym ryzykiem.

## 6. Realizacja i wyniki testów

Testy wykryły 4 defekty (R1–R4) w kodzie, który wcześniej nie miał żadnego testu. Po poprawkach wszystkie 633 przypadki są zielone, a 1 jest świadomie pominięty (R6). Pozostałe reguły biznesowe działały poprawnie już przed poprawkami: wszystkie testy T01–T12 przeszły za pierwszym razem.

| Przebieg | Przypadki | Zaliczone | Niezaliczone | Pominięte |
| --- | --- | --- | --- | --- |
| Przed poprawkami (kod oryginalny) | 633 | 624 | 8 | 1 |
| Po poprawkach | 634 | 633 | 0 | 1 |

Test R3b (awaria zapisu pliku kont) powstał razem z poprawką, dlatego przebieg „po” ma o 1 przypadek więcej. Uruchomiony na oryginalnej logice zapisu kont daje wynik niezaliczony (w pamięci 2 konta zamiast 1).

Przebieg potwierdzający: `mvn -pl backend verify -Ppokrycie` (JUnit 6, JaCoCo 0.8.16, 14.12.2026) dał 634 przypadki, 0 niepowodzeń, 0 błędów i 1 pominięty (R6); JaCoCo przeanalizował 24 klasy modułu `backend`.

### Defekty wykryte przez testy

| Test | Wynik przed poprawką (komunikat JUnit) | Przyczyna | Poprawka | Po |
| --- | --- | --- | --- | --- |
| R1a | ValidationException: „Błędna nazwa użytkownika lub hasło” przy poprawnym haśle | konto zapisane jako „Admin”, wyszukiwanie po „admin” | `KontoUzytkownika` zapisuje nazwę małymi literami | zaliczony |
| R1b | oczekiwano odrzucenia konta „jan”, nic nie zostało rzucone | jak R1 | jak R1 | zaliczony |
| R1c | ValidationException: „Wybierz konto” | jak R1 | jak R1 | zaliczony |
| R2a | oczekiwano odrzucenia usunięcia pracownika z kontem, nic nie zostało rzucone | `delPracownika` sprawdzał tylko otwarte zgłoszenia | nowa reguła: pracownik z kontem nie może być usunięty | zaliczony |
| R2b | „ID 2 zostało użyte ponownie” | nowe ID = najwyższe aktywne ID + 1 | ID liczone także z historii zgłoszeń | zaliczony |
| R3 | „pamięć: status – oczekiwano W toku, było Zakończone” | stan w pamięci zmieniany przed zapisem; 3 pliki zapisywane po kolei | zapis dwufazowy + wczytanie stanu z dysku po błędzie | zaliczony |
| R4a | IllegalArgumentException: Illegal base64 character 21 | brak obsługi niepoprawnego Base64 | niepoprawny hash = „nie pasuje” | zaliczony |
| R4b | oczekiwano ValidationException, było IllegalArgumentException | jak R4a | jak R4a | zaliczony |

### Wyniki kryteriów akceptacji

| Kryterium | Wynik | Dowód |
| --- | --- | --- |
| K-F1 reguły pokryte testami | spełnione | 19 reguł, każda z testem pozytywnym i negatywnym (T02–T04, T10) |
| K-F2 tabela typ × kategoria | spełnione, 9/9 | T04 |
| K-F3 brak przeciążeń i podwójnych rezerwacji | spełnione | T02, T04, T11 |
| K-F4 odrzucenie bez skutków | spełnione | T03, T06 (0 powiadomień widoków po odrzuceniu) |
| K-R1 trwałość po restarcie | spełnione | T09 i 500/500 losowych wierszy w T08 |
| K-R2 awaria zapisu bez skutków | spełnione po poprawce (wcześniej nie) | R3, R3b |
| K-R3 uszkodzony plik | spełnione | T09: start przerwany wyjątkiem, komunikat w oknie aplikacji |
| K-S1 brak haseł jawnym tekstem | spełnione | T08, T09 |
| K-S2 login bez wielkości liter | spełnione po poprawce (wcześniej nie) | R1a–R1c |
| K-S3 jednakowy komunikat logowania | spełnione | T03 |
| K-S4 brak przejęcia tożsamości | spełnione po poprawce (wcześniej nie) | R2a, R2b |
| K-P1 logowanie < 1 s | spełnione: mediana 31 ms | T12 |
| K-P2 10 000 zgłoszeń | spełnione: start 121 ms, zmiana 27 ms | T12 |
| K-M1 0 niepowodzeń | spełnione: 0 niepowodzeń, 1 pominięty z uzasadnieniem (R6) | cały zestaw |
| K-M2 pokrycie ≥ 80% | spełnione: 94,4% (387 z 410 linii) | raport JaCoCo |

Czasy z T12 pochodzą z przebiegu 14.12.2026 i zależą od sprzętu; to nie jest uniwersalny benchmark. Margines jest duży: logowanie zajmuje ok. 3% progu, więc podniesienie liczby iteracji PBKDF2 do 600 000 (R8) nadal zmieści się w K-P1.

Pokrycie pokazuje tylko, które linie wykonały się podczas testów, a nie czy zostały dobrze sprawdzone. Mocniejszym dowodem jakości są testy R1–R4: najpierw niezaliczone na kodzie oryginalnym, potem zaliczone po poprawce. Niepokryte 23 linie warto przejrzeć w raporcie JaCoCo, żeby sprawdzić, czy nie kryją nieprzetestowanej reguły.

## 7. Wnioski

Po poprawkach system spełnia wszystkie 15 kryteriów akceptacji, w tym pokrycie linii pakietu serwis 94,4% przy progu 80%. Najważniejszy wniosek procesowy: kod, który wyglądał na staranny, miał 4 defekty, w tym dwa w bezpieczeństwie kont. Wykryły je dopiero testy napisane pod konkretne ryzyka. Testy pokazują jednak tylko to, co jawnie sprawdzono: 100% zielonych wyników nie oznacza braku błędów.

### Czy rozwiązanie spełnia wymagania jakościowe

- **Odpowiedniość funkcjonalna:** tak. Wszystkie 19 reguł ma testy po obu stronach granicy, a tabela typ × kategoria jest sprawdzona w całości (9/9).
- **Niezawodność:** tak, po poprawce R3. Pojedyncza awaria zapisu niczego już nie psuje, a dane z trudnymi znakami przetrwają restart.
- **Bezpieczeństwo:** częściowo. Hasła i tożsamość kont są chronione (R1, R2 zamknięte), ale uprawnienia ról pilnuje tylko interfejs (R5), a liczba iteracji PBKDF2 jest poniżej zalecenia OWASP (R8).
- **Utrzymywalność:** tak. Logika nie zależy od JavaFX, a 89 metod testowych uruchamia się jednym poleceniem `mvn test`.

### Najbardziej ryzykowne obszary

1. Interfejs użytkownika (R9): jedyna część bez testów automatycznych.
2. Zapis danych: po poprawce zostaje ryzyko resztkowe R3. Awaria dokładnie między podmianą pierwszego i ostatniego pliku (same zmiany nazw plików) może zostawić niespójne pliki. Do tego dochodzi praca dwóch instancji naraz (R6).
3. Uprawnienia (R5): przy jakiejkolwiek zmianie architektury, np. udostępnieniu backendu przez API, to ryzyko przestaje być akceptowalne.

### Co można poprawić

- Przejść z plików CSV na SQLite z transakcjami. Usuwa to ryzyko resztkowe R3 i R6; architektura jest na to gotowa, bo repozytoria są ukryte za `Zaplecze`, a istniejące testy T01–T11 posłużą jako testy regresji po migracji.
- Sprawdzać rolę wywołującego w metodach backendu (R5) przed ewentualnym API.
- Zapisywać liczbę iteracji w hashu hasła i podnieść ją do 600 000 (R8).
- Dodać testy interfejsu w TestFX (R9).
- Podjąć decyzję biznesową w sprawie zmiany technika w zgłoszeniu W TOKU (R7).
