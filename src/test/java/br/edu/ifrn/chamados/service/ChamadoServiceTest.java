package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.ChamadoRequest;
import br.edu.ifrn.chamados.dto.InteracaoRequest;
import br.edu.ifrn.chamados.dto.ResolucaoRequest;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.mapper.ChamadoMapper;
import br.edu.ifrn.chamados.model.*;
import br.edu.ifrn.chamados.repository.CategoriaRepository;
import br.edu.ifrn.chamados.repository.ChamadoRepository;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChamadoServiceTest {
    private ChamadoRepository chamados;
    private CategoriaRepository categorias;
    private UsuarioRepository usuarios;
    private ChamadoService service;
    private Setor setorCotic;
    private Setor setorManut;
    private Usuario solicitante;
    private Usuario tecnicoCotic;
    private Usuario tecnicoManut;
    private Categoria categoria;

    @BeforeEach
    void configurar() {
        chamados = mock(ChamadoRepository.class);
        categorias = mock(CategoriaRepository.class);
        usuarios = mock(UsuarioRepository.class);
        service = new ChamadoService(chamados, categorias, usuarios, mock(ChamadoMapper.class));

        setorCotic = new Setor("Tecnologia", "COTIC");
        setorManut = new Setor("Manutenção", "MANUT");
        ReflectionTestUtils.setField(setorCotic, "id", 1L);
        ReflectionTestUtils.setField(setorManut, "id", 2L);

        solicitante = new Usuario("Ana", "ana@ifrn.edu.br", "20260001", TipoUsuario.SOLICITANTE, null);
        tecnicoCotic = new Usuario("Carla", "carla@ifrn.edu.br", "SERV001", TipoUsuario.TECNICO, setorCotic);
        tecnicoManut = new Usuario("Diego", "diego@ifrn.edu.br", "SERV002", TipoUsuario.TECNICO, setorManut);
        ReflectionTestUtils.setField(solicitante, "id", 1L);
        ReflectionTestUtils.setField(tecnicoCotic, "id", 3L);
        ReflectionTestUtils.setField(tecnicoManut, "id", 4L);

        categoria = new Categoria("Rede", "Problemas de rede", setorCotic);
        ReflectionTestUtils.setField(categoria, "id", 1L);
    }

    @Test
    void chamadoNasceAbertoComPrioridadeMedia() {
        Chamado chamado = new Chamado("Wi-Fi", "Sem conexão", "Sala 1", null, solicitante, categoria);

        assertEquals(StatusChamado.ABERTO, chamado.getStatus());
        assertEquals(Prioridade.MEDIA, chamado.getPrioridade());
    }

    @Test
    void impedeUsuarioNaoSolicitanteDeAbrirChamado() {
        when(usuarios.findById(3L)).thenReturn(Optional.of(tecnicoCotic));

        assertThrows(RegraNegocioException.class, () -> service.criar(
                new ChamadoRequest("Wi-Fi", "Sem conexão", "Sala 1", null, 1L, 3L)));
    }

    @Test
    void permiteTecnicoDoSetorAssumirChamado() {
        Chamado chamado = chamadoAberto();
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));
        when(usuarios.findById(3L)).thenReturn(Optional.of(tecnicoCotic));
        when(chamados.save(chamado)).thenReturn(chamado);

        service.assumir(10L, 3L);

        assertEquals(StatusChamado.EM_ATENDIMENTO, chamado.getStatus());
        assertEquals(tecnicoCotic, chamado.getTecnico());
    }

    @Test
    void impedeTecnicoDeOutroSetorDeAssumirChamado() {
        Chamado chamado = chamadoAberto();
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));
        when(usuarios.findById(4L)).thenReturn(Optional.of(tecnicoManut));

        assertThrows(RegraNegocioException.class, () -> service.assumir(10L, 4L));
    }

    @Test
    void impedeAssumirChamadoQueNaoEstaAberto() {
        Chamado chamado = chamadoAberto();
        chamado.assumir(tecnicoCotic);
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));

        assertThrows(RegraNegocioException.class, () -> service.assumir(10L, 3L));
    }

    @Test
    void permiteSomenteTecnicoAtribuidoResolver() {
        Chamado chamado = chamadoAberto();
        chamado.assumir(tecnicoCotic);
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));
        when(chamados.save(chamado)).thenReturn(chamado);

        service.resolver(10L, new ResolucaoRequest(3L, "Rede restaurada"));

        assertEquals(StatusChamado.RESOLVIDO, chamado.getStatus());
        assertEquals("Rede restaurada", chamado.getSolucao());
    }

    @Test
    void impedeOutroTecnicoDeResolver() {
        Chamado chamado = chamadoAberto();
        chamado.assumir(tecnicoCotic);
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));

        assertThrows(RegraNegocioException.class,
                () -> service.resolver(10L, new ResolucaoRequest(4L, "Rede restaurada")));
    }

    @Test
    void permiteSolicitanteOriginalCancelarChamadoAberto() {
        Chamado chamado = chamadoAberto();
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));
        when(chamados.save(chamado)).thenReturn(chamado);

        service.cancelar(10L, 1L);

        assertEquals(StatusChamado.CANCELADO, chamado.getStatus());
    }

    @Test
    void impedeCancelamentoPorOutroSolicitante() {
        Chamado chamado = chamadoAberto();
        Usuario outroSolicitante = new Usuario("Bruno", "bruno@ifrn.edu.br", "20260002", TipoUsuario.SOLICITANTE, null);
        ReflectionTestUtils.setField(outroSolicitante, "id", 2L);
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));

        assertThrows(RegraNegocioException.class, () -> service.cancelar(10L, 2L));
    }

    @Test
    void impedeInteracaoEmChamadoEncerrado() {
        Chamado chamado = chamadoAberto();
        chamado.cancelar();
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));

        assertThrows(RegraNegocioException.class,
                () -> service.adicionarInteracao(10L, new InteracaoRequest("Texto", 1L)));
    }

    @Test
    void permiteSolicitanteRegistrarInteracao() {
        Chamado chamado = chamadoAberto();
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));
        when(usuarios.findById(1L)).thenReturn(Optional.of(solicitante));
        when(chamados.save(chamado)).thenReturn(chamado);

        service.adicionarInteracao(10L, new InteracaoRequest("Ainda aguarda atendimento", 1L));

        assertEquals(1, chamado.getInteracoes().size());
        assertEquals(solicitante, chamado.getInteracoes().getFirst().getAutor());
    }

    @Test
    void impedeUsuarioNaoParticipanteDeRegistrarInteracao() {
        Chamado chamado = chamadoAberto();
        chamado.assumir(tecnicoCotic);
        when(chamados.findByIdForUpdate(10L)).thenReturn(Optional.of(chamado));
        when(usuarios.findById(4L)).thenReturn(Optional.of(tecnicoManut));

        assertThrows(RegraNegocioException.class,
                () -> service.adicionarInteracao(10L, new InteracaoRequest("Texto", 4L)));
    }

    private Chamado chamadoAberto() {
        Chamado chamado = new Chamado("Wi-Fi", "Sem conexão", "Sala 1", Prioridade.ALTA,
                solicitante, categoria);
        ReflectionTestUtils.setField(chamado, "id", 10L);
        return chamado;
    }
}
