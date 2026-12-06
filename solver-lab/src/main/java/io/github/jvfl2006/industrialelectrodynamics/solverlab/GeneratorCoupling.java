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
// Modified for IED: package relocation and field-supplier boundary.
package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;
import static io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork.G_MIN;

public class GeneratorCoupling extends VoltageSourceCoupling implements IOuterHook {
    private final IRotor rotor;
    private float field;
    private float baseResistance;
    private double backEmf;
    private double emfValue;

    private Supplier<Float> fieldStrength = () -> 0.0f;

    public GeneratorCoupling(IElectricNode positive, @Nullable IElectricNode negative, Number resistance, IRotor rotor) {
        super(positive, negative, resistance);
        this.rotor = rotor;
        baseResistance = resistance.floatValue();
        if(baseResistance <= 0)
            baseResistance = (float) (1 / G_MIN);
    }

    public void setField(float field) {
        this.field = field;
        double dt = network == null ? 0.05 : network.getDeltaTime();
        if(rotor.getInertia() != 0) {
            backEmf = field * field * dt / rotor.getInertia();
        } else {
            backEmf = 0;
        }
        super.setResistance((float) (baseResistance + backEmf));
    }

    public void setEmfValue(double value) {
        this.emfValue = value;
    }

    public double getEmfValue() {
        return emfValue;
    }

    @Override
    public void addStaticResidual(IResidualAdder residual) {
        super.addStaticResidual(residual);
        if(isConverged())
            emfValue = -backEmf * getCurrent();
        // Only apply if it will raise the output voltage,
        // this should result in an inductor like behaviour,
        // which will negate the backEmf resistance.
        if(Math.signum(emfValue) == Math.signum(getVoltage()))
            residual.add(index, emfValue);
    }

    @Override
    public void setResistance(float resistance) {
        baseResistance = resistance;
        if(baseResistance <= 0)
            baseResistance = (float) (1 / G_MIN);
        super.setResistance((float) (resistance + backEmf));
    }

    public void setFieldStrengthProvider(Supplier<Float> fieldStrength) {
        this.fieldStrength = fieldStrength;
    }

    @Override
    public void preSolve() {
        setField(fieldStrength.get());
        setVoltage(field * rotor.getAngularVelocityRadians());
    }

    @Override
    public void postUpperSolve() {
        if(isConverged()) {
            rotor.applyTickForce((float) (field * getCurrent() / network.getMultiTick()));
        }
    }
}
