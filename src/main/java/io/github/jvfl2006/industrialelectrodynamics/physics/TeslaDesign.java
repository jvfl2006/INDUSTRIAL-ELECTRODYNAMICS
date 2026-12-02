package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Modular game-scale RF coil design. Geometry changes power/energy capacity;
 * total configured turns and normalized tuning are independent of module count.
 * Uses the transformer's WindingGeometry allocation/capacity contract.
 * This is not a real high-voltage coil engineering calculator. */
public record TeslaDesign(int radius,int secondarySections,int primaryTurns,int secondaryTurns,double trim){
 public static final int MAX_RADIUS=3,MAX_SECONDARY=24;
 public TeslaDesign{
  if(radius<1||radius>MAX_RADIUS||secondarySections<1||secondarySections>MAX_SECONDARY||
     primaryTurns<10||secondaryTurns<10||primaryTurns>WindingGeometry.capacity(8*radius)||
     secondaryTurns>WindingGeometry.capacity(secondarySections)||
     !Double.isFinite(trim)||trim<.5||trim>1.5)throw new IllegalArgumentException("Invalid TESLA winding or tuning");
 }
 public int primarySections(){return 8*radius;}
 public int moduleCount(){return primarySections()+secondarySections;}
 public int width(){return 2*radius+1;}
 public int height(){return secondarySections+2;}
 public int primarySectionTurns(int index){return WindingGeometry.sectionTurns(primaryTurns,primarySections(),index);}
 public int secondarySectionTurns(int index){return WindingGeometry.sectionTurns(secondaryTurns,secondarySections,index);}
 public double ratio(){return (double)secondaryTurns/primaryTurns;}
 public double ratingW(){return moduleCount()*1000d;}
 public double capacityJ(){return moduleCount()*500d;}
 public double tuning(){return Math.max(.1,Math.min(10,trim*ratio()/4));}
 public TeslaController.Config config(double powerFraction){
  if(!Double.isFinite(powerFraction)||powerFraction<.05||powerFraction>1)throw new IllegalArgumentException("Power must be 5-100%");
  return new TeslaController.Config(new TeslaResonator.Settings(capacityJ(),.90,tuning(),.15,2),ratingW()*powerFraction,10,capacityJ()*6);
 }
}
