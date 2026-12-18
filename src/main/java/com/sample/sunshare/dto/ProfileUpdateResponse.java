package com.sample.sunshare.dto;

public record ProfileUpdateResponse(
        Long userId,
        String name,
        String email,
        String role,
        String token) {
}
