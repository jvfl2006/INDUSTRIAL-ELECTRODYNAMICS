package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Headless controller for a game RF resonator. Faults latch and disable input;
 * residual stored energy decays even when the machine is off. No actual RF source. */
public final class TeslaController {
 public enum Fault { NONE, OVERHEAT, INVALID_SAMPLE }
 public record Config(TeslaResonator.Settings resonator,double inputLimitW,double coolingSeconds,double heatLimitJ){
  public Config{if(resonator==null||!Double.isFinite(inputLimitW)||inputLimitW<=0||inputLimitW>1e8||!Double.isFinite(coolingSeconds)||coolingSeconds<=0||!Double.isFinite(heatLimitJ)||heatLimitJ<=0)throw new IllegalArgumentException("TESLA controller config");}
 }
 public record State(double storedJ,double heatJ,double inputW,double dischargeJ,double lossJ,double amplitude,Fault fault){}
 private Config config;private boolean enabled;private Fault fault=Fault.NONE;
 private double stored,heat,inputW,loss;
 private double internalWindow,externalWindow,internalW,externalW,commandW;
 public synchronized double internalW(){return internalW;}public synchronized double externalW(){return externalW;}public synchronized double commandW(){return commandW;}
 private final TeslaEnergyMeter meter=new TeslaEnergyMeter();private TeslaEnergyMeter.Reading reading;
 public synchronized TeslaEnergyMeter.Reading reading(){return reading;}
 public TeslaController(Config config){this.config=config;}
 public synchronized Config config(){return config;}
 public synchronized State snapshot(){return new State(stored,heat,inputW,0,loss,Math.sqrt(stored/config.resonator().capacityJ()),fault);}
 public synchronized boolean reconfigure(Config next){if(enabled||stored>1e-3)return false;heat+=stored;loss+=stored;stored=0;config=next;return true;}
 public synchronized void restore(Config savedConfig,double storedJ,double heatJ,double lossJ,Fault savedFault){config=java.util.Objects.requireNonNull(savedConfig);restore(storedJ,heatJ,lossJ,savedFault);}
 public synchronized void restore(double storedJ,double heatJ,double lossJ,Fault savedFault){enabled=false;stored=finite(storedJ,config.resonator().capacityJ());heat=finite(heatJ,1e12);loss=finite(lossJ,1e15);fault=savedFault==null?Fault.NONE:savedFault;if(heat>=config.heatLimitJ())fault=Fault.OVERHEAT;inputW=0;}
 private static double finite(double v,double max){return Double.isFinite(v)?Math.max(0,Math.min(max,v)):0;}
 public synchronized void rejectDischarge(double j){if(Double.isFinite(j)&&j>0){loss=Math.min(1e15,loss+j);heat=Math.min(1e12,heat+j);if(heat>=config.heatLimitJ()){fault=Fault.OVERHEAT;enabled=false;}}}
 public synchronized void enable(boolean value){enabled=value&&fault==Fault.NONE;}
 public synchronized boolean enabled(){return enabled;}
 public synchronized Fault fault(){return fault;}
 public synchronized boolean reset(){if(heat>config.heatLimitJ()*.25)return false;fault=Fault.NONE;enabled=false;return true;}
 public synchronized double requestedInputW(double demandW){
  if(!enabled)return 0;
  var r=config.resonator();
  double fraction=Math.max(.05,Math.min(1,config.inputLimitW()/(2*r.capacityJ())));
  double target=.85*r.capacityJ()*fraction;
  double efficiency=Math.max(.05,r.efficiency()*TeslaResonator.tuningFactor(r));
  double recharge=Math.max(0,(target-stored)/.30);
  double replace=stored/r.decaySeconds()+Math.max(0,Double.isFinite(demandW)?demandW:0);
  // Reduce input above target rather than wasting power through capacity clipping.
  double taper=Math.max(0,Math.min(1,1+(target-stored)/Math.max(1,target*.15)));
  double thermal=Math.max(.10,Math.min(1,(1-heat/config.heatLimitJ())/.25));
  return Math.min(config.inputLimitW()*thermal,(recharge+replace*taper)/efficiency);
 }
 public synchronized double resistance(double previousV){return resistance(previousV,0);}
 public synchronized double resistance(double previousV,double demandW){
  commandW=requestedInputW(demandW);
  if(commandW<=0||!Double.isFinite(previousV)||Math.abs(previousV)<1)return GridProtection.OPEN_R;
  return Math.max(.1,Math.min(GridProtection.OPEN_R,previousV*previousV/commandW));
 }
 public synchronized State sample(double v,double i,double dt,double demandJ){
  if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||!Double.isFinite(demandJ)||demandJ<0){fault=Fault.INVALID_SAMPLE;enabled=false;return new State(stored,heat,0,0,loss,Math.sqrt(stored/config.resonator().capacityJ()),fault);}
  double before=stored;double input=GridProtection.dissipated(v,i,dt);
  // The passive input regulates average power; instantaneous AC peaks are
  // legitimate and are not clipped into artificial heat.
  var settings=config.resonator();
  var s=TeslaResonator.advance(settings,stored,input,enabled?demandJ:0,dt,enabled);
  double lost=s.lossJ();
  var partition=TeslaLossPartition.of(settings,before,input,dt,enabled,lost);
  stored=s.storedJ();heat=heat*Math.exp(-dt/config.coolingSeconds())+partition.internalJ();inputW=input/dt;loss+=lost;
  internalWindow+=partition.internalJ();externalWindow+=partition.externalJ();
  var m=meter.add(dt,input,s.dischargeJ(),lost,before,stored);if(m!=null){reading=m;internalW=internalWindow/m.seconds();externalW=externalWindow/m.seconds();internalWindow=externalWindow=0;}
  if(heat>=config.heatLimitJ()){fault=Fault.OVERHEAT;enabled=false;}
  return new State(stored,heat,inputW,s.dischargeJ(),loss,s.amplitude(),fault);
 }
}
