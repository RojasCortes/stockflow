package com.stockflow.shared.web;

/** The resource named in the URL does not exist. Returned as 404. */
public class NotFoundException extends RuntimeException {

    /** @param messageKey key in messages.properties */
    public NotFoundException(String messageKey) {
        super(messageKey);
    }
}
