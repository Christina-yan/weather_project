package database;

import exceptions.DatabaseException;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Properties;

/** Loads database settings from the classpath and opens H2 connections. */
public final class DbConnection {
    private static final String CONFIG_RESOURCE = "application.properties";
    private static final String SCHEMA_INIT = ";INIT=RUNSCRIPT FROM 'classpath:schema.sql'";

    private DbConnection() {
        // Utility class
    }

    public static Connection getConnection() throws DatabaseException {
        Properties properties = loadProperties();
        String configuredUrl = requireProperty(properties, "db.url");
        String user = requireProperty(properties, "db.user");
        String password = properties.getProperty("db.password", "");
        String url = withSchemaInitialization(configuredUrl);

        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new DatabaseException("Could not connect to the database.", e);
        }
    }

    private static Properties loadProperties() throws DatabaseException {
        Properties properties = new Properties();
        ClassLoader classLoader = DbConnection.class.getClassLoader();
        try (InputStream input = classLoader.getResourceAsStream(CONFIG_RESOURCE)) {
            if (input == null) {
                throw new DatabaseException("Classpath resource '" + CONFIG_RESOURCE + "' was not found.");
            }
            properties.load(input);
            return properties;
        } catch (IOException e) {
            throw new DatabaseException("Could not read '" + CONFIG_RESOURCE + "'.", e);
        }
    }

    private static String requireProperty(Properties properties, String key) throws DatabaseException {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new DatabaseException("Missing required property '" + key + "' in " + CONFIG_RESOURCE + ".");
        }
        return value.trim();
    }

    private static String withSchemaInitialization(String url) {
        // Avoid adding a second INIT parameter if the configured URL already has one.
        if (url.toUpperCase(Locale.ROOT).contains(";INIT=")) {
            return url;
        }
        return url + SCHEMA_INIT;
    }
}
