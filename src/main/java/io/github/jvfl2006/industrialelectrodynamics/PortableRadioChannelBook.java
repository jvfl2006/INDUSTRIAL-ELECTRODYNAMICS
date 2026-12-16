package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Pure channel-list rules shared by NBT, server validation and automated tests. */
final class PortableRadioChannelBook {
    static final int MAX_ON_REMOTE=32;
    private PortableRadioChannelBook(){}

    static List<String> cleaned(List<String> entries) {
        var unique=new LinkedHashSet<String>();
        if(entries!=null)for(String entry:entries) {
            if(unique.size()>=MAX_ON_REMOTE)break;
            if(PortableRadioRules.valid(entry))unique.add(entry);
        }
        return List.copyOf(unique);
    }

    static List<String> legacy(String oldChannel) {
        return List.of(PortableRadioRules.valid(oldChannel)?oldChannel:PortableRadioRules.DEFAULT_CHANNEL);
    }

    static List<String> add(List<String> channels,String channel) {
        String name=PortableRadioRules.normalize(channel);
        var existing=cleaned(channels);
        if(!PortableRadioRules.valid(name)||existing.contains(name)||existing.size()>=MAX_ON_REMOTE)return existing;
        var result=new ArrayList<>(existing);
        result.add(name);
        return List.copyOf(result);
    }

    static List<String> remove(List<String> channels,String channel) {
        var result=new ArrayList<>(cleaned(channels));
        result.remove(channel);
        return List.copyOf(result);
    }

    static String selected(List<String> channels,String preferred) {
        if(channels.contains(preferred))return preferred;
        return channels.isEmpty()?"":channels.get(0);
    }
}
