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
// Modified for IED: standalone winding excitation and aggregation functions.
package io.github.jvfl2006.industrialelectrodynamics.solverlab;

public final class GeneratorExcitation {
    private GeneratorExcitation() {}
    public static double field(double current) {
        if (!Double.isFinite(current)) return 0;
        return 5.0 * (2.0 * Math.tanh(1.5 * current / 2.0) + 0.05 * current) + 0.001;
    }
    public static double rotorField(boolean large, double... adjacentFields) {
        int slots = large ? 12 : 4;
        if (adjacentFields.length != slots) throw new IllegalArgumentException("Expected " + slots + " field slots");
        double sum = 0;
        for (double f : adjacentFields) {
            if (!Double.isFinite(f)) throw new IllegalArgumentException("Non-finite field");
            sum += f;
        }
        return sum / slots * (large ? 4 : 1);
    }
    public static double windingInductance(double resistance) {
        if (!Double.isFinite(resistance) || resistance <= 0) throw new IllegalArgumentException("Invalid winding resistance");
        return resistance * .01;
    }
}
