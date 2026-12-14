/**
 * Moduł Backendu. Bez "requires javafx..." - bo reguły nie wiedzą, że istnieje okno.
 *
 * Eksportujemy tylko to, z czego wolno korzystać ui:
 *   model   - klasy danych (Pracownik, ZgloszenieSerwisowe, KontoUzytkownika, itd.)
 *   serwis  - BiuroSerwisu, SerwisKont, SerwisEksportu, Backend
 * Pakiet repo NIE jest eksportowany: ui nie może dotykać plików bezpośrednio.
 */

module com.example.servicedesk.backend {
    exports com.example.servicedesk.modele;
    exports com.example.servicedesk.serwis;
}
