package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Locale;

/** Display-only SI formatting. Never feeds formatted values into the solver. */
final class EngineeringDisplay {
    private EngineeringDisplay(){}
    static String quantity(double value,String unit){
        if(!Double.isFinite(value))return "-- "+unit;
        boolean scalable=unit.equals("V RMS")||unit.equals("A RMS")||unit.equals("W signed")||
            unit.equals("W")||unit.equals("VA")||unit.equals("J")||unit.equals("V")||unit.equals("A")||unit.equals("H")||unit.equals("V·s")||unit.equals("V L-L")||unit.equals("V pole-pole")||unit.equals("var");
        String prefix="";
        if(scalable){
            double abs=Math.abs(value);
            if(abs>=1e12){value/=1e12;prefix="T";}
            else if(abs>=1e9){value/=1e9;prefix="G";}
            else if(abs>=1e6){value/=1e6;prefix="M";}
            else if(abs>=1e3){value/=1e3;prefix="k";}
            else if(abs>0&&abs<1e-3){value*=1e6;prefix="µ";}
            else if(abs>0&&abs<1){value*=1e3;prefix="m";}
        }
        return String.format(Locale.ROOT,"%.3f",value)+(unit.isEmpty()?"":" "+prefix+unit);
    }
}
