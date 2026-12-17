package br.com.ifba.sessao.estado;

/**
 * Condições globais de bandeira suportadas pela sessão de corrida.
 */
public enum FlagStatus {
    GREEN("Bandeira Verde", "VERDE"),
    VSC("Virtual Safety Car", "VSC"),
    SC("Safety Car", "SC"),
    RED("Bandeira Vermelha", "VERMELHA");

    private final String nomePtBr;
    private final String siglaPtBr;

    FlagStatus(String nomePtBr, String siglaPtBr) {
        this.nomePtBr = nomePtBr;
        this.siglaPtBr = siglaPtBr;
    }

    public String getNomePtBr() {
        return nomePtBr;
    }

    public String getSiglaPtBr() {
        return siglaPtBr;
    }
}
