package br.edu.ifrn.chamados.model;

import jakarta.persistence.*;

@Entity
@Table(name = "setores")
public class Setor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, unique = true, length = 20)
    private String sigla;

    public Setor() {
    }

    public Setor(String nome, String sigla) {
        this.nome = nome;
        this.sigla = sigla;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getSigla() { return sigla; }
    public void atualizar(String nome, String sigla) {
        this.nome = nome;
        this.sigla = sigla;
    }
}
