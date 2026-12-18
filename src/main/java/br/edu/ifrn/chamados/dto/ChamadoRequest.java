package br.edu.ifrn.chamados.dto;

import br.edu.ifrn.chamados.model.Prioridade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChamadoRequest(
        @NotBlank @Size(max = 180) String titulo,
        @NotBlank @Size(max = 2000) String descricao,
        @NotBlank @Size(max = 180) String local,
        Prioridade prioridade,
        @NotNull Long categoriaId,
        @NotNull Long solicitanteId
) {
}
