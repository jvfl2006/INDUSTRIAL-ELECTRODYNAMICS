package io.github.jvfl2006.industrialelectrodynamics;
/** Nominal GAME ratings, not engineering specifications. One pole per device. */
public enum GridKind {
 BUS("hv_busbar",0.00015,1800,145000,2,false,false),
 BUS_AL("hv_aluminium_busbar",0.00025,2200,245000,2,false,false),
 BUSHING("hv_bushing",0.0004,1200,245000,2,false,false),
 ANCHOR("hv_anchor",0.0002,1200,245000,2,false,false),
 SUSPENSION("hv_suspension",0.0002,1200,245000,2,false,false),
 POST("hv_post_insulator",0.0002,1200,145000,2,false,false),
 BREAKER("hv_breaker",0.001,800,145000,2,true,false),
 DISCONNECT("hv_disconnector",0.0003,1000,145000,2,true,true),
 EARTH_SWITCH("hv_earth_switch",0.004,1200,145000,2,true,true),
 ARRESTER("hv_arrester",0.2,500,145000,2,false,false),
 GROUND("hv_ground_rod",2,500,145000,1,false,false),
 CT("hv_current_transformer",0.001,800,145000,4,false,false),
 PT("hv_voltage_transformer",0.2,10,145000,4,false,false),
 RELAY("hv_overcurrent_relay",0.001,800,145000,2,true,false),
 BUS_JUNCTION("hv_busbar_junction",0.00018,1800,145000,4,false,false),
 MESH("earth_mesh",0.003,1800,36000,4,false,false),
 BUSHING_MV("mv_bushing",0.0005,600,36000,2,false,false),
 BUSHING_EHV("ehv_bushing",0.00025,2400,550000,2,false,false),
 POST_EHV("ehv_post_insulator",0.00018,2400,550000,2,false,false),
 ANCHOR_EHV("ehv_anchor",0.00018,2400,550000,2,false,false),
 BREAKER_EHV("ehv_breaker",0.0006,2400,550000,2,true,false),
 DISCONNECT_EHV("ehv_disconnector",0.0002,2400,550000,2,true,true),
 PILOT("hv_pilot_relay",0.5,20,36000,2,true,false),
 FUSE("industrial_fuse",0.002,100,1000,2,false,false),
 IED_TERMINAL("ied_terminal",0.0002,600,36000,2,false,false),
 IED_JUNCTION("ied_junction",0.0002,600,36000,4,false,false);
 public final String id;public final double resistance,rating,voltage;public final int terminals;public final boolean switching,airSwitch;
 GridKind(String id,double r,double i,double v,int n,boolean sw,boolean air){this.id=id;resistance=r;rating=i;voltage=v;terminals=n;switching=sw;airSwitch=air;}
 public boolean bus(){return this==BUS||this==BUS_AL||this==BUS_JUNCTION;}
 public boolean junction(){return this==BUS_JUNCTION||this==MESH||this==IED_JUNCTION;}
 public boolean compactConnector(){return this==IED_TERMINAL||this==IED_JUNCTION;}
 public boolean exposed(){return compactConnector()||bus()||this==ANCHOR||this==POST||this==SUSPENSION||this==BUSHING||this==BUSHING_MV||this==BUSHING_EHV||this==POST_EHV||this==ANCHOR_EHV||airSwitch;}
 public boolean breaker(){return this==BREAKER||this==BREAKER_EHV;}
 public boolean pilot(){return this==PILOT;}
 public boolean protection(){return breaker()||this==RELAY||pilot();}
}
