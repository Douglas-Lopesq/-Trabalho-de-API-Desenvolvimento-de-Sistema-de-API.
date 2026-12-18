package br.edu.ifrn.chamados.dto;

import org.springframework.data.domain.Page;
import java.util.List;
import java.util.function.Function;

public record PaginaResponse<T>(List<T> itens, int pagina, int tamanho,
                                long totalElementos, int totalPaginas) {
    public static <S, T> PaginaResponse<T> de(Page<S> page, Function<S, T> mapper) {
        return new PaginaResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()
        );
    }
}
