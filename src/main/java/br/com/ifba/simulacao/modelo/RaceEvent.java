package br.com.ifba.simulacao.modelo;

import java.util.Objects;

/**
 * Evento discreto exibido no feed cronológico de telemetria e estratégia do pit-wall.
 */
public record RaceEvent(
        int lap,
        Category category,
        Severity severity,
        String title,
        String detail
) {
    public enum Category {
        FLAG("BANDEIRA"),
        PIT("BOX"),
        STRATEGY("ESTRATÉGIA"),
        TIRE("PNEU"),
        FUEL("COMBUSTÍVEL"),
        OVERTAKE("PISTA"),
        FINISH("CHEGADA");

        private final String rotuloPtBr;

        Category(String rotuloPtBr) {
            this.rotuloPtBr = rotuloPtBr;
        }

        public String getRotuloPtBr() {
            return rotuloPtBr;
        }
    }

    public enum Severity {
        INFO,
        POSITIVE,
        WARNING,
        CRITICAL
    }

    public RaceEvent {
        Objects.requireNonNull(category, "categoria é obrigatória");
        Objects.requireNonNull(severity, "severidade é obrigatória");
        Objects.requireNonNull(title, "título é obrigatório");
        Objects.requireNonNull(detail, "detalhe é obrigatório");
    }
}
