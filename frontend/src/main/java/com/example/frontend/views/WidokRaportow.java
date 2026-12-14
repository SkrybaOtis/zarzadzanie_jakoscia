package com.example.frontend.views;


import com.example.servicedesk.modele.RezultatRaportu;
import com.example.servicedesk.modele.RaportSerwisowy;
import com.example.servicedesk.modele.ZgloszenieSerwisowe;
import com.example.servicedesk.modele.Pracownik;
import com.example.servicedesk.serwis.SerwisEksportu;
import com.example.servicedesk.serwis.ServiceDesk;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.Comparator;
import java.util.List;

/**
 * Zakładka "Raporty" (dyspozytor): raporty złożone przez techników, od najnowszych.
 * Dyspozytor je czyta, poprawia tekst, rezultat i godziny oraz może zapisać raport do pliku.
 * Użytych pozycji nie można edytować - stan magazynu został już o nie pomniejszony.
 */
public class WidokRaportow extends BorderPane {
    private final ServiceDesk biuro;
    private final SerwisEksportu eksport;
    private final Runnable przyZmianie = this::refresh;   // trzymane w polu, żeby zwolnij() mogło je usunąć

    private final TableView<ZgloszenieSerwisowe> tabela = new TableView<>();
    private final Label tytul = new Label("Wybierz raport");
    private final Label uzytePozycje = new Label();
    private final TextArea polePrac = new TextArea();
    private final ComboBox<RezultatRaportu> listaRezultatow = new ComboBox<>(FXCollections.observableArrayList(RezultatRaportu.values()));
    private final Spinner<Integer> pokretloGodzin = new Spinner<>(1, RaportSerwisowy.MAKS_GODZIN, 1);

    public WidokRaportow(ServiceDesk biuro, SerwisEksportu eksport) {
        this.biuro = biuro;
        this.eksport = eksport;

        // ---------- tabela ----------
        PomocnikiInterfejsu.dodajKolumne(tabela, "#", r -> String.valueOf(r.getId())).setPrefWidth(45);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Typ", r -> r.getTyp().toString());
        PomocnikiInterfejsu.dodajKolumne(tabela, "Klient", ZgloszenieSerwisowe::getNazwaKlienta).setPrefWidth(150);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Technik", this::nazwaTechnika).setPrefWidth(150);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Sporządzono", r -> raport(r).dataRaportu().toString()).setPrefWidth(100);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Godziny", r -> String.valueOf(raport(r).przepracowaneGodziny())).setPrefWidth(55);
        PomocnikiInterfejsu.dodajKolumne(tabela, "Rezultat", r -> raport(r).rezultat().toString()).setPrefWidth(130);
        tabela.setPlaceholder(new Label("Brak raportów. Pojawią się, gdy technik zakończy zgłoszenie."));
        tabela.getSelectionModel().selectedItemProperty().addListener((obs, stary, r) -> pokazRaport(r));

        // ---------- formularz: czytaj i poprawiaj ----------
        uzytePozycje.setWrapText(true);
        polePrac.setWrapText(true);
        polePrac.setPrefRowCount(8);
        listaRezultatow.setMaxWidth(Double.MAX_VALUE);

        Button przyciskZapisz = new Button("Zapisz zmiany");
        Button przyciskEksportu = new Button("Zapisz raport do pliku...");
        przyciskEksportu.getStyleClass().add("drugorzedny");
        przyciskZapisz.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        przyciskEksportu.disableProperty().bind(tabela.getSelectionModel().selectedItemProperty().isNull());
        przyciskZapisz.setOnAction(e -> PomocnikiInterfejsu.sprobuj(() -> biuro.edytujRaport(
                zaznaczone().getId(), polePrac.getText(), listaRezultatow.getValue(), pokretloGodzin.getValue())));
        przyciskEksportu.setOnAction(e -> eksportujRaport());

        VBox formularz = new VBox(8, tytul,
                new Label("Użyte pozycje"), uzytePozycje,
                new Label("Wykonane prace"), polePrac,
                new Label("Rezultat"), listaRezultatow,
                new Label("Czas pracy (godziny)"), pokretloGodzin,
                new HBox(8, przyciskZapisz, przyciskEksportu));
        formularz.getStyleClass().add("panel-boczny");
        formularz.setPrefWidth(360);

        setCenter(tabela);
        setRight(formularz);
        setPadding(new Insets(12));
        BorderPane.setMargin(formularz, new Insets(0, 0, 0, 12));

        biuro.addChangeListener(przyZmianie);
        refresh();
    }

    /** Wywoływane przy wylogowaniu: przestań nasłuchiwać, ten widok jest wyrzucany. */
    public void zwolnij() {
        biuro.removeChangeListener(przyZmianie);
    }

    // ===================== dane =====================

    private void refresh() {
        ZgloszenieSerwisowe zaznaczone = zaznaczone();
        List<ZgloszenieSerwisowe> zRaportem = biuro.getZgloszenia().stream()
                .filter(r -> r.getRaport().isPresent())
                .sorted(Comparator.comparing((ZgloszenieSerwisowe r) -> raport(r).dataRaportu()).reversed()
                        .thenComparing(ZgloszenieSerwisowe::getId))
                .toList();
        tabela.getItems().setAll(zRaportem);
        tabela.refresh();
        if (zaznaczone != null && tabela.getItems().contains(zaznaczone)) {
            tabela.getSelectionModel().select(zaznaczone);
        }
        pokazRaport(zaznaczone());   // tekst mógł zostać poprawiony
    }

    private void pokazRaport(ZgloszenieSerwisowe r) {
        if (r == null) {
            tytul.setText("Wybierz raport");
            uzytePozycje.setText("");
            polePrac.clear();
            return;
        }
        RaportSerwisowy raport = raport(r);
        tytul.setText("Zgłoszenie nr " + r.getId() + " - " + r.getNazwaKlienta());
        uzytePozycje.setText(PomocnikiInterfejsu.tekstPozycji(biuro, raport.uzytePozycje()));
        polePrac.setText(raport.wykonanePrace());
        listaRezultatow.setValue(raport.rezultat());
        pokretloGodzin.getValueFactory().setValue(raport.przepracowaneGodziny());
    }

    private ZgloszenieSerwisowe zaznaczone() {
        return tabela.getSelectionModel().getSelectedItem();
    }

    /** W tabeli są tylko zgłoszenia z raportem, więc raport zawsze istnieje. */
    private RaportSerwisowy raport(ZgloszenieSerwisowe r) {
        return r.getRaport().orElseThrow();
    }

    private String nazwaTechnika(ZgloszenieSerwisowe r) {
        return r.getIdPrzydzielonyPracownikId()
                .flatMap(biuro::znajdzPracownika)
                .map(Pracownik::nazwa)
                .orElse("");
    }

    // ===================== zapis do pliku =====================

    private void eksportujRaport() {
        ZgloszenieSerwisowe r = zaznaczone();
        Pracownik technik = r.getIdPrzydzielonyPracownikId().flatMap(biuro::znajdzPracownika).orElse(null);
        String tekst = eksport.raportZgloszenia(r, technik, biuro::nazwaPozycji);
        PomocnikiInterfejsu.zapiszTekst(getScene().getWindow(), eksport, tekst, "zgloszenie_" + r.getId() + ".txt");
    }
}
