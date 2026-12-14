package com.example.frontend.views;


import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.serwis.SerwisKont;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Pierwszy ekran. Dwa tryby:
 *   - jeszcze brak kont  -> "Utwórz admina" (nazwa użytkownika, hasło, powtórzenie),
 *   - zwykły start  -> "Zaloguj" (nazwa użytkownika, hasło).
 * Gdy się uda, przekazuje zalogowanego użytkownika do przyLogowaniu - apka decyduje, co pokazać dalej.
 */

public class WidokLogowania extends StackPane {
    private final SerwisKont konta;
    private final Consumer<KontoUzytkownika> przyLogowaniu;

    private final TextField poleNazwyUzytkownika = new TextField();
    private final PasswordField poleHasla = new PasswordField();   // pokazuje kropki, nie litery
    private final PasswordField polePowtorzenia = new PasswordField();

    public WidokLogowania(SerwisKont konta, Consumer<KontoUzytkownika> przyLogowaniu) {
        this.konta = konta;
        this.przyLogowaniu = przyLogowaniu;
        boolean pierwszyStart = konta.wymagaPierwszegoAdministratora();

        poleNazwyUzytkownika.setPromptText("Nazwa użytkownika");
        poleHasla.setPromptText("Hasło");
        polePowtorzenia.setPromptText("Powtórz hasło");

        Button przycisk = new Button(pierwszyStart ? "Utwórz administratora" : "Zaloguj");
        przycisk.setMaxWidth(Double.MAX_VALUE);
        przycisk.setDefaultButton(true);   // ENTER w dowolnym polu = kliknięcie
        przycisk.setOnAction(e -> {
            if (pierwszyStart) {
                utworzPierwszegoAdministratora();
            } else {
                wykonajLogowanie();
            }
        });

        Label podpowiedz = new Label(pierwszyStart
                ? "Pierwsze uruchomienie: utwórz konto administratora.\nHasło: co najmniej "
                + SerwisKont.MIN_DLUGOSC_HASLA + " znaków."
                : "Zaloguj się na swoje konto.");
        podpowiedz.getStyleClass().add("podpowiedz");
        podpowiedz.setWrapText(true);

        VBox karta = new VBox(8, new Label(pierwszyStart ? "Witaj" : "Biuro obsługi zgłoszeń"), podpowiedz, poleNazwyUzytkownika, poleHasla);
        if (pierwszyStart) {
            karta.getChildren().add(polePowtorzenia);
        }
        karta.getChildren().add(przycisk);
        karta.getStyleClass().addAll("panel-boczny", "karta-logowania");
        karta.setMaxSize(320, VBox.USE_PREF_SIZE);   // mała karta na środku, nierozciągnięta

        getChildren().add(karta);
        setAlignment(karta, Pos.CENTER);
        Platform.runLater(poleNazwyUzytkownika::requestFocus);   // kursor gotowy w pierwszym polu
    }

    private void wykonajLogowanie() {
        KontoUzytkownika[] wynik = new KontoUzytkownika[1];   // lambdy nie mogą przypisać zmiennej lokalnej -> mała tablica
        boolean ok = PomocnikiInterfejsu.sprobuj(() -> wynik[0] = konta.zaloguj(poleNazwyUzytkownika.getText(), poleHasla.getText()));
        poleHasla.clear();   // nigdy nie zostawiaj hasła w polu
        if (ok) {
            przyLogowaniu.accept(wynik[0]);
        } else {
            poleHasla.requestFocus();
        }
    }

    private void utworzPierwszegoAdministratora() {
        KontoUzytkownika[] wynik = new KontoUzytkownika[1];
        boolean ok = PomocnikiInterfejsu.sprobuj(() -> wynik[0] = konta.utworzPierwszegoAdministratora(
                poleNazwyUzytkownika.getText(), poleHasla.getText(), polePowtorzenia.getText()));
        poleHasla.clear();
        polePowtorzenia.clear();
        if (ok) {
            przyLogowaniu.accept(wynik[0]);   // nowy administrator jest od razu zalogowany
        }
    }
}
