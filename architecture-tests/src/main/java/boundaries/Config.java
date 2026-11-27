package boundaries;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/** Repository-wide configuration; deliberately no per-logical-package rules. */
public record Config(Path root, String packagesRoot, String basePackage,
                     List<String> namespaces, List<String> extraSourceRoots,
                     List<String> generatedSymbols) {
    public static Config load(Path root) throws IOException {
        root = root.toRealPath();
        Properties p = new Properties();
        Path file = root.resolve("architecture.properties");
        if (!Files.isRegularFile(file)) throw new IOException("Missing " + file);
        try (Reader r = Files.newBufferedReader(file)) { p.load(r); }
        String base = p.getProperty("basePackage", "app.ledger").trim();
        String packages = p.getProperty("packagesRoot", base.replace('.', '/') + "/packages").trim();
        if (base.isBlank() || packages.startsWith("/") || packages.contains("..")
                || packages.endsWith("/") || !packages.replace('/', '.').startsWith(base + ".")) {
            throw new IOException("Invalid basePackage/packagesRoot");
        }
        List<String> generated = csv(p.getProperty("generatedSymbols", ""));
        if (generated.stream().anyMatch(s -> within(base, s)))
            throw new IOException("generatedSymbols must name classes, not an application namespace");
        return new Config(root, packages, base,
                csv(base + "," + p.getProperty("projectNamespaces", "")),
                csv(p.getProperty("extraSourceRoots", "")), generated);
    }

    private static List<String> csv(String s) {
        return Arrays.stream(s.split(",")).map(String::trim).filter(x -> !x.isEmpty()).distinct().toList();
    }

    public boolean generated(String name) {
        // A generated-code allowlist must never open a logical module's internals.
        if (within(name, packagesRoot.replace('/', '.'))) return false;
        return generatedSymbols.stream().anyMatch(s -> within(name, s));
    }

    public boolean owned(String name) {
        return namespaces.stream().anyMatch(s -> within(name, s));
    }

    public static boolean within(String name, String prefix) {
        return name.equals(prefix) || name.startsWith(prefix + ".");
    }
}
