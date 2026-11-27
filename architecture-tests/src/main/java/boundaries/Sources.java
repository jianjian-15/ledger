package boundaries;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class Sources {
    private static final Set<String> SKIP = Set.of(".git", ".gradle", ".idea", "build", "out",
            "node_modules", "architecture-tests");
    record Input(Path path, Path sourceRoot, String sourceSet) {}

    static List<Input> discover(Config c) throws IOException {
        Set<Path> roots = new LinkedHashSet<>();
        Files.walkFileTree(c.root(), new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) {
                if (!dir.equals(c.root()) && SKIP.contains(dir.getFileName().toString()))
                    return FileVisitResult.SKIP_SUBTREE;
                Path parent = dir.getParent();
                if ((dir.endsWith("java") || dir.endsWith("kotlin")) && parent != null
                        && parent.getParent() != null && parent.getParent().endsWith("src")) {
                    roots.add(dir);
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (a.isSymbolicLink() && (Files.isDirectory(f) || f.endsWith("src")
                        || f.endsWith("java") || f.endsWith("kotlin")))
                    throw new IOException("Symlink directories unsupported (may hide source roots): " + f);
                return FileVisitResult.CONTINUE;
            }
        });
        for (String s : c.extraSourceRoots()) {
            Path r = c.root().resolve(s).normalize();
            if (!r.startsWith(c.root()) || !Files.isDirectory(r) || !r.toRealPath().startsWith(c.root()))
                throw new IOException("Invalid extraSourceRoots entry: " + s);
            roots.add(r);
        }
        List<Input> result = new ArrayList<>();
        Set<Path> seen = new LinkedHashSet<>();
        for (Path r : roots) {
            try (var files = Files.walk(r)) {
                for (Path f : files.sorted().toList()) {
                    if (Files.isSymbolicLink(f)) throw new IOException("Symlink in source root: " + f);
                    String n = f.getFileName().toString();
                    if (Files.isRegularFile(f) && (n.endsWith(".kt") || n.endsWith(".java")) && seen.add(f))
                        result.add(new Input(f, r, r.getParent().getFileName().toString()));
                }
            }
        }
        result.sort(Comparator.comparing(i -> i.path().toString()));
        return result;
    }
}
