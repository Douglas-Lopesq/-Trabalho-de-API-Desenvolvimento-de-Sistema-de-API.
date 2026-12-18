package br.edu.ifrn.chamados.model;

import jakarta.persistence.*;

@Entity
@Table(name = "categorias")
public class Categoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 500)
    private String descricao;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "setor_id", nullable = false)
    private Setor setor;

    protected Categoria() {
    }

    public Categoria(String nome, String descricao, Setor setor) {
        this.nome = nome;
        this.descricao = descricao;
        this.setor = setor;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getDescricao() { return descricao; }
    public Setor getSetor() { return setor; }
    public void atualizar(String nome, String descricao, Setor setor) {
        this.nome = nome;
        this.descricao = descricao;
        this.setor = setor;
    }
}
