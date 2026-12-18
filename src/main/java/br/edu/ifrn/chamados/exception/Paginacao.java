package br.edu.ifrn.chamados.exception;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import java.util.Set;

public final class Paginacao {
    private Paginacao() {
    }

    public static Pageable criar(int pagina, int tamanho, String ordenacao, Set<String> camposPermitidos) {
        if (pagina < 0) {
            throw new IllegalArgumentException("page não pode ser negativo.");
        }
        if (tamanho < 1) {
            throw new IllegalArgumentException("size deve ser maior que zero.");
        }

        String[] partes = ordenacao.split(",", -1);
        if (partes.length > 2 || partes[0].isBlank() || !camposPermitidos.contains(partes[0])) {
            throw new IllegalArgumentException("Campo de ordenação inválido.");
        }
        Sort.Direction direcao;
        try {
            direcao = partes.length == 2 ? Sort.Direction.fromString(partes[1]) : Sort.Direction.ASC;
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Direção de ordenação inválida.");
        }
        return PageRequest.of(pagina, Math.min(tamanho, 50), Sort.by(direcao, partes[0]));
    }
}
