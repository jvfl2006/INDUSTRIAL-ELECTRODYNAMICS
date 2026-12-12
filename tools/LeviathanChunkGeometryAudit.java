package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Random;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkGeometry.*;

public final class LeviathanChunkGeometryAudit {
 static Vertex point(double x,double y,double z){return new Vertex(x,y,z,.1*x+.2*y-.3*z,.2*x-.1*y+.4*z);}
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static void audit(Triangle t,int size){
  var pieces=split(t,size);
  double sum=0;
  for(var p:pieces){
   var q=p.triangle();sum+=q.area();
   check(q.material()==t.material()&&q.nx()==t.nx()&&q.ny()==t.ny()&&q.nz()==t.nz(),"metadata");
   for(var v:new Vertex[]{q.a(),q.b(),q.c()}){
    check(v.x()>=-1e-8&&v.x()<=size+1e-8&&v.y()>=-1e-8&&v.y()<=size+1e-8&&v.z()>=-1e-8&&v.z()<=size+1e-8,"local bounds");
    var w=point(v.x()+p.cell().x()*size,v.y()+p.cell().y()*size,v.z()+p.cell().z()*size);
    check(Math.abs(v.u()-w.u())<1e-8&&Math.abs(v.v()-w.v())<1e-8,"UV interpolation");
   }
   double ax=q.b().x()-q.a().x(),ay=q.b().y()-q.a().y(),az=q.b().z()-q.a().z();
   double bx=q.c().x()-q.a().x(),by=q.c().y()-q.a().y(),bz=q.c().z()-q.a().z();
   check((ay*bz-az*by)*t.nx()+(az*bx-ax*bz)*t.ny()+(ax*by-ay*bx)*t.nz()>0,"winding");
  }
  check(Math.abs(sum-t.area())<Math.max(1e-7,t.area()*1e-8),"area conservation "+sum+" vs "+t.area());
 }
 static Triangle tri(Vertex a,Vertex b,Vertex c){
  double x=b.x()-a.x(),y=b.y()-a.y(),z=b.z()-a.z(),xx=c.x()-a.x(),yy=c.y()-a.y(),zz=c.z()-a.z();
  double p=y*zz-z*yy,q=z*xx-x*zz,r=x*yy-y*xx,len=Math.sqrt(p*p+q*q+r*r);
  return new Triangle(a,b,c,3,p/len,q/len,r/len);
 }
 public static void main(String[] args){
  var rng=new Random(1700);
  for(int size:new int[]{1,16}){
   int n=0;
   for(int i=0;i<1024;i++){
    double x=rng.nextDouble()*100-50,y=rng.nextDouble()*100-50,z=rng.nextDouble()*100-50;
    var t=tri(point(x,y,z),point(x+rng.nextDouble()*5,y+rng.nextDouble()*5,z+rng.nextDouble()*5),point(x-rng.nextDouble()*5,y+rng.nextDouble()*5,z-rng.nextDouble()*5));
    audit(t,size);n++;
   }
   for(int plane:new int[]{-32,-16,-1,0,1,16,32}){
    var t=tri(point(plane,-.5,-.5),point(plane,2.5,-.5),point(plane,-.5,2.5));
    audit(t,size);
    for(var p:split(t,size))check(p.cell().x()==(int)Math.floor((double)plane/size),"unique coplanar ownership");
    n++;
   }
   System.out.println("IED_LEVIATHAN_JAVA_PARTITION_PASS size="+size+" cases="+n);
  }
 }
}
