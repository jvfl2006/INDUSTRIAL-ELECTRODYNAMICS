package io.github.jvfl2006.industrialelectrodynamics;

/** Game equipment envelopes; dimensions in occupied Minecraft cells. */
enum ConverterKind {
    RECTIFIER_SINGLE("rectifier_single_phase",2,1,100,false),
    RECTIFIER_THREE("rectifier_three_phase",3,2,160,false),
    INVERTER_SINGLE("inverter_single_phase",2,1,100,true),
    INVERTER_THREE("inverter_three_phase",4,2,160,true),
    MV_RECTIFIER_3K3("mv_rectifier_3k3",Mode.RECTIFY,3,3300,6000,500000,120),
    MV_INVERTER_3K3("mv_inverter_3k3",Mode.INVERT,3,3300,6000,500000,120),
    MV_FREQUENCY_3K3("mv_frequency_3k3",Mode.FREQUENCY,3,3300,6000,500000,120),
    MV_RECTIFIER_6K6("mv_rectifier_6k6",Mode.RECTIFY,3,6600,12000,2000000,250),
    MV_INVERTER_6K6("mv_inverter_6k6",Mode.INVERT,3,6600,12000,2000000,250),
    MV_FREQUENCY_6K6("mv_frequency_6k6",Mode.FREQUENCY,3,6600,12000,2000000,250),
    MV_RECTIFIER_13K8("mv_rectifier_13k8",Mode.RECTIFY,3,13800,25000,10000000,650),
    MV_INVERTER_13K8("mv_inverter_13k8",Mode.INVERT,3,13800,25000,10000000,650),
    MV_FREQUENCY_13K8("mv_frequency_13k8",Mode.FREQUENCY,3,13800,25000,10000000,650),
    MV_RECTIFIER_34K5("mv_rectifier_34k5",Mode.RECTIFY,3,34500,60000,30000000,1000),
    MV_INVERTER_34K5("mv_inverter_34k5",Mode.INVERT,3,34500,60000,30000000,1000),
    MV_FREQUENCY_34K5("mv_frequency_34k5",Mode.FREQUENCY,3,34500,60000,30000000,1000),
    MV_RECTIFIER_12_3K3("mv_rectifier_12_3k3",Mode.RECTIFY,3,3300,6000,500000,120),
    MV_RECTIFIER_12_6K6("mv_rectifier_12_6k6",Mode.RECTIFY,3,6600,12000,2000000,250),
    MV_RECTIFIER_12_13K8("mv_rectifier_12_13k8",Mode.RECTIFY,3,13800,25000,10000000,650),
    MV_RECTIFIER_12_34K5("mv_rectifier_12_34k5",Mode.RECTIFY,3,34500,60000,30000000,1000),
    FREQUENCY_SINGLE_BT("frequency_converter_single",Mode.FREQUENCY,1,1000,1600,50000,100),
    FREQUENCY_THREE_BT("frequency_converter_three",Mode.FREQUENCY,3,1000,1800,200000,160),
    // Fictional laboratory progression: reuse existing gameplay power budgets,
    // not a new physical equipment design or a power scaling rule.
    LAB_EXTENDED_RECTIFIER_SINGLE("lab_extended_rectifier_single",Mode.RECTIFY,1,69000,100000,50000,100),
    LAB_EXTENDED_INVERTER_SINGLE("lab_extended_inverter_single",Mode.INVERT,1,69000,100000,50000,100),
    LAB_EXTENDED_FREQUENCY_SINGLE("lab_extended_frequency_single",Mode.FREQUENCY,1,69000,100000,50000,100),
    LAB_EXTENDED_RECTIFIER_THREE("lab_extended_rectifier_three",Mode.RECTIFY,3,69000,100000,200000,160),
    LAB_EXTENDED_INVERTER_THREE("lab_extended_inverter_three",Mode.INVERT,3,69000,100000,200000,160),
    LAB_EXTENDED_FREQUENCY_THREE("lab_extended_frequency_three",Mode.FREQUENCY,3,69000,100000,200000,160);
    enum Mode { LEGACY, RECTIFY, INVERT, FREQUENCY }
    final String id;final int ac,width;final double amps;final boolean inverter;
    final Mode mode;final int phases;final double acRating,dcRating,watts;
    ConverterKind(String id,int ac,int width,double amps,boolean inverter){this.id=id;this.ac=ac;this.width=width;this.amps=amps;this.inverter=inverter;mode=Mode.LEGACY;phases=ac==2?1:3;acRating=1000;dcRating=0;watts=0;}
    ConverterKind(String id,Mode mode,int phases,double acRating,double dcRating,double watts,double amps){
        this.id=id;this.mode=mode;this.phases=phases;this.acRating=acRating;this.dcRating=dcRating;this.watts=watts;this.amps=amps;
        inverter=mode!=Mode.RECTIFY;ac=inverter?phases+1:phases==1?2:3;width=1;
    }
    boolean advanced(){return mode!=Mode.LEGACY;}
    boolean extendedLab(){return name().startsWith("LAB_EXTENDED_");}
    boolean twelvePulse(){return name().startsWith("MV_RECTIFIER_12_");}
    double secondaryRating(){return twelvePulse()?acRating/2:acRating;}
    int inputCount(){return twelvePulse()?6:mode==Mode.INVERT?2:phases==1?2:3;}
    int outputCount(){return mode==Mode.RECTIFY?2:phases+1;}
    int terminals(){return advanced()?inputCount()+outputCount():ac+2;}
    int cells(){return width*2;}
}
