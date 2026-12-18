package br.edu.ifrn.chamados.exception;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class PaginacaoTest {
    private static final Set<String> CAMPOS = Set.of("id", "nome");

    @Test
    void aplicaPadraoDeTamanhoMaximo() {
        Pageable pageable = Paginacao.criar(2, 100, "nome,desc", CAMPOS);

        assertEquals(2, pageable.getPageNumber());
        assertEquals(50, pageable.getPageSize());
        assertEquals("nome: DESC", pageable.getSort().toString());
    }

    @Test
    void rejeitaPaginaETamanhoInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> Paginacao.criar(-1, 10, "id,asc", CAMPOS));
        assertThrows(IllegalArgumentException.class, () -> Paginacao.criar(0, 0, "id,asc", CAMPOS));
    }

    @Test
    void rejeitaOrdenacaoForaDaListaPermitida() {
        assertThrows(IllegalArgumentException.class, () -> Paginacao.criar(0, 10, "senha,desc", CAMPOS));
        assertThrows(IllegalArgumentException.class, () -> Paginacao.criar(0, 10, "id,sideways", CAMPOS));
    }
}
