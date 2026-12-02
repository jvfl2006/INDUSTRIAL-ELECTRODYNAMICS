package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign;
import io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Client-only engineering drawings based on compiled physical geometry. */
final class LeadAcidVisual {
 private static final int BG=0xff101a20,FRAME=0xff627682,FG=0xffe1e9ef,POS=0xffd94b43,NEG=0xff161c22,LEAD=0xffa3b2bc,OXIDE=0xffa76b4d,SEP=0xffe2d9b9,ACID=0xff477e91,COPPER=0xffd0a26a;
 private static final int[] STRING={0xff426c79,0xff68668d,0xff526f57,0xff82654d,0xff59678a};
 private record Map(double scale,double x,double y) {
  int x(double m){return (int)Math.round(x+m*scale);}
  int y(double m){return (int)Math.round(y+m*scale);}
 }
 private static Map map(LeadAcidDesign.Case c,int x,int y,int w,int h){
  double s=Math.min((w-8.0)/c.width,(h-20.0)/c.depth);
  return new Map(s,x+(w-c.width*s)/2,y+12+(h-20-c.depth*s)/2);
 }
 private static void rect(GuiGraphics g,int x,int y,int xx,int yy,int color){if(xx>x&&yy>y)g.fill(x,y,xx,yy,color);}
 private static int cx(Map m,LeadAcidLayout.Grid grid,int slot){return m.x(.08+(grid.x(slot)+.5)*grid.widthM());}
 private static int cy(Map m,LeadAcidLayout.Grid grid,int slot){return m.y(.08+(grid.z(slot)+.5)*grid.depthM());}
 private static void link(GuiGraphics g,int x,int y,int xx,int yy,int color){
  rect(g,Math.min(x,xx),y,Math.max(x,xx)+1,y+1,color);
  rect(g,xx,Math.min(y,yy),xx+1,Math.max(y,yy)+1,color);
 }
 private static void terminal(GuiGraphics g,Font f,int x,int y,boolean positive,String name){
  rect(g,x,y,x+25,y+10,FRAME);rect(g,x+1,y+1,x+24,y+9,positive?POS:NEG);
  g.drawString(f,name+(positive?"+":"-"),x+4,y+1,FG,false);
 }
 static void overview(GuiGraphics g,Font f,LeadAcidLayout l,LeadAcidLayout.Compiled c,LeadAcidDesign.Case box,int x,int y,int w,int h,int deck,int selected,boolean closed){
  rect(g,x,y,x+w,y+h,BG);var m=map(box,x,y,w,h);var grid=c.grid();var d=l.design();int[] slots=l.slots();
  rect(g,m.x(0),m.y(0),m.x(box.width),m.y(box.depth),FRAME);
  rect(g,m.x(0)+1,m.y(0)+1,m.x(box.width)-1,m.y(box.depth)-1,0xff202f36);
  g.enableScissor(x,y+11,x+w,y+h);
  for(int i=0;i<slots.length;i++){int s=slots[i];if(grid.y(s)!=deck)continue;double a=.08+grid.x(s)*grid.widthM(),z=.08+grid.z(s)*grid.depthM();
   int xx=m.x(a),yy=m.y(z),rr=Math.max(xx+1,m.x(a+grid.widthM())),bb=Math.max(yy+1,m.y(z+grid.depthM()));
   rect(g,xx,yy,rr,bb,i==selected?0xffefc66b:STRING[(i/d.series())%STRING.length]);
   rect(g,xx+1,yy+1,rr-1,bb-1,ACID);
   double t=d.thicknessMm()*.001,gap=d.separatorMm()*.001;int count=2*d.positivePlates()+1;
   if(rr-xx>=4&&bb-yy>=5){for(int p=0;p<count;p++){int q=m.y(z+.0125+p*(t+gap)),end=m.y(z+.0125+p*(t+gap)+t);rect(g,xx+1,q,rr-1,end,p%2==0?LEAD:OXIDE);}}
  }
  for(int i=0;i<slots.length;i++){int s=slots[i];if(grid.y(s)!=deck)continue;int xx=cx(m,grid,s),yy=cy(m,grid,s);
   if(i%d.series()!=d.series()-1){int t=slots[i+1];if(grid.y(t)==deck)link(g,xx,yy,cx(m,grid,t),cy(m,grid,t),COPPER);else rect(g,xx-1,yy-1,xx+2,yy+2,0xffe9d3a8);}
   if(i%d.series()==0){int tx=m.x(d.reversed()?.25:box.width-.25);link(g,xx,yy,tx,m.y(.4375),0xff71808c);}
   if(i%d.series()==d.series()-1){int tx=m.x(d.reversed()?box.width-.25:.25);link(g,xx,yy,tx,m.y(.4375),POS);}
  }
  if(selected>=0&&selected<slots.length&&grid.y(slots[selected])==deck){int xx=cx(m,grid,slots[selected]),yy=cy(m,grid,slots[selected]);rect(g,xx-2,yy-2,xx+3,yy+3,0xffffdf8a);}
  g.disableScissor();
  terminal(g,f,x+2,y+1,!d.reversed(),"A");terminal(g,f,x+w-27,y+1,d.reversed(),"B");
  String state=closed?"SEALED":"DRAFT";g.drawString(f,state,x+(w-f.width(state))/2,y+2,FG,false);
 }
 static int hit(LeadAcidLayout l,LeadAcidLayout.Compiled c,LeadAcidDesign.Case box,int x,int y,int w,int h,int deck,double mx,double my){
  if(my<y+11)return -1;var m=map(box,x,y,w,h);var grid=c.grid();int[] a=l.slots();int best=-1;double distance=Double.MAX_VALUE;
  for(int i=0;i<a.length;i++){int s=a[i];if(grid.y(s)!=deck)continue;double xx=cx(m,grid,s),yy=cy(m,grid,s);if(Math.abs(mx-xx)>Math.max(2,grid.widthM()*m.scale/2)||Math.abs(my-yy)>Math.max(2,grid.depthM()*m.scale/2))continue;double q=(xx-mx)*(xx-mx)+(yy-my)*(yy-my);if(q<distance){distance=q;best=i;}}
  return best;
 }
 static void section(GuiGraphics g,Font f,LeadAcidDesign d,int x,int y,int w,int h,int page){
  rect(g,x,y,x+w,y+h,BG);int count=2*d.positivePlates()+1,t=d.thicknessMm(),gap=d.separatorMm();int start=page==0?0:Math.min(count-1,(page-1)*16),end=page==0?count:Math.min(count,start+16);
  double span=(end-start)*t+(end-start-1)*gap,depth=span+25.0,height=d.heightCm()*10.0+60;
  double sx=(w-12)/depth,sy=(h-26)/height;
  int left=x+(int)Math.round((w-depth*sx)/2),right=left+(int)Math.round(depth*sx);
  int bottom=y+h-12,top=bottom-(int)Math.round(height*sy);
  rect(g,left,top,right,bottom,FRAME);rect(g,left+1,top+1,right-1,bottom-1,0xff263842);
  g.enableScissor(x,y+11,x+w,y+h-11);
  int base=bottom-(int)Math.round(18*sy),plateTop=base-(int)Math.round(d.heightCm()*10*sy);
  int fluid=base-(int)Math.round(d.heightCm()*10*sy*d.fillPercent()/100.0);
  rect(g,left+1,fluid,right-1,bottom-1,ACID);rect(g,left+1,fluid,right-1,fluid+1,0xff8ac6cf);
  for(int i=start;i<end;i++){double off=12.5+(i-start)*(t+gap);int a=left+(int)Math.round(off*sx),bb=left+(int)Math.round((off+t)*sx);
   int color=i%2==0?LEAD:OXIDE;rect(g,a,plateTop,bb,base,color);
   if(bb-a>=3){rect(g,a,plateTop,a+1,base,0xffd8d5cc);for(int yy=plateTop+3;yy<base;yy+=5)rect(g,a+1,yy,bb,yy+1,i%2==0?0xff778995:0xff764831);}
   if(i<end-1){int q=left+(int)Math.round((off+t+gap)*sx);rect(g,bb,plateTop-1,q,base+1,SEP);}
   int rail=plateTop-(i%2==0?3:6);rect(g,a,rail,bb,plateTop,color);
  }
  rect(g,left+2,plateTop-6,right-2,plateTop-5,POS);rect(g,left+2,plateTop-3,right-2,plateTop-2,LEAD);
  rect(g,x+w-5,y+13,x+w-2,bottom,FRAME);int gauge=bottom-(int)Math.round((bottom-y-13)*d.fillPercent()/100.0);rect(g,x+w-5,gauge,x+w-2,bottom,0xff8ac6cf);
  g.disableScissor();
  g.drawString(f,"Pb- / PbO2+ / separator",x+3,y+1,FG,false);
  g.drawString(f,"Fill "+d.fillPercent()+"% / X expanded",x+3,y+h-10,FG,false);
 }
 private LeadAcidVisual(){}
}
