package com.bdo.incidents.exception;

public class IncidentClosedException extends RuntimeException {

    public IncidentClosedException(Long id) {
        super("Incident with id " + id + " is CERRADA and cannot be reopened or modified");
    }
}
