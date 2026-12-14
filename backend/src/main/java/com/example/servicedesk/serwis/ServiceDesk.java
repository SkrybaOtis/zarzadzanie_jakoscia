package com.example.servicedesk.serwis;


import com.example.servicedesk.modele.KategoriaPozycji;
import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.PozycjaMagazynowa;
import com.example.servicedesk.repozytorium.RepozytoriumZgloszen;
import com.example.servicedesk.repozytorium.RepozytoriumPracownikow;
import com.example.servicedesk.repozytorium.RepozytoriumMagazynu;
import com.example.servicedesk.repozytorium.PrzygotowanyZapis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;

/**
 * Tutaj cała logika
 * Interfejs tylko wywołuje te metody i pokazuje wynik.
 * Brak importów JavaFX w tym pliku - dzięki temu możemy go testować zwykłym JUnit.
 *
 */

public class ServiceDesk {
    public static final int MAKS_GODZIN_NA_DZIEN = 8;

    private final RepozytoriumPracownikow repoPracownikow;
    private final RepozytoriumZgloszen repoZgloszen;
    private final RepozytoriumMagazynu repoMagazynu;
    private final Clock zegar;   // wstrzykiwany, więc testy mogą udawać, że "dziś" jest dowolną datą

    private final List<Pracownik> pracownik;
    private final List<PozycjaMagazynowa> magazyn;
    private final List<ZgloszenieSerwisowe> zgloszenia;
    private final List<Runnable> listeners = new ArrayList<>();

    // "Czy ta osoba ma konto technika?"  SerwisKont zna odpowiedź, ale potrzebuje też ServiceDesk
    // - więc Backend podłącza regułę, gdy oba istnieją. Do tego czasu: nikt (domyślnie odmowa).
    private IntPredicate regulaTechnika = pracownikId -> false;
    // R2: "Czy ta osoba ma jakiekolwiek konto?" - podłączane tak samo jak reguła technika.
    private IntPredicate regulaKonta = pracownikId -> false;

    /**
     * Widoczność pakietowa: interfejs nawet nie widzi repozytoriów.
     * Dostaje gotowe ServiceDesk z Zaplecze.otworz(...).
     */

    ServiceDesk(RepozytoriumPracownikow repoPracownikow, RepozytoriumZgloszen repoZgloszen, RepozytoriumMagazynu repoMagazynu,
                 Clock zegar) throws IOException {
        this.repoPracownikow = repoPracownikow;
        this.repoZgloszen = repoZgloszen;
        this.repoMagazynu = repoMagazynu;
        this.zegar = zegar;
        this.pracownik = new ArrayList<>(repoPracownikow.wczytajWszystko());
        this.magazyn = new ArrayList<>(repoMagazynu.wczytajWszystko());
        this.zgloszenia = new ArrayList<>(repoZgloszen.wczytajWszystko());
    }

    void ustawRegulaTechnika(IntPredicate regula) {
        this.regulaTechnika = regula;
    }

    void ustawRegulaKonta(IntPredicate regula) {
        this.regulaKonta = regula;
    }

    // ===================== listenery =====================

    /** Widoki rejestrują się tutaj i odświeżają się po każdej zmianie. */
    public void addChangeListener(Runnable listener) {
        listeners.add(listener);
    }

    /** Po wylogowaniu stare widoki są wyrzucane - muszą przestać nasłuchiwać. */
    public void removeChangeListener(Runnable listener) {
        listeners.remove(listener);
    }

    /**
     * R3: zapis wszystkich trzech plików jako jedna całość.
     *  1. przygotuj wszystkie pliki (.tmp) - prawdziwe pliki jeszcze nietknięte,
     *  2. dopiero gdy wszystkie przygotowania się udały -> podmień pliki,
     *  3. przy błędzie: usuń pliki .tmp i wczytaj stan z dysku z powrotem do pamięci
     *     (zmiana w pamięci zostaje wycofana - odpowiednik ROLLBACK).
     * Ryzyko resztkowe: awaria DOKŁADNIE między podmianą pierwszego i ostatniego pliku (same zmiany nazw).
     */
    private void zapiszIDajPowiadomienie() {
        List<PrzygotowanyZapis> zapisy = new ArrayList<>();
        try {
            zapisy.add(repoPracownikow.przygotujZapis(pracownik));
            zapisy.add(repoMagazynu.przygotujZapis(magazyn));
            zapisy.add(repoZgloszen.przygotujZapis(zgloszenia));
            for (PrzygotowanyZapis zapis : zapisy) {
                zapis.zatwierdz();
            }
        } catch (IOException e) {
            zapisy.forEach(PrzygotowanyZapis::porzuc);
            przeladujZDysku(e);
            powiadomSluchaczy();   // widoki muszą pokazać stan sprzed nieudanej operacji
            throw new UncheckedIOException("Nie udało się zapisać danych - zmiana została wycofana: " + e.getMessage(), e);
        }
        powiadomSluchaczy();
    }

    private void powiadomSluchaczy() {
        List.copyOf(listeners).forEach(Runnable::run);   // kopia: słuchacz może (wy)rejestrować samego siebie
    }

    /** Wycofanie zmian w pamięci: wczytujemy wszystko od nowa i podmieniamy dopiero, gdy odczyt się udał. */
    private void przeladujZDysku(IOException przyczyna) {
        try {
            List<Pracownik> p = repoPracownikow.wczytajWszystko();
            List<PozycjaMagazynowa> m = repoMagazynu.wczytajWszystko();
            List<ZgloszenieSerwisowe> z = repoZgloszen.wczytajWszystko();
            pracownik.clear();
            pracownik.addAll(p);
            magazyn.clear();
            magazyn.addAll(m);
            zgloszenia.clear();
            zgloszenia.addAll(z);
        } catch (IOException | RuntimeException e) {
            przyczyna.addSuppressed(e);
        }
    }

    // ===================== pracownicy =====================

    public List<Pracownik> getPracownikow() {
        return List.copyOf(pracownik);   // kopia: nikt z zewnątrz nie może dodawać/usuwać za naszymi plecami
    }

    public Optional<Pracownik> znajdzPracownika(int id) {
        return pracownik.stream().filter(s -> s.id() == id).findFirst();
    }

    public Pracownik addPracownika(String nazwa, String stanowisko, String telefon) throws ValidationException {
        Pracownik utworzony = utworzPracownika(nastepnyIdPracownika(), nazwa, stanowisko, telefon);
        pracownik.add(utworzony);
        zapiszIDajPowiadomienie();
        return utworzony;
    }

    public void updatePracownika(int id, String nazwa, String stanowisko, String telefon) throws ValidationException {
        Pracownik stary = znajdzPracownika(id).orElseThrow(() -> new ValidationException("Nie znaleziono pracownika"));
        pracownik.set(pracownik.indexOf(stary), utworzPracownika(id, nazwa, stanowisko, telefon));
        zapiszIDajPowiadomienie();
    }

    public void delPracownika(int id) throws ValidationException {
        Pracownik s = znajdzPracownika(id).orElseThrow(() -> new ValidationException("Nie znaleziono pracownika"));
        long otwarte = liczbaOtwartychZgloszen(id);
        if (otwarte > 0) {
            throw new ValidationException(s.nazwa() + " ma jeszcze " + otwarte
                    + " otwartych zgłoszeń. Najpierw przydziel je komuś innemu.");
        }
        if (regulaKonta.test(id)) {
            // R2: konto bez pracownika "przejęłoby" tożsamość kolejnej osoby z tym samym ID
            throw new ValidationException(s.nazwa() + " ma konto użytkownika. Najpierw usuń to konto w zakładce Konta.");
        }
        pracownik.remove(s);
        zapiszIDajPowiadomienie();
    }

    /** Zgłoszenia per pracownik */
    public long liczbaOtwartychZgloszen(int pracownikId) {
        return zgloszenia.stream()
                .filter(r -> r.czyPrzydzielonoPracownika(pracownikId) && r.getStatus().czyOtwarte())
                .count();
    }

    private Pracownik utworzPracownika(int id, String nazwa, String stanowisko, String telefon) throws ValidationException {
        try {
            return new Pracownik(id, nazwa, stanowisko, telefon);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    /**
     * R2: ID nigdy nie jest używane ponownie. Bierzemy pod uwagę także ID z historii zgłoszeń -
     * inaczej nowa osoba "odziedziczyłaby" zgłoszenia usuniętego pracownika o tym samym numerze.
     */
    private int nastepnyIdPracownika() {
        int maksAktywni = pracownik.stream().mapToInt(Pracownik::id).max().orElse(0);
        int maksHistoria = zgloszenia.stream()
                .flatMap(r -> r.getIdPrzydzielonyPracownikId().stream())
                .mapToInt(Integer::intValue).max().orElse(0);
        return Math.max(maksAktywni, maksHistoria) + 1;
    }


    // ===================== magazyn =====================

    public List<PozycjaMagazynowa> getMagazyn() {
        return List.copyOf(magazyn);
    }

    public Optional<PozycjaMagazynowa> znajdzPozycje(int id) {
        return magazyn.stream().filter(i -> i.id() == id).findFirst();
    }

    public String nazwaPozycji(int id) {
        return znajdzPozycje(id).map(PozycjaMagazynowa::nazwa).orElse("pozycja nr " + id);
    }

    public PozycjaMagazynowa addPozycje(String nazwa, KategoriaPozycji kategoria, int naStanie) throws ValidationException {
        PozycjaMagazynowa utworzony = utworzPozycje(nastepnyIdPozycji(), nazwa, kategoria, naStanie);
        magazyn.add(utworzony);
        zapiszIDajPowiadomienie();
        return utworzony;
    }


    public void updatePozycje(int id, String nazwa, KategoriaPozycji kategoria, int naStanie) throws ValidationException {
        PozycjaMagazynowa stary = znajdzPozycje(id).orElseThrow(() -> new ValidationException("Nie znaleziono pozycji"));
        PozycjaMagazynowa zaktualizowany = utworzPozycje(id, nazwa, kategoria, naStanie);
        if (zaktualizowany.kategoria() != stary.kategoria() && czyUzytaWZgloszeniach(id)) {
            throw new ValidationException(stary.nazwa() + ": pozycja jest już użyta w zgłoszeniach - nie można zmienić jej kategorii.");
        }
        int musiZostac = szczytRezerwacji(zaktualizowany);
        if (naStanie < musiZostac) {
            throw new ValidationException(stary.nazwa() + ": zarezerwowano dla otwartych zgłoszeń, w magazynie musi zostać co najmniej "
                    + musiZostac + ".");
        }
        magazyn.set(magazyn.indexOf(stary), zaktualizowany);
        zapiszIDajPowiadomienie();
    }

    public void delPozycje(int id) throws ValidationException {
        PozycjaMagazynowa pozycja = znajdzPozycje(id).orElseThrow(() -> new ValidationException("Nie znaleziono pozycji"));
        if (czyUzytaWZgloszeniach(id)) {
            throw new ValidationException(pozycja.nazwa() + ": pozycja jest użyta w zgłoszeniach i nie można jej usunąć. "
                    + "Ustaw zamiast tego stan na 0.");
        }
        magazyn.remove(pozycja);
        zapiszIDajPowiadomienie();
    }

    /** Sztuki zarezerwowane przez OTWARTE zgłoszenia (wszystkie daty razem) - do tabeli magazynu. */
    public int zarezerwowane(int pozycjaId) {
        return zgloszenia.stream()
                .filter(r -> r.getStatus().czyOtwarte())
                .mapToInt(r -> r.getPrzydzielonaIloscWgPozycji(pozycjaId))
                .sum();
    }

    /**
     * Ile sztuk można jeszcze przydzielić na dany dzień.
     *  - MIERNIK wraca po zgłoszeniu, więc rywalizują o niego tylko zgłoszenia Z TEGO DNIA,
     *  - części zamienne i materiały eksploatacyjne się zużywają, więc rywalizuje o nie każde otwarte zgłoszenie.
     * pomijanyIdZgloszenia = zgłoszenie, które (od nowa) planujemy; jego własny stary przydział się nie liczy.
     */
    public int dostepne(int pozycjaId, LocalDate data, int pomijanyIdZgloszenia) {
        return znajdzPozycje(pozycjaId).map(pozycja -> dostepne(pozycja, data, pomijanyIdZgloszenia)).orElse(0);
    }

    private int dostepne(PozycjaMagazynowa pozycja, LocalDate data, int pomijanyIdZgloszenia) {
        int zajete = zgloszenia.stream()
                .filter(r -> r.getId() != pomijanyIdZgloszenia && r.getStatus().czyOtwarte())
                .filter(r -> !pozycja.kategoria().czyZwrotna() || r.getPlanowanaDate().map(data::equals).orElse(false))
                .mapToInt(r -> r.getPrzydzielonaIloscWgPozycji(pozycja.id()))
                .sum();
        return pozycja.naStanie() - zajete;
    }

    /** Największa liczba sztuk, której otwarte zgłoszenia potrzebują w tym samym momencie = najniższy stan, na jaki możemy pozwolić. */
    private int szczytRezerwacji(PozycjaMagazynowa pozycja) {
        if (!pozycja.kategoria().czyZwrotna()) {
            return zarezerwowane(pozycja.id());
        }
        Map<LocalDate, Integer> naDzien = new HashMap<>();
        for (ZgloszenieSerwisowe r : zgloszenia) {
            if (r.getStatus().czyOtwarte() && r.getPlanowanaDate().isPresent()) {
                naDzien.merge(r.getPlanowanaDate().get(), r.getPrzydzielonaIloscWgPozycji(pozycja.id()), Integer::sum);
            }
        }
        return naDzien.values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    private boolean czyUzytaWZgloszeniach(int pozycjaId) {
        return zgloszenia.stream().anyMatch(r -> r.getPrzydzielonaIloscWgPozycji(pozycjaId) > 0
                || r.getRaport().map(rap -> rap.uzytePozycje().stream().anyMatch(q -> q.pozycjaId() == pozycjaId)).orElse(false));
    }

    private PozycjaMagazynowa utworzPozycje(int id, String nazwa, KategoriaPozycji kategoria, int naStanie)
            throws ValidationException {
        try {
            return new PozycjaMagazynowa(id, nazwa, kategoria, naStanie);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    private int nastepnyIdPozycji() {
        return magazyn.stream().mapToInt(PozycjaMagazynowa::id).max().orElse(0) + 1;
    }


    // ===================== zgłoszenia =====================

    public List<ZgloszenieSerwisowe> getZgloszenia() {
        return List.copyOf(zgloszenia);
    }

    /** Krok 1-2 procesu: zgłoszenie wpływa, a dyspozytor zapisuje szczegóły. */
    public ZgloszenieSerwisowe addZgloszenie(TypZgloszenia typ, String klient, String adres, String telefon,
                                               String sprzet, String opis) throws ValidationException {
        int id = zgloszenia.stream().mapToInt(ZgloszenieSerwisowe::getId).max().orElse(0) + 1;
        ZgloszenieSerwisowe r;
        try {
            r = new ZgloszenieSerwisowe(id, typ, klient, adres, telefon, sprzet, opis, LocalDate.now(zegar));
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
        zgloszenia.add(r);
        zapiszIDajPowiadomienie();
        return r;
    }

    /**
     * Krok 3: wyślij technika i zarezerwuj rzeczy z magazynu.
     * Reguły:
     *  1. zakończonego zgłoszenia nie można przydzielić,
     *  2. przydzielić można tylko osobę z kontem technika,
     *  3. data nie może być w przeszłości,
     *  4. godziny od 1 do 8,
     *  5. jedna osoba nie może mieć więcej niż 8 zaplanowanych godzin jednego dnia,
     *  6. rzeczy z magazynu muszą pasować do typu zgłoszenia (zob. TypZgloszenia) i być wolne tego dnia.
     * Ponowne przydzielenie zastępuje technika, datę i całą listę pozycji.
     */
    public void przydziel(int zgloszenieId, int pracownikId, LocalDate data, int godziny, List<IloscPozycji> pozycje)
            throws ValidationException {
        ZgloszenieSerwisowe r = znajdzZgloszenie(zgloszenieId);
        Pracownik s = znajdzPracownika(pracownikId).orElseThrow(() -> new ValidationException("Wybierz technika"));

        if (!r.getStatus().czyOtwarte()) {
            throw new ValidationException("Zgłoszenie nr " + zgloszenieId + " jest już zakończone.");
        }
        if (!regulaTechnika.test(pracownikId)) {
            throw new ValidationException(s.nazwa() + ": brak konta technika.");
        }
        if (data == null) {
            throw new ValidationException("Wybierz datę");
        }
        if (data.isBefore(LocalDate.now(zegar))) {
            throw new ValidationException("Data nie może być w przeszłości.");
        }
        if (godziny < 1 || godziny > MAKS_GODZIN_NA_DZIEN) {
            throw new ValidationException("Godziny muszą mieścić się między 1 a " + MAKS_GODZIN_NA_DZIEN + ".");
        }
        int juzZaplanowane = planowaneGodziny(pracownikId, data, zgloszenieId);
        if (juzZaplanowane + godziny > MAKS_GODZIN_NA_DZIEN) {
            throw new ValidationException(s.nazwa() + " ma już zaplanowane " + juzZaplanowane + " h w dniu "
                    + data + ". Wolne: " + (MAKS_GODZIN_NA_DZIEN - juzZaplanowane) + " h.");
        }
        List<IloscPozycji> linie = sprawdzPrzydzial(r, data, pozycje);

        // wszystkie reguły spełnione -> dopiero teraz cokolwiek zmieniamy
        r.przydzielDo(pracownikId, data, godziny);
        r.ustawPrzydzialPozycji(linie);
        zapiszIDajPowiadomienie();
    }

    /** Technik, data oraz zarezerwowane rzeczy zostają zwolnione. */
    public void cofnijPrzydzial(int zgloszenieId) throws ValidationException {
        ZgloszenieSerwisowe r = znajdzZgloszenie(zgloszenieId);
        if (r.getStatus() == StatusZgloszenia.ZAKONCZONE) {
            throw new ValidationException("Zakończonemu zgłoszeniu nie można cofnąć przydziału.");
        }
        r.cofnijPrzydzial();
        zapiszIDajPowiadomienie();
    }

    /** Krok 4: technik przyjeżdża do klienta. Rozpocząć może tylko przydzielona osoba. */
    public void rozpocznijPrace(int zgloszenieId, int pracownikId) throws ValidationException {
        ZgloszenieSerwisowe r = znajdzZgloszenie(zgloszenieId);
        sprawdzWlasciciela(r, pracownikId);
        if (r.getStatus() != StatusZgloszenia.PRZYDZIELONE) {
            throw new ValidationException("Rozpocząć można tylko przydzielone zgłoszenie.");
        }
        r.ustawStatus(StatusZgloszenia.W_TOKU);
        zapiszIDajPowiadomienie();
    }

    /**
     * Krok 5: technik składa raport - to także kończy zgłoszenie.
     * Reguły:
     *  1. tylko przydzielony technik, tylko po "Rozpocznij pracę",
     *  2. użyte rzeczy z magazynu muszą pochodzić z przydzielonych i nie więcej niż przydzielono,
     *  3. tekst i godziny muszą być poprawne (zob. RaportSerwisowy).
     * Użyte części zamienne i materiały eksploatacyjne opuszczają magazyn; mierniki wracają do magazynu.
     */
    public void zlozRaport(int zgloszenieId, int pracownikId, String wykonanePrace, RezultatRaportu rezultat, int przepracowaneGodziny,
                           List<IloscPozycji> uzytePozycje) throws ValidationException {
        ZgloszenieSerwisowe r = znajdzZgloszenie(zgloszenieId);
        sprawdzWlasciciela(r, pracownikId);
        if (r.getStatus() != StatusZgloszenia.W_TOKU) {
            throw new ValidationException("Rozpocznij pracę przed złożeniem raportu.");
        }
        List<IloscPozycji> uzyte = sprawdzUzytePozycje(r, uzytePozycje);
        RaportSerwisowy raport = utworzRaport(wykonanePrace, rezultat, przepracowaneGodziny, uzyte);

        // wszystkie reguły spełnione -> dopiero teraz cokolwiek zmieniamy
        for (IloscPozycji q : uzyte) {
            PozycjaMagazynowa pozycja = znajdzPozycje(q.pozycjaId()).orElseThrow();   // sprawdzUzytePozycje już to znalazło
            if (!pozycja.kategoria().czyZwrotna()) {
                magazyn.set(magazyn.indexOf(pozycja), pozycja.zmienStan(pozycja.naStanie() - q.ilosc()));
            }
        }
        r.stworzRaport(raport);
        r.ustawStatus(StatusZgloszenia.ZAKONCZONE);
        zapiszIDajPowiadomienie();
    }

    /**
     * Dyspozytor poprawia tekst, rezultat i godziny złożonego raportu.
     * Użytych pozycji nie można edytować: stan magazynu został już o nie pomniejszony.
     */
    public void edytujRaport(int zgloszenieId, String wykonanePrace, RezultatRaportu rezultat, int przepracowaneGodziny)
            throws ValidationException {
        ZgloszenieSerwisowe r = znajdzZgloszenie(zgloszenieId);
        RaportSerwisowy stary = r.getRaport()
                .orElseThrow(() -> new ValidationException("Zgłoszenie nr " + zgloszenieId + " nie ma jeszcze raportu."));
        try {
            r.stworzRaport(stary.zTekstem(wykonanePrace, rezultat, przepracowaneGodziny));
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
        zapiszIDajPowiadomienie();
    }

    /** Lista "Moja praca": zgłoszenia jednej osoby, uporządkowane wg planowanej daty = harmonogram pracy. */
    public List<ZgloszenieSerwisowe> getHarmonogram(int pracownikId) {
        return zgloszenia.stream()
                .filter(r -> r.czyPrzydzielonoPracownika(pracownikId))
                .sorted(Comparator.comparing((ZgloszenieSerwisowe r) -> r.getPlanowanaDate().orElse(LocalDate.MAX))
                        .thenComparing(ZgloszenieSerwisowe::getId))
                .toList();
    }

    /** Do przeglądu dyspozytora: ile zgłoszeń jest na każdym etapie procesu. */
    public Map<StatusZgloszenia, Long> liczbaWgStatusu() {
        Map<StatusZgloszenia, Long> liczby = new EnumMap<>(StatusZgloszenia.class);
        for (StatusZgloszenia status : StatusZgloszenia.values()) {
            liczby.put(status, 0L);
        }
        zgloszenia.forEach(r -> liczby.merge(r.getStatus(), 1L, Long::sum));
        return liczby;
    }




    // ===================== pomocnicze =====================

    private void sprawdzWlasciciela(ZgloszenieSerwisowe r, int pracownikId) throws ValidationException {
        if (!r.czyPrzydzielonoPracownika(pracownikId)) {
            throw new ValidationException("Zgłoszenie nr " + r.getId() + " nie jest do Ciebie przydzielone.");
        }
    }

    /** Czy każda pozycja jest dozwolona dla tego typu zgłoszenia i wolna tego dnia? Zwraca sprawdzone linie. */
    private List<IloscPozycji> sprawdzPrzydzial(ZgloszenieSerwisowe r, LocalDate data, List<IloscPozycji> pozycje)
            throws ValidationException {
        List<IloscPozycji> linie = new ArrayList<>();
        for (IloscPozycji q : polaczPozycje(pozycje)) {
            PozycjaMagazynowa pozycja = znajdzPozycje(q.pozycjaId())
                    .orElseThrow(() -> new ValidationException("Nie znaleziono pozycji w magazynie"));
            if (!r.getTyp().czyTaKategoriaPozycjiJestOK(pozycja.kategoria())) {
                throw new ValidationException(r.getTyp() + " - dozwolone tylko: "
                        + r.getTyp().opiszPozycje() + ". " + pozycja.nazwa() + " to: "
                        + pozycja.kategoria().toString().toLowerCase() + ".");
            }
            int wolne = dostepne(pozycja, data, r.getId());
            if (q.ilosc() > wolne) {
                throw new ValidationException("Za mało: " + pozycja.nazwa() + " w dniu " + data
                        + ". Wolne: " + Math.max(wolne, 0) + ".");
            }
            linie.add(q);
        }
        return linie;
    }

    private List<IloscPozycji> sprawdzUzytePozycje(ZgloszenieSerwisowe r, List<IloscPozycji> uzyte) throws ValidationException {
        List<IloscPozycji> linie = new ArrayList<>();
        for (IloscPozycji q : polaczPozycje(uzyte)) {
            PozycjaMagazynowa pozycja = znajdzPozycje(q.pozycjaId())
                    .orElseThrow(() -> new ValidationException("Nie znaleziono pozycji w magazynie"));
            int przydzielone = r.getPrzydzielonaIloscWgPozycji(pozycja.id());
            if (q.ilosc() > przydzielone) {
                throw new ValidationException(pozycja.nazwa() + ": przydzielono tylko " + przydzielone + " szt. do tego zgłoszenia.");
            }
            linie.add(q);
        }
        return linie;
    }

    /** Ta sama pozycja dwa razy na liście = jedna linia z dodanymi ilościami. */
    private List<IloscPozycji> polaczPozycje(List<IloscPozycji> pozycje) {
        Map<Integer, Integer> polaczone = new LinkedHashMap<>();
        if (pozycje != null) {
            for (IloscPozycji q : pozycje) {
                polaczone.merge(q.pozycjaId(), q.ilosc(), Integer::sum);
            }
        }
        List<IloscPozycji> wynik = new ArrayList<>();
        polaczone.forEach((pozycjaId, ilosc) -> wynik.add(new IloscPozycji(pozycjaId, ilosc)));
        return wynik;
    }

    private RaportSerwisowy utworzRaport(String wykonanePrace, RezultatRaportu rezultat, int przepracowaneGodziny,
                                         List<IloscPozycji> uzyte) throws ValidationException {
        try {
            return new RaportSerwisowy(wykonanePrace, rezultat, przepracowaneGodziny, LocalDate.now(zegar), uzyte);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    private int planowaneGodziny(int pracownikId, LocalDate data, int pomijanyIdZgloszenia) {
        return zgloszenia.stream()
                .filter(r -> r.getId() != pomijanyIdZgloszenia)          // ponowne przydzielanie tego samego zgłoszenia
                .filter(r -> r.czyPrzydzielonoPracownika(pracownikId) && r.getStatus().czyOtwarte())
                .filter(r -> r.getPlanowanaDate().map(data::equals).orElse(false))
                .mapToInt(ZgloszenieSerwisowe::getPlanowaneGodziny)
                .sum();
    }

    private ZgloszenieSerwisowe znajdzZgloszenie(int id) throws ValidationException {
        return zgloszenia.stream()
                .filter(r -> r.getId() == id)
                .findFirst()
                .orElseThrow(() -> new ValidationException("Zgłoszenie nr " + id + " nie znaleziono"));
    }
}
