package com.example.boletoriskengine.exception;

public class AlertaNaoEncontradoException extends RuntimeException {
    public AlertaNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}