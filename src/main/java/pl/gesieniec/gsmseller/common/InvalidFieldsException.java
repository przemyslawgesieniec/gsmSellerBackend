package pl.gesieniec.gsmseller.common;

import java.util.Map;

public class InvalidFieldsException extends IllegalArgumentException {

    private final Map<String, String> errors;

    public InvalidFieldsException(String field, String message) {
        this(Map.of(field, message));
    }

    public InvalidFieldsException(Map<String, String> errors) {
        super("Popraw wskazane pola.");
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
