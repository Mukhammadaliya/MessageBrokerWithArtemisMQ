package uz.greenwhite.messagebroker.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import uz.greenwhite.messagebroker.exp.AuthenticationException;

import static org.junit.jupiter.api.Assertions.*;

public class GlobalExceptionHandlerTests {

    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    @Test
    void authenticationException() {
        String errorMessage = "Invalid credentials";
        AuthenticationException exception = new AuthenticationException(errorMessage);

        ResponseEntity<?> response = exceptionHandler.authenticationException(exception);

        assertNotNull(response);
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(errorMessage, response.getBody());
    }

    @Test
    void httpClientErrorException() {
        HttpStatus errorStatus = HttpStatus.BAD_REQUEST;
        String statusText = "Bad Request";
        HttpClientErrorException exception = new HttpClientErrorException(errorStatus, statusText);

        ResponseEntity<?> response = exceptionHandler.httpClientErrorException(exception);

        assertNotNull(response);
        assertEquals(errorStatus, response.getStatusCode());
        assertEquals(statusText, response.getBody());
    }

    @Test
    void handleException() {
        String errorMessage = "Unexpected error occurred";
        Exception exception = new RuntimeException(errorMessage);

        ResponseEntity<?> response = exceptionHandler.handleException(exception);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(errorMessage, response.getBody());
    }

    @Test
    void handleExceptionWithNullMessage() {
        Exception exception = new RuntimeException();

        ResponseEntity<?> response = exceptionHandler.handleException(exception);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNull(response.getBody());
    }


    @Test
    void handleExceptionWithIllegalArgumentException() {
        String errorMessage = "Invalid argument provided";
        Exception exception = new IllegalArgumentException(errorMessage);

        ResponseEntity<?> response = exceptionHandler.handleException(exception);

        assertNotNull(response);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(errorMessage, response.getBody());
    }
}