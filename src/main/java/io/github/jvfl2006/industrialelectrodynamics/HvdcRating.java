package io.github.jvfl2006.industrialelectrodynamics;
/** Gameplay station classes, DC rating is pole-to-pole. No midpoint ground is implied. */
enum HvdcRating {
    HV69("hvdc_station_69kv",69000,200000,100e6,1000,2,2),
    HV138("hvdc_station_138kv",138000,400000,300e6,1800,3,3),
    HV230("hvdc_station_230kv",230000,640000,600e6,2000,5,4),
    HV500("hvdc_station_500kv",500000,1000000,2000e6,3000,8,6);
    final String id;final double ac,dc,watts,amps;final int tiers,coolers;
    HvdcRating(String id,double ac,double dc,double watts,double amps,int tiers,int coolers){
        this.id=id;this.ac=ac;this.dc=dc;this.watts=watts;this.amps=amps;this.tiers=tiers;this.coolers=coolers;
    }
    int valves(){return 6*tiers;}
    int capacitors(){return 3*tiers;}
    double capacity(){return watts*.25;}
}
