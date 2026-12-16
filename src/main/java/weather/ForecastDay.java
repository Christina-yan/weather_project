package weather;

import lombok.Data;

@Data
public class ForecastDay {
    private String date;
    private double tempMin;
    private double tempMax;
    private String icon;
    private String description;
}