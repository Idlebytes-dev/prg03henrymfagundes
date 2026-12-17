package br.com.ifba.simulacao.pneu;

/**
 * Compostos secos (slick) utilizados na simulação de corrida seca da Fórmula 1.
 */
public enum TireCompound {
    SOFT("Macio", "S", "#EF4444"),
    MEDIUM("Médio", "M", "#EAB308"),
    HARD("Duro", "H", "#E2E8F0");

    private final String nomePtBr;
    private final String codigoCurto;
    private final String corHex;

    TireCompound(String nomePtBr, String codigoCurto, String corHex) {
        this.nomePtBr = nomePtBr;
        this.codigoCurto = codigoCurto;
        this.corHex = corHex;
    }

    public String getNomePtBr() {
        return nomePtBr;
    }

    public String getCodigoCurto() {
        return codigoCurto;
    }

    public String getCorHex() {
        return corHex;
    }

    @Override
    public String toString() {
        return nomePtBr + " (" + codigoCurto + ")";
    }
}
