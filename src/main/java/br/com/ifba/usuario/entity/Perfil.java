/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package br.com.ifba.usuario.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 *
 * @author henrymf
 */
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "perfis")
public class Perfil extends PersistenceEntity {

    @Column(name = "nome", nullable = false, unique = true, length = 50)
    @Getter
    @Setter
    @ToString.Include
    private String nome;
    @Column(name = "descricao", length = 255)
    @Getter
    @Setter
    private String descricao;

    @ManyToMany(mappedBy = "perfis", fetch = FetchType.LAZY)
    @Getter
    private List<Usuario> usuarios = new ArrayList<>();

    public Perfil(String nome, String descricao) {
        this.nome = nome;
        this.descricao = descricao;
    }
}
