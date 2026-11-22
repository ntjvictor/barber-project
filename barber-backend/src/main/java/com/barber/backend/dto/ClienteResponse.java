package com.barber.backend.dto;

import com.barber.backend.entity.User;

public record ClienteResponse(Long id, String name, String email, String phone) {

    public static ClienteResponse de(User u) {
        return new ClienteResponse(u.getId(), u.getName(), u.getEmail(), u.getPhone());
    }
}
