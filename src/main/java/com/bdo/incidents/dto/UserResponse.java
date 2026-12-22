package com.bdo.incidents.dto;

import com.bdo.incidents.model.User;

public record UserResponse(
        Long id,
        String name,
        String email
) {
    public static UserResponse from(User user) {
        if (user == null) {
            return null;
        }
        return new UserResponse(user.id(), user.name(), user.email());
    }
}
