package com.example.servicedesk.repozytorium;


import java.util.ArrayList;
import java.util.List;

/**
 * Dla plików z podzialem ';'.
 * Problem: opis może mieć ';' lub nową linię -> brzmi jak przepis na małą katastrofę.
 * Rozwiązanie: zapis/odczyt -> zmiana znaków
 *   \  -> \\
 *   ;  -> \;
 *   nowa linia -> \n
 */
final class FormatCsv {
    static final char SEPARATOR = ';';

    private FormatCsv() { }

    static String polaczLinie(List<String> pola) {
        List<String> poFormacieZnakowSpecjalnych = new ArrayList<>();
        for (String pole : pola) {
            poFormacieZnakowSpecjalnych.add(zmienZnakiSpecjalne(pole));
        }
        return String.join(String.valueOf(SEPARATOR), poFormacieZnakowSpecjalnych);
    }

    static List<String> podzielLinie(String linia) {
        List<String> pola = new ArrayList<>();
        StringBuilder biezacy = new StringBuilder();
        for (int i = 0; i < linia.length(); i++) {
            char c = linia.charAt(i);
            if (c == '\\' && i + 1 < linia.length()) {
                char next = linia.charAt(++i);
                biezacy.append(next == 'n' ? '\n' : next);
            } else if (c == SEPARATOR) {
                pola.add(biezacy.toString());
                biezacy.setLength(0);
            } else {
                biezacy.append(c);
            }
        }
        pola.add(biezacy.toString());
        return pola;
    }

    private static String zmienZnakiSpecjalne(String wartosc) {
        if (wartosc == null) return "";
        return wartosc.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace("\r", "")
                .replace("\n", "\\n");
    }
}
