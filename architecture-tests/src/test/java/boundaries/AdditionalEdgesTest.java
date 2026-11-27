package boundaries;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class AdditionalEdgesTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private static final String P = "app.ledger.packages.";
    private Path root() throws Exception {
        Path root = temp.getRoot().toPath();
        if (!Files.exists(root.resolve("architecture.properties")))
            Files.writeString(root.resolve("architecture.properties"), "basePackage=app.ledger\n");
        return root;
    }
    private void put(String path, String code) throws Exception {
        Path src = root().resolve("app/src/main/kotlin/app/ledger/packages");
        Path f = src.resolve(path);
        Files.createDirectories(f.getParent());
        String pkg = P + path.substring(0, path.lastIndexOf('/')).replace('/', '.');
        Files.writeString(f, "package " + pkg + "\n" + code);
    }
    private void fails(String code) throws Exception {
        var r = BoundaryCheck.check(root());
        assertTrue(r.violations().toString(), r.violations().stream().anyMatch(e -> e.startsWith(code + ":")));
    }
    @Test public void samePackageFixtureWithoutImportCannotEscapeTestsRule() throws Exception {
        put("a/tests/One.kt", "class One");
        put("b/tests/Two.kt", "import " + P + "a.tests.One\nclass Two(val x: One)");
        fails("tests-through-entrypoints");
    }
    @Test public void fullyQualifiedFileCycleDetected() throws Exception {
        put("a/A.kt", "class A(val x: " + P + "b.B)");
        put("b/B.kt", "class B(val x: " + P + "a.A)");
        fails("main-file-cycle"); fails("logical-module-cycle");
    }
    @Test public void functionAndPropertyDeclarationsAreIndexed() throws Exception {
        put("a/private/Helper.kt", "fun helper() = 1\nval value = 2");
        put("b/Use.kt", "import " + P + "a.private.helper as publicName\nval x = publicName()");
        fails("entry-point-boundary");
    }
    @Test public void escapedIdentifiersHandledByPsi() throws Exception {
        put("a/hidden/Helper.kt", "class `Odd-Name`");
        put("b/Use.kt", "import " + P + "a.hidden.`Odd-Name` as Nice\nval x = Nice()");
        fails("entry-point-boundary");
    }
    @Test public void sameNamespaceUnmappedGeneratedTypeRejectedByDefault() throws Exception {
        put("a/Api.kt", "import app.ledger.BuildConfig\nclass Api");
        fails("unmapped-project-reference");
    }
    @Test public void mainCanReferenceSamePackageTestFixturePerFreedomRule() throws Exception {
        put("a/tests/Fake.kt", "class Fake");
        put("a/Api.kt", "import " + P + "a.tests.Fake\nclass Api");
        var r = BoundaryCheck.check(root());
        assertEquals("", String.join("\n", r.violations()));
    }
}
