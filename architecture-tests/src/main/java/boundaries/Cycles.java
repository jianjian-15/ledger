package boundaries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import boundaries.KotlinAst.Source;

final class Cycles {
    static void check(Config c, Map<Source, Set<Source>> all, List<String> errors) {
        Map<String, Set<String>> files = new LinkedHashMap<>();
        Map<String, Set<String>> modules = new LinkedHashMap<>();
        for (Source from : all.keySet()) {
            if (from.test) continue;
            files.computeIfAbsent(from.label(c), k -> new LinkedHashSet<>());
            if (from.module != null) modules.computeIfAbsent(from.module, k -> new LinkedHashSet<>());
            for (Source to : all.get(from)) {
                if (to.test) continue;
                files.get(from.label(c)).add(to.label(c));
                if (from.module != null && to.module != null && !from.module.equals(to.module))
                    modules.get(from.module).add(to.module);
            }
        }
        detect(files, "main-file-cycle", errors);
        detect(modules, "logical-module-cycle", errors);
    }

    private static void detect(Map<String, Set<String>> graph, String code, List<String> errors) {
        Map<String, Integer> state = new HashMap<>();
        List<String> stack = new ArrayList<>();
        for (String vertex : graph.keySet()) visit(vertex, graph, state, stack, code, errors);
    }

    private static void visit(String v, Map<String, Set<String>> graph, Map<String, Integer> state,
                              List<String> stack, String code, List<String> errors) {
        if (state.getOrDefault(v, 0) == 2) return;
        if (state.getOrDefault(v, 0) == 1) {
            List<String> path = new ArrayList<>(stack.subList(stack.indexOf(v), stack.size()));
            path.add(v);
            errors.add(code + ": " + String.join(" -> ", path));
            return;
        }
        state.put(v, 1);
        stack.add(v);
        for (String to : graph.getOrDefault(v, Set.of())) visit(to, graph, state, stack, code, errors);
        stack.remove(stack.size() - 1);
        state.put(v, 2);
    }
}
