package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.CallType;
import br.com.ifba.simulacao.modelo.StrategyRecommendation.RiskLevel;
import br.com.ifba.simulacao.pneu.TireCompound;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Recomendação tática registrada durante uma corrida simulada. */
@NoArgsConstructor
@Entity
@Table(name = "recomendacoes_estrategia")
public class RecomendacaoEstrategiaEntity extends PersistenceEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "corrida_id", nullable = false)
    @Getter
    @Setter
    private CorridaSimuladaEntity corrida;

    @Column(name = "volta_avaliacao", nullable = false)
    @Getter
    @Setter
    private Integer voltaAvaliacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_chamada", nullable = false, length = 32)
    @Getter
    @Setter
    private CallType tipoChamada;

    @Column(name = "titulo", nullable = false, length = 160)
    @Getter
    @Setter
    private String titulo;

    @Enumerated(EnumType.STRING)
    @Column(name = "composto_recomendado", length = 16)
    @Getter
    @Setter
    private TireCompound compostoRecomendado;

    @Column(name = "volta_pit_recomendada", nullable = false)
    @Getter
    @Setter
    private Integer voltaPitRecomendada;

    @Column(name = "ganho_esperado_ms", nullable = false)
    @Getter
    @Setter
    private Long ganhoEsperadoMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_risco", nullable = false, length = 20)
    @Getter
    @Setter
    private RiskLevel nivelRisco;

    @Column(name = "explicacao", nullable = false, length = 500)
    @Getter
    @Setter
    private String explicacao;
}
