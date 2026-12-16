package ui;

import database.CityDao;
import exceptions.CityNotFoundException;
import exceptions.DatabaseException;
import exceptions.WeatherApiException;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import weather.CitySuggestion;
import weather.CurrentWeather;
import weather.ForecastDay;
import weather.WeatherApiClient;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainController {

    private static final Logger log = LoggerFactory.getLogger(MainController.class);
    private static final String ICON_URL = "https://openweathermap.org/img/wn/%s@2x.png";

    @FXML private TextField citySearchField;
    @FXML private ListView<String> suggestionsListView;

    @FXML private ImageView currentIconView;
    @FXML private Label cityNameLabel;
    @FXML private Label descriptionLabel;
    @FXML private Label tempLabel;
    @FXML private Label feelsLikeLabel;
    @FXML private Label minMaxLabel;
    @FXML private Label humidityLabel;
    @FXML private Label pressureLabel;
    @FXML private Label windLabel;
    @FXML private Label cloudsLabel;
    @FXML private Label precipitationLabel;

    @FXML private Label forecastDate1;
    @FXML private Label forecastDate2;
    @FXML private Label forecastDate3;
    @FXML private Label forecastDate4;
    @FXML private ImageView forecastIcon1;
    @FXML private ImageView forecastIcon2;
    @FXML private ImageView forecastIcon3;
    @FXML private ImageView forecastIcon4;
    @FXML private Label forecastMinMax1;
    @FXML private Label forecastMinMax2;
    @FXML private Label forecastMinMax3;
    @FXML private Label forecastMinMax4;

    private final WeatherApiClient apiClient = new WeatherApiClient();
    private final CityDao cityDao = new CityDao();
    private final ExecutorService executor = Executors.newCachedThreadPool();

    private List<CitySuggestion> currentSuggestions = List.of();

    @FXML
    public void initialize() {
        suggestionsListView.setVisible(false);
        suggestionsListView.setManaged(false);

        citySearchField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal == null || newVal.isBlank()) {
                Platform.runLater(() -> {
                    suggestionsListView.setVisible(false);
                    suggestionsListView.setManaged(false);
                    suggestionsListView.getItems().clear();
                });
                return;
            }
            executor.submit(() -> loadSuggestions(newVal.trim()));
        });

        citySearchField.setOnAction(event -> {
            String text = citySearchField.getText();
            if (text != null && !text.isBlank()) {
                CitySuggestion typed = new CitySuggestion(text.trim(), "", 0.0, 0.0);
                executor.submit(() -> loadWeatherForCity(typed));
            }
        });

        suggestionsListView.setOnMouseClicked(event -> {
            int index = suggestionsListView.getSelectionModel().getSelectedIndex();
            if (index >= 0 && index < currentSuggestions.size()) {
                CitySuggestion selected = currentSuggestions.get(index);
                citySearchField.setText(selected.getName());
                suggestionsListView.setVisible(false);
                suggestionsListView.setManaged(false);
                executor.submit(() -> loadWeatherForCity(selected));
            }
        });

        executor.submit(this::loadLastCity);
    }

    private void loadSuggestions(String query) {
        try {
            List<CitySuggestion> suggestions = apiClient.getCitySuggestions(query);
            List<CitySuggestion> limited = suggestions.stream().limit(5).toList();

            Platform.runLater(() -> {
                currentSuggestions = limited;
                suggestionsListView.setItems(FXCollections.observableArrayList(
                        limited.stream().map(CitySuggestion::getName).toList()
                ));
                boolean visible = !limited.isEmpty();
                suggestionsListView.setVisible(visible);
                suggestionsListView.setManaged(visible);
            });
        } catch (WeatherApiException e) {
            log.error("Ошибка получения подсказок для '{}'", query, e);
            Platform.runLater(() -> showError("Не удалось получить подсказки городов: " + e.getMessage()));
        }
    }

    private void loadLastCity() {
        try {
            Optional<CitySuggestion> lastCity = cityDao.getLastCity();
            if (lastCity.isPresent()) {
                CitySuggestion city = lastCity.get();
                Platform.runLater(() -> citySearchField.setText(city.getName()));
                loadWeatherForCity(city);
            } else {
                log.info("Сохранённый город отсутствует");
            }
        } catch (DatabaseException e) {
            log.error("Ошибка чтения последнего города из БД", e);
            Platform.runLater(() -> showError("Ошибка базы данных: " + e.getMessage()));
        }
    }

    private void loadWeatherForCity(CitySuggestion city) {
        log.info("Запрос погоды для города: {}", city.getName());
        try {
            CurrentWeather current = apiClient.getCurrentWeather(city.getName());
            List<ForecastDay> forecast = apiClient.getForecast(city.getName());

            Platform.runLater(() -> {
                updateCurrentWeather(city, current);
                updateForecast(forecast);
            });

            try {
                cityDao.saveCity(city);
            } catch (DatabaseException e) {
                log.error("Ошибка сохранения города {}", city.getName(), e);
                Platform.runLater(() -> showError("Не удалось сохранить город: " + e.getMessage()));
            }
        } catch (CityNotFoundException e) {
            log.warn("Город не найден: {}", city.getName(), e);
            Platform.runLater(() -> showError("Город не найден: " + city.getName()));
        } catch (WeatherApiException e) {
            log.error("Ошибка API погоды для города {}", city.getName(), e);
            Platform.runLater(() -> showError("Ошибка получения погоды: " + e.getMessage()));
        }
    }

    private void updateCurrentWeather(CitySuggestion city, CurrentWeather w) {
        cityNameLabel.setText(city.getName());
        descriptionLabel.setText(w.getDescription());
        tempLabel.setText(String.format("%.1f°C", w.getTemp()));
        feelsLikeLabel.setText(String.format("Ощущается: %.1f°C", w.getFeelsLike()));
        minMaxLabel.setText(String.format("%.1f / %.1f°C", w.getTempMin(), w.getTempMax()));
        humidityLabel.setText(w.getHumidity() + "%");
        pressureLabel.setText(w.getPressure() + " гПа");
        windLabel.setText(String.format("%.1f м/с, %d°", w.getWindSpeed(), w.getWindDeg()));
        cloudsLabel.setText(w.getClouds() + "%");
        precipitationLabel.setText(String.format("%.1f мм", w.getPrecipitation()));

        setIcon(currentIconView, w.getIcon());
    }

    private void updateForecast(List<ForecastDay> forecast) {
        Label[] dates = {forecastDate1, forecastDate2, forecastDate3, forecastDate4};
        Label[] minMax = {forecastMinMax1, forecastMinMax2, forecastMinMax3, forecastMinMax4};
        ImageView[] icons = {forecastIcon1, forecastIcon2, forecastIcon3, forecastIcon4};

        for (int i = 0; i < 4; i++) {
            if (i < forecast.size()) {
                ForecastDay day = forecast.get(i);
                dates[i].setText(day.getDate());
                minMax[i].setText(String.format("%.1f / %.1f°C", day.getTempMin(), day.getTempMax()));
                setIcon(icons[i], day.getIcon());
            } else {
                dates[i].setText("—");
                minMax[i].setText("—");
                icons[i].setImage(null);
            }
        }
    }

    private void setIcon(ImageView view, String iconCode) {
        if (iconCode == null || iconCode.isBlank()) {
            view.setImage(null);
            return;
        }
        view.setImage(new Image(String.format(ICON_URL, iconCode), true));
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}