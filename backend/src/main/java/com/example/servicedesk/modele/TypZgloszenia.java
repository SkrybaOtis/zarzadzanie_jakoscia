package com.example.servicedesk.modele;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Typ zgłoszenia jest przypisywany przez dyspozytora po rozmowie z klientem
 * Każdy typ wymaga użycia innych rzeczy z magazynu:
 *   AWARIA       -> mierniki, części zamienne
 *   DIAGNOSTYKA  -> mierniki
 *   KONSERWACJA  -> mierniki, materiały eksploatacyjne
 * Reguła jest TUTAJ, obok typów, więc jest jedno miejsce do zmiany.
 */

public enum TypZgloszenia {
    AWARIA("Awaria", EnumSet.of(KategoriaPozycji.MIERNIK, KategoriaPozycji.CZESC_ZAMIENNA)),
    DIAGNOSTYKA("Diagnostyka", EnumSet.of(KategoriaPozycji.MIERNIK)),
    KONSERWACJA("Konserwacja", EnumSet.of(KategoriaPozycji.MIERNIK, KategoriaPozycji.MATERIAL_EKSPLOATACYJNY));

    private final String etykieta;
    private final Set<KategoriaPozycji> przypisaneKategoriePozycji; // Chodzi o to jakie kategorie rzeczy magazynowych są przypisane danemu typowi zgłoszenia

    TypZgloszenia(String etykieta, Set<KategoriaPozycji> przypisaneKategoriePozycji) {
        this.etykieta = etykieta;
        this.przypisaneKategoriePozycji = przypisaneKategoriePozycji;
    }

    public boolean czyTaKategoriaPozycjiJestOK(KategoriaPozycji kategoriaPozycji) {
        return przypisaneKategoriePozycji.contains(kategoriaPozycji);
    }

    /** Do komunikatów i podpowiedzi w interfejsie, np. "Miernik, Część zamienna". */
    public String opiszPozycje() {
        return przypisaneKategoriePozycji.stream().map(KategoriaPozycji::toString).collect(Collectors.joining(", "));
    }

    /** Nadpisane pod UI (ComboBox, tabela, itd.) */
    @Override
    public String toString() {
        return etykieta;
    }
}
