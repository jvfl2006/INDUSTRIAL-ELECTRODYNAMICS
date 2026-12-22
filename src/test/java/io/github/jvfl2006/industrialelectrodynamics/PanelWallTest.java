package io.github.jvfl2006.industrialelectrodynamics;
import java.io.*;
import java.util.*;
final class PanelWallTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    @org.junit.jupiter.api.Test void wallAndMigration() throws IOException {main(new String[0]);}
    public static void main(String[] args)throws IOException{
        for(int i=0;i<225;i++)check(PanelWall.Cell.from(i).index()==i);
        check(PanelWall.coordinate(new PanelWall.Cell(-7,-7)).equals("A01"));
        check(PanelWall.coordinate(new PanelWall.Cell(7,7)).equals("O15"));
        BitSet all=new BitSet();all.set(0,225);check(PanelWall.connected(all).cardinality()==225);
        all.clear(112);check(PanelWall.connected(all).isEmpty());
        BitSet islands=new BitSet();islands.set(112);islands.set(113);islands.set(114);islands.set(180);
        check(PanelWall.connected(islands).cardinality()==3);
        Random r=new Random(32);
        for(int n=0;n<5000;n++){
            BitSet grid=new BitSet();for(int i=0;i<225;i++)if(r.nextBoolean())grid.set(i);
            var c=PanelWall.connected(grid);
            var extra=(BitSet)c.clone();extra.andNot(grid);check(extra.isEmpty());
            check(PanelWall.connected(c).equals(c));
            if(c.get(112))for(int i=c.nextSetBit(0);i>=0;i=c.nextSetBit(i+1)){
                int u=i%15,v=i/15;
                if(u>0&&grid.get(i-1))check(c.get(i-1));
                if(u<14&&grid.get(i+1))check(c.get(i+1));
                if(v>0&&grid.get(i-15))check(c.get(i-15));
                if(v<14&&grid.get(i+15))check(c.get(i+15));
            }
        }
        var p=PanelLayout.compact();check(PanelLayout.decode(p.encode()).equals(p));
        var sym=p.widgets().get(0);var rotated=sym.rotate();
        check(rotated.w()==sym.h()&&rotated.h()==sym.w()&&rotated.turn()==1);
        check(rotated.rotate().rotate().rotate().equals(sym));
        var layout=new PanelLayout("identity",0,List.of(rotated));
        check(PanelLayout.decode(layout.encode()).equals(layout));
        check(layout.template().widgets().get(0).turn()==1);
        // An actual v1 binary fixture matching the previous codec.
        var out=new ByteArrayOutputStream();var d=new DataOutputStream(out);
        d.writeByte(1);d.writeUTF("legacy");d.writeByte(0);d.writeByte(1);
        var w=PanelLayout.piece(PanelLayout.Kind.NUMBER,1,5,10,5,0,"N");
        d.writeLong(w.id().getMostSignificantBits());d.writeLong(w.id().getLeastSignificantBits());
        d.writeUTF(w.kind().name());d.writeByte(w.x());d.writeByte(w.y());d.writeByte(w.w());d.writeByte(w.h());d.writeByte(w.color());d.writeUTF(w.label());d.writeUTF(w.source().name());d.writeUTF(w.channel());d.writeDouble(w.low());d.writeDouble(w.high());
        var old=PanelLayout.decode(out.toByteArray());check(old.widgets().get(0).equals(w));
        check(PanelLayout.decode(old.encode()).equals(old));
        System.out.println("PASS: 5000 randomized wall masks; 225 cell coordinates; rotation, templates, v1 -> v2 migration");
    }
}
