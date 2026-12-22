package com.stockflow.shared.web;

/** A field is valid but clashes with existing data. Returned as 409. */
public class ConflictException extends RuntimeException {

    private final String field;
    private final transient Object[] arguments;

    /**
     * @param messageKey key in messages.properties
     * @param arguments values for the placeholders of that message
     */
    public ConflictException(String field, String messageKey, Object... arguments) {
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
