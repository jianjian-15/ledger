package boundaries;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class CallableReferenceTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private BoundaryCheck.Result check(String declarationDir, String code) throws Exception {
        Path root = temp.getRoot().toPath();
        Files.writeString(root.resolve("architecture.properties"), "basePackage=app.ledger\n");
        Path src = root.resolve("app/src/main/kotlin/app/ledger/packages");
        Path declaration = src.resolve("a/" + declarationDir + "Api.kt");
        Files.createDirectories(declaration.getParent());
        Files.writeString(declaration, "package app.ledger.packages.a"
                + (declarationDir.isEmpty() ? "" : ".hidden") + "\nfun value() = 1\nobject Store { val x = 1 }\n");
        Path usage = src.resolve("b/Use.kt");
        Files.createDirectories(usage.getParent());
        Files.writeString(usage, "package app.ledger.packages.b\n" + code);
        return BoundaryCheck.check(root);
    }
    @Test public void topLevelCallableRootAllowed() throws Exception {
        var result = check("", "val x = app.ledger.packages.a::value");
        assertEquals("", String.join("\n", result.violations()));
    }
    @Test public void topLevelCallablePrivateRejected() throws Exception {
        var result = check("hidden/", "val x = app.ledger.packages.a.hidden::value");
        assertTrue(result.violations().toString(), result.violations().stream()
                .anyMatch(e -> e.startsWith("entry-point-boundary:")));
    }
    @Test public void objectMemberCallablePrivateRejected() throws Exception {
        var result = check("hidden/", "val x = app.ledger.packages.a.hidden.Store::x");
        assertTrue(result.violations().toString(), result.violations().stream()
                .anyMatch(e -> e.startsWith("entry-point-boundary:")));
    }
}
