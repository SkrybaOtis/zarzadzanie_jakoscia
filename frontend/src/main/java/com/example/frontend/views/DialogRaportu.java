package com.example.frontend.views;

import com.example.servicedesk.modele.IloscPozycji;
import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.collections.FXCollections;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;

/**
 * Krok 5 procesu, dla technika: raport po wizycie serwisowej.
 * Dla każdej przydzielonej pozycji technik podaje, ile sztuk faktycznie użyto
 * (niepotrzebna część zamienna wraca do magazynu).
 * Złożenie raportu kończy zgłoszenie.
 */
public final class DialogRaportu {

    private DialogRaportu() { }

    public static void pokaz(Window wlasciciel, ServiceDesk biuro, int pracownikId, ZgloszenieSerwisowe zgloszenie) {
        TextArea polePrac = new TextArea();
        polePrac.setPromptText("Co stwierdzono, co zrobiono...");
        polePrac.setWrapText(true);
        polePrac.setPrefRowCount(6);

        ComboBox<RezultatRaportu> listaRezultatow = new ComboBox<>(FXCollections.observableArrayList(RezultatRaportu.values()));
        listaRezultatow.setValue(RezultatRaportu.NAPRAWIONE);
        Spinner<Integer> pokretloGodzin = new Spinner<>(1, RaportSerwisowy.MAKS_GODZIN, Math.max(1, zgloszenie.getPlanowaneGodziny()));
        pokretloGodzin.setPrefWidth(80);

        // jeden wiersz na przydzieloną pozycję: nazwa + ile sztuk użyto (domyślnie = wszystkie)
        List<IloscPozycji> przydzielone = zgloszenie.getPrzydzielonePozycje();
        List<Spinner<Integer>> pokretlaUzycia = new ArrayList<>();
        GridPane siatkaPozycji = new GridPane();
        siatkaPozycji.setHgap(8);
        siatkaPozycji.setVgap(6);
        for (int i = 0; i < przydzielone.size(); i++) {
            IloscPozycji q = przydzielone.get(i);
            Spinner<Integer> pokretlo = new Spinner<>(0, q.ilosc(), q.ilosc());
            pokretlo.setPrefWidth(80);
            pokretlaUzycia.add(pokretlo);
            siatkaPozycji.add(new Label(biuro.nazwaPozycji(q.pozycjaId()) + " (przydzielono: " + q.ilosc() + ")"), 0, i);
            siatkaPozycji.add(pokretlo, 1, i);
        }
        if (przydzielone.isEmpty()) {
            siatkaPozycji.add(new Label("Do tego zgłoszenia nie przydzielono pozycji."), 0, 0);
        }

        VBox zawartosc = new VBox(8,
                new Label("Wykonane prace"), polePrac,
                new Label("Rezultat"), listaRezultatow,
                new Label("Czas pracy (godziny)"), pokretloGodzin,
                new Label("Użyte pozycje"), siatkaPozycji);
        zawartosc.setPrefWidth(420);

        Dialog<ButtonType> dialog = PomocnikiInterfejsu.utworzDialog(wlasciciel, "Raport do zgłoszenia nr " + zgloszenie.getId(),
                zgloszenie.getTyp() + " - " + zgloszenie.getNazwaKlienta() + ", " + zgloszenie.getAdres(), zawartosc);
        PomocnikiInterfejsu.zostawOtwarteDopokiBlad(dialog, () -> {
            List<IloscPozycji> uzyte = new ArrayList<>();
            for (int i = 0; i < przydzielone.size(); i++) {
                int sztuki = pokretlaUzycia.get(i).getValue();
                if (sztuki > 0) {
                    uzyte.add(new IloscPozycji(przydzielone.get(i).pozycjaId(), sztuki));
                }
            }
            biuro.zlozRaport(zgloszenie.getId(), pracownikId, polePrac.getText(), listaRezultatow.getValue(),
                    pokretloGodzin.getValue(), uzyte);
        });

        if (dialog.showAndWait().filter(b -> b == ButtonType.OK).isPresent()) {
            PomocnikiInterfejsu.pokazInformacje("Raport zapisany. Zgłoszenie nr " + zgloszenie.getId() + " jest zakończone.");
        }
    }
}
