package io.github.jvfl2006.industrialelectrodynamics;

/** Game equipment envelopes; dimensions in occupied Minecraft cells. */
enum ConverterKind {
    RECTIFIER_SINGLE("rectifier_single_phase",2,1,100),
    RECTIFIER_THREE("rectifier_three_phase",3,2,160);
    final String id;final int ac,width;final double amps;
    ConverterKind(String id,int ac,int width,double amps){this.id=id;this.ac=ac;this.width=width;this.amps=amps;}
    int terminals(){return ac+2;}
    int cells(){return width*2;}
}
