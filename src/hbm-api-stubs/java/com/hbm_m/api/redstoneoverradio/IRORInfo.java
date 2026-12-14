package com.hbm_m.api.redstoneoverradio;
/** Compile-time only declaration matching the official HBM beta.2 ROR ABI.
 * Never include in the released IED mod: at runtime HBM owns this interface. */
public interface IRORInfo {
    String[] getFunctionInfo();
}
