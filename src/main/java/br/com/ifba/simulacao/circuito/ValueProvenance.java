package br.com.ifba.simulacao.circuito;

/**
 * Origem e nível de confiança de um valor de calibração de circuito.
 */
public enum ValueProvenance {
    MEASURED_F1_BRIEFING("Briefing oficial F1"),
    ESTIMATED_POOLED_RATIO("Estimativa (razão agrupada OpenF1)"),
    DEBRIEF_OVERRIDE("Estimativa de debrief de equipe"),
    USER_CUSTOM("Ajuste manual do usuário");

    private final String rotuloPtBr;

    ValueProvenance(String rotuloPtBr) {
        this.rotuloPtBr = rotuloPtBr;
    }

    public String getRotuloPtBr() {
        return rotuloPtBr;
    }
}
