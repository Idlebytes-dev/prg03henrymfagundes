package br.com.ifba.simulacao.persistence.dto;

import br.com.ifba.sessao.estado.FlagStatus;
import java.time.Instant;

/** Resumo projetado de uma corrida simulada salva no PostgreSQL para listagem na UI. */
public record ResumoCorridaSalva(
        Long id,
        String cenarioNome,
        String circuitoNome,
        String pilotoAlvo,
        String pilotoRival,
        String usuarioLogin,
        int voltasConcluidas,
        int totalVoltas,
        FlagStatus bandeiraFinal,
        String chamadaPrincipal,
        long ganhoEsperadoMs,
        int totalParadas,
        Instant criadoEm
) {
}
