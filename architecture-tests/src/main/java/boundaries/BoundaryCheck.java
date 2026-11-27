package boundaries;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import boundaries.KotlinAst.Source;

public final class BoundaryCheck {
    public record Result(int files, List<String> violations) {
        public boolean passed() { return violations.isEmpty(); }
    }

    public static Result check(Path root) throws IOException {
        Config c = Config.load(root);
        List<String> errors = new ArrayList<>();
        List<Sources.Input> inputs = Sources.discover(c);
        if (inputs.isEmpty()) errors.add("no-sources: no Kotlin/Java project files discovered");
        List<Source> sources = new ArrayList<>();
        try (KotlinAst parser = new KotlinAst()) {
            for (Sources.Input i : inputs) {
                if (i.path().toString().endsWith(".java")) {
                    errors.add("unsupported-java: " + c.root().relativize(i.path())
                            + " (Java project source is rejected, not silently ignored)");
                } else sources.add(parser.parse(c, i, errors));
            }
            SymbolIndex index = new SymbolIndex(c, sources);
            Map<Source, Set<Source>> graph = new LinkedHashMap<>();
            for (Source s : sources) graph.put(s, new LinkedHashSet<>());
            References references = new References(c, index, errors, graph);
            for (Source s : sources) references.scan(s);
            Cycles.check(c, graph, errors);
        }
        return new Result(inputs.size(), List.copyOf(errors));
    }

    public static void main(String[] args) {
        if (args.length != 2 || !args[0].equals("check")) {
            System.err.println("Usage: boundaries.BoundaryCheck check <repository-root>");
            System.exit(2);
        }
        try {
            Result result = check(Path.of(args[1]));
            for (String error : result.violations()) System.err.println(error);
            System.out.println("Boundaries: " + (result.passed() ? "PASS" : "FAIL")
                    + "; files=" + result.files() + "; violations=" + result.violations().size());
            if (!result.passed()) System.exit(1);
        } catch (Exception e) {
            System.err.println("Boundary configuration/parse failure: " + e);
            System.exit(2);
        }
    }
    private BoundaryCheck() {}
}
