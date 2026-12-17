package br.com.ifba.simulacao.pneu;

/** Estratégia de degradação do composto Macio (Soft): mais rápido no início, cliff em 18 voltas. */
public final class SoftCompoundStrategy extends AbstractTireDegradationStrategy {

    @Override
    public TireCompound getCompound() {
        return TireCompound.SOFT;
    }

    @Override
    public double getBasePaceOffsetSeconds() {
        return -0.400;
    }

    @Override
    public double getLinearAlpha() {
        return 0.060;
    }

    @Override
    public double getQuadraticBeta() {
        return 0.0040;
    }

    @Override
    public int getCliffLap() {
        return 18;
    }

    @Override
    public double getCliffGamma() {
        return 0.45;
    }

    @Override
    public double getCliffKappa() {
        return 0.35;
    }
}
