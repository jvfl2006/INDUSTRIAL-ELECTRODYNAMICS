package io.github.jvfl2006.industrialelectrodynamics.physics;

/**
 * Ideal reference waveform. This class does not drive a Power Grid network yet.
 * AC amplitude is specified in RMS volts; phase is in radians, time in seconds.
 */
public record VoltageWaveform(double dcVolts, double acRmsVolts,
                              double frequencyHz, double phaseRadians) {
    public VoltageWaveform {
        if (!Double.isFinite(dcVolts) || !Double.isFinite(acRmsVolts)
                || !Double.isFinite(frequencyHz) || !Double.isFinite(phaseRadians)
                || acRmsVolts < 0 || frequencyHz < 0
                || (acRmsVolts > 0 && frequencyHz == 0)) {
            throw new IllegalArgumentException("Invalid waveform parameters");
        }
    }
    public static VoltageWaveform dc(double volts) {
        return new VoltageWaveform(volts, 0, 0, 0);
    }
    public static VoltageWaveform ac(double rmsVolts, double frequencyHz, double phaseRadians) {
        if (frequencyHz <= 0) throw new IllegalArgumentException("AC frequency must be positive");
        return new VoltageWaveform(0, rmsVolts, frequencyHz, phaseRadians);
    }
    public double voltageAt(double seconds) {
        if (!Double.isFinite(seconds)) throw new IllegalArgumentException("Invalid time");
        if (acRmsVolts == 0) return dcVolts;
        return dcVolts + Math.sqrt(2) * acRmsVolts
                * Math.sin(2 * Math.PI * frequencyHz * seconds + phaseRadians);
    }
    /** True RMS over an integer number of steady-state cycles. */
    public double steadyStateRms() { return Math.hypot(dcVolts, acRmsVolts); }
}
