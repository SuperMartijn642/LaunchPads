package com.supermartijn642.launchpads.pad;

import java.util.ArrayList;
import java.util.List;

/**
 * An empty list launches everything.
 */
public interface ListFilter<K, E, F extends ListFilter<K,E,F>> {

    static <E> List<E> limit(List<E> entries, int max){
        return List.copyOf(entries.size() > max ? entries.subList(0, max) : entries);
    }

    boolean deny();

    List<E> entries();

    int maxEntries();

    boolean contains(K key);

    F with(boolean deny, List<E> entries);

    default boolean isSameEntry(E first, E second){
        return first.equals(second);
    }

    default boolean allows(K key){
        return this.entries().isEmpty() || this.contains(key) != this.deny();
    }

    default F toggled(E entry){
        List<E> entries = new ArrayList<>(this.entries());
        if(!entries.removeIf(other -> this.isSameEntry(other, entry)) && entries.size() < this.maxEntries())
            entries.add(entry);
        return this.with(this.deny(), entries);
    }

    default F withDeny(boolean deny){
        return this.with(deny, this.entries());
    }

    default F cleared(){
        return this.with(this.deny(), List.of());
    }
}
