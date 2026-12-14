package com.example.frontend.views;


import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.serwis.SerwisEksportu;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Zakładka "Moja praca" (technik): ZALOGOWANY technik widzi SWOJE zgłoszenia w kolejności dat = swój harmonogram,
 * rozpoczyna wizytę serwisową, składa raport i może zapisać zgłoszenie lub harmonogram do pliku.
 * Konto mówi, kim jesteś, więc nikt nie może otworzyć cudzego harmonogramu.
 */
public class WidokMojejPracy extends BorderPane {
    private final ServiceDesk biuro;
    private final SerwisEksportu eksport;
    private final int mojPracownikId;
    private final Runnable przyZmianie = this::refresh;   // trzymane w polu, żeby zwolnij() mogło je usunąć

    private final Label naglowek = new Label();
    private final TableView<ZgloszenieSerwisowe> tabela = new TableView<>();
    private final Label tytul = new Label("Wybierz zgłoszenie");
    private final TextArea poleSzczegolow = new TextArea();
    private final TextArea poleRaportu = new TextArea();

    public WidokMojejPracy(ServiceDesk biuro, SerwisEksportu eksport, int mojPracownikId) {
        this.biuro = biuro;
        this.eksport = eksport;
        this.mojPracownikId = mojPracownikId;

        // ---------- góra: czyj harmonogram ----------
        naglowek.getStyleClass().add("tytul-widoku");
        Button przyciskEksportuHarmonogramu = new Button("Zapisz mój harmonogram do pliku...");
        przyciskEksportuHarmonogramu.setOnAction(e -> eksportujHarmonogram());
        HBox gorny = new HBox(8, naglowek, przyciskEksportuHarmonogramu);
        gorny.setAlignment(Pos.CENTER_LEFT);
        BorderPane.setMargin(gorny, new Insets(0, 0, 12, 0));

        // ---------- środek: moje zgłoszenia w kolejności dat = mój harmonogram ----------
        PomocnikiInterfejsu.dodajKolumne(tabela, "Data", r -> r.getPlanowanaDate().map(LocalDate::toString).orElse("")).setPrefWidth(95);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Godziny", r -> String.valueOf(r.getPlanowaneGodziny())).setPrefWidth(55);
        PomocnikiInterfejsu.dodajKolumne(tabela, "#", r -> String.valueOf(r.getId())).setPrefWidth(45);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Typ", r -> r.getTyp().toString());
        PomocnikiInterfejsu.dodajKolumne(tabela, "Klient", ZgloszenieSerwisowe::getNazwaKlienta).setPrefWidth(140);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Adres", ZgloszenieSerwisowe::getAdres).setPrefWidth(170);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Status", r -> r.getStatus().toString());
        tabela.setPlaceholder(new Label("Nic nie jest do Ciebie przydzielone."));
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, stary, r) -> pokazSzczegoly(r));

        // ---------- prawa strona: szczegóły zaznaczonego zgłoszenia + jego raport ----------
        poleSzczegolow.setEditable(false);
        poleSzczegolow.setWrapText(true);
        poleSzczegolow.setPrefRowCount(8);
        poleRaportu.setEditable(false);
        poleRaportu.setWrapText(true);
        poleRaportu.setPrefRowCount(6);
        poleRaportu.setPromptText("Brak raportu.");

        Button przyciskStart = new Button("Rozpocznij pracę");
        Button przyciskRaportu = new Button("Złóż raport...");
        Button przyciskEksportuZgloszenia = new Button("Zapisz zgłoszenie do pliku...");
        przyciskEksportuZgloszenia.getStyleClass().add("drugorzedny");
        for (Button b : new Button[]{przyciskStart, przyciskRaportu, przyciskEksportuZgloszenia}) {
            b.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        }
        przyciskStart.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> biuro.rozpocznijPrace(zaznaczone().getId(), mojPracownikId)));
        przyciskRaportu.setOnAction(e -> DialogRaportu.pokaz(getScene().getWindow(), biuro, mojPracownikId, zaznaczone()));
        przyciskEksportuZgloszenia.setOnAction(e -> eksportujZgloszenie());

        VBox panelBoczny = new VBox(8, tytul, new Label("Zgłoszenie"), poleSzczegolow,
                new Label("Raport"), poleRaportu,
                new HBox(8, przyciskStart, przyciskRaportu),
                przyciskEksportuZgloszenia);
        panelBoczny.getStyleClass().add("panel-boczny");
        panelBoczny.setPrefWidth(360);
        BorderPane.setMargin(panelBoczny, new Insets(0, 0, 0, 12));

        setTop(gorny);
        setCenter(tabela);
        setRight(panelBoczny);
        setPadding(new Insets(12));

        biuro.addChangeListener(przyZmianie);
        refresh();
    }

    /** Wywoływane przy wylogowaniu: przestań nasłuchiwać, ten widok jest wyrzucany. */
    public void zwolnij() {
        biuro.removeChangeListener(przyZmianie);
    }

    // ===================== dane =====================

    /** Puste, jeśli administrator usunął mój rekord pracownika, gdy byłem zalogowany. */
    private Optional<Pracownik> ja() {
        return biuro.znajdzPracownika(mojPracownikId);
    }

    private void refresh() {
        naglowek.setText(ja().map(s -> "Harmonogram: " + s.nazwa()).orElse("Twój rekord pracownika został usunięty"));
        ZgloszenieSerwisowe zaznaczone = zaznaczone();
        tabela.getItems().setAll(biuro.getHarmonogram(mojPracownikId));
        tabela.refresh();
        if (zaznaczone != null && tabela.getItems().contains(zaznaczone)) {
            tabela.getSelectionModel().select(zaznaczone);
        }
        pokazSzczegoly(zaznaczone());   // status lub raport mogły się zmienić
    }

    private void pokazSzczegoly(ZgloszenieSerwisowe r) {
        if (r == null) {
            tytul.setText("Wybierz zgłoszenie");
            poleSzczegolow.clear();
            poleRaportu.clear();
            return;
        }
        tytul.setText("#" + r.getId() + " " + r.getTyp() + " - " + r.getStatus());
        poleSzczegolow.setText(PomocnikiInterfejsu.szczegolyZgloszenia(biuro, r));
        poleRaportu.setText(r.getRaport().map(raport -> PomocnikiInterfejsu.szczegolyRaportu(biuro, raport)).orElse(""));
    }

    private ZgloszenieSerwisowe zaznaczone() {
        return tabela.getSelectionModel().getSelectedItem();
    }

    // ===================== zapis do pliku =====================

    private void eksportujZgloszenie() {
        ZgloszenieSerwisowe r = zaznaczone();
        String tekst = eksport.raportZgloszenia(r, ja().orElse(null), biuro::nazwaPozycji);
        PomocnikiInterfejsu.zapiszTekst(getScene().getWindow(), eksport, tekst, "zgloszenie_" + r.getId() + ".txt");
    }

    private void eksportujHarmonogram() {
        if (ja().isEmpty()) return;
        Pracownik pracownik = ja().get();
        String tekst = eksport.raportHarmonogramu(pracownik, biuro.getHarmonogram(mojPracownikId));
        PomocnikiInterfejsu.zapiszTekst(getScene().getWindow(), eksport, tekst, "harmonogram_" + pracownik.nazwa().replace(' ', '_') + ".txt");
    }
}
