package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.UsuarioRequest;
import br.edu.ifrn.chamados.dto.UsuarioResponse;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.mapper.UsuarioMapper;
import br.edu.ifrn.chamados.model.Setor;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.model.Usuario;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final SetorService setorService;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarios, SetorService setorService,
                          UsuarioMapper usuarioMapper, PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.setorService = setorService;
        this.usuarioMapper = usuarioMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<UsuarioResponse> listar(String nome, TipoUsuario tipo, Long setorId, Pageable pageable) {
        Specification<Usuario> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (nome != null && !nome.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
            }
            if (tipo != null) predicates.add(cb.equal(root.get("tipo"), tipo));
            if (setorId != null) predicates.add(cb.equal(root.get("setor").get("id"), setorId));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return usuarios.findAll(spec, pageable).map(usuarioMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse buscar(Long id) {
        return usuarioMapper.toResponse(obter(id));
    }

    public UsuarioResponse criar(UsuarioRequest request) {
        Setor setor = validarSetor(request.tipo(), request.setorId());
        validarUnicos(request.email(), request.matricula(), null);
        if (request.senha() == null || request.senha().isBlank()) {
            throw new IllegalArgumentException("senha é obrigatória.");
        }
        boolean ativo = request.ativo() == null || request.ativo();
        Usuario usuario = usuarioMapper.toEntity(request);
        usuario.atualizar(request.nome().trim(), request.email().trim(), request.matricula().trim(),
                request.tipo(), setor, passwordEncoder.encode(request.senha()), ativo);
        return usuarioMapper.toResponse(usuarios.save(usuario));
    }

    public UsuarioResponse atualizar(Long id, UsuarioRequest request) {
        Usuario usuario = obter(id);
        Setor setor = validarSetor(request.tipo(), request.setorId());
        validarUnicos(request.email(), request.matricula(), id);
        usuarioMapper.updateEntity(request, usuario);
        String senha = request.senha() == null || request.senha().isBlank()
                ? usuario.getPassword()
                : passwordEncoder.encode(request.senha());
        boolean ativo = request.ativo() == null ? usuario.isAtivo() : request.ativo();
        usuario.atualizar(request.nome().trim(), request.email().trim(), request.matricula().trim(),
                request.tipo(), setor, senha, ativo);
        return usuarioMapper.toResponse(usuarios.save(usuario));
    }

    public Usuario obter(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Usuário", id));
    }

    private Setor validarSetor(TipoUsuario tipo, Long setorId) {
        if (tipo == TipoUsuario.TECNICO && setorId == null) {
            throw new RegraNegocioException("Técnicos devem pertencer a um setor.");
        }
        if ((tipo == TipoUsuario.ADMIN || tipo == TipoUsuario.SOLICITANTE) && setorId != null) {
            throw new RegraNegocioException(tipo + " não deve estar vinculado a um setor.");
        }
        return setorId == null ? null : setorService.obter(setorId);
    }

    private void validarUnicos(String email, String matricula, Long id) {
        boolean emailDuplicado = id == null
                ? usuarios.existsByEmailIgnoreCase(email.trim())
                : usuarios.existsByEmailIgnoreCaseAndIdNot(email.trim(), id);
        if (emailDuplicado) throw new RegraNegocioException("Já existe um usuário com este e-mail.");

        boolean matriculaDuplicada = id == null
                ? usuarios.existsByMatriculaIgnoreCase(matricula.trim())
                : usuarios.existsByMatriculaIgnoreCaseAndIdNot(matricula.trim(), id);
        if (matriculaDuplicada) throw new RegraNegocioException("Já existe um usuário com esta matrícula.");
    }
}
