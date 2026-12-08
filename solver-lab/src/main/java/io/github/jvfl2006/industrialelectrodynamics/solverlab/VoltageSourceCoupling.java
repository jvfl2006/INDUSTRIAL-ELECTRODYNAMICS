/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Modified for IED: package relocation only.
package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

public class VoltageSourceCoupling extends CouplingNode implements IStaticResidual {
    protected final IElectricNode positive;
    @Nullable
    protected final IElectricNode negative;
    private double voltage;
    private double resistance;

    public VoltageSourceCoupling(IElectricNode positive, @Nullable IElectricNode negative, float resistance) {
        this.positive = positive;
        this.negative = negative;
        this.resistance = resistance;
    }

    public VoltageSourceCoupling(IElectricNode positive, @Nullable IElectricNode negative, Number resistance) {
        this.positive = positive;
        this.negative = negative;
        this.resistance = resistance.doubleValue();
    }

    public VoltageSourceCoupling(IElectricNode positive, @Nullable IElectricNode negative, float resistance, float voltage) {
        this(positive, negative, resistance);
        setVoltage(voltage);
    }

    @Override
    public boolean isSource() {
        return true;
    }

    public void setVoltage(double voltage) {
        this.voltage = voltage;
    }

    /** Historical float entry point, retained for the rotor adapter. */
    public void setResistance(float resistance) {
        setResistance((double)resistance);
    }

    public void setResistance(double resistance) {
        if(network != null)
            network.alterConductanceMatrix(this.index, this.index, -(resistance - this.resistance));
        this.resistance = resistance;
    }

    @Override
    public void couple(IAdmittanceAdder admittance) {
        admittance.add(this.index, positive.getIndex(),  1);
        admittance.add(positive.getIndex(), this.index,  1);
        admittance.add(this.index, this.index, -resistance);
        if(negative != null) {
            admittance.add(this.index, negative.getIndex(), -1);
            admittance.add(negative.getIndex(), this.index, -1);
        }
    }

    @Override
    public Collection<IElectricNode> coupledNodes() {
        if(negative == null)
            return List.of(positive);
        return List.of(positive, negative);
    }

    public double getCurrent() {
        return getStateValue();
    }

    public double getVoltage() {
        return voltage;
    }

    /** Legacy float view; native models must use the precise value. */
    public float getResistance() {
        return (float)resistance;
    }

    public double getPreciseResistance(){return resistance;}

    public IElectricNode getPositive() {
        return positive;
    }

    @Nullable
    public IElectricNode getNegative() {
        return negative;
    }

    @Override
    public void addStaticResidual(IResidualAdder residual) {
        residual.add(index, voltage);
    }

    @Override
    public List<INode> affectedNodes() {
        if(negative != null)
            return List.of(positive, negative);
        return List.of(positive);
    }

    @Override
    public String toString() {
        if(negative != null)
            return String.format("VoltageSource(%s %s V=%g)", positive, negative, voltage);
        return String.format("VoltageSource(%s V=%g)", positive, voltage);
    }
}
