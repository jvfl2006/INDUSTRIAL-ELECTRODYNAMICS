package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import java.util.Objects;

/** Single-owner, server-thread batch reservoir. The complete expansion is
 * committed only after output capacity and the work budget have been checked.
 * This is not a Forge capability yet. */
public final class LeviathanSteamCircuit {
    public record Snapshot(SteamGrade inletGrade,int inletMb,SteamGrade exhaustGrade,int exhaustMb,long revision){}
    public record Plan(Snapshot before,Snapshot after,SteamGrade.Transfer transfer,SteamExpansion.Budget budget){}
    private final int inletCapacity,exhaustCapacity;
    private Snapshot current=new Snapshot(null,0,null,0,0);
    public LeviathanSteamCircuit(int inletCapacity,int exhaustCapacity){
        if(inletCapacity<=0||exhaustCapacity<=0)throw new IllegalArgumentException("invalid tank capacity");
        this.inletCapacity=inletCapacity;this.exhaustCapacity=exhaustCapacity;
    }
    public Snapshot snapshot(){return current;}
    private static boolean validTank(SteamGrade grade,int mb,int capacity){
        return mb>=0&&mb<=capacity&&(mb==0?grade==null:grade!=null);
    }
    public void restore(Snapshot snapshot){
        Objects.requireNonNull(snapshot);
        if(!validTank(snapshot.inletGrade(),snapshot.inletMb(),inletCapacity)||
            !validTank(snapshot.exhaustGrade(),snapshot.exhaustMb(),exhaustCapacity)||
            snapshot.inletGrade()==SteamGrade.SPENT||snapshot.revision()<0)
            throw new IllegalArgumentException("invalid circuit snapshot");
        pending=null;current=snapshot;
    }
    public int fill(SteamGrade grade,int mb,boolean simulate){
        Objects.requireNonNull(grade);
        if(mb<0)throw new IllegalArgumentException("negative fill");
        if(grade==SteamGrade.SPENT||(current.inletGrade()!=null&&current.inletGrade()!=grade))return 0;
        int accepted=Math.min(mb,inletCapacity-current.inletMb());
        if(!simulate&&accepted>0)current=new Snapshot(grade,current.inletMb()+accepted,current.exhaustGrade(),current.exhaustMb(),Math.incrementExact(current.revision()));
        return accepted;
    }
    public int drain(SteamGrade grade,int mb,boolean simulate){
        Objects.requireNonNull(grade);
        if(mb<0)throw new IllegalArgumentException("negative drain");
        if(grade!=current.exhaustGrade())return 0;
        int drained=Math.min(mb,current.exhaustMb());
        int left=current.exhaustMb()-drained;
        if(!simulate&&drained>0)current=new Snapshot(current.inletGrade(),current.inletMb(),left==0?null:grade,left,Math.incrementExact(current.revision()));
        return drained;
    }
    public Plan plan(int maxInputMb,double kgPerMassUnit,SteamExpansion.State inlet,SteamExpansion.State outlet,double isentropicOutletH,double efficiency,double mechanicalEfficiency){
        if(maxInputMb<0||!Double.isFinite(kgPerMassUnit)||kgPerMassUnit<=0)throw new IllegalArgumentException("invalid admission");
        var before=current;var grade=before.inletGrade();
        if(grade==null||grade.next()==null||(before.exhaustGrade()!=null&&before.exhaustGrade()!=grade.next()))return null;
        var tx=grade.plan(before.inletMb(),exhaustCapacity-before.exhaustMb(),maxInputMb);
        if(tx.consumedMb()==0)return null;
        var budget=SteamExpansion.budget(tx.massUnits()*kgPerMassUnit,inlet,outlet,isentropicOutletH,efficiency,mechanicalEfficiency);
        int left=before.inletMb()-tx.consumedMb();
        return new Plan(before,new Snapshot(left==0?null:grade,left,grade.next(),before.exhaustMb()+tx.producedMb(),Math.incrementExact(before.revision())),tx,budget);
    }
    /** Only a plan from the current revision can commit; never accept arbitrary
     * caller-supplied snapshots. Plans are compared with an internally held token. */
    private Plan pending;
    public Plan prepare(int maxInputMb,double kgPerMassUnit,SteamExpansion.State inlet,SteamExpansion.State outlet,double isentropicOutletH,double efficiency,double mechanicalEfficiency){
        pending=null;
        pending=plan(maxInputMb,kgPerMassUnit,inlet,outlet,isentropicOutletH,efficiency,mechanicalEfficiency);
        return pending;
    }
    public Plan prepare(int maxInputMb,SteamProfile profile){
        Objects.requireNonNull(profile);pending=null;
        if(current.inletGrade()==null)return null;
        var stage=profile.stage(current.inletGrade());
        if(stage==null)return null;
        return prepare(maxInputMb,profile.kgPerMassUnit(),stage.inlet(),stage.outlet(),stage.isentropicOutletH(),stage.efficiency(),stage.mechanicalEfficiency());
    }
    public boolean commit(Plan plan){
        if(plan==null||plan!=pending||plan.before()!=current)return false;
        pending=null;current=plan.after();return true;
    }
    public void cancel(){pending=null;}
}
