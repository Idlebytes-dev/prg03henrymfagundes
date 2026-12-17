package br.com.ifba.simulacao.pneu;

/** Estratégia de degradação do composto Duro (Hard): mais resistente, offset +0,350 s/volta, cliff em 42 voltas. */
public final class HardCompoundStrategy extends AbstractTireDegradationStrategy {

    @Override
    public TireCompound getCompound() {
        return TireCompound.HARD;
    }

    @Override
    public double getBasePaceOffsetSeconds() {
        return 0.350;
    }

    @Override
    public double getLinearAlpha() {
        return 0.018;
    }

    @Override
    public double getQuadraticBeta() {
        return 0.0008;
    }

    @Override
    public int getCliffLap() {
        return 42;
    }

    @Override
    public double getCliffGamma() {
        return 0.25;
    }

    @Override
    public double getCliffKappa() {
        return 0.25;
    }
}
