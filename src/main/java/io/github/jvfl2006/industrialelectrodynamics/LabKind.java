package io.github.jvfl2006.industrialelectrodynamics;
public enum LabKind {
    CAPACITOR("industrial_capacitor", 0.0001, 0.05),
    REACTOR("industrial_reactor", 0.1, 0.05),
    MULTIMETER("multimeter", 0, 10_000_000),
    AMMETER("ammeter", 0, 0.001),
    OSCILLOSCOPE("oscilloscope", 0, 10_000_000);
    public final String id;
    public final double defaultValue, defaultResistance;
    LabKind(String id, double value, double resistance) {
        this.id=id; this.defaultValue=value; this.defaultResistance=resistance;
    }
    public boolean passive() { return this==CAPACITOR || this==REACTOR; }
}
