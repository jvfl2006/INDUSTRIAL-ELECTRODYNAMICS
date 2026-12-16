package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import org.ejml.data.*;
import org.ejml.dense.row.NormOps_DDRM;
import org.ejml.ops.DConvertMatrixStruct;
import org.ejml.interfaces.linsol.LinearSolver;
import org.ejml.sparse.csc.decomposition.lu.LuUpLooking_DSCC;
import java.lang.reflect.Field;
import java.util.*;
/** One untimed snapshot after 3 logical ticks. Actual stored matrix and numeric LU fill; condition only small matrices. */
public class KernelMatrixEvidence {
    static Object field(Object o,String n)throws Exception{
        var c=o.getClass();while(c!=null){try{Field f=c.getDeclaredField(n);f.setAccessible(true);return f.get(o);}catch(NoSuchFieldException e){c=c.getSuperclass();}}
        throw new NoSuchFieldException(n);
    }
    public static void main(String[] args)throws Exception{
        System.out.println("scenario,sets,joined,islands,n,nnz,lu_stored_entries,condition_scaled_2,ordered");
        for(String kind:new String[]{"balanced","rect_three"})for(int sets:new int[]{1,4,16,64,128})for(boolean joined:sets==1?new boolean[]{false}:new boolean[]{false,true}){
            var nets=new ArrayList<ElectricalNetwork>();var rooms=new ArrayList<KernelAttributionBenchmark.Room>();
            ElectricalNetwork shared=null;FloatingNode common=null;
            try{
                for(int j=0;j<sets;j++){
                    if(shared==null||!joined){shared=new ElectricalNetwork(true,true);nets.add(shared);common=KernelAttributionBenchmark.node(shared);shared.addWire(new ElectricWire(1,common,null));}
                    rooms.add(new KernelAttributionBenchmark.Room(shared,common,kind,j));
                }
                for(var n:nets)n.warmUp(-1);
                for(int tick=0;tick<3;tick++){
                    for(var n:nets)n.prepare(128);
                    for(int k=0;k<128;k++){for(var r:rooms)r.input(tick*128+k);for(var n:nets)n.singleTick();}
                }
                // Each independent room has identical topology. Record every matrix.
                for(var n:nets){
                    Object mna=field(n,"mna"),matrix=field(mna,"ScaledJ");
                    DMatrix a=(DMatrix)field(matrix,"matrix");int dim=a.getNumRows(),nnz=0;
                    if(a instanceof DMatrixSparseCSC sparse)nnz=sparse.nz_length;else for(int r=0;r<dim;r++)for(int c=0;c<dim;c++)if(a.get(r,c)!=0)nnz++;
                    Object solver=field(matrix,"solver");long fill=-1;
                    if(solver instanceof LinearSolver<?,?> ls&&ls.getDecomposition() instanceof LuUpLooking_DSCC lu)fill=lu.getL().nz_length+lu.getU().nz_length;
                    double condition=Double.NaN;if(dim<=128)try{var dense=a instanceof DMatrixSparseCSC sparse?DConvertMatrixStruct.convert(sparse,(DMatrixRMaj)null):new DMatrixRMaj(a);condition=NormOps_DDRM.conditionP2(dense);}catch(RuntimeException ignored){}
                    boolean ordered=false;try{ordered=field(matrix,"order")!=null;}catch(NoSuchFieldException ignored){}
                    System.out.printf(Locale.ROOT,"%s,%d,%s,%d,%d,%d,%d,%.12g,%s%n",kind,sets,joined,nets.size(),dim,nnz,fill,condition,ordered);
                }
            }finally{for(var n:nets)n.cleanup();}
        }
    }
}
