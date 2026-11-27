package boundaries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class BoundaryCheckTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private Path root;
    private static final String P = "app.ledger";
    @Before public void setup() throws IOException {
        root = temp.getRoot().toPath();
        Files.writeString(root.resolve("architecture.properties"), "basePackage=" + P + "\n");
    }
    private void kt(String module, String file, String body) throws IOException {
        source("app/src/main/java/" + P.replace('.', '/') + "/packages/" + module + "/" + file, body);
    }
    private void source(String relative, String body) throws IOException {
        Path f = root.resolve(relative);
        Files.createDirectories(f.getParent());
        String marker = relative.contains("/java/") ? "/java/" : "/kotlin/";
        String packagePath = relative.substring(relative.indexOf(marker) + marker.length(), relative.lastIndexOf('/'));
        Files.writeString(f, "package " + packagePath.replace('/', '.') + "\n" + body + "\n");
    }
    private BoundaryCheck.Result result() throws IOException { return BoundaryCheck.check(root); }
    private void pass() throws IOException { assertEquals("", String.join("\n", result().violations())); }
    private void fails(String rule) throws IOException {
        var result = result();
        assertTrue("Expected " + rule + ", got " + result.violations(),
                result.violations().stream().anyMatch(s -> s.startsWith(rule + ":")));
    }
    private String imp(String suffix) { return "import " + P + ".packages." + suffix + "\n"; }
    private void privateA() throws IOException { kt("a", "engine/Impl.kt", "class Impl"); }

    @Test public void multipleRootEntrypointsAllowed() throws Exception {
        kt("a", "Api.kt", "class Api"); kt("a", "Other.kt", "class Other");
        kt("b", "Use.kt", imp("a.Api") + imp("a.Other") + "val a = Api(); val b = Other()"); pass();
    }
    @Test public void arbitrarySubfolderPrivate() throws Exception {
        privateA(); kt("b", "Use.kt", imp("a.engine.Impl") + "val x = Impl()"); fails("entry-point-boundary");
    }
    @Test public void externalMainActivityCannotDeepImport() throws Exception {
        privateA(); source("app/src/main/java/app/ledger/MainActivity.kt",
                imp("a.engine.Impl") + "class MainActivity"); fails("entry-point-boundary");
    }
    @Test public void externalMainActivityCanImportRoot() throws Exception {
        kt("a", "Api.kt", "class Api"); source("app/src/main/java/app/ledger/MainActivity.kt",
                imp("a.Api") + "class MainActivity"); pass();
    }
    @Test public void samePackageProductionFree() throws Exception {
        privateA(); kt("a", "deep/deeper/Worker.kt", imp("a.engine.Impl") + "class Worker(val x: Impl)"); pass();
    }
    @Test public void entryCanDelegateToImplementation() throws Exception {
        privateA(); kt("a", "Api.kt", imp("a.engine.Impl") + "fun api() = Impl()"); pass();
    }
    @Test public void testsCannotImportOwnImplementation() throws Exception {
        privateA(); kt("a", "tests/Test.kt", imp("a.engine.Impl") + "val x = Impl()"); fails("tests-through-entrypoints");
    }
    @Test public void testsCanUseOwnFixtures() throws Exception {
        kt("a", "tests/fixtures/Fake.kt", "class Fake");
        kt("a", "tests/Test.kt", imp("a.tests.fixtures.Fake") + "val x = Fake()"); pass();
    }
    @Test public void crossPackageTestsCanUseOtherRoot() throws Exception {
        kt("b", "Api.kt", "class Api"); kt("a", "tests/Test.kt", imp("b.Api") + "val x = Api()"); pass();
    }
    @Test public void crossPackageTestsCannotUseFixtures() throws Exception {
        kt("b", "tests/Fake.kt", "class Fake"); kt("a", "tests/Test.kt", imp("b.tests.Fake")); fails("tests-through-entrypoints");
    }
    @Test public void aliasCannotBypass() throws Exception {
        privateA(); kt("b", "Use.kt", imp("a.engine.Impl as PublicLooking") + "val x = PublicLooking()"); fails("entry-point-boundary");
    }
    @Test public void nestedTypeImportCannotBypass() throws Exception {
        kt("a", "hidden/Outer.kt", "class Outer { class Inner }");
        kt("b", "Use.kt", imp("a.hidden.Outer.Inner")); fails("entry-point-boundary");
    }
    @Test public void memberImportCannotBypass() throws Exception {
        kt("a", "hidden/Store.kt", "object Store { val value = 1 }");
        kt("b", "Use.kt", imp("a.hidden.Store.value")); fails("entry-point-boundary");
    }
    @Test public void fullyQualifiedCallCannotBypass() throws Exception {
        privateA(); kt("b", "Use.kt", "val x = " + P + ".packages.a.engine.Impl()"); fails("entry-point-boundary");
    }
    @Test public void fullyQualifiedTypeCannotBypass() throws Exception {
        privateA(); kt("b", "Use.kt", "val x: " + P + ".packages.a.engine.Impl? = null"); fails("entry-point-boundary");
    }
    @Test public void commentsAndLiteralStringsAreIgnored() throws Exception {
        privateA(); kt("b", "Use.kt", "// " + P + ".packages.a.engine.Impl()\nval x = \"" + P + ".packages.a.engine.Impl()\""); pass();
    }
    @Test public void stringTemplateExpressionIsCode() throws Exception {
        privateA(); kt("b", "Use.kt", "val x = \"${" + P + ".packages.a.engine.Impl()}\""); fails("entry-point-boundary");
    }
    @Test public void projectWildcardRejected() throws Exception {
        privateA(); kt("b", "Use.kt", imp("a.engine.*") + "val x = Impl()"); fails("project-wildcard");
    }
    @Test public void broadAncestorWildcardRejected() throws Exception {
        kt("a", "Api.kt", "class Api"); kt("b", "Use.kt", "import app.*"); fails("project-wildcard");
    }
    @Test public void externalLibraryImportsDoNotFail() throws Exception {
        kt("a", "Api.kt", "import androidx.compose.runtime.*\nimport java.util.UUID as Id\nclass Api"); pass();
    }
    @Test public void unmappedProjectImportFailsClosed() throws Exception {
        kt("a", "Api.kt", imp("b.secret.Missing")); fails("unmapped-project-reference");
    }
    @Test public void unmappedProjectFqnFailsClosed() throws Exception {
        kt("a", "Api.kt", "val x = " + P + ".packages.b.secret.Missing()"); fails("unmapped-project-reference");
    }
    @Test public void wrongDeclarationRejected() throws Exception {
        kt("a", "Api.kt", "class Api");
        Path f = root.resolve("app/src/main/java/app/ledger/packages/a/Api.kt");
        Files.writeString(f, "package app.ledger.packages.b\nclass Api"); fails("package-path");
    }
    @Test public void javaRejectedRatherThanIgnored() throws Exception {
        source("app/src/main/java/app/ledger/X.java", "class X {}"); fails("unsupported-java");
    }
    @Test public void discoversKotlinDirectoryAndOtherGradleModule() throws Exception {
        privateA(); source("feature/src/debug/kotlin/app/ledger/Use.kt", imp("a.engine.Impl")); fails("entry-point-boundary");
    }
    @Test public void testSourceSetOutsideTestsFolderStillRestricted() throws Exception {
        privateA(); source("app/src/androidTest/kotlin/app/ledger/packages/a/Use.kt",
                imp("a.engine.Impl")); fails("tests-through-entrypoints");
    }
    @Test public void fileCycleDetected() throws Exception {
        kt("a", "A.kt", imp("a.B") + "class A"); kt("a", "B.kt", imp("a.A") + "class B"); fails("main-file-cycle");
    }
    @Test public void samePackageImplicitReferenceCycleDetected() throws Exception {
        kt("a", "A.kt", "class A(val b: B)"); kt("a", "B.kt", "class B(val a: A)"); fails("main-file-cycle");
    }
    @Test public void moduleCycleEvenWhenFileGraphAcyclic() throws Exception {
        kt("a", "A.kt", imp("b.B") + "class A"); kt("b", "B.kt", "class B");
        kt("b", "Second.kt", imp("a.Leaf") + "class Second"); kt("a", "Leaf.kt", "class Leaf");
        fails("logical-module-cycle");
        assertFalse(result().violations().stream().anyMatch(s -> s.startsWith("main-file-cycle:")));
    }
    @Test public void acyclicModuleGraphPasses() throws Exception {
        kt("a", "A.kt", imp("b.B") + "class A"); kt("b", "B.kt", "class B"); pass();
    }
    @Test public void testsExcludedFromCycleGraph() throws Exception {
        kt("a", "tests/A.kt", imp("a.tests.B") + "class A");
        kt("a", "tests/B.kt", imp("a.tests.A") + "class B"); pass();
    }
    @Test public void rootTypeNestedPublicMemberAllowed() throws Exception {
        kt("a", "Api.kt", "class Api { class Nested }"); kt("b", "Use.kt", imp("a.Api.Nested")); pass();
    }
    @Test public void generatedExactSymbolCanBeExplicitlyAllowed() throws Exception {
        Files.writeString(root.resolve("architecture.properties"), "basePackage=" + P + "\ngeneratedSymbols=" + P + ".R\n");
        kt("a", "Api.kt", "import " + P + ".R\nval x = R.string.app_name"); pass();
    }
    @Test public void generatedAllowlistCannotOpenPackagesNamespace() throws Exception {
        Files.writeString(root.resolve("architecture.properties"), "basePackage=" + P + "\ngeneratedSymbols=" + P + ".packages\n");
        kt("a", "Api.kt", imp("b.private.Missing")); fails("unmapped-project-reference");
    }
    @Test public void syntaxErrorsRejected() throws Exception {
        kt("a", "Api.kt", "class {"); fails("syntax");
    }
    @Test public void noSourcesIsNotGreen() throws Exception { fails("no-sources"); }
    @Test public void productionCannotImportOtherFixtures() throws Exception {
        kt("a", "tests/Fake.kt", "class Fake"); kt("b", "Api.kt", imp("a.tests.Fake")); fails("entry-point-boundary");
    }
    @Test public void customExtraRootsSupported() throws Exception {
        Files.writeString(root.resolve("architecture.properties"), "basePackage=" + P + "\nextraSourceRoots=custom/kotlin\n");
        privateA(); source("custom/kotlin/app/ledger/Use.kt", imp("a.engine.Impl")); fails("entry-point-boundary");
    }
    @Test public void importingBareProjectPackageFailsClosed() throws Exception {
        privateA(); kt("b", "Use.kt", "import " + P + ".packages.a.engine"); fails("unmapped-project-reference");
    }
    @Test public void projectMemberWildcardRejected() throws Exception {
        kt("a", "Api.kt", "object Api { val x = 1 }");
        kt("b", "Use.kt", imp("a.Api.*")); fails("project-wildcard");
    }
    @Test public void sameDeclaredPackageAcrossDirectoriesCannotBypass() throws Exception {
        privateA(); source("app/src/main/java/app/ledger/Use.kt", "class Use");
        Path f = root.resolve("app/src/main/java/app/ledger/Use.kt");
        Files.writeString(f, "package " + P + ".packages.a.engine\nval x = Impl()");
        fails("package-path"); fails("entry-point-boundary");
    }
    @Test public void typeAliasDoesNotHideItsPrivateDependency() throws Exception {
        privateA(); kt("b", "Use.kt", "typealias LooksPublic = " + P + ".packages.a.engine.Impl");
        fails("entry-point-boundary");
    }
    @Test public void annotationFqnCannotBypass() throws Exception {
        kt("a", "hidden/Tag.kt", "annotation class Tag");
        kt("b", "Use.kt", "@" + P + ".packages.a.hidden.Tag class Use"); fails("entry-point-boundary");
    }
    @Test public void defaultPackageStillHasBoundaryRules() throws Exception {
        privateA(); Path f = root.resolve("app/src/debug/kotlin/External.kt");
        Files.createDirectories(f.getParent());
        Files.writeString(f, imp("a.engine.Impl") + "class External"); fails("entry-point-boundary");
    }
    @Test public void allSourceSetsFormSingleConservativeIndex() throws Exception {
        source("app/src/release/java/app/ledger/packages/a/hidden/Impl.kt", "class Impl");
        source("app/src/staging/kotlin/app/ledger/packages/b/Use.kt", imp("a.hidden.Impl"));
        fails("entry-point-boundary");
    }
}

