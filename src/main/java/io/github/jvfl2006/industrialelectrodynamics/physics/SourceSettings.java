package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Nominal Thevenin source. Limit is a peak-current trip threshold, not a current regulator. */
public record SourceSettings(boolean enabled, double dc, double rms, double hz, double phaseDegrees,
                             double resistance, double tripAmps) {
    public static final double LAB_VOLTAGE_LIMIT = 100_000_000;
    public static final SourceSettings DEFAULT = new SourceSettings(false, 24, 0, 0, 0, 0.01, 100);
    public SourceSettings {
        if(!Double.isFinite(dc)||Math.abs(dc)>LAB_VOLTAGE_LIMIT)throw new IllegalArgumentException("DC voltage must be -100 to 100 MV");
        if(!Double.isFinite(rms)||rms<0||rms>LAB_VOLTAGE_LIMIT)throw new IllegalArgumentException("AC voltage must be 0-100 MV RMS");
        if(!Double.isFinite(hz)||hz<0||hz>120||(rms>0&&hz<=0))throw new IllegalArgumentException("AC frequency must be >0 and <=120 Hz");
        if(!Double.isFinite(phaseDegrees)||Math.abs(phaseDegrees)>180)throw new IllegalArgumentException("Phase must be -180 to 180 degrees");
        if(!Double.isFinite(resistance)||resistance<.001||resistance>1000)throw new IllegalArgumentException("Series resistance must be 0.001-1000 ohm");
        if(!Double.isFinite(tripAmps)||tripAmps<.01||tripAmps>10000)throw new IllegalArgumentException("Peak trip current must be 0.01-10000 A");
    }
    public SourceSettings withEnabled(boolean on) { return new SourceSettings(on, dc, rms, hz, phaseDegrees, resistance, tripAmps); }
    public boolean adequateStep(double dt) { return Double.isFinite(dt) && dt > 0 && (rms == 0 || hz * dt <= 0.050000001); }
    public double emf(double electricalAngle) { return rms==0?dc:dc + Math.sqrt(2) * rms * Math.sin(electricalAngle); }
}
