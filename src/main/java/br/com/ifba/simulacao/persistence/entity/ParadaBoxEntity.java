package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.sessao.estado.FlagStatus;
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

/** Parada nos boxes executada por um piloto em uma corrida simulada. */
@NoArgsConstructor
@Entity
@Table(name = "paradas_box")
public class ParadaBoxEntity extends PersistenceEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "corrida_id", nullable = false)
    @Getter
    @Setter
    private CorridaSimuladaEntity corrida;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "piloto_id", nullable = false)
    @Getter
    @Setter
    private PilotoEntity piloto;

    @Column(name = "volta", nullable = false)
    @Getter
    @Setter
    private Integer volta;

    @Enumerated(EnumType.STRING)
    @Column(name = "composto_anterior", nullable = false, length = 16)
    @Getter
    @Setter
    private TireCompound compostoAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "composto_novo", nullable = false, length = 16)
    @Getter
    @Setter
    private TireCompound compostoNovo;

    @Enumerated(EnumType.STRING)
    @Column(name = "bandeira_parada", nullable = false, length = 20)
    @Getter
    @Setter
    private FlagStatus bandeiraParada;

    @Column(name = "perda_pit_ms", nullable = false)
    @Getter
    @Setter
    private Long perdaPitMs;

    @Column(name = "posicao_antes", nullable = false)
    @Getter
    @Setter
    private Integer posicaoAntes;

    @Column(name = "posicao_depois", nullable = false)
    @Getter
    @Setter
    private Integer posicaoDepois;
}
