package br.edu.ifrn.chamados.repository;

import br.edu.ifrn.chamados.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CategoriaRepository extends JpaRepository<Categoria, Long>, JpaSpecificationExecutor<Categoria> {
    boolean existsByNomeIgnoreCaseAndSetorId(String nome, Long setorId);
    boolean existsByNomeIgnoreCaseAndSetorIdAndIdNot(String nome, Long setorId, Long id);
    boolean existsBySetorId(Long setorId);
    boolean existsBySetorIdAndId(Long setorId, Long id);
}
