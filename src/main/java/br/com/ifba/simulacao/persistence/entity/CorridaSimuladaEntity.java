package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.usuario.entity.Usuario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** Registro persistido de uma corrida simulada, conectando usuário, circuito, pilotos, paradas e recomendações. */
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "corridas_simuladas")
public class CorridaSimuladaEntity extends PersistenceEntity {

    @Column(name = "cenario_id", nullable = false, length = 80)
    @Getter
    @Setter
    @ToString.Include
    private String cenarioId;

    @Column(name = "cenario_nome", nullable = false, length = 140)
    @Getter
    @Setter
    @ToString.Include
    private String cenarioNome;

    @Column(name = "voltas_concluidas", nullable = false)
    @Getter
    @Setter
    private Integer voltasConcluidas;

    @Column(name = "total_voltas", nullable = false)
    @Getter
    @Setter
    private Integer totalVoltas;

    @Enumerated(EnumType.STRING)
    @Column(name = "bandeira_final", nullable = false, length = 20)
    @Getter
    @Setter
    private FlagStatus bandeiraFinal;

    @Column(name = "finalizada", nullable = false)
    @Getter
    @Setter
    private Boolean finalizada;

    @Column(name = "criado_em", nullable = false, updatable = false)
    @Getter
    private Instant criadoEm = Instant.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    @Getter
    @Setter
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "circuito_id", nullable = false)
    @Getter
    @Setter
    private CircuitoEntity circuito;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "piloto_alvo_id", nullable = false)
    @Getter
    @Setter
    private PilotoEntity pilotoAlvo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "piloto_rival_id", nullable = false)
    @Getter
    @Setter
    private PilotoEntity pilotoRival;

    @OneToMany(mappedBy = "corrida", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Getter
    private List<ParadaBoxEntity> paradas = new ArrayList<>();

    @OneToMany(mappedBy = "corrida", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Getter
    private List<RecomendacaoEstrategiaEntity> recomendacoes = new ArrayList<>();

    public void adicionarParada(ParadaBoxEntity parada) {
        if (parada != null) {
            parada.setCorrida(this);
            paradas.add(parada);
        }
    }

    public void adicionarRecomendacao(RecomendacaoEstrategiaEntity recomendacao) {
        if (recomendacao != null) {
            recomendacao.setCorrida(this);
            recomendacoes.add(recomendacao);
        }
    }
}
