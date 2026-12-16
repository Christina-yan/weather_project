package database;

import exceptions.DatabaseException;
import weather.CitySuggestion;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** Data-access operations for the user's saved city. */
public class CityDao {
    private static final String SAVE_CITY_SQL = """
            MERGE INTO saved_cities (city_name, country, lat, lon, last_updated)
            KEY(city_name)
            VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
            """;

    private static final String GET_LAST_CITY_SQL = """
            SELECT city_name, country, lat, lon
            FROM saved_cities
            ORDER BY last_updated DESC
            LIMIT 1
            """;

    public void saveCity(CitySuggestion city) throws DatabaseException {
        if (city == null) {
            throw new DatabaseException("Cannot save a null city.");
        }

        try (Connection connection = DbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(SAVE_CITY_SQL)) {
            statement.setString(1, city.getName());
            statement.setString(2, city.getCountry());
            statement.setDouble(3, city.getLat());
            statement.setDouble(4, city.getLon());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Could not save the selected city.", e);
        }
    }

    public Optional<CitySuggestion> getLastCity() throws DatabaseException {
        try (Connection connection = DbConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(GET_LAST_CITY_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return Optional.empty();
            }

            CitySuggestion city = new CitySuggestion(
                    resultSet.getString("city_name"),
                    resultSet.getString("country"),
                    resultSet.getDouble("lat"),
                    resultSet.getDouble("lon")
            );
            return Optional.of(city);
        } catch (SQLException e) {
            throw new DatabaseException("Could not load the most recently saved city.", e);
        }
    }
}
