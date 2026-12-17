package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Entidade JPA representando uma escuderia/equipe do grid de Fórmula 1. */
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "equipes")
public class EquipeEntity extends PersistenceEntity {

    @Column(name = "nome", nullable = false, unique = true, length = 80)
    @Getter
    @Setter
    @ToString.Include
    private String nome;

    @Column(name = "cor_hex", nullable = false, length = 16)
    @Getter
    @Setter
    private String corHex;

    @OneToMany(mappedBy = "equipe", fetch = FetchType.LAZY)
    @Getter
    private List<PilotoEntity> pilotos = new ArrayList<>();

    public EquipeEntity(String nome, String corHex) {
        this.nome = nome;
        this.corHex = corHex;
    }

    public void adicionarPiloto(PilotoEntity piloto) {
        if (piloto != null && !pilotos.contains(piloto)) {
            pilotos.add(piloto);
            piloto.setEquipe(this);
        }
    }
}
