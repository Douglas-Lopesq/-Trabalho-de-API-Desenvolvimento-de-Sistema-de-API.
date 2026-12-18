package br.edu.ifrn.chamados.dto;

import br.edu.ifrn.chamados.model.TipoUsuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UsuarioRequest(
        @NotBlank @Size(max = 160) String nome,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 40) String matricula,
        @NotNull TipoUsuario tipo,
        Long setorId,
        @Size(min = 6, max = 100) String senha,
        Boolean ativo
) {
    public UsuarioRequest(String nome, String email, String matricula, TipoUsuario tipo, Long setorId) {
        this(nome, email, matricula, tipo, setorId, null, true);
    }
}
