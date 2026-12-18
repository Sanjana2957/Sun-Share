package com.sample.sunshare.dto;

import com.sample.sunshare.models.User;

public record ProfileResponse(Long userId, String name, String email, String role) {
    public static ProfileResponse from(User user) {
        return new ProfileResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
