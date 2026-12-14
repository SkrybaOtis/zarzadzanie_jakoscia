package com.example.servicedesk.modele;


import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Zgłoszenie od klienta, które Dyspozytor przyjął i opisał:
 *      - co trzeba zrobić,
 *      - gdzie (lokal klienta),
 *      - kto tam jedzie,
 *      - jakie pozycje z magazynu jadą z nim
 * (po zakończeniu obsługi zgłoszenia -> raport)
 *
 * Pola, które nigdy się nie zmieniają, są final.
 * Pola zmieniające się w trakcie życia zgłoszenia (status, przydział, pozycje, raport) mają metody,
 * które powinny być wywoływane tylko na backendzie.
 */

public class ZgloszenieSerwisowe {
    private final int id;
    private final TypZgloszenia typ;
    private final String nazwaKlienta;
    private final String adres;
    private final String telefon; // (może być pusty)
    private final String sprzet;
    private final String opis;
    private final LocalDate dataUtworzenia;

    private StatusZgloszenia status;
    private Integer przydzielonyPracownikId;   // null = nikt jeszcze nie przydzielony
    private LocalDate planowanaData;
    private int planowaneGodziny;
    private List<IloscPozycji> przydzielonePozycje = List.of();   // zarezerwowane w magazynie dla tego zgłoszenia
    private RaportSerwisowy raport;

    public ZgloszenieSerwisowe(int id, TypZgloszenia typ, String nazwaKlienta, String adres, String telefon,
                               String sprzet, String opis, LocalDate dataUtworzenia) {
        if (typ == null) throw new IllegalArgumentException("Typ jest wymagany");
        if (nazwaKlienta == null || nazwaKlienta.isBlank()) throw new IllegalArgumentException("Klient jest wymagany");
        if (adres == null || adres.isBlank()) throw new IllegalArgumentException("Adres jest wymagany");
        if (sprzet == null || sprzet.isBlank()) throw new IllegalArgumentException("Sprzęt jest wymagany");
        this.id = id;
        this.typ = typ;
        this.nazwaKlienta = nazwaKlienta.trim();
        this.adres = adres.trim();
        this.telefon = telefon == null ? "" : telefon.trim();
        this.sprzet = sprzet.trim();
        this.opis = opis == null ? "" : opis.trim();
        this.dataUtworzenia = dataUtworzenia;
        this.status = StatusZgloszenia.NOWE;
    }

    // ---------- zmiany stanu ----------

    public void przydzielDo(int pracownikId, LocalDate data, int godziny) {
        this.przydzielonyPracownikId = pracownikId;
        this.planowanaData = data;
        this.planowaneGodziny = godziny;
        if (status == StatusZgloszenia.NOWE) status = StatusZgloszenia.PRZYDZIELONE;
    }

    /** Powrót do "nikt nie jedzie" -> technik, data ORAZ zarezerwowane pozycje zostają zwolnione. */
    public void cofnijPrzydzial() {
        this.przydzielonyPracownikId = null;
        this.planowanaData = null;
        this.planowaneGodziny = 0;
        this.przydzielonePozycje = List.of();
        this.status = StatusZgloszenia.NOWE;
    }

    public void ustawStatus(StatusZgloszenia status) {
        this.status = status;
    }

    public void ustawPrzydzialPozycji(List<IloscPozycji> pozycje) {
        this.przydzielonePozycje = List.copyOf(pozycje);
    }

    public void stworzRaport(RaportSerwisowy raport) {
        this.raport = raport;
    }

    // ---------- gettery ----------

    public int getId() { return id; }
    public TypZgloszenia getTyp() { return typ; }
    public String getNazwaKlienta() { return nazwaKlienta; }
    public String getAdres() { return adres; }
    public String getTelefon() { return telefon; }
    public String getSprzet() { return sprzet; }
    public String getOpis() { return opis; }
    public LocalDate getDataUtworzenia() { return dataUtworzenia; }
    public StatusZgloszenia getStatus() { return status; }
    public Optional<Integer> getIdPrzydzielonyPracownikId() { return Optional.ofNullable(przydzielonyPracownikId); }
    public Optional<LocalDate> getPlanowanaDate() { return Optional.ofNullable(planowanaData); }
    public int getPlanowaneGodziny() { return planowaneGodziny; }
    public List<IloscPozycji> getPrzydzielonePozycje() { return przydzielonePozycje; }
    public Optional<RaportSerwisowy> getRaport() { return Optional.ofNullable(raport); }

    public boolean czyPrzydzielonoPracownika(int pracownikId) {
        return przydzielonyPracownikId != null && przydzielonyPracownikId == pracownikId;
    }

    public int getPrzydzielonaIloscWgPozycji(int pozycjaId) {
        return przydzielonePozycje.stream()
                .filter(q -> q.pozycjaId() == pozycjaId)
                .mapToInt(IloscPozycji::ilosc)
                .sum();
    }
}
