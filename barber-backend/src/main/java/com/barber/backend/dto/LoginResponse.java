package com.barber.backend.dto;

public record LoginResponse(String token, UsuarioResponse user) {
}
