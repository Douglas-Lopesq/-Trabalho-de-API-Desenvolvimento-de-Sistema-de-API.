package br.edu.ifrn.chamados.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChamadoTest {
    @Test
    void inicializaEConcluiChamadoComSolucaoEDataDeFechamento() {
        Setor setor = new Setor("Tecnologia da Informação", "COTIC");
        Categoria categoria = new Categoria("Rede", "Wi-Fi", setor);
        Usuario solicitante = new Usuario("Ana", "ana@ifrn.edu.br", "1", TipoUsuario.SOLICITANTE, null);
        Usuario tecnico = new Usuario("Bruno", "bruno@ifrn.edu.br", "2", TipoUsuario.TECNICO, setor);
        Chamado chamado = new Chamado("Sem Wi-Fi", "A rede caiu.", "Sala 1", null, solicitante, categoria);

        assertEquals(StatusChamado.ABERTO, chamado.getStatus());
        assertEquals(Prioridade.MEDIA, chamado.getPrioridade());
        assertNotNull(chamado.getDataAbertura());

        chamado.assumir(tecnico);
        assertEquals(StatusChamado.EM_ATENDIMENTO, chamado.getStatus());
        chamado.resolver("Roteador reiniciado.");

        assertEquals(StatusChamado.RESOLVIDO, chamado.getStatus());
        assertEquals("Roteador reiniciado.", chamado.getSolucao());
        assertNotNull(chamado.getDataFechamento());
    }
}
