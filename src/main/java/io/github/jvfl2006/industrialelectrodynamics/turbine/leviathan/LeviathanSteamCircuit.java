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
    /** Return unused admission fluid with its original grade, not converted exhaust. */
    public int returnInlet(SteamGrade grade,int mb,boolean simulate){
        Objects.requireNonNull(grade);
        if(mb<0)throw new IllegalArgumentException("negative return");
        if(grade!=current.inletGrade())return 0;
        int drained=Math.min(mb,current.inletMb()),left=current.inletMb()-drained;
        if(!simulate&&drained>0)current=new Snapshot(left==0?null:grade,left,current.exhaustGrade(),current.exhaustMb(),Math.incrementExact(current.revision()));
        return drained;
    }
    /** Explicit operator relief to atmosphere, independent of rotor trip/pressure
     * interlocks. Steam leaves the simulation permanently and the revision
     * invalidates any previously prepared admission plan. */
    public int ventExhaust(){
        var before=current;
        if(before.exhaustGrade()==null||before.exhaustMb()==0)return 0;
        int vented=before.exhaustMb();
        pending=null;
        current=new Snapshot(before.inletGrade(),before.inletMb(),null,0,Math.incrementExact(before.revision()));
        return vented;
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
    /** Complete expansion to a lower grade in one atomic transaction. */
    public Plan prepare(int maxInputMb,SteamProfile profile,SteamGrade target){
        Objects.requireNonNull(profile);pending=null;
        var before=current;var grade=before.inletGrade();
        if(grade==null||target==null||grade.ordinal()>=target.ordinal()||(before.exhaustGrade()!=null&&before.exhaustGrade()!=target))return null;
        var transfer=grade.planTo(target,before.inletMb(),exhaustCapacity-before.exhaustMb(),maxInputMb);
        if(transfer.consumedMb()==0)return null;
        double mass=transfer.massUnits()*profile.kgPerMassUnit(),input=0,out=0,work=0;
        for(var stageGrade=grade;stageGrade!=target;stageGrade=stageGrade.next()){
            var stage=profile.stage(stageGrade);
            var budget=SteamExpansion.budget(mass,stage.inlet(),stage.outlet(),stage.isentropicOutletH(),stage.efficiency(),stage.mechanicalEfficiency());
            if(stageGrade==grade)input=budget.inputJ();out=budget.exhaustJ();work+=budget.shaftAvailableJ();
        }
        double difference=input-out;
        if(!Double.isFinite(difference)||!Double.isFinite(work)||work<0||difference<0)throw new IllegalArgumentException("invalid multi-stage budget");
        work=Math.min(work,difference);
        var budget=new SteamExpansion.Budget(input,out,work,difference-work);
        int left=before.inletMb()-transfer.consumedMb();
        var after=new Snapshot(left==0?null:grade,left,target,before.exhaustMb()+transfer.producedMb(),Math.incrementExact(before.revision()));
        pending=new Plan(before,after,transfer,budget);return pending;
    }
    public boolean commit(Plan plan){
        if(plan==null||plan!=pending||plan.before()!=current)return false;
        pending=null;current=plan.after();return true;
    }
    public void cancel(){pending=null;}
}
