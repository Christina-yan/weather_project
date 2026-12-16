package weather;

import lombok.Data;

@Data
public class CitySuggestion {
    private String name;
    private String country;
    private double lat;
    private double lon;
}