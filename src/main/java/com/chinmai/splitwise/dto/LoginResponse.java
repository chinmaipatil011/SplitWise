package com.chinmai.splitwise.dto;

public class LoginResponse {

    private String token;
    private String message;
    private Long userId;
    private String name;

    public LoginResponse(String token, String message) {
        this.token = token;
        this.message = message;
    }

    public LoginResponse(String token, String message, Long userId, String name) {
        this.token = token;
        this.message = message;
        this.userId = userId;
        this.name = name;
    }

    public String getToken() {
        return token;
    }

    public String getMessage() {
        return message;
    }

    public Long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }
}
