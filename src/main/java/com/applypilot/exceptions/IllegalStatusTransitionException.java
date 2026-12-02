package com.applypilot.exceptions;

public class IllegalStatusTransitionException extends RuntimeException {
    public IllegalStatusTransitionException(String message) { super(message); }
}