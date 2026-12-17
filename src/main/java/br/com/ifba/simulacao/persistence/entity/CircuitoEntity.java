package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Entidade JPA de circuito calibrado por temporada com relação 1:1 com calibração de pit lane. */
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "circuitos")
public class CircuitoEntity extends PersistenceEntity {

    @Column(name = "codigo", nullable = false, unique = true, length = 60)
    @Getter
    @Setter
    @ToString.Include
    private String codigo;

    @Column(name = "nome", nullable = false, length = 80)
    @Getter
    @Setter
    @ToString.Include
    private String nome;

    @Column(name = "nome_oficial", nullable = false, length = 120)
    @Getter
    @Setter
    private String nomeOficial;

    @Column(name = "pais", nullable = false, length = 60)
    @Getter
    @Setter
    private String pais;

    @Column(name = "temporada", nullable = false)
    @Getter
    @Setter
    private Integer temporada;

    @Column(name = "total_voltas", nullable = false)
    @Getter
    @Setter
    private Integer totalVoltas;

    @Column(name = "extensao_metros", nullable = false)
    @Getter
    @Setter
    private Integer extensaoMeters;

    @Column(name = "tempo_volta_base_ms", nullable = false)
    @Getter
    @Setter
    private Long tempoVoltaBaseMs;

    @Column(name = "fator_abrasividade", nullable = false)
    @Getter
    @Setter
    private Double fatorAbrasividade;

    @Column(name = "temperatura_pista_c", nullable = false)
    @Getter
    @Setter
    private Double temperaturaPistaC;

    @Column(name = "consumo_base_kg", nullable = false)
    @Getter
    @Setter
    private Double consumoBaseKg;

    @OneToOne(mappedBy = "circuito", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Getter
    private CalibracaoPitEntity calibracaoPit;

    @OneToMany(mappedBy = "circuito", fetch = FetchType.LAZY)
    @Getter
    private List<CorridaSimuladaEntity> corridas = new ArrayList<>();

    public void definirCalibracaoPit(CalibracaoPitEntity calibracao) {
        this.calibracaoPit = calibracao;
        if (calibracao != null) {
            calibracao.setCircuito(this);
        }
    }
}
