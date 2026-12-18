package br.edu.ifrn.chamados.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResolucaoRequest(
        @NotNull Long tecnicoId,
        @NotBlank @Size(max = 2000) String solucao
) {
}
