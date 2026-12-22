package com.bdo.incidents.exception;

public class InvalidUserReferenceException extends RuntimeException {

    public InvalidUserReferenceException(Long userId) {
        super("Assigned user with id " + userId + " does not exist");
    }
}
