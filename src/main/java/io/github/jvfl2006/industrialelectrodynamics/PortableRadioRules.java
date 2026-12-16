package io.github.jvfl2006.industrialelectrodynamics;
final class PortableRadioRules {
 static final String DEFAULT_CHANNEL = "ied_remote_1";
 static final int MAX_CHANNELS = 256;
 private PortableRadioRules() {}
 static String normalize(String s) { return s==null?"":s.trim(); }
 static boolean valid(String s) { return s!=null && s.matches("[A-Za-z0-9_./:-]{1,48}") && !s.equals("2012-08-06"); }
 static int signal(boolean on) { return on?15:0; }
}
