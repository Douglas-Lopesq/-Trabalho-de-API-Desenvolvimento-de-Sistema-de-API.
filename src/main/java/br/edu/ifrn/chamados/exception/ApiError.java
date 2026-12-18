package br.edu.ifrn.chamados.exception;

import java.time.Instant;

public record ApiError(Instant timestamp, int status, String mensagem, String caminho) {
}
