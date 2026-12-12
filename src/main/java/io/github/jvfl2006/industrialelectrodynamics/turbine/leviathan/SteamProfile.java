package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.*;
/** Explicit game profile; no default calibration is claimed. */
public final class SteamProfile {
 public record Stage(SteamExpansion.State inlet,SteamExpansion.State outlet,double isentropicOutletH,double efficiency,double mechanicalEfficiency){
  public Stage{Objects.requireNonNull(inlet);Objects.requireNonNull(outlet);SteamExpansion.budget(1,inlet,outlet,isentropicOutletH,efficiency,mechanicalEfficiency);}
 }
 private final String provenance; private final double kgPerMassUnit;
 private final EnumMap<SteamGrade,Stage> stages=new EnumMap<>(SteamGrade.class);
 public SteamProfile(String provenance,double kgPerMassUnit,Map<SteamGrade,Stage> source){
  if(provenance==null||provenance.isBlank()||!Double.isFinite(kgPerMassUnit)||kgPerMassUnit<=0)throw new IllegalArgumentException("profile metadata");
  this.provenance=provenance;this.kgPerMassUnit=kgPerMassUnit;
  for(var g:SteamGrade.values())if(g.next()!=null)stages.put(g,Objects.requireNonNull(source.get(g),"missing grade "+g));
  if(source.containsKey(SteamGrade.SPENT))throw new IllegalArgumentException("spent cannot expand");
  for(var g:SteamGrade.values())if(g.next()!=null&&g.next().next()!=null&&!stage(g).outlet().equals(stage(g.next()).inlet()))throw new IllegalArgumentException("discontinuous boundary "+g);
 }
 public Stage stage(SteamGrade g){return stages.get(g);}
 public String provenance(){return provenance;}
 public double kgPerMassUnit(){return kgPerMassUnit;}
}
