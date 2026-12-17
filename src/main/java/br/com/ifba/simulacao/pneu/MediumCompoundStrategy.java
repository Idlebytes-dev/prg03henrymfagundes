package br.com.ifba.simulacao.pneu;

/** Estratégia de degradação do composto Médio (Medium): ritmo de referência (0,000 s), cliff em 28 voltas. */
public final class MediumCompoundStrategy extends AbstractTireDegradationStrategy {

    @Override
    public TireCompound getCompound() {
        return TireCompound.MEDIUM;
    }

    @Override
    public double getBasePaceOffsetSeconds() {
        return 0.000;
    }

    @Override
    public double getLinearAlpha() {
        return 0.035;
    }

    @Override
    public double getQuadraticBeta() {
        return 0.0018;
    }

    @Override
    public int getCliffLap() {
        return 28;
    }

    @Override
    public double getCliffGamma() {
        return 0.35;
    }

    @Override
    public double getCliffKappa() {
        return 0.30;
    }
}
