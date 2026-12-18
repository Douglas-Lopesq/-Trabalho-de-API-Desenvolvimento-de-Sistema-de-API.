package br.edu.ifrn.chamados.repository;

import br.edu.ifrn.chamados.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    boolean existsByMatriculaIgnoreCase(String matricula);
    boolean existsByMatriculaIgnoreCaseAndIdNot(String matricula, Long id);
    boolean existsBySetorIdAndTipo(Long setorId, br.edu.ifrn.chamados.model.TipoUsuario tipo);
    Optional<Usuario> findByEmailIgnoreCase(String email);
}
