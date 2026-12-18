package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.CategoriaRequest;
import br.edu.ifrn.chamados.dto.CategoriaResponse;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.model.Categoria;
import br.edu.ifrn.chamados.model.Setor;
import br.edu.ifrn.chamados.repository.CategoriaRepository;
import br.edu.ifrn.chamados.repository.ChamadoRepository;
import br.edu.ifrn.chamados.mapper.CategoriaMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CategoriaService {
    private final CategoriaRepository categorias;
    private final ChamadoRepository chamados;
    private final SetorService setorService;
    private final CategoriaMapper categoriaMapper;

    public CategoriaService(CategoriaRepository categorias, ChamadoRepository chamados,
                            SetorService setorService, CategoriaMapper categoriaMapper) {
        this.categorias = categorias;
        this.chamados = chamados;
        this.setorService = setorService;
        this.categoriaMapper = categoriaMapper;
    }

    @Transactional(readOnly = true)
    public Page<CategoriaResponse> listar(String nome, Long setorId, Pageable pageable) {
        Specification<Categoria> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (nome != null && !nome.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
            }
            if (setorId != null) predicates.add(cb.equal(root.get("setor").get("id"), setorId));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return categorias.findAll(spec, pageable).map(categoriaMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CategoriaResponse buscar(Long id) {
        return categoriaMapper.toResponse(obter(id));
    }

    @Transactional(readOnly = true)
    public Page<CategoriaResponse> listarPorSetor(Long setorId, Pageable pageable) {
        setorService.obter(setorId);
        return categorias.findAll((root, query, cb) -> cb.equal(root.get("setor").get("id"), setorId), pageable)
                .map(categoriaMapper::toResponse);
    }

    public CategoriaResponse criar(CategoriaRequest request) {
        Setor setor = setorService.obter(request.setorId());
        validarNome(request.nome(), setor.getId(), null);
        Categoria categoria = categoriaMapper.toEntity(request);
        categoria.atualizar(request.nome().trim(), request.descricao().trim(), setor);
        return categoriaMapper.toResponse(categorias.save(categoria));
    }

    public CategoriaResponse atualizar(Long id, CategoriaRequest request) {
        Categoria categoria = obter(id);
        Setor setor = setorService.obter(request.setorId());
        validarNome(request.nome(), setor.getId(), id);
        categoriaMapper.updateEntity(request, categoria);
        categoria.atualizar(request.nome().trim(), request.descricao().trim(), setor);
        return categoriaMapper.toResponse(categorias.save(categoria));
    }

    public void excluir(Long id) {
        Categoria categoria = obter(id);
        if (chamados.existsByCategoriaId(id)) {
            throw new RegraNegocioException("Não é possível excluir categoria que tenha chamados vinculados.");
        }
        categorias.delete(categoria);
    }

    private void validarNome(String nome, Long setorId, Long id) {
        boolean duplicado = id == null
                ? categorias.existsByNomeIgnoreCaseAndSetorId(nome.trim(), setorId)
                : categorias.existsByNomeIgnoreCaseAndSetorIdAndIdNot(nome.trim(), setorId, id);
        if (duplicado) throw new RegraNegocioException("Já existe uma categoria com este nome neste setor.");
    }

    private Categoria obter(Long id) {
        return categorias.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Categoria", id));
    }
}
