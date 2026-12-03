package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class DM300Screen extends Screen {
    private final int slot;private int x,y,w,h,page;private CompoundTag cfg;
    private EditBox tc,tp,range,continuity;private String error="";
    private static final int GOLD=0xffd8a72e, BODY=0xff252c31, TEXT=0xffe7edef, MUTED=0xffa6b3b8;
    DM300Screen(int slot){super(Component.literal("IED DM-300 | True RMS"));this.slot=slot;cfg=DM300Item.data(stack()).copy();}
    private ItemStack stack(){var mc=net.minecraft.client.Minecraft.getInstance();return mc.player==null?ItemStack.EMPTY:mc.player.getInventory().getItem(slot);}
    private void send(CompoundTag t){if(cfg.hasUUID("instrument"))t.putUUID("instrument",cfg.getUUID("instrument"));DM300Network.send(slot,t);}
    private void toggle(String key){boolean b=!cfg.getBoolean(key);cfg.putBoolean(key,b);var t=new CompoundTag();t.putBoolean(key,b);send(t);rebuildWidgets();}
    private void choose(DM300Mode mode){if(DM300Mode.read(cfg.getString("mode"))==mode)return;cfg.putString("mode",mode.name());var t=new CompoundTag();t.putString("mode",mode.name());send(t);}
    private void cycle(String key,int n){int next=(Math.max(0,cfg.getInt(key))+1)%n;cfg.putInt(key,next);var t=new CompoundTag();t.putInt(key,next);send(t);rebuildWidgets();}
    private void tab(int p){page=p;rebuildWidgets();}
    private void button(String text,int dx,int dy,int width,Runnable f){addRenderableWidget(Button.builder(Component.literal(text),b->f.run()).bounds(x+dx,y+dy,width,18).build());}
    private EditBox field(String name,String key,int dx,int dy,int width){var box=new EditBox(font,x+dx,y+dy,width,18,Component.literal(name));box.setMaxLength(16);box.setValue(Double.toString(DM300Item.ratio(cfg,key)));addRenderableWidget(box);return box;}
    @Override protected void init(){
        w=Math.min(356,width-12);h=Math.min(230,height-12);x=(width-w)/2;y=(height-h)/2;
        int third=(w-20)/5;button("Meter",6,24,third,()->tab(0));button("Modes",8+third,24,third,()->tab(1));button("Setup",10+2*third,24,third,()->tab(2));button("Display",12+3*third,24,third,()->tab(3));
        button("?",14+4*third,24,third,()->minecraft.setScreen(new DM300HelpScreen(this)));
        if(page==0){
            button(cfg.getBoolean("hold")?"HOLD ON":"HOLD",10,96,(w-30)/2,()->toggle("hold"));
            button(cfg.getBoolean("reverse")?"CLAMP -":"CLAMP +",20+(w-30)/2,96,(w-30)/2,()->toggle("reverse"));
            int bw=(w-32)/3;
            button("Disconnect",10,h-25,bw,()->{var t=new CompoundTag();t.putBoolean("clear",true);send(t);});
            button("Reset protection",14+bw,h-25,bw,()->{var t=new CompoundTag();t.putBoolean("reset",true);send(t);});
            button("Close",18+2*bw,h-25,bw,this::onClose);
        }else if(page==1){
            int diameter=dialDiameter();
            var dial=addRenderableWidget(new DM300DialWidget(x+8,y+45,diameter,()->DM300Mode.read(cfg.getString("mode")),this::choose));
            setInitialFocus(dial);
            int sx=diameter+18,sw=w-sx-9;
            button("SELECT",sx,h-52,sw,()->{var m=DM300Mode.read(cfg.getString("mode"));choose(DM300Selector.position(m).next(m,1));});
            button("Back",sx,h-28,sw,()->tab(0));
        }else if(page==3){
            button(cfg.getBoolean("hudOff")?"HUD OFF":"HUD ON",10,48,w-20,()->toggle("hudOff"));
            button(cfg.getBoolean("backlightOff")?"LCD BACKLIGHT OFF":"LCD BACKLIGHT ON",10,72,w-20,()->toggle("backlightOff"));
            String[] locations={"Bottom right","Bottom left","Top right","Top left"};
            button("HUD: "+locations[DM300Client.hudPosition(cfg)],10,96,w-20,()->{cfg.putInt("hudPos",DM300Client.hudPosition(cfg));cycle("hudPos",4);});
            button("HUD size: "+(75+25*Math.max(0,Math.min(2,cfg.getInt("hudSize"))))+"%",10,120,w-20,()->cycle("hudSize",3));
            button("Back",10,h-25,w-20,()->tab(0));
        }else{
            int bw=(w-30)/2;
            button(cfg.getBoolean("hudOff")?"HUD OFF":"HUD ON",10,47,bw,()->toggle("hudOff"));
            button(cfg.getBoolean("manual")?"MANUAL RANGE":"AUTO RANGE",20+bw,47,bw,()->toggle("manual"));
            button("Refresh: "+DM300Item.rate(cfg)+" Hz",10,70,w-20,()->{int old=DM300Item.rate(cfg),next=old==2?5:old==5?10:old==10?20:2;cfg.putInt("rate",next);var t=new CompoundTag();t.putInt("rate",next);send(t);rebuildWidgets();});
            tc=field("TC ratio","tc",10,105,(w-30)/2);tp=field("TP ratio","tp",20+bw,105,bw);
            range=field("Range","range",10,144,bw);range.setValue(Double.toString(DM300Item.manualRange(cfg,DM300Mode.read(cfg.getString("mode")))));continuity=field("Continuity","continuity",20+bw,144,bw);continuity.setValue(Double.toString(DM300Item.continuity(cfg)));
            button("Apply",10,h-25,bw,()->{
                try{var t=new CompoundTag();for(var entry:Map.of("tc",tc,"tp",tp,"range",range,"continuity",continuity).entrySet()){
                    double n=Double.parseDouble(entry.getValue().getValue().replace(',','.'));if(!Double.isFinite(n)||n<=0||n>(entry.getKey().equals("continuity")?1000:entry.getKey().equals("range")?1e12:1e6)){error="Invalid setting";return;}t.putDouble(entry.getKey(),n);
                }error="";cfg.merge(t);send(t);tab(0);}catch(NumberFormatException ignored){error="Invalid number";}
            });button("Back",20+bw,h-25,bw,()->tab(0));
        }
    }
    private int dialDiameter(){return Math.max(68,Math.min(h-54,(int)(w*.57)));}
    @Override public boolean keyPressed(int key,int scan,int mods){if(DM300Keys.HELP.matches(key,scan)&&(getFocused()==null||!(getFocused() instanceof EditBox))){minecraft.setScreen(new DM300HelpScreen(this));return true;}return super.keyPressed(key,scan,mods);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){if(!(stack().getItem() instanceof DM300Item))onClose();}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderBackground(g);g.fill(x,y,x+w,y+h,GOLD);g.fill(x+4,y+4,x+w-4,y+h-4,BODY);
        g.drawString(font,title,x+10,y+10,TEXT,false);
        var mode=DM300Mode.read(cfg.getString("mode"));var r=DM300Client.reading(slot,cfg);
        if(page==0){
            g.fill(x+10,y+47,x+w-10,y+91,cfg.getBoolean("backlightOff")?0xff899a78:0xffbbd1a5);
            g.drawString(font,mode.label+" | "+(cfg.getBoolean("hold")?"HOLD":cfg.getBoolean("manual")?"MANUAL":"AUTO"),x+16,y+51,0xff2d4030,false);
            var v=DM300Client.display(r,mode,cfg);g.pose().pushPose();g.pose().translate(x+w-16,y+64,0);g.pose().scale(1.8f,1.8f,1);g.drawString(font,v,-font.width(v),0,0xff27392b,false);g.pose().popPose();
            String status=r.getString("status");if(status.isEmpty())status="Hold instrument to sample";if(mode.activeTest()&&r.getBoolean("valid"))status=String.format(Locale.ROOT,"Test %.4g V / %.4g A",r.getDouble("testV"),r.getDouble("testI"));
            if(mode==DM300Mode.THD&&r.getBoolean("valid"))status="Voltage harmonics H2-H"+r.getInt("harmonics");
            g.drawString(font,status,x+12,y+119,MUTED,false);
            var a=DM300Client.history(slot);int gx=x+12,gy=y+132,gw=w-24,gh=Math.max(12,h-162);
            g.fill(gx,gy,gx+gw,gy+gh,0xff11191d);
            if(a.size()>1){
                double lo=Collections.min(a),hi=Collections.max(a),span=Math.max(1e-9,hi-lo);
                g.drawString(font,String.format(Locale.ROOT,"MIN %.4g | MAX %.4g | AVG %.4g",lo,hi,a.stream().mapToDouble(Double::doubleValue).average().orElse(0)),gx+3,gy+3,MUTED,false);
                for(int j=0;j<a.size();j++){int px=gx+2+j*(gw-4)/(a.size()-1),py=gy+gh-2-(int)((a.get(j)-lo)/span*Math.max(1,gh-16));g.fill(px,py,px+2,py+2,0xff83d9b2);}
            }
        }else if(page==1){
            int sx=x+dialDiameter()+18,sw=x+w-9-sx;
            g.fill(sx,y+47,sx+sw,y+90,0xffb8d1a2);
            g.drawString(font,Component.translatable("ied.dm300.dial.selected"),sx+5,y+52,0xff32442f,false);
            g.drawString(font,font.plainSubstrByWidth(mode.label,sw-10),sx+5,y+66,0xff263729,false);
            var position=DM300Selector.position(mode);
            String count=(position.index(mode)+1)+" / "+position.modes.length;
            g.drawString(font,count,sx+sw-5-font.width(count),y+79,0xff32442f,false);
            int iy=y+98;
            for(var line:font.split(Component.translatable(mode.supported()?(mode==DM300Mode.OFF?"ied.dm300.dial.off":mode.clamp&&mode.probes?"ied.dm300.dial.both":mode.clamp?"ied.dm300.dial.clamp":"ied.dm300.dial.probes"):"ied.dm300.dial.unavailable"),sw-4)){
                if(iy>y+h-74)break;g.drawString(font,line,sx+2,iy,mode.supported()?MUTED:0xffe6ad71,false);iy+=11;
            }
            if(iy+11<y+h-56)g.drawString(font,Component.translatable("ied.dm300.dial.scroll"),sx+2,iy+3,MUTED,false);
        }else if(page==2){
            int bw=(w-30)/2;g.drawString(font,"TC primary / secondary",x+10,y+94,MUTED,false);g.drawString(font,"TP primary / secondary",x+20+bw,y+94,MUTED,false);
            g.drawString(font,"Manual full-scale",x+10,y+133,MUTED,false);g.drawString(font,"Continuity threshold (ohm)",x+20+bw,y+133,MUTED,false);
            g.drawString(font,error.isEmpty()?"Right click cable / red terminal; sneak for COM":error,x+10,y+169,error.isEmpty()?MUTED:0xffff8877,false);
        }
        super.render(g,mx,my,pt);
    }
}
