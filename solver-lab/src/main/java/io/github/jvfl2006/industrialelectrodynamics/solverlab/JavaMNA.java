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

import org.ejml.data.DMatrixRMaj;
import org.ejml.dense.row.CommonOps_DDRM;
import org.ejml.dense.row.MatrixFeatures_DDRM;

import java.util.ArrayList;
import java.util.List;


public class JavaMNA implements IMNA {
    private static final PerformanceCounter PERF = new PerformanceCounter("JavaMNA");
    private static final int MAX_SCALE_REUSE_COUNT = 50;
    private static final boolean SCALING = true;
    private static final boolean ROW_EXCHANGE = false;

    public final MnaHost network;

    private DynamicallyTypedMatrix Jacobian;
    private DynamicallyTypedMatrix A0;

    public DMatrixRMaj ResidualVector;
    private DMatrixRMaj RHSVector;

    private DynamicallyTypedMatrix ScaledJ;
    private DynamicallyTypedMatrix scaleScratch;
    private long refreshedJacobianVersion = -1, refreshedScaledVersion = -1;
    protected DMatrixRMaj StateVector;
    protected DMatrixRMaj ErrorVector;
    protected DMatrixRMaj StateDelta;

    private double[] columnScales;
    private double[] rowScales;
    private double[] residualMagnitude,residualCompensation,meritBudget;
    private DMatrixRMaj baseTrial, activeInitial;
    private long activeAttempts, activeSuccesses, activeFallbacks, residualEvaluations;
    private long retiredFactors,retiredSolves,retiredCacheHits,retiredRefinementAttempts,retiredRefinementAccepted;
    public record NonlinearWork(long attempts,long successes,long fallbacks,long residualEvaluations){}
    public NonlinearWork nonlinearWork(){return new NonlinearWork(activeAttempts,activeSuccesses,activeFallbacks,residualEvaluations);}
    // Exact stationary linear re-use. Physical pre/post hooks still execute in
    // ElectricalNetwork; only the unchanged algebraic residual is reused.
    // All buffers are owned by this MNA instance, never shared between islands.
    private double[] stationaryRhs, stationaryState, stationaryLimits;
    private long stationaryVersion=-1, stationaryReuses;
    private int stationaryAge;
    private double stationaryNorm;
    private static final int STATIONARY_RECHECK=256;
    public long stationaryReuses(){return stationaryReuses;}
    private void invalidateStationary(){stationaryVersion=-1;stationaryAge=0;}
    private boolean stationaryEligible(){
        return network.scaleAwareResiduals()&&!network.hasHooks()&&warmUpTicks==0;
    }
    private boolean reuseStationary(){
        if(!stationaryEligible()||!lastSolveValid||stationaryVersion!=Jacobian.numericVersion()
                ||stationaryAge>=STATIONARY_RECHECK||stationaryRhs==null)return false;
        for(int row=0;row<RHSVector.getNumRows();row++){
            if(RHSVector.data[row]!=stationaryRhs[row]||StateVector.data[row]!=stationaryState[row]
                    ||network.nativeAbsoluteResidualLimit(row)!=stationaryLimits[row])return false;
        }
        int limit=network.maxIterations(false);
        if(limit<=0)return false;
        stationaryAge++;
        stationaryReuses++;
        verifyConvergence(stationaryNorm,0,limit);
        return true;
    }
    private void rememberStationary(double norm){
        if(!stationaryEligible()||!lastSolveValid){invalidateStationary();return;}
        int n=RHSVector.getNumRows();
        if(stationaryRhs==null||stationaryRhs.length!=n){
            stationaryRhs=new double[n];stationaryState=new double[n];stationaryLimits=new double[n];
        }
        System.arraycopy(RHSVector.data,0,stationaryRhs,0,n);
        System.arraycopy(StateVector.data,0,stationaryState,0,n);
        for(int row=0;row<n;row++)stationaryLimits[row]=network.nativeAbsoluteResidualLimit(row);
        stationaryVersion=Jacobian.numericVersion();
        stationaryNorm=norm;
        stationaryAge=0;
    }
    // For unchanged linear A, x=A^-1 b is linear in the excitation b.
    // A two-vector response basis can represent single-phase and balanced or
    // unbalanced sinusoidal excitations with a common frequency. Every
    // reconstructed state is checked against the original unscaled KCL/KVL
    // residual; no waveform or slow physical state is fabricated or skipped.
    private long responseVersion=-1,responseReuses;
    private int responseRank,responsePivot0,responsePivot1,responseMisses;
    private double[] responseB0,responseX0,responseB1,responseX1;
    public long linearResponseReuses(){return responseReuses;}
    private void invalidateResponse(){responseVersion=-1;responseRank=0;responseMisses=0;}
    private boolean responseEligible(){
        return stationaryEligible()&&network.allowLinearResponseReuse()&&RHSVector.getNumRows()>=8;
    }
    private void rememberResponse(){
        if(!responseEligible()||!lastSolveValid||!(SCALING?ScaledJ:Jacobian).hasCurrentFactorization())return;
        int n=RHSVector.getNumRows();
        long version=Jacobian.numericVersion();
        if(responseVersion!=version){invalidateResponse();responseVersion=version;}
        if(responseRank==2)return;
        int pivot=0;double largest=0,scale=0;
        double c0=responseRank==0?0:RHSVector.data[responsePivot0];
        for(int row=0;row<n;row++){
            double value=RHSVector.data[row];
            scale=Math.max(scale,Math.abs(value));
            double remainder=responseRank==0?value:Math.fma(-c0,responseB0[row],value);
            if(Math.abs(remainder)>largest){largest=Math.abs(remainder);pivot=row;}
        }
        if(!Double.isFinite(largest)||largest==0||largest<1e-8*scale)return;
        if(responseB0==null||responseB0.length!=n){
            responseB0=new double[n];responseX0=new double[n];
            responseB1=new double[n];responseX1=new double[n];
        }
        double denominator=responseRank==0?RHSVector.data[pivot]:Math.fma(-c0,responseB0[pivot],RHSVector.data[pivot]);
        double[] b=responseRank==0?responseB0:responseB1,x=responseRank==0?responseX0:responseX1;
        for(int row=0;row<n;row++){
            b[row]=(responseRank==0?RHSVector.data[row]:Math.fma(-c0,responseB0[row],RHSVector.data[row]))/denominator;
            x[row]=(responseRank==0?StateVector.data[row]:Math.fma(-c0,responseX0[row],StateVector.data[row]))/denominator;
            if(!Double.isFinite(b[row])||!Double.isFinite(x[row])){invalidateResponse();return;}
        }
        if(responseRank==0)responsePivot0=pivot;else responsePivot1=pivot;
        responseRank++;responseMisses=0;
    }
    private boolean reuseLinearResponse(int maxIterations){
        if(!responseEligible()||!lastSolveValid||maxIterations<=0)return false;
        if(responseVersion!=Jacobian.numericVersion()){invalidateResponse();return false;}
        if(responseRank==0)return false;
        int n=RHSVector.getNumRows();
        double c0=RHSVector.data[responsePivot0];
        double c1=responseRank==2?Math.fma(-c0,responseB0[responsePivot1],RHSVector.data[responsePivot1]):0;
        if(!Double.isFinite(c0)||!Double.isFinite(c1))return false;
        // A cheap excitation-span test rejects unrelated control/load changes
        // before evaluating the original matrix.
        for(int row=0;row<n;row++){
            double predicted=c0*responseB0[row];
            if(responseRank==2)predicted=Math.fma(c1,responseB1[row],predicted);
            double actual=RHSVector.data[row];
            if(!Double.isFinite(predicted)||!Double.isFinite(actual)||Math.abs(predicted-actual)>1e-12+1e-9*Math.abs(actual)){
                if(responseRank==2&&++responseMisses>=4)invalidateResponse();
                return false;
            }
        }
        baseTrial.setTo(StateVector);
        for(int row=0;row<n;row++){
            double value=c0*responseX0[row];
            if(responseRank==2)value=Math.fma(c1,responseX1[row],value);
            StateVector.data[row]=value;
        }
        computeResidual();
        double norm=evaluateResidual();
        if(Double.isFinite(norm)&&norm<=1){
            responseReuses++;responseMisses=0;
            verifyConvergence(norm,0,maxIterations);
            return true;
        }
        StateVector.setTo(baseTrial);
        invalidateResponse();
        return false;
    }
    private double rawResidual=Double.NaN;
    private int worstResidualRow=-1;
    private double worstResidualBudget=Double.NaN;
    private static final double ROUND_OFF_ULPS=16;
    // Retain the established residual floor except for explicitly sensitive instrument rows.
    private double nativeResidualBudget(int row,double scale){
        return Math.min(minimumAllowedPrecision,network.nativeAbsoluteResidualLimit(row))+ROUND_OFF_ULPS*Math.ulp(scale);
    }

    private final StateAccess stateAccess = new StateAccess();
    private final ResidualAccess residualAccess = new ResidualAccess();

    private int scalesAge = 0;
    protected boolean converged;
    private boolean lastSolveValid;
    private int lastIterations=-1;
    private double lastResidual=Double.NaN;
    public boolean lastSolveValid(){return lastSolveValid;}
    public DynamicallyTypedMatrix.Work matrixWork() {
        var matrix = SCALING ? ScaledJ : Jacobian;
        if(matrix==null)return null;
        var work=matrix.work();
        return new DynamicallyTypedMatrix.Work(work.numericVersion(),work.factorVersion(),
                retiredFactors+work.factorizations(),retiredSolves+work.solves(),retiredCacheHits+work.cacheHits());
    }
    public DynamicallyTypedMatrix.RefinementWork refinementWork(){
        var matrix=SCALING?ScaledJ:Jacobian;
        if(matrix==null)return null;
        var work=matrix.refinementWork();
        return new DynamicallyTypedMatrix.RefinementWork(retiredRefinementAttempts+work.attempts(),retiredRefinementAccepted+work.accepted());
    }
    public int lastIterations(){return lastIterations;}
    public double lastResidual(){return lastResidual;}
    protected int warmUpTicks = 0;

    private boolean enableRowExchange = false;
    private boolean recalculateScales = false;

    private double minimumAllowedPrecision = 1e-6;
    private double absoluteStoppingCriterion = 1e-7;
    private double relativeStoppingCriterion = 1e-14;
    private double maxSearchAlpha = 0.99;

    private final List<ExchangeRow> changedRows = new ArrayList<>();

    public JavaMNA(MnaHost network) {
        this.network = network;
    }

    @Override
    public IMNA.Backend type() {
        return IMNA.Backend.JAVA;
    }

    @Override
    public void cleanup() {

    }

    @Override
    public void hooksChanged() {
        invalidateStationary();invalidateResponse();
    }

    @Override
    public void setPrecision(double absoluteCriterion, double relativeCriterion, double minimumPrecision, double searchAlpha) {
        invalidateStationary();invalidateResponse();
        this.absoluteStoppingCriterion = absoluteCriterion;
        this.relativeStoppingCriterion = relativeCriterion;
        this.minimumAllowedPrecision = minimumPrecision;
        this.maxSearchAlpha = searchAlpha;
    }

    @Override
    public void warmUp(int ticks) {
        invalidateStationary();invalidateResponse();
        if(ticks == -1 || warmUpTicks == -1) {
            warmUpTicks = -1;
            return;
        }
        converged = false;
        if(warmUpTicks < ticks)
            warmUpTicks = ticks;
    }

    private ExchangeRow getOrCreateRow(int row) {
        for(var rowObj : changedRows) {
            if(rowObj.index == row)
                return rowObj;
        }
        var rowObj = new ExchangeRow(row, SCALING ? ScaledJ : Jacobian);
        changedRows.add(rowObj);
        return rowObj;
    }

    @Override
    public void jacobianAdd(int row, int column, double value) {
        if(value == 0)
            return;
        int nodeCount = network.nodeCount();
        if(row >= nodeCount || column >= nodeCount)
            throw new IllegalArgumentException("Provided entry lays outside of the allocated matrices.");
        if(SCALING) {
            var scaledValue = value * columnScales[column] * rowScales[row];
            if(ROW_EXCHANGE) {
                if (enableRowExchange) {
                    var e = getOrCreateRow(row);
                    e.update(column, scaledValue);
                } else {
                    A0.add(row, column, scaledValue);
                    A0.markRefactorize();
                }
            }
            ScaledJ.add(row, column, scaledValue);
        } else {
            if(ROW_EXCHANGE) {
                if (enableRowExchange) {
                    var e = getOrCreateRow(row);
                    e.update(column, value);
                } else {
                    A0.add(row, column, value);
                    A0.markRefactorize();
                }
            }
        }
        Jacobian.add(row, column, value);
    }

    @Override
    public void rhsAdd(int row, double value) {
        if(value == 0)
            return;
        int nodeCount = network.nodeCount();
        if(row >= nodeCount)
            throw new IllegalArgumentException("Provided entry lays outside of the allocated matrices.");
        RHSVector.add(row, 0, value);
    }

    private void computeScales(DynamicallyTypedMatrix workMatrix) {
        // Reuse the row scale buffer; sparse cost is proportional to nonzeros.
        workMatrix.rowNorms(rowScales);
        for(int i=0;i<rowScales.length;i++){
            double norm=rowScales[i];
            if(network.isCouplingNode(i)||norm==0){
                columnScales[i]=rowScales[i]=1;
            } else {
                columnScales[i]=rowScales[i]=Math.sqrt(Math.min(1.0/norm,2000));
            }
        }
        scalesAge=0;
    }

    @Override
    public void allocate(int size) {
        invalidateStationary();invalidateResponse();
        var previousMatrix=SCALING?ScaledJ:Jacobian;
        if(previousMatrix!=null){
            var work=previousMatrix.work();var refinement=previousMatrix.refinementWork();
            retiredFactors+=work.factorizations();retiredSolves+=work.solves();retiredCacheHits+=work.cacheHits();
            retiredRefinementAttempts+=refinement.attempts();retiredRefinementAccepted+=refinement.accepted();
        }
        var NewState = new DMatrixRMaj(size, 1);
        // Use previous state matrix to accelerate warm up
        if(StateVector != null) {
            int nodeCount = network.nodeCount();
            for(int i = 0; i < size; ++i) {
                NewState.unsafe_set(i, 0, network.previousValue(i));
            }
        }

        Jacobian = new DynamicallyTypedMatrix(size, size, DynamicallyTypedMatrix.Solver.LU);
        if(ROW_EXCHANGE)
            A0 = new DynamicallyTypedMatrix(size, size, DynamicallyTypedMatrix.Solver.LU);
        RHSVector = new DMatrixRMaj(size, 1);

        if(SCALING) {
            ScaledJ = new DynamicallyTypedMatrix(size, size, DynamicallyTypedMatrix.Solver.LU);
            if(network.scaleAwareResiduals()&&!ROW_EXCHANGE)ScaledJ.enableStableOrdering();
            scaleScratch = new DynamicallyTypedMatrix(size, size, DynamicallyTypedMatrix.Solver.LU);
            refreshedJacobianVersion = refreshedScaledVersion = -1;
        }
        ResidualVector = new DMatrixRMaj(size, 1);
        ErrorVector = new DMatrixRMaj(size, 1);
        StateDelta = new DMatrixRMaj(size, 1);
        StateVector = NewState;
        residualMagnitude=new double[size];residualCompensation=new double[size];
        meritBudget=new double[size];baseTrial=new DMatrixRMaj(size,1);activeInitial=new DMatrixRMaj(size,1);

        if(SCALING) {
            columnScales = new double[size];
            rowScales = new double[size];
        }

        // Invalidate scales
        scalesAge = MAX_SCALE_REUSE_COUNT + 1;
    }

    private void iterHooks(int i, int max) {
        network.countUpdates(false);
        for(var hook : network.innerHooks()) {
            hook.startIteration(i);
        }
        network.countUpdates(true);
    }

    private void residualAdd(int row, double value) {
        if(row >= ResidualVector.getNumRows())
            return;
        ResidualVector.add(row, 0, value);
    }

    private final IResidualAdder residualAdder=this::residualAdd;

    private void computeResidual() {
        for(int row=0;row<ResidualVector.getNumRows();row++)ResidualVector.data[row]=-RHSVector.data[row];
        for(var hook : network.innerHooks()) {
            hook.addResidual(residualAdder);
        }
        CommonOps_DDRM.changeSign(ResidualVector);
    }

    /** Check all entries explicitly: a reduction can otherwise hide a NaN. */
    private double residualNorm() {
        if(MatrixFeatures_DDRM.hasUncountable(StateVector)) return Double.POSITIVE_INFINITY;
        if(!network.scaleAwareResiduals()){
            if(MatrixFeatures_DDRM.hasUncountable(ErrorVector))return Double.POSITIVE_INFINITY;
            rawResidual=CommonOps_DDRM.elementMaxAbs(ErrorVector);
            return rawResidual;
        }
        double worst=0;rawResidual=0;worstResidualRow=-1;worstResidualBudget=Double.NaN;
        for(int row=0;row<ErrorVector.getNumRows();row++){
            double scale=residualMagnitude[row],error=Math.abs(ErrorVector.data[row]);
            if(!Double.isFinite(scale)||!Double.isFinite(error))return Double.POSITIVE_INFINITY;
            rawResidual=Math.max(rawResidual,error);
            double budget=nativeResidualBudget(row,scale);
            double ratio=error/budget;
            if(!Double.isFinite(ratio))return Double.POSITIVE_INFINITY;
            if(ratio>worst){worst=ratio;worstResidualRow=row;worstResidualBudget=budget;}
        }
        return worst;
    }

    private double evaluateResidual(){
        ++residualEvaluations;
        if(network.scaleAwareResiduals())
            Jacobian.compensatedResidual(StateVector,ResidualVector,ErrorVector,residualMagnitude,residualCompensation);
        else{
            Jacobian.mult(StateVector,ErrorVector);
            CommonOps_DDRM.subtract(ErrorVector,ResidualVector,ErrorVector);
        }
        return residualNorm();
    }

    private void verifyConvergence(double norm, int i, int maxIterations) {
        lastIterations=i;lastResidual=network.scaleAwareResiduals()&&Double.isFinite(norm)?rawResidual:norm;
        lastSolveValid=Double.isFinite(norm)&&norm<=(network.scaleAwareResiduals()?1:minimumAllowedPrecision);
        if (!lastSolveValid) {
            if(converged)
                network.convergenceProblems(norm, residualAccess);
            converged = false;
            // Drop exchanged rows since they might reduce precision
            enableRowExchange = false;
            if (network.logger() != null) {
                if (network.logsEnabled()) {
                    network.logger().warn("Solution possibly not converged after {} Newton iterations, norm: {}, raw: {}, worst row: {}, row budget: {}", i, norm, lastResidual,worstResidualRow,worstResidualBudget);
                }
            } else if(network.logsEnabled()) {
                System.out.printf("Solution possibly not converged after %d Newton iterations, final norm: %g\n", i, norm);
            }
        } else {
            converged = true;
            if(network.logger() == null && network.logsEnabled()) {
                System.out.printf("Converged after %d iterations\n", i);
            }
            if(warmUpTicks > 0) {
                // This effectively freezes component states and allows the network
                // to settle completely after a structure change (or world load).
                --warmUpTicks;
                if(!network.scaleAwareResiduals())converged = false;
            }
        }
    }

    private void prepareScaled(DynamicallyTypedMatrix workMatrix) {
        if(scalesAge >= MAX_SCALE_REUSE_COUNT) {
            // Only skip the refresh if neither the original nor the scaled
            // matrix has changed since the last canonical scaling pass.
            if(!recalculateScales && refreshedJacobianVersion == workMatrix.numericVersion()
                    && refreshedScaledVersion == ScaledJ.numericVersion()) {
                scalesAge=0;
            } else {
                computeScales(workMatrix);
                recalculateScales = true;
            }
        }
        if(recalculateScales) {
            // A periodic refresh need not discard a numerically identical LU.
            // Work on a separate buffer so the current factor key is retained
            // until the complete scaled coefficient matrix can be compared.
            workMatrix.multColumns(columnScales, scaleScratch);
            scaleScratch.multRows(rowScales, null);
            ScaledJ.setTo(scaleScratch);
            refreshedJacobianVersion = workMatrix.numericVersion();
            refreshedScaledVersion = ScaledJ.numericVersion();
            // Make sure to drop all exchanged rows
            enableRowExchange = false;
            recalculateScales = false;
        }
        // Previously this counter was never advanced after allocation.
        ++scalesAge;
    }

    /** Fixed row weights for the entire backtracking search: changing a
     * port's derivative changes Ax and b individually, but not the physical
     * residual. Recomputing the normalization at every trial can reject a
     * physically improving candidate as it crosses a current-limit knee.
     */
    private double fixedMerit(){
        double merit=0;
        for(int row=0;row<ErrorVector.getNumRows();row++)
            merit=Math.hypot(merit,ErrorVector.data[row]/meritBudget[row]);
        return merit;
    }

    private boolean hasSafeguardedPort(){
        // Only use trial relinearization for hooks that explicitly guarantee
        // trial evaluation does not advance physical history.
        boolean any=false;
        for(var hook:network.innerHooks()){if(!hook.safeguardedNewton())return false;any=true;}
        return any;
    }

    private boolean reversibleTrials(){
        boolean any=false;
        for(var hook:network.innerHooks()){
            if(!hook.reversibleTrialStamps())return false;
            any=true;
        }
        return any;
    }

    private double trialResidual(int iteration,boolean tangent){
        network.countUpdates(false);
        try {
            for(var hook:network.innerHooks())hook.trialStamp(iteration,tangent);
        } finally {
            network.countUpdates(true);
        }
        computeResidual();
        return evaluateResidual();
    }

    private double fixedInfinityMerit(){
        double max=0;
        for(int row=0;row<ErrorVector.getNumRows();row++)
            max=Math.max(max,Math.abs(ErrorVector.data[row])/meritBudget[row]);
        return max;
    }

    /** Bounded active-set Newton on the same MNA equations. A tangent changes
     * A only when a piecewise-linear branch crosses a knee; chord is available
     * as an alternate direction. Never accept against a stale linearization.
     * A negative return restores the initial iterate for the existing solver. */
    private int activeSet(int maximum){
        activeAttempts++;
        activeInitial.setTo(StateVector);
        double norm=trialResidual(0,true);
        int limit=Math.min(maximum,12);
        for(int iteration=0;iteration<=limit;iteration++){
            if(Double.isFinite(norm)&&norm<=1){
                activeSuccesses++;
                verifyConvergence(norm,iteration,maximum);
                return iteration;
            }
            if(iteration==limit||!Double.isFinite(norm))break;
            baseTrial.setTo(StateVector);
            for(int row=0;row<ErrorVector.getNumRows();row++)
                meritBudget[row]=nativeResidualBudget(row,residualMagnitude[row]);
            double initialMerit=norm;
            boolean accepted=false;
            for(int method=0;method<2&&!accepted;method++){
                if(method!=0){
                    StateVector.setTo(baseTrial);
                    if(!Double.isFinite(trialResidual(iteration,false)))break;
                }
                for(int row=0;row<ResidualVector.getNumRows();row++)
                    ResidualVector.data[row]=-ErrorVector.data[row];
                var work=Jacobian;
                if(SCALING){
                    prepareScaled(work);
                    CommonOps_DDRM.multRows(rowScales,ResidualVector);
                    work=ScaledJ;
                }
                if(!work.trySolveDirection(ResidualVector,StateDelta))continue;
                if(SCALING)CommonOps_DDRM.multRows(columnScales,StateDelta);
                if(MatrixFeatures_DDRM.hasUncountable(StateDelta))continue;
                for(int backtrack=0;backtrack<=12;backtrack++){
                    StateVector.setTo(baseTrial);
                    CommonOps_DDRM.add(StateVector,Math.scalb(1.0,-backtrack),StateDelta,StateVector);
                    if(MatrixFeatures_DDRM.hasUncountable(StateVector))continue;
                    norm=trialResidual(iteration,method==0);
                    if(Double.isFinite(norm)&&(norm<=1||fixedInfinityMerit()<initialMerit)){
                        accepted=true;
                        break;
                    }
                }
            }
            if(!accepted)break;
        }
        activeFallbacks++;
        StateVector.setTo(activeInitial);
        // Re-establish every mutable trial coefficient before the old path.
        trialResidual(0,false);
        return -1;
    }

    @Override
    public void singleTick() {
        lastIterations=-1;lastResidual=Double.NaN;
        if(reuseStationary())return;
        invalidateStationary();
        PERF.start();
        int maxIterations = network.maxIterations(network.hasHooks());
        if(reuseLinearResponse(maxIterations)){PERF.end();return;}
        boolean safeguarded=network.scaleAwareResiduals()&&hasSafeguardedPort();
        int i;
        double norm = Double.POSITIVE_INFINITY;
        for (i = 0; i < maxIterations; ++i) {
            // Common chord steps are cheaper for well-behaved states. Only
            // invoke bounded active-set rescue when the fast path takes longer.
            if(i==3&&network.scaleAwareResiduals()&&reversibleTrials()){
                int used=activeSet(maxIterations-i);
                if(used>=0){lastIterations=i+used;PERF.end();return;}
                iterHooks(i,maxIterations);
            }
            boolean rescue=safeguarded&&i>=8;
            if(i == 0 || rescue)
                iterHooks(i, maxIterations);
            var workMatrix = Jacobian;
            computeResidual();

            var nextNorm = evaluateResidual();
            var dNorm = Math.abs(nextNorm - norm);
            norm = nextNorm;
            if (!Double.isFinite(norm)) break;
            boolean nativePrecision=network.scaleAwareResiduals();
            if(nativePrecision?norm<=1:(norm<absoluteStoppingCriterion||(i>0&&dNorm<relativeStoppingCriterion)))
                break;
            // A stagnant invalid native solution must not be declared finished.
            // After the initial solve, solve for the correction from the compensated residual.
            boolean correction=nativePrecision&&i>0;
            double initialMerit=0;
            if(rescue){
                baseTrial.setTo(StateVector);
                for(int row=0;row<ErrorVector.getNumRows();row++)
                    meritBudget[row]=nativeResidualBudget(row,residualMagnitude[row]);
                initialMerit=fixedMerit();
                scalesAge=MAX_SCALE_REUSE_COUNT;
            }
            if(correction){
                if(dNorm<relativeStoppingCriterion)scalesAge=MAX_SCALE_REUSE_COUNT;
                for(int row=0;row<ResidualVector.getNumRows();row++)ResidualVector.data[row]=-ErrorVector.data[row];
            }

            if(SCALING) {
                prepareScaled(workMatrix);
                CommonOps_DDRM.multRows(rowScales, ResidualVector);
                workMatrix = ScaledJ;
            }

            if(ROW_EXCHANGE) {
                if (enableRowExchange) {
                    var valid = true;
                    var rowRecalc = A0.isMarked();
                    for (var row : changedRows) {
                        var status = row.solveRow(A0, rowRecalc, changedRows);
                        if (status == 2) {
                            // Drop changed rows
                            valid = false;
                            break;
                        } else if (status == 1) {
                            rowRecalc = true;
                        }
                    }
                    if (valid) {
                        for (int j = changedRows.size() - 1; j >= 0; --j) {
                            changedRows.get(j).apply(ResidualVector);
                        }
                        workMatrix = A0;
                    } else {
                        changedRows.clear();
                        A0.setTo(workMatrix);
                        A0.markRefactorize();
                    }
                } else {
                    changedRows.clear();
                    A0.setTo(workMatrix);
                    A0.markRefactorize();
                    enableRowExchange = true;
                }
            }

            if(nativePrecision)baseTrial.setTo(StateVector);
            StateDelta.setTo(StateVector);
            boolean solved = nativePrecision&&!ROW_EXCHANGE?workMatrix.trySolveDirection(ResidualVector,StateVector):workMatrix.trySolve(ResidualVector, StateVector);
            if (SCALING && solved)
                CommonOps_DDRM.multRows(columnScales, StateVector);
            if(correction&&solved)CommonOps_DDRM.addEquals(StateVector,StateDelta);
            var valid = solved && !MatrixFeatures_DDRM.hasUncountable(StateVector);
            if (valid) {
                CommonOps_DDRM.subtract(StateVector, StateDelta, StateDelta);
                if(rescue){
                    // StateDelta is the Newton direction. Evaluate the full step
                    // and progressively smaller steps without changing history.
                    boolean accepted=false;
                    for(int k=0;k<=40;k++){
                        double factor=Math.scalb(1.0,-k);
                        StateVector.setTo(baseTrial);
                        CommonOps_DDRM.add(StateVector,factor,StateDelta,StateVector);
                        iterHooks(i,maxIterations);computeResidual();
                        double candidate=evaluateResidual();
                        if(Double.isFinite(candidate)&&(candidate<=1||fixedMerit()<initialMerit)){
                            accepted=true;break;
                        }
                    }
                    if(!accepted){
                        StateVector.setTo(baseTrial);
                        iterHooks(i,maxIterations);computeResidual();evaluateResidual();
                    }
                    continue;
                }
                // Perform solution fitting
                double alpha = 0;
                workMatrix = Jacobian;
                boolean accepted=false;
                while(alpha < maxSearchAlpha) {
                    iterHooks(i, maxIterations);
                    computeResidual();
                    double testNorm = evaluateResidual();
                    if(testNorm < norm || (nativePrecision&&testNorm<=1)){
                        accepted=true;
                        if(nativePrecision&&!network.hasHooks()&&testNorm<=1){
                            verifyConvergence(testNorm,i+1,maxIterations);
                            rememberResponse();
                            PERF.end();
                            return;
                        }
                        break;
                    }
                    double deltaAlpha = (1 - alpha) * 0.5;
                    alpha += deltaAlpha;
                    CommonOps_DDRM.add(StateVector, -deltaAlpha, StateDelta, StateVector);
                }
                // Legacy and non-opt-in hooks may require nonmonotone exploratory iterates.
                // They are never a committed substep: verifyConvergence still checks the full residual.
                if(nativePrecision&&safeguarded&&!accepted){
                    StateVector.setTo(baseTrial);
                    iterHooks(i,maxIterations);computeResidual();evaluateResidual();
                }
            } else {
                // Do not publish an invented zero solution after a failed factorization.
                StateVector.setTo(StateDelta);
                norm = Double.POSITIVE_INFINITY;
                break;
            }
        }
        // The final permitted iteration may have accepted a different state than
        // the last residual used by the loop. Check that state before committing.
        if (i == maxIterations && Double.isFinite(norm)) {
            iterHooks(i, maxIterations);
            computeResidual();
            norm = evaluateResidual();
        }
        verifyConvergence(norm, i, maxIterations);
        // A zero-iteration result means the previous physical state already
        // satisfies the newly assembled equations. Avoid copying vectors on
        // moving AC solutions or other changing linear histories.
        if(i==0)rememberStationary(norm);
        PERF.end();
    }

    @Override
    public void zeroRHS() {
        if(RHSVector != null)
            RHSVector.zero();
    }

    @Override
    public void zeroState() {
        invalidateStationary();invalidateResponse();
        converged = true;lastSolveValid=true;lastIterations=0;lastResidual=0;
        if(StateVector != null)
            StateVector.zero();
    }

    @Override
    public void jacobianPrepareForWrite() {
        invalidateStationary();invalidateResponse();
        enableRowExchange = false;
        Jacobian.denseZero();
    }

    @Override
    public void finishJacobianWrite() {
        scalesAge=MAX_SCALE_REUSE_COUNT;
        recalculateScales = true;
        Jacobian.optimize();

        changedRows.clear();
        enableRowExchange = true;
        if(ROW_EXCHANGE && !SCALING) {
            A0.setTo(Jacobian);
        }
    }

    @Override
    public void rowExchange(boolean state) {
        enableRowExchange = state;
    }

    @Override
    public boolean rowExchange() {
        return enableRowExchange;
    }

    @Override
    public IMatrixAccess stateVector() {
        return stateAccess;
    }

    @Override
    public boolean isConverged() {
        return converged;
    }

    private static class ExchangeRow {
        private final int index;
        private final DMatrixRMaj changedRow;
        private final DMatrixRMaj solvedCoefficients;
        private boolean recalculate;
        private int unmodifiedFor;

        public ExchangeRow(int index, DynamicallyTypedMatrix rowSource) {
            this.index = index;
            int size = rowSource.getNumRows();
            changedRow = new DMatrixRMaj(1, size);
            for(int i = 0; i < size; ++i) {
                changedRow.unsafe_set(0, i, rowSource.get(index, i));
            }
            solvedCoefficients = new DMatrixRMaj(1, size);
            recalculate = true;
        }

        public void update(int index, double change) {
            changedRow.add(0, index, change);
            recalculate = true;
            unmodifiedFor = 0;
        }

        public int solveRow(DynamicallyTypedMatrix A0, boolean force, List<ExchangeRow> allRows) {
            if(!recalculate && !force) {
                ++unmodifiedFor;
                return 0;
            }
            A0.solveRow(changedRow, solvedCoefficients);
            if(solvedCoefficients.unsafe_get(0, index) == 0)
                return 2;
            // Apply rows up to this row (assumes that the collection has fixed ordering)
            var vec = solvedCoefficients.getData();
            for(var row : allRows) {
                if(row == this)
                    break;
                var x = vec[row.index] / row.solvedCoefficients.unsafe_get(0, row.index);
                if(!Double.isFinite(x))
                    return 2;
                vec[row.index] = x;
                for(int i = 0; i < changedRow.getNumCols(); ++i) {
                    if(i == row.index)
                        continue;
                    vec[i] -= x * row.solvedCoefficients.unsafe_get(0, i);
                    if(Math.abs(vec[i]) > 1e+6 || !Double.isFinite(vec[i])) {
                        // The numerical errors might cause convergence issues
                        return 2;
                    }
                }
            }
            recalculate = false;
            return 1;
        }

        public void apply(DMatrixRMaj residuals) {
            double x = residuals.unsafe_get(index, 0);
            for(int i = 0; i < solvedCoefficients.getNumCols(); ++i) {
                if(i != index)
                    x -= residuals.unsafe_get(i, 0) * solvedCoefficients.unsafe_get(0, i);
            }
            residuals.unsafe_set(index, 0, x / solvedCoefficients.unsafe_get(0, index));
        }
    }

    private class StateAccess implements IMatrixAccess {
        @Override
        public void set(int row, int column, double value) {
            StateVector.data[row] = value;
        }

        @Override
        public double get(int row, int column) {
            return StateVector.data[row];
        }

        @Override
        public void add(int row, int column, double value) {
            StateVector.data[row] += value;
        }

        @Override
        public int numRows() {
            return StateVector.getNumRows();
        }

        @Override
        public int numCols() {
            return StateVector.getNumCols();
        }

        @Override
        public double safe_get(int row, int column) {
            if(StateVector == null)
                return 0;
            return IMatrixAccess.super.safe_get(row, column);
        }

        @Override
        public void safe_set(int row, int column, double value) {
            if(StateVector == null)
                return;
            IMatrixAccess.super.safe_set(row, column, value);
        }
    }

    private class ResidualAccess implements IMatrixAccess {
        @Override
        public void set(int row, int column, double value) {
            throw new IllegalCallerException("Cannot write to residual vector");
        }

        @Override
        public double get(int row, int column) {
            return ErrorVector.data[row];
        }

        @Override
        public int numRows() {
            return ErrorVector.getNumRows();
        }

        @Override
        public int numCols() {
            return ErrorVector.getNumCols();
        }
    }
}

