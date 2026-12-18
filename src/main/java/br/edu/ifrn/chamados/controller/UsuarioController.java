package br.edu.ifrn.chamados.controller;

import br.edu.ifrn.chamados.dto.PaginaResponse;
import br.edu.ifrn.chamados.dto.UsuarioRequest;
import br.edu.ifrn.chamados.dto.UsuarioResponse;
import br.edu.ifrn.chamados.dto.ChamadoResponse;
import br.edu.ifrn.chamados.exception.Paginacao;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.service.UsuarioService;
import br.edu.ifrn.chamados.service.ChamadoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Set;

@RestController
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService service;
    private final ChamadoService chamadoService;

    public UsuarioController(UsuarioService service, ChamadoService chamadoService) {
        this.service = service;
        this.chamadoService = chamadoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioResponse criar(@Valid @RequestBody UsuarioRequest request) {
        return service.criar(request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PaginaResponse<UsuarioResponse> listar(
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) TipoUsuario tipo,
            @RequestParam(required = false) Long setorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {
        Page<UsuarioResponse> resultado = service.listar(nome, tipo, setorId,
                Paginacao.criar(page, size, sort, Set.of("id", "nome", "email", "matricula")));
        return PaginaResponse.de(resultado, item -> item);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioResponse atualizar(@PathVariable Long id, @Valid @RequestBody UsuarioRequest request) {
        return service.atualizar(id, request);
    }

    @GetMapping("/{id}/chamados")
    @PreAuthorize("hasAnyRole('ADMIN','SOLICITANTE','TECNICO')")
    public PaginaResponse<ChamadoResponse> listarChamados(
            @PathVariable Long id,
            @RequestParam(required = false) br.edu.ifrn.chamados.model.StatusChamado status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "dataAbertura,desc") String sort) {
        Page<ChamadoResponse> resultado = chamadoService.listarPorUsuario(id, status,
                Paginacao.criar(page, size, sort,
                        Set.of("id", "titulo", "local", "prioridade", "status", "dataAbertura", "dataFechamento")));
        return PaginaResponse.de(resultado, item -> item);
    }
}
