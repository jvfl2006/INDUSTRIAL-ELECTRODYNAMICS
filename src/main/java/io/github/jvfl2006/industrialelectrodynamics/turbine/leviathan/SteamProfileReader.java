package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Strict reader for generated numeric game profiles; invalid data cannot activate a turbine. */
public final class SteamProfileReader {
 private SteamProfileReader(){}
 public static SteamProfile read(InputStream source)throws IOException{
  Objects.requireNonNull(source);
  var map=new EnumMap<SteamGrade,SteamProfile.Stage>(SteamGrade.class);double mass=Double.NaN;
  try(var reader=new BufferedReader(new InputStreamReader(source,StandardCharsets.UTF_8))){
   String line;int count=0;
   while((line=reader.readLine())!=null){
    if(++count>32||line.length()>2048)throw new IOException("profile limit");
    line=line.strip();if(line.isEmpty()||line.startsWith("#"))continue;
    try{
     if(line.startsWith("mass=")){if(!Double.isNaN(mass))throw new IllegalArgumentException("duplicate mass");mass=Double.parseDouble(line.substring(5));continue;}
     String[] fields=line.split(",",-1);if(fields.length!=12)throw new IllegalArgumentException("profile row length");
     SteamGrade grade=SteamGrade.valueOf(fields[0]);double[] d=new double[11];
     for(int i=0;i<11;i++)d[i]=Double.parseDouble(fields[i+1]);
     var a=new SteamExpansion.State(d[0],d[1],d[2],d[3]);
     var b=new SteamExpansion.State(d[4],d[5],d[6],d[7]);
     if(map.putIfAbsent(grade,new SteamProfile.Stage(a,b,d[8],d[9],d[10]))!=null)throw new IllegalArgumentException("duplicate stage");
    }catch(IllegalArgumentException e){throw new IOException("invalid profile row "+count,e);}
   }
  }
  try{return new SteamProfile("Generated IF97 nominal game profile v1",mass,map);}
  catch(RuntimeException e){throw new IOException("incomplete profile",e);}
 }
}
