package br.edu.ifrn.chamados.model;

import jakarta.persistence.*;

@Entity
@Table(name = "usuarios")
public class Usuario {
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

    protected Usuario() {
    }

    public Usuario(String nome, String email, String matricula, TipoUsuario tipo, Setor setor) {
        atualizar(nome, email, matricula, tipo, setor);
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getMatricula() { return matricula; }
    public TipoUsuario getTipo() { return tipo; }
    public Setor getSetor() { return setor; }
    public void atualizar(String nome, String email, String matricula, TipoUsuario tipo, Setor setor) {
        this.nome = nome;
        this.email = email;
        this.matricula = matricula;
        this.tipo = tipo;
        this.setor = setor;
    }
}
