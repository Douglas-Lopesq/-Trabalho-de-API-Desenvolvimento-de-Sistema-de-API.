package br.edu.ifrn.chamados.controller;

import br.edu.ifrn.chamados.dto.*;
import br.edu.ifrn.chamados.exception.Paginacao;
import br.edu.ifrn.chamados.model.Prioridade;
import br.edu.ifrn.chamados.model.StatusChamado;
import br.edu.ifrn.chamados.service.ChamadoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Set;

@RestController
@RequestMapping("/chamados")
public class ChamadoController {
    private static final Set<String> CAMPOS_ORDENACAO =
            Set.of("id", "titulo", "local", "prioridade", "status", "dataAbertura", "dataFechamento");
    private final ChamadoService service;

    public ChamadoController(ChamadoService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ChamadoResponse criar(@Valid @RequestBody ChamadoRequest request) {
        return service.criar(request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SOLICITANTE','TECNICO')")
    public PaginaResponse<ChamadoResponse> listar(
            @RequestParam(required = false) StatusChamado status,
            @RequestParam(required = false) Prioridade prioridade,
            @RequestParam(required = false) Long setorId,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long solicitanteId,
            @RequestParam(required = false) Long tecnicoId,
            @RequestParam(required = false) LocalDate dataInicio,
            @RequestParam(required = false) LocalDate dataFim,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "dataAbertura,desc") String sort) {
        Page<ChamadoResponse> resultado = service.listar(status, prioridade, setorId, categoriaId,
                solicitanteId, tecnicoId, dataInicio, dataFim,
                Paginacao.criar(page, size, sort, CAMPOS_ORDENACAO));
        return PaginaResponse.de(resultado, item -> item);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SOLICITANTE','TECNICO')")
    public ChamadoResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PatchMapping("/{id}/assumir")
    @PreAuthorize("hasRole('TECNICO')")
    public ChamadoResponse assumir(@PathVariable Long id, @Valid @RequestBody AssumirChamadoRequest request) {
        return service.assumir(id, request.tecnicoId());
    }

    @PatchMapping("/{id}/resolver")
    @PreAuthorize("hasRole('TECNICO')")
    public ChamadoResponse resolver(@PathVariable Long id, @Valid @RequestBody ResolucaoRequest request) {
        return service.resolver(id, request);
    }

    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ChamadoResponse cancelar(@PathVariable Long id, @Valid @RequestBody CancelarChamadoRequest request) {
        return service.cancelar(id, request.solicitanteId());
    }

    @PostMapping("/{id}/interacoes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SOLICITANTE','TECNICO')")
    public ChamadoResponse interagir(@PathVariable Long id, @Valid @RequestBody InteracaoRequest request) {
        return service.adicionarInteracao(id, request);
    }
}
