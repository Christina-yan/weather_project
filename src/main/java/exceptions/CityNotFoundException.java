package exceptions;

/** Indicates that the requested city could not be found. */
public class CityNotFoundException extends Exception {
    public CityNotFoundException(String message) {
        super(message);
    }

    public CityNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
