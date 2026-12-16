package weather;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import exceptions.CityNotFoundException;
import exceptions.WeatherApiException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class WeatherApiClient {

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final Gson gson = new Gson();

    private final String apiKey;
    private final String baseUrl;
    private final String geoBaseUrl;
    private final String units;
    private final String lang;

    public WeatherApiClient() {
        Properties props = loadProperties();
        this.apiKey = props.getProperty("weather.api.key");
        this.baseUrl = props.getProperty("weather.api.base.url",
                "https://api.openweathermap.org/data/2.5/");
        this.geoBaseUrl = props.getProperty("weather.geo.base.url",
                "https://api.openweathermap.org/geo/1.0/");
        this.units = props.getProperty("weather.api.units", "metric");
        this.lang = props.getProperty("weather.api.lang", "ru");

        if (this.apiKey == null || this.apiKey.isBlank()) {
            throw new IllegalStateException("Не указан weather.api.key в application.properties");
        }
    }

    private Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream in = getClass().getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (in == null) {
                throw new IllegalStateException("Файл application.properties не найден в resources");
            }
            props.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось загрузить application.properties", e);
        }
        return props;
    }

    // ---------- ПУБЛИЧНЫЕ МЕТОДЫ ----------

    public CurrentWeather getCurrentWeather(String city) throws WeatherApiException {
        String url = baseUrl + "weather?q=" + encode(city)
                + "&appid=" + apiKey
                + "&units=" + units
                + "&lang=" + lang;

        JsonObject root = sendGet(url, city);

        try {
            JsonObject main = root.getAsJsonObject("main");
            JsonObject wind = root.getAsJsonObject("wind");
            JsonObject clouds = root.getAsJsonObject("clouds");
            JsonArray weatherArr = root.getAsJsonArray("weather");
            JsonObject weather0 = weatherArr.get(0).getAsJsonObject();

            CurrentWeather cw = new CurrentWeather();
            cw.setTemp(main.get("temp").getAsDouble());
            cw.setFeelsLike(main.get("feels_like").getAsDouble());
            cw.setTempMin(main.get("temp_min").getAsDouble());
            cw.setTempMax(main.get("temp_max").getAsDouble());
            cw.setHumidity(main.get("humidity").getAsInt());
            cw.setPressure(main.get("pressure").getAsInt());

            if (wind != null) {
                cw.setWindSpeed(wind.has("speed") ? wind.get("speed").getAsDouble() : 0.0);
                cw.setWindDeg(wind.has("deg") ? wind.get("deg").getAsInt() : 0);
            }
            cw.setClouds(clouds != null && clouds.has("all") ? clouds.get("all").getAsInt() : 0);

            if (root.has("rain") && root.getAsJsonObject("rain").has("1h")) {
                cw.setPrecipitation(root.getAsJsonObject("rain").get("1h").getAsDouble());
            } else if (root.has("snow") && root.getAsJsonObject("snow").has("1h")) {
                cw.setPrecipitation(root.getAsJsonObject("snow").get("1h").getAsDouble());
            } else {
                cw.setPrecipitation(0.0);
            }

            cw.setIcon(weather0.get("icon").getAsString());
            cw.setDescription(weather0.get("description").getAsString());
            return cw;
        } catch (Exception e) {
            throw new WeatherApiException("Ошибка разбора ответа о текущей погоде для " + city, e);
        }
    }

    public List<ForecastDay> getForecast(String city) throws WeatherApiException {
        String url = baseUrl + "forecast?q=" + encode(city)
                + "&appid=" + apiKey
                + "&units=" + units
                + "&lang=" + lang;

        JsonObject root = sendGet(url, city);
        List<ForecastDay> result = new ArrayList<>();

        try {
            JsonArray list = root.getAsJsonArray("list");

            // Группируем по дате, чтобы получить прогноз на 4 дня
            Map<LocalDate, List<JsonObject>> byDate = new LinkedHashMap<>();
            DateTimeFormatter dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE;

            for (JsonElement el : list) {
                JsonObject item = el.getAsJsonObject();
                long dt = item.get("dt").getAsLong();
                LocalDate date = Instant.ofEpochSecond(dt)
                        .atZone(ZoneId.systemDefault()).toLocalDate();
                byDate.computeIfAbsent(date, k -> new ArrayList<>()).add(item);
            }

            int daysCount = 0;
            for (Map.Entry<LocalDate, List<JsonObject>> entry : byDate.entrySet()) {
                if (daysCount >= 4) break;

                double min = Double.MAX_VALUE;
                double max = -Double.MAX_VALUE;
                String icon = null;
                String description = null;

                for (JsonObject item : entry.getValue()) {
                    JsonObject main = item.getAsJsonObject("main");
                    double tMin = main.get("temp_min").getAsDouble();
                    double tMax = main.get("temp_max").getAsDouble();
                    if (tMin < min) min = tMin;
                    if (tMax > max) max = tMax;

                    if (icon == null) {
                        JsonArray w = item.getAsJsonArray("weather");
                        JsonObject w0 = w.get(0).getAsJsonObject();
                        icon = w0.get("icon").getAsString();
                        description = w0.get("description").getAsString();
                    }
                }

                ForecastDay day = new ForecastDay();
                day.setDate(entry.getKey().format(dateFormatter));
                day.setTempMin(min);
                day.setTempMax(max);
                day.setIcon(icon);
                day.setDescription(description);
                result.add(day);
                daysCount++;
            }
            return result;
        } catch (Exception e) {
            throw new WeatherApiException("Ошибка разбора прогноза для " + city, e);
        }
    }

    public List<CitySuggestion> getCitySuggestions(String query) throws WeatherApiException {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        String url = geoBaseUrl + "direct?q=" + encode(query)
                + "&limit=5"
                + "&appid=" + apiKey;

        HttpResponse<String> response = sendRawGet(url);
        List<CitySuggestion> result = new ArrayList<>();

        try {
            JsonArray arr = gson.fromJson(response.body(), JsonArray.class);
            for (JsonElement el : arr) {
                JsonObject o = el.getAsJsonObject();
                CitySuggestion cs = new CitySuggestion();
                cs.setName(o.get("name").getAsString());
                cs.setCountry(o.has("country") ? o.get("country").getAsString() : "");
                cs.setLat(o.get("lat").getAsDouble());
                cs.setLon(o.get("lon").getAsDouble());
                result.add(cs);
            }
            return result;
        } catch (Exception e) {
            throw new WeatherApiException("Ошибка разбора подсказок городов", e);
        }
    }

    // ---------- ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ ----------

    private JsonObject sendGet(String url, String city) throws WeatherApiException {
        HttpResponse<String> response = sendRawGet(url);

        JsonObject root = gson.fromJson(response.body(), JsonObject.class);
        if (root == null) {
            throw new WeatherApiException("Пустой ответ от API для города: " + city);
        }
        if (root.has("cod") && !"200".equals(root.get("cod").getAsString())) {
            String msg = root.has("message") ? root.get("message").getAsString() : "неизвестная ошибка";
            if ("404".equals(root.get("cod").getAsString())) {
                throw new CityNotFoundException("Город не найден: " + city + " (" + msg + ")");
            }
            throw new WeatherApiException("Ошибка API: " + msg);
        }
        return root;
    }

    private HttpResponse<String> sendRawGet(String url) throws WeatherApiException {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() == 404) {
                // OpenWeatherMap отдаёт HTTP 404 для несуществующего города
                throw new CityNotFoundException("Город не найден (HTTP 404): " + response.body());
            }

            if (response.statusCode() != 200) {
                throw new WeatherApiException("HTTP ошибка " + response.statusCode()
                        + ": " + response.body());
            }
            return response;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WeatherApiException("Запрос был прерван", e);
        } catch (IOException e) {
            throw new WeatherApiException("Ошибка сети при запросе к API", e);
        } catch (IllegalArgumentException e) {
            throw new WeatherApiException("Некорректный URL запроса: " + url, e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}