/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package br.com.ifba.usuario.entity;

import br.com.ifba.usuario.interfaces.Autenticavel;
import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

/**
 *
 * @author henrymf
 */
//User class
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "usuarios")
public class Usuario extends PersistenceEntity implements Autenticavel {
    private static final String PREFIXO_HASH = "{pbkdf2}";
    private static final Pbkdf2PasswordEncoder SENHAS = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    @Column(name = "nome", nullable = false, length = 120)
    @Getter
    @Setter
    private String name;
    @Column(name = "cpf", nullable = false, length = 14)
    @Getter
    @Setter
    private String cpf;
    @Column(name = "genero", length = 30)
    @Getter
    @Setter
    private String gender;
    @Column(name = "data_nascimento", length = 10)
    @Getter
    @Setter
    private String birthDay;
    @Column(name = "telefone", length = 20)
    @Getter
    @Setter
    private String phoneNumber;
    @Column(name = "email", nullable = false, length = 160)
    @Getter
    @Setter
    private String email;
    @Column(name = "login", nullable = false, unique = true, length = 50)
    @Getter
    @Setter
    private String login;
    @Column(name = "senha", nullable = false, length = 255)
    private String password;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    @Getter
    @Setter
    @ToString.Include
    private Status status = Status.INATIVO;

    @Column(name = "criado_em", nullable = false, updatable = false)
    @Getter
    private Instant criadoEm = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "perfil_ativo_id")
    @Getter
    @Setter
    private Perfil perfilAtivo;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "usuario_perfis",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "perfil_id")
    )
    @Getter
    private List<Perfil> perfis = new ArrayList<>();

    public Usuario(String name, String cpf, String gender, String birthDay,
                   String phoneNumber, String email, String login, String password) {
        this.name = name;
        this.cpf = cpf;
        this.gender = gender;
        this.birthDay = birthDay;
        this.phoneNumber = phoneNumber;
        this.email = email;
        this.login = login;
        setPassword(password);
    }

    public void adicionarPerfil(Perfil perfil) {
        if (perfil != null) {
            this.perfis.add(perfil);
        }
    }

    // O login identifica o usuário porque é único no cadastro do sistema.
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Usuario outro)) {
            return false;
        }
        return login != null && login.equals(outro.login);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(login);
    }

    public void setPassword(String senha) {
        password = senha == null ? null : PREFIXO_HASH + SENHAS.encode(senha);
    }

    @Override
    public boolean autenticar(String login, String senha) {
        if (this.login == null || !this.login.equals(login) || password == null || senha == null) {
            return false;
        }
        if (password.startsWith(PREFIXO_HASH)) {
            return SENHAS.matches(senha, password.substring(PREFIXO_HASH.length()));
        }
        // Contas anteriores continuam acessíveis até substituírem a credencial armazenada.
        return password.equals(senha);
    }
}
