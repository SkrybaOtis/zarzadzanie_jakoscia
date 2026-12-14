package com.example.frontend;


import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.serwis.Zaplecze;
import com.example.frontend.views.WidokLogowania;
import com.example.frontend.views.WidokGlowny;
import com.example.frontend.views.PomocnikiInterfejsu;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;

/**
 * JEDYNE miejsce, w którym obiekty są tworzone i łączone ("okablowanie").
 * Jak to wygląda: folder danych -> zaplecze -> ekran logowania -> okno główne.
 *
 * Interfejs nie tworzy już repozytoriów - prosi moduł zaplecza
 * o gotowe serwisy przez Zaplecze.otworz(...).
 */
public class Aplikacja extends Application {
    private Zaplecze zaplecze;
    private Scene scena;
    private WidokGlowny widokGlowny;   // null, gdy pokazany jest ekran logowania

    @Override
    public void start(Stage okno) {
        Path folderDanych = Path.of("dane");   // obok miejsca, z którego uruchamiasz aplikację

        try {
            zaplecze = Zaplecze.otworz(folderDanych, Clock.systemDefaultZone());
        } catch (Exception e) {   // IOException lub uszkodzona linia w pliku
            PomocnikiInterfejsu.pokazBlad("Nie udało się wczytać danych z " + folderDanych.toAbsolutePath() + "\n" + e.getMessage());
            Platform.exit();
            return;
        }

        scena = new Scene(new WidokLogowania(zaplecze.konta(), this::pokazGlowne), 1150, 650);
        scena.getStylesheets().add(Objects.requireNonNull(getClass().getResource("style.css")).toExternalForm());

        okno.setTitle("Biuro serwisu - zgłoszenia");
        okno.setScene(scena);
        okno.show();
    }

    /** Wywoływane przez WidokLogowania po poprawnej nazwie użytkownika i haśle. */
    private void pokazGlowne(KontoUzytkownika uzytkownik) {
        widokGlowny = new WidokGlowny(zaplecze, uzytkownik, this::pokazLogowanie);
        scena.setRoot(widokGlowny);
    }

    /** Wywoływane przyciskiem "Wyloguj". */
    private void pokazLogowanie() {
        widokGlowny.zwolnij();   // stare zakładki przestają nasłuchiwać ServiceDesk
        widokGlowny = null;
        scena.setRoot(new WidokLogowania(zaplecze.konta(), this::pokazGlowne));
    }
}