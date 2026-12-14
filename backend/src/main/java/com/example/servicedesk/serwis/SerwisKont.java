package com.example.servicedesk.serwis;


import com.example.servicedesk.modele.Rola;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.repozytorium.RepozytoriumUzytkownikow;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * UI wywołuje metodę, a jeśli coś jest nie tak to wraca ValidationException.
 *
 * Reguły:
 *  1. przy pierwszym uruchomieniu nie ma kont -> pierwsze musi być ADMINISTRATOREM,
 *  2. nazwy użytkowników są unikalne (bez rozróżniania wielkości liter),
 *  3. hasło: co najmniej 12 znaków, wpisane dwa razy tak samo,
 *  4. TECHNIK i DYSPOZYTOR są powiązani z dokładnie jednym pracownikiem (jedno konto na osobę),
 *  5. nikt nie może usunąć własnego konta -> zawsze zostaje co najmniej jeden administrator,
 *  6. konta technika z niezakończoną pracą nie można usunąć -> praca nie miałaby właściciela.
 */
public class SerwisKont {
    public static final int MIN_DLUGOSC_HASLA = 12;
    private static final String BLEDNY_LOGIN = "Błędna nazwa użytkownika lub hasło.";

    private final RepozytoriumUzytkownikow repoUzytkownikow;
    private final ServiceDesk biuro;   // aby sprawdzić, czy powiązany pracownik naprawdę istnieje
    private final List<KontoUzytkownika> konta;

    SerwisKont(RepozytoriumUzytkownikow repoUzytkownikow, ServiceDesk biuro) throws IOException {
        this.repoUzytkownikow = repoUzytkownikow;
        this.biuro = biuro;
        this.konta = new ArrayList<>(repoUzytkownikow.wczytajWszystko());
    }

    // ===================== logowanie =====================

    /** true = nikt nie może się jeszcze zalogować, aplikacja musi poprosić o pierwszego administratora. */
    public boolean wymagaPierwszegoAdministratora() {
        return konta.isEmpty();
    }

    public KontoUzytkownika utworzPierwszegoAdministratora(String nazwaUzytkownika, String haslo, String repeat) throws ValidationException {
        if (!wymagaPierwszegoAdministratora()) {
            throw new ValidationException("Administrator już istnieje. Zaloguj się.");
        }
        return utworzKonto(nazwaUzytkownika, haslo, repeat, Rola.ADMINISTRATOR, null);
    }

    public KontoUzytkownika zaloguj(String nazwaUzytkownika, String haslo) throws ValidationException {
        KontoUzytkownika konto = znajdzKonto(nazwaUzytkownika)
                .filter(a -> HasherHasel.pasuje(haslo == null ? "" : haslo, a.hasloHash()))
                .orElseThrow(() -> new ValidationException(BLEDNY_LOGIN));

        // powiązane z pracownikiem, który został w międzyczasie usunięty
        if (konto.powiazanyPracownikId().isPresent() && biuro.znajdzPracownika(konto.pracownikId()).isEmpty()) {
            throw new ValidationException("Twój rekord pracownika został usunięty. Zapytaj administratora.");
        }
        return konto;
    }

    // ===================== technicy =====================

    public boolean czyTechnik(int pracownikId) {
        return konta.stream().anyMatch(a -> a.rola() == Rola.TECHNIK && a.powiazanyPracownikId().orElse(-1) == pracownikId);
    }

    /** R2: czy z tym pracownikiem jest powiązane jakiekolwiek konto (technika lub dyspozytora). */
    public boolean czyMaKonto(int pracownikId) {
        return konta.stream().anyMatch(a -> a.powiazanyPracownikId().orElse(-1) == pracownikId);
    }

    public List<Pracownik> getTechnikow() {
        return konta.stream()
                .filter(a -> a.rola() == Rola.TECHNIK)
                .flatMap(a -> a.powiazanyPracownikId().flatMap(biuro::znajdzPracownika).stream())
                .sorted(Comparator.comparing(Pracownik::nazwa))
                .toList();
    }

    // ===================== konta (administrator) =====================

    public List<KontoUzytkownika> getKonta() {
        return List.copyOf(konta);
    }

    public Optional<KontoUzytkownika> znajdzKonto(String nazwaUzytkownika) {
        if (nazwaUzytkownika == null) return Optional.empty();
        String zadane = nazwaUzytkownika.trim().toLowerCase(java.util.Locale.ROOT);
        return konta.stream().filter(a -> a.nazwaUzytkownika().equals(zadane)).findFirst();
    }

    /** pracownikId może być null (administrator, który nie jest pracownikiem). */
    public KontoUzytkownika utworzKonto(String nazwaUzytkownika, String haslo, String repeat, Rola rola, Integer pracownikId)
            throws ValidationException {
        sprawdzNoweHaslo(haslo, repeat);
        if (pracownikId != null) {
            Pracownik s = biuro.znajdzPracownika(pracownikId).orElseThrow(() -> new ValidationException("Nie znaleziono pracownika"));
            if (konta.stream().anyMatch(a -> pracownikId.equals(a.pracownikId()))) {
                throw new ValidationException(s.nazwa() + " ma już konto.");
            }
        }
        KontoUzytkownika utworzony = noweKonto(nazwaUzytkownika, HasherHasel.zahaszuj(haslo), rola, pracownikId);
        if (znajdzKonto(utworzony.nazwaUzytkownika()).isPresent()) {
            throw new ValidationException("Nazwa użytkownika \"" + utworzony.nazwaUzytkownika() + "\" jest już zajęta.");
        }
        List<KontoUzytkownika> nowe = new ArrayList<>(konta);
        nowe.add(utworzony);
        zapiszIZastosuj(nowe);
        return utworzony;
    }

    /** Użytkownik zmienia SWOJE WŁASNE hasło - musi znać stare. */
    public void zmienHaslo(String nazwaUzytkownika, String stareHaslo, String noweHaslo, String repeat)
            throws ValidationException {
        KontoUzytkownika stary = znajdzKonto(nazwaUzytkownika).orElseThrow(() -> new ValidationException("Nie znaleziono konta"));
        if (!HasherHasel.pasuje(stareHaslo == null ? "" : stareHaslo, stary.hasloHash())) {
            throw new ValidationException("Aktualne hasło jest błędne.");
        }
        zastapHaslo(stary, noweHaslo, repeat);
    }

    /** Administrator ustawia nowe hasło komuś, kto zapomniał swojego. */
    public void resetujHaslo(String nazwaUzytkownika, String noweHaslo, String repeat) throws ValidationException {
        KontoUzytkownika stary = znajdzKonto(nazwaUzytkownika).orElseThrow(() -> new ValidationException("Wybierz konto"));
        zastapHaslo(stary, noweHaslo, repeat);
    }

    public void usunKonto(String nazwaUzytkownika, KontoUzytkownika biezacyUzytkownik) throws ValidationException {
        KontoUzytkownika a = znajdzKonto(nazwaUzytkownika).orElseThrow(() -> new ValidationException("Wybierz konto"));
        if (a.nazwaUzytkownika().equals(biezacyUzytkownik.nazwaUzytkownika())) {
            // aplikacja nigdy nie zostanie bez administratora
            throw new ValidationException("Nie możesz usunąć własnego konta.");
        }
        long otwarte = a.rola() == Rola.TECHNIK ? biuro.liczbaOtwartychZgloszen(a.pracownikId()) : 0;
        if (otwarte > 0) {
            throw new ValidationException(a.nazwaUzytkownika() + " ma jeszcze " + otwarte
                    + " otwartych zgłoszeń. Najpierw przydziel je komuś innemu.");
        }
        List<KontoUzytkownika> nowe = new ArrayList<>(konta);
        nowe.remove(a);
        zapiszIZastosuj(nowe);
    }

    // ===================== pomocnicze =====================

    private void zastapHaslo(KontoUzytkownika stary, String noweHaslo, String repeat) throws ValidationException {
        sprawdzNoweHaslo(noweHaslo, repeat);
        KontoUzytkownika zaktualizowany = noweKonto(stary.nazwaUzytkownika(), HasherHasel.zahaszuj(noweHaslo), stary.rola(), stary.pracownikId());
        List<KontoUzytkownika> nowe = new ArrayList<>(konta);
        nowe.set(nowe.indexOf(stary), zaktualizowany);
        zapiszIZastosuj(nowe);
    }

    private void sprawdzNoweHaslo(String haslo, String repeat) throws ValidationException {
        if (haslo == null || haslo.length() < MIN_DLUGOSC_HASLA) {
            throw new ValidationException("Hasło musi mieć co najmniej " + MIN_DLUGOSC_HASLA + " znaków.");
        }
        if (!haslo.equals(repeat)) {
            throw new ValidationException("Hasła nie są takie same.");
        }
    }

    private KontoUzytkownika noweKonto(String nazwaUzytkownika, String hash, Rola rola, Integer pracownikId)
            throws ValidationException {
        try {
            return new KontoUzytkownika(nazwaUzytkownika, hash, rola, pracownikId);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(e.getMessage());
        }
    }

    /**
     * R3 (konta): najpierw zapis NOWEJ listy na dysk, dopiero potem zmiana w pamięci.
     * Gdy zapis się nie uda, lista w pamięci zostaje taka jak przed operacją.
     */
    private void zapiszIZastosuj(List<KontoUzytkownika> nowe) {
        try {
            repoUzytkownikow.zapiszWszystko(nowe);
        } catch (IOException e) {
            throw new UncheckedIOException("Nie udało się zapisać kont - zmiana została wycofana: " + e.getMessage(), e);
        }
        konta.clear();
        konta.addAll(nowe);
    }
}
