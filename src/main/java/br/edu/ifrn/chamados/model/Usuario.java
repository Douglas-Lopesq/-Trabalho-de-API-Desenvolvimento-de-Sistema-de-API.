package br.edu.ifrn.chamados.model;

import jakarta.persistence.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Entity
@Table(name = "usuarios")
public class Usuario implements UserDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String nome;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, unique = true, length = 40)
    private String matricula;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoUsuario tipo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "setor_id")
    private Setor setor;

    @Column(nullable = false)
    private String senha;

    @Column(nullable = false)
    private boolean ativo;

    public Usuario() {
    }

    public Usuario(String nome, String email, String matricula, TipoUsuario tipo, Setor setor, String senha, boolean ativo) {
        atualizar(nome, email, matricula, tipo, setor, senha, ativo);
    }

    public Usuario(String nome, String email, String matricula, TipoUsuario tipo, Setor setor) {
        this(nome, email, matricula, tipo, setor,
                "$2b$10$Rmf.gHEkCB2dfGS0jlUmouH7/NuWQzL0h9PTu6QjjLo/aiU2taoRi", true);
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getMatricula() { return matricula; }
    public TipoUsuario getTipo() { return tipo; }
    public Setor getSetor() { return setor; }
    public String getSenha() { return senha; }
    public boolean isAtivo() { return ativo; }
    public void atualizar(String nome, String email, String matricula, TipoUsuario tipo, Setor setor, String senha, boolean ativo) {
        this.nome = nome;
        this.email = email;
        this.matricula = matricula;
        this.tipo = tipo;
        this.setor = setor;
        this.senha = senha;
        this.ativo = ativo;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + tipo.name()));
    }

    @Override
    public String getPassword() {
        return senha;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return ativo;
    }
}
