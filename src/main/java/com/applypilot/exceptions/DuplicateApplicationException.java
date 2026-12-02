package com.applypilot.exceptions;

public class DuplicateApplicationException extends RuntimeException {
    public DuplicateApplicationException(String message)
    {
        super(message);
    }
}