package io.github.jvfl2006.industrialelectrodynamics;
public enum PhaseKind{
 SOURCE("three_phase_test_source",4),LINE("three_phase_line",8),BREAKER("three_phase_breaker",8),
 STAR("three_phase_star_board",7),DELTA("three_phase_delta_board",6);
 public boolean board(){return this==STAR||this==DELTA;}
 public final String id;public final int count;
 PhaseKind(String id,int count){this.id=id;this.count=count;}
}
