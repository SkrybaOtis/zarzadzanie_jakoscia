package com.example.servicedesk.serwis;


import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.modele.Pracownik;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Buduje czytelne raporty tekstowe i zapisuje je do pliku wybranego przez użytkownika.
 * Budowanie tekstu i zapis pliku to osobne metody:
 * część tekstowa jest łatwa do przetestowania, część plikowa to jedna linia.
 */
public class SerwisEksportu {
    private static final DateTimeFormatter FORMAT_DATY = DateTimeFormatter.ofPattern("EEE dd.MM.yyyy");
    private static final String LINIA = "-".repeat(50);

    /**
     * Cała historia jednego zgłoszenia: szczegóły, przydzielone pozycje i - jeśli istnieje - raport.
     * nazwaPozycji zamienia id pozycji na nazwę (wywołujący zna magazyn, ta klasa nie).
     */
    public String raportZgloszenia(ZgloszenieSerwisowe r, Pracownik wykonawca, Function<Integer, String> nazwaPozycji) {
        StringBuilder sb = new StringBuilder();
        sb.append("ZGŁOSZENIE SERWISOWE nr ").append(r.getId()).append('\n').append(LINIA).append('\n');
        sb.append("Typ:         ").append(r.getTyp()).append('\n');
        sb.append("Status:      ").append(r.getStatus()).append('\n');
        sb.append("Klient:      ").append(r.getNazwaKlienta()).append('\n');
        sb.append("Adres:       ").append(r.getAdres()).append('\n');
        sb.append("Telefon:     ").append(r.getTelefon().isEmpty() ? "-" : r.getTelefon()).append('\n');
        sb.append("Sprzęt:      ").append(r.getSprzet()).append('\n');
        sb.append("Utworzono:   ").append(r.getDataUtworzenia()).append('\n');
        sb.append("Technik:     ").append(wykonawca == null ? "-" : wykonawca.nazwa()).append('\n');
        sb.append("Termin:      ").append(r.getPlanowanaDate()
                .map(d -> d.format(FORMAT_DATY) + ", " + r.getPlanowaneGodziny() + " h").orElse("-")).append('\n');
        sb.append("Pozycje:     ").append(liniaPozycji(r.getPrzydzielonePozycje(), nazwaPozycji)).append('\n');
        sb.append('\n').append("Opis:").append('\n').append(r.getOpis()).append('\n');

        sb.append('\n').append("RAPORT SERWISOWY").append('\n').append(LINIA).append('\n');
        if (r.getRaport().isEmpty()) {
            sb.append("Brak raportu.\n");
        } else {
            RaportSerwisowy raport = r.getRaport().get();
            sb.append("Sporządzono: ").append(raport.dataRaportu()).append('\n');
            sb.append("Rezultat:    ").append(raport.rezultat()).append('\n');
            sb.append("Czas pracy:  ").append(raport.przepracowaneGodziny()).append(" h\n");
            sb.append("Użyte:       ").append(liniaPozycji(raport.uzytePozycje(), nazwaPozycji)).append('\n');
            sb.append('\n').append("Wykonane prace:").append('\n').append(raport.wykonanePrace()).append('\n');
        }
        return sb.toString();
    }

    public String raportHarmonogramu(Pracownik pracownik, List<ZgloszenieSerwisowe> harmonogram) {
        // TreeMap = klucze posortowane -> dni wychodzą w kolejności kalendarzowej
        Map<LocalDate, List<ZgloszenieSerwisowe>> wgDni = new TreeMap<>();
        for (ZgloszenieSerwisowe r : harmonogram) {
            if (r.getStatus().czyOtwarte() && r.getPlanowanaDate().isPresent()) {
                wgDni.computeIfAbsent(r.getPlanowanaDate().get(), d -> new ArrayList<>()).add(r);
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("HARMONOGRAM PRACY: ").append(pracownik.nazwa()).append('\n').append(LINIA).append('\n');
        if (wgDni.isEmpty()) {
            sb.append("Brak zaplanowanych otwartych zgłoszeń.\n");
        }
        for (Map.Entry<LocalDate, List<ZgloszenieSerwisowe>> dzien : wgDni.entrySet()) {
            int suma = dzien.getValue().stream().mapToInt(ZgloszenieSerwisowe::getPlanowaneGodziny).sum();
            sb.append('\n').append(dzien.getKey().format(FORMAT_DATY)).append("  (").append(suma).append(" h)\n");
            for (ZgloszenieSerwisowe r : dzien.getValue()) {
                sb.append(String.format("  #%-4d %-12s %2d h  %s, %s%n",
                        r.getId(), r.getTyp(), r.getPlanowaneGodziny(), r.getNazwaKlienta(), r.getAdres()));
            }
        }
        return sb.toString();
    }

    public void zapiszDoPliku(String tekst, Path plik) throws IOException {
        Files.writeString(plik, tekst, StandardCharsets.UTF_8);
    }

    private String liniaPozycji(List<IloscPozycji> pozycje, Function<Integer, String> nazwaPozycji) {
        if (pozycje.isEmpty()) {
            return "-";
        }
        List<String> czesci = new ArrayList<>();
        for (IloscPozycji q : pozycje) {
            czesci.add(nazwaPozycji.apply(q.pozycjaId()) + " x " + q.ilosc());
        }
        return String.join(", ", czesci);
    }
}
