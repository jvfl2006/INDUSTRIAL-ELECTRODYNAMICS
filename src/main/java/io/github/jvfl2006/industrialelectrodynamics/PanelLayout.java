package io.github.jvfl2006.industrialelectrodynamics;

import java.io.*;
import java.util.*;
import java.util.regex.Pattern;

/** Integer coordinates on the front face. No Minecraft or client dependencies. */
record PanelLayout(String title, int background, String device, List<Widget> widgets) {
    PanelLayout(String title, int background, List<Widget> widgets){
        this(title,background,"",widgets);
    }
    static final int SIZE=32, MAX=32, BYTES=8192;
    static final int[] COLORS={
        0x53646b,0x745154,0x376759,0x405578,0x846838,0x523f65,0x28353e,
        0x00d4ff,0x00ff66,0xffe600,0xff6a00,0xff1744,0xd500f9,0x11181f
    };
    static final int[] ACCENTS={
        0x00ff88,0xffaa00,0x00e5ff,0xff2a4b,0xffffff,0xd946ff,
        0xffee00,0x39ff14,0xff5e00,0x2979ff,0xff1493,0x00ffd5
    };
    enum Kind { DIAL, NUMBER, GRAPH, LAMP, BUTTON, LEVER, LABEL, SYMBOL }
    enum Source { LOCAL, IED, HBM, DEVICE }
    static final Pattern HBM=Pattern.compile("[A-Za-z0-9_./:-]{1,48}");
    static final Pattern IED=Pattern.compile("[A-Za-z0-9_.-]{1,32}");
    static final Pattern DEV_CHANNEL=Pattern.compile("[A-Za-z0-9_/<>#!|:.-]{1,80}");
    static String resolveDevice(String panelDevice,String widgetChannel){
        int slash=widgetChannel==null?-1:widgetChannel.indexOf('/');
        return slash>0?widgetChannel.substring(0,slash):(panelDevice==null?"":panelDevice);
    }
    static String resolveMetric(String widgetChannel){
        int slash=widgetChannel==null?-1:widgetChannel.indexOf('/');
        return slash>=0?widgetChannel.substring(slash+1):(widgetChannel==null?"":widgetChannel);
    }
    static String clean(String s){
        if(s.length()>24 || s.chars().anyMatch(c->Character.isISOControl(c)||c==167||Character.isSurrogate((char)c)))
            throw new IllegalArgumentException("label");
        return s;
    }
    record Widget(UUID id,Kind kind,int x,int y,int w,int h,int color,String label,Source source,String channel,double low,double high,int turn,int variant){
        Widget(UUID id,Kind kind,int x,int y,int w,int h,int color,String label,Source source,String channel,double low,double high){
            this(id,kind,x,y,w,h,color,label,source,channel,low,high,0,0);
        }
        Widget(UUID id,Kind kind,int x,int y,int w,int h,int color,String label,Source source,String channel,double low,double high,int turn){
            this(id,kind,x,y,w,h,color,label,source,channel,low,high,turn,0);
        }
        Widget {
            Objects.requireNonNull(id);Objects.requireNonNull(kind);Objects.requireNonNull(source);
            clean(label);
            if(x<0||y<4||w<4||h<3||w>SIZE||h>SIZE||x>SIZE-w||y>SIZE-h||
               turn<0||turn>3||variant<0||variant>2||color<0||color>=ACCENTS.length||!Double.isFinite(low)||!Double.isFinite(high)||
               high<=low||!Double.isFinite(high-low))throw new IllegalArgumentException("bounds");
            boolean okChannel=switch(source){
                case LOCAL -> channel.isEmpty();
                case IED -> IED.matcher(channel).matches();
                case HBM -> HBM.matcher(channel).matches()&&!channel.startsWith("iedv.")&&!channel.startsWith("iedc.");
                case DEVICE -> DEV_CHANNEL.matcher(channel).matches();
            };
            if(!okChannel)throw new IllegalArgumentException("channel");
            if((kind==Kind.LABEL||kind==Kind.SYMBOL)&&source!=Source.LOCAL)
                throw new IllegalArgumentException("local");
        }
        boolean contains(double u,double v){return u>=x&&v>=y&&u<x+w&&v<y+h;}
        boolean intersects(Widget b){return x<b.x+b.w&&b.x<x+w&&y<b.y+b.h&&b.y<y+h;}
        Widget box(int a,int b,int c,int d){return new Widget(id,kind,a,b,c,d,color,label,source,channel,low,high,turn,variant);}
        Widget style(int tint,String caption,Source input,String name,double min,double max){
            return new Widget(id,kind,x,y,w,h,tint,caption,input,name,min,max,turn,variant);
        }
        Widget variant(int nextVariant){
            return new Widget(id,kind,x,y,w,h,color,label,source,channel,low,high,turn,nextVariant);
        }
        Widget copy(int a,int b){
            return source==Source.DEVICE
                ? new Widget(UUID.randomUUID(),kind,a,b,w,h,color,label,Source.DEVICE,channel,low,high,turn,variant)
                : new Widget(UUID.randomUUID(),kind,a,b,w,h,color,label,Source.LOCAL,"",low,high,turn,variant);
        }
        Widget rotate(){
            return new Widget(id,kind,x,y,h,w,color,label,source,channel,low,high,(turn+1)&3,variant);
        }
        boolean control(){return kind==Kind.BUTTON||kind==Kind.LEVER;}
    }
    PanelLayout {
        clean(title);
        device=device==null?"":device.trim();
        if(!device.isEmpty()&&!IED.matcher(device).matches())throw new IllegalArgumentException("device");
        widgets=List.copyOf(widgets);
        if(background<0||background>=COLORS.length||widgets.size()>MAX)throw new IllegalArgumentException("size");
        for(int i=0;i<widgets.size();i++)for(int j=0;j<i;j++){
            Widget a=widgets.get(i),b=widgets.get(j);
            if(a.id.equals(b.id)||a.intersects(b))throw new IllegalArgumentException("overlap");
        }
    }
    int hit(double x,double y){
        for(int i=0;i<widgets.size();i++)if(widgets.get(i).contains(x,y))return i;
        return -1;
    }
    PanelLayout replace(int i,Widget w){
        var list=new ArrayList<>(widgets);
        if(w==null)list.remove(i);else if(i==list.size())list.add(w);else list.set(i,w);
        return new PanelLayout(title,background,device,list);
    }
    PanelLayout template(){
        return new PanelLayout(title,background,"",widgets.stream().map(w->w.copy(w.x,w.y)).toList());
    }
    static Widget piece(Kind k,int x,int y,int w,int h,int color,String text){
        return new Widget(UUID.randomUUID(),k,x,y,w,h,color,text,Source.LOCAL,"",0,100);
    }
    PanelLayout renamed(String name){return new PanelLayout(name,background,device,widgets);}
    PanelLayout withDevice(String nextDevice){return new PanelLayout(title,background,nextDevice,widgets);}
    static PanelLayout compact(){
        return new PanelLayout("CELL",6,List.of(
            piece(Kind.SYMBOL,1,5,9,10,2,"grid"),
            piece(Kind.NUMBER,11,5,20,5,0,"A"),
            piece(Kind.NUMBER,11,11,20,5,2,"B"),
            piece(Kind.GRAPH,1,17,21,10,0,""),
            piece(Kind.LAMP,23,17,8,4,0,"A"),
            piece(Kind.LAMP,23,23,8,4,1,"B"),
            piece(Kind.NUMBER,1,28,30,4,4,"")));
    }
    static PanelLayout initial(){
        return new PanelLayout("IED",0,List.of(
            piece(Kind.DIAL,1,5,14,13,1,"A"),piece(Kind.NUMBER,16,5,15,6,0,"B"),
            piece(Kind.NUMBER,16,12,15,6,2,"C"),piece(Kind.GRAPH,1,19,19,8,0,""),
            piece(Kind.BUTTON,21,19,5,8,3,""),piece(Kind.LEVER,27,19,4,8,4,""),
            piece(Kind.LAMP,1,28,9,3,0,"1"),piece(Kind.LAMP,11,28,9,3,1,"2"),
            piece(Kind.LAMP,21,28,10,3,3,"3")));
    }
    byte[] encode(){
        try{
            var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
            out.writeByte(4);out.writeUTF(title);out.writeByte(background);out.writeUTF(device);out.writeByte(widgets.size());
            for(Widget w:widgets){
                out.writeLong(w.id.getMostSignificantBits());out.writeLong(w.id.getLeastSignificantBits());
                out.writeUTF(w.kind.name());out.writeByte(w.x);out.writeByte(w.y);out.writeByte(w.w);out.writeByte(w.h);
                out.writeByte(w.color);out.writeUTF(w.label);out.writeUTF(w.source.name());out.writeUTF(w.channel);
                out.writeDouble(w.low);out.writeDouble(w.high);out.writeByte(w.turn);out.writeByte(w.variant);
            }
            if(bytes.size()>BYTES)throw new IllegalArgumentException("payload");
            return bytes.toByteArray();
        }catch(IOException impossible){throw new IllegalStateException(impossible);}
    }
    static PanelLayout decode(byte[] data){
        if(data.length>BYTES)throw new IllegalArgumentException("payload");
        try{
            var in=new DataInputStream(new ByteArrayInputStream(data));
            int schema=in.readUnsignedByte();if(schema<1||schema>4)throw new IllegalArgumentException("schema");
            String title=in.readUTF();int bg=in.readUnsignedByte();
            String dev=schema>=3?in.readUTF():"";
            int n=in.readUnsignedByte();
            if(n>MAX)throw new IllegalArgumentException("widgets");
            var list=new ArrayList<Widget>();
            for(int i=0;i<n;i++)list.add(new Widget(new UUID(in.readLong(),in.readLong()),Kind.valueOf(in.readUTF()),
                in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),
                in.readUTF(),Source.valueOf(in.readUTF()),in.readUTF(),in.readDouble(),in.readDouble(),
                schema>=2?in.readUnsignedByte():0,schema>=4?in.readUnsignedByte():0));
            if(in.available()!=0)throw new IllegalArgumentException("trailing");
            return new PanelLayout(title,bg,dev,list);
        }catch(IOException ex){throw new IllegalArgumentException("layout",ex);}
    }
}
