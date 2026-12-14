package com.example.servicedesk.serwis;

import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.modele.Rola;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Konta, logowanie i role - cecha jakości Security (ISO/IEC 25010).
 * W TaxLab odpowiada temu część test_10 (401/403 - brak identyfikacji / brak uprawnień).
 */
@DisplayName("T10 Konta i bezpieczeństwo dostępu")
class T10_KontaTest {

    @TempDir
    Path folder;

    SrodowiskoTestowe s;

    @BeforeEach
    void przygotuj() throws Exception {
        s = new SrodowiskoTestowe(folder);
    }

    @Test
    @DisplayName("Pierwszy administrator może się zalogować; konto nie jest powiązane z pracownikiem")
    void pierwszyAdministrator() throws Exception {
        s.konta.utworzPierwszegoAdministratora("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO);

        KontoUzytkownika k = s.konta.zaloguj("admin", SrodowiskoTestowe.HASLO);

        assertTrue(k.czyAdministrator());
        assertTrue(k.powiazanyPracownikId().isEmpty());
    }

    @Test
    @DisplayName("Logowanie toleruje spacje wokół nazwy użytkownika")
    void spacjeWokolLoginu() throws Exception {
        s.technik("Tomasz Technik", "tomasz");

        assertDoesNotThrow(() -> s.konta.zaloguj("  tomasz  ", SrodowiskoTestowe.HASLO));
    }

    @Test
    @DisplayName("Zmiana hasła: stare przestaje działać, nowe działa")
    void zmianaHasla() throws Exception {
        s.technik("Tomasz Technik", "tomasz");

        s.konta.zmienHaslo("tomasz", SrodowiskoTestowe.HASLO, "NoweHasloDlugie1", "NoweHasloDlugie1");

        assertThrows(ValidationException.class, () -> s.konta.zaloguj("tomasz", SrodowiskoTestowe.HASLO));
        assertDoesNotThrow(() -> s.konta.zaloguj("tomasz", "NoweHasloDlugie1"));
    }

    @Test
    @DisplayName("Reset hasła przez administratora zachowuje rolę i powiązanie z pracownikiem")
    void resetHasla() throws Exception {
        Pracownik t = s.technik("Tomasz Technik", "tomasz");

        s.konta.resetujHaslo("tomasz", "ResetowaneHaslo1", "ResetowaneHaslo1");

        KontoUzytkownika k = s.konta.zaloguj("tomasz", "ResetowaneHaslo1");
        assertEquals(Rola.TECHNIK, k.rola());
        assertEquals(t.id(), k.pracownikId());
        assertThrows(ValidationException.class, () -> s.konta.resetujHaslo("tomasz", "krotkie", "krotkie"));
    }

    @Test
    @DisplayName("Lista techników zawiera tylko osoby z kontem TECHNIK, alfabetycznie")
    void listaTechnikow() throws Exception {
        Pracownik zenon = s.technik("Zenon Technik", "zenon");
        Pracownik adam = s.technik("Adam Technik", "adam");
        Pracownik dyspozytor = s.dyspozytor("Daria Dyspozytor", "daria");

        List<Pracownik> technicy = s.konta.getTechnikow();

        assertEquals(List.of(adam, zenon), technicy);
        assertFalse(s.konta.czyTechnik(dyspozytor.id()));
    }

    @Test
    @DisplayName("Usunięte konto nie może się zalogować")
    void usunieteKonto() throws Exception {
        KontoUzytkownika admin = s.konta.utworzKonto("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.ADMINISTRATOR, null);
        s.technik("Tomasz Technik", "tomasz");

        s.konta.usunKonto("tomasz", admin);

        assertThrows(ValidationException.class, () -> s.konta.zaloguj("tomasz", SrodowiskoTestowe.HASLO));
    }

    @Test
    @DisplayName("toString konta nie ujawnia hasha hasła (np. w logach lub liście wyboru)")
    void toStringBezHasha() throws Exception {
        KontoUzytkownika k = s.konta.utworzKonto("admin", SrodowiskoTestowe.HASLO, SrodowiskoTestowe.HASLO, Rola.ADMINISTRATOR, null);

        assertEquals("admin", k.toString());
        assertFalse(k.toString().contains(k.hasloHash()));
    }
}
