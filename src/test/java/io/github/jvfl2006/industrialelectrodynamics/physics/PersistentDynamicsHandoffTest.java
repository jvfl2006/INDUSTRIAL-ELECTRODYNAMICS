package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class PersistentDynamicsHandoffTest{
 @Test void delayedProtectionRetainsPartialWindowAndTrip(){
   var a=new ProtectionLogic.Monitor(ProtectionLogic.Mode.DIFFERENTIAL,2);
   var cfg=ProtectionLogic.Settings.DEFAULT;
   for(int j=0;j<137;j++)a.sample(cfg,new double[]{220,0},new double[]{1,0},.001,true);
   var b=new ProtectionLogic.Monitor(ProtectionLogic.Mode.DIFFERENTIAL,2);b.restoreDynamics(a.dynamicState());
   assertArrayEquals(a.dynamicState(),b.dynamicState(),1e-12);
   for(int j=0;j<150;j++)assertEquals(a.sample(cfg,new double[]{220,0},new double[]{1,0},.001,true),b.sample(cfg,new double[]{220,0},new double[]{1,0},.001,true));
   assertEquals(ProtectionLogic.Cause.LEAKAGE,b.cause());
 }
 @Test void inverterStateHandoffRetainsStartupAndCurrentMemory(){
   var a=new InverterStartup();for(int j=0;j<100;j++){a.command(300,500,2000,100,false,50,.94,.001);a.solved(.001,100);}
   var b=new InverterStartup();b.restore(a.state());assertArrayEquals(a.state(),b.state(),1e-12);
   assertEquals(a.command(300,500,2000,100,false,50,.94,.001),b.command(300,500,2000,100,false,50,.94,.001));
   var p=new InverterProtection(1);p.sample(0,100,0,100,100,100,.001,true);
   var q=new InverterProtection(1);q.restore(p.state());assertArrayEquals(p.state(),q.state(),1e-12);
   assertEquals(p.sample(0,100,0,100,100,100,.001,true),q.sample(0,100,0,100,100,100,.001,true));
 }
}
