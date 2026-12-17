package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Entidade JPA representando um piloto/carro vinculado a uma equipe. */
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "pilotos")
public class PilotoEntity extends PersistenceEntity {

    @Column(name = "numero_carro", nullable = false, unique = true)
    @Getter
    @Setter
    @ToString.Include
    private Integer numeroCarro;

    @Column(name = "codigo", nullable = false, length = 8)
    @Getter
    @Setter
    @ToString.Include
    private String codigo;

    @Column(name = "nome_completo", nullable = false, length = 120)
    @Getter
    @Setter
    private String nomeCompleto;

    @Column(name = "offset_ritmo_ms", nullable = false)
    @Getter
    @Setter
    private Long offsetRitmoMs;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipe_id", nullable = false)
    @Getter
    @Setter
    private EquipeEntity equipe;

    public PilotoEntity(Integer numeroCarro, String codigo, String nomeCompleto,
                        Long offsetRitmoMs, EquipeEntity equipe) {
        this.numeroCarro = numeroCarro;
        this.codigo = codigo;
        this.nomeCompleto = nomeCompleto;
        this.offsetRitmoMs = offsetRitmoMs;
        this.equipe = equipe;
    }
}
