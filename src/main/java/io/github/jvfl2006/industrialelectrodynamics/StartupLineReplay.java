package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.function.*;

/** Walk only saved links reachable from an already bound device. No chunk access,
 * no new links, and a bounded number of native resolution attempts per pass. */
public final class StartupLineReplay {
    private StartupLineReplay(){}
    public record Result(int visited,int attempted,int resolved,int deferred){}
    public static <N,E> Result replay(Collection<N> anchors,Collection<E> edges,
        Function<E,N> first,Function<E,N> second,Predicate<N> usable,
        Predicate<E> alreadyResolved,Predicate<E> resolve,int budget){
        if(budget<1)throw new IllegalArgumentException("replay budget");
        var adjacency=new HashMap<N,List<E>>();
        for(var edge:edges){
            var a=first.apply(edge);var b=second.apply(edge);
            if(a==null||b==null||a.equals(b))continue;
            adjacency.computeIfAbsent(a,k->new ArrayList<>()).add(edge);
            adjacency.computeIfAbsent(b,k->new ArrayList<>()).add(edge);
        }
        var queue=new ArrayDeque<N>();var visited=new HashSet<N>();var seen=new HashSet<E>();
        for(var a:anchors)if(a!=null&&usable.test(a)&&visited.add(a))queue.add(a);
        int attempted=0,resolved=0,deferred=0;
        while(!queue.isEmpty()){
            var a=queue.removeFirst();
            for(var e:adjacency.getOrDefault(a,List.of())){
                if(!seen.add(e))continue;
                var b=Objects.equals(first.apply(e),a)?second.apply(e):first.apply(e);
                if(!usable.test(b)){deferred++;continue;}
                if(!alreadyResolved.test(e)){
                    if(attempted>=budget){deferred++;continue;}
                    attempted++;
                    if(!resolve.test(e)){deferred++;continue;}
                    resolved++;
                }
                if(visited.add(b))queue.add(b);
            }
        }
        return new Result(visited.size(),attempted,resolved,deferred);
    }
}
