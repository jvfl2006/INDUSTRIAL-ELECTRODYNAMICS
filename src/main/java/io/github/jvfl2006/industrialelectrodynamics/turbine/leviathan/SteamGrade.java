package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

/** Discrete HBM mass-equivalent boundary. Not a physical volume or pressure.
 * No Minecraft dependency: the world adapter must commit both tanks atomically. */
public enum SteamGrade {
    ULTRA("ultrahotsteam",1000,600), SUPER("superhotsteam",100,450),
    DENSE("hotsteam",10,300), NORMAL("steam",1,100), SPENT("spentsteam",100,Double.NaN);
    private final String id;
    public final int massUnitsPerMb;
    public final double nominalC;
    SteamGrade(String id,int massUnitsPerMb,double nominalC){
        this.id="hbm_m:"+id;this.massUnitsPerMb=massUnitsPerMb;this.nominalC=nominalC;
    }
    public String fluidId(){return id;}
    public SteamGrade next(){return this==SPENT?null:values()[ordinal()+1];}
    public int inputPerBatch(){return this==SPENT?0:this==NORMAL?100:1;}
    public int outputPerBatch(){return this==SPENT?0:this==NORMAL?1:10;}
    public long massUnits(int mb){
        if(mb<0)throw new IllegalArgumentException("negative amount");
        return (long)mb*massUnitsPerMb;
    }
    public int batchTo(SteamGrade target){
        if(target==null||target.ordinal()<=ordinal())return 0;
        int a=massUnitsPerMb,b=target.massUnitsPerMb;
        while(b!=0){int r=a%b;a=b;b=r;}
        return target.massUnitsPerMb/a;
    }
    public Transfer planTo(SteamGrade target,int availableMb,int freeOutputMb,int maxInputMb){
        if(availableMb<0||freeOutputMb<0||maxInputMb<0)throw new IllegalArgumentException("negative transfer bound");
        int batch=batchTo(target);if(batch==0)return new Transfer(0,0,0);
        int outBatch=(int)(massUnits(batch)/target.massUnitsPerMb);
        int batches=Math.min(Math.min(availableMb,maxInputMb)/batch,freeOutputMb/outBatch);
        int in=batches*batch,out=batches*outBatch;
        return new Transfer(in,out,massUnits(in));
    }
    public record Transfer(int consumedMb,int producedMb,long massUnits){}
    public Transfer plan(int availableMb,int freeOutputMb,int maxInputMb){
        if(availableMb<0||freeOutputMb<0||maxInputMb<0)throw new IllegalArgumentException("negative transfer bound");
        if(next()==null)return new Transfer(0,0,0);
        int batches=Math.min(Math.min(availableMb,maxInputMb)/inputPerBatch(),freeOutputMb/outputPerBatch());
        int in=batches*inputPerBatch(),out=batches*outputPerBatch();
        long mass=massUnits(in);
        if(mass!=next().massUnits(out))throw new IllegalStateException("mass accounting");
        return new Transfer(in,out,mass);
    }
}
