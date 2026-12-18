package br.edu.ifrn.chamados.service;

import br.edu.ifrn.chamados.dto.LoginRequest;
import br.edu.ifrn.chamados.dto.LoginResponse;
import br.edu.ifrn.chamados.dto.RegistrarRequest;
import br.edu.ifrn.chamados.dto.UsuarioResponse;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.mapper.UsuarioMapper;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.model.Usuario;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import br.edu.ifrn.chamados.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {
    private final UsuarioRepository usuarios;
    private final UsuarioMapper usuarioMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UsuarioRepository usuarios, UsuarioMapper usuarioMapper,
                       PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.usuarios = usuarios;
        this.usuarioMapper = usuarioMapper;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public UsuarioResponse registrar(RegistrarRequest request) {
        if (usuarios.existsByEmailIgnoreCase(request.email().trim())) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail.");
        }
        if (usuarios.existsByMatriculaIgnoreCase(request.matricula().trim())) {
            throw new RegraNegocioException("Já existe um usuário com esta matrícula.");
        }
        Usuario usuario = new Usuario(request.nome().trim(), request.email().trim(), request.matricula().trim(),
                TipoUsuario.SOLICITANTE, null, passwordEncoder.encode(request.senha()), true);
        return usuarioMapper.toResponse(usuarios.save(usuario));
    }

    public LoginResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.senha()));
        Usuario usuario = usuarios.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new RegraNegocioException("Credenciais inválidas."));
        return new LoginResponse(jwtService.gerarToken(usuario), "Bearer", jwtService.getExpiracaoMs());
    }
}
