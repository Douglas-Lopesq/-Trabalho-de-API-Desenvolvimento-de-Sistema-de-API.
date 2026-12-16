package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.*;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.model.*;
import br.edu.ifrn.chamados.repository.CategoriaRepository;
import br.edu.ifrn.chamados.repository.ChamadoRepository;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@Transactional
public class ChamadoService {
    private final ChamadoRepository chamados;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;

    public ChamadoService(ChamadoRepository chamados, CategoriaRepository categorias,
                          UsuarioRepository usuarios) {
        this.chamados = chamados;
        this.categorias = categorias;
        this.usuarios = usuarios;
    }

    public ChamadoResponse criar(ChamadoRequest request) {
        Usuario solicitante = obterUsuario(request.solicitanteId());
        if (solicitante.getTipo() != TipoUsuario.SOLICITANTE) {
            throw new RegraNegocioException("Apenas usuários SOLICITANTE podem abrir chamados.");
        }
        Categoria categoria = categorias.findById(request.categoriaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria", request.categoriaId()));
        return resposta(chamados.save(new Chamado(request.titulo().trim(), request.descricao().trim(),
                request.local().trim(), request.prioridade(), solicitante, categoria)), false);
    }

    @Transactional(readOnly = true)
    public Page<ChamadoResponse> listar(StatusChamado status, Prioridade prioridade, Long setorId,
                                        Long categoriaId, Long solicitanteId, Long tecnicoId,
                                        LocalDate dataInicio, LocalDate dataFim, Pageable pageable) {
        validarPeriodo(dataInicio, dataFim);
        Specification<Chamado> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (prioridade != null) predicates.add(cb.equal(root.get("prioridade"), prioridade));
            if (setorId != null) predicates.add(cb.equal(root.get("categoria").get("setor").get("id"), setorId));
            if (categoriaId != null) predicates.add(cb.equal(root.get("categoria").get("id"), categoriaId));
            if (solicitanteId != null) predicates.add(cb.equal(root.get("solicitante").get("id"), solicitanteId));
            if (tecnicoId != null) predicates.add(cb.equal(root.get("tecnico").get("id"), tecnicoId));
            if (dataInicio != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dataAbertura"), dataInicio.atStartOfDay()));
            }
            if (dataFim != null) {
                predicates.add(cb.lessThan(root.get("dataAbertura"), dataFim.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return chamados.findAll(spec, pageable).map(chamado -> resposta(chamado, false));
    }

    @Transactional(readOnly = true)
    public ChamadoResponse buscar(Long id) {
        return resposta(obterChamado(id), true);
    }

    @Transactional(readOnly = true)
    public Page<ChamadoResponse> listarPorUsuario(Long usuarioId, StatusChamado status, Pageable pageable) {
        Usuario usuario = obterUsuario(usuarioId);
        Specification<Chamado> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (usuario.getTipo() == TipoUsuario.SOLICITANTE) {
                predicates.add(cb.equal(root.get("solicitante").get("id"), usuarioId));
            } else {
                predicates.add(cb.equal(root.get("tecnico").get("id"), usuarioId));
            }
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return chamados.findAll(spec, pageable).map(chamado -> resposta(chamado, false));
    }

    public ChamadoResponse assumir(Long id, Long tecnicoId) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        exigirStatus(chamado, StatusChamado.ABERTO);
        Usuario tecnico = obterUsuario(tecnicoId);
        if (tecnico.getTipo() != TipoUsuario.TECNICO) {
            throw new RegraNegocioException("Apenas um técnico pode assumir o chamado.");
        }
        if (!tecnico.getSetor().getId().equals(chamado.getCategoria().getSetor().getId())) {
            throw new RegraNegocioException("O técnico não pertence ao setor responsável pela categoria.");
        }
        chamado.assumir(tecnico);
        return resposta(chamados.save(chamado), true);
    }

    public ChamadoResponse resolver(Long id, ResolucaoRequest request) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        exigirStatus(chamado, StatusChamado.EM_ATENDIMENTO);
        if (chamado.getTecnico() == null || !chamado.getTecnico().getId().equals(request.tecnicoId())) {
            throw new RegraNegocioException("Somente o técnico atribuído pode resolver o chamado.");
        }
        chamado.resolver(request.solucao().trim());
        return resposta(chamados.save(chamado), true);
    }

    public ChamadoResponse cancelar(Long id, Long solicitanteId) {
        Chamado chamado = obterChamadoParaAtualizar(id);
        exigirStatus(chamado, StatusChamado.ABERTO);
        if (!chamado.getSolicitante().getId().equals(solicitanteId)) {
            throw new RegraNegocioException("Somente o solicitante do chamado pode cancelá-lo.");
        }
        chamado.cancelar();
        return resposta(chamados.save(chamado), true);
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
        chamado.adicionarInteracao(new Interacao(request.texto().trim(), chamado, autor));
        return resposta(chamados.save(chamado), true);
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

    private static ChamadoResponse resposta(Chamado chamado, boolean incluirInteracoes) {
        var lista = incluirInteracoes
                ? chamado.getInteracoes().stream()
                    .map(interacao -> new InteracaoResponse(interacao.getId(), interacao.getTexto(),
                            interacao.getDataHora(), interacao.getAutor().getId(), interacao.getAutor().getNome()))
                    .toList()
                : java.util.List.<InteracaoResponse>of();
        return new ChamadoResponse(
                chamado.getId(), chamado.getTitulo(), chamado.getDescricao(), chamado.getLocal(),
                chamado.getPrioridade(), chamado.getStatus(), chamado.getDataAbertura(),
                chamado.getDataFechamento(), chamado.getSolucao(),
                chamado.getSolicitante().getId(), chamado.getSolicitante().getNome(),
                chamado.getCategoria().getId(), chamado.getCategoria().getNome(),
                chamado.getCategoria().getSetor().getId(), chamado.getCategoria().getSetor().getNome(),
                chamado.getTecnico() == null ? null : chamado.getTecnico().getId(),
                chamado.getTecnico() == null ? null : chamado.getTecnico().getNome(), lista
        );
    }
}
