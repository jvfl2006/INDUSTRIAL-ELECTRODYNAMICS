package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import static io.github.jvfl2006.industrialelectrodynamics.PanelLayout.*;

/** Front-face coordinates in 32nds of a block. Shared geometry for world and editor. */
abstract class PanelArt {
    static final int INK=0x101a1e, EDGE=0x88969a, PAPER=0xe1e2ca, DARK=0x26343b;
    abstract void rect(float x,float y,float width,float height,float z,int rgb);
    abstract void text(String s,float x,float y,float width,float height,float z,int rgb);
    void plate(float x,float y,float w,float h,float z,int c){
        rect(x,y,w,h,z,c);
    }
    void dot(float x,float y,float r,float z,int color){
        rect(x-r,y-r*.6f,2*r,1.2f*r,z,color);
        rect(x-r*.6f,y-r,1.2f*r,.4f*r,z,color);
        rect(x-r*.6f,y+r*.6f,1.2f*r,.4f*r,z,color);
    }
    void line(float x,float y,float a,float b,float weight,float z,int color){
        int n=Math.max(1,(int)Math.ceil(Math.max(Math.abs(a-x),Math.abs(b-y))/weight));
        for(int i=0;i<=n;i++)rect(x+(a-x)*i/n-weight/2,y+(b-y)*i/n-weight/2,weight,weight,z,color);
    }
    void base(PanelLayout l){
        int bg=COLORS[l.background()];
        boolean neonBg=l.background()>=7&&l.background()<=12;
        rect(0,0,32,32,0,neonBg?0x11181f:bg);
        if(neonBg){
            rect(0,0,32,.45f,.29f,bg);
            rect(0,31.55f,32,.45f,.29f,bg);
            rect(0,0,.45f,32,.29f,bg);
            rect(31.55f,0,.45f,32,.29f,bg);
        }else{
            rect(.25f,.25f,31.5f,.12f,.01f,EDGE);
            rect(.25f,31.62f,31.5f,.15f,.01f,INK);
        }
        plate(1,.7f,30,2.8f,.07f,DARK);
        for(int i:new int[]{2,30}){
            dot(i,2.1f,.45f,.09f,neonBg?bg:EDGE);
            rect(i-.27f,2.05f,.54f,.12f,.1f,INK);
        }
        text(l.title(),3,1.15f,26,1.85f,.29f,neonBg?bg:PAPER);
    }
    static String number(double v){
        if(!Double.isFinite(v))return "--";
        if(v==0)return "0";
        if(Math.abs(v)>=1e6||Math.abs(v)<.001)return String.format(Locale.ROOT,"%.2e",v);
        return java.math.BigDecimal.valueOf(v).setScale(3,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static final int[] DIGITS={63,6,91,79,102,109,125,7,127,111};
    void digits(String s,float x,float y,float w,float h,int c){
        if(s.indexOf('e')>=0){text(s,x,y,w,h,.39f,c);return;}
        float k=Math.min(w/(s.length()*6f),h/9f);
        x+=(w-s.length()*6*k)/2;y+=(h-9*k)/2;
        for(int i=0;i<s.length();i++,x+=6*k){
            char ch=s.charAt(i);
            if(ch=='.'){rect(x+2*k,y+8*k,k,k,.39f,c);continue;}
            int mask=ch=='-'?64:DIGITS[ch-'0'];
            for(int j=0;j<7;j++){
                boolean horizontal=j==0||j==3||j==6;
                int a=horizontal?1:(j==1||j==2?4:0),b=horizontal?(j==0?0:j==3?8:4):(j==1||j==5?1:5);
                rect(x+a*k,y+b*k,(horizontal?3:1)*k,(horizontal?1:3)*k,.39f,(mask&(1<<j))!=0?c:0x21302e);
            }
        }
    }
    void instrument(Widget item,double value,double motion,Deque<Double> history,String formatted){
        float cx=item.x()+item.w()/2f,cy=item.y()+item.h()/2f;
        float w=(item.turn()&1)==0?item.w():item.h(),h=(item.turn()&1)==0?item.h():item.w();
        instrumentAt(item,value,motion,history,formatted,cx-w/2,cy-h/2,w,h);
    }
    private void instrumentAt(Widget item,double value,double motion,Deque<Double> history,String formatted,float x,float y,float w,float h){
        int c=ACCENTS[item.color()];boolean ok=Double.isFinite(value);
        float f=ok?(float)Math.max(0,Math.min(1,(motion-item.low())/(item.high()-item.low()))):0;
        plate(x+.1f,y+.1f,w-.2f,h-.2f,.18f,0x1a2227);
        rect(x+.18f,y+.18f,w-.36f,.18f,.29f,c);
        x+=.4f;y+=.4f;w-=.8f;h-=.8f;
        float cx=x+w/2,cy=y+h/2;
        if(item.kind()==Kind.SYMBOL){
            float r=Math.min(w,h)*.35f;
            switch(item.label().toLowerCase(Locale.ROOT)){
                case "circle" -> {dot(cx,cy,r,.29f,c);dot(cx,cy,r*.60f,.31f,DARK);}
                case "cross" -> {rect(cx-r,cy-r*.19f,2*r,r*.38f,.29f,c);rect(cx-r*.19f,cy-r,r*.38f,r*2,.29f,c);}
                case "diamond" -> {line(cx-r,cy,cx,cy-r,.2f,.29f,c);line(cx,cy-r,cx+r,cy,.2f,.29f,c);line(cx+r,cy,cx,cy+r,.2f,.29f,c);line(cx,cy+r,cx-r,cy,.2f,.29f,c);}
                case "bars" -> {for(int k=-1;k<=1;k++)rect(cx+k*r*.65f-r*.19f,cy-r,r*.38f,2*r,.29f,c);}
                case "square" -> {rect(cx-r,cy-r,2*r,2*r,.29f,c);rect(cx-r*.7f,cy-r*.7f,r*1.4f,r*1.4f,.31f,DARK);}
                default -> {for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)
                    rect(cx+a*r*.65f-r*.23f,cy+b*r*.65f-r*.23f,r*.46f,r*.46f,.29f,c);}
            }
            return;
        }
        if(item.kind()==Kind.LABEL){text(item.label(),x,y,w,h,.3f,c);return;}
        if(item.kind()==Kind.LAMP){
            float r=Math.min(w,h)*.36f;
            dot(x+r+.2f,cy,r+.12f,.22f,EDGE);
            boolean lit=ok&&value>=item.low()&&value<=item.high();
            dot(x+r+.2f,cy,r,lit?.30f:.24f,!ok?0x5e6368:lit?c:INK);
            text(ok?item.label():"? "+item.label(),x+2*r+.55f,y+.18f,w-2*r-.6f,h-.36f,.29f,PAPER);return;
        }
        if(!item.label().isEmpty()){
            float label=Math.min(1.35f,h*.25f);
            text(item.label(),x,y+h-label,w,label,.27f,PAPER);
            h-=label+.12f;cy=y+h/2;
        }
        switch(item.kind()){
            case NUMBER -> {
                rect(x,y,w,h,.22f,INK);
                digits(formatted,x+.15f,y+.15f,w-.3f,h-.3f,ok?c:EDGE);
            }
            case DIAL -> {
                float r=Math.min(w*.45f,h*.65f);cy=y+h*.72f;
                rect(x,y,w,h,.21f,PAPER);
                for(int j=0;j<=16;j++){
                    double angle=Math.toRadians(-155+j*130.0/16);
                    float a=(float)Math.cos(angle),b=(float)Math.sin(angle);
                    float start=j%4==0?.77f:.89f;
                    line(cx+start*r*a,cy+start*r*b,cx+r*a,cy+r*b,.13f,.24f,j>13?0xa04934:INK);
                }
                if(w>=8&&h>=6){
                    text(number(item.low()),x+.12f,y+h*.82f,w*.3f,h*.15f,.26f,INK);
                    text(number(item.high()),x+w*.68f,y+h*.82f,w*.3f,h*.15f,.26f,INK);
                }
                if(ok){
                    double angle=Math.toRadians(-155+130*f);
                    line(cx,cy,cx+.91f*r*(float)Math.cos(angle),cy+.91f*r*(float)Math.sin(angle),.19f,.32f,0xa13422);
                    dot(cx,cy,r*.115f,.36f,DARK);
                    dot(cx,cy,r*.045f,.38f,EDGE);
                }else text("--",x,cy-r*.5f,w,r*.52f,.33f,INK);
            }
            case GRAPH -> {
                rect(x,y,w,h,.21f,INK);
                for(int i=1;i<4;i++)rect(x,y+h*i/4,w,.065f,.24f,0x385151);
                if(history!=null&&ok){
                    float last=Float.NaN,dx=(w-.4f)/29,px=x+w-.2f-dx*(history.size()-1);
                    for(double v:history){
                        float py=y+.2f+(h-.4f)*(1-(float)Math.max(0,Math.min(1,(v-item.low())/(item.high()-item.low()))));
                        if(Float.isFinite(last)&&Float.isFinite(py))line(px-dx,last,px,py,.15f,.29f,c);
                        px+=dx;last=py;
                    }
                }else text("--",x,y,w,h,.3f,EDGE);
            }
            case BUTTON -> {
                float r=Math.min(w,h)*.39f;
                dot(cx,cy,r*1.15f,.24f,EDGE);
                float z=ok&&value>0?.32f:.65f;
                plate(cx-r*.8f,cy-r*.8f,r*1.6f,r*1.6f,z,c);
                rect(cx-r*.65f,cy-r*.7f,r*1.3f,r*.16f,z+.02f,PAPER);
            }
            case LEVER -> {
                rect(cx-w*.26f,y,w*.52f,h,.23f,INK);
                float py=cy+(ok&&value>0?-1:1)*h*.25f;
                plate(cx-w*.12f,Math.min(cy,py),w*.24f,h*.25f,.52f,EDGE);
                plate(cx-w*.36f,py-h*.13f,w*.72f,h*.26f,.87f,c);
                rect(cx-w*.30f,py-h*.08f,w*.6f,h*.045f,.9f,PAPER);
            }
            default -> {}
        }
    }
}
