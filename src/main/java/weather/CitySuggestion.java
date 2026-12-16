package weather;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class CitySuggestion {
    private String name;
    private String country;
    private double lat;
    private double lon;
}