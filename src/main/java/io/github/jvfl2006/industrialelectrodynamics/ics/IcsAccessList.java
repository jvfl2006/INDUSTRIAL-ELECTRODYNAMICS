package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Per-instrument access policy. A legacy instrument with no owner keeps its
 * original editable-by-builders behaviour but restricts machine actuation to
 * server operators until an owner explicitly claims it.
 */
public final class IcsAccessList {
    public static final int MAX_DELEGATES=16;
    public enum Role { VIEWER, ENGINEER, OPERATOR }
    private UUID owner;
    private final LinkedHashMap<UUID,Role> delegates=new LinkedHashMap<>();

    public UUID owner(){return owner;}
    public Map<UUID,Role> delegates(){return Map.copyOf(delegates);}
    public Role role(UUID user){
        Objects.requireNonNull(user);
        if(user.equals(owner))return Role.OPERATOR;
        return delegates.getOrDefault(user,Role.VIEWER);
    }
    public void claim(UUID user){
        if(owner!=null)throw new IllegalStateException("ICS instrument is already claimed");
        owner=Objects.requireNonNull(user);
    }
    public boolean manages(UUID user,boolean op){
        return op || owner!=null&&owner.equals(user);
    }
    public boolean canEdit(UUID user,boolean op){
        if(op||owner==null)return true; // preserve 172.49/172.51 world owners
        if(owner.equals(user))return true;
        Role role=delegates.get(user);
        return role==Role.ENGINEER||role==Role.OPERATOR;
    }
    public boolean canOperate(UUID user,boolean op){
        return op||owner!=null&&(owner.equals(user)||delegates.get(user)==Role.OPERATOR);
    }
    public void grant(UUID user,Role role){
        Objects.requireNonNull(user);Objects.requireNonNull(role);
        if(user.equals(owner))throw new IllegalArgumentException("Owner role is fixed");
        if(!delegates.containsKey(user)&&delegates.size()>=MAX_DELEGATES)
            throw new IllegalArgumentException("ICS delegate limit reached");
        delegates.put(user,role);
    }
    public void revoke(UUID user){
        Objects.requireNonNull(user);
        if(user.equals(owner))throw new IllegalArgumentException("Cannot revoke owner");
        delegates.remove(user);
    }
    public void restore(UUID owner,Map<UUID,Role> entries){
        Objects.requireNonNull(entries);
        if(entries.size()>MAX_DELEGATES||owner!=null&&entries.containsKey(owner))
            throw new IllegalArgumentException("Invalid ICS access checkpoint");
        for(var entry:entries.entrySet()){
            Objects.requireNonNull(entry.getKey());Objects.requireNonNull(entry.getValue());
        }
        this.owner=owner;
        delegates.clear();delegates.putAll(entries);
    }
}
