package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.List;

/** Pure geometry only: no Minecraft state, no render-thread ownership.
 * Triangles retain their winding, UVs and material. Boundary-coplanar
 * triangles belong to exactly one cell; crossing triangles are clipped. */
final class LeviathanChunkGeometry {
 private static final double EPS=1e-10;
 record Vertex(double x,double y,double z,double u,double v){
  double axis(int a){return switch(a){case 0->x;case 1->y;case 2->z;default->throw new IllegalArgumentException("axis");};}
  Vertex intersection(Vertex b,int axis,double plane){
   double t=(plane-axis(axis))/(b.axis(axis)-axis(axis));
   double xx=x+(b.x-x)*t,yy=y+(b.y-y)*t,zz=z+(b.z-z)*t;
   return new Vertex(axis==0?plane:xx,axis==1?plane:yy,axis==2?plane:zz,u+(b.u-u)*t,v+(b.v-v)*t);
  }
  Vertex local(Cell c,int size){return new Vertex(x-(double)c.x*size,y-(double)c.y*size,z-(double)c.z*size,u,v);}
  boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Double.isFinite(u)&&Double.isFinite(v);}
 }
 record Triangle(Vertex a,Vertex b,Vertex c,int material,double nx,double ny,double nz){
  double area(){double x=b.x-a.x,y=b.y-a.y,z=b.z-a.z,xx=c.x-a.x,yy=c.y-a.y,zz=c.z-a.z;
   double p=y*zz-z*yy,q=z*xx-x*zz,r=x*yy-y*xx;return .5*Math.sqrt(p*p+q*q+r*r);}
  Triangle local(Cell cell,int size){return new Triangle(a.local(cell,size),b.local(cell,size),c.local(cell,size),material,nx,ny,nz);}
 }
 record Cell(int x,int y,int z){}
 record Piece(Cell cell,Triangle triangle){}
 private static int floorCell(double d,int size){return (int)Math.floor(d/size);}
 private static int lastCell(double lo,double hi,int size){int first=floorCell(lo,size);return hi==lo?first:Math.max(first,(int)Math.ceil(hi/size)-1);}
 private static List<Vertex> clip(List<Vertex> in,int axis,double plane,boolean upper){
  if(in.isEmpty())return List.of();
  var out=new ArrayList<Vertex>(in.size()+2);
  Vertex a=in.get(in.size()-1);boolean ia=upper?a.axis(axis)>=plane:a.axis(axis)<=plane;
  for(Vertex b:in){
   boolean ib=upper?b.axis(axis)>=plane:b.axis(axis)<=plane;
   if(ia!=ib)out.add(a.intersection(b,axis,plane));
   if(ib)out.add(b);
   a=b;ia=ib;
  }
  return out;
 }
 static List<Piece> split(Triangle t,int size){
  if(size!=1&&size!=16)throw new IllegalArgumentException("cell size must be 1 or 16");
  if(!t.a.finite()||!t.b.finite()||!t.c.finite()||!Double.isFinite(t.nx)||!Double.isFinite(t.ny)||!Double.isFinite(t.nz))throw new IllegalArgumentException("nonfinite mesh");
  int[] first=new int[3],last=new int[3];
  long count=1;
  for(int axis=0;axis<3;axis++){
   double lo=Math.min(t.a.axis(axis),Math.min(t.b.axis(axis),t.c.axis(axis)));
   double hi=Math.max(t.a.axis(axis),Math.max(t.b.axis(axis),t.c.axis(axis)));
   if(Math.abs(lo)>4e7||Math.abs(hi)>4e7)throw new IllegalArgumentException("mesh outside supported coordinates");
   first[axis]=floorCell(lo,size);last[axis]=lastCell(lo,hi,size);
   count*=1L+last[axis]-first[axis];if(count>65536)throw new IllegalArgumentException("oversized face");
  }
  if(t.area()<=EPS)return List.of();
  var pieces=new ArrayList<Piece>();
  for(int x=first[0];x<=last[0];x++)for(int y=first[1];y<=last[1];y++)for(int z=first[2];z<=last[2];z++){
   int[] coords={x,y,z};
   List<Vertex> poly=List.of(t.a,t.b,t.c);
   for(int axis=0;axis<3;axis++){
    poly=clip(poly,axis,(double)coords[axis]*size,true);
    poly=clip(poly,axis,((double)coords[axis]+1)*size,false);
    if(poly.size()<3)break;
   }
   Cell cell=new Cell(x,y,z);
   for(int j=1;j+1<poly.size();j++){
    var piece=new Triangle(poly.get(0),poly.get(j),poly.get(j+1),t.material,t.nx,t.ny,t.nz);
    if(piece.area()>EPS)pieces.add(new Piece(cell,piece.local(cell,size)));
   }
  }
  return List.copyOf(pieces);
 }
}
