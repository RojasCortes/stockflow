package com.stockflow.shared.web;

/** A field is well formed but its value cannot be used, such as an unknown id. Returned as 400. */
public class InvalidFieldException extends RuntimeException {

    private final String field;
    private final transient Object[] arguments;

    /**
     * @param messageKey key in messages.properties
     * @param arguments values for the placeholders of that message
     */
    public InvalidFieldException(String field, String messageKey, Object... arguments) {
        super(messageKey);
        this.field = field;
        this.arguments = arguments;
    }

    public String getField() {
        return field;
    }

    public Object[] getArguments() {
        return arguments;
    }
}
