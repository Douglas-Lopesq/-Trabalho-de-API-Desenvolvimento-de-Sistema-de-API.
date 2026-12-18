package br.edu.ifrn.chamados.dto;

public record LoginResponse(String token, String tipo, long expiraEmMs) {
}
