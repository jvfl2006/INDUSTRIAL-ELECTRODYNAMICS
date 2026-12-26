package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import static io.github.jvfl2006.industrialelectrodynamics.PanelLayout.*;

/** Standalone Java 17 checks, also callable through JUnit. */
public final class PanelLayoutTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void reject(Runnable action){
        try{action.run();}catch(IllegalArgumentException ok){return;}
        throw new AssertionError("invalid input accepted");
    }
    @org.junit.jupiter.api.Test void roundTripsAndRejectsInvalidLayouts(){main(new String[0]);}
    public static void main(String[] args){
        PanelLayout p=initial();byte[] bytes=p.encode();
        check(p.equals(decode(bytes)));
        for(int n=0;n<bytes.length;n++){
            byte[] cut=Arrays.copyOf(bytes,n);reject(()->decode(cut));
        }
        reject(()->decode(Arrays.copyOf(bytes,bytes.length+1)));
        reject(()->decode(new byte[BYTES+1]));
        var w=p.widgets().get(0);
        reject(()->p.replace(1,w));
        reject(()->p.replace(0,w.box(10,5,14,13)));
        reject(()->w.box(Integer.MAX_VALUE,5,8,8));
        reject(()->w.style(0,"",Source.IED,"foo",Double.NaN,1));
        reject(()->w.style(0,"",Source.HBM,"iedv.private",0,1));
        reject(()->w.style(0,"",Source.IED,"a/b",0,1));
        var a=p.replace(0,w.style(2,"Hz",Source.IED,"shaft",0,100));
        var b=a.replace(1,a.widgets().get(1).style(1,"HE",Source.HBM,"bus/01",0,500));
        check(b.equals(decode(b.encode())));
        check(b.template().widgets().stream().allMatch(t->t.source()==Source.LOCAL&&t.channel().isEmpty()));
        var devLayout=p.withDevice("rod_a1")
            .replace(0,w.style(2,"Heat",Source.DEVICE,"hbm_rodheat",0,1500))
            .replace(4,p.widgets().get(4).style(3,"SCRAM",Source.DEVICE,"setrods!0",0,1));
        check(devLayout.equals(decode(devLayout.encode())));
        check("rod_a1".equals(decode(devLayout.encode()).device()));
        var devTpl=devLayout.template();
        check(devTpl.device().isEmpty());
        check(devTpl.widgets().get(0).source()==Source.DEVICE&&"hbm_rodheat".equals(devTpl.widgets().get(0).channel()));
        check(devTpl.widgets().get(4).source()==Source.DEVICE&&"setrods!0".equals(devTpl.widgets().get(4).channel()));
        reject(()->p.withDevice("bad/dev"));
        reject(()->w.style(0,"",Source.DEVICE,"",0,1));
        check(b.hit(1,5)==0&&b.hit(15,5)==-1&&b.hit(15,18)==-1);
        check(PanelArt.number(Double.NaN).equals("--")&&PanelArt.number(-12.125).equals("-12.125"));
        Random r=new Random(173);
        for(int i=0;i<10000;i++){
            int x=r.nextInt(29),y=4+r.nextInt(26),width=4+r.nextInt(29-x),height=3+r.nextInt(30-y);
            Widget moved=w.box(x,y,width,height);
            PanelLayout one=new PanelLayout("A",1,List.of(moved));
            check(decode(one.encode()).equals(one)&&one.hit(x+.5,y+.5)==0&&one.hit(x+width,y)==-1);
        }
        System.out.println("PASS: 10000 rectangles, "+bytes.length+" truncations, identity, overlap, formatting, mixed sources, device bindings and templates");
    }
}
