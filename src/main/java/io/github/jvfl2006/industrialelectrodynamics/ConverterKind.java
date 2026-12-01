package io.github.jvfl2006.industrialelectrodynamics;

/** Game equipment envelopes; dimensions in occupied Minecraft cells. */
enum ConverterKind {
    RECTIFIER_SINGLE("rectifier_single_phase",2,1,100,false),
    RECTIFIER_THREE("rectifier_three_phase",3,2,160,false),
    INVERTER_SINGLE("inverter_single_phase",2,1,100,true),
    INVERTER_THREE("inverter_three_phase",4,2,160,true);
    final String id;final int ac,width;final double amps;final boolean inverter;
    ConverterKind(String id,int ac,int width,double amps,boolean inverter){this.id=id;this.ac=ac;this.width=width;this.amps=amps;this.inverter=inverter;}
    int terminals(){return ac+2;}
    int cells(){return width*2;}
}
