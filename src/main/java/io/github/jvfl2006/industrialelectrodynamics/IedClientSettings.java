package io.github.jvfl2006.industrialelectrodynamics;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;
import java.nio.file.*;
import java.util.*;

 /** Client presentation only; never changes server or world physics. */
final class IedClientSettings {
    enum LocaleChoice { MINECRAFT, PT_BR, EN_US }
    enum Education { BASIC, FULL, ADVANCED }
    static final KeyMapping SETTINGS=new KeyMapping("key.ied.settings",GLFW.GLFW_KEY_F8,"key.categories.ied");
    static final KeyMapping GUIDE=new KeyMapping("key.ied.guide",GLFW.GLFW_KEY_F9,"key.categories.ied");
    private static LocaleChoice locale=LocaleChoice.MINECRAFT;
    private static Education education=Education.BASIC;
    private static boolean loaded;
    private static boolean arcs=true, sparks=true, arcPriority=true, cinematicArcs=true;
    private static int volume=100;
    private static Overlay installed;
    private static String hovered;
    private static Screen hoverScreen;
    private static long hoverTime;
    private IedClientSettings(){}
    static void register(){
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            ()->new ConfigScreenHandler.ConfigScreenFactory((mc,parent)->new IedSettingsScreen(parent)));
    }
    static LocaleChoice locale(){load();return locale;}
    static Education education(){load();return education;}
    static boolean arcs(){load();return arcs;}
    static boolean sparks(){load();return sparks;}
    static boolean cinematicArcs(){load();return cinematicArcs;}
    static boolean arcPriority(){load();return arcPriority;}
    static int volume(){load();return volume;}
    static float audioGain(){return volume()/100f;}
    static String localeCode(){return switch(locale()){case PT_BR->"pt_br";case EN_US->"en_us";default->Minecraft.getInstance().getLanguageManager().getSelected();};}
    private static Path path(){return FMLPaths.CONFIGDIR.get().resolve("ied-client-presentation.properties");}
    private static <E extends Enum<E>> E parse(Class<E> type,String value,E fallback){
        try{return Enum.valueOf(type,value);}catch(IllegalArgumentException|NullPointerException ex){return fallback;}
    }
    private static void load(){
        if(loaded)return;
        loaded=true;
        var data=new Properties();
        if(!Files.isRegularFile(path()))return;
        try(var in=Files.newInputStream(path())){data.load(in);
            locale=parse(LocaleChoice.class,data.getProperty("language"),LocaleChoice.MINECRAFT);
            education=parse(Education.class,data.getProperty("education"),Education.BASIC);
            arcs=!"false".equalsIgnoreCase(data.getProperty("arcs"));sparks=!"false".equalsIgnoreCase(data.getProperty("sparks"));arcPriority=!"false".equalsIgnoreCase(data.getProperty("arcPriority"));cinematicArcs=!"false".equalsIgnoreCase(data.getProperty("cinematicArcs"));
            try{volume=Math.max(0,Math.min(100,Integer.parseInt(data.getProperty("volume","100"))));}catch(NumberFormatException ignored){volume=100;}
        }catch(Exception ex){LogUtils.getLogger().warn("Unable to load IED presentation preferences",ex);}
    }
    static boolean apply(LocaleChoice next,Education detail){
        return apply(next,detail,arcs(),sparks(),volume());
    }
    static boolean apply(LocaleChoice next,Education detail,boolean showArcs,boolean showSparks,int gain){return apply(next,detail,showArcs,showSparks,gain,arcPriority());}
    static boolean apply(LocaleChoice next,Education detail,boolean showArcs,boolean showSparks,int gain,boolean priority){return apply(next,detail,showArcs,showSparks,gain,priority,cinematicArcs());}
    static boolean apply(LocaleChoice next,Education detail,boolean showArcs,boolean showSparks,int gain,boolean priority,boolean cinematic){
        load();gain=Math.max(0,Math.min(100,gain));var data=new Properties();data.setProperty("language",next.name());data.setProperty("education",detail.name());
        data.setProperty("arcs",Boolean.toString(showArcs));data.setProperty("sparks",Boolean.toString(showSparks));data.setProperty("volume",Integer.toString(gain));data.setProperty("arcPriority",Boolean.toString(priority));data.setProperty("cinematicArcs",Boolean.toString(cinematic));
        Path temp=null;
        try{
            Files.createDirectories(path().getParent());
            temp=Files.createTempFile(path().getParent(),"ied-presentation-",".tmp");
            try(var out=Files.newOutputStream(temp)){data.store(out,"Industrial Electrodynamics client presentation");}
            try{Files.move(temp,path(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(temp,path(),StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ex){LogUtils.getLogger().warn("Unable to save IED presentation preferences",ex);if(temp!=null)try{Files.deleteIfExists(temp);}catch(Exception ignored){}return false;}
        locale=next;education=detail;arcs=showArcs;sparks=showSparks;volume=gain;arcPriority=priority;cinematicArcs=cinematic;refresh(true);return true;
    }
    static void reloadForFixture(){loaded=false;locale=LocaleChoice.MINECRAFT;education=Education.BASIC;arcs=sparks=arcPriority=cinematicArcs=true;volume=100;load();refresh(true);}
    private static void readLocale(Map<String,String> map,String code){
        var resources=Minecraft.getInstance().getResourceManager().getResourceStack(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"lang/"+code+".json"));
        for(var resource:resources)try(var reader=resource.openAsReader()){
            var object=JsonParser.parseReader(reader).getAsJsonObject();
            for(var e:object.entrySet())if(e.getValue().isJsonPrimitive()&&e.getValue().getAsJsonPrimitive().isString()&&owned(e.getKey()))
                map.put(e.getKey(),e.getValue().getAsString());
        }catch(Exception ex){LogUtils.getLogger().warn("Unable to read IED locale "+code,ex);}
    }
    private static boolean owned(String key){
        return key.startsWith("ied.")||key.startsWith("key.ied.")||key.equals("key.categories.ied")||
            key.startsWith("item.industrialelectrodynamics.")||key.startsWith("block.industrialelectrodynamics.")||
            key.startsWith("itemGroup.industrialelectrodynamics.")||key.startsWith("entity.industrialelectrodynamics.")||
            key.startsWith("subtitle.industrialelectrodynamics.")||key.startsWith("subtitles.industrialelectrodynamics.");
    }
    static void refresh(boolean forced){
        load();Language current=Language.getInstance();
        if(!forced&&current==installed)return;
        if(locale==LocaleChoice.MINECRAFT){if(current==installed&&installed!=null)Language.inject(installed.delegate);installed=null;return;}
        Language original=current==installed&&installed!=null?installed.delegate:current;
        var map=new HashMap<String,String>();readLocale(map,"en_us");if(locale==LocaleChoice.PT_BR)readLocale(map,"pt_br");
        if(map.isEmpty())return;
        installed=new Overlay(original,Map.copyOf(map));Language.inject(installed);
    }
    private static final class Overlay extends Language {
        private final Language delegate;private final Map<String,String> strings;
        Overlay(Language delegate,Map<String,String> strings){this.delegate=delegate;this.strings=strings;}
        @Override public String getOrDefault(String key,String fallback){return strings.getOrDefault(key,delegate.getOrDefault(key,fallback));}
        @Override public boolean has(String key){return strings.containsKey(key)||delegate.has(key);}
        @Override public boolean isDefaultRightToLeft(){return delegate.isDefaultRightToLeft();}
        @Override public FormattedCharSequence getVisualOrder(FormattedText text){return delegate.getVisualOrder(text);}
    }
    static void noteGuide(String id){hovered=id;hoverScreen=Minecraft.getInstance().screen;hoverTime=System.nanoTime();}
    @Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(SETTINGS);e.register(GUIDE);}
    }
    @Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
            if(e.phase!=TickEvent.Phase.END)return;
            if(locale()!=LocaleChoice.MINECRAFT&&Language.getInstance()!=installed)refresh(false);
            while(SETTINGS.consumeClick()){var mc=Minecraft.getInstance();if(!(mc.screen instanceof IedSettingsScreen))mc.setScreen(new IedSettingsScreen(mc.screen));}
        }
        @SubscribeEvent public static void screenKey(ScreenEvent.KeyPressed.Pre e){
            var mc=Minecraft.getInstance();
            if(SETTINGS.matches(e.getKeyCode(),e.getScanCode())&&!(e.getScreen() instanceof IedSettingsScreen)){
                e.setCanceled(true);mc.setScreen(new IedSettingsScreen(e.getScreen()));return;
            }
            if(GUIDE.matches(e.getKeyCode(),e.getScanCode())&&e.getScreen()==hoverScreen&&hovered!=null&&System.nanoTime()-hoverTime<300_000_000L&&EducationGuide.key(hovered)!=null){
                e.setCanceled(true);mc.setScreen(new EquipmentGuideScreen(e.getScreen(),hovered));
            }
        }
    }
}
