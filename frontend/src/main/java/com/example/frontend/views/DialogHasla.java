package com.example.frontend.views;


import com.example.servicedesk.modele.KontoUzytkownika;
import com.example.servicedesk.serwis.SerwisKont;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Małe okienko do zmiany hasła.
 * Jeśli zaplecze powie "nie", dialog zostaje otwarty (PomocnikiInterfejsu.zostawOtwarteDopokiBlad)
 * a użytkownik może poprawić literówkę zamiast wpisywać wszystko od nowa.
 */
public final class DialogHasla {

    private DialogHasla() { }

    /** Dowolny zalogowany użytkownik: potrzebne aktualne hasło. */
    public static void zmienWlasneHaslo(Window wlasciciel, SerwisKont konta, KontoUzytkownika uzytkownik) {
        PasswordField poleStarego = pole("Aktualne hasło");
        PasswordField poleNowego = pole("Nowe hasło");
        PasswordField polePowtorzenia = pole("Powtórz nowe hasło");

        VBox zawartosc = new VBox(8, poleStarego, poleNowego, polePowtorzenia);
        zawartosc.setPrefWidth(280);
        Dialog<ButtonType> dialog = PomocnikiInterfejsu.utworzDialog(wlasciciel, "Zmień hasło", "Konto: " + uzytkownik.nazwaUzytkownika(), zawartosc);
        PomocnikiInterfejsu.zostawOtwarteDopokiBlad(dialog, () -> konta.zmienHaslo(
                uzytkownik.nazwaUzytkownika(), poleStarego.getText(), poleNowego.getText(), polePowtorzenia.getText()));

        if (dialog.showAndWait().filter(b -> b == ButtonType.OK).isPresent()) {
            PomocnikiInterfejsu.pokazInformacje("Hasło zostało zmienione.");
        }
    }

    /** Tylko admin może zmieniać komuś hasło. */
    public static void resetujHaslo(Window wlasciciel, SerwisKont konta, String nazwaUzytkownika) {
        PasswordField poleNowego = pole("Nowe hasło");
        PasswordField polePowtorzenia = pole("Powtórz nowe hasło");

        VBox zawartosc = new VBox(8, poleNowego, polePowtorzenia);
        zawartosc.setPrefWidth(280);
        Dialog<ButtonType> dialog = PomocnikiInterfejsu.utworzDialog(wlasciciel, "Resetuj hasło", "Nowe hasło dla: " + nazwaUzytkownika, zawartosc);
        PomocnikiInterfejsu.zostawOtwarteDopokiBlad(dialog, () -> konta.resetujHaslo(nazwaUzytkownika, poleNowego.getText(), polePowtorzenia.getText()));

        if (dialog.showAndWait().filter(b -> b == ButtonType.OK).isPresent()) {
            PomocnikiInterfejsu.pokazInformacje("Hasło dla " + nazwaUzytkownika + " zostało zresetowane. Przekaż użytkownikowi nowe.");
        }
    }

    private static PasswordField pole(String tekstZachety) {
        PasswordField f = new PasswordField();
        f.setPromptText(tekstZachety);
        return f;
    }
}
