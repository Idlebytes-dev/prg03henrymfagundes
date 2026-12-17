package br.com.ifba.simulacao.persistence.entity;

import br.com.ifba.infrastructure.entity.PersistenceEntity;
import br.com.ifba.simulacao.circuito.ValueProvenance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Calibração de perdas de pit lane e proveniência associada 1:1 a um circuito. */
@NoArgsConstructor
@Entity
@Table(name = "calibracoes_pit")
public class CalibracaoPitEntity extends PersistenceEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "circuito_id", nullable = false, unique = true)
    @Getter
    @Setter
    private CircuitoEntity circuito;

    @Column(name = "perda_verde_ms", nullable = false)
    @Getter
    @Setter
    private Long perdaVerdeMs;

    @Column(name = "perda_vsc_ms", nullable = false)
    @Getter
    @Setter
    private Long perdaVscMs;

    @Column(name = "perda_sc_ms", nullable = false)
    @Getter
    @Setter
    private Long perdaScMs;

    @Column(name = "servico_baseline_ms", nullable = false)
    @Getter
    @Setter
    private Long servicoBaselineMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "proveniencia_verde", nullable = false, length = 40)
    @Getter
    @Setter
    private ValueProvenance provenienciaVerde;

    @Enumerated(EnumType.STRING)
    @Column(name = "proveniencia_vsc", nullable = false, length = 40)
    @Getter
    @Setter
    private ValueProvenance provenienciaVsc;

    @Enumerated(EnumType.STRING)
    @Column(name = "proveniencia_sc", nullable = false, length = 40)
    @Getter
    @Setter
    private ValueProvenance provenienciaSc;

    @Column(name = "nota_fonte_verde", nullable = false, length = 255)
    @Getter
    @Setter
    private String notaFonteVerde;

    @Column(name = "nota_fonte_neutralizada", nullable = false, length = 255)
    @Getter
    @Setter
    private String notaFonteNeutralizada;
}
