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

import org.ejml.UtilEjml;
import org.ejml.data.DGrowArray;
import org.ejml.data.DMatrix;
import org.ejml.data.DMatrixRMaj;
import org.ejml.data.DMatrixSparseCSC;
import org.ejml.dense.row.CommonOps_DDRM;
import org.ejml.dense.row.MatrixFeatures_DDRM;
import org.ejml.dense.row.decomposition.lu.LUDecompositionAlt_DDRM;
import org.ejml.dense.row.factory.LinearSolverFactory_DDRM;
import org.ejml.interfaces.linsol.LinearSolver;
import org.ejml.interfaces.linsol.LinearSolverDense;
import org.ejml.interfaces.linsol.LinearSolverSparse;
import org.ejml.ops.DConvertMatrixStruct;
import org.ejml.sparse.FillReducing;
import org.ejml.sparse.csc.CommonOps_DSCC;
import org.ejml.sparse.csc.decomposition.lu.LuUpLooking_DSCC;
import org.ejml.sparse.csc.factory.LinearSolverFactory_DSCC;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

import static io.github.jvfl2006.industrialelectrodynamics.solverlab.MnaHost.G_MIN;

public class DynamicallyTypedMatrix {
    // This will need to be tuned, probably.
    private static final int SPARSE_THRESHOLD = 6;
    private static final double G_THRESHOLD = 0; // Preserve nonzero coefficients across sparse conversion.

    private LinearSolver<? extends DMatrix, DMatrixRMaj> solver;
    private DMatrix matrix;
    private DMatrix resultMatrix;
    private boolean sparse;
    private boolean solverValid;
    private Solver solverType;
    private boolean refactorize;
    private long numericVersion, factorVersion = -1;
    private long factorizationAttempts, solveAttempts, cacheHits;
    private long preconditionedAttempts, preconditionedAccepted;
    private double relativeCoefficientDrift=Double.POSITIVE_INFINITY;
    private DMatrixRMaj correctionResidual, correctionDelta;
    private boolean stableOrdering, orderingConsidered;
    private int[] order, inverseOrder;
    private DMatrixSparseCSC orderedMatrix;
    private DMatrixRMaj orderedRhs, orderedSolution;
    /** Only enabled on the native MNA vector-solve matrix. */
    void enableStableOrdering(){stableOrdering=true;}
    boolean hasStableOrdering(){return order!=null;}
    private void resetOrdering(){
        orderingConsidered=false;order=inverseOrder=null;orderedMatrix=null;
    }
    private void considerOrdering(DMatrixSparseCSC a){
        if(orderingConsidered)return;
        orderingConsidered=true;
        if(!stableOrdering||solverType!=Solver.LU||a.numRows!=a.numCols||a.numRows<32)return;
        int n=a.numRows;
        int[] degree=new int[n];
        for(int col=0;col<n;col++)for(int k=a.col_idx[col];k<a.col_idx[col+1];k++){
            int row=a.nz_rows[k];if(row!=col&&a.nz_values[k]!=0){degree[col]++;degree[row]++;}
        }
        int max=0;long total=0;
        for(int d:degree){max=Math.max(max,d);total+=d;}
        // Only reorder strongly nonuniform connectivity (e.g. shared bus hubs).
        if(max<16||max*(long)n<4*total)return;
        order=new int[n];inverseOrder=new int[n];
        for(int i=0;i<n;i++)order[i]=i;
        it.unimi.dsi.fastutil.ints.IntArrays.quickSort(order,(x,y)->{
            int d=Integer.compare(degree[x],degree[y]);
            return d!=0?d:Integer.compare(x,y);
        });
        for(int i=0;i<n;i++)inverseOrder[order[i]]=i;
        orderedMatrix=new DMatrixSparseCSC(n,n,a.nz_length);
        orderedRhs=new DMatrixRMaj(n,1);orderedSolution=new DMatrixRMaj(n,1);
    }
    private void solveWithFactors(DMatrixRMaj b,DMatrixRMaj x){
        if(order==null){solver.solve(b,x);return;}
        int n=order.length,columns=b.numCols;
        orderedRhs.reshape(n,columns);orderedSolution.reshape(n,columns);
        for(int row=0;row<n;row++)
            System.arraycopy(b.data,order[row]*columns,orderedRhs.data,row*columns,columns);
        solver.solve(orderedRhs,orderedSolution);
        x.reshape(n,columns);
        for(int row=0;row<n;row++)
            System.arraycopy(orderedSolution.data,row*columns,x.data,order[row]*columns,columns);
    }
    public record RefinementWork(long attempts,long accepted){}
    public RefinementWork refinementWork(){return new RefinementWork(preconditionedAttempts,preconditionedAccepted);}

    /** Per-instance counters; reading a snapshot is optional and does not affect the solver. */
    public record Work(long numericVersion, long factorVersion, long factorizations,
                       long solves, long cacheHits) {}
    long numericVersion() { return numericVersion; }
    boolean hasCurrentFactorization(){return solverValid&&solver!=null&&!refactorize&&factorVersion==numericVersion;}
    public Work work() {
        return new Work(numericVersion, factorVersion, factorizationAttempts, solveAttempts, cacheHits);
    }

    private void changed() {
        ++numericVersion;
        refactorize = true;
        relativeCoefficientDrift=Double.POSITIVE_INFINITY;
    }
    private void changedCoefficient(double old,double next){
        ++numericVersion;
        refactorize=true;
        if(relativeCoefficientDrift<=1e-3){
            double delta=Math.abs(next-old);
            if(old==0||delta>1e-3*Math.abs(old))relativeCoefficientDrift=Double.POSITIVE_INFINITY;
            else relativeCoefficientDrift+=delta/Math.abs(old);
        }
    }

    private static boolean same(double a, double b) {
        return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }

    public DynamicallyTypedMatrix(int rows, int cols) {
        this(rows, cols, Solver.CHOLESKY);
    }

    public DynamicallyTypedMatrix(int rows, int cols, Solver solverType) {
        matrix = new DMatrixRMaj(rows, cols);
        sparse = false;
        resultMatrix = null;
        solver = null;
        this.solverType = solverType;
    }

    public void denseZero() {
        changed();
        if(sparse) {
            matrix = new DMatrixRMaj(matrix.getNumRows(), matrix.getNumCols());
            sparse = false;
            resetOrdering();
            resultMatrix = null;
            solver = null;
        } else {
            matrix.zero();
        }
    }

    public void mult(DMatrixRMaj in, DMatrixRMaj out) {
        if(sparse) {
            CommonOps_DSCC.mult((DMatrixSparseCSC) matrix, in, out);
        } else {
            CommonOps_DDRM.mult((DMatrixRMaj) matrix, in, out);
        }
    }

    public void mult(DynamicallyTypedMatrix in, DynamicallyTypedMatrix out) {
        if((sparse && in.sparse != out.sparse) || (!sparse && (in.sparse || out.sparse)))
            throw new IllegalStateException("Sparsity of matrices doesn't match");
        out.changed();
        if(sparse) {
            if(in.sparse) {
                CommonOps_DSCC.mult((DMatrixSparseCSC) matrix, (DMatrixSparseCSC) in.matrix, (DMatrixSparseCSC) out.matrix);
            } else {
                CommonOps_DSCC.mult((DMatrixSparseCSC) matrix, (DMatrixRMaj) in.matrix, (DMatrixRMaj) out.matrix);
            }
        } else {
            CommonOps_DDRM.mult((DMatrixRMaj) matrix, (DMatrixRMaj) in.matrix, (DMatrixRMaj) out.matrix);
        }
    }

    public void set(int row, int col, double value) {
        double old=matrix.get(row,col);
        if(same(old,value))return;
        matrix.set(row,col,value);
        changedCoefficient(old,value);
    }

    public double get(int row, int col) {
        return matrix.get(row, col);
    }

    public double unsafe_get(int row, int col) {
        return matrix.unsafe_get(row, col);
    }

    public void add(int row, int col, double value) {
        if(value == 0) return;
        double old = matrix.get(row, col);
        double next = old + value;
        if(same(old, next)) return;
        matrix.unsafe_set(row, col, next);
        changedCoefficient(old,next);
    }

    public void setTo(DMatrixRMaj matrix) {
        if(matrix.numRows!=getNumRows()||matrix.numCols!=this.matrix.getNumCols()||(matrix.numRows>SPARSE_THRESHOLD)!=sparse)resetOrdering();
        changed();
        if(matrix.getNumRows() > SPARSE_THRESHOLD) {
            if(sparse) {
                DConvertMatrixStruct.convert(matrix, (DMatrixSparseCSC) this.matrix, G_THRESHOLD);
            } else {
                this.matrix = DConvertMatrixStruct.convert(matrix, (DMatrixSparseCSC) null, G_THRESHOLD);
                resultMatrix = null;
                solver = null;
            }
            sparse = true;
        } else {
            if(!sparse) {
                this.matrix.setTo(matrix);
            } else {
                this.matrix = new DMatrixRMaj(matrix);
                resultMatrix = null;
                solver = null;
            }
            sparse = false;
        }
    }

    public int getNumRows() {
        return matrix.getNumRows();
    }

    /** Stable row norms without scanning structural zeros of a sparse matrix. */
    void rowNorms(double[] out) {
        if(out.length != matrix.getNumRows())
            throw new IllegalArgumentException("row norm output shape");
        java.util.Arrays.fill(out,0);
        if(sparse) {
            var a=(DMatrixSparseCSC)matrix;
            for(int k=0;k<a.nz_length;k++){
                int row=a.nz_rows[k];
                out[row]=Math.hypot(out[row],a.nz_values[k]);
            }
        } else {
            for(int row=0;row<matrix.getNumRows();row++){
                for(int col=0;col<matrix.getNumCols();col++){
                    double value=matrix.unsafe_get(row,col);
                    if(value!=0)out[row]=Math.hypot(out[row],value);
                }
            }
        }
    }

    /** Compute Ax-b and its componentwise magnitude with compensated summation.
     * The product rounding error is retained using FMA; sparse work is O(nnz).
     * This measures backward error, not a guarantee of forward accuracy.
     */
    void compensatedResidual(DMatrixRMaj x,DMatrixRMaj b,DMatrixRMaj out,double[] magnitude,double[] compensation){
        int n=matrix.getNumRows();
        for(int i=0;i<n;i++){
            out.data[i]=-b.data[i];magnitude[i]=Math.abs(b.data[i]);compensation[i]=0;
        }
        if(sparse){
            var a=(DMatrixSparseCSC)matrix;
            for(int col=0;col<a.numCols;col++){
                for(int k=a.col_idx[col];k<a.col_idx[col+1];k++)
                    residualTerm(a.nz_rows[k],a.nz_values[k],x.data[col],out,magnitude,compensation);
            }
        }else{
            for(int i=0;i<n;i++)for(int col=0;col<matrix.getNumCols();col++){
                double a=matrix.unsafe_get(i,col);
                if(a!=0)residualTerm(i,a,x.data[col],out,magnitude,compensation);
            }
        }
        for(int i=0;i<n;i++)out.data[i]+=compensation[i];
    }
    private static void residualTerm(int row,double a,double x,DMatrixRMaj out,double[] magnitude,double[] compensation){
        double p=a*x,old=out.data[row],next=old+p;
        double lost=Math.abs(old)>=Math.abs(p)?(old-next)+p:(p-next)+old;
        compensation[row]+=lost+Math.fma(a,x,-p);
        out.data[row]=next;magnitude[row]+=Math.abs(p);
    }

    public void optimize() {
        if(matrix.getNumRows() > SPARSE_THRESHOLD || matrix.getNumCols() > SPARSE_THRESHOLD) {
            convert(State.SPARSE);
        } else {
            convert(State.DENSE);
        }
    }

    public void convert(State to) {
        if((sparse&&to==State.DENSE)||(!sparse&&to==State.SPARSE))resetOrdering();
        if(!sparse && to == State.SPARSE) {
            changed();
            this.matrix = DConvertMatrixStruct.convert((DMatrixRMaj) matrix, (DMatrixSparseCSC) null, G_THRESHOLD);
            resultMatrix = null;
            solver = null;
            sparse = true;
        } else if(sparse && to == State.DENSE) {
            changed();
            this.matrix = new DMatrixRMaj(matrix);
            resultMatrix = null;
            solver = null;
            sparse = false;
        } else if(sparse && to == State.SPARSE) {
            var a = (DMatrixSparseCSC) matrix;
            int oldLength = a.nz_length;
            CommonOps_DSCC.removeZeros(a, G_THRESHOLD);
            if(oldLength != a.nz_length) changed();
        }
    }

    private DMatrixSparseCSC prepareSparseA(boolean modified) {
        var a = (DMatrixSparseCSC) matrix;
        considerOrdering(a);
        if(order!=null){
            CommonOps_DSCC.permute(inverseOrder,a,order,orderedMatrix);
            return orderedMatrix;
        }
        if(modified) {
            if(resultMatrix == null) {
                a = new DMatrixSparseCSC(a);
                resultMatrix = a;
            } else {
                resultMatrix.setTo(a);
                a = (DMatrixSparseCSC) resultMatrix;
            }
        }
        return a;
    }

    private DMatrixRMaj prepareDenseA(boolean modified) {
        var a = (DMatrixRMaj) matrix;
        if(modified) {
            if(resultMatrix == null) {
                a = new DMatrixRMaj(a);
                resultMatrix = a;
            } else {
                resultMatrix.setTo(a);
                a = (DMatrixRMaj) resultMatrix;
            }
        }
        return a;
    }


    private void makeSolver() {
        ++factorizationAttempts;
        if(sparse) {
            var solver = solverType.sparseFactory.apply(FillReducing.NONE);
            solverValid = solver.setA(prepareSparseA(solver.modifiesA()));
            this.solver = solver;
        } else {
            var solver = solverType.denseFactory.apply(getNumRows());
            solverValid = solver.setA(prepareDenseA(solver.modifiesA()));
            this.solver = solver;
        }
        refactorize = false;
    }

    @SuppressWarnings("unchecked")
    public void refactorize() {
        if(solver != null) {
            ++factorizationAttempts;
            if (sparse) {
                solverValid = ((LinearSolverSparse<DMatrixSparseCSC, DMatrixRMaj>) (Object) solver).setA(prepareSparseA(solver.modifiesA()));
            } else {
                solverValid = ((LinearSolverDense<DMatrixRMaj>) (Object) solver).setA(prepareDenseA(solver.modifiesA()));
            }
        } else {
            makeSolver();
        }
        if(!solverValid&&order!=null){
            // A different pivot order may be numerically preferable; retain
            // the original solver policy as a fallback.
            order=inverseOrder=null;orderedMatrix=null;
            makeSolver();
        }
        if(!solverValid && solverType == Solver.CHOLESKY) {
            // Switch to LU since matrix might not be SPD
            solverType = Solver.LU;
            makeSolver();
        }
        refactorize = false;
        factorVersion = numericVersion;
        relativeCoefficientDrift=0;
    }

    /**
     * Checked solve for transactional game simulation. An unsuccessful
     * factorization is not a zero-valued solution. Callers must reject the
     * candidate (and restore their previous state) when this returns false.
     */
    public boolean trySolve(DMatrixRMaj b, DMatrixRMaj x) {
        if(MatrixFeatures_DDRM.hasUncountable(b))
            return false;
        ++solveAttempts;
        if(solver == null || refactorize || factorVersion != numericVersion)
            refactorize();
        else if(solverValid) ++cacheHits;
        if(!solverValid)
            return false;
        solveWithFactors(b,x);
        return !MatrixFeatures_DDRM.hasUncountable(x);
    }

    /** A stale LU is only a preconditioner, never an exact cached factor.
     * Check the current scaled matrix after each bounded correction. Callers
     * must still validate the original nonlinear physical residual. */
    boolean trySolveDirection(DMatrixRMaj b,DMatrixRMaj x){
        if(solver==null||!solverValid||!refactorize||factorVersion==numericVersion
                ||!(relativeCoefficientDrift<=1e-3)||b.numCols!=1||solver.modifiesB()||MatrixFeatures_DDRM.hasUncountable(b))
            return trySolve(b,x);
        ++preconditionedAttempts;
        if(correctionResidual==null){
            correctionResidual=new DMatrixRMaj(b.numRows,1);
            correctionDelta=new DMatrixRMaj(b.numRows,1);
        }else{
            correctionResidual.reshape(b.numRows,1);
            correctionDelta.reshape(b.numRows,1);
        }
        ++solveAttempts;
        solveWithFactors(b,x);
        double previous=Double.POSITIVE_INFINITY;
        for(int k=0;k<=2;k++){
            if(MatrixFeatures_DDRM.hasUncountable(x))break;
            mult(x,correctionResidual);
            double error=0;
            for(int row=0;row<b.numRows;row++){
                double r=b.data[row]-correctionResidual.data[row];
                correctionResidual.data[row]=r;
                error=Math.max(error,Math.abs(r)/(1e-12+1e-9*Math.abs(b.data[row])));
            }
            if(!Double.isFinite(error))break;
            if(error<=1){
                ++preconditionedAccepted;
                return true;
            }
            if(k==2||error>=previous*.5)break;
            previous=error;
            ++solveAttempts;
            solveWithFactors(correctionResidual,correctionDelta);
            CommonOps_DDRM.addEquals(x,correctionDelta);
        }
        return trySolve(b,x);
    }

    public void solve(DMatrixRMaj b, DMatrixRMaj x) {
        if(!trySolve(b, x))
            x.zero();
    }

    @SuppressWarnings("unchecked")
    public void solve(DynamicallyTypedMatrix b, DynamicallyTypedMatrix x) {
        if(stableOrdering)throw new IllegalStateException("stable ordering requires vector solve");
        if((sparse && b.sparse != x.sparse) || (!sparse && (b.sparse || x.sparse)))
            throw new IllegalStateException("Sparsity of matrices doesn't match");
        if(solver == null || refactorize)
            refactorize();
        x.changed();
        if(!solverValid) {
            x.matrix.zero();
            return;
        }
        if(sparse && b.sparse) {
            var solver = ((LinearSolverSparse<DMatrixSparseCSC, DMatrixRMaj>) (Object) this.solver);
            solver.solveSparse((DMatrixSparseCSC) b.matrix, (DMatrixSparseCSC) x.matrix);
        } else {
            solver.solve((DMatrixRMaj) b.matrix, (DMatrixRMaj) x.matrix);
        }
    }

    private final DGrowArray gx = new DGrowArray();
    public void solveRow(DMatrixRMaj B, DMatrixRMaj X) {
        if(stableOrdering)throw new IllegalStateException("stable ordering requires vector solve");
        if(solver == null || refactorize)
            refactorize();
        if(!solverValid) {
            X.zero();
            return;
        }
        if(solverType != Solver.LU)
            throw new IllegalStateException("Unsupported solver type");
        if(sparse) {
            var decomposition = ((LuUpLooking_DSCC) solver.getDecomposition());

            int[] pinv = decomposition.getPinv();
            double[] x = UtilEjml.adjust(gx, X.numCols);

            DMatrixSparseCSC L = decomposition.getL();
            DMatrixSparseCSC U = decomposition.getU();

            final int N = U.numCols;

            // w * U = b
            int idx0 = U.col_idx[0];
            for(int col = 0; col < N; col++) {
                int idx1 = U.col_idx[col + 1];
                double x_j = B.unsafe_get(0, col);

                double d = 0;
                for (int i = idx0; i < idx1; i++) {
                    int row = U.nz_rows[i];
                    if(row == col) {
                        d = U.nz_values[i];
                    } else {
                        x_j -= x[row] * U.nz_values[i];
                    }
                }
                x[col] = x_j / d;

                idx0 = idx1;
            }

            // v * L = w
            // Diagonal assumed to be all ones
            idx0 = L.col_idx[N];
            for(int col = N - 1; col >= 0; --col) {
                int idx1 = L.col_idx[col];
                for (int i = idx1; i < idx0; i++) {
                    int row = L.nz_rows[i];
                    if(row == col)
                        continue;
                    x[col] -= x[row] * L.nz_values[i];
                }
                idx0 = idx1;
            }

            // v * L = w
            for(int i = 0; i < N; ++i)
                X.unsafe_set(0, i, x[pinv[i]]);
        } else {
            var decomposition = ((LUDecompositionAlt_DDRM) solver.getDecomposition());

            int[] pinv = decomposition.getPivot();
            double[] x = UtilEjml.adjust(gx, X.numCols);

            var LU = decomposition.getLU();

            final int N = LU.numCols;

            // w * U = b
            for(int col = 0; col < N; col++) {
                double x_j = B.unsafe_get(0, col);
                for(int row = 0; row < col; ++row) {
                    x_j -= x[row] * LU.unsafe_get(row, col);
                }
                x[col] = x_j / LU.unsafe_get(col, col);
            }

            // v * L = w
            for(int col = N - 1; col >= 0; --col) {
                for(int row = col + 1; row < N; ++row) {
                    x[col] -= x[row] * LU.unsafe_get(row, col);
                }
            }

            // v * L = w
            for(int i = 0; i < N; ++i)
                X.unsafe_set(0, i, x[pinv[i]]);
        }
    }

    public void reshapeTo(DynamicallyTypedMatrix target) {
        var n = target.getNumRows();
        var cols = target.matrix.getNumCols();
        if(target.sparse == sparse && n == getNumRows() && cols == matrix.getNumCols()) {
            // Correct shape
            return;
        }
        if(target.sparse) {
            matrix = new DMatrixSparseCSC(n, cols);
        } else {
            matrix = new DMatrixRMaj(n, cols);
        }
        sparse = target.sparse;
        resetOrdering();
        changed();
        solver = null;
        resultMatrix = null;
    }

    public void setTo(DynamicallyTypedMatrix target) {
        if(target == this) return;
        reshapeTo(target);
        if(sameContents(target)) return;
        matrix.setTo(target.matrix);
        changed();
    }

    private boolean sameContents(DynamicallyTypedMatrix target) {
        if(sparse != target.sparse || matrix.getNumRows() != target.matrix.getNumRows()
                || matrix.getNumCols() != target.matrix.getNumCols()) return false;
        if(sparse) {
            var a = (DMatrixSparseCSC) matrix;
            var b = (DMatrixSparseCSC) target.matrix;
            if(a.nz_length != b.nz_length) return false;
            for(int i=0;i<=a.numCols;i++) if(a.col_idx[i]!=b.col_idx[i]) return false;
            for(int i=0;i<a.nz_length;i++)
                if(a.nz_rows[i]!=b.nz_rows[i] || !same(a.nz_values[i],b.nz_values[i])) return false;
        } else {
            var a = (DMatrixRMaj) matrix;
            var b = (DMatrixRMaj) target.matrix;
            for(int i=0;i<a.getNumElements();i++) if(!same(a.data[i],b.data[i])) return false;
        }
        return true;
    }

    public void multColumns(double[] values, @Nullable DynamicallyTypedMatrix output) {
        if(output != null) {
            output.setTo(this);
        } else {
            output = this;
        }
        output.changed();
        if(sparse) {
            CommonOps_DSCC.multColumns((DMatrixSparseCSC) output.matrix, values, 0);
        } else {
            CommonOps_DDRM.multCols((DMatrixRMaj) output.matrix, values);
        }
    }

    public void multRows(double[] values, @Nullable DynamicallyTypedMatrix output) {
        if(output != null) {
            output.setTo(this);
        } else {
            output = this;
        }
        output.changed();
        if(sparse) {
            CommonOps_DSCC.multRows(values, 0, (DMatrixSparseCSC) output.matrix);
        } else {
            CommonOps_DDRM.multRows(values, (DMatrixRMaj) output.matrix);
        }
    }

    public void subtract(DynamicallyTypedMatrix in, DynamicallyTypedMatrix out) {
        if(out.sparse != sparse)
            out.reshapeTo(this);
        if(in.sparse != sparse || out.sparse != sparse)
            throw new IllegalStateException("Sparsity of matrices doesn't match");
        out.changed();
        if(sparse) {
            CommonOps_DSCC.add(1.0, (DMatrixSparseCSC) matrix, -1.0, (DMatrixSparseCSC) in.matrix, (DMatrixSparseCSC) out.matrix, null, null);
        } else {
            CommonOps_DDRM.subtract((DMatrixRMaj) matrix, (DMatrixRMaj) in.matrix, (DMatrixRMaj) out.matrix);
        }
    }

    public DMatrixRMaj getDense() {
        if(sparse)
            throw new IllegalStateException("Matrix is currently sparse");
        return new DMatrixRMaj((DMatrixRMaj) matrix);
    }

    public State getState() {
        return sparse ? State.SPARSE : State.DENSE;
    }

    public void markRefactorize() {
        refactorize = true;
    }

    public boolean isMarked() {
        return refactorize;
    }

    public enum State {
        DENSE, SPARSE
    }

    public enum Solver {
        LU(LinearSolverFactory_DSCC::lu, LinearSolverFactory_DDRM::lu),
        CHOLESKY(LinearSolverFactory_DSCC::cholesky, LinearSolverFactory_DDRM::chol);

        public final Function<FillReducing, LinearSolverSparse<DMatrixSparseCSC, DMatrixRMaj>> sparseFactory;
        public final Function<Integer, LinearSolverDense<DMatrixRMaj>> denseFactory;

        Solver(Function<FillReducing, LinearSolverSparse<DMatrixSparseCSC, DMatrixRMaj>> sparseFactory, Function<Integer, LinearSolverDense<DMatrixRMaj>> denseFactory) {
            this.sparseFactory = sparseFactory;
            this.denseFactory = denseFactory;
        }
    }
}

