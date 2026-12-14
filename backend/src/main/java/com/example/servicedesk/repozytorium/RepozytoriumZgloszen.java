package com.example.servicedesk.repozytorium;


import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.StatusZgloszenia;
import com.example.servicedesk.modele.TypZgloszenia;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Jedna linia = jedno zgłoszenie, z przydzielonymi pozycjami i (jeśli zakończone) raportem.
 * Lista pozycji jest zapisana w JEDNYM polu: "3:2,7:1" = 2 sztuki pozycji 3 i 1 sztuka pozycji 7.
 */

public class RepozytoriumZgloszen {
    private static final String NAGLOWEK =
            "id;typ;klient;adres;telefon;sprzet;opis;dataUtworzenia;status;pracownikId;planowanaData;planowaneGodziny;"
                    + "pozycje;raportPrace;raportRezultat;raportGodziny;raportData;raportPozycje";

    private final PlikDanych plik;

    public RepozytoriumZgloszen(Path folderDanych) {
        this.plik = new PlikDanych(folderDanych.resolve("zgloszenia.csv"), NAGLOWEK);
    }

    public List<ZgloszenieSerwisowe> wczytajWszystko() throws IOException {
        List<ZgloszenieSerwisowe> wynik = new ArrayList<>();
        for (List<String> f : plik.wczytajWiersze()) {
            ZgloszenieSerwisowe r = new ZgloszenieSerwisowe(
                    Integer.parseInt(f.get(0)),
                    TypZgloszenia.valueOf(f.get(1)),       // enum zapisany przez name(): "AWARIA"
                    f.get(2), f.get(3), f.get(4), f.get(5), f.get(6),
                    LocalDate.parse(f.get(7)));
            if (!f.get(9).isEmpty()) {
                r.przydzielDo(Integer.parseInt(f.get(9)), LocalDate.parse(f.get(10)), Integer.parseInt(f.get(11)));
            }
            r.ustawPrzydzialPozycji(parsujPozycje(f.get(12)));
            r.ustawStatus(StatusZgloszenia.valueOf(f.get(8)));
            if (!f.get(13).isEmpty()) {
                r.stworzRaport(new RaportSerwisowy(f.get(13), RezultatRaportu.valueOf(f.get(14)),
                        Integer.parseInt(f.get(15)), LocalDate.parse(f.get(16)), parsujPozycje(f.get(17))));
            }
            wynik.add(r);
        }
        return wynik;
    }

    public void zapiszWszystko(List<ZgloszenieSerwisowe> zgloszenia) throws IOException {
        przygotujZapis(zgloszenia).zatwierdz();
    }

    public PrzygotowanyZapis przygotujZapis(List<ZgloszenieSerwisowe> zgloszenia) throws IOException {
        List<List<String>> wiersze = new ArrayList<>();
        for (ZgloszenieSerwisowe r : zgloszenia) {
            wiersze.add(List.of(
                    String.valueOf(r.getId()),
                    r.getTyp().name(),
                    r.getNazwaKlienta(),
                    r.getAdres(),
                    r.getTelefon(),
                    r.getSprzet(),
                    r.getOpis(),
                    r.getDataUtworzenia().toString(),
                    r.getStatus().name(),
                    r.getIdPrzydzielonyPracownikId().map(String::valueOf).orElse(""),
                    r.getPlanowanaDate().map(LocalDate::toString).orElse(""),
                    String.valueOf(r.getPlanowaneGodziny()),
                    pozycjeNaTekst(r.getPrzydzielonePozycje()),
                    r.getRaport().map(RaportSerwisowy::wykonanePrace).orElse(""),
                    r.getRaport().map(rap -> rap.rezultat().name()).orElse(""),
                    r.getRaport().map(rap -> String.valueOf(rap.przepracowaneGodziny())).orElse(""),
                    r.getRaport().map(rap -> rap.dataRaportu().toString()).orElse(""),
                    r.getRaport().map(rap -> pozycjeNaTekst(rap.uzytePozycje())).orElse("")));
        }
        return plik.przygotuj(wiersze);
    }

    // ===================== listy pozycji =====================

    private static String pozycjeNaTekst(List<IloscPozycji> pozycje) {
        List<String> czesci = new ArrayList<>();
        for (IloscPozycji q : pozycje) {
            czesci.add(q.pozycjaId() + ":" + q.ilosc());
        }
        return String.join(",", czesci);
    }

    private static List<IloscPozycji> parsujPozycje(String tekst) {
        List<IloscPozycji> pozycje = new ArrayList<>();
        if (tekst.isEmpty()) {
            return pozycje;
        }
        for (String czesc : tekst.split(",")) {
            String[] para = czesc.split(":");
            pozycje.add(new IloscPozycji(Integer.parseInt(para[0]), Integer.parseInt(para[1])));
        }
        return pozycje;
    }
}
