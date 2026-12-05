package com.stokai.service;

/** Erreur métier : renvoyée au frontend avec un message lisible (HTTP 400). */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
