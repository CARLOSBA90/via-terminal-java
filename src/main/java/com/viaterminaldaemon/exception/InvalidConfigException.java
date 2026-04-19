package com.viaterminaldaemon.exception;

/**
 * Excepción lanzada cuando {@code commands.json} existe pero contiene JSON inválido o malformado.
 * Extiende {@link RuntimeException} para que el caller decida si la captura o la propaga.
 */
public class InvalidConfigException extends RuntimeException {

    public InvalidConfigException(String message, Throwable cause) {
        super(message, cause);
    }
}
