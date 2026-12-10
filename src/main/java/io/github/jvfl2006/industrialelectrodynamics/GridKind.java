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
 BUSHING_MV("mv_bushing",0.0005,600,36000,2,false,false,BUSHING),
 BUSHING_EHV("ehv_bushing",0.00025,2400,550000,2,false,false,BUSHING),
 POST_EHV("ehv_post_insulator",0.00018,2400,550000,2,false,false,POST),
 ANCHOR_EHV("ehv_anchor",0.00018,2400,550000,2,false,false,ANCHOR),
 BREAKER_EHV("ehv_breaker",0.0006,2400,550000,2,true,false,BREAKER),
 DISCONNECT_EHV("ehv_disconnector",0.0002,2400,550000,2,true,true,DISCONNECT),
 PILOT("hv_pilot_relay",0.5,20,36000,2,true,false),
 FUSE("industrial_fuse",0.002,100,1000,2,false,false),
 IED_TERMINAL("ied_terminal",0.0002,600,36000,2,false,false),
 IED_JUNCTION("ied_junction",0.0002,600,36000,4,false,false),
 BREAKER_36("mv_breaker",0.0015,630,36000,2,true,false,BREAKER),
 BREAKER_245("hv245_breaker",0.0008,1600,245000,2,true,false,BREAKER),
 DISCONNECT_36("mv_disconnector",0.0006,630,36000,2,true,true,DISCONNECT),
 DISCONNECT_245("hv245_disconnector",0.00025,1600,245000,2,true,true,DISCONNECT),
 EARTH_SWITCH_36("mv_earth_switch",0.005,630,36000,2,true,true,EARTH_SWITCH),
 EARTH_SWITCH_245("hv245_earth_switch",0.003,1600,245000,2,true,true,EARTH_SWITCH),
 EARTH_SWITCH_550("ehv_earth_switch",0.002,2400,550000,2,true,true,EARTH_SWITCH),
 CT_36("mv_current_transformer",0.002,400,36000,4,false,false,CT),
 CT_245("hv245_current_transformer",0.0008,1600,245000,4,false,false,CT),
 CT_550("ehv_current_transformer",0.0006,2400,550000,4,false,false,CT),
 PT_36("mv_voltage_transformer",0.2,10,36000,4,false,false,PT),
 PT_245("hv245_voltage_transformer",0.2,10,245000,4,false,false,PT),
 PT_550("ehv_voltage_transformer",0.2,10,550000,4,false,false,PT),
 ARRESTER_36("mv_arrester",0.3,250,36000,2,false,false,ARRESTER),
 ARRESTER_245("hv245_arrester",0.18,750,245000,2,false,false,ARRESTER),
 ARRESTER_550("ehv_arrester",0.15,1000,550000,2,false,false,ARRESTER),
 BUSHING_145("hv145_bushing",0.00045,800,145000,2,false,false,BUSHING),
 POST_36("mv_post_insulator",0.0004,600,36000,2,false,false,POST),
 POST_245("hv245_post_insulator",0.00019,1600,245000,2,false,false,POST),
 SUSPENSION_36("mv_suspension",0.0004,600,36000,2,false,false,SUSPENSION),
 SUSPENSION_145("hv145_suspension",0.0003,800,145000,2,false,false,SUSPENSION),
 SUSPENSION_550("ehv_suspension",0.00018,2400,550000,2,false,false,SUSPENSION),
 ANCHOR_36("mv_anchor",0.0004,600,36000,2,false,false,ANCHOR),
 ANCHOR_145("hv145_anchor",0.0003,800,145000,2,false,false,ANCHOR),
 WIRE_TERMINAL("ied_wire_terminal",0.0002,600,36000,2,false,false),
 WIRE_RELAY("ied_wire_relay",0.0002,600,36000,4,false,false),
 // Fictional enclosed distribution parts for the extended game laboratory.
 // Reuse the existing connector envelope; no new source or power capacity.
 LAB_EXTENDED_TERMINAL("lab_extended_terminal",0.0002,600,145000,2,false,false,IED_TERMINAL),
 LAB_EXTENDED_JUNCTION("lab_extended_junction",0.0002,600,145000,4,false,false,IED_JUNCTION),
 UHV_DIVIDER("uhv_voltage_divider",1e9,1,1_200_000,3,false,false),
 DISCONNECT_UHV("uhv_disconnector",DISCONNECT_EHV.resistance,DISCONNECT_EHV.rating,1_200_000,2,true,true,DISCONNECT),
 CLASS_BREAKER_LV("lv_breaker",0.0006,630,ElectricalClass.LV,2,true,false,BREAKER),
 CLASS_BREAKER_UHV("uhv_breaker",0.0006,2400,ElectricalClass.UHV,2,true,false,BREAKER),
 CLASS_BREAKER_UHV_PLUS("uhvplus_breaker",0.0006,2400,ElectricalClass.UHV_PLUS,2,true,false,BREAKER),
 CLASS_BREAKER_EXPERIMENTAL("experimental_breaker",0.0006,2400,ElectricalClass.EXPERIMENTAL,2,true,false,BREAKER),
 CLASS_DISCONNECT_LV("lv_disconnector",0.0002,630,ElectricalClass.LV,2,true,true,DISCONNECT),
 CLASS_DISCONNECT_UHV_PLUS("uhvplus_disconnector",0.0002,2400,ElectricalClass.UHV_PLUS,2,true,true,DISCONNECT),
 CLASS_DISCONNECT_EXPERIMENTAL("experimental_disconnector",0.0002,2400,ElectricalClass.EXPERIMENTAL,2,true,true,DISCONNECT),
 CLASS_EARTH_SWITCH_LV("lv_earth_switch",0.002,630,ElectricalClass.LV,2,true,true,EARTH_SWITCH),
 CLASS_EARTH_SWITCH_UHV("uhv_earth_switch",0.002,2400,ElectricalClass.UHV,2,true,true,EARTH_SWITCH),
 CLASS_EARTH_SWITCH_UHV_PLUS("uhvplus_earth_switch",0.002,2400,ElectricalClass.UHV_PLUS,2,true,true,EARTH_SWITCH),
 CLASS_EARTH_SWITCH_EXPERIMENTAL("experimental_earth_switch",0.002,2400,ElectricalClass.EXPERIMENTAL,2,true,true,EARTH_SWITCH),
 CLASS_ARRESTER_LV("lv_arrester",0.15,630,ElectricalClass.LV,2,false,false,ARRESTER),
 CLASS_ARRESTER_UHV("uhv_arrester",0.15,1000,ElectricalClass.UHV,2,false,false,ARRESTER),
 CLASS_ARRESTER_UHV_PLUS("uhvplus_arrester",0.15,1000,ElectricalClass.UHV_PLUS,2,false,false,ARRESTER),
 CLASS_ARRESTER_EXPERIMENTAL("experimental_arrester",0.15,1000,ElectricalClass.EXPERIMENTAL,2,false,false,ARRESTER),
 CLASS_CT_LV("lv_current_transformer",0.0006,630,ElectricalClass.LV,4,false,false,CT),
 CLASS_CT_UHV("uhv_current_transformer",0.0006,2400,ElectricalClass.UHV,4,false,false,CT),
 CLASS_CT_UHV_PLUS("uhvplus_current_transformer",0.0006,2400,ElectricalClass.UHV_PLUS,4,false,false,CT),
 CLASS_CT_EXPERIMENTAL("experimental_current_transformer",0.0006,2400,ElectricalClass.EXPERIMENTAL,4,false,false,CT),
 CLASS_PT_LV("lv_voltage_transformer",0.2,10,ElectricalClass.LV,4,false,false,PT),
 CLASS_PT_UHV("uhv_voltage_transformer",0.2,10,ElectricalClass.UHV,4,false,false,PT),
 CLASS_PT_UHV_PLUS("uhvplus_voltage_transformer",0.2,10,ElectricalClass.UHV_PLUS,4,false,false,PT),
 CLASS_PT_EXPERIMENTAL("experimental_voltage_transformer",0.2,10,ElectricalClass.EXPERIMENTAL,4,false,false,PT),
 CLASS_BUSHING_LV("lv_bushing",0.00025,630,ElectricalClass.LV,2,false,false,BUSHING),
 CLASS_BUSHING_UHV("uhv_bushing",0.00025,2400,ElectricalClass.UHV,2,false,false,BUSHING),
 CLASS_BUSHING_UHV_PLUS("uhvplus_bushing",0.00025,2400,ElectricalClass.UHV_PLUS,2,false,false,BUSHING),
 CLASS_BUSHING_EXPERIMENTAL("experimental_bushing",0.00025,2400,ElectricalClass.EXPERIMENTAL,2,false,false,BUSHING),
 CLASS_POST_LV("lv_post_insulator",0.00018,630,ElectricalClass.LV,2,false,false,POST),
 CLASS_POST_UHV("uhv_post_insulator",0.00018,2400,ElectricalClass.UHV,2,false,false,POST),
 CLASS_POST_UHV_PLUS("uhvplus_post_insulator",0.00018,2400,ElectricalClass.UHV_PLUS,2,false,false,POST),
 CLASS_POST_EXPERIMENTAL("experimental_post_insulator",0.00018,2400,ElectricalClass.EXPERIMENTAL,2,false,false,POST),
 CLASS_SUSPENSION_LV("lv_suspension",0.00018,630,ElectricalClass.LV,2,false,false,SUSPENSION),
 CLASS_SUSPENSION_UHV("uhv_suspension",0.00018,2400,ElectricalClass.UHV,2,false,false,SUSPENSION),
 CLASS_SUSPENSION_UHV_PLUS("uhvplus_suspension",0.00018,2400,ElectricalClass.UHV_PLUS,2,false,false,SUSPENSION),
 CLASS_SUSPENSION_EXPERIMENTAL("experimental_suspension",0.00018,2400,ElectricalClass.EXPERIMENTAL,2,false,false,SUSPENSION),
 CLASS_ANCHOR_LV("lv_anchor",0.00018,630,ElectricalClass.LV,2,false,false,ANCHOR),
 CLASS_ANCHOR_UHV("uhv_anchor",0.00018,2400,ElectricalClass.UHV,2,false,false,ANCHOR),
 CLASS_ANCHOR_UHV_PLUS("uhvplus_anchor",0.00018,2400,ElectricalClass.UHV_PLUS,2,false,false,ANCHOR),
 CLASS_ANCHOR_EXPERIMENTAL("experimental_anchor",0.00018,2400,ElectricalClass.EXPERIMENTAL,2,false,false,ANCHOR),
 CLASS_BUS_LV("lv_busbar",0.00015,630,ElectricalClass.LV,2,false,false,BUS),
 CLASS_BUS_MV("mv_busbar",0.00015,1800,ElectricalClass.MV,2,false,false,BUS),
 CLASS_BUS_HV_PLUS("hv245_busbar",0.00015,1800,ElectricalClass.HV_PLUS,2,false,false,BUS),
 CLASS_BUS_EHV("ehv_busbar",0.00015,1800,ElectricalClass.EHV,2,false,false,BUS),
 CLASS_BUS_UHV("uhv_busbar",0.00015,1800,ElectricalClass.UHV,2,false,false,BUS),
 CLASS_BUS_UHV_PLUS("uhvplus_busbar",0.00015,1800,ElectricalClass.UHV_PLUS,2,false,false,BUS),
 CLASS_BUS_EXPERIMENTAL("experimental_busbar",0.00015,1800,ElectricalClass.EXPERIMENTAL,2,false,false,BUS),
 CLASS_BUS_AL_LV("lv_aluminium_busbar",0.00025,630,ElectricalClass.LV,2,false,false,BUS_AL),
 CLASS_BUS_AL_MV("mv_aluminium_busbar",0.00025,2200,ElectricalClass.MV,2,false,false,BUS_AL),
 CLASS_BUS_AL_HV("hv145_aluminium_busbar",0.00025,2200,ElectricalClass.HV,2,false,false,BUS_AL),
 CLASS_BUS_AL_EHV("ehv_aluminium_busbar",0.00025,2200,ElectricalClass.EHV,2,false,false,BUS_AL),
 CLASS_BUS_AL_UHV("uhv_aluminium_busbar",0.00025,2200,ElectricalClass.UHV,2,false,false,BUS_AL),
 CLASS_BUS_AL_UHV_PLUS("uhvplus_aluminium_busbar",0.00025,2200,ElectricalClass.UHV_PLUS,2,false,false,BUS_AL),
 CLASS_BUS_AL_EXPERIMENTAL("experimental_aluminium_busbar",0.00025,2200,ElectricalClass.EXPERIMENTAL,2,false,false,BUS_AL),
 CLASS_BUS_JUNCTION_LV("lv_busbar_junction",0.00018,630,ElectricalClass.LV,4,false,false,BUS_JUNCTION),
 CLASS_BUS_JUNCTION_MV("mv_busbar_junction",0.00018,1800,ElectricalClass.MV,4,false,false,BUS_JUNCTION),
 CLASS_BUS_JUNCTION_HV_PLUS("hv245_busbar_junction",0.00018,1800,ElectricalClass.HV_PLUS,4,false,false,BUS_JUNCTION),
 CLASS_BUS_JUNCTION_EHV("ehv_busbar_junction",0.00018,1800,ElectricalClass.EHV,4,false,false,BUS_JUNCTION),
 CLASS_BUS_JUNCTION_UHV("uhv_busbar_junction",0.00018,1800,ElectricalClass.UHV,4,false,false,BUS_JUNCTION),
 CLASS_BUS_JUNCTION_UHV_PLUS("uhvplus_busbar_junction",0.00018,1800,ElectricalClass.UHV_PLUS,4,false,false,BUS_JUNCTION),
 CLASS_BUS_JUNCTION_EXPERIMENTAL("experimental_busbar_junction",0.00018,1800,ElectricalClass.EXPERIMENTAL,4,false,false,BUS_JUNCTION),
 CLASS_IED_TERMINAL_LV("lv_terminal",0.0002,600,ElectricalClass.LV,2,false,false,IED_TERMINAL),
 CLASS_IED_TERMINAL_HV_PLUS("hv245_terminal",0.0002,600,ElectricalClass.HV_PLUS,2,false,false,IED_TERMINAL),
 CLASS_IED_TERMINAL_EHV("ehv_terminal",0.0002,600,ElectricalClass.EHV,2,false,false,IED_TERMINAL),
 CLASS_IED_TERMINAL_UHV("uhv_terminal",0.0002,600,ElectricalClass.UHV,2,false,false,IED_TERMINAL),
 CLASS_IED_TERMINAL_UHV_PLUS("uhvplus_terminal",0.0002,600,ElectricalClass.UHV_PLUS,2,false,false,IED_TERMINAL),
 CLASS_IED_TERMINAL_EXPERIMENTAL("experimental_terminal",0.0002,600,ElectricalClass.EXPERIMENTAL,2,false,false,IED_TERMINAL),
 CLASS_IED_JUNCTION_LV("lv_junction",0.0002,600,ElectricalClass.LV,4,false,false,IED_JUNCTION),
 CLASS_IED_JUNCTION_HV_PLUS("hv245_junction",0.0002,600,ElectricalClass.HV_PLUS,4,false,false,IED_JUNCTION),
 CLASS_IED_JUNCTION_EHV("ehv_junction",0.0002,600,ElectricalClass.EHV,4,false,false,IED_JUNCTION),
 CLASS_IED_JUNCTION_UHV("uhv_junction",0.0002,600,ElectricalClass.UHV,4,false,false,IED_JUNCTION),
 CLASS_IED_JUNCTION_UHV_PLUS("uhvplus_junction",0.0002,600,ElectricalClass.UHV_PLUS,4,false,false,IED_JUNCTION),
 CLASS_IED_JUNCTION_EXPERIMENTAL("experimental_junction",0.0002,600,ElectricalClass.EXPERIMENTAL,4,false,false,IED_JUNCTION);
 public final ElectricalClass electricalClass;public final GridKind family;public final String id;public final double resistance,rating,voltage;public final int terminals;public final boolean switching,airSwitch;
 GridKind(String id,double r,double i,double v,int n,boolean sw,boolean air){this(id,r,i,v,n,sw,air,null);}
 GridKind(String id,double r,double i,double v,int n,boolean sw,boolean air,GridKind family){this(id,r,i,ElectricalClass.exactNominal(v),n,sw,air,family);}
 GridKind(String id,double r,double i,ElectricalClass c,int n,boolean sw,boolean air,GridKind family){this.id=id;resistance=r;rating=i;electricalClass=c;voltage=c.nominalRms;terminals=n;switching=sw;airSwitch=air;this.family=family==null?this:family;}
 public boolean bus(){return family==BUS||family==BUS_AL||family==BUS_JUNCTION;}
 public boolean junction(){return family==BUS_JUNCTION||this==MESH||family==IED_JUNCTION||this==WIRE_RELAY;}
 public boolean compactConnector(){return family==IED_TERMINAL||family==IED_JUNCTION||miniConnector();}
 public boolean extendedLab(){return this==LAB_EXTENDED_TERMINAL||this==LAB_EXTENDED_JUNCTION;}
 public boolean miniConnector(){return this==WIRE_TERMINAL||this==WIRE_RELAY;}
 public boolean exposed(){return !extendedLab()&&(compactConnector()||bus()||family==ANCHOR||family==POST||family==SUSPENSION||family==BUSHING||airSwitch);}
 public boolean breaker(){return family==BREAKER;}
 public boolean currentTransformer(){return family==CT;}
 public boolean voltageTransformer(){return family==PT;}
 public boolean arrester(){return family==ARRESTER;}
 public double thermalCapacity(){
  if(this==DISCONNECT)return 12000;if(this==DISCONNECT_EHV||this==DISCONNECT_UHV)return 36000;if(this==EARTH_SWITCH)return 8000;
  if(family==DISCONNECT)return voltage<145000?6000:22000;
  if(family==EARTH_SWITCH)return voltage<145000?4000:voltage<550000?16000:32000;
  if(family==ARRESTER)return 12000*Math.max(.35,voltage/145000);
  if(family==this||this==BREAKER_EHV||this==BUSHING_EHV||this==POST_EHV||this==ANCHOR_EHV||this==BUSHING_MV)return 800;
  return voltage<145000?400:voltage<550000?1500:4000;
 }
 public boolean pilot(){return this==PILOT;}
 public boolean protection(){return breaker()||this==RELAY||pilot();}
}
