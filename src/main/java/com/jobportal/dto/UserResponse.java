package com.jobportal.dto;

import com.jobportal.model.Role;
import com.jobportal.model.User;

public record UserResponse(Long id, String name, String email, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
