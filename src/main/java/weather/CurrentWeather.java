package weather;

import lombok.Data;

@Data
public class CurrentWeather {
    private double temp;
    private double feelsLike;
    private double tempMin;
    private double tempMax;
    private int humidity;
    private int pressure;
    private double windSpeed;
    private int windDeg;
    private int clouds;
    private double precipitation;
    private String icon;
    private String description;
}