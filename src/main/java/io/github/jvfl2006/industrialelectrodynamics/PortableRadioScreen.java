package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

/** Handheld channel editor, displayed only on the client. */
final class PortableRadioScreen extends Screen {
    private final InteractionHand hand;
    private EditBox frequency;
    private PortableRadioScreen(InteractionHand hand){
        super(Component.translatable("ied.portable_radio.title"));
        this.hand=hand;
    }
    static void open(InteractionHand hand){
        Minecraft.getInstance().setScreen(new PortableRadioScreen(hand));
    }
    @Override protected void init(){
        int x=width/2,y=height/2;
        frequency=new EditBox(font,x-100,y-19,200,20,Component.translatable("ied.portable_radio.frequency_label"));
        frequency.setMaxLength(48);
        if(minecraft!=null&&minecraft.player!=null)
            frequency.setValue(PortableRadioItem.channel(minecraft.player.getItemInHand(hand)));
        addRenderableWidget(frequency);
        setInitialFocus(frequency);
        addRenderableWidget(Button.builder(Component.translatable("ied.portable_radio.save"),
            b->submit(0)).bounds(x-100,y+9,200,20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.portable_radio.enable"),
            b->submit(1)).bounds(x-100,y+34,96,20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.portable_radio.disable"),
            b->submit(2)).bounds(x+4,y+34,96,20).build());
    }
    private void submit(int action){
        String channel=PortableRadioRules.normalize(frequency.getValue());
        if(!PortableRadioRules.valid(channel)){
            frequency.setTextColor(0xffff5555);
            return;
        }
        PortableRadioNetwork.send(hand,channel,action);
        onClose();
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        renderBackground(graphics);
        graphics.drawCenteredString(font,title,width/2,height/2-59,0xfff0d38a);
        graphics.drawCenteredString(font,Component.translatable("ied.portable_radio.frequency_label"),width/2,height/2-32,0xffd3dce6);
        graphics.drawCenteredString(font,Component.translatable("ied.portable_radio.help"),width/2,height/2+68,0xffabb5c4);
        super.render(graphics,mouseX,mouseY,partial);
    }
    @Override public boolean isPauseScreen(){return false;}
}
