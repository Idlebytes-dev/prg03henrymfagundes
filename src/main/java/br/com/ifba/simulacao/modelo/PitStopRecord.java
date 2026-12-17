package br.com.ifba.simulacao.modelo;

import br.com.ifba.sessao.estado.FlagStatus;
import br.com.ifba.simulacao.pneu.TireCompound;
import java.util.Objects;

/**
 * Registro imutável de um pit stop concluído durante a corrida.
 */
public record PitStopRecord(
        int lap,
        TireCompound fromCompound,
        TireCompound toCompound,
        FlagStatus flagAtStop,
        long pitLossMillis,
        int positionBefore,
        int positionAfter
) {
    public PitStopRecord {
        Objects.requireNonNull(fromCompound, "composto anterior é obrigatório");
        Objects.requireNonNull(toCompound, "novo composto é obrigatório");
        Objects.requireNonNull(flagAtStop, "bandeira na parada é obrigatória");
    }
}
