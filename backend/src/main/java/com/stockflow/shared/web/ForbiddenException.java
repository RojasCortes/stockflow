package com.stockflow.shared.web;

/** A rule other than the user's role forbids the action. Returned as 403. */
public class ForbiddenException extends RuntimeException {

    /** @param messageKey key in messages.properties */
    public ForbiddenException(String messageKey) {
        super(messageKey);
    }
}
