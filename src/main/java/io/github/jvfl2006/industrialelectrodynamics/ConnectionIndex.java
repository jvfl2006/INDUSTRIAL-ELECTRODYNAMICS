package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.function.Predicate;

/** Connection membership operations over the single active index. No backend
 * node, wire entity, or world ownership is assumed by this class. */
final class ConnectionIndex {
    private ConnectionIndex(){}
    static <E,C> boolean attach(Map<E,Set<C>> index,E endpoint,C connection,Predicate<C> stale){
        var values=index.computeIfAbsent(endpoint,k->new HashSet<>());
        boolean changed=values.removeIf(stale);
        return values.add(connection)||changed;
    }
    static <E,C> boolean detach(Map<E,Set<C>> index,E endpoint,C connection){
        var values=index.get(endpoint);
        if(values==null)return false;
        boolean changed=values.remove(connection);
        if(values.isEmpty())index.remove(endpoint);
        return changed;
    }
    record Binding<E,C>(E endpoint,C connection){}
    static <E,C> List<Binding<E,C>> snapshot(Map<E,Set<C>> index){
        var result=new ArrayList<Binding<E,C>>();
        index.forEach((e,values)->values.forEach(c->result.add(new Binding<>(e,c))));
        return List.copyOf(result);
    }
}
