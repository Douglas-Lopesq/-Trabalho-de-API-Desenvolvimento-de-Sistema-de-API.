package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.SetorRequest;
import br.edu.ifrn.chamados.dto.SetorResponse;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.model.Setor;
import br.edu.ifrn.chamados.repository.CategoriaRepository;
import br.edu.ifrn.chamados.repository.ChamadoRepository;
import br.edu.ifrn.chamados.repository.SetorRepository;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import br.edu.ifrn.chamados.mapper.SetorMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SetorService {
    private final SetorRepository setores;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final ChamadoRepository chamados;
    private final SetorMapper setorMapper;

    public SetorService(SetorRepository setores, CategoriaRepository categorias,
                        UsuarioRepository usuarios, ChamadoRepository chamados, SetorMapper setorMapper) {
        this.setores = setores;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.chamados = chamados;
        this.setorMapper = setorMapper;
    }

    @Transactional(readOnly = true)
    public Page<SetorResponse> listar(String nome, Pageable pageable) {
        Specification<Setor> spec = (root, query, cb) -> {
            if (nome == null || nome.isBlank()) return cb.conjunction();
            return cb.like(cb.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%");
        };
        return setores.findAll(spec, pageable).map(setorMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SetorResponse buscar(Long id) {
        return setorMapper.toResponse(obter(id));
    }

    public SetorResponse criar(SetorRequest request) {
        if (setores.existsBySiglaIgnoreCase(request.sigla().trim())) {
            throw new RegraNegocioException("Já existe um setor com esta sigla.");
        }
        Setor setor = setorMapper.toEntity(request);
        setor.atualizar(request.nome().trim(), request.sigla().trim());
        return setorMapper.toResponse(setores.save(setor));
    }

    public SetorResponse atualizar(Long id, SetorRequest request) {
        Setor setor = obter(id);
        if (setores.existsBySiglaIgnoreCaseAndIdNot(request.sigla().trim(), id)) {
            throw new RegraNegocioException("Já existe um setor com esta sigla.");
        }
        setorMapper.updateEntity(request, setor);
        return setorMapper.toResponse(setores.save(setor));
    }

    public void excluir(Long id) {
        Setor setor = obter(id);
        if (chamados.existsByCategoriaSetorId(id) || categorias.existsBySetorId(id)
                || usuarios.existsBySetorIdAndTipo(id, br.edu.ifrn.chamados.model.TipoUsuario.TECNICO)) {
            throw new RegraNegocioException("Não é possível excluir setor com categorias, técnicos ou chamados vinculados.");
        }
        setores.delete(setor);
    }

    public Setor obter(Long id) {
        return setores.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Setor", id));
    }
}
