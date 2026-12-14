package com.example.servicedesk.modele;

/**
 * Co wolno zalogowanemu użytkownikowi (WidokGlowny pokazuje zakładki danej roli):
 *   ADMINISTRATOR - zarządza aplikacją: pracownicy, konta
 *   DYSPOZYTOR     - przyjmuje zgłoszenia awarii, przydziela techników i rzeczy z magazynu,
 *                  śledzi postęp, sprawdza i ew. poprawia raporty
 *   TECHNIK        - obsługuje własne zgłoszenia i składa raporty
 */

public enum Rola {
    ADMINISTRATOR("Administrator"),
    DYSPOZYTOR("Dyspozytor"),
    TECHNIK("Technik");

    private final String etykieta;

    Rola(String etykieta) {
        this.etykieta = etykieta;
    }

    @Override
    public String toString() {
        return etykieta;
    }
}
