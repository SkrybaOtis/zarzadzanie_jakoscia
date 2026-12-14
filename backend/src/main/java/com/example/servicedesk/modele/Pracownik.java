package com.example.servicedesk.modele;


public record Pracownik(int id, String nazwa, String stanowisko, String telefon) {

    /** Konstruktor z walidacją w JEDNYM miejscu. Błędne dane nie mogą istnieć. */
    public Pracownik {
        if (nazwa == null || nazwa.isBlank()) {
            throw new IllegalArgumentException("Imię i nazwisko są wymagane");
        }
        nazwa = nazwa.trim();
        stanowisko = stanowisko == null ? "" : stanowisko.trim();
        telefon = telefon == null ? "" : telefon.trim();
    }

    /** Nadpisanie pod ComboBox */
    @Override
    public String toString() {
        return stanowisko.isEmpty() ? nazwa : nazwa + " (" + stanowisko + ")";
    }
}
