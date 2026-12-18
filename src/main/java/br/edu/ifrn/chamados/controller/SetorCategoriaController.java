package br.edu.ifrn.chamados.controller;

import br.edu.ifrn.chamados.dto.CategoriaResponse;
import br.edu.ifrn.chamados.dto.PaginaResponse;
import br.edu.ifrn.chamados.exception.Paginacao;
import br.edu.ifrn.chamados.service.CategoriaService;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import java.util.Set;

@RestController
@RequestMapping("/setores/{setorId}/categorias")
public class SetorCategoriaController {
    private final CategoriaService service;

    public SetorCategoriaController(CategoriaService service) {
        this.service = service;
    }

    @GetMapping
    public PaginaResponse<CategoriaResponse> listar(
            @PathVariable Long setorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,asc") String sort) {
        Page<CategoriaResponse> resultado = service.listarPorSetor(setorId,
                Paginacao.criar(page, size, sort, Set.of("id", "nome", "descricao")));
        return PaginaResponse.de(resultado, item -> item);
    }
}
