package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Actual client settings; unimplemented server controls are deliberately not exposed. */
final class IedSettingsScreen extends Screen {
    private final Screen parent;
    private IedClientSettings.LocaleChoice locale;
    private IedClientSettings.Education education;
    private boolean saveFailed,arcs,sparks,effects,priority,cinematic;
    private int gain;
    IedSettingsScreen(Screen parent){super(Component.translatable("ied.settings.title"));this.parent=parent;locale=IedClientSettings.locale();education=IedClientSettings.education();arcs=IedClientSettings.arcs();sparks=IedClientSettings.sparks();gain=IedClientSettings.volume();priority=IedClientSettings.arcPriority();cinematic=IedClientSettings.cinematicArcs();}
    private Component t(String key){return Component.translatable("ied.settings."+key);}
    private Component languageLabel(){return Component.translatable("ied.settings.language_value",t("language."+locale.name().toLowerCase(java.util.Locale.ROOT)));}
    private Component educationLabel(){return Component.translatable("ied.settings.education_value",t("education."+education.name().toLowerCase(java.util.Locale.ROOT)));}
    @Override protected void init(){
        int w=Math.min(330,width-16),x=(width-w)/2,y=Math.max(28,height/2-(effects?84:65));
        if(effects){
            addRenderableWidget(Button.builder(toggle("arcs",arcs),b->{arcs=!arcs;b.setMessage(toggle("arcs",arcs));}).bounds(x,y,w,20).build());
            addRenderableWidget(Button.builder(toggle("sparks",sparks),b->{sparks=!sparks;b.setMessage(toggle("sparks",sparks));}).bounds(x,y+24,w,20).build());
            addRenderableWidget(Button.builder(volumeLabel(),b->{gain=(gain+25)%125;b.setMessage(volumeLabel());}).bounds(x,y+48,w,20).build());
            addRenderableWidget(Button.builder(toggle("arc_priority",priority),b->{priority=!priority;b.setMessage(toggle("arc_priority",priority));}).bounds(x,y+72,w,20).build());
            addRenderableWidget(Button.builder(toggle("cinematic_arcs",cinematic),b->{cinematic=!cinematic;b.setMessage(toggle("cinematic_arcs",cinematic));}).bounds(x,y+96,w,20).build());
            addRenderableWidget(Button.builder(t("back"),b->{effects=false;clearWidgets();init();}).bounds(x,y+120,w,20).build());return;
        }
        addRenderableWidget(Button.builder(languageLabel(),b->{var all=IedClientSettings.LocaleChoice.values();locale=all[(locale.ordinal()+1)%all.length];b.setMessage(languageLabel());}).bounds(x,y,w,20).build());
        addRenderableWidget(Button.builder(educationLabel(),b->{var all=IedClientSettings.Education.values();education=all[(education.ordinal()+1)%all.length];b.setMessage(educationLabel());}).bounds(x,y+24,w,20).build());
        addRenderableWidget(Button.builder(t("defaults"),b->{locale=IedClientSettings.LocaleChoice.MINECRAFT;education=IedClientSettings.Education.BASIC;arcs=sparks=priority=cinematic=true;gain=100;clearWidgets();init();}).bounds(x,y+48,w,20).build());
        int half=(w-4)/2;
        addRenderableWidget(Button.builder(t("apply"),b->{if(IedClientSettings.apply(locale,education,arcs,sparks,gain,priority,cinematic))onClose();else saveFailed=true;}).bounds(x,y+76,half,20).build());
        addRenderableWidget(Button.builder(t("cancel"),b->onClose()).bounds(x+half+4,y+76,w-half-4,20).build());
        addRenderableWidget(Button.builder(t("effects"),b->{effects=true;clearWidgets();init();}).bounds(x,y+100,w,20).build());
    }
    private Component toggle(String key,boolean on){return Component.translatable("ied.settings."+key,t(on?"on":"off"));}
    private Component volumeLabel(){return Component.translatable("ied.settings.volume",gain);}
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        renderBackground(g);int w=Math.min(346,width-8),x=(width-w)/2,y=Math.max(28,height/2-(effects?84:65));
        g.fill(x,y-25,x+w,Math.min(height-3,y+(effects?174:151)),0xff20282d);
        g.fill(x,y-25,x+w,y-22,0xffd4ba77);
        g.drawCenteredString(font,effects?t("effects"):title,width/2,y-16,0xfff1d28b);
        if(y+(effects?156:133)<height)g.drawCenteredString(font,t(saveFailed?"save_error":"client_only"),width/2,y+(effects?151:127),saveFailed?0xffff7777:0xffb8cbd2);
        super.render(g,mx,my,dt);
    }
}
