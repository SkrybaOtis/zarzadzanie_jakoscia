package com.example.servicedesk.repozytorium;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Testy własności formatu CSV - odpowiednik test_08 (Hypothesis) z TaxLab.
 *
 * Własność: podzielLinie(polaczLinie(pola)) == pola  ("zapis i odczyt to operacje odwrotne")
 * dla DOWOLNYCH tekstów - także zawierających separator ';', ukośnik '\' i nowe linie.
 * Hypothesis generuje dane sam; tutaj generator jest napisany ręcznie z ustalonym ziarnem (seed),
 * więc każdy przebieg sprawdza te same 500 przypadków i ewentualny błąd da się powtórzyć.
 */
@DisplayName("T08 Własności formatu CSV (zapis/odczyt)")
class T08_WlasnosciCsvTest {

    private static final String ALFABET = "ab ;\\\nnzż:,'\"\t";
    private static final int LICZBA_PRZYPADKOW = 500;

    static Stream<Arguments> losoweWiersze() {
        Random los = new Random(20301214L);
        return IntStream.range(0, LICZBA_PRZYPADKOW).mapToObj(i -> {
            int liczbaPol = 1 + los.nextInt(6);
            List<String> pola = IntStream.range(0, liczbaPol).mapToObj(j -> losowyTekst(los)).toList();
            return Arguments.of(pola);
        });
    }

    private static String losowyTekst(Random los) {
        StringBuilder sb = new StringBuilder();
        int dlugosc = los.nextInt(12);
        for (int i = 0; i < dlugosc; i++) {
            sb.append(ALFABET.charAt(los.nextInt(ALFABET.length())));
        }
        return sb.toString();
    }

    @ParameterizedTest
    @MethodSource("losoweWiersze")
    @DisplayName("Własność: odczyt(zapis(pola)) == pola, a zapisana linia jest jedną linią pliku")
    void zapisIOdczytSaOdwrotne(List<String> pola) {
        String linia = FormatCsv.polaczLinie(pola);

        assertFalse(linia.contains("\n"), "zapisana linia nie może zawierać znaku nowej linii");
        assertEquals(pola, FormatCsv.podzielLinie(linia));
    }

    @ParameterizedTest(name = "trudny przypadek: [{0}]")
    @ValueSource(strings = {"", ";", ";;;", "\\", "\\\\", "\\n", "koniec\\", "linia1\nlinia2", "a\\;b", "\\;"})
    @DisplayName("Ręcznie wybrane trudne przypadki (separator, ukośnik na końcu, sekwencje ucieczki)")
    void trudnePrzypadki(String tekst) {
        List<String> pola = List.of("przed", tekst, "po");

        assertEquals(pola, FormatCsv.podzielLinie(FormatCsv.polaczLinie(pola)));
    }

    @Test
    @DisplayName("Znak \\r jest celowo usuwany (pliki z Windows), a null zapisuje się jako pusty tekst")
    void udokumentowaneWyjatkiOdWlasnosci() {
        java.util.ArrayList<String> zNullem = new java.util.ArrayList<>();
        zNullem.add(null);
        zNullem.add("x");

        assertEquals(List.of("a\nb"), FormatCsv.podzielLinie(FormatCsv.polaczLinie(List.of("a\r\nb"))));
        assertEquals(List.of("", "x"), FormatCsv.podzielLinie(FormatCsv.polaczLinie(zNullem)));
    }
}
