package boundaries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import boundaries.KotlinAst.Source;

/** Longest declaration prefix maps nested/member imports to their owning root declaration. */
final class SymbolIndex {
    private final Config config;
    private final Map<String, Set<Source>> symbols = new LinkedHashMap<>();
    private final Set<String> packages = new LinkedHashSet<>();

    SymbolIndex(Config config, List<Source> sources) {
        this.config = config;
        for (Source s : sources) {
            packages.add(s.pkg);
            for (String name : s.symbols())
                symbols.computeIfAbsent(name, k -> new LinkedHashSet<>()).add(s);
        }
    }

    Set<Source> lookup(String fq) {
        for (String name = fq; ; ) {
            Set<Source> found = symbols.get(name);
            if (found != null) return found;
            int dot = name.lastIndexOf('.');
            if (dot < 0) return Set.of();
            name = name.substring(0, dot);
        }
    }

    boolean owned(String name) {
        return config.owned(name) || packages.stream().filter(p -> !p.isEmpty())
                .anyMatch(p -> Config.within(name, p));
    }

    boolean projectWildcard(String prefix) {
        List<String> scopes = new ArrayList<>(config.namespaces());
        scopes.addAll(packages);
        scopes.addAll(symbols.keySet());
        return scopes.stream().filter(p -> !p.isEmpty()).anyMatch(p ->
                Config.within(prefix, p) || Config.within(p, prefix));
    }

}
