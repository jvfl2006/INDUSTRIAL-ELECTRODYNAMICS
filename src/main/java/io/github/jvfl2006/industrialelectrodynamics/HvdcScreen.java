package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.Locale;
/** Nine operational pages; module placement coordinates are relative to controller facing. */
final class HvdcScreen extends Screen {
    private static final String[] TABS={"Summary","AC","DC","Valves","Cooling","Filters","Protection","Control","Ledger"};
    private static final int[] TAB_COLORS={0xff9cdeb1,0xff80c3e8,0xffe3c478,0xffb6a8ed,0xff9bd5de,0xff9eaaff,0xffff9985,0xffc3a5ff,0xff8fd6af};
    private final BlockPos pos;private CompoundTag data;private int page,ticks;private EditBox ac,dc,hz;private boolean direction;private int valveIndex;
    static void receive(LabNetwork.Panel m){var mc=Minecraft.getInstance();if(mc.screen instanceof HvdcScreen s&&s.pos.equals(m.pos()))s.data=m.data();else if(m.open())mc.setScreen(new HvdcScreen(m.pos(),m.data()));}
    private HvdcScreen(BlockPos p,CompoundTag d){super(Component.literal("HVDC / VSC averaged station"));pos=p;data=d;direction=d.getBoolean("acToDc");}
    private Button button(String s,int x,int y,int w,Runnable r){return addRenderableWidget(Button.builder(Component.literal(s),b->r.run()).bounds(x,y,w,20).build());}
    @Override protected void init(){int x=width/2-168,y=height/2-114;
        for(int j=0;j<TABS.length;j++){final int k=j;button(TABS[j],x+(j%5)*67,y+(j/5)*22,66,()->{page=k;rebuildWidgets();});}
        if(page==7){ac=field(x+10,y+77,data.getDouble("acTarget"));dc=field(x+122,y+77,data.getDouble("dcTarget"));hz=field(x+234,y+77,data.getDouble("hz"));button(direction?"AC -> DC":"DC -> AC",x+10,y+105,105,()->{direction=!direction;rebuildWidgets();});button("Enable / apply",x+122,y+105,105,()->send("apply")).active=data.getBoolean("editable");button("Stop",x+234,y+105,92,()->send("stop")).active=data.getBoolean("editable");}
        if(page==3){button("Previous valve",x+8,y+166,110,()->valveIndex=Math.floorMod(valveIndex-1,Math.max(1,data.getInt("valves"))));button("Next valve",x+122,y+166,105,()->valveIndex=(valveIndex+1)%Math.max(1,data.getInt("valves")));button("Replace",x+232,y+166,95,()->{var n=new CompoundTag();n.putInt("replaceValve",valveIndex);LabNetwork.request(pos,true,n);}).active=data.getBoolean("editable");}if(page==5)button("Change compensation",x+8,y+170,150,()->{var n=new CompoundTag();n.putInt("compensation",data.getInt("compensation")==1?-1:data.getInt("compensation")+1);LabNetwork.request(pos,true,n);});
        if(page==6)button("Reset fault",x+10,y+170,110,()->send("reset"));
    }
    private EditBox field(int x,int y,double v){var b=new EditBox(font,x,y,102,20,Component.literal("Setpoint"));b.setValue(Double.toString(v));addRenderableWidget(b);return b;}
    private void send(String command){var n=new CompoundTag();if(command.equals("apply")){try{n.putDouble("acTarget",Double.parseDouble(ac.getValue()));n.putDouble("dcTarget",Double.parseDouble(dc.getValue()));n.putDouble("hz",Double.parseDouble(hz.getValue()));}catch(NumberFormatException e){return;}n.putBoolean("enabled",true);n.putBoolean("acToDc",direction);}else n.putBoolean(command,true);LabNetwork.request(pos,true,n);}
    @Override public void tick(){if(++ticks%10==0)LabNetwork.request(pos,false,new CompoundTag());}
    @Override public boolean isPauseScreen(){return false;}
    private String v(String k,String unit){return data.contains(k,99)?EngineeringDisplay.quantity(data.getDouble(k),unit):"-- "+unit;}
    private String sample(String k,String unit){return data.getBoolean("numericalSuspended")?"-- "+unit:v(k,unit);}
    @Override public void render(GuiGraphics g,int mx,int my,float pt){renderBackground(g);int x=width/2-168,y=height/2-114;g.fill(x-4,y-18,x+340,y+118+102,0xff171e28);g.drawString(font,title,x,y-14,0xffcde9ff,false);super.render(g,mx,my,pt);
        for(int j=0;j<TABS.length;j++){int xx=x+(j%5)*67,yy=y+(j/5)*22;g.fill(xx,yy+20,xx+66,yy+22,j==page?TAB_COLORS[j]:0xff465358);}
        String[] lines=switch(page){
        case 0->new String[]{data.getString("device"),(data.getBoolean("numericalSuspended")?"SOLVER SUSPENDED":data.getString("status"))+" | "+(data.getBoolean("formed")?"FORMED":"ASSEMBLE MODULES"),"AC nominal "+v("acRating","V L-L"),"DC nominal "+v("dcRating","V pole-pole"),"Rated power "+v("watts","W"),"Transfer "+sample("outputW","W")};
        case 1->new String[]{"Three wire AC interface","AC space-vector magnitude: "+sample("acV","V"),"Peak sampled current: "+sample("acI","A"),"Output frequency target: "+v("hz","Hz"),"3 isolated transformers x=2,4,6; z=1, y=0","Internal valve AC "+sample("valveAcV","V"),"No implied neutral or protective earth"};
        case 2->new String[]{"DC differential terminal voltage "+sample("dcV","V"),"Sampled current "+sample("dcI","A"),"Stored energy "+v("storedJ","J"),"Capacity "+v("capacityJ","J"),"Internal valve DC "+sample("valveDcV","V"),"Pole-to-earth potential depends on external grounding"};
        case 3->{var modules=data.getList("valveHistory",10);var m=modules.size()>valveIndex?modules.getCompound(valveIndex):new CompoundTag();yield new String[]{"Six valve arms; "+data.getInt("tiers")+" tiers per arm","Valve "+(valveIndex+1)+"/"+data.getInt("valves")+" | arm "+(valveIndex/Math.max(1,data.getInt("tiers"))+1),String.format(Locale.ROOT,"Temperature %.2f C / damage %.2f%%",m.getDouble("temperature"),100*m.getDouble("damage")),"Rows z=2,4; columns x=2,4,6; y=0..tiers-1","Capacitors x=8, z=2,3,4; same height","Failed valves "+data.getInt("failedValves")};}
        case 4->new String[]{"Cooling skids "+data.getInt("coolers"),"x=1 .. "+data.getInt("coolers")+", z=6, y=0","Coolant "+v("temperature","C"),"Hottest valve "+v("valveMaxT","C"),"Thermal trip 105 C coolant / 125 C valve"};
        case 5->new String[]{"AC bay x=2, filter x=3; z=0, y=0","DC bay x=6, reactor x=7; z=0, y=0","Compensation: "+(data.getInt("compensation")==1?"CAPACITIVE":data.getInt("compensation")==-1?"INDUCTIVE":"OFF"),"Estimated nominal vars "+v("estimatedVar","var"),"Bank energy "+v("reactiveEnergy","J")+" / loss "+v("reactiveLoss","J"),"Passive shunt bank; external harmonic filters still needed"};
        case 6->new String[]{"Fault: "+data.getString("fault"),"Current rating "+v("amps","A"),"Overvoltage, polarity and temperature interlocks","Stop and discharge before reversing"};
        case 7->new String[]{"AC target V L-L       DC target V p-p      Hz"};
        default->new String[]{"Input energy "+v("inputJ","J"),"Output energy "+v("outputJ","J"),"Dissipated "+v("lossJ","J"),"Unresolved "+v("unresolvedJ","J"),"Stored "+v("storedJ","J"),"Interface stored "+v("interfaceEnergy","J")+" / copper loss "+v("interfaceLoss","J"),"Valve ledger excludes passive interface branches"};
        };int ty=y+52;for(String l:lines){g.drawString(font,font.plainSubstrByWidth(l,320),x+8,ty,0xffe4eaf1,false);ty+=15;}
    }
}
