package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.*;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.model.*;
import br.edu.ifrn.chamados.repository.CategoriaRepository;
import br.edu.ifrn.chamados.repository.ChamadoRepository;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import br.edu.ifrn.chamados.mapper.ChamadoMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@Transactional
public class ChamadoService {
    private final ChamadoRepository chamados;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final ChamadoMapper chamadoMapper;

    public ChamadoService(ChamadoRepository chamados, CategoriaRepository categorias,
                          UsuarioRepository usuarios, ChamadoMapper chamadoMapper) {
        this.chamados = chamados;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.chamadoMapper = chamadoMapper;
    }

    public ChamadoResponse criar(ChamadoRequest request) {
        Usuario solicitante = obterUsuario(request.solicitanteId());
        if (solicitante.getTipo() != TipoUsuario.SOLICITANTE) {
            throw new RegraNegocioException("Apenas usuários SOLICITANTE podem abrir chamados.");
        }
        Categoria categoria = categorias.findById(request.categoriaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria", request.categoriaId()));
        exigirIdentidade(request.solicitanteId(), "Somente o próprio solicitante pode abrir este chamado.");
        return chamadoMapper.toResponse(chamados.save(new Chamado(request.titulo().trim(), request.descricao().trim(),
                request.local().trim(), request.prioridade(), solicitante, categoria)));
    }

    @Transactional(readOnly = true)
    public Page<ChamadoResponse> listar(StatusChamado status, Prioridade prioridade, Long setorId,
                                        Long categoriaId, Long solicitanteId, Long tecnicoId,
                                        LocalDate dataInicio, LocalDate dataFim, Pageable pageable) {
        validarPeriodo(dataInicio, dataFim);
        Usuario autenticado = usuarioAutenticado();
        Long setorFiltrado = setorId;
        Long solicitanteFiltrado = solicitanteId;
        if (autenticado != null && autenticado.getTipo() == TipoUsuario.SOLICITANTE) {
            if (solicitanteFiltrado != null && !solicitanteFiltrado.equals(autenticado.getId())) {
                throw new org.springframework.security.access.AccessDeniedException("Solicitante não pode listar chamados de outro usuário.");
            }
            solicitanteFiltrado = autenticado.getId();
        } else if (autenticado != null && autenticado.getTipo() == TipoUsuario.TECNICO) {
            if (setorFiltrado != null && !setorFiltrado.equals(autenticado.getSetor().getId())) {
                throw new org.springframework.security.access.AccessDeniedException("Técnico não pode listar chamados de outro setor.");
            }
            setorFiltrado = autenticado.getSetor().getId();
        }
        Long setorFinal = setorFiltrado;
        Long solicitanteFinal = solicitanteFiltrado;
        Specification<Chamado> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (prioridade != null) predicates.add(cb.equal(root.get("prioridade"), prioridade));
            if (setorFinal != null) predicates.add(cb.equal(root.get("categoria").get("setor").get("id"), setorFinal));
            if (categoriaId != null) predicates.add(cb.equal(root.get("categoria").get("id"), categoriaId));
            if (solicitanteFinal != null) predicates.add(cb.equal(root.get("solicitante").get("id"), solicitanteFinal));
            if (tecnicoId != null) predicates.add(cb.equal(root.get("tecnico").get("id"), tecnicoId));
            if (dataInicio != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dataAbertura"), dataInicio.atStartOfDay()));
            }
            if (dataFim != null) {
                predicates.add(cb.lessThan(root.get("dataAbertura"), dataFim.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return chamados.findAll(spec, pageable).map(chamadoMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ChamadoResponse buscar(Long id) {
        Chamado chamado = obterChamado(id);
        Usuario autenticado = usuarioAutenticado();
        if (autenticado != null && autenticado.getTipo() == TipoUsuario.SOLICITANTE
                && !chamado.getSolicitante().getId().equals(autenticado.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Solicitante não pode consultar chamado de outro usuário.");
        }
        if (autenticado != null && autenticado.getTipo() == TipoUsuario.TECNICO
                && !chamado.getCategoria().getSetor().getId().equals(autenticado.getSetor().getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Técnico não pode consultar chamado de outro setor.");
        }
        return chamadoMapper.toResponse(chamado);
    }

    @Transactional(readOnly = true)
    public Page<ChamadoResponse> listarPorUsuario(Long usuarioId, StatusChamado status, Pageable pageable) {
        Usuario usuario = obterUsuario(usuarioId);
        Usuario autenticado = usuarioAutenticado();

        if (autenticado != null && autenticado.getTipo() == TipoUsuario.SOLICITANTE
                && !autenticado.getId().equals(usuarioId)) {
            throw new org.springframework.security.access.AccessDeniedException("Solicitante não pode listar chamados de outro usuário.");
        }
        if (autenticado != null && autenticado.getTipo() == TipoUsuario.TECNICO
                && (!usuarioId.equals(autenticado.getId())
                || usuario.getTipo() != TipoUsuario.TECNICO)) {
            throw new org.springframework.security.access.AccessDeniedException("Técnico não pode listar chamados fora do próprio perfil.");
        }

        Specification<Chamado> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (usuario.getTipo() == TipoUsuario.SOLICITANTE) {
                predicates.add(cb.equal(root.get("solicitante").get("id"), usuarioId));
            } else if (usuario.getTipo() == TipoUsuario.TECNICO) {
                predicates.add(cb.equal(root.get("tecnico").get("id"), usuarioId));
                if (autenticado != null && autenticado.getTipo() == TipoUsuario.TECNICO) {
                    predicates.add(cb.equal(root.get("categoria").get("setor").get("id"),
                            autenticado.getSetor().getId()));
                }
            }
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return chamados.findAll(spec, pageable).map(chamadoMapper::toResponse);
    }

    public ChamadoResponse assumir(Long id, Long tecnicoId) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        exigirStatus(chamado, StatusChamado.ABERTO);
        exigirIdentidade(tecnicoId, "Somente o próprio técnico pode assumir este chamado.");
        Usuario tecnico = obterUsuario(tecnicoId);
        if (tecnico.getTipo() != TipoUsuario.TECNICO) {
            throw new RegraNegocioException("Apenas um técnico pode assumir o chamado.");
        }
        if (!tecnico.getSetor().getId().equals(chamado.getCategoria().getSetor().getId())) {
            throw new RegraNegocioException("O técnico não pertence ao setor responsável pela categoria.");
        }
        chamado.assumir(tecnico);
        return chamadoMapper.toResponse(chamados.save(chamado));
    }

    public ChamadoResponse resolver(Long id, ResolucaoRequest request) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        exigirStatus(chamado, StatusChamado.EM_ATENDIMENTO);
        exigirIdentidade(request.tecnicoId(), "Somente o próprio técnico atribuído pode resolver este chamado.");
        if (chamado.getTecnico() == null || !chamado.getTecnico().getId().equals(request.tecnicoId())) {
            throw new RegraNegocioException("Somente o técnico atribuído pode resolver o chamado.");
        }
        chamado.resolver(request.solucao().trim());
        return chamadoMapper.toResponse(chamados.save(chamado));
    }

    public ChamadoResponse cancelar(Long id, Long solicitanteId) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        exigirStatus(chamado, StatusChamado.ABERTO);
        exigirIdentidade(solicitanteId, "Somente o próprio solicitante pode cancelar este chamado.");
        if (!chamado.getSolicitante().getId().equals(solicitanteId)) {
            throw new RegraNegocioException("Somente o solicitante do chamado pode cancelá-lo.");
        }
        chamado.cancelar();
        return chamadoMapper.toResponse(chamados.save(chamado));
    }

    public ChamadoResponse adicionarInteracao(Long id, InteracaoRequest request) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        if (chamado.getStatus() == StatusChamado.RESOLVIDO || chamado.getStatus() == StatusChamado.CANCELADO) {
            throw new RegraNegocioException("Chamados encerrados não aceitam novas interações.");
        }
        Usuario autor = obterUsuario(request.autorId());
        boolean solicitante = chamado.getSolicitante().getId().equals(autor.getId());
        boolean tecnicoAtribuido = chamado.getTecnico() != null
                && chamado.getTecnico().getId().equals(autor.getId());
        if (!solicitante && !tecnicoAtribuido) {
            throw new RegraNegocioException("Somente o solicitante e o técnico atribuído podem interagir.");
        }
        exigirIdentidade(request.autorId(), "Somente o próprio participante pode registrar a interação.");
        chamado.adicionarInteracao(new Interacao(request.texto().trim(), chamado, autor));
        return chamadoMapper.toResponse(chamados.save(chamado));
    }

    private void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new IllegalArgumentException("dataFim não pode ser anterior a dataInicio.");
        }
    }

    private void exigirStatus(Chamado chamado, StatusChamado esperado) {
        if (chamado.getStatus() != esperado) {
            throw new RegraNegocioException("A transição não é permitida para o status " + chamado.getStatus() + ".");
        }
    }

    private Chamado obterChamado(Long id) {
        return chamados.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Chamado", id));
    }

    private Chamado obterChamadoParaAtualizar(Long id) {
        return chamados.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Chamado", id));
    }

    private Usuario obterUsuario(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Usuário", id));
    }

    private Usuario usuarioAutenticado() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Usuario usuario)) {
            return null;
        }
        return usuario;
    }

    private void exigirIdentidade(Long usuarioId, String mensagem) {
        Usuario autenticado = usuarioAutenticado();
        if (autenticado != null && autenticado.getTipo() != TipoUsuario.ADMIN
                && !autenticado.getId().equals(usuarioId)) {
            throw new RegraNegocioException(mensagem);
        }
    }
}
