package io.github.jvfl2006.industrialelectrodynamics;
public enum PhaseKind{
 SOURCE("three_phase_test_source",4),LINE("three_phase_line",8),BREAKER("three_phase_breaker",8);
 public final String id;public final int count;
 PhaseKind(String id,int count){this.id=id;this.count=count;}
}
