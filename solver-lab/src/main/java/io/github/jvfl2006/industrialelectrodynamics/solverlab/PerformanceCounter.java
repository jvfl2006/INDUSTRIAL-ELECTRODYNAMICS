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
// Modified for IED: package relocation and explicit solver host boundary.
package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.slf4j.LoggerFactory;

import java.text.DateFormat;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.Date;
import java.util.List;

public class PerformanceCounter {
    public static final DateFormat FORMAT = DateFormat.getDateTimeInstance();
    public static final List<PerformanceCounter> COUNTERS = new CopyOnWriteArrayList<>();

    private String name;

    private int measurementTime = 5000;
    private long microsTotal;
    private long minTime;
    private long maxTime;
    private long epochCount;

    private final ThreadLocal<long[]> starts=ThreadLocal.withInitial(()->new long[1]);

    private double prevAvg;

    private long stamp = System.currentTimeMillis();
    private long lastMeasurement;

    public PerformanceCounter(String name) {
        this.name = name;
        COUNTERS.add(this);
    }

    public synchronized void rename(String name) {
        this.name = name;
    }

    public synchronized void setMeasurementTime(int measurementTime) {
        this.measurementTime = measurementTime;
    }

    public void start() {
        starts.get()[0] = System.nanoTime();
    }

    public void end() {
        // Different networks can enter this static diagnostic concurrently.
        // Capture duration before lock acquisition, never mix worker start times.
        record(System.nanoTime()-starts.get()[0]);
    }
    private synchronized void record(long duration) {
        if(minTime == 0) {
            minTime = duration;
        } else if(minTime > duration) {
            minTime = duration;
        }
        if(maxTime < duration) {
            maxTime = duration;
        }
        ++epochCount;
        microsTotal += duration / 1000;

        long currentTime = System.currentTimeMillis();
        var stampDuration = currentTime - stamp;
        if(stampDuration >= measurementTime) {
            prevAvg = (double) microsTotal / epochCount;
            stamp = currentTime;
            reset();
        }
        lastMeasurement = currentTime;
    }

    public synchronized void reset() {
        microsTotal = 0;
        epochCount = 0;
        maxTime = 0;
        minTime = 0;
    }

    public synchronized void log() {
        LoggerFactory.getLogger(PerformanceCounter.class).info("Performance counter '{}':", name);
        LoggerFactory.getLogger(PerformanceCounter.class).info("  Min / Max / Avg");
        LoggerFactory.getLogger(PerformanceCounter.class).info("  {}µs / {}µs / {}µs", minTime / 1000f, maxTime / 1000f, (float) microsTotal / epochCount);
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized double getMin() {
        return minTime / 1000.0;
    }

    public synchronized double getMax() {
        return maxTime / 1000.0;
    }

    public synchronized double getAvg() {
        if(epochCount == 0)
            return prevAvg;
        var weight = epochCount / 1000.0;
        return prevAvg * 1 / (1 + weight) + ((double) microsTotal / epochCount) * weight / (1 + weight);
    }

    public synchronized String getTimestamp() {
        synchronized(FORMAT){return FORMAT.format(new Date(lastMeasurement));}
    }
}
