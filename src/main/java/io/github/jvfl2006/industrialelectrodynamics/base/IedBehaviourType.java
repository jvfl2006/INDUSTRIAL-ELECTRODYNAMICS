package io.github.jvfl2006.industrialelectrodynamics.base;
/** Identity token for a native block entity behaviour. */
public final class IedBehaviourType<T extends IedEntityBehaviour> {
    private final String name;
    public IedBehaviourType(String name){this.name=name;}
    @Override public String toString(){return name;}
}
