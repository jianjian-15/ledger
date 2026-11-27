package boundaries;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles;
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment;
import org.jetbrains.kotlin.com.intellij.openapi.Disposable;
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer;
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.kotlin.config.CompilerConfiguration;
import org.jetbrains.kotlin.psi.*;

/** Parsing only: intentionally does NOT pretend to run compiler symbol binding. */
final class KotlinAst implements AutoCloseable {
    private final Disposable disposable = Disposer.newDisposable("boundary-psi");
    private final KtPsiFactory factory;

    KotlinAst() {
        var env = KotlinCoreEnvironment.createForProduction(disposable,
                new CompilerConfiguration(), EnvironmentConfigFiles.JVM_CONFIG_FILES);
        factory = new KtPsiFactory(env.getProject(), false);
    }

    Source parse(Config c, Sources.Input input, List<String> errors) throws IOException {
        KtFile ast = factory.createFile(input.path().getFileName().toString(), Files.readString(input.path()));
        String relative = input.sourceRoot().relativize(input.path()).toString().replace('\\', '/');
        int slash = relative.lastIndexOf('/');
        String expected = slash < 0 ? "" : relative.substring(0, slash).replace('/', '.');
        String actual = ast.getPackageFqName().asString();
        if (!actual.equals(expected)) errors.add("package-path: " + c.root().relativize(input.path())
                + " declares '" + actual + "', expected '" + expected + "'");
        for (PsiErrorElement e : PsiTreeUtil.findChildrenOfType(ast, PsiErrorElement.class))
            errors.add("syntax: " + c.root().relativize(input.path()) + ":" + e.getTextOffset()
                    + " " + e.getErrorDescription());
        String prefix = c.packagesRoot() + "/";
        String module = null;
        boolean entry = false;
        boolean tests = input.sourceSet().toLowerCase(java.util.Locale.ROOT).contains("test");
        if (relative.startsWith(prefix)) {
            String[] parts = relative.substring(prefix.length()).split("/");
            if (parts.length < 2) errors.add("package-layout: missing module directory: " + relative);
            else {
                module = parts[0];
                entry = parts.length == 2;
                tests |= parts.length > 2 && parts[1].equals("tests");
            }
        }
        // A file in a test source set is not automatically a private fixture: depth decides visibility.
        boolean fixture = relative.startsWith(prefix) && module != null
                && relative.substring(prefix.length()).startsWith(module + "/tests/");
        return new Source(input, ast, actual, module, entry, tests, fixture);
    }

    static String qualified(KtExpression expression) {
        if (expression instanceof KtNameReferenceExpression n) return n.getReferencedName();
        if (expression instanceof KtDotQualifiedExpression d) {
            String a = qualified(d.getReceiverExpression());
            String b = qualified(d.getSelectorExpression());
            return a == null || b == null ? null : a + "." + b;
        }
        if (expression instanceof KtCallExpression call) return qualified(call.getCalleeExpression());
        return null;
    }

    static String typeName(KtUserType t) {
        String name = t.getReferencedName();
        if (name == null) return null;
        return t.getQualifier() == null ? name : typeName(t.getQualifier()) + "." + name;
    }

    @Override public void close() { Disposer.dispose(disposable); }

    static final class Source {
        final Sources.Input input;
        final KtFile ast;
        final String pkg;
        final String module;
        final boolean entry, test, fixture;
        Source(Sources.Input i, KtFile a, String p, String m, boolean e, boolean t, boolean f) {
            input = i; ast = a; pkg = p; module = m; entry = e; test = t; fixture = f;
        }
        String label(Config c) { return c.root().relativize(input.path()).toString(); }
        List<String> symbols() {
            List<String> names = new ArrayList<>();
            for (KtDeclaration d : ast.getDeclarations()) {
                if (d instanceof KtNamedDeclaration n && n.getName() != null)
                    names.add(pkg.isEmpty() ? n.getName() : pkg + "." + n.getName());
                if (d instanceof KtDestructuringDeclaration dd)
                    for (KtDestructuringDeclarationEntry n : dd.getEntries())
                        if (n.getName() != null) names.add(pkg + "." + n.getName());
            }
            return names;
        }
    }
}
