package com.example.servicedesk.modele;

/**
 * Jeden rodzaj pozycji w magazynie i ile mamy sztuk.
 * To Rekord, więc aby zmienić stan, tworzymy nową PozycjeMagazynowa z tym samym id.
 */

public record PozycjaMagazynowa(int id, String nazwa, KategoriaPozycji kategoria, int naStanie) {

    public PozycjaMagazynowa {
        if (nazwa == null || nazwa.isBlank()) {
            throw new IllegalArgumentException("Nazwa pozycji jest wymagana");
        }
        nazwa = nazwa.trim();
        if (kategoria == null) {
            throw new IllegalArgumentException("Wybierz kategorię");
        }
        if (naStanie < 0) {
            throw new IllegalArgumentException("Stan magazynowy nie może być ujemny");
        }
    }

    public PozycjaMagazynowa zmienStan(int nowyStan) {
        return new PozycjaMagazynowa(id, nazwa, kategoria, nowyStan);
    }

    /** Nadpisane pod ComboBox */
    @Override
    public String toString() {
        return nazwa + " (" + kategoria + ")";
    }
}
