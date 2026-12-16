package com.jobportal.dto;

public record AuthResponse(String token, UserResponse user) {
}
